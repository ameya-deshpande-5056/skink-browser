package org.skink.browser.downloads.sites

import java.net.URI

class GoogleDriveAdapter : SiteAdapter {
    override val name = "GoogleDrive"
    private val confirmFormRegex = Regex("""action=["'](https://drive\.usercontent\.google\.com/download[^"']*)["']""", RegexOption.IGNORE_CASE)
    private val hiddenInputRegex = Regex("""<input[^>]+name=["']([^"']+)["'][^>]+value=["']([^"']*)["']""", RegexOption.IGNORE_CASE)

    override fun matchesUrl(url: String): Boolean {
        val host = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
        return host.contains("drive.google.com", true) || host.contains("drive.usercontent.google.com", true)
    }

    override fun inferRefreshTarget(downloadUrl: String): String = downloadUrl

    override fun indicatesExpired(
        url: String,
        httpStatus: Int,
        contentType: String,
        redirectLocation: String,
        bodyPreview: String
    ): Boolean {
        return httpStatus in listOf(401, 403) ||
            (contentType.contains("text/html", true) && bodyPreview.contains("confirm", true))
    }

    override fun recover(
        failedUrl: String,
        refreshTarget: String,
        token: String,
        requestHeaders: Map<String, String>,
        fetcher: SiteHttpFetcher
    ): SiteRecoveryResult {
        val target = refreshTarget.ifBlank { failedUrl }
        val resp = fetcher(target, requestHeaders, "GET", null)
        if (resp.statusCode !in 200..399) {
            return SiteRecoveryResult(
                recovered = false,
                error = "Google Drive returned HTTP ${resp.statusCode}. Refresh the link from the source page."
            )
        }
        val action = confirmFormRegex.find(resp.body)?.groupValues?.getOrNull(1)
            ?: return SiteRecoveryResult(
                recovered = false,
                error = "Google Drive confirmation form changed or expired. Refresh the link from the source page."
            )
        val params = hiddenInputRegex.findAll(resp.body)
            .associate { it.groupValues[1] to it.groupValues[2] }
        val query = params.entries.joinToString("&") { "${it.key}=${it.value}" }
        val fullUrl = if (query.isEmpty()) action else if (action.contains("?")) "$action&$query" else "$action?$query"
        return SiteRecoveryResult(recovered = true, refreshedUrl = fullUrl, updatedRefreshTarget = target)
    }
}
