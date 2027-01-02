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
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.swig.settings_pack
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.downloads.DownloadStore
import org.skink.browser.downloads.SavedTorrentFile
import org.skink.browser.downloads.SavedTorrentRecord
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class TorrentPolicySettings(
    val askBeforeAdding: Boolean = true,
    val uploadOnlyOnUnmetered: Boolean = true,
    val stopSeedingAtRatio: Float = 1.0f,
    val maxConnections: Int = 100,
    val cacheSizeBlocks: Int = 512, // 512 * 16 KiB = 8 MiB for 4 GB devices
    val moveCompletedToDir: String = ""
)

data class MagnetMetadata(
    val magnetUri: String,
    val torrentBytes: ByteArray,
    val infoHash: String,
    val name: String,
    val totalBytes: Long,
    val pieceSizeBytes: Long,
    val files: List<TorrentFileEntry>
) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is MagnetMetadata && magnetUri == other.magnetUri && infoHash == other.infoHash && name == other.name && totalBytes == other.totalBytes && pieceSizeBytes == other.pieceSizeBytes && files == other.files && torrentBytes.contentEquals(other.torrentBytes))

    override fun hashCode(): Int {
        var result = magnetUri.hashCode()
        result = 31 * result + torrentBytes.contentHashCode()
        result = 31 * result + infoHash.hashCode()
        result = 31 * result + name.hashCode()
        result = 31 * result + totalBytes.hashCode()
        result = 31 * result + pieceSizeBytes.hashCode()
        result = 31 * result + files.hashCode()
        return result
    }
}

enum class TorrentFilePriority(val label: String) {
    IGNORE("Skip"),
    LOW("Low"),
    NORMAL("Normal"),
    HIGH("High");

    fun toLibtorrent(): Priority = when (this) {
        IGNORE -> Priority.IGNORE
        LOW -> Priority.LOW
        NORMAL -> Priority.DEFAULT
        HIGH -> Priority.TOP_PRIORITY
    }

    companion object {
        fun fromLibtorrent(priority: Priority?): TorrentFilePriority = when (priority) {
            Priority.IGNORE -> IGNORE
            Priority.LOW -> LOW
            Priority.TOP_PRIORITY, Priority.SIX, Priority.FIVE -> HIGH
            else -> NORMAL
        }
    }
}

data class TorrentFileEntry(
    val index: Int,
    val path: String,
    val sizeBytes: Long,
    val selected: Boolean = true,
    val priority: TorrentFilePriority = TorrentFilePriority.NORMAL,
    val downloadedBytes: Long = 0L
)

data class TorrentTracker(
    val url: String,
    val tier: Int = 0,
    val isCurrent: Boolean = false
)

data class TorrentPeer(
    val address: String,
    val client: String,
    val progress: Float,
    val downloadRateBps: Int,
    val uploadRateBps: Int,
    val downloadedBytes: Long,
    val uploadedBytes: Long,
    val connectionType: String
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
    val numPeers: Int = 0,
    val numSeeds: Int = 0,
    val numLeeches: Int = 0,
    val piecesTotal: Int = 0,
    val piecesHave: Int = 0,
    val currentTracker: String = "",
    val trackers: List<TorrentTracker> = emptyList(),
    val sequential: Boolean = false,
    val streaming: Boolean = false,
    val moveCompletedToDir: String = "",
    val movedOnComplete: Boolean = false,
    val isPrivateTab: Boolean = false,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val files: List<TorrentFileEntry> = emptyList(),
    val errorMessage: String = "",
    val magnetUri: String = "",
    val addedAtMs: Long = System.currentTimeMillis(),
    val completedAtMs: Long = 0L,
    val pieceSizeBytes: Long = 0L,
    val pieceAvailability: List<Int> = emptyList(),
    val nextAnnounceEpochMs: Long = 0L,
    val announcingToTrackers: Boolean = false,
    val queuePosition: Int = -1,
    val seeding: Boolean = false,
    val peers: List<TorrentPeer> = emptyList(),
    val numConnections: Int = 0,
    val downloadLimitBps: Int = 0,
    val uploadLimitBps: Int = 0
)

/**
 * libtorrent4j-backed BitTorrent engine sharing Skink's download list, speed limits,
 * metered-network rules, and notifications. Session starts only when needed.
 */
class TorrentEngine(
    private val defaultSaveDir: File,
    private val scope: CoroutineScope,
    private val store: DownloadStore? = null
) {
    private var session: SessionManager? = null
    private var pollJob: Job? = null
    private val handles = mutableMapOf<String, TorrentHandle>()

    private val _torrents = MutableStateFlow<List<TorrentItemState>>(emptyList())
    val torrents: StateFlow<List<TorrentItemState>> = _torrents.asStateFlow()

    @Volatile var policy: TorrentPolicySettings = TorrentPolicySettings()
    @Volatile var isNetworkMetered: Boolean = false

    /** Snapshot last written to the store, so unchanged polls do not touch disk. */
    private var lastPersisted: List<SavedTorrentRecord>? = null
    private val persistLock = Any()
    /** Restored handles whose saved file priorities still have to be applied to libtorrent. */
    private val restoredFromDisk: MutableSet<String> = ConcurrentHashMap.newKeySet()
    /** Torrents whose seeding was paused only because the network is metered. */
    private val meteredPausedSeeding: MutableSet<String> = ConcurrentHashMap.newKeySet()

    init {
        val saved = store?.loadTorrents().orEmpty()
        if (saved.isNotEmpty()) {
            _torrents.value = saved.map { it.toItemState() }
            lastPersisted = saved
        }
    }

    @Synchronized
    private fun ensureSessionRunning(): SessionManager {
        session?.let { if (it.isRunning) return it }
        val sp = SettingsPack().apply {
            connectionsLimit(policy.maxConnections)
            activeDownloads(3)
            activeSeeds(2)
            setInteger(settings_pack.int_types.max_queued_disk_bytes.swigValue(), policy.cacheSizeBlocks * 16 * 1024)
            setEnableDht(true)
            setString(
                settings_pack.string_types.dht_bootstrap_nodes.swigValue(),
                "router.bittorrent.com:6881,router.utorrent.com:6881,dht.transmissionbt.com:6881,dht.aelitis.com:6881"
            )
            setString(
                settings_pack.string_types.listen_interfaces.swigValue(),
                "0.0.0.0:0,[::]:0"
            )
            setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), false)
            setInteger(settings_pack.int_types.in_enc_policy.swigValue(), settings_pack.enc_policy.pe_enabled.swigValue())
            setInteger(settings_pack.int_types.out_enc_policy.swigValue(), settings_pack.enc_policy.pe_enabled.swigValue())
        }
        val mgr = SessionManager()
        mgr.start(SessionParams(sp))
        session = mgr
        android.util.Log.d("SkinkTorrent", "Session started: running=${mgr.isRunning}")
        // Torrents restored from disk were listed before a session existed. Add them now.
        _torrents.value.forEach { item -> runCatching { restoreHandleLocked(mgr, item) } }
        startPolling()
        return mgr
    }

    /**
     * Stores .torrent metadata for restart restore. Private-tab torrents must not
     * leave metadata in app storage, so they are skipped.
     */
    internal fun saveTorrentMetadataIfAllowed(id: String, isPrivateTab: Boolean, bytes: ByteArray) {
        if (isPrivateTab) return
        store?.saveTorrentMetadata(id, bytes)
    }

    /**
     * Re-adds persisted torrents to a new libtorrent session. Call once at application start.
     * Restored torrents are loaded into [torrents] synchronously by the constructor; this
     * function resumes them on a background thread.
     */
    fun restoreSavedTorrents() {
        if (store == null || _torrents.value.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            runCatching {
                synchronized(this@TorrentEngine) { ensureSessionRunning() }
            }.onFailure {
                // Do not lose the saved list when the session cannot start; let the user retry.
                _torrents.update { list ->
                    list.map { if (it.status.isActive) it.copy(status = DownloadStatus.PAUSED) else it }
                }
                persist()
            }
        }
    }

    private fun restoreHandleLocked(mgr: SessionManager, item: TorrentItemState) {
        if (handles.containsKey(item.id)) return
        val saveDir = item.saveDir.takeIf { it.isNotBlank() }?.let { File(it) } ?: defaultSaveDir
        saveDir.mkdirs()
        val useSequential = item.sequential || item.streaming
        val flags = if (useSequential) org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD
        else org.libtorrent4j.swig.torrent_flags_t()
        var handle: TorrentHandle? = null
        val metadata = store?.loadTorrentMetadata(item.id)
        if (metadata != null && metadata.isNotEmpty()) {
            val info = TorrentInfo(metadata)
            val files = info.files()
            require(TorrentPathValidator.isSafeEntryPath(info.name())) { "Unsafe torrent name: ${info.name()}" }
            for (i in 0 until files.numFiles()) {
                val path = files.filePath(i)
                require(TorrentPathValidator.isSafeEntryPath(path)) { "Unsafe path in torrent: $path" }
            }
            val priorities = Array(files.numFiles()) { idx ->
                item.files.firstOrNull { it.index == idx }?.priority?.toLibtorrent() ?: Priority.DEFAULT
            }
            mgr.download(info, saveDir, null, priorities, null, flags)
            handle = mgr.find(info.infoHash())
        } else if (item.magnetUri.startsWith("magnet:?", ignoreCase = true)) {
            mgr.download(item.magnetUri, saveDir, flags)
            handle = item.infoHash.takeIf { it.isNotBlank() }
                ?.let { hash -> runCatching { Sha1Hash.parseHex(hash) }.getOrNull() }
                ?.let { h -> mgr.find(h) }
        }
        if (handle == null) return
        handles[item.id] = handle
        restoredFromDisk.add(item.id)
        if (useSequential) {
            runCatching { handle.setFlags(org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD) }
        }
        if (item.streaming && item.files.isNotEmpty()) {
            runCatching { handle.filePriority(0, Priority.TOP_PRIORITY) }
        }
        if (item.downloadLimitBps > 0) runCatching { handle.setDownloadLimit(item.downloadLimitBps) }
        if (item.uploadLimitBps > 0) runCatching { handle.setUploadLimit(item.uploadLimitBps) }
        if (item.status.isActive) {
            runCatching { handle.resume() }
        } else {
            runCatching { handle.pause() }
        }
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

    fun listTorrentFiles(torrentFile: File): Result<List<TorrentFileEntry>> =
        runCatching { listTorrentFilesFromBytes(torrentFile.readBytes()) }

    fun listTorrentFiles(torrentBytes: ByteArray): Result<List<TorrentFileEntry>> =
        runCatching { listTorrentFilesFromBytes(torrentBytes) }

    private fun listTorrentFilesFromBytes(torrentBytes: ByteArray): List<TorrentFileEntry> {
        val info = TorrentInfo(torrentBytes)
        val files = info.files()
        require(TorrentPathValidator.isSafeEntryPath(info.name())) { "Unsafe torrent name: ${info.name()}" }
        for (i in 0 until files.numFiles()) {
            require(TorrentPathValidator.isSafeEntryPath(files.filePath(i))) { "Unsafe path in torrent: ${files.filePath(i)}" }
        }
        return (0 until files.numFiles()).map { idx ->
            TorrentFileEntry(idx, files.filePath(idx), files.fileSize(idx), selected = true)
        }
    }

    fun addTorrentFile(
        torrentFile: File,
        saveDir: File = defaultSaveDir,
        sequential: Boolean = false,
        streaming: Boolean = false,
        moveCompletedToDir: String = "",
        isPrivateTab: Boolean = false,
        selectedIndices: Set<Int>? = null
    ): Result<String> = runCatching {
        addTorrentFileFromBytes(
            torrentFile.readBytes(), saveDir, sequential, streaming,
            moveCompletedToDir, isPrivateTab, selectedIndices
        )
    }

    fun addTorrentFile(
        torrentBytes: ByteArray,
        saveDir: File = defaultSaveDir,
        sequential: Boolean = false,
        streaming: Boolean = false,
        moveCompletedToDir: String = "",
        isPrivateTab: Boolean = false,
        selectedIndices: Set<Int>? = null,
        filePriorities: Map<Int, TorrentFilePriority>? = null
    ): Result<String> = runCatching {
        addTorrentFileFromBytes(
            torrentBytes, saveDir, sequential, streaming,
            moveCompletedToDir, isPrivateTab, selectedIndices, filePriorities
        )
    }

    private fun addTorrentFileFromBytes(
        torrentBytes: ByteArray,
        saveDir: File,
        sequential: Boolean,
        streaming: Boolean,
        moveCompletedToDir: String,
        isPrivateTab: Boolean,
        selectedIndices: Set<Int>?,
        filePriorities: Map<Int, TorrentFilePriority>? = null
    ): String {
        val info = TorrentInfo(torrentBytes)
        val files = info.files()
        require(TorrentPathValidator.isSafeEntryPath(info.name())) { "Unsafe torrent name: ${info.name()}" }
        for (i in 0 until files.numFiles()) {
            val path = files.filePath(i)
            require(TorrentPathValidator.isSafeEntryPath(path)) { "Unsafe path in torrent: $path" }
        }
        saveDir.mkdirs()
        val mgr = ensureSessionRunning()
        val resolvedPriorities = Array(files.numFiles()) { idx ->
            when {
                filePriorities != null -> filePriorities[idx] ?: TorrentFilePriority.NORMAL
                selectedIndices == null || idx in selectedIndices -> TorrentFilePriority.NORMAL
                else -> TorrentFilePriority.IGNORE
            }
        }
        val priorities = Array(files.numFiles()) { idx -> resolvedPriorities[idx].toLibtorrent() }
        val useSequential = sequential || streaming
        val flags = if (useSequential) org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD else org.libtorrent4j.swig.torrent_flags_t()
        mgr.download(info, saveDir, null, priorities, null, flags)
        val hash = info.infoHash().toHex()
        val handle = mgr.find(info.infoHash())
        val id = UUID.randomUUID().toString()
        if (handle != null) {
            handles[id] = handle
            if (useSequential) handle.setFlags(org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD)
            if (streaming && files.numFiles() > 0 && resolvedPriorities[0] != TorrentFilePriority.IGNORE) {
                runCatching { handle.filePriority(0, org.libtorrent4j.Priority.TOP_PRIORITY) }
            }
        }
        saveTorrentMetadataIfAllowed(id, isPrivateTab, torrentBytes)
        val entryList = (0 until files.numFiles()).map { idx ->
            val prio = resolvedPriorities[idx]
            TorrentFileEntry(
                idx, files.filePath(idx), files.fileSize(idx),
                selected = prio != TorrentFilePriority.IGNORE,
                priority = prio
            )
        }
        _torrents.update {
            listOf(
                TorrentItemState(
                    id = id,
                    infoHash = hash,
                    name = info.name(),
                    saveDir = saveDir.absolutePath,
                    totalBytes = info.totalSize(),
                    sequential = useSequential,
                    streaming = streaming,
                    moveCompletedToDir = moveCompletedToDir.ifBlank { policy.moveCompletedToDir },
                    isPrivateTab = isPrivateTab,
                    status = DownloadStatus.DOWNLOADING,
                    files = entryList,
                    pieceSizeBytes = info.pieceLength().toLong(),
                    addedAtMs = System.currentTimeMillis()
                )
            ) + it
        }
        persist()
        return id
    }

    /** Current DHT node count reported by the live libtorrent session (0 if idle). */
    fun dhtNodesCount(): Long = runCatching { session?.stats()?.dhtNodes() ?: 0L }.getOrDefault(0L)

    /**
     * Fetches torrent metadata for a magnet link without starting payload piece downloads.
     * Validates the torrent root name and every internal relative path via [TorrentPathValidator].
     */
    suspend fun fetchMagnetMetadata(
        magnetUri: String,
        timeoutSec: Int = 60,
        saveDir: File = defaultSaveDir
    ): Result<MagnetMetadata> = kotlinx.coroutines.withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = magnetUri.trim()
            require(cleaned.startsWith("magnet:", ignoreCase = true)) { "Invalid magnet URI" }
            saveDir.mkdirs()
            val mgr = ensureSessionRunning()
            // Give the freshly started session a brief moment to bind sockets & bootstrap DHT.
            var waitedMs = 0L
            while (mgr.stats().dhtNodes() <= 0L && waitedMs < 3_000L) {
                delay(250L)
                waitedMs += 250L
            }
            android.util.Log.d(
                "SkinkTorrent",
                "fetchMagnet start: running=${mgr.isRunning} dhtNodes=${mgr.stats().dhtNodes()} saveDir=${saveDir.absolutePath} writable=${saveDir.canWrite()}"
            )
            val raw = mgr.fetchMagnet(cleaned, timeoutSec, saveDir)
            if (raw == null) {
                android.util.Log.w(
                    "SkinkTorrent",
                    "fetchMagnet returned null: running=${mgr.isRunning} dhtNodes=${mgr.stats().dhtNodes()}"
                )
                error(
                    "Could not fetch torrent metadata (DHT nodes: ${mgr.stats().dhtNodes()}). " +
                        "Check your network or try adding it to the queue to keep retrying."
                )
            }
            val info = TorrentInfo(raw)
            val files = info.files()
            require(TorrentPathValidator.isSafeEntryPath(info.name())) { "Unsafe torrent name: ${info.name()}" }
            val entries = (0 until files.numFiles()).map { idx ->
                val path = files.filePath(idx)
                require(TorrentPathValidator.isSafeEntryPath(path)) { "Unsafe path in torrent: $path" }
                TorrentFileEntry(
                    index = idx,
                    path = path,
                    sizeBytes = files.fileSize(idx),
                    selected = true,
                    priority = TorrentFilePriority.NORMAL
                )
            }
            MagnetMetadata(
                magnetUri = magnetUri,
                torrentBytes = raw,
                infoHash = info.infoHash().toHex(),
                name = info.name(),
                totalBytes = info.totalSize(),
                pieceSizeBytes = info.pieceLength().toLong(),
                files = entries
            )
        }
    }

    fun addMagnet(
        magnetUri: String,
        saveDir: File = defaultSaveDir,
        sequential: Boolean = false,
        streaming: Boolean = false,
        moveCompletedToDir: String = "",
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
                    sequential = sequential || streaming,
                    streaming = streaming,
                    moveCompletedToDir = moveCompletedToDir.ifBlank { policy.moveCompletedToDir },
                    isPrivateTab = isPrivateTab,
                    status = DownloadStatus.CONNECTING,
                    magnetUri = magnetUri,
                    addedAtMs = System.currentTimeMillis()
                )
            ) + it
        }
        persist()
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
                val useSequential = sequential || streaming
                val flags = if (useSequential) org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD
                else org.libtorrent4j.swig.torrent_flags_t()
                mgr.download(info, saveDir, null, priorities, null, flags)
                val handle = mgr.find(info.infoHash())
                synchronized(this@TorrentEngine) {
                    if (handle != null) {
                        handles[id] = handle
                        if (useSequential) handle.setFlags(org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD)
                        if (streaming && files.numFiles() > 0) {
                            runCatching { handle.filePriority(0, org.libtorrent4j.Priority.TOP_PRIORITY) }
                        }
                    }
                }
                saveTorrentMetadataIfAllowed(id, isPrivateTab, raw)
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
                            files = entryList,
                            pieceSizeBytes = info.pieceLength().toLong(),
                            sequential = useSequential,
                            streaming = streaming,
                            moveCompletedToDir = moveCompletedToDir.ifBlank { policy.moveCompletedToDir }
                        )
                    }
                }
                persist()
            }.onFailure { err ->
                _torrents.update { list ->
                    list.map { item ->
                        if (item.id != id) item else item.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = err.message ?: "Magnet link failed"
                        )
                    }
                }
                persist()
            }
        }
        id
    }

    @Synchronized
    fun pause(id: String) {
        meteredPausedSeeding.remove(id)
        handles[id]?.pause()
        _torrents.update { list -> list.map { if (it.id == id) it.copy(status = DownloadStatus.PAUSED) else it } }
        persist()
    }

    @Synchronized
    fun resume(id: String) {
        meteredPausedSeeding.remove(id)
        val mgr = ensureSessionRunning()
        val item = _torrents.value.firstOrNull { it.id == id }
        if (handles[id] == null && item != null) {
            runCatching { restoreHandleLocked(mgr, item) }
        }
        handles[id]?.resume()
        _torrents.update { list -> list.map { if (it.id == id) it.copy(status = DownloadStatus.DOWNLOADING) else it } }
        persist()
    }

    fun recheck(id: String) {
        handles[id]?.forceRecheck()
    }

    fun reannounce(id: String) {
        handles[id]?.forceReannounce()
    }

    fun setSpeedLimits(id: String, downloadBps: Int, uploadBps: Int) {
        val down = downloadBps.coerceAtLeast(0)
        val up = uploadBps.coerceAtLeast(0)
        handles[id]?.setDownloadLimit(down)
        handles[id]?.setUploadLimit(up)
        _torrents.update { list ->
            list.map {
                if (it.id == id) it.copy(downloadLimitBps = down, uploadLimitBps = up) else it
            }
        }
        persist()
    }

    fun moveTorrent(id: String, targetDir: File): Result<Unit> {
        val result = runCatching {
            val handle = handles[id] ?: error("Torrent not found")
            require(targetDir.isDirectory || targetDir.mkdirs()) { "Could not create the target folder." }
            require(targetDir.canWrite()) { "The target folder is not writable." }
            handle.moveStorage(targetDir.absolutePath)
        }
        _torrents.update { list ->
            list.map { item ->
                if (item.id != id) item else if (result.isSuccess) {
                    item.copy(saveDir = targetDir.absolutePath, errorMessage = "")
                } else {
                    item.copy(errorMessage = result.exceptionOrNull()?.message ?: "Could not move torrent storage.")
                }
            }
        }
        persist()
        return result
    }

    fun setStreaming(id: String, enabled: Boolean) {
        val item = _torrents.value.firstOrNull { it.id == id }
        val handle = handles[id]
        if (handle != null) {
            val shouldSeq = (item?.sequential ?: false) || enabled
            if (shouldSeq) handle.setFlags(org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD)
            else handle.unsetFlags(org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD)
            if (enabled && (item?.files?.isNotEmpty() == true)) {
                runCatching { handle.filePriority(0, org.libtorrent4j.Priority.TOP_PRIORITY) }
            }
        }
        _torrents.update { list ->
            list.map { it ->
                if (it.id != id) it else it.copy(streaming = enabled)
            }
        }
        persist()
    }

    fun setFilePriority(id: String, fileIndex: Int, priority: TorrentFilePriority) {
        val handle = handles[id]
        if (handle != null) {
            runCatching { handle.filePriority(fileIndex, priority.toLibtorrent()) }
        }
        _torrents.update { list ->
            list.map { item ->
                if (item.id != id) item else item.copy(
                    files = item.files.map { file ->
                        if (file.index == fileIndex) {
                            file.copy(
                                priority = priority,
                                selected = priority != TorrentFilePriority.IGNORE
                            )
                        } else file
                    }
                )
            }
        }
        persist()
    }

    @Synchronized
    fun remove(id: String, deleteFiles: Boolean = false) {
        val h = handles.remove(id)
        restoredFromDisk.remove(id)
        meteredPausedSeeding.remove(id)
        if (h != null) {
            session?.remove(h)
        }
        val item = _torrents.value.firstOrNull { it.id == id }
        if (deleteFiles && item != null) {
            // Only delete a path that stays inside the torrent's own save folder.
            TorrentPathValidator.safeTargetInside(File(item.saveDir), item.name)?.deleteRecursively()
        }
        if (item?.isPrivateTab != true) store?.deleteTorrentMetadata(id)
        _torrents.update { list -> list.filterNot { it.id == id } }
        persist()
        stopSessionIfIdle()
    }

    @Synchronized
    fun updateNetworkMetered(metered: Boolean) {
        isNetworkMetered = metered
        if (metered) {
            if (policy.uploadOnlyOnUnmetered) pauseSeedingForMetered()
        } else {
            resumeSeedingAfterMetered()
        }
    }

    @Synchronized
    fun updatePolicy(newPolicy: TorrentPolicySettings) {
        policy = newPolicy
        if (!newPolicy.uploadOnlyOnUnmetered) {
            resumeSeedingAfterMetered()
        } else if (isNetworkMetered) {
            pauseSeedingForMetered()
        } else {
            resumeSeedingAfterMetered()
        }
    }

    private fun qualifiesForMeteredPause(item: TorrentItemState): Boolean {
        if (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED ||
            item.status == DownloadStatus.CANCELED
        ) return false
        val finishedOrSeeding = item.status == DownloadStatus.COMPLETED || item.seeding ||
            item.ratio >= policy.stopSeedingAtRatio
        // Torrents already stopped by the ratio limit are not paused by the metered rule.
        return finishedOrSeeding && item.ratio < policy.stopSeedingAtRatio
    }

    @Synchronized
    private fun pauseSeedingForMetered() {
        _torrents.value.filter { qualifiesForMeteredPause(it) }.forEach { item ->
            handles[item.id]?.let { handle -> runCatching { handle.pause() } }
            meteredPausedSeeding.add(item.id)
        }
    }

    @Synchronized
    private fun resumeSeedingAfterMetered() {
        if (meteredPausedSeeding.isEmpty()) return
        val ids = meteredPausedSeeding.toList()
        meteredPausedSeeding.clear()
        val itemsById = _torrents.value.associateBy { it.id }
        ids.forEach { id ->
            val item = itemsById[id] ?: return@forEach
            // Skip torrents the user paused, removed, or that reached the seeding ratio meanwhile.
            if (item.status == DownloadStatus.PAUSED || item.status == DownloadStatus.FAILED ||
                item.status == DownloadStatus.CANCELED || item.ratio >= policy.stopSeedingAtRatio
            ) return@forEach
            handles[id]?.let { handle -> runCatching { handle.resume() } }
        }
    }

    internal fun meteredPausedTorrentIds(): Set<String> = meteredPausedSeeding.toSet()

    /** Stops seeding at the ratio limit or on a metered network. Serialized with [pause]. */
    @Synchronized
    private fun handleFinishedSeeding(itemId: String, handle: TorrentHandle, ratio: Float) {
        if (ratio >= policy.stopSeedingAtRatio) {
            runCatching { handle.pause() }
            return
        }
        if (!isNetworkMetered || !policy.uploadOnlyOnUnmetered) return
        val current = _torrents.value.firstOrNull { it.id == itemId } ?: return
        if (current.status == DownloadStatus.PAUSED || current.status == DownloadStatus.FAILED ||
            current.status == DownloadStatus.CANCELED
        ) return
        runCatching { handle.pause() }
        meteredPausedSeeding.add(itemId)
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch(Dispatchers.IO) {
            while (isActive && session != null) {
                _torrents.update { list ->
                    list.map { item ->
                        val h = handles[item.id] ?: findHandleForRestored(item) ?: return@map item
                        if (item.id in restoredFromDisk) {
                            val metadataReady = runCatching { h.torrentFile() }.getOrNull() != null
                            if (metadataReady) {
                                item.files.forEach { file ->
                                    if (file.priority != TorrentFilePriority.NORMAL) {
                                        runCatching { h.filePriority(file.index, file.priority.toLibtorrent()) }
                                    }
                                }
                                if (item.streaming && item.files.isNotEmpty()) {
                                    runCatching { h.filePriority(0, Priority.TOP_PRIORITY) }
                                }
                                restoredFromDisk.remove(item.id)
                            }
                        }
                        val st = h.status()
                        val dl = st.totalDone()
                        val ul = st.totalUpload()
                        val ratio = if (dl > 0) ul.toFloat() / dl.toFloat() else 0f
                        val isFinished = st.isFinished || st.isSeeding
                        if (isFinished) handleFinishedSeeding(item.id, h, ratio)
                        val currentTracker = runCatching { st.currentTracker() }.getOrNull().orEmpty()
                        val trackers = runCatching {
                            h.trackers().map { entry ->
                                TorrentTracker(entry.url(), entry.tier(), entry.url() == currentTracker)
                            }
                        }.getOrDefault(item.trackers)
                        val piecesHave = runCatching { st.verifiedPieces().count() }.getOrDefault(item.piecesHave)
                        val availability = runCatching {
                            h.pieceAvailability()?.toList() ?: emptyList()
                        }.getOrDefault(item.pieceAvailability)
                        val progressArray = runCatching { h.fileProgress() }.getOrNull()
                        val priorityArray = runCatching { h.filePriorities() }.getOrNull()
                        val updatedFiles = item.files.map { file ->
                            val idx = file.index
                            val priority = if (priorityArray != null && idx in priorityArray.indices) {
                                TorrentFilePriority.fromLibtorrent(priorityArray[idx])
                            } else file.priority
                            file.copy(
                                downloadedBytes = if (progressArray != null && idx in progressArray.indices) {
                                    progressArray[idx]
                                } else file.downloadedBytes,
                                priority = priority,
                                selected = priority != TorrentFilePriority.IGNORE
                            )
                        }
                        val peerList = runCatching {
                            h.peerInfo().map { peer ->
                                TorrentPeer(
                                    address = runCatching { peer.ip() }.getOrNull().orEmpty(),
                                    client = runCatching { peer.client() }.getOrNull().orEmpty(),
                                    progress = peer.progress(),
                                    downloadRateBps = peer.downSpeed(),
                                    uploadRateBps = peer.upSpeed(),
                                    downloadedBytes = peer.totalDownload(),
                                    uploadedBytes = peer.totalUpload(),
                                    connectionType = peer.connectionType()?.name ?: "UNKNOWN"
                                )
                            }
                        }.getOrDefault(item.peers)
                        val addedMs = toEpochMs(runCatching { st.addedTime() }.getOrDefault(0L)).takeIf { it > 0 } ?: item.addedAtMs
                        val completedMs = toEpochMs(runCatching { st.completedTime() }.getOrDefault(0L))
                            .takeIf { it > 0 }
                            ?: if (isFinished) System.currentTimeMillis() else item.completedAtMs
                        val targetMoveDir = item.moveCompletedToDir
                        val shouldMoveOnComplete = isFinished && targetMoveDir.isNotBlank() && !item.movedOnComplete
                        var moveSucceeded = false
                        var moveError = ""
                        if (shouldMoveOnComplete) {
                            runCatching { h.moveStorage(targetMoveDir) }
                                .onSuccess { moveSucceeded = true }
                                .onFailure { moveError = it.message ?: "Could not move completed torrent." }
                        }
                        val pieceLength = runCatching { h.torrentFile()?.pieceLength() ?: 0 }.getOrDefault(0).toLong()
                        item.copy(
                            name = st.name().ifBlank { item.name },
                            totalBytes = st.totalWanted(),
                            downloadedBytes = dl,
                            uploadedBytes = ul,
                            downloadRateBps = st.downloadRate(),
                            uploadRateBps = st.uploadRate(),
                            ratio = ratio,
                            numPeers = st.numPeers(),
                            numSeeds = st.numSeeds(),
                            numLeeches = st.numIncomplete(),
                            piecesTotal = st.numPieces(),
                            piecesHave = piecesHave,
                            pieceAvailability = availability,
                            currentTracker = currentTracker,
                            trackers = trackers,
                            status = if (isFinished) DownloadStatus.COMPLETED else item.status,
                            saveDir = if (shouldMoveOnComplete && moveSucceeded) targetMoveDir else item.saveDir,
                            movedOnComplete = item.movedOnComplete || shouldMoveOnComplete,
                            errorMessage = if (moveError.isNotBlank()) moveError else item.errorMessage,
                            files = updatedFiles,
                            peers = peerList,
                            addedAtMs = addedMs,
                            completedAtMs = completedMs,
                            pieceSizeBytes = if (pieceLength > 0) pieceLength else item.pieceSizeBytes,
                            nextAnnounceEpochMs = toEpochMs(runCatching { st.nextAnnounce() }.getOrDefault(0L)),
                            announcingToTrackers = runCatching { st.announcingToTrackers() }.getOrDefault(false),
                            queuePosition = runCatching { st.queuePosition() }.getOrDefault(item.queuePosition),
                            seeding = runCatching { st.isSeeding }.getOrDefault(false),
                            numConnections = runCatching { st.numConnections() }.getOrDefault(item.numConnections)
                        )
                    }
                }
                persist()
                delay(1000)
            }
        }
    }

    /** A restored magnet torrent has a handle only after libtorrent parses the info hash. */
    private fun findHandleForRestored(item: TorrentItemState): TorrentHandle? {
        if (item.infoHash.isBlank()) return null
        val hash = runCatching { Sha1Hash.parseHex(item.infoHash) }.getOrNull() ?: return null
        val found = runCatching { session?.find(hash) }.getOrNull() ?: return null
        handles[item.id] = found
        restoredFromDisk.add(item.id)
        if (item.downloadLimitBps > 0) runCatching { found.setDownloadLimit(item.downloadLimitBps) }
        if (item.uploadLimitBps > 0) runCatching { found.setUploadLimit(item.uploadLimitBps) }
        return found
    }

    private fun SavedTorrentRecord.toItemState(): TorrentItemState = TorrentItemState(
        id = id,
        infoHash = infoHash,
        name = name.ifBlank { "Torrent" },
        saveDir = saveDir.ifBlank { defaultSaveDir.absolutePath },
        totalBytes = totalBytes,
        sequential = sequential,
        streaming = streaming,
        moveCompletedToDir = moveCompletedToDir,
        movedOnComplete = movedOnComplete,
        isPrivateTab = false,
        status = runCatching { DownloadStatus.valueOf(status) }
            .getOrDefault(DownloadStatus.PAUSED)
            .let { if (it == DownloadStatus.FAILED) DownloadStatus.PAUSED else it },
        files = files.map { file ->
            TorrentFileEntry(
                index = file.index,
                path = file.path,
                sizeBytes = file.sizeBytes,
                selected = file.selected,
                priority = runCatching { TorrentFilePriority.valueOf(file.priority) }
                    .getOrDefault(TorrentFilePriority.NORMAL)
            )
        },
        magnetUri = magnetUri,
        addedAtMs = addedAtMs.takeIf { it > 0 } ?: System.currentTimeMillis(),
        completedAtMs = completedAtMs,
        downloadLimitBps = downloadLimitBps,
        uploadLimitBps = uploadLimitBps
    )

    private fun snapshotTorrents(): List<SavedTorrentRecord> =
        _torrents.value.filter { !it.isPrivateTab }.map { item ->
            SavedTorrentRecord(
                id = item.id,
                infoHash = item.infoHash,
                name = item.name,
                magnetUri = item.magnetUri,
                saveDir = item.saveDir,
                totalBytes = item.totalBytes,
                sequential = item.sequential,
                streaming = item.streaming,
                moveCompletedToDir = item.moveCompletedToDir,
                movedOnComplete = item.movedOnComplete,
                status = item.status.name,
                files = item.files.map { file ->
                    SavedTorrentFile(
                        index = file.index,
                        path = file.path,
                        sizeBytes = file.sizeBytes,
                        selected = file.selected,
                        priority = file.priority.name
                    )
                },
                downloadLimitBps = item.downloadLimitBps,
                uploadLimitBps = item.uploadLimitBps,
                addedAtMs = item.addedAtMs,
                completedAtMs = item.completedAtMs
            )
        }

    private fun persist() {
        val store = store ?: return
        val snapshot = snapshotTorrents()
        synchronized(persistLock) {
            if (snapshot == lastPersisted) return
            lastPersisted = snapshot
            runCatching { store.saveTorrents(snapshot) }
        }
    }

    private fun toEpochMs(value: Long): Long = when {
        value <= 0L -> 0L
        value > 100_000_000_000L -> value
        else -> value * 1000L
    }

    companion object {
        private val pickedTorrentFile = Regex("picked_\\d+\\.torrent")

        /** Deletes temporary picked .torrent files left by older builds or after a crash. */
        fun cleanupStalePickedTorrentFiles(cacheDir: File): Int {
            val files = cacheDir.listFiles() ?: return 0
            return files.count { file ->
                file.isFile && pickedTorrentFile.matches(file.name) && file.delete()
            }
        }
    }
}
