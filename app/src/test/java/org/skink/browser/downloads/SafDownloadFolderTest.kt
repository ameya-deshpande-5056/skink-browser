package org.skink.browser.downloads

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Environment
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import org.robolectric.shadows.ShadowStatFs
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SafDownloadFolderTest {

    private lateinit var app: Application
    private lateinit var rootDir: File
    private lateinit var provider: FakeSafProvider
    private val scopes = mutableListOf<CoroutineScope>()
    private val tempDirs = mutableListOf<File>()
    private var server: HttpServer? = null

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        ShadowContentResolver.reset()
        rootDir = createTempDir("saf_root")
        provider = FakeSafProvider.install(app, rootDir)
        grantTreePermission()
    }

    @After
    fun tearDown() {
        server?.stop(0)
        scopes.forEach { it.cancel() }
        tempDirs.forEach { it.deleteRecursively() }
        rootDir.deleteRecursively()
        ShadowStatFs.reset()
        ShadowContentResolver.reset()
    }

    private fun grantTreePermission() {
        app.contentResolver.takePersistableUriPermission(
            provider.treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
    }

    private fun createTempDir(prefix: String): File =
        Files.createTempDirectory(prefix).toFile().also { tempDirs.add(it) }

    private fun sourceFile(name: String, content: ByteArray): File =
        File(createTempDir("saf_source"), name).apply { writeBytes(content) }

    private fun newScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes.add(it) }

    private fun engine(): DownloadEngine {
        val staging = File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "saf_staging_base").apply { mkdirs() }
        ShadowStatFs.registerStats(staging, 1_000_000, 900_000, 900_000)
        return DownloadEngine(staging, newScope(), app).also {
            it.setDownloadTreeUri(provider.treeUri.toString())
        }
    }

    private fun awaitCompleted(engine: DownloadEngine, ids: List<String>, timeoutMs: Long = 10_000) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val records = engine.allRecords().filter { it.id in ids }
            if (records.size == ids.size && records.all { it.status == DownloadStatus.COMPLETED }) return
            val failed = records.firstOrNull { it.status == DownloadStatus.FAILED }
            if (failed != null) error("Download failed: ${failed.errorMessage}")
            Thread.sleep(25)
        }
        error("Timed out waiting for downloads: ${engine.allRecords().map { it.id to it.status }}")
    }

    @Test
    fun permissionIsPersistedAndRevocationIsReported() {
        assertTrue(DownloadFolderAccess.hasPersistedWritePermission(app, provider.treeUri.toString()))
        assertTrue(DownloadFolderAccess.isTreeUsable(app, provider.treeUri.toString()))
        val ready = DownloadFolderAccess.locationInfo(
            app,
            provider.treeUri.toString(),
            "",
            "/fallback"
        )
        assertEquals(DownloadFolderAccess.AccessStatus.SAF_READY, ready.status)
        assertEquals("Downloads", ready.label)

        DownloadFolderAccess.releasePersistablePermission(app, provider.treeUri.toString())
        assertFalse(DownloadFolderAccess.hasPersistedWritePermission(app, provider.treeUri.toString()))
        val lost = DownloadFolderAccess.locationInfo(
            app,
            provider.treeUri.toString(),
            "Downloads",
            "/fallback"
        )
        assertEquals(DownloadFolderAccess.AccessStatus.ACCESS_LOST, lost.status)
        assertTrue(lost.accessLost)

        val source = sourceFile("doc.pdf", "abc".toByteArray())
        val publish = DownloadFolderAccess.publishFile(
            app,
            provider.treeUri.toString(),
            source,
            "doc.pdf",
            FileConflictPolicy.AUTO_RENAME
        )
        assertTrue(publish.isFailure)
        assertEquals(DownloadFolderAccess.ACCESS_LOST_MESSAGE, publish.exceptionOrNull()?.message)

        // Re-granting permission but losing the folder itself is also treated as unavailable.
        grantTreePermission()
        provider.deleteRootForTest()
        assertFalse(DownloadFolderAccess.isTreeUsable(app, provider.treeUri.toString()))
        provider.addRootBack()
        assertTrue(DownloadFolderAccess.isTreeUsable(app, provider.treeUri.toString()))
    }

    @Test
    fun publishHandlesConflictsAndPreservesNamesAndBytes() {
        val content = ByteArray(256 * 1024) { (it % 251).toByte() }
        val source = sourceFile("report.pdf", content)
        val tree = provider.treeUri.toString()

        val first = DownloadFolderAccess.publishFile(
            app, tree, source, "report.pdf", FileConflictPolicy.AUTO_RENAME
        ).getOrThrow()
        assertEquals("report.pdf", first.displayName)
        assertEquals(listOf("report.pdf"), provider.names())
        assertTrue(content.contentEquals(provider.contentsOf("report.pdf")))

        val secondSource = sourceFile("report.pdf", "new content".toByteArray())
        val second = DownloadFolderAccess.publishFile(
            app, tree, secondSource, "report.pdf", FileConflictPolicy.AUTO_RENAME
        ).getOrThrow()
        assertEquals("report (1).pdf", second.displayName)
        assertEquals(listOf("report (1).pdf", "report.pdf"), provider.names())
        assertEquals("new content", provider.contentsOf("report (1).pdf")?.decodeToString())

        val skipped = DownloadFolderAccess.publishFile(
            app, tree, secondSource, "report.pdf", FileConflictPolicy.SKIP
        )
        assertTrue(skipped.isFailure)
        assertTrue(content.contentEquals(provider.contentsOf("report.pdf")))

        val overwriteSource = sourceFile("report.pdf", "overwritten".toByteArray())
        val overwritten = DownloadFolderAccess.publishFile(
            app, tree, overwriteSource, "report.pdf", FileConflictPolicy.OVERWRITE
        ).getOrThrow()
        assertEquals("report.pdf", overwritten.displayName)
        assertEquals("overwritten", provider.contentsOf("report.pdf")?.decodeToString())
        assertEquals(2, provider.names().size)
    }

    @Test
    fun renameDeleteAndShareUseContentUris() {
        val source = sourceFile("video.mp4", "video-bytes".toByteArray())
        val published = DownloadFolderAccess.publishFile(
            app,
            provider.treeUri.toString(),
            source,
            "video.mp4",
            FileConflictPolicy.AUTO_RENAME
        ).getOrThrow()

        val renamed = DownloadFolderAccess.renameDocument(
            app,
            published.uri.toString(),
            "clip",
            "video.mp4"
        ).getOrThrow()
        assertEquals(listOf("clip.mp4"), provider.names())
        assertTrue(renamed.startsWith("content://"))

        val openIntent = DownloadFileActions.openIntent(app, published.uri.toString(), "clip.mp4").getOrThrow()
        assertEquals(Intent.ACTION_VIEW, openIntent.action)
        assertEquals("video/mp4", openIntent.type)
        assertEquals(FakeSafProvider.AUTHORITY, openIntent.data?.authority)
        assertEquals(published.uri, openIntent.data)
        assertTrue(openIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)

        val shareIntent = DownloadFileActions.shareIntent(
            app,
            "https://example.com/video.mp4",
            published.uri.toString(),
            "clip.mp4"
        ).getOrThrow()
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("video/mp4", shareIntent.type)
        @Suppress("DEPRECATION")
        assertEquals(published.uri, shareIntent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        assertTrue(shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)

        DownloadFolderAccess.deleteDocument(app, published.uri.toString()).getOrThrow()
        assertTrue(provider.names().isEmpty())
        assertTrue(DownloadFolderAccess.deleteDocument(app, published.uri.toString()).isFailure)
    }

    @Test
    fun enginePublishesRenamesAndDeletesSafFiles() {
        val engine = engine()
        val source = sourceFile("archive.zip", "zip-data".toByteArray())
        val id = engine.importLocalFile(source, "archive.zip", "https://example.com/archive.zip", "Archive", false)
        assertEquals(DownloadStatus.COMPLETED, engine.allRecords().single().status)
        assertEquals(listOf("archive.zip"), provider.names())
        assertTrue(engine.allRecords().single().targetPath.startsWith("content://"))
        assertFalse(source.exists())

        assertTrue(engine.renameRecord(id, "renamed").isSuccess)
        assertEquals(listOf("renamed.zip"), provider.names())
        assertEquals("renamed.zip", engine.allRecords().single().displayName)
        assertEquals("zip-data", provider.contentsOf("renamed.zip")?.decodeToString())

        engine.removeRecord(id, deleteFile = true)
        assertTrue(provider.names().isEmpty())
        assertTrue(engine.allRecords().isEmpty())
    }

    @Test
    fun engineDownloadsConcurrentFilesAndResumesPausedSafDownload() {
        val payloadA = ByteArray(400 * 1024) { (it % 239).toByte() }
        val payloadB = ByteArray(120 * 1024) { (it % 113).toByte() }
        val slowPayload = ByteArray(1200 * 1024) { (it % 97).toByte() }
        val requestCount = AtomicInteger(0)
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
            createContext("/a.bin") { exchange ->
                serveBytes(exchange, payloadA, requestCount)
            }
            createContext("/b.bin") { exchange ->
                serveBytes(exchange, payloadB, requestCount)
            }
            createContext("/slow.bin") { exchange ->
                serveBytes(exchange, slowPayload, requestCount, chunkDelayMs = 25, chunkSize = 8 * 1024)
            }
            executor = Executors.newCachedThreadPool()
            start()
        }
        val base = "http://127.0.0.1:${server!!.address.port}"
        val engine = engine()

        val idA = engine.enqueue(
            DownloadRequest(url = "$base/a.bin", targetPath = "a.bin", allowPrivateNetworkRedirects = true)
        )
        val idB = engine.enqueue(
            DownloadRequest(url = "$base/b.bin", targetPath = "b.bin", allowPrivateNetworkRedirects = true)
        )
        awaitCompleted(engine, listOf(idA, idB))
        assertEquals(listOf("a.bin", "b.bin"), provider.names())
        assertTrue(payloadA.contentEquals(provider.contentsOf("a.bin")))
        assertTrue(payloadB.contentEquals(provider.contentsOf("b.bin")))
        val recA = engine.allRecords().first { it.id == idA }
        assertTrue(recA.targetPath.startsWith("content://"))
        assertEquals(0, File(engine.downloadDirectory(), ".skink_staging/$idA").list()?.size ?: 0)

        val idSlow = engine.enqueue(
            DownloadRequest(url = "$base/slow.bin", targetPath = "slow.bin", allowPrivateNetworkRedirects = true)
        )
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            val rec = engine.allRecords().first { it.id == idSlow }
            if (rec.completedBytes > 32 * 1024) break
            Thread.sleep(10)
        }
        engine.pause(idSlow)
        Thread.sleep(100)
        assertEquals(
            DownloadStatus.PAUSED,
            engine.allRecords().first { it.id == idSlow }.status
        )
        assertFalse(provider.names().contains("slow.bin"))
        val paused = engine.allRecords().first { it.id == idSlow }
        engine.enqueue(paused.request.copy(existingId = idSlow))
        awaitCompleted(engine, listOf(idSlow), timeoutMs = 20_000)
        assertTrue(slowPayload.contentEquals(provider.contentsOf("slow.bin")))
        assertTrue(requestCount.get() >= 3)
    }

    private fun serveBytes(
        exchange: com.sun.net.httpserver.HttpExchange,
        bytes: ByteArray,
        requestCount: AtomicInteger,
        chunkSize: Int = 32 * 1024,
        chunkDelayMs: Long = 0
    ) {
        requestCount.incrementAndGet()
        val range = exchange.requestHeaders.getFirst("Range")
        if (exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
            exchange.responseHeaders.add("Accept-Ranges", "bytes")
            exchange.responseHeaders.add("Content-Type", "application/octet-stream")
            exchange.responseHeaders.add("Content-Length", bytes.size.toString())
            exchange.sendResponseHeaders(200, -1)
            exchange.close()
            return
        }
        var start = 0
        var end = bytes.size - 1
        var status = 200
        if (range != null && range.startsWith("bytes=")) {
            val parts = range.removePrefix("bytes=").split("-", limit = 2)
            start = parts.getOrNull(0)?.toIntOrNull() ?: 0
            end = parts.getOrNull(1)?.takeIf { it.isNotBlank() }?.toIntOrNull() ?: (bytes.size - 1)
            end = end.coerceAtMost(bytes.size - 1)
            status = 206
            exchange.responseHeaders.add("Content-Range", "bytes $start-$end/${bytes.size}")
        }
        val length = (end - start + 1).coerceAtLeast(0).toLong()
        exchange.responseHeaders.add("Accept-Ranges", "bytes")
        exchange.responseHeaders.add("Content-Type", "application/octet-stream")
        exchange.responseHeaders.add("Content-Length", length.toString())
        exchange.sendResponseHeaders(status, if (length == 0L) -1L else length)
        if (length == 0L || exchange.requestMethod.equals("HEAD", ignoreCase = true)) {
            exchange.close()
            return
        }
        try {
            exchange.responseBody.use { out ->
                var pos = start
                while (pos <= end) {
                    val count = minOf(chunkSize, end - pos + 1)
                    out.write(bytes, pos, count)
                    out.flush()
                    pos += count
                    if (chunkDelayMs > 0) Thread.sleep(chunkDelayMs)
                }
            }
        } catch (_: java.io.IOException) {
            // Client paused/canceled the connection.
        }
        exchange.close()
    }
}
