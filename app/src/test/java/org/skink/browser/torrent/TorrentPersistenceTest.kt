package org.skink.browser.torrent

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.downloads.DownloadStore
import org.skink.browser.downloads.SavedTorrentFile
import org.skink.browser.downloads.SavedTorrentRecord
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
class TorrentPersistenceTest {

    @Test
    fun store_roundTripsTorrentsAndDropsPrivateItems() {
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        val public = SavedTorrentRecord(
            id = "torrent-pub",
            infoHash = "abc123",
            name = "Ubuntu ISO",
            magnetUri = "magnet:?xt=urn:btih:abc123",
            saveDir = "/tmp/torrents",
            totalBytes = 1234L,
            sequential = true,
            status = DownloadStatus.PAUSED.name,
            files = listOf(SavedTorrentFile(0, "ubuntu.iso", 1234L, true, "NORMAL")),
            downloadLimitBps = 5000,
            uploadLimitBps = 2500,
            addedAtMs = 111L
        )
        val private = SavedTorrentRecord(
            id = "torrent-priv",
            magnetUri = "magnet:?xt=urn:btih:secret",
            saveDir = "/tmp/secret",
            isPrivateTab = true,
            status = DownloadStatus.DOWNLOADING.name
        )
        store.saveTorrents(listOf(public, private))

        val loaded = store.loadTorrents()
        assertEquals(listOf("torrent-pub"), loaded.map { it.id })
        val record = loaded.single()
        assertEquals("abc123", record.infoHash)
        assertEquals("magnet:?xt=urn:btih:abc123", record.magnetUri)
        assertEquals("/tmp/torrents", record.saveDir)
        assertEquals(5000, record.downloadLimitBps)
        assertEquals(2500, record.uploadLimitBps)
        assertTrue(record.sequential)
        assertEquals("ubuntu.iso", record.files.single().path)
    }

    @Test
    fun store_metadataRoundTripsAndRejectsUnsafeIds() {
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        store.saveTorrentMetadata("meta-1", byteArrayOf(1, 2, 3))
        assertEquals(listOf(1.toByte(), 2.toByte(), 3.toByte()), store.loadTorrentMetadata("meta-1")?.toList())
        store.saveTorrentMetadata("../escape", byteArrayOf(9))
        assertNull(store.loadTorrentMetadata("../escape"))
        store.deleteTorrentMetadata("meta-1")
        assertNull(store.loadTorrentMetadata("meta-1"))
    }

    @Test
    fun engine_loadsSavedTorrentsAndPersistsChanges() {
        val root = Files.createTempDirectory("torrent_persist").toFile()
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        val id = "saved-torrent-1"
        store.saveTorrents(
            listOf(
                SavedTorrentRecord(
                    id = id,
                    infoHash = "deadbeef",
                    name = "Arch ISO",
                    magnetUri = "magnet:?xt=urn:btih:deadbeef",
                    saveDir = root.absolutePath,
                    status = DownloadStatus.PAUSED.name,
                    downloadLimitBps = 1000,
                    uploadLimitBps = 500
                )
            )
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = TorrentEngine(root, scope, store)

        val item = engine.torrents.value.single()
        assertEquals(id, item.id)
        assertEquals("deadbeef", item.infoHash)
        assertEquals("magnet:?xt=urn:btih:deadbeef", item.magnetUri)
        assertEquals(root.absolutePath, item.saveDir)
        assertEquals(DownloadStatus.PAUSED, item.status)
        assertEquals(1000, item.downloadLimitBps)
        assertEquals(500, item.uploadLimitBps)

        engine.setSpeedLimits(id, 2048, 1024)
        val updated = store.loadTorrents().single()
        assertEquals(2048, updated.downloadLimitBps)
        assertEquals(1024, updated.uploadLimitBps)

        engine.pause(id)
        assertEquals(DownloadStatus.PAUSED.name, store.loadTorrents().single().status)

        engine.remove(id)
        assertTrue(store.loadTorrents().isEmpty())
        root.deleteRecursively()
    }

    @Test
    fun engine_neverStoresRawMetadataForPrivateTorrents() {
        val root = Files.createTempDirectory("torrent_private_meta").toFile()
        val store = DownloadStore(RuntimeEnvironment.getApplication())
        val engine = TorrentEngine(root, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), store)

        engine.saveTorrentMetadataIfAllowed("private-meta-1", isPrivateTab = true, bytes = byteArrayOf(1, 2, 3))
        assertNull(store.loadTorrentMetadata("private-meta-1"))
        assertTrue(store.loadTorrents().none { it.id == "private-meta-1" })

        engine.saveTorrentMetadataIfAllowed("public-meta-1", isPrivateTab = false, bytes = byteArrayOf(4, 5))
        assertEquals(listOf(4.toByte(), 5.toByte()), store.loadTorrentMetadata("public-meta-1")?.toList())
        root.deleteRecursively()
    }

    @Test
    fun cleanupStalePickedTorrentFiles_removesOnlyOldPickedTempFiles() {
        val dir = Files.createTempDirectory("picked_cleanup").toFile()
        val pickedA = File(dir, "picked_1.torrent").apply { writeBytes(byteArrayOf(1)) }
        val pickedB = File(dir, "picked_999.torrent").apply { writeBytes(byteArrayOf(2)) }
        val otherName = File(dir, "picked_abc.torrent").apply { writeBytes(byteArrayOf(3)) }
        val keep = File(dir, "keep.torrent").apply { writeBytes(byteArrayOf(4)) }
        val pickedDir = File(dir, "picked_5.torrent").apply { mkdirs() }

        val removed = TorrentEngine.cleanupStalePickedTorrentFiles(dir)

        assertEquals(2, removed)
        assertTrue(!pickedA.exists())
        assertTrue(!pickedB.exists())
        assertTrue(otherName.exists())
        assertTrue(keep.exists())
        assertTrue(pickedDir.exists())
        dir.deleteRecursively()
    }

    @Test
    fun engine_ignoresMissingStoreAndStartsEmpty() {
        val root = File(Files.createTempDirectory("torrent_persist_empty").toFile(), "downloads")
        val engine = TorrentEngine(root, CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
        assertTrue(engine.torrents.value.isEmpty())
        root.deleteRecursively()
    }
}
