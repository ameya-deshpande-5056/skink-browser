package org.skink.browser.downloads

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.skink.browser.torrent.TorrentEngine
import org.skink.browser.torrent.TorrentPolicySettings
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MeteredNetworkResumeTest {

    @Test
    fun scheduler_pausesActiveDownloadsOnMeteredAndResumesOnUnmetered() {
        val (server, release) = startSlowServer()
        val dir = Files.createTempDirectory("metered_dl").toFile()
        val engine = DownloadEngine(dir, CoroutineScope(SupervisorJob() + Dispatchers.IO))
        var id = ""
        try {
            val scheduler = DownloadScheduler(engine)
            scheduler.setMeteredPolicy(MeteredNetworkPolicy.PAUSE_ACTIVE)
            id = engine.enqueue(slowRequest(server.address.port, dir))
            assertTrue(engine.records.value.first { it.id == id }.status.isActive)

            scheduler.updateNetworkMetered(true)
            assertEquals(DownloadStatus.PAUSED, engine.records.value.first { it.id == id }.status)
            assertEquals(setOf(id), scheduler.meteredPausedDownloadIds())

            scheduler.updateNetworkMetered(false)
            assertNotEquals(DownloadStatus.PAUSED, engine.records.value.first { it.id == id }.status)
            assertTrue(scheduler.meteredPausedDownloadIds().isEmpty())
        } finally {
            if (id.isNotBlank()) engine.cancel(id)
            release.countDown()
            server.stop(0)
            (server.executor as? ExecutorService)?.shutdownNow()
            dir.deleteRecursively()
        }
    }

    @Test
    fun scheduler_doesNotResumeDownloadsPausedByUser() {
        val (server, release) = startSlowServer()
        val dir = Files.createTempDirectory("metered_user_pause").toFile()
        val engine = DownloadEngine(dir, CoroutineScope(SupervisorJob() + Dispatchers.IO))
        var id = ""
        try {
            val scheduler = DownloadScheduler(engine)
            scheduler.setMeteredPolicy(MeteredNetworkPolicy.PAUSE_ACTIVE)
            id = engine.enqueue(slowRequest(server.address.port, dir))
            engine.pause(id)
            assertTrue(scheduler.meteredPausedDownloadIds().isEmpty())

            scheduler.updateNetworkMetered(true)
            assertTrue(scheduler.meteredPausedDownloadIds().isEmpty())
            scheduler.updateNetworkMetered(false)

            assertEquals(DownloadStatus.PAUSED, engine.records.value.first { it.id == id }.status)
        } finally {
            if (id.isNotBlank()) engine.cancel(id)
            release.countDown()
            server.stop(0)
            (server.executor as? ExecutorService)?.shutdownNow()
            dir.deleteRecursively()
        }
    }

    @Test
    fun scheduler_manualPauseAfterMeteredPauseIsNotResumedOnUnmetered() {
        val (server, release) = startSlowServer()
        val dir = Files.createTempDirectory("metered_manual_pause").toFile()
        val engine = DownloadEngine(dir, CoroutineScope(SupervisorJob() + Dispatchers.IO))
        var id = ""
        try {
            val scheduler = DownloadScheduler(engine)
            scheduler.setMeteredPolicy(MeteredNetworkPolicy.PAUSE_ACTIVE)
            id = engine.enqueue(slowRequest(server.address.port, dir))
            scheduler.updateNetworkMetered(true)
            assertEquals(setOf(id), scheduler.meteredPausedDownloadIds())

            // Manual pause from the download list clears the metered-pause mark.
            engine.pause(id)
            assertTrue(scheduler.meteredPausedDownloadIds().isEmpty())

            scheduler.updateNetworkMetered(false)
            assertEquals(DownloadStatus.PAUSED, engine.records.value.first { it.id == id }.status)

            // Turning the metered policy off also does not resume a manual pause.
            scheduler.updateNetworkMetered(true)
            scheduler.setMeteredPolicy(MeteredNetworkPolicy.ALLOW)
            assertEquals(DownloadStatus.PAUSED, engine.records.value.first { it.id == id }.status)
            assertTrue(scheduler.meteredPausedDownloadIds().isEmpty())
        } finally {
            if (id.isNotBlank()) engine.cancel(id)
            release.countDown()
            server.stop(0)
            (server.executor as? ExecutorService)?.shutdownNow()
            dir.deleteRecursively()
        }
    }

    @Test
    fun scheduler_resumesMeteredPausedDownloadWhenPolicyChangesToAllow() {
        val (server, release) = startSlowServer()
        val dir = Files.createTempDirectory("metered_policy_change").toFile()
        val engine = DownloadEngine(dir, CoroutineScope(SupervisorJob() + Dispatchers.IO))
        var id = ""
        try {
            val scheduler = DownloadScheduler(engine)
            scheduler.setMeteredPolicy(MeteredNetworkPolicy.PAUSE_ACTIVE)
            id = engine.enqueue(slowRequest(server.address.port, dir))

            scheduler.updateNetworkMetered(true)
            assertEquals(DownloadStatus.PAUSED, engine.records.value.first { it.id == id }.status)

            scheduler.setMeteredPolicy(MeteredNetworkPolicy.ALLOW)
            assertNotEquals(DownloadStatus.PAUSED, engine.records.value.first { it.id == id }.status)
            assertTrue(scheduler.meteredPausedDownloadIds().isEmpty())
        } finally {
            if (id.isNotBlank()) engine.cancel(id)
            release.countDown()
            server.stop(0)
            (server.executor as? ExecutorService)?.shutdownNow()
            dir.deleteRecursively()
        }
    }

    @Test
    fun torrentEngine_manualPauseAfterMeteredPauseIsNotResumedOnUnmetered() {
        val root = Files.createTempDirectory("metered_torrent_manual").toFile()
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        val id = "torrent-manual-pause"
        store.saveTorrents(
            listOf(
                SavedTorrentRecord(
                    id = id,
                    infoHash = "hash",
                    name = "Done",
                    saveDir = root.absolutePath,
                    status = DownloadStatus.COMPLETED.name
                )
            )
        )
        val engine = TorrentEngine(root, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), store)
        try {
            engine.updateNetworkMetered(true)
            assertEquals(setOf(id), engine.meteredPausedTorrentIds())

            // Manual pause from the torrent list clears the metered-pause mark.
            engine.pause(id)
            assertTrue(engine.meteredPausedTorrentIds().isEmpty())

            engine.updateNetworkMetered(false)
            assertEquals(DownloadStatus.PAUSED, engine.torrents.value.single { it.id == id }.status)
            assertTrue(engine.meteredPausedTorrentIds().isEmpty())

            // Turning the upload policy off also does not resume a manual pause.
            engine.updatePolicy(TorrentPolicySettings(uploadOnlyOnUnmetered = false))
            assertEquals(DownloadStatus.PAUSED, engine.torrents.value.single { it.id == id }.status)
        } finally {
            store.saveTorrents(emptyList())
            root.deleteRecursively()
        }
    }

    @Test
    fun torrentEngine_remembersMeteredPausedSeedingAndResumesOnUnmetered() {
        val root = Files.createTempDirectory("metered_torrent").toFile()
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        val id = "torrent-done"
        store.saveTorrents(
            listOf(
                SavedTorrentRecord(
                    id = id,
                    infoHash = "hash",
                    name = "Done",
                    saveDir = root.absolutePath,
                    status = DownloadStatus.COMPLETED.name
                )
            )
        )
        val engine = TorrentEngine(root, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), store)
        try {
            engine.updateNetworkMetered(true)
            assertEquals(setOf(id), engine.meteredPausedTorrentIds())

            engine.updateNetworkMetered(false)
            assertTrue(engine.meteredPausedTorrentIds().isEmpty())

            // A user pause removes the torrent from metered tracking.
            engine.updateNetworkMetered(true)
            assertEquals(setOf(id), engine.meteredPausedTorrentIds())
            engine.pause(id)
            assertTrue(engine.meteredPausedTorrentIds().isEmpty())

            // Policy off: metered networks no longer pause seeding or track it.
            engine.updateNetworkMetered(false)
            engine.updatePolicy(TorrentPolicySettings(uploadOnlyOnUnmetered = false))
            engine.updateNetworkMetered(true)
            assertTrue(engine.meteredPausedTorrentIds().isEmpty())
        } finally {
            store.saveTorrents(emptyList())
            root.deleteRecursively()
        }
    }

    private fun slowRequest(port: Int, dir: File): DownloadRequest = DownloadRequest(
        url = "http://127.0.0.1:$port/slow.bin",
        targetPath = File(dir, "slow.bin").absolutePath,
        allowPrivateNetworkRedirects = true,
        segments = 1,
        maxRetries = 0
    )

    private fun startSlowServer(): Pair<HttpServer, CountDownLatch> {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val hold = CountDownLatch(1)
        server.executor = Executors.newCachedThreadPool { runnable ->
            Thread(runnable).apply { isDaemon = true }
        }
        server.createContext("/slow.bin") { exchange ->
            hold.await()
            val data = ByteArray(64)
            exchange.sendResponseHeaders(200, data.size.toLong())
            exchange.responseBody.use { it.write(data) }
        }
        server.start()
        return server to hold
    }
}
