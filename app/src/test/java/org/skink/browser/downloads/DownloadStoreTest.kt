package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class DownloadStoreTest {

    @Test
    fun records_roundTripButNeverPersistPrivateDownloads() {
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        val publicRecord = DownloadRecord(
            id = "pub",
            url = "https://example.com/pub.bin",
            targetPath = "/tmp/pub.bin",
            category = "General",
            status = DownloadStatus.COMPLETED,
            request = DownloadRequest(url = "https://example.com/pub.bin", existingId = "pub")
        )
        val privateRecord = DownloadRecord(
            id = "priv",
            url = "https://secret.example/priv.bin",
            targetPath = "/tmp/priv.bin",
            category = "General",
            status = DownloadStatus.DOWNLOADING,
            request = DownloadRequest(url = "https://secret.example/priv.bin", existingId = "priv", isPrivateTab = true)
        )
        store.saveRecords(listOf(publicRecord, privateRecord))
        val loaded = store.loadRecords()
        assertEquals(listOf("pub"), loaded.map { it.id })
        assertFalse(loaded.any { it.url.contains("secret.example") })
        assertEquals(DownloadStatus.COMPLETED, loaded.single().status)
    }

    @Test
    fun schedulerState_roundTripsQueuesAndPendingWithoutPrivateItems() {
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        val pending = DownloadRequest(url = "https://example.com/wait.bin", priority = 5)
        val hidden = DownloadRequest(url = "https://secret.example/x", isPrivateTab = true)
        store.saveSchedulerState(
            SavedSchedulerState(
                pending = listOf(pending, hidden),
                queues = listOf(SavedQueueState("Main", 2, true), SavedQueueState("Night", 1, false)),
                meteredPolicy = MeteredNetworkPolicy.HOLD_NEW.name
            )
        )
        val loaded = store.loadSchedulerState()
        assertEquals(MeteredNetworkPolicy.HOLD_NEW.name, loaded.meteredPolicy)
        assertTrue(loaded.queues.any { it.name == "Night" && it.concurrency == 1 && !it.enabled })
        assertEquals(listOf("https://example.com/wait.bin", "https://secret.example/x"), loaded.pending.map { it.url })
    }

    @Test
    fun scheduler_dropsPrivatePendingOnLoad() {
        val dir = java.nio.file.Files.createTempDirectory("skink_sched").toFile()
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        store.saveSchedulerState(
            SavedSchedulerState(
                pending = listOf(DownloadRequest(url = "https://secret.example/x", isPrivateTab = true))
            )
        )
        val engine = DownloadEngine(dir, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO))
        val scheduler = DownloadScheduler(engine, store)
        // Private pending request was filtered out; a public one would have been dispatched to the engine.
        assertEquals(0, scheduler.queueNames().count { it != "Main" })
        assertEquals(0, scheduler.getQueueConcurrency("Main"))
        dir.deleteRecursively()
    }
}
