package org.skink.browser.torrent

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.swig.settings_pack
import org.skink.browser.downloads.DownloadStatus
import java.io.File
import java.util.UUID

data class TorrentPolicySettings(
    val askBeforeAdding: Boolean = true,
    val uploadOnlyOnUnmetered: Boolean = true,
    val stopSeedingAtRatio: Float = 1.0f,
    val maxConnections: Int = 100,
    val cacheSizeBlocks: Int = 512 // 512 * 16 KiB = 8 MiB for 4 GB devices
)

data class TorrentFileEntry(
    val index: Int,
    val path: String,
    val sizeBytes: Long,
    val selected: Boolean = true,
    val priority: Priority = Priority.DEFAULT
)

data class TorrentItemState(
    val id: String,
    val infoHash: String,
    val name: String,
    val saveDir: String,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val uploadedBytes: Long = 0L,
    val downloadRateBps: Int = 0,
    val uploadRateBps: Int = 0,
    val ratio: Float = 0f,
    val sequential: Boolean = false,
    val isPrivateTab: Boolean = false,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val files: List<TorrentFileEntry> = emptyList(),
    val errorMessage: String = ""
)

/**
 * libtorrent4j-backed BitTorrent engine sharing Skink's download list, speed limits,
 * metered-network rules, and notifications. Session starts only when needed.
 */
class TorrentEngine(
    private val defaultSaveDir: File,
    private val scope: CoroutineScope
) {
    private var session: SessionManager? = null
    private var pollJob: Job? = null
    private val handles = mutableMapOf<String, TorrentHandle>()

    private val _torrents = MutableStateFlow<List<TorrentItemState>>(emptyList())
    val torrents: StateFlow<List<TorrentItemState>> = _torrents.asStateFlow()

    @Volatile var policy: TorrentPolicySettings = TorrentPolicySettings()
    @Volatile var isNetworkMetered: Boolean = false

    @Synchronized
    private fun ensureSessionRunning(): SessionManager {
        session?.let { if (it.isRunning) return it }
        val sp = SettingsPack().apply {
            connectionsLimit(policy.maxConnections)
            activeDownloads(3)
            activeSeeds(2)
            setInteger(settings_pack.int_types.max_queued_disk_bytes.swigValue(), policy.cacheSizeBlocks * 16 * 1024)
            setEnableDht(true)
            setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), false)
            setInteger(settings_pack.int_types.in_enc_policy.swigValue(), settings_pack.enc_policy.pe_enabled.swigValue())
            setInteger(settings_pack.int_types.out_enc_policy.swigValue(), settings_pack.enc_policy.pe_enabled.swigValue())
        }
        val mgr = SessionManager()
        mgr.start(SessionParams(sp))
        session = mgr
        startPolling()
        return mgr
    }

    @Synchronized
    fun stopSessionIfIdle() {
        val hasActive = _torrents.value.any { !it.status.isTerminal }
        if (!hasActive) {
            pollJob?.cancel()
            pollJob = null
            handles.clear()
            session?.stop()
            session = null
        }
    }

    fun listTorrentFiles(torrentFile: File): Result<List<TorrentFileEntry>> = runCatching {
        val info = TorrentInfo(torrentFile)
        val files = info.files()
        require(TorrentPathValidator.isSafeEntryPath(info.name())) { "Unsafe torrent name: ${info.name()}" }
        for (i in 0 until files.numFiles()) {
            require(TorrentPathValidator.isSafeEntryPath(files.filePath(i))) { "Unsafe path in torrent: ${files.filePath(i)}" }
        }
        (0 until files.numFiles()).map { idx ->
            TorrentFileEntry(idx, files.filePath(idx), files.fileSize(idx), selected = true)
        }
    }

    fun addTorrentFile(
        torrentFile: File,
        saveDir: File = defaultSaveDir,
        sequential: Boolean = false,
        isPrivateTab: Boolean = false,
        selectedIndices: Set<Int>? = null
    ): Result<String> = runCatching {
        val info = TorrentInfo(torrentFile)
        val files = info.files()
        require(TorrentPathValidator.isSafeEntryPath(info.name())) { "Unsafe torrent name: ${info.name()}" }
        for (i in 0 until files.numFiles()) {
            val path = files.filePath(i)
            require(TorrentPathValidator.isSafeEntryPath(path)) { "Unsafe path in torrent: $path" }
        }
        saveDir.mkdirs()
        val mgr = ensureSessionRunning()
        val priorities = Array(files.numFiles()) { idx ->
            if (selectedIndices == null || idx in selectedIndices) Priority.DEFAULT else Priority.IGNORE
        }
        val flags = if (sequential) org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD else org.libtorrent4j.swig.torrent_flags_t()
        mgr.download(info, saveDir, null, priorities, null, flags)
        val hash = info.infoHash().toHex()
        val handle = mgr.find(info.infoHash())
        val id = UUID.randomUUID().toString()
        if (handle != null) {
            handles[id] = handle
            if (sequential) handle.setFlags(org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD)
        }
        val entryList = (0 until files.numFiles()).map { idx ->
            TorrentFileEntry(idx, files.filePath(idx), files.fileSize(idx), selectedIndices == null || idx in selectedIndices)
        }
        _torrents.update {
            listOf(
                TorrentItemState(
                    id = id,
                    infoHash = hash,
                    name = info.name(),
                    saveDir = saveDir.absolutePath,
                    totalBytes = info.totalSize(),
                    sequential = sequential,
                    isPrivateTab = isPrivateTab,
                    status = DownloadStatus.DOWNLOADING,
                    files = entryList
                )
            ) + it
        }
        id
    }

    fun addMagnet(
        magnetUri: String,
        saveDir: File = defaultSaveDir,
        sequential: Boolean = false,
        isPrivateTab: Boolean = false
    ): Result<String> = runCatching {
        require(magnetUri.startsWith("magnet:?", ignoreCase = true)) { "Invalid magnet URI" }
        saveDir.mkdirs()
        val mgr = ensureSessionRunning()
        val id = UUID.randomUUID().toString()
        _torrents.update {
            listOf(
                TorrentItemState(
                    id = id,
                    infoHash = "",
                    name = "Resolving magnet…",
                    saveDir = saveDir.absolutePath,
                    sequential = sequential,
                    isPrivateTab = isPrivateTab,
                    status = DownloadStatus.CONNECTING
                )
            ) + it
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                val raw = mgr.fetchMagnet(magnetUri, 60, saveDir)
                    ?: error("Could not fetch torrent metadata for magnet link")
                val info = TorrentInfo(raw)
                val files = info.files()
                require(TorrentPathValidator.isSafeEntryPath(info.name())) { "Unsafe torrent name: ${info.name()}" }
                for (i in 0 until files.numFiles()) {
                    val path = files.filePath(i)
                    require(TorrentPathValidator.isSafeEntryPath(path)) { "Unsafe path in torrent: $path" }
                }
                val priorities = Array(files.numFiles()) { Priority.DEFAULT }
                val flags = if (sequential) org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD
                else org.libtorrent4j.swig.torrent_flags_t()
                mgr.download(info, saveDir, null, priorities, null, flags)
                val handle = mgr.find(info.infoHash())
                synchronized(this@TorrentEngine) {
                    if (handle != null) handles[id] = handle
                }
                val entryList = (0 until files.numFiles()).map { idx ->
                    TorrentFileEntry(idx, files.filePath(idx), files.fileSize(idx), selected = true)
                }
                _torrents.update { list ->
                    list.map { item ->
                        if (item.id != id) item else item.copy(
                            infoHash = info.infoHash().toHex(),
                            name = info.name(),
                            totalBytes = info.totalSize(),
                            status = DownloadStatus.DOWNLOADING,
                            files = entryList
                        )
                    }
                }
            }.onFailure { err ->
                _torrents.update { list ->
                    list.map { item ->
                        if (item.id != id) item else item.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = err.message ?: "Magnet link failed"
                        )
                    }
                }
            }
        }
        id
    }

    fun pause(id: String) {
        handles[id]?.pause()
        _torrents.update { list -> list.map { if (it.id == id) it.copy(status = DownloadStatus.PAUSED) else it } }
    }

    fun resume(id: String) {
        ensureSessionRunning()
        handles[id]?.resume()
        _torrents.update { list -> list.map { if (it.id == id) it.copy(status = DownloadStatus.DOWNLOADING) else it } }
    }

    fun recheck(id: String) {
        handles[id]?.forceRecheck()
    }

    fun remove(id: String, deleteFiles: Boolean = false) {
        val h = handles.remove(id)
        if (h != null) {
            session?.remove(h)
        }
        val item = _torrents.value.firstOrNull { it.id == id }
        if (deleteFiles && item != null) {
            File(item.saveDir, item.name).deleteRecursively()
        }
        _torrents.update { list -> list.filterNot { it.id == id } }
        stopSessionIfIdle()
    }

    fun updateNetworkMetered(metered: Boolean) {
        isNetworkMetered = metered
        if (metered && policy.uploadOnlyOnUnmetered) {
            _torrents.value.filter { it.status == DownloadStatus.COMPLETED || it.ratio >= 1.0f }.forEach {
                handles[it.id]?.pause()
            }
        }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive && session != null) {
                _torrents.update { list ->
                    list.map { item ->
                        val h = handles[item.id] ?: return@map item
                        val st = h.status()
                        val dl = st.totalDone()
                        val ul = st.totalUpload()
                        val ratio = if (dl > 0) ul.toFloat() / dl.toFloat() else 0f
                        val isFinished = st.isFinished || st.isSeeding
                        if (isFinished && (ratio >= policy.stopSeedingAtRatio || (isNetworkMetered && policy.uploadOnlyOnUnmetered))) {
                            h.pause()
                        }
                        item.copy(
                            name = st.name().ifBlank { item.name },
                            totalBytes = st.totalWanted(),
                            downloadedBytes = dl,
                            uploadedBytes = ul,
                            downloadRateBps = st.downloadRate(),
                            uploadRateBps = st.uploadRate(),
                            ratio = ratio,
                            status = if (isFinished) DownloadStatus.COMPLETED else item.status
                        )
                    }
                }
                delay(1000)
            }
        }
    }
}
