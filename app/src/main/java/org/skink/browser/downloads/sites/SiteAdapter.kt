package org.skink.browser.downloads.sites

data class SiteHttpResponse(
    val statusCode: Int,
    val finalUrl: String,
    val contentType: String,
    val locationHeader: String,
    val body: String
)

typealias SiteHttpFetcher = (url: String, headers: Map<String, String>, method: String, body: String?) -> SiteHttpResponse

data class SiteRecoveryResult(
    val recovered: Boolean,
    val refreshedUrl: String = "",
    val updatedRefreshTarget: String = "",
    val updatedToken: String = "",
    val extraHeaders: Map<String, String> = emptyMap(),
    val suggestedFilename: String = "",
    val error: String = ""
)

interface SiteAdapter {
    val name: String
    fun matchesUrl(url: String): Boolean
    fun inferRefreshTarget(downloadUrl: String): String
    fun indicatesExpired(
        url: String,
        httpStatus: Int,
        contentType: String,
        redirectLocation: String,
        bodyPreview: String
    ): Boolean

    fun recover(
        failedUrl: String,
        refreshTarget: String,
        token: String,
        requestHeaders: Map<String, String>,
        fetcher: SiteHttpFetcher
    ): SiteRecoveryResult
}

/**
 * Isolates each site adapter so an unexpected exception or site change in one adapter
 * never crashes or affects other downloads.
 */
object SiteAdapterRegistry {
    private val adapters: List<SiteAdapter> = listOf(
        MediaFireAdapter(),
        GoogleDriveAdapter(),
        GoFileAdapter()
    )

    fun findAdapter(url: String, hint: String = ""): SiteAdapter? {
        if (hint.isNotBlank()) {
            adapters.firstOrNull { it.name.equals(hint, ignoreCase = true) }?.let { return it }
        }
        return adapters.firstOrNull { adapter ->
            runCatching { adapter.matchesUrl(url) }.getOrDefault(false)
        }
    }

    fun recoverSafely(
        adapter: SiteAdapter,
        failedUrl: String,
        refreshTarget: String,
        token: String,
        requestHeaders: Map<String, String>,
        fetcher: SiteHttpFetcher
    ): SiteRecoveryResult {
        return runCatching {
            adapter.recover(failedUrl, refreshTarget, token, requestHeaders, fetcher)
        }.getOrElse { err ->
            SiteRecoveryResult(
                recovered = false,
                error = "${adapter.name} layout changed or recovery failed (${err.message ?: "unknown error"}). Refresh the link from the source page."
            )
        }
    }
}
