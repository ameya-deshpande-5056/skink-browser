package org.skink.browser.downloads

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class SavedQueueState(
    val name: String,
    val concurrency: Int = 0,
    val enabled: Boolean = true
)

@Serializable
data class SavedEngineSettings(
    val domainRules: List<DomainRule> = emptyList(),
    val alternateSpeedLimitBps: Long = 0L
)

@Serializable
data class SavedSchedulerState(
    val pending: List<DownloadRequest> = emptyList(),
    val queues: List<SavedQueueState> = emptyList(),
    val meteredPolicy: String = MeteredNetworkPolicy.ALLOW.name
)

@Serializable
data class SavedTorrentFile(
    val index: Int,
    val path: String = "",
    val sizeBytes: Long = 0L,
    val selected: Boolean = true,
    val priority: String = "NORMAL"
)

@Serializable
data class SavedTorrentRecord(
    val id: String,
    val infoHash: String = "",
    val name: String = "",
    val magnetUri: String = "",
    val saveDir: String = "",
    val totalBytes: Long = 0L,
    val sequential: Boolean = false,
    val streaming: Boolean = false,
    val moveCompletedToDir: String = "",
    val movedOnComplete: Boolean = false,
    val status: String = DownloadStatus.QUEUED.name,
    val files: List<SavedTorrentFile> = emptyList(),
    val downloadLimitBps: Int = 0,
    val uploadLimitBps: Int = 0,
    val addedAtMs: Long = 0L,
    val completedAtMs: Long = 0L,
    val isPrivateTab: Boolean = false
)

/**
 * Local JSON store for download records and scheduler queues so work survives restarts.
 * Private-tab downloads are never written here.
 */
class DownloadStore(context: Context) {
    private val dir = File(context.filesDir, "skink_state").apply { mkdirs() }
    private val recordsFile = File(dir, "downloads.json")
    private val schedulerFile = File(dir, "download_scheduler.json")
    private val engineSettingsFile = File(dir, "engine_settings.json")
    private val torrentsFile = File(dir, "torrents.json")
    private val torrentMetaDir = File(dir, "torrent_meta").apply { mkdirs() }
    private val safeTorrentId = Regex("[A-Za-z0-9_-]{1,64}")
    private val maxTorrentMetadataBytes = 16 * 1024 * 1024
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Synchronized
    fun loadRecords(): List<DownloadRecord> {
        val raw = readOrDefault<List<DownloadRecord>>(recordsFile, emptyList())
        return deduplicateRecords(raw.filterNot { it.request.isPrivateTab })
    }

    @Synchronized
    fun saveRecords(records: List<DownloadRecord>) {
        writeAtomic(
            recordsFile,
            deduplicateRecords(records.filterNot { it.request.isPrivateTab })
        )
    }

    @Synchronized
    fun loadSchedulerState(): SavedSchedulerState = readOrDefault(schedulerFile, SavedSchedulerState())

    @Synchronized
    fun saveSchedulerState(state: SavedSchedulerState) {
        writeAtomic(schedulerFile, state)
    }

    @Synchronized
    fun loadEngineSettings(): SavedEngineSettings = readOrDefault(engineSettingsFile, SavedEngineSettings())

    @Synchronized
    fun saveEngineSettings(settings: SavedEngineSettings) {
        writeAtomic(engineSettingsFile, settings)
    }

    @Synchronized
    fun loadTorrents(): List<SavedTorrentRecord> =
        readOrDefault<List<SavedTorrentRecord>>(torrentsFile, emptyList())
            .filter { it.id.matches(safeTorrentId) && !it.isPrivateTab }
            .distinctBy { it.id }

    @Synchronized
    fun saveTorrents(records: List<SavedTorrentRecord>) {
        writeAtomic(
            torrentsFile,
            records.filter { it.id.matches(safeTorrentId) && !it.isPrivateTab }.distinctBy { it.id }
        )
    }

    /** Stores the raw .torrent metadata so a torrent survives a restart without network access. */
    @Synchronized
    fun saveTorrentMetadata(id: String, bytes: ByteArray) {
        if (!id.matches(safeTorrentId)) return
        if (bytes.isEmpty() || bytes.size > maxTorrentMetadataBytes) return
        val tmp = File(torrentMetaDir, "$id.torrent.tmp")
        tmp.writeBytes(bytes)
        val target = File(torrentMetaDir, "$id.torrent")
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }

    @Synchronized
    fun loadTorrentMetadata(id: String): ByteArray? {
        if (!id.matches(safeTorrentId)) return null
        val file = File(torrentMetaDir, "$id.torrent")
        if (!file.isFile) return null
        return runCatching { file.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() }
    }

    @Synchronized
    fun deleteTorrentMetadata(id: String) {
        if (!id.matches(safeTorrentId)) return
        File(torrentMetaDir, "$id.torrent").delete()
    }

    private inline fun <reified T> readOrDefault(file: File, default: T): T {
        if (!file.exists()) return default
        return runCatching { json.decodeFromString<T>(file.readText()) }.getOrDefault(default)
    }

    private inline fun <reified T> writeAtomic(file: File, value: T) {
        val tmp = File(dir, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(value))
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }
}

/**
 * Enforces the record-id uniqueness contract of the JSON store. Older builds or
 * interrupted writes could leave two entries with the same id; keep the newest
 * updated copy at the first position and drop blank ids.
 */
internal fun deduplicateRecords(records: List<DownloadRecord>): List<DownloadRecord> {
    val byId = LinkedHashMap<String, DownloadRecord>()
    for (record in records) {
        if (record.id.isBlank()) continue
        val previous = byId[record.id]
        if (previous == null || record.updatedAtMs > previous.updatedAtMs) {
            byId[record.id] = record
        }
    }
    return byId.values.toList()
}
