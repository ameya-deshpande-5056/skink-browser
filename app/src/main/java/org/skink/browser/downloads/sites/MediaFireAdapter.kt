package org.skink.browser.downloads.sites

import java.net.URI

class MediaFireAdapter : SiteAdapter {
    override val name = "MediaFire"
    private val repairRegex = Regex("""href=["'](https?://[^"']*download[^"']+)["']""", RegexOption.IGNORE_CASE)
    private val buttonRegex = Regex("""id=["']downloadButton["'][^>]*href=["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    override fun matchesUrl(url: String): Boolean {
        val host = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
        return host.contains("mediafire.com", ignoreCase = true)
    }

    override fun inferRefreshTarget(downloadUrl: String): String = downloadUrl

    override fun indicatesExpired(
        url: String,
        httpStatus: Int,
        contentType: String,
        redirectLocation: String,
        bodyPreview: String
    ): Boolean {
        return httpStatus in listOf(403, 404, 410) ||
            contentType.contains("text/html", ignoreCase = true) ||
            redirectLocation.contains("download_repair.php", ignoreCase = true) ||
            bodyPreview.contains("download_repair.php", ignoreCase = true)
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
                error = "MediaFire returned HTTP ${resp.statusCode}. Refresh the link from the source page."
            )
        }
        val match = buttonRegex.find(resp.body)?.groupValues?.getOrNull(1)
            ?: repairRegex.find(resp.body)?.groupValues?.getOrNull(1)
        return if (!match.isNullOrBlank() && (match.startsWith("http://") || match.startsWith("https://"))) {
            SiteRecoveryResult(recovered = true, refreshedUrl = match, updatedRefreshTarget = target)
        } else {
            SiteRecoveryResult(
                recovered = false,
                error = "MediaFire page changed and no download link was found. Refresh the link from the source page."
            )
        }
    }
}
