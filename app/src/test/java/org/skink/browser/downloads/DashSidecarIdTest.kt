package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DashSidecarIdTest {

    @Test
    fun safeSidecarId_stripsPathCharactersFromManifestIds() {
        assertEquals("video_1", DashDownloader.safeSidecarId("video_1"))
        val traversal = DashDownloader.safeSidecarId("../../evil")
        assertFalse(traversal.contains('/'))
        assertFalse(traversal.contains(".."))
        assertEquals("______evil", traversal)
        assertEquals("0", DashDownloader.safeSidecarId("", ""))
        assertEquals("_", DashDownloader.safeSidecarId(" "))
        assertEquals(40, DashDownloader.safeSidecarId("a".repeat(80)).length)
    }
}
