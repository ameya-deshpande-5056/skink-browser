package org.skink.browser.downloads.sites

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleDriveAdapterTest {

    private val adapter = GoogleDriveAdapter()

    @Test
    fun recover_extractsConfirmFormUrl() {
        val result = adapter.recover(
            failedUrl = "https://drive.google.com/uc?id=xyz",
            refreshTarget = "https://drive.google.com/uc?id=xyz",
            token = "",
            requestHeaders = emptyMap()
        ) { _, _, _, _ ->
            SiteHttpResponse(
                statusCode = 200,
                finalUrl = "https://drive.google.com/uc?id=xyz",
                contentType = "text/html",
                locationHeader = "",
                body = """<form action="https://drive.usercontent.google.com/download" method="get"><input type="hidden" name="id" value="xyz"><input type="hidden" name="confirm" value="t"></form>"""
            )
        }
        assertTrue(result.recovered)
        assertTrue(result.refreshedUrl.startsWith("https://drive.usercontent.google.com/download?"))
        assertTrue(result.refreshedUrl.contains("confirm=t"))
    }

    @Test
    fun recover_failsSafelyWhenFormMissing() {
        val result = SiteAdapterRegistry.recoverSafely(
            adapter = adapter,
            failedUrl = "https://drive.google.com/uc?id=xyz",
            refreshTarget = "https://drive.google.com/uc?id=xyz",
            token = "",
            requestHeaders = emptyMap()
        ) { _, _, _, _ ->
            SiteHttpResponse(200, "https://drive.google.com/", "text/html", "", "<html><body>No form</body></html>")
        }
        assertFalse(result.recovered)
        assertTrue(result.error.contains("Google Drive", ignoreCase = true))
        assertTrue(result.error.contains("Refresh the link", ignoreCase = true))
    }
}
