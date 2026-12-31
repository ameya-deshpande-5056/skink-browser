package org.skink.browser.downloads.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFireAdapterTest {

    private val adapter = MediaFireAdapter()

    @Test
    fun recover_extractsDownloadButtonUrl() {
        val result = adapter.recover(
            failedUrl = "https://download123.mediafire.com/old/file.zip",
            refreshTarget = "https://www.mediafire.com/file/abc123/file.zip/file",
            token = "",
            requestHeaders = emptyMap()
        ) { _, _, _, _ ->
            SiteHttpResponse(
                statusCode = 200,
                finalUrl = "https://www.mediafire.com/file/abc123/file.zip/file",
                contentType = "text/html",
                locationHeader = "",
                body = """<a id="downloadButton" href="https://download999.mediafire.com/fresh/file.zip">Download</a>"""
            )
        }
        assertTrue(result.recovered)
        assertEquals("https://download999.mediafire.com/fresh/file.zip", result.refreshedUrl)
    }

    @Test
    fun recover_failsSafelyWithClearErrorWhenSiteChanges() {
        val result = SiteAdapterRegistry.recoverSafely(
            adapter = adapter,
            failedUrl = "https://download123.mediafire.com/old/file.zip",
            refreshTarget = "https://www.mediafire.com/file/abc123/file.zip/file",
            token = "",
            requestHeaders = emptyMap()
        ) { _, _, _, _ ->
            SiteHttpResponse(200, "https://www.mediafire.com/", "text/html", "", "<html><body>Changed layout</body></html>")
        }
        assertFalse(result.recovered)
        assertTrue(result.error.contains("MediaFire", ignoreCase = true))
        assertTrue(result.error.contains("Refresh the link", ignoreCase = true))
    }
}
