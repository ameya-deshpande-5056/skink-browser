package org.skink.browser.downloads.sites

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoFileAdapterTest {

    private val adapter = GoFileAdapter()

    @Test
    fun recover_extractsTokenAndSetsCookie() {
        val result = adapter.recover(
            failedUrl = "https://store1.gofile.io/download/abc/file.zip",
            refreshTarget = "https://gofile.io/d/abc",
            token = "",
            requestHeaders = emptyMap()
        ) { _, _, _, _ ->
            SiteHttpResponse(
                statusCode = 200,
                finalUrl = "https://api.gofile.io/accounts",
                contentType = "application/json",
                locationHeader = "",
                body = """{"status":"ok","data":{"token":"tok_12345"}}"""
            )
        }
        assertTrue(result.recovered)
        assertEquals("tok_12345", result.updatedToken)
        assertEquals("accountToken=tok_12345", result.extraHeaders["Cookie"])
    }

    @Test
    fun recover_isolatesUnexpectedExceptionAndFailsSafely() {
        val result = SiteAdapterRegistry.recoverSafely(
            adapter = adapter,
            failedUrl = "https://store1.gofile.io/download/abc/file.zip",
            refreshTarget = "https://gofile.io/d/abc",
            token = "",
            requestHeaders = emptyMap()
        ) { _, _, _, _ ->
            throw IllegalStateException("Simulated GoFile endpoint breakage")
        }
        assertFalse(result.recovered)
        assertTrue(result.error.contains("GoFile", ignoreCase = true))
        assertTrue(result.error.contains("Refresh the link", ignoreCase = true))
    }
}
