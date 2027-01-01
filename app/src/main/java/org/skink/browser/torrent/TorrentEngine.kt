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
    val cacheSizeBlocks: Int = 512, // 512 * 16 KiB = 8 MiB for 4 GB devices
    val moveCompletedToDir: String = ""
)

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
        streaming: Boolean = false,
        moveCompletedToDir: String = "",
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
        val useSequential = sequential || streaming
        val flags = if (useSequential) org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD else org.libtorrent4j.swig.torrent_flags_t()
        mgr.download(info, saveDir, null, priorities, null, flags)
        val hash = info.infoHash().toHex()
        val handle = mgr.find(info.infoHash())
        val id = UUID.randomUUID().toString()
        if (handle != null) {
            handles[id] = handle
            if (useSequential) handle.setFlags(org.libtorrent4j.TorrentFlags.SEQUENTIAL_DOWNLOAD)
            if (streaming && files.numFiles() > 0) {
                runCatching { handle.filePriority(0, org.libtorrent4j.Priority.TOP_PRIORITY) }
            }
        }
        val entryList = (0 until files.numFiles()).map { idx ->
            val selected = selectedIndices == null || idx in selectedIndices
            TorrentFileEntry(
                idx, files.filePath(idx), files.fileSize(idx), selected = selected,
                priority = if (selected) TorrentFilePriority.NORMAL else TorrentFilePriority.IGNORE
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
        id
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

    fun updatePolicy(newPolicy: TorrentPolicySettings) {
        policy = newPolicy
        if (isNetworkMetered && newPolicy.uploadOnlyOnUnmetered) {
            _torrents.value.filter { it.status == DownloadStatus.COMPLETED || it.ratio >= newPolicy.stopSeedingAtRatio }.forEach {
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
                delay(1000)
            }
        }
    }

    private fun toEpochMs(value: Long): Long = when {
        value <= 0L -> 0L
        value > 100_000_000_000L -> value
        else -> value * 1000L
    }
}
