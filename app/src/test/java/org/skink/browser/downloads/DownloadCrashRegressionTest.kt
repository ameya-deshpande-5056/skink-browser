package org.skink.browser.downloads

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadCrashRegressionTest {

    private lateinit var app: Application
    private val scopes = mutableListOf<CoroutineScope>()
    private val tempDirs = mutableListOf<File>()

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication()
        File(app.filesDir, "skink_state").deleteRecursively()
        // FileProvider caches parsed roots per authority in a static map. Robolectric uses
        // a new temp external-files directory for each test, so clear that test-only cache.
        runCatching {
            val field = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            (field.get(null) as? MutableMap<*, *>)?.clear()
        }
    }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        tempDirs.forEach { it.deleteRecursively() }
        File(app.filesDir, "skink_state").deleteRecursively()
    }

    private fun newScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes.add(it) }

    private fun newTempDir(prefix: String): File =
        Files.createTempDirectory(prefix).toFile().also { tempDirs.add(it) }

    private fun downloadFile(name: String, content: String = "data"): File {
        val dir = File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)!!, "").apply { mkdirs() }
        return File(dir, name).apply { writeText(content) }
    }

    @Test
    fun fileProvider_resolvesExternalDownloadPathWithPackageAuthority() {
        val file = downloadFile("bbb_30fps.mpd")
        val uri = DownloadFileActions.contentUriForPath(app, file.absolutePath).getOrThrow()
        assertEquals("${app.packageName}.fileprovider", uri.authority)
        assertEquals("/download/bbb_30fps.mpd", uri.path)
        val provider = app.packageManager.resolveContentProvider(uri.authority!!, 0)
        assertNotNull(provider)
        assertEquals("androidx.core.content.FileProvider", provider!!.name)
    }

    @Test
    fun fileProvider_exposesOnlyRequiredRoots() {
        val internal = File(app.filesDir, "skink_state/private.json").apply {
            parentFile?.mkdirs()
            writeText("{}")
        }
        val cache = File(app.cacheDir, "not_updates.bin").apply { writeText("x") }
        assertTrue(DownloadFileActions.contentUriForPath(app, internal.absolutePath).isFailure)
        assertTrue(DownloadFileActions.contentUriForPath(app, cache.absolutePath).isFailure)

        val fallback = File(app.filesDir, "Downloads/fallback.bin").apply {
            parentFile?.mkdirs()
            writeText("x")
        }
        assertEquals(
            "/download_fallback/fallback.bin",
            DownloadFileActions.contentUriForPath(app, fallback.absolutePath).getOrThrow().path
        )
        val update = File(app.cacheDir, "updates/skink.apk").apply {
            parentFile?.mkdirs()
            writeText("apk")
        }
        assertEquals(
            "/updates/skink.apk",
            DownloadFileActions.contentUriForPath(app, update.absolutePath).getOrThrow().path
        )
    }

    @Test
    fun openingDownloadedFile_usesReadGrantAndMimeType() {
        val file = downloadFile("movie.mp4")
        val intent = DownloadFileActions.openIntent(app, file.absolutePath, "movie.mp4").getOrThrow()
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("video/mp4", intent.type)
        assertEquals("${app.packageName}.fileprovider", intent.data?.authority)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertNotNull(intent.clipData)

        assertTrue(DownloadFileActions.open(app, file.absolutePath, "movie.mp4").isSuccess)
        val chooser = shadowOf(app).nextStartedActivity
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val inner = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertEquals(Intent.ACTION_VIEW, inner?.action)
        assertEquals(file.name, File(inner!!.data!!.path!!).name)
    }

    @Test
    fun sharingDownloadedFile_streamsContentUri() {
        val file = downloadFile("report.pdf")
        val intent = DownloadFileActions.shareIntent(app, "https://example.com/report.pdf", file.absolutePath, "report.pdf").getOrThrow()
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("application/pdf", intent.type)
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertTrue(intent.hasExtra(Intent.EXTRA_STREAM))
        assertEquals("${app.packageName}.fileprovider", intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.authority)

        assertTrue(DownloadFileActions.share(app, "https://example.com/report.pdf", file.absolutePath, "report.pdf").isSuccess)
        val chooser = shadowOf(app).nextStartedActivity
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
    }

    @Test
    fun missingDownloadedFile_isHandledSafely() {
        val missing = File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "gone.mp4").absolutePath
        val open = DownloadFileActions.open(app, missing, "gone.mp4")
        assertTrue(open.isFailure)
        assertEquals("File no longer exists", open.exceptionOrNull()?.message)
        assertNull(shadowOf(app).nextStartedActivity)

        val share = DownloadFileActions.shareIntent(
            app,
            "https://example.com/gone.mp4",
            missing,
            "gone.mp4"
        ).getOrThrow()
        assertEquals(Intent.ACTION_SEND, share.action)
        assertEquals("text/plain", share.type)
        assertEquals("https://example.com/gone.mp4", share.getStringExtra(Intent.EXTRA_TEXT))
        assertFalse(share.hasExtra(Intent.EXTRA_STREAM))

        val missingContent = "content://${DownloadFileActions.authority(app)}/download/not-there.mp4"
        assertTrue(DownloadFileActions.contentUriForPath(app, missingContent).isFailure)
        assertTrue(DownloadFileActions.open(app, "https://example.com/gone.mp4", missing).isFailure)
    }

    @Test
    fun multipleDownloads_haveUniqueKeysAndSurviveRestart() {
        val dir = newTempDir("skink_multi")
        val store = DownloadStore(app)
        val scope1 = newScope()
        val engine1 = DownloadEngine(dir, scope1, store = store)
        val ids = (0 until 5).map { index ->
            val source = File(dir, "source_$index.bin").apply { writeText("file-$index") }
            engine1.importLocalFile(source, "download-$index.bin", "https://example.com/$index", "", false)
        }
        assertEquals(5, ids.toSet().size)
        assertEquals(5, engine1.records.value.size)
        assertUnique(engine1.records.value)

        val engine2 = DownloadEngine(dir, newScope(), store = store)
        assertEquals(ids.toSet(), engine2.records.value.map { it.id }.toSet())
        assertEquals(5, engine2.records.value.size)
        assertUnique(engine2.records.value)
    }

    @Test
    fun updatingExistingDownload_keepsOneRecordAndMovesCategory() {
        val dir = newTempDir("skink_update")
        val store = DownloadStore(app)
        val engine = DownloadEngine(dir, newScope(), store = store)
        val source = File(dir, "source.bin").apply { writeText("payload") }
        val id = engine.importLocalFile(source, "sample.bin", "https://example.com/sample.bin", "", false)
        val existing = engine.records.value.single { it.id == id }

        engine.enqueue(
            DownloadRequest(
                existingId = id,
                url = "http://127.0.0.1:9/sample.bin",
                targetPath = existing.targetPath,
                category = "Music",
                allowPrivateNetworkRedirects = false
            )
        )

        assertEquals(1, engine.records.value.size)
        val updated = engine.records.value.single()
        assertEquals(id, updated.id)
        assertEquals("Music", updated.category)
        assertUnique(engine.records.value)
    }

    @Test
    fun pauseAndResume_keepStableIdentityAndUniqueKeys() {
        val dir = newTempDir("skink_pause")
        val store = DownloadStore(app)
        val engine = DownloadEngine(dir, newScope(), store = store)
        val source = File(dir, "source.bin").apply { writeText("payload") }
        val id = engine.importLocalFile(source, "pause.bin", "https://example.com/pause.bin", "", false)
        val existing = engine.records.value.single { it.id == id }

        engine.enqueue(
            DownloadRequest(
                existingId = id,
                url = "http://127.0.0.1:9/pause.bin",
                targetPath = existing.targetPath,
                allowPrivateNetworkRedirects = false
            )
        )
        engine.pause(id)
        assertEquals(DownloadStatus.PAUSED, engine.records.value.single { it.id == id }.status)
        assertUnique(engine.records.value)

        val paused = engine.records.value.single { it.id == id }
        engine.enqueue(paused.request.copy(existingId = id))
        assertEquals(1, engine.records.value.size)
        assertEquals(id, engine.records.value.single().id)
        assertUnique(engine.records.value)
    }

    @Test
    fun restoringLegacyDuplicateRecords_deduplicatesByNewestUpdate() {
        val dir = newTempDir("skink_restore")
        val stateDir = File(app.filesDir, "skink_state").apply { mkdirs() }
        val duplicateId = UUID.randomUUID().toString()
        val older = DownloadRecord(
            id = duplicateId,
            url = "https://example.com/old.bin",
            targetPath = File(dir, "old.bin").absolutePath,
            category = "General",
            status = DownloadStatus.DOWNLOADING,
            updatedAtMs = 100L,
            request = DownloadRequest(url = "https://example.com/old.bin", existingId = duplicateId)
        )
        val newer = older.copy(
            url = "https://example.com/new.bin",
            status = DownloadStatus.COMPLETED,
            updatedAtMs = 200L,
            request = DownloadRequest(url = "https://example.com/new.bin", existingId = duplicateId)
        )
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        File(stateDir, "downloads.json").writeText(json.encodeToString(listOf(older, newer, older.copy(id = " "))))

        val store = DownloadStore(app)
        val loaded = store.loadRecords()
        assertEquals(listOf(duplicateId), loaded.map { it.id })
        assertEquals(DownloadStatus.COMPLETED, loaded.single().status)
        assertEquals("https://example.com/new.bin", loaded.single().url)

        val engine = DownloadEngine(dir, newScope(), store = store)
        assertEquals(listOf(duplicateId), engine.records.value.map { it.id })
        assertUnique(engine.records.value)
    }

    @Test
    fun largeDownloadAndTorrentLists_keepKeysUnique() {
        val records = (0 until 1000).map { index ->
            DownloadRecord(
                id = "record-$index",
                url = "https://example.com/file-$index.bin",
                targetPath = "/tmp/file-$index.bin",
                category = if (index % 2 == 0) "Video" else "Music",
                status = DownloadStatus.COMPLETED,
                request = DownloadRequest(url = "https://example.com/file-$index.bin")
            )
        }
        val torrents = (0 until 40).map { index ->
            org.skink.browser.torrent.TorrentItemState(
                id = "torrent-$index",
                infoHash = "hash-$index",
                name = "task-$index",
                saveDir = "/tmp",
                status = DownloadStatus.DOWNLOADING
            )
        }
        assertEquals(1000, deduplicateRecords(records).size)
        val keys = records.map { DownloadListKeys.forDownload(it.id) } +
            torrents.map { DownloadListKeys.forTorrent(it.id) }
        assertEquals(1040, keys.toSet().size)
        DownloadListKeys.requireUnique(keys)
    }

    private fun assertUnique(records: List<DownloadRecord>) {
        assertEquals(records.size, records.map { it.id }.toSet().size)
        assertTrue(records.none { it.id.isBlank() })
        val keys = records.map { DownloadListKeys.forDownload(it.id) }
        assertEquals(keys.size, keys.toSet().size)
        DownloadListKeys.requireUnique(keys)
    }
}
