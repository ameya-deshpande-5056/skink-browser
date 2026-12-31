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

/**
 * Local JSON store for download records and scheduler queues so work survives restarts.
 * Private-tab downloads are never written here.
 */
class DownloadStore(context: Context) {
    private val dir = File(context.filesDir, "skink_state").apply { mkdirs() }
    private val recordsFile = File(dir, "downloads.json")
    private val schedulerFile = File(dir, "download_scheduler.json")
    private val engineSettingsFile = File(dir, "engine_settings.json")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Synchronized
    fun loadRecords(): List<DownloadRecord> = readOrDefault(recordsFile, emptyList())

    @Synchronized
    fun saveRecords(records: List<DownloadRecord>) {
        writeAtomic(recordsFile, records.filterNot { it.request.isPrivateTab })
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
