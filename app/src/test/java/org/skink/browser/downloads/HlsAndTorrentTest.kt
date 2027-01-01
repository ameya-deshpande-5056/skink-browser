package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.skink.browser.downloads.sites.SiteAdapterRegistry
import org.skink.browser.torrent.TorrentPathValidator
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.torrent.TorrentPolicySettings

class HlsAndTorrentTest {

    @Test
    fun hlsParser_detectsDrmAndParsesAesSegments() {
        val drm = "#EXTM3U\n#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"skd://key\""
        assertTrue(HlsPlaylistParser.declaresUnsupportedDrm(drm))

        val media = """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="key.bin",IV=0x00000000000000000000000000000001
            #EXTINF:4.0,
            seg0.ts
        """.trimIndent()
        val parsed = HlsPlaylistParser.parse(media, "https://cdn.example.com/live/index.m3u8")
        assertFalse(parsed.hasUnsupportedDrm)
        assertEquals(1, parsed.segments.size)
        assertEquals("https://cdn.example.com/live/seg0.ts", parsed.segments[0].uri)
        assertEquals("https://cdn.example.com/live/key.bin", parsed.segments[0].key.uri)
    }

    @Test
    fun siteAdapters_matchSupportedHosts() {
        assertEquals("MediaFire", SiteAdapterRegistry.findAdapter("https://www.mediafire.com/file/abc")?.name)
        assertEquals("GoogleDrive", SiteAdapterRegistry.findAdapter("https://drive.google.com/uc?id=123")?.name)
        assertEquals("GoFile", SiteAdapterRegistry.findAdapter("https://gofile.io/d/xyz")?.name)
    }

    @Test
    fun torrentPathValidator_blocksTraversalAndDefaultsMatchSpec() {
        assertFalse(TorrentPathValidator.isSafeEntryPath("../evil.sh"))
        assertFalse(TorrentPathValidator.isSafeEntryPath("/etc/passwd"))
        assertFalse(TorrentPathValidator.isSafeEntryPath("C:\\Windows\\system32"))
        assertTrue(TorrentPathValidator.isSafeEntryPath("ubuntu/ubuntu-24.04.iso"))

        val defaults = TorrentPolicySettings()
        assertTrue(defaults.askBeforeAdding)
        assertTrue(defaults.uploadOnlyOnUnmetered)
        assertEquals(1.0f, defaults.stopSeedingAtRatio)
        assertEquals("", defaults.moveCompletedToDir)
    }

    @Test
    fun torrentItemState_defaultsExposeStreamingAndMoveFields() {
        val item = TorrentItemState(
            id = "id",
            infoHash = "hash",
            name = "name",
            saveDir = "/tmp"
        )
        assertFalse(item.streaming)
        assertEquals("", item.moveCompletedToDir)
        assertFalse(item.movedOnComplete)
    }
}
