package org.skink.browser.downloads

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Multi-threaded HLS/M3U8 downloader with AES-128-CBC decryption, resume, and
 * lossless LGPL FFmpeg remuxing (with direct TS concatenation fallback).
 */
class HlsDownloader(private val http: OkHttpClient) {
    private val keyCache = ConcurrentHashMap<String, ByteArray>()
    private val paused = AtomicBoolean(false)
    private val canceled = AtomicBoolean(false)

    fun pause() = paused.set(true)
    fun resume() = paused.set(false)
    fun cancel() = canceled.set(true)

    suspend fun download(
        playlistUrl: String,
        targetFile: File,
        stagingDir: File,
        headers: Map<String, String> = emptyMap(),
        concurrency: Int = 4,
        onProgress: (downloadedBytes: Long, totalSegments: Int, completedSegments: Int) -> Unit
    ): Result<File> = coroutineScope {
        runCatching {
            stagingDir.mkdirs()
            val playlistText = fetchText(playlistUrl, headers)
            var parsed = HlsPlaylistParser.parse(playlistText, playlistUrl)
            if (parsed.hasUnsupportedDrm) error(parsed.drmReason)

            if (parsed.isMaster) {
                val best = parsed.variants.firstOrNull() ?: error("No HLS variants found")
                val variantText = fetchText(best.uri, headers)
                parsed = HlsPlaylistParser.parse(variantText, best.uri)
                if (parsed.hasUnsupportedDrm) error(parsed.drmReason)
            }

            val segments = parsed.segments
            if (segments.isEmpty()) error("HLS playlist contains 0 segments")

            val sem = Semaphore(concurrency.coerceIn(1, 8))
            val bytesDone = AtomicLong(0L)
            val completedCount = AtomicLong(0L)

            // EXT-X-MAP init segments (fMP4) are fetched once per distinct URI.
            val initByUri = segments.map { it.initSegmentUri }
                .filter { it.isNotBlank() }
                .distinct()
                .mapIndexed { index, uri ->
                    val initFile = File(stagingDir, "init_%04d.mp4".format(index))
                    if (!initFile.exists() || initFile.length() == 0L) {
                        initFile.writeBytes(fetchBytes(uri, headers))
                    }
                    uri to initFile
                }
                .toMap()

            val chunkFiles = segments.map { seg ->
                async(Dispatchers.IO) {
                    sem.withPermit {
                        while (paused.get() && !canceled.get()) {
                            if (!currentCoroutineContext().isActive) {
                                throw CancellationException("HLS download cancelled")
                            }
                            delay(150)
                        }
                        if (canceled.get()) error("Canceled")
                        currentCoroutineContext().ensureActive()

                        val chunkFile = File(stagingDir, "seg_%06d.ts".format(seg.index))
                        if (!chunkFile.exists() || chunkFile.length() == 0L) {
                            val raw = fetchBytes(seg.uri, headers, seg.byteRangeOffset, seg.byteRangeLength)
                            val finalBytes = if (seg.key.method.equals("AES-128", ignoreCase = true) && seg.key.uri.isNotEmpty()) {
                                val key = keyCache.getOrPut(seg.key.uri) { fetchBytes(seg.key.uri, headers) }
                                decryptAes128(raw, key, seg.key.ivHex, seg.index)
                            } else raw
                            chunkFile.writeBytes(finalBytes)
                        }
                        val done = bytesDone.addAndGet(chunkFile.length())
                        val cnt = completedCount.incrementAndGet().toInt()
                        onProgress(done, segments.size, cnt)
                        chunkFile
                    }
                }
            }.awaitAll()

            // Media segments in playlist order, with any init segment placed before the
            // first segment that uses it (a new init may appear after a discontinuity).
            val orderedChunks = mutableListOf<File>()
            var currentInit = ""
            segments.forEachIndexed { index, segment ->
                if (segment.initSegmentUri.isNotBlank() && segment.initSegmentUri != currentInit) {
                    initByUri[segment.initSegmentUri]?.let { orderedChunks.add(it) }
                    currentInit = segment.initSegmentUri
                }
                orderedChunks.add(chunkFiles[index])
            }

            val concatFile = File(stagingDir, "concat.txt")
            concatFile.writeText(
                buildString {
                    appendLine("ffconcat version 1.0")
                    orderedChunks.forEach { appendLine("file '${it.name}'") }
                }
            )

            targetFile.parentFile?.mkdirs()
            val faststart = targetFile.extension.equals("mp4", true) || targetFile.extension.equals("mov", true)
            val remuxCode = runCatching {
                NativeRemuxer.remuxSafe(concatFile.absolutePath, null, targetFile.absolutePath, faststart)
            }.getOrDefault(-1)

            if (remuxCode != 0 || !targetFile.exists() || targetFile.length() == 0L) {
                // Direct binary concatenation fallback (standard for MPEG-TS)
                targetFile.outputStream().use { out ->
                    orderedChunks.forEach { chunk ->
                        chunk.inputStream().use { it.copyTo(out) }
                    }
                }
            }
            stagingDir.deleteRecursively()
            targetFile
        }
    }

    private fun fetchText(url: String, headers: Map<String, String>): String =
        String(fetchBytes(url, headers), Charsets.UTF_8)

    private fun fetchBytes(
        url: String,
        headers: Map<String, String>,
        offset: Long = -1L,
        length: Long = -1L
    ): ByteArray {
        val req = Request.Builder().url(url).apply {
            BrowserCamouflage.buildOrderedHeaders(headers, BrowserCamouflage.Profile.AUTO)
                .forEach { (k, v) -> header(k, v) }
            if (offset >= 0 && length > 0) {
                header("Range", "bytes=$offset-${offset + length - 1}")
            }
        }.build()
        return http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} fetching $url")
            resp.body.bytes()
        }
    }

    private fun decryptAes128(data: ByteArray, key: ByteArray, ivHex: String, seqIndex: Int): ByteArray {
        val iv = if (ivHex.length == 32) {
            ivHex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        } else {
            ByteArray(16).apply {
                this[12] = ((seqIndex ushr 24) and 0xFF).toByte()
                this[13] = ((seqIndex ushr 16) and 0xFF).toByte()
                this[14] = ((seqIndex ushr 8) and 0xFF).toByte()
                this[15] = (seqIndex and 0xFF).toByte()
            }
        }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(data)
    }
}
