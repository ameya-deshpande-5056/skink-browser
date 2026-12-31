package org.skink.browser.downloads

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Base64

class SwStreamAndSchedulerTest {

    @Test
    fun swStream_writesSanitizedFileAndRejectsBadSequence() {
        val dir = Files.createTempDirectory("skink_sw").toFile()
        val mgr = SwStreamSessionManager(dir)
        val begin = mgr.handleBegin("stream_1", "../../evil/video.mp4", 5)
        assertTrue(begin.ok)
        val b64 = Base64.getEncoder().encodeToString("hello".toByteArray())
        assertFalse(mgr.handleChunk("stream_1", 1, b64).ok)
        assertTrue(mgr.handleChunk("stream_1", 0, b64).ok)
        val fin = mgr.handleFinish("stream_1")
        assertTrue(fin.ok)
        val out = File(fin.finalPath)
        assertEquals("video.mp4", out.name)
        assertEquals("hello", out.readText())
        dir.deleteRecursively()
    }

    @Test
    fun scheduler_alwaysListsMainQueue() {
        val dir = Files.createTempDirectory("skink_dl").toFile()
        val engine = DownloadEngine(dir, CoroutineScope(Dispatchers.IO))
        val scheduler = DownloadScheduler(engine)
        assertTrue("Main" in scheduler.queueNames())
        dir.deleteRecursively()
    }
}
