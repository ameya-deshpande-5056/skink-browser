package org.skink.browser.browser

import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FaviconCacheTest {

    @Test
    fun normalizeOrigin_handlesSchemesAndPortsAndSkipsNonHttp() {
        assertEquals("https://example.com", FaviconCache.normalizeOrigin("https://Example.COM/path?a=1"))
        assertEquals("https://example.com", FaviconCache.normalizeOrigin("https://example.com:443/page"))
        assertEquals("http://example.com", FaviconCache.normalizeOrigin("http://example.com:80/page"))
        assertEquals("https://example.com:8443", FaviconCache.normalizeOrigin("https://example.com:8443/page"))
        assertNull(FaviconCache.normalizeOrigin("about:settings"))
        assertNull(FaviconCache.normalizeOrigin("data:image/png;base64,abc"))
        assertNull(FaviconCache.normalizeOrigin("file:///sdcard/test.html"))
        assertNull(FaviconCache.normalizeOrigin("content://downloads/1"))
        assertNull(FaviconCache.normalizeOrigin("blob:https://example.com/123"))
    }

    @Test
    fun resolveCandidates_prioritizesDeclaredHttpIconsThenFaviconIco() {
        val candidates = FaviconCache.resolveCandidates(
            pageUrl = "https://news.example.com/article/1",
            declaredIconHrefs = listOf(
                "https://cdn.example.com/icon-32.png",
                "data:image/png;base64,abc",
                "https://cdn.example.com/icon-32.png",
                "https://news.example.com/apple-touch-icon.png"
            )
        )
        assertEquals(
            listOf(
                "https://cdn.example.com/icon-32.png",
                "https://news.example.com/apple-touch-icon.png",
                "https://news.example.com/favicon.ico"
            ),
            candidates
        )
    }

    @Test
    fun privateCache_neverWritesToDiskAndClearsSeparately() {
        val tempDir = Files.createTempDirectory("skink_favicons_test").toFile()
        try {
            FaviconCache.init(tempDir)
            val normalBmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
            val privateBmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)

            FaviconCache.put("https://normal.example", normalBmp, isPrivate = false)
            FaviconCache.put("https://secret.example", privateBmp, isPrivate = true)

            val normalFile = tempDir.resolve("${FaviconCache.sha256Hex("https://normal.example")}.png")
            val privateFile = tempDir.resolve("${FaviconCache.sha256Hex("https://secret.example")}.png")
            assertTrue("Normal favicon should be persisted to disk", normalFile.exists())
            assertTrue("Private favicon must never be written to disk", !privateFile.exists())

            assertNotNull(FaviconCache.get("https://normal.example/page", isPrivate = false))
            assertNotNull(FaviconCache.get("https://secret.example/page", isPrivate = true))

            FaviconCache.clearPrivate()
            assertNull(FaviconCache.get("https://secret.example/page", isPrivate = true))
            assertNotNull(FaviconCache.get("https://normal.example/page", isPrivate = false))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun shouldFetch_retriesWhenDeclaredIconsArriveAfterFallbackFailure() {
        val origin = "https://retry-declared.example"
        assertTrue(FaviconCache.shouldFetch(origin, isPrivate = false, hasDeclaredIcons = false))
        FaviconCache.markFailed(origin)
        assertTrue(!FaviconCache.shouldFetch(origin, isPrivate = false, hasDeclaredIcons = false))
        assertTrue(FaviconCache.shouldFetch(origin, isPrivate = false, hasDeclaredIcons = true))
        FaviconCache.markFailed(origin)
    }

    @Test
    fun decodeSafely_rejectsOversizedAndDecodesValidPng() {
        assertNull(FaviconCache.decodeSafely(ByteArray(0)))
        assertNull(FaviconCache.decodeSafely(ByteArray(FaviconCache.MAX_ICON_BYTES + 1)))

        val bmp = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        val decoded = FaviconCache.decodeSafely(out.toByteArray())
        assertNotNull(decoded)
        assertTrue(decoded!!.width <= 64 && decoded.height <= 64)
    }
}
