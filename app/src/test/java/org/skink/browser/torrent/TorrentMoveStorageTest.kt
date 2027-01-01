package org.skink.browser.torrent

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TorrentMoveStorageTest {

    @Test
    fun moveTorrent_returnsFailureForUnknownTorrent() {
        val root = Files.createTempDirectory("torrent_test").toFile()
        val engine = TorrentEngine(root, CoroutineScope(SupervisorJob() + Dispatchers.Default))
        val target = File(root, "moved").apply { mkdirs() }

        val result = engine.moveTorrent("missing-id", target)

        assertTrue(result.isFailure)
        assertEquals("Torrent not found", result.exceptionOrNull()?.message)
        root.deleteRecursively()
    }

    @Test
    fun moveTorrent_doesNotChangeStateForUnknownTorrent() {
        val root = Files.createTempDirectory("torrent_test").toFile()
        val engine = TorrentEngine(root, CoroutineScope(SupervisorJob() + Dispatchers.Default))

        engine.moveTorrent("missing-id", File(root, "moved"))

        assertTrue(engine.torrents.value.isEmpty())
        root.deleteRecursively()
    }
}
