package org.skink.browser.torrent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class TorrentPathValidatorTest {

    @Test
    fun safeEntryPath_rejectsTraversalAndAbsolutePaths() {
        assertTrue(TorrentPathValidator.isSafeEntryPath("Movie/video.mkv"))
        assertFalse(TorrentPathValidator.isSafeEntryPath("../escape.mkv"))
        assertFalse(TorrentPathValidator.isSafeEntryPath("Movie/../../escape.mkv"))
        assertFalse(TorrentPathValidator.isSafeEntryPath("/etc/passwd"))
        assertFalse(TorrentPathValidator.isSafeEntryPath("C:\\Windows\\system32"))
        assertFalse(TorrentPathValidator.isSafeEntryPath(""))
    }

    @Test
    fun safeTargetInside_resolvesOnlyNamesInsideSaveDir() {
        val root = Files.createTempDirectory("skink_torrent_delete").toFile()
        try {
            val saveDir = File(root, "downloads").apply { mkdirs() }
            val inside = TorrentPathValidator.safeTargetInside(saveDir, "Movie/video.mkv")
            assertEquals(File(saveDir, "Movie/video.mkv").canonicalPath, inside?.path)
            assertNull(TorrentPathValidator.safeTargetInside(saveDir, "../outside.txt"))
            assertNull(TorrentPathValidator.safeTargetInside(saveDir, "/tmp/outside.txt"))
            assertNull(TorrentPathValidator.safeTargetInside(saveDir, "."))
            assertNull(TorrentPathValidator.safeTargetInside(saveDir, ""))
        } finally {
            root.deleteRecursively()
        }
    }
}
