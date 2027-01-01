package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class FileNamingAndSecurityTest {

    @Test
    fun magicBytes_andSemanticNaming_preserveDocxAndRenameMeaningless() {
        val mp4Header = byteArrayOf(0, 0, 0, 24, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(), 'i'.code.toByte(), 's'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte())
        assertEquals("mp4", FileNaming.sniffExtensionFromMagicBytes(mp4Header))
        assertEquals(
            "My Video.mp4",
            FileNaming.resolveSemanticFilename("videoplayback", "My Video", mp4Header)
        )

        val zipHeader = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        assertEquals("report.docx", FileNaming.resolveSemanticFilename("report.docx", "", zipHeader))
    }

    @Test
    fun ssrfCheck_blocksPrivateAndLoopback() {
        assertTrue(NetworkSecurity.isPrivateOrLoopbackAddress(InetAddress.getByName("127.0.0.1")))
        assertTrue(NetworkSecurity.isPrivateOrLoopbackAddress(InetAddress.getByName("10.0.0.1")))
        assertTrue(NetworkSecurity.isPrivateOrLoopbackAddress(InetAddress.getByName("169.254.169.254")))
        assertTrue(NetworkSecurity.isPrivateOrLoopbackAddress(InetAddress.getByName("192.168.1.10")))
        assertFalse(NetworkSecurity.isPrivateOrLoopbackAddress(InetAddress.getByName("93.184.216.34")))
    }

    @Test
    fun hlsTargetFile_usesContainerExtensionForRemuxAndPlayback() {
        val dir = java.io.File("/tmp")
        assertEquals("index.ts", DownloadEngine.hlsTargetFile(java.io.File(dir, "index.m3u8")).name)
        assertEquals("master.ts", DownloadEngine.hlsTargetFile(java.io.File(dir, "master")).name)
        assertEquals("movie.mp4", DownloadEngine.hlsTargetFile(java.io.File(dir, "movie.mp4")).name)
    }

    @Test
    fun contentDisposition_extractsServerFileNameSafely() {
        assertEquals(
            "report final.pdf",
            FileNaming.contentDispositionFilename("attachment; filename=\"report final.pdf\"")
        )
        assertEquals(
            "holiday photo.jpg",
            FileNaming.contentDispositionFilename("attachment; filename*=UTF-8''holiday%20photo.jpg")
        )
        assertEquals("", FileNaming.contentDispositionFilename("inline"))
        assertEquals("notes.txt", FileNaming.contentDispositionFilename("attachment; filename=../../notes.txt"))
    }

    @Test
    fun domainRules_matchSubdomainsBySpecificity() {
        val rules = listOf(
            DomainRule("example.com", includeSubdomains = true, maxSegments = 4),
            DomainRule("cdn.example.com", includeSubdomains = true, maxSegments = 2)
        )
        assertEquals(2, DomainRule.findBestMatch(rules, "dl.cdn.example.com")?.maxSegments)
        assertEquals(4, DomainRule.findBestMatch(rules, "files.example.com")?.maxSegments)
    }
}
