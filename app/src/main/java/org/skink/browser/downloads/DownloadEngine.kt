package org.skink.browser.downloads

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.FileNotFoundException
import okhttp3.Credentials
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.skink.browser.downloads.sites.SiteAdapterRegistry
import org.skink.browser.downloads.sites.SiteHttpResponse
import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URI
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.security.cert.X509Certificate

/**
 * Token-bucket aggregate rate limiter shared across all segments of a download batch.
 */
class TokenBucketRateLimiter(@Volatile var bytesPerSecond: Long) {
    private var tokens = 0.0
    private var lastRefillNs = System.nanoTime()

    @Synchronized
    fun acquire(bytes: Int) {
        val limit = bytesPerSecond
        if (limit <= 0) return
        val now = System.nanoTime()
        val elapsedSec = (now - lastRefillNs) / 1_000_000_000.0
        lastRefillNs = now
        tokens = minOf(limit.toDouble(), tokens + elapsedSec * limit)
        tokens -= bytes
        if (tokens < 0) {
            val waitMs = ((-tokens) / limit * 1000.0).toLong().coerceAtLeast(1L)
            Thread.sleep(waitMs)
        }
    }
}

/**
 * Native Android qtIDM-parity download engine:
 * - Up to 32 concurrent connections per download
 * - 4 KiB-aligned dynamic segmentation + stalled-connection preemption
 * - SSRF DNS validation & public IP rotation
 * - Range / non-Range / Cloudflare compression mismatch fallback
 * - Unknown-length open-ended Range resume + ETag/Last-Modified validation
 * - 64-byte magic sniffing & semantic naming
 * - Memory-pressure buffer shrinking (64 KiB -> 8 KiB) before reducing connections
 */
class DownloadEngine(
    private val defaultDownloadDir: File,
    private val scope: CoroutineScope,
    private val appContext: Context? = null,
    private val onNotifyLowMemoryBufferShrink: ((String) -> Unit)? = null,
    private val store: DownloadStore? = null
) {
    private val _records = MutableStateFlow<List<DownloadRecord>>(emptyList())
    private val _privateRecords = MutableStateFlow<List<DownloadRecord>>(emptyList())
    val records: StateFlow<List<DownloadRecord>> = _records.asStateFlow()
    val privateRecords: StateFlow<List<DownloadRecord>> = _privateRecords.asStateFlow()
    @Volatile private var dirty = false
    @Volatile private var downloadTreeUri: String = ""
    @Volatile private var categorizeByType: Boolean = true

    /** Sets the SAF folder used for completed downloads. Empty means the app fallback folder. */
    fun setDownloadTreeUri(uri: String) {
        downloadTreeUri = uri.trim()
    }

    /** Controls whether SAF-published downloads are sorted into file-type subfolders. */
    fun setCategorizeDownloadsByType(enabled: Boolean) {
        categorizeByType = enabled
    }

    fun usesCustomDownloadFolder(): Boolean = downloadTreeUri.isNotBlank()

    init {
        store?.let { s ->
            val engineSettings = s.loadEngineSettings()
            domainRules = engineSettings.domainRules
            alternateSpeedLimitBps = engineSettings.alternateSpeedLimitBps
            val saved = deduplicateRecords(s.loadRecords().filterNot { it.request.isPrivateTab })
            if (saved.isNotEmpty()) {
                _records.value = saved
                saved.filter { it.status.isActive }.forEach { rec ->
                    scope.launch {
                        delay(100)
                        enqueue(rec.request.copy(existingId = rec.id))
                    }
                }
            }
            scope.launch {
                while (isActive) {
                    delay(1500)
                    if (dirty) flushRecords()
                }
            }
        }
    }

    fun allRecords(): List<DownloadRecord> = _records.value + _privateRecords.value

    fun downloadDirectory(): String = defaultDownloadDir.absolutePath

    private fun findRecord(id: String): DownloadRecord? =
        _records.value.firstOrNull { it.id == id } ?: _privateRecords.value.firstOrNull { it.id == id }

    private fun flushRecords() {
        val s = store ?: return
        runCatching { s.saveRecords(_records.value) }
        dirty = false
    }

    val sessionBytesReceived = AtomicLong(0L)
    @Volatile var alternateSpeedLimitBps: Long = 0L
    @Volatile var defaultDohUrl: String = ""
    @Volatile var defaultProxyUrl: String = ""
    @Volatile var domainRules: List<DomainRule> = emptyList()
    @Volatile var ioBufferBytes: Int = DEFAULT_BUFFER_BYTES

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val planners = ConcurrentHashMap<String, SegmentPlanner>()
    private val hlsJobs = ConcurrentHashMap<String, HlsDownloader>()

    fun shrinkBuffersForMemoryPressure() {
        if (ioBufferBytes > LOW_MEMORY_BUFFER_BYTES) {
            ioBufferBytes = LOW_MEMORY_BUFFER_BYTES
            onNotifyLowMemoryBufferShrink?.invoke("Low memory: reduced download I/O buffers to 8 KiB while keeping active connections.")
        }
    }

    fun restoreNormalBuffers() {
        ioBufferBytes = DEFAULT_BUFFER_BYTES
    }

    fun setAlternateSpeedLimit(bytesPerSecond: Long) {
        alternateSpeedLimitBps = bytesPerSecond.coerceAtLeast(0L)
        persistEngineSettings()
    }

    fun addDomainRule(rule: DomainRule) {
        domainRules = domainRules.filterNot { it.domain.equals(rule.domain, ignoreCase = true) } + rule
        persistEngineSettings()
    }

    fun removeDomainRule(rule: DomainRule) {
        domainRules = domainRules.filterNot { it.domain.equals(rule.domain, ignoreCase = true) }
        persistEngineSettings()
    }

    private fun persistEngineSettings() {
        store?.saveEngineSettings(SavedEngineSettings(domainRules = domainRules.toList(), alternateSpeedLimitBps = alternateSpeedLimitBps))
    }

    fun enqueue(request: DownloadRequest): String {
        val id = request.existingId.ifBlank { UUID.randomUUID().toString() }
        val existingRec = findRecord(id)
        val effectiveRequest = if (request.resumeSegments.isEmpty() && existingRec != null && existingRec.segments.isNotEmpty()) {
            request.copy(resumeSegments = existingRec.segments)
        } else request
        val existing = existingRec
        val keepExistingFile = existing != null &&
            existing.targetPath.isNotBlank() &&
            effectiveRequest.targetPath.isBlank()
        val target = when {
            existing != null && keepExistingFile && !existing.targetPath.startsWith("content://") -> File(existing.targetPath)
            downloadTreeUri.isNotBlank() -> stagingTargetFile(id, effectiveRequest)
            else -> resolveTargetFile(effectiveRequest)
        }
        val category = effectiveRequest.category.ifBlank { DownloadCategories.categoryForName(target.name) }
        val recordTargetPath = if (existing != null && keepExistingFile) existing.targetPath else target.absolutePath

        val initialRecord = existing?.copy(
            url = effectiveRequest.url,
            targetPath = recordTargetPath,
            category = category,
            status = DownloadStatus.QUEUED,
            pausedByMetered = false,
            errorMessage = "",
            totalBytes = if (effectiveRequest.expectedTotalBytes > 0) effectiveRequest.expectedTotalBytes else existing.totalBytes,
            request = effectiveRequest
        ) ?: DownloadRecord(
            id = id,
            url = effectiveRequest.url,
            targetPath = target.absolutePath,
            category = category,
            totalBytes = effectiveRequest.expectedTotalBytes,
            status = DownloadStatus.QUEUED,
            request = effectiveRequest
        )
        upsertRecord(initialRecord)
        startTransfer(id, effectiveRequest, target)
        return id
    }

    /**
     * Moves a file assembled from a page blob URL into the download folder,
     * publishes it to MediaStore when possible, and adds a completed record.
     */
    fun importLocalFile(
        sourceFile: File,
        displayName: String,
        url: String,
        pageTitle: String,
        isPrivateTab: Boolean
    ): String {
        val id = UUID.randomUUID().toString()
        val safeName = DownloadCategories.safeSuggestedFilename(displayName.ifBlank { "download.bin" })
        val ctx = appContext
        if (downloadTreeUri.isNotBlank()) {
            val sourceSize = sourceFile.length()
            val published = if (ctx != null) {
                val categoryFolder = if (categorizeByType) {
                    DownloadCategoryResolver.resolveCategory(safeName)
                } else null
                DownloadFolderAccess.publishFile(
                    ctx,
                    downloadTreeUri,
                    sourceFile,
                    safeName,
                    FileConflictPolicy.AUTO_RENAME,
                    categorySubfolder = categoryFolder
                )
            } else {
                Result.failure(IllegalStateException(DownloadFolderAccess.FOLDER_UNAVAILABLE_MESSAGE))
            }
            if (published.isSuccess) {
                val doc = published.getOrThrow()
                sourceFile.delete()
                val record = DownloadRecord(
                    id = id,
                    url = url,
                    targetPath = doc.uri.toString(),
                    category = DownloadCategories.categoryForName(doc.displayName),
                    totalBytes = sourceSize,
                    completedBytes = sourceSize,
                    status = DownloadStatus.COMPLETED,
                    completedAtMs = System.currentTimeMillis(),
                    mimeType = DownloadCategories.mimeTypeForName(doc.displayName),
                    request = DownloadRequest(url = url, pageTitle = pageTitle, isPrivateTab = isPrivateTab),
                    displayName = doc.displayName
                )
                upsertRecord(record)
                return id
            }
            val error = published.exceptionOrNull()?.message
                ?: "Could not save to the selected download folder."
            val record = DownloadRecord(
                id = id,
                url = url,
                targetPath = sourceFile.absolutePath,
                category = DownloadCategories.categoryForName(safeName),
                totalBytes = sourceSize,
                completedBytes = sourceSize,
                status = DownloadStatus.FAILED,
                errorMessage = error,
                request = DownloadRequest(url = url, pageTitle = pageTitle, isPrivateTab = isPrivateTab),
                displayName = safeName
            )
            upsertRecord(record)
            return id
        }
        val target = resolveTargetFileWithConflictPolicy(
            File(defaultDownloadDir, safeName),
            FileConflictPolicy.AUTO_RENAME
        )
        defaultDownloadDir.mkdirs()
        if (!sourceFile.renameTo(target)) {
            sourceFile.copyTo(target, overwrite = true)
            sourceFile.delete()
        }
        val finalSize = target.length()
        val publishedUri = publishToMediaStoreIfNeeded(target)
        if (publishedUri != null) target.delete()
        val record = DownloadRecord(
            id = id,
            url = url,
            targetPath = publishedUri ?: target.absolutePath,
            category = DownloadCategories.categoryForName(safeName),
            totalBytes = finalSize,
            completedBytes = finalSize,
            status = DownloadStatus.COMPLETED,
            completedAtMs = System.currentTimeMillis(),
            mimeType = DownloadCategories.mimeTypeForName(safeName),
            request = DownloadRequest(url = url, pageTitle = pageTitle, isPrivateTab = isPrivateTab),
            displayName = safeName
        )
        upsertRecord(record)
        return id
    }

    /**
     * Pauses a download. A policy pause leaves an already paused or finished record alone,
     * and a manual pause clears the metered-pause mark.
     */
    @Synchronized
    fun pause(id: String, byPolicy: Boolean = false) {
        if (byPolicy && findRecord(id)?.status?.isActive != true) return
        hlsJobs[id]?.pause()
        // Capture the planner before cancelling so the final segment layout is not lost.
        val saved = planners[id]?.save()?.mapIndexed { i, r ->
            SegmentInfo(i, r.start, r.end - 1, r.cursor - r.start, r.cursor - r.start, DownloadStatus.PAUSED)
        }
        activeJobs.remove(id)?.cancel(CancellationException("Paused"))
        updateRecord(id) { rec ->
            if (byPolicy && !rec.status.isActive) rec
            else rec.copy(
                status = DownloadStatus.PAUSED,
                pausedByMetered = byPolicy,
                speedBytesPerSec = 0.0,
                segments = saved ?: rec.segments
            )
        }
    }

    /**
     * Resumes a download that is still paused by the metered policy. The check and the
     * resume happen under the same lock as [pause], so a manual pause cannot be undone.
     */
    @Synchronized
    internal fun resumeIfPausedByMetered(id: String): Boolean {
        val record = findRecord(id) ?: return false
        if (record.status != DownloadStatus.PAUSED || !record.pausedByMetered) return false
        enqueue(record.request.copy(existingId = record.id))
        return true
    }

    @Synchronized
    fun cancel(id: String, deletePart: Boolean = true) {
        hlsJobs.remove(id)?.cancel()
        activeJobs.remove(id)?.cancel(CancellationException("Canceled"))
        val rec = findRecord(id)
        if (deletePart && rec != null && !rec.targetPath.startsWith("content://")) {
            val target = File(rec.targetPath)
            File("${rec.targetPath}.part").delete()
            if (usesCustomDownloadFolder()) {
                target.parentFile
                    ?.takeIf { it.parentFile?.name == ".skink_staging" }
                    ?.deleteRecursively()
            }
        }
        updateRecord(id) { it.copy(status = DownloadStatus.CANCELED, speedBytesPerSec = 0.0) }
    }

    fun removeRecord(id: String, deleteFile: Boolean = false) {
        cancel(id, deletePart = true)
        val rec = findRecord(id)
        if (deleteFile && rec != null) {
            deleteTargetPath(rec.targetPath)
        }
        _records.update { list -> list.filterNot { it.id == id } }
        _privateRecords.update { list -> list.filterNot { it.id == id } }
        dirty = true
        flushRecords()
    }

    fun replaceExpiredUrlAndResume(id: String, newUrl: String) {
        val rec = findRecord(id) ?: return
        val updatedReq = rec.request.copy(url = newUrl, existingId = id)
        enqueue(updatedReq)
    }

    /** Renames a completed file and updates its record. Works for SAF URIs and local files. */
    fun renameRecord(id: String, newName: String): Result<Unit> {
        val record = findRecord(id)
            ?: return Result.failure(IllegalStateException("Download not found."))
        if (record.status.isActive) {
            return Result.failure(IllegalStateException("Pause or finish the download before renaming it."))
        }
        val requested = newName.trim()
        if (requested.isBlank()) return Result.failure(IllegalStateException("Enter a file name."))

        val currentName = record.displayName.ifBlank {
            if (record.targetPath.startsWith("content://")) "download.bin" else File(record.targetPath).name
        }
        val newTargetPath: String
        val newDisplayName: String
        if (record.targetPath.startsWith("content://")) {
            val ctx = appContext
                ?: return Result.failure(IllegalStateException("Storage is unavailable."))
            newTargetPath = DownloadFolderAccess
                .renameDocument(ctx, record.targetPath, requested, currentName)
                .getOrElse { return Result.failure(it) }
            newDisplayName = DownloadFolderAccess.preserveExtension(currentName, requested)
        } else {
            val oldFile = File(record.targetPath)
            if (!oldFile.exists()) return Result.failure(FileNotFoundException("File no longer exists"))
            val targetName = DownloadFolderAccess.preserveExtension(currentName, requested)
            val destination = File(oldFile.parentFile, targetName)
            if (destination.exists() && destination.absolutePath != oldFile.absolutePath) {
                return Result.failure(IllegalStateException("A file with that name already exists."))
            }
            if (destination.absolutePath != oldFile.absolutePath && !oldFile.renameTo(destination)) {
                return Result.failure(IllegalStateException("Could not rename the file."))
            }
            newTargetPath = destination.absolutePath
            newDisplayName = targetName
        }
        updateRecord(id) { it.copy(targetPath = newTargetPath, displayName = newDisplayName) }
        return Result.success(Unit)
    }

    private fun startTransfer(id: String, request: DownloadRequest, target: File) {
        activeJobs[id]?.cancel()
        val job = scope.launch(Dispatchers.IO) {
            var openedClient: OkHttpClient? = null
            try {
                val http = buildHttpClient(request).also { openedClient = it }
                updateRecord(id) { it.copy(status = DownloadStatus.CONNECTING, errorMessage = "") }
                if (DashDownloader.isDashUrl(request.url)) {
                    val dashTarget = DashDownloader.dashTargetFile(target)
                    val dash = DashDownloader(http)
                    val res = dash.download(
                        manifestUrl = request.url,
                        targetFile = dashTarget,
                        stagingDir = File(target.parentFile, ".skink_dash_$id"),
                        headers = request.headers
                    ) { done ->
                        updateRecord(id) { it.copy(status = DownloadStatus.DOWNLOADING, completedBytes = done) }
                    }
                    res.getOrThrow()
                    val localSize = dashTarget.length()
                    val completed = finalizeCompletedFile(dashTarget, dashTarget.name, request)
                    updateRecord(id) {
                        it.copy(
                            status = DownloadStatus.COMPLETED,
                            targetPath = completed.targetPath,
                            displayName = completed.displayName,
                            completedBytes = localSize,
                            totalBytes = localSize,
                            errorMessage = "",
                            completedAtMs = System.currentTimeMillis(),
                            mimeType = DownloadCategories.mimeTypeForName(completed.displayName)
                        )
                    }
                    launchPostDownloadIntent(request.completionIntentPackage, completed.targetPath, completed.displayName)
                    return@launch
                }
                if (request.url.contains(".m3u8", ignoreCase = true)) {
                    val hlsTarget = hlsTargetFile(target)
                    val hls = HlsDownloader(http)
                    hlsJobs[id] = hls
                    val res = hls.download(
                        playlistUrl = request.url,
                        targetFile = hlsTarget,
                        stagingDir = File(target.parentFile, ".skink_hls_$id"),
                        headers = request.headers
                    ) { done, _, _ ->
                        updateRecord(id) { it.copy(status = DownloadStatus.DOWNLOADING, completedBytes = done) }
                    }
                    hlsJobs.remove(id)
                    res.getOrThrow()
                    val localSize = hlsTarget.length()
                    val completed = finalizeCompletedFile(hlsTarget, hlsTarget.name, request)
                    updateRecord(id) {
                        it.copy(
                            status = DownloadStatus.COMPLETED,
                            targetPath = completed.targetPath,
                            displayName = completed.displayName,
                            completedBytes = localSize,
                            totalBytes = localSize,
                            errorMessage = "",
                            completedAtMs = System.currentTimeMillis(),
                            mimeType = DownloadCategories.mimeTypeForName(completed.displayName)
                        )
                    }
                    launchPostDownloadIntent(request.completionIntentPackage, completed.targetPath, completed.displayName)
                    return@launch
                }
                if (request.url.startsWith("ftp://", ignoreCase = true)) {
                    val finalFtp = FtpDownloader.download(request, target) { done, total ->
                        updateRecord(id) {
                            it.copy(
                                status = DownloadStatus.DOWNLOADING,
                                completedBytes = done,
                                totalBytes = if (total > 0L) total else it.totalBytes
                            )
                        }
                    }
                    val localSize = finalFtp.length()
                    val completed = finalizeCompletedFile(finalFtp, finalFtp.name, request)
                    updateRecord(id) {
                        it.copy(
                            status = DownloadStatus.COMPLETED,
                            targetPath = completed.targetPath,
                            displayName = completed.displayName,
                            completedBytes = localSize,
                            totalBytes = localSize,
                            errorMessage = "",
                            completedAtMs = System.currentTimeMillis(),
                            mimeType = DownloadCategories.mimeTypeForName(completed.displayName)
                        )
                    }
                    launchPostDownloadIntent(request.completionIntentPackage, completed.targetPath, completed.displayName)
                    return@launch
                }

                var attempt = 0
                var effectiveRequest = request
                var rangeFallbackUsed = false
                while (true) {
                    try {
                        runHttpTransfer(id, effectiveRequest, target, http)
                        break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: RangeIgnoredException) {
                        // The server answered a ranged request with HTTP 200. Restart the transfer as a
                        // single connection instead of writing a full body at segment offsets.
                        if (rangeFallbackUsed) throw e
                        rangeFallbackUsed = true
                        val stalePart = File("${target.absolutePath}.part")
                        // Only the staging file of this download is removed; a fresh single-connection
                        // transfer starts from byte 0.
                        if (stalePart.exists() && stalePart.isFile) stalePart.delete()
                        effectiveRequest = effectiveRequest.copy(
                            segments = 1,
                            dynamicSegmentation = false,
                            resumeSegments = emptyList()
                        )
                        updateRecord(id) {
                            it.copy(
                                status = DownloadStatus.CONNECTING,
                                completedBytes = 0,
                                errorMessage = "Server ignored Range requests; restarting with one connection"
                            )
                        }
                    } catch (e: Exception) {
                        if (!RetryPolicy.isRetriable(e) || attempt >= request.maxRetries) throw e
                        attempt++
                        val waitMs = RetryPolicy.retryDelayMs(attempt, request.retryBaseDelayMs.toLong(), e.message)
                        updateRecord(id) {
                            it.copy(
                                status = DownloadStatus.CONNECTING,
                                retryCount = attempt,
                                errorMessage = "Retry $attempt/${request.maxRetries} in ${(waitMs + 999) / 1000}s"
                            )
                        }
                        delay(waitMs)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateRecord(id) {
                    it.copy(
                        status = DownloadStatus.FAILED,
                        speedBytesPerSec = 0.0,
                        errorMessage = e.message ?: "Download failed"
                    )
                }
            } finally {
                openedClient?.let { client ->
                    runCatching { client.dispatcher.executorService.shutdown() }
                    runCatching { client.connectionPool.evictAll() }
                }
            }
        }
        activeJobs[id] = job
    }

    private suspend fun runHttpTransfer(
        id: String,
        request: DownloadRequest,
        initialTarget: File,
        client: OkHttpClient
    ) {
        var currentUrl = request.url
        val headers = request.headers.toMutableMap()
        val host = runCatching { URI(currentUrl).host.orEmpty() }.getOrDefault("")
        val rule = DomainRule.findBestMatch(domainRules, host)

        val maxSegs = when {
            request.httpMethod.equals("POST", true) -> 1
            rule != null && rule.maxSegments > 0 -> minOf(request.segments, rule.maxSegments).coerceIn(1, 32)
            else -> request.segments.coerceIn(1, 32)
        }

        val probe = probeRemote(client, currentUrl, headers, request)
        if (probe.expiredOrInterstitial) {
            val adapter = SiteAdapterRegistry.findAdapter(currentUrl, request.siteAdapterHint)
            if (adapter != null) {
                val recResult = SiteAdapterRegistry.recoverSafely(
                    adapter,
                    currentUrl,
                    request.refreshTarget,
                    request.siteAdapterToken,
                    headers
                ) { u, h, m, b -> executeSimple(client, u, h, m, b) }
                if (recResult.recovered && recResult.refreshedUrl.isNotBlank()) {
                    currentUrl = recResult.refreshedUrl
                    headers.putAll(recResult.extraHeaders)
                } else {
                    error(recResult.error.ifBlank { "${adapter.name} recovery failed. Refresh the link from the source page." })
                }
            } else {
                error("Link expired or returned an HTML interstitial; partial file preserved. Refresh the link from the source page.")
            }
        }

        val finalProbe = if (currentUrl != request.url) probeRemote(client, currentUrl, headers, request) else probe
        if (finalProbe.expiredOrInterstitial) {
            error("Recovered URL still returned an HTML page or HTTP error; partial file preserved. Refresh the link from the source page.")
        }
        val totalBytes = finalProbe.totalBytes
        if (request.expectedTotalBytes > 0 && totalBytes > 0 && request.expectedTotalBytes != totalBytes) {
            error("Remote file size changed (${request.expectedTotalBytes} -> $totalBytes); cannot resume safely")
        }
        if (request.entityTag.isNotBlank() && finalProbe.entityTag.isNotBlank() && request.entityTag != finalProbe.entityTag) {
            error("Remote ETag changed (${request.entityTag} -> ${finalProbe.entityTag}); cannot resume safely")
        }
        if (request.lastModified.isNotBlank() && finalProbe.lastModified.isNotBlank() && request.lastModified != finalProbe.lastModified) {
            error("Remote Last-Modified changed; cannot resume safely")
        }
        if (finalProbe.entityTag.isNotBlank() || finalProbe.lastModified.isNotBlank()) {
            updateRecord(id) {
                it.copy(request = it.request.copy(entityTag = finalProbe.entityTag, lastModified = finalProbe.lastModified))
            }
        }
        updateRecord(id) {
            it.copy(
                httpStatusCode = if (finalProbe.statusCode > 0) finalProbe.statusCode else it.httpStatusCode,
                mimeType = finalProbe.mimeType.ifBlank { it.mimeType },
                serverFileName = finalProbe.serverFileName.ifBlank { it.serverFileName }
            )
        }
        if (totalBytes > 0) {
            checkDiskSpace(initialTarget.parentFile ?: defaultDownloadDir, totalBytes)
        }

        val partFile = File("${initialTarget.absolutePath}.part")
        partFile.parentFile?.mkdirs()

        val effectiveSpeed = when {
            alternateSpeedLimitBps > 0 -> alternateSpeedLimitBps
            request.speedLimitBytesPerSecond > 0 -> request.speedLimitBytesPerSecond
            rule != null && rule.speedLimitBytesPerSecond > 0 -> rule.speedLimitBytesPerSecond
            else -> 0L
        }
        val limiter = TokenBucketRateLimiter(effectiveSpeed)
        var lastSpeedMs = System.currentTimeMillis()
        var lastSpeedBytes = 0L
        fun reportProgress(done: Long) {
            val now = System.currentTimeMillis()
            if (now - lastSpeedMs >= 500) {
                val bps = ((done - lastSpeedBytes) * 1000.0 / (now - lastSpeedMs)).coerceAtLeast(0.0)
                lastSpeedBytes = done
                lastSpeedMs = now
                updateRecord(id) { it.copy(completedBytes = done, speedBytesPerSec = bps) }
            } else {
                updateRecord(id) { it.copy(completedBytes = done) }
            }
        }

        val useSegments = totalBytes > 0 && finalProbe.rangeSupported && maxSegs > 1 && !request.httpMethod.equals("POST", true)
        val raf = RandomAccessFile(partFile, "rw")
        try {
            if (totalBytes > 0 && raf.length() != totalBytes) {
                raf.setLength(totalBytes)
            }
            if (!useSegments) {
                val existingLen = if (partFile.exists()) partFile.length() else 0L
                val resumeFrom = if (finalProbe.rangeSupported && existingLen > 0 && (totalBytes <= 0 || existingLen < totalBytes)) existingLen else 0L
                val req = buildGetOrPostRequest(currentUrl, headers, request, if (resumeFrom > 0) "bytes=$resumeFrom-" else null)
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) httpError(resp)
                    val ct = resp.header("Content-Type").orEmpty()
                    if (ct.contains("text/html", ignoreCase = true) && !initialTarget.extension.equals("html", true)) {
                        error("Server returned HTML instead of file data; partial file preserved. Refresh the link from the source page.")
                    }
                    val body = resp.body
                    val stream = body.byteStream()
                    val buf = ByteArray(ioBufferBytes)
                    var written = if (resp.code == 206) resumeFrom else 0L
                    raf.seek(written)
                    updateRecord(id) { it.copy(status = DownloadStatus.DOWNLOADING, totalBytes = totalBytes) }
                    while (true) {
                        val n = stream.read(buf)
                        if (n <= 0) break
                        limiter.acquire(n)
                        raf.write(buf, 0, n)
                        written += n
                        sessionBytesReceived.addAndGet(n.toLong())
                        if (request.sessionDataLimitBytes > 0 && sessionBytesReceived.get() > request.sessionDataLimitBytes) {
                            error("Session data limit reached")
                        }
                        reportProgress(written)
                    }
                    if (totalBytes <= 0) raf.setLength(written)
                }
            } else {
                val restored = if (request.resumeSegments.isNotEmpty() && partFile.exists() && partFile.length() == totalBytes) {
                    val ranges = request.resumeSegments.sortedBy { it.start }.mapNotNull { s ->
                        val endExclusive = s.end + 1
                        if (s.start < 0 || endExclusive > totalBytes || endExclusive <= s.start) return@mapNotNull null
                        val cursor = (s.start + s.written).coerceIn(s.start, endExclusive)
                        SegmentPlanner.SavedSegmentRange(s.start, cursor, endExclusive)
                    }
                    if (ranges.isNotEmpty()) SegmentPlanner.resume(totalBytes, SegmentPlanner.DEFAULT_MIN_SPLIT, ranges) else null
                } else null
                val planner = restored ?: SegmentPlanner(totalBytes, dynamicSegmentationEnabled = request.dynamicSegmentation)
                planners[id] = planner
                val workerCounter = AtomicInteger(0)
                val channel = raf.channel
                updateRecord(id) { it.copy(status = DownloadStatus.DOWNLOADING, totalBytes = totalBytes) }

                kotlinx.coroutines.coroutineScope {
                    val workers = (1..maxSegs).map {
                        async(Dispatchers.IO) {
                            val workerId = workerCounter.incrementAndGet()
                            while (true) {
                                val assignment = planner.assign(workerId, nowMs = System.currentTimeMillis()) ?: break
                                try {
                                    val t0 = System.currentTimeMillis()
                                    val rangeHeader = "bytes=${assignment.from}-${assignment.to - 1}"
                                    val req = buildGetOrPostRequest(currentUrl, headers, request, rangeHeader)
                                    client.newCall(req).execute().use { resp ->
                                        if (resp.code == 200) {
                                            // A 200 body starts at byte 0. Writing it at a segment offset would corrupt the file.
                                            throw RangeIgnoredException("Server ignored Range requests (HTTP 200)")
                                        }
                                        if (resp.code != 206) httpError(resp)
                                        planner.recordTtfbSample(System.currentTimeMillis() - t0)
                                        val stream = resp.body.byteStream()
                                        var pos = assignment.from
                                        val buf = ByteArray(ioBufferBytes)
                                        while (pos < assignment.to) {
                                            val read = stream.read(buf)
                                            if (read <= 0) break
                                            val claim = planner.claim(workerId, pos, read.toLong())
                                            if (claim.lost || claim.granted <= 0) break
                                            val toWrite = claim.granted.toInt()
                                            limiter.acquire(toWrite)
                                            val bb = ByteBuffer.wrap(buf, 0, toWrite)
                                            synchronized(channel) {
                                                channel.position(pos)
                                                while (bb.hasRemaining()) channel.write(bb)
                                            }
                                            planner.commit(workerId, pos, toWrite.toLong())
                                            pos += toWrite
                                            sessionBytesReceived.addAndGet(toWrite.toLong())
                                            if (request.sessionDataLimitBytes > 0 && sessionBytesReceived.get() > request.sessionDataLimitBytes) {
                                                error("Session data limit reached")
                                            }
                                            val totalDone = planner.downloadedBytes()
                                            reportProgress(totalDone)
                                            if (claim.reachedBoundary) break
                                        }
                                    }
                                } finally {
                                    planner.release(workerId)
                                }
                            }
                        }
                    }
                    workers.awaitAll()
                }
                if (!planner.isComplete()) error("Incomplete segmented transfer")
            }
        } finally {
            raf.close()
            planners.remove(id)
        }

        var actualChecksum = ""
        if (request.expectedChecksum.isNotBlank()) {
            val actual = computeChecksum(partFile, request.checksumAlgorithm)
            actualChecksum = actual
            if (!actual.equals(request.expectedChecksum.trim(), ignoreCase = true)) {
                error("Checksum mismatch (${request.checksumAlgorithm}): expected ${request.expectedChecksum}, got $actual")
            }
        }

        val desiredName = if (request.enableSemanticNaming) {
            runCatching {
                val header = ByteArray(FileNaming.MAGIC_HEADER_SIZE)
                val read = partFile.inputStream().use { it.read(header) }
                val magic = if (read > 0) header.copyOf(read) else header
                FileNaming.resolveSemanticFilename(initialTarget.name, request.pageTitle, magic)
            }.getOrDefault(initialTarget.name).ifBlank { initialTarget.name }
        } else initialTarget.name
        val finalSize = partFile.length()
        val completed = finalizeCompletedFile(
            partFile,
            DownloadCategories.safeSuggestedFilename(desiredName),
            request
        )
        updateRecord(id) {
            it.copy(
                status = DownloadStatus.COMPLETED,
                targetPath = completed.targetPath,
                displayName = completed.displayName,
                completedBytes = finalSize,
                totalBytes = finalSize,
                speedBytesPerSec = 0.0,
                errorMessage = "",
                completedAtMs = System.currentTimeMillis(),
                actualChecksum = actualChecksum,
                mimeType = it.mimeType.ifBlank { finalProbe.mimeType },
                httpStatusCode = if (finalProbe.statusCode > 0) finalProbe.statusCode else it.httpStatusCode
            )
        }
        launchPostDownloadIntent(request.completionIntentPackage, completed.targetPath, completed.displayName)
    }

    private data class CompletedTarget(val targetPath: String, val displayName: String)

    /**
     * Finalizes a completed local file. With a SAF folder selected, the file is
     * streamed to the selected directory and the local staging file is deleted.
     * Without SAF, the existing app-folder and MediaStore path is kept.
     */
    private fun finalizeCompletedFile(
        sourceFile: File,
        desiredName: String,
        request: DownloadRequest
    ): CompletedTarget {
        val ctx = appContext
        val safeDesired = DownloadCategories.safeSuggestedFilename(desiredName.ifBlank { sourceFile.name })
        if (downloadTreeUri.isNotBlank()) {
            if (ctx == null) error(DownloadFolderAccess.FOLDER_UNAVAILABLE_MESSAGE)
            val categoryFolder = if (categorizeByType) {
                DownloadCategoryResolver.resolveCategory(safeDesired)
            } else null
            val published = DownloadFolderAccess.publishFile(
                ctx,
                downloadTreeUri,
                sourceFile,
                safeDesired,
                request.fileConflictPolicy,
                categorySubfolder = categoryFolder
            ).getOrElse { throw it }
            sourceFile.delete()
            cleanupStagingDir(sourceFile)
            return CompletedTarget(published.uri.toString(), published.displayName)
        }
        val desiredFile = File(sourceFile.parentFile ?: defaultDownloadDir, safeDesired)
        val finalTarget = resolveTargetFileWithConflictPolicy(desiredFile, request.fileConflictPolicy)
        if (sourceFile.canonicalPath != finalTarget.canonicalPath) {
            if (!sourceFile.renameTo(finalTarget)) {
                sourceFile.copyTo(finalTarget, overwrite = true)
                sourceFile.delete()
            }
        }
        val publishedUri = publishToMediaStoreIfNeeded(finalTarget)
        if (publishedUri != null) finalTarget.delete()
        return CompletedTarget(publishedUri ?: finalTarget.absolutePath, finalTarget.name)
    }

    private fun launchPostDownloadIntent(packageName: String, targetPath: String, displayName: String) {
        val pkg = packageName.trim()
        val ctx = appContext ?: return
        if (pkg.isEmpty()) return
        runCatching {
            val uri = when {
                targetPath.startsWith("content://") -> android.net.Uri.parse(targetPath)
                else -> DownloadFileActions.contentUriForPath(ctx, targetPath).getOrNull() ?: return@runCatching
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, DownloadCategories.mimeTypeForName(displayName.ifBlank { File(targetPath).name }))
                setPackage(pkg)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(intent)
        }
    }

    private fun stagingTargetFile(id: String, request: DownloadRequest): File {
        val leafHint = if (request.targetPath.isNotBlank() && !request.targetPath.startsWith("content://")) {
            File(request.targetPath).name
        } else {
            request.url.substringAfterLast('/').substringBefore('?').ifBlank { "download.bin" }
        }
        val leaf = DownloadCategories.safeSuggestedFilename(leafHint)
        val dir = File(defaultDownloadDir, ".skink_staging/$id").apply { mkdirs() }
        return File(dir, leaf)
    }

    private fun cleanupStagingDir(file: File) {
        val parent = file.parentFile ?: return
        if (parent.parentFile?.name == ".skink_staging" && parent.list().isNullOrEmpty()) {
            parent.delete()
        }
    }

    private fun httpError(resp: Response): Nothing {
        val retryAfter = RetryPolicy.retryAfterMillis(resp.header("Retry-After"))
        error("HTTP ${resp.code}" + if (retryAfter > 0) " retry-after-ms=$retryAfter" else "")
    }

    private fun deleteTargetPath(path: String) {
        if (path.startsWith("content://")) {
            appContext?.let { DownloadFolderAccess.deleteDocument(it, path) }
        } else {
            File(path).delete()
        }
    }

    private data class ProbeResult(
        val totalBytes: Long = -1L,
        val rangeSupported: Boolean = false,
        val entityTag: String = "",
        val lastModified: String = "",
        val expiredOrInterstitial: Boolean = false,
        val statusCode: Int = 0,
        val mimeType: String = "",
        val serverFileName: String = ""
    )

    private fun probeRemote(client: OkHttpClient, url: String, headers: Map<String, String>, reqSpec: DownloadRequest): ProbeResult {
        if (reqSpec.httpMethod.equals("POST", true)) return ProbeResult()
        val headReq = Request.Builder().url(url).head().apply {
            BrowserCamouflage.buildOrderedHeaders(headers, BrowserCamouflage.Profile.AUTO).forEach { (k, v) -> header(k, v) }
            if (reqSpec.username.isNotEmpty()) header("Authorization", Credentials.basic(reqSpec.username, reqSpec.password))
            tag(DownloadHttpClients.RedirectTag::class.java, DownloadHttpClients.RedirectTag(url, reqSpec.maximumRedirects))
        }.build()
        runCatching {
            client.newCall(headReq).execute().use { resp ->
                if (resp.code in listOf(401, 403, 410)) {
                    return ProbeResult(expiredOrInterstitial = true)
                }
                val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val acceptRanges = resp.header("Accept-Ranges")?.contains("bytes", true) == true
                if (len > 0 && acceptRanges) {
                    return ProbeResult(
                        totalBytes = len,
                        rangeSupported = true,
                        entityTag = resp.header("ETag").orEmpty(),
                        lastModified = resp.header("Last-Modified").orEmpty(),
                        statusCode = resp.code,
                        mimeType = resp.header("Content-Type").orEmpty().substringBefore(';').trim(),
                        serverFileName = FileNaming.contentDispositionFilename(resp.header("Content-Disposition").orEmpty())
                    )
                }
            }
        }

        // Fallback: 1-byte GET Range probe
        val rangeReq = buildGetOrPostRequest(url, headers, reqSpec, "bytes=0-0")
        return runCatching {
            client.newCall(rangeReq).execute().use { resp ->
                val ct = resp.header("Content-Type").orEmpty()
                if (resp.code in listOf(401, 403, 410) || ct.contains("text/html", true)) {
                    return@use ProbeResult(expiredOrInterstitial = true)
                }
                val cr = resp.header("Content-Range").orEmpty()
                val totalFromRange = cr.substringAfter('/', "").toLongOrNull() ?: -1L
                val cl = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                ProbeResult(
                    totalBytes = if (totalFromRange > 0) totalFromRange else cl,
                    rangeSupported = resp.code == 206,
                    entityTag = resp.header("ETag").orEmpty(),
                    lastModified = resp.header("Last-Modified").orEmpty(),
                    statusCode = resp.code,
                    mimeType = ct.substringBefore(';').trim(),
                    serverFileName = FileNaming.contentDispositionFilename(resp.header("Content-Disposition").orEmpty())
                )
            }
        }.getOrDefault(ProbeResult())
    }

    private fun buildGetOrPostRequest(
        url: String,
        headers: Map<String, String>,
        reqSpec: DownloadRequest,
        rangeHeader: String?
    ): Request {
        val builder = Request.Builder().url(url)
        BrowserCamouflage.buildOrderedHeaders(headers, BrowserCamouflage.parseProfile(reqSpec.browserTlsProfile))
            .forEach { (k, v) -> builder.header(k, v) }
        if (!rangeHeader.isNullOrBlank()) builder.header("Range", rangeHeader)
        if (reqSpec.username.isNotEmpty()) {
            builder.header("Authorization", Credentials.basic(reqSpec.username, reqSpec.password))
        }
        builder.tag(DownloadHttpClients.RedirectTag::class.java, DownloadHttpClients.RedirectTag(url, reqSpec.maximumRedirects))
        if (reqSpec.httpMethod.equals("POST", true)) {
            builder.post(reqSpec.requestBody.toRequestBody(null))
        } else {
            builder.get()
        }
        return builder.build()
    }

    private fun buildHttpClient(request: DownloadRequest): OkHttpClient =
        DownloadHttpClients.build(
            proxyUrl = request.proxyUrl.ifBlank { defaultProxyUrl },
            dohUrl = request.dohUrl.ifBlank { defaultDohUrl },
            allowPrivateNetworkRedirects = request.allowPrivateNetworkRedirects,
            insecureSkipSslVerification = request.insecureSkipSslVerification,
            connectTimeoutSeconds = request.connectTimeoutSeconds.toLong(),
            readTimeoutSeconds = request.lowSpeedTimeoutSeconds.toLong(),
            perHostConnectionLimit = request.perHostConnectionLimit
        )

    private fun executeSimple(
        client: OkHttpClient,
        url: String,
        headers: Map<String, String>,
        method: String,
        body: String?
    ): SiteHttpResponse {
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        if (method.equals("POST", true)) builder.post((body ?: "").toByteArray().toRequestBody(null))
        else builder.get()
        return client.newCall(builder.build()).execute().use { resp ->
            SiteHttpResponse(
                statusCode = resp.code,
                finalUrl = resp.request.url.toString(),
                contentType = resp.header("Content-Type").orEmpty(),
                locationHeader = resp.header("Location").orEmpty(),
                body = resp.body.string()
            )
        }
    }

    private fun publishToMediaStoreIfNeeded(file: File): String? {
        val ctx = appContext ?: return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, DownloadCategories.mimeTypeForName(file.name))
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { it.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        }.getOrNull()
    }

    private fun checkDiskSpace(dir: File, neededBytes: Long) {
        dir.mkdirs()
        val stat = StatFs(dir.absolutePath)
        if (stat.availableBytes < neededBytes) {
            error("Insufficient disk space (${stat.availableBytes} < $neededBytes)")
        }
    }

    private fun resolveTargetFile(request: DownloadRequest): File {
        if (request.targetPath.isNotBlank()) return File(request.targetPath)
        val leaf = DownloadCategories.safeSuggestedFilename(
            request.url.substringAfterLast('/').substringBefore('?').ifBlank { "download.bin" }
        )
        return File(defaultDownloadDir, leaf)
    }

    private fun resolveTargetFileWithConflictPolicy(target: File, policy: FileConflictPolicy): File {
        if (!target.exists()) return target
        return when (policy) {
            FileConflictPolicy.OVERWRITE -> target
            FileConflictPolicy.SKIP -> error("File already exists (Skip policy): ${target.name}")
            FileConflictPolicy.AUTO_RENAME -> {
                val parent = target.parentFile ?: defaultDownloadDir
                val name = target.name
                val dot = name.lastIndexOf('.')
                val base = if (dot > 0) name.substring(0, dot) else name
                val ext = if (dot > 0) name.substring(dot) else ""
                var idx = 1
                var candidate = File(parent, "$base ($idx)$ext")
                while (candidate.exists()) {
                    idx++
                    candidate = File(parent, "$base ($idx)$ext")
                }
                candidate
            }
        }
    }

    private fun computeChecksum(file: File, algorithm: String): String {
        val algoName = when (algorithm.lowercase()) {
            "md5" -> "MD5"
            "sha1", "sha-1" -> "SHA-1"
            "sha512", "sha-512" -> "SHA-512"
            else -> "SHA-256"
        }
        val md = MessageDigest.getInstance(algoName)
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun upsertRecord(record: DownloadRecord) {
        val target = if (record.request.isPrivateTab) _privateRecords else _records
        target.update { list -> list.upsertUnique(record) }
        assertUniqueIds(_records.value, _privateRecords.value)
        dirty = true
        if (record.request.isPrivateTab) return
        flushRecords()
    }

    private fun updateRecord(id: String, transform: (DownloadRecord) -> DownloadRecord) {
        val before = findRecord(id)
        fun apply(list: List<DownloadRecord>): List<DownloadRecord> {
            val current = list.firstOrNull { it.id == id } ?: return list
            val transformed = transform(current)
            // The metered-pause mark only applies while the record is paused.
            val cleared = if (transformed.status != DownloadStatus.PAUSED) {
                transformed.copy(pausedByMetered = false)
            } else transformed
            val updated = cleared.copy(updatedAtMs = System.currentTimeMillis())
            return list.upsertUnique(updated)
        }
        _records.update { apply(it) }
        _privateRecords.update { apply(it) }
        assertUniqueIds(_records.value, _privateRecords.value)
        dirty = true
        val after = findRecord(id)
        if (after != null && (after.status != before?.status || after.errorMessage != before?.errorMessage)) {
            flushRecords()
        }
    }

    private fun List<DownloadRecord>.upsertUnique(record: DownloadRecord): List<DownloadRecord> {
        val existingIndex = indexOfFirst { it.id == record.id }
        val cleaned = filterNot { it.id == record.id }
        if (existingIndex < 0) return listOf(record) + cleaned
        return cleaned.toMutableList().apply {
            add(existingIndex.coerceIn(0, size), record)
        }
    }

    private fun assertUniqueIds(vararg lists: List<DownloadRecord>) {
        if (!org.skink.browser.BuildConfig.DEBUG) return
        val seen = HashSet<String>()
        for (list in lists) {
            for (record in list) {
                check(record.id.isNotBlank() && seen.add(record.id)) {
                    "Duplicate or blank download record id: ${record.id}"
                }
            }
        }
    }

    /** A server answered a ranged request with HTTP 200, so segment offsets are not valid. */
    internal class RangeIgnoredException(message: String) : java.io.IOException(message)

    companion object {
        const val DEFAULT_BUFFER_BYTES = 64 * 1024
        const val LOW_MEMORY_BUFFER_BYTES = 8 * 1024

        fun parseProxy(raw: String): Proxy? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val uri = runCatching { URI(if (trimmed.contains("://")) trimmed else "http://$trimmed") }.getOrNull() ?: return null
            val host = uri.host ?: return null
            val scheme = uri.scheme.orEmpty().lowercase()
            val type = if (scheme.startsWith("socks")) Proxy.Type.SOCKS else Proxy.Type.HTTP
            val port = if (uri.port > 0) uri.port else if (type == Proxy.Type.SOCKS) 1080 else 8080
            return Proxy(type, InetSocketAddress(host, port))
        }

        /** HLS streams need a container extension so FFmpeg remuxing and playback work. */
        fun hlsTargetFile(target: File): File {
            val ext = target.extension.lowercase()
            if (ext in setOf("mp4", "mkv", "mov", "webm", "ts")) return target
            val base = if (target.name.contains('.')) target.name.substringBeforeLast('.') else target.name
            return File(target.parentFile, "${base.ifBlank { "stream" }}.ts")
        }
    }
}
