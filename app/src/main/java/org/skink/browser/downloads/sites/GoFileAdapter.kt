package org.skink.browser.downloads.sites

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI

class GoFileAdapter : SiteAdapter {
    override val name = "GoFile"
    private val json = Json { ignoreUnknownKeys = true }

    override fun matchesUrl(url: String): Boolean {
        val host = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
        return host.contains("gofile.io", ignoreCase = true)
    }

    override fun inferRefreshTarget(downloadUrl: String): String = downloadUrl

    override fun indicatesExpired(
        url: String,
        httpStatus: Int,
        contentType: String,
        redirectLocation: String,
        bodyPreview: String
    ): Boolean = httpStatus in listOf(401, 403, 410)

    override fun recover(
        failedUrl: String,
        refreshTarget: String,
        token: String,
        requestHeaders: Map<String, String>,
        fetcher: SiteHttpFetcher
    ): SiteRecoveryResult {
        val resp = fetcher("https://api.gofile.io/accounts", requestHeaders, "POST", "")
        if (resp.statusCode !in 200..299) {
            return SiteRecoveryResult(
                recovered = false,
                error = "GoFile token API failed (HTTP ${resp.statusCode}). Refresh the link from the source page."
            )
        }
        val newToken = runCatching {
            json.parseToJsonElement(resp.body).jsonObject["data"]?.jsonObject?.get("token")?.jsonPrimitive?.content
        }.getOrNull() ?: return SiteRecoveryResult(
            recovered = false,
            error = "GoFile API response changed (missing token). Refresh the link from the source page."
        )
        return SiteRecoveryResult(
            recovered = true,
            refreshedUrl = failedUrl,
            updatedToken = newToken,
            extraHeaders = mapOf("Cookie" to "accountToken=$newToken")
        )
    }
}
