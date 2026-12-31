package org.skink.browser.downloads

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/**
 * Downloads DASH (.mpd) adaptive streams: picks the highest-bandwidth video and
 * compatible audio representations, fetches init + media segments, and losslessly
 * muxes them with the LGPL FFmpeg JNI remuxer.
 */
class DashDownloader(private val http: OkHttpClient = OkHttpClient()) {

    suspend fun download(
        manifestUrl: String,
        targetFile: File,
        stagingDir: File,
        headers: Map<String, String> = emptyMap(),
        concurrency: Int = 4,
        onProgress: (downloadedBytes: Long) -> Unit = {}
    ): Result<File> = coroutineScope {
        runCatching {
            stagingDir.mkdirs()
            val manifestText = fetchBytes(manifestUrl, headers).toString(Charsets.UTF_8)
            val manifest = DashManifestParser.parse(manifestText, manifestUrl)
            if (manifest.hasUnsupportedDrm) error(manifest.drmReason)
            val (video, audio) = DashManifestParser.selectTracks(manifest)
            if (video == null && audio == null) error("DASH manifest has no downloadable video or audio representation")

            val bytesDone = AtomicLong(0L)
            fun progress(n: Long) {
                onProgress(bytesDone.addAndGet(n))
            }

            val videoFile = video?.let { downloadRepresentation(it, File(stagingDir, "video"), headers, concurrency, ::progress) }
            val audioFile = audio?.let { downloadRepresentation(it, File(stagingDir, "audio"), headers, concurrency, ::progress) }
            DashManifestParser.selectSubtitles(manifest).take(3).forEachIndexed { idx, rep ->
                runCatching {
                    val subFile = downloadRepresentation(rep, File(stagingDir, "sub_$idx"), headers, concurrency, ::progress)
                    val ext = when {
                        rep.mimeType.contains("ttml", true) -> "ttml"
                        else -> "vtt"
                    }
                    val baseName = targetFile.nameWithoutExtension
                    val sidecar = File(targetFile.parentFile, "$baseName.${rep.id.ifBlank { idx.toString() }}.$ext")
                    subFile.copyTo(sidecar, overwrite = true)
                }
            }

            targetFile.parentFile?.mkdirs()
            val faststart = targetFile.extension.equals("mp4", true) || targetFile.extension.equals("mov", true)
            val singleInput = videoFile ?: audioFile ?: error("No media downloaded")
            val remuxCode = runCatching {
                NativeRemuxer.remuxSafe(singleInput.absolutePath, if (videoFile != null) audioFile?.absolutePath else null, targetFile.absolutePath, faststart)
            }.getOrDefault(-1)
            if (remuxCode != 0 || !targetFile.exists() || targetFile.length() == 0L) {
                if (audioFile != null && videoFile != null) {
                    error("FFmpeg remux failed for DASH streams (code $remuxCode)")
                }
                singleInput.copyTo(targetFile, overwrite = true)
            }
            stagingDir.deleteRecursively()
            targetFile
        }
    }

    private suspend fun downloadRepresentation(
        rep: DashRepresentation,
        dir: File,
        headers: Map<String, String>,
        concurrency: Int,
        onProgress: (Long) -> Unit
    ): File = coroutineScope {
        dir.mkdirs()
        if (rep.segments.isEmpty()) {
            require(rep.singleFileUrl.isNotBlank()) { "Representation ${rep.id} has no segments or BaseURL" }
            val out = File(dir, "stream.bin")
            fetchToFile(rep.singleFileUrl, headers, out)
            onProgress(out.length())
            return@coroutineScope out
        }
        val initFile = if (rep.initUrl.isNotBlank()) {
            File(dir, "init.bin").also { fetchToFile(rep.initUrl, headers, it) }
        } else null
        val sem = Semaphore(concurrency.coerceIn(1, 8))
        val segmentFiles = rep.segments.map { seg ->
            async(Dispatchers.IO) {
                sem.withPermit {
                    val out = File(dir, "seg_%06d.bin".format(seg.index))
                    if (!out.exists() || out.length() == 0L) {
                        fetchToFile(seg.uri, headers, out)
                        onProgress(out.length())
                    }
                    out
                }
            }
        }.awaitAll()

        val output = File(dir, "track.bin")
        output.outputStream().use { out ->
            initFile?.inputStream()?.use { it.copyTo(out) }
            segmentFiles.forEach { seg ->
                seg.inputStream().use { it.copyTo(out) }
            }
        }
        output
    }

    private fun fetchToFile(url: String, headers: Map<String, String>, dest: File) {
        val req = Request.Builder().url(url).apply {
            BrowserCamouflage.buildOrderedHeaders(headers, BrowserCamouflage.Profile.AUTO)
                .forEach { (k, v) -> header(k, v) }
        }.build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} fetching $url")
            dest.outputStream().use { out -> resp.body.byteStream().use { it.copyTo(out) } }
        }
    }

    private fun fetchBytes(url: String, headers: Map<String, String>): ByteArray {
        val req = Request.Builder().url(url).apply {
            BrowserCamouflage.buildOrderedHeaders(headers, BrowserCamouflage.Profile.AUTO)
                .forEach { (k, v) -> header(k, v) }
        }.build()
        return http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} fetching $url")
            resp.body.bytes()
        }
    }

    companion object {
        fun isDashUrl(url: String): Boolean {
            val path = runCatching { java.net.URI(url).path.orEmpty() }.getOrDefault(url.substringBefore('?'))
            return path.endsWith(".mpd", ignoreCase = true)
        }

        fun dashTargetFile(target: File): File {
            val ext = target.extension.lowercase()
            if (ext in setOf("mp4", "mkv", "webm", "mov")) return target
            val base = if (target.name.contains('.')) target.name.substringBeforeLast('.') else target.name
            return File(target.parentFile, "${base.ifBlank { "stream" }}.mp4")
        }
    }
}
