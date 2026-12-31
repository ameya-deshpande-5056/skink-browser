package org.skink.browser.downloads

import java.io.IOException

/**
 * Retry/backoff helper for download transfers. Honors HTTP Retry-After hints
 * when the failed attempt recorded one in its message.
 */
object RetryPolicy {
    const val MAX_DELAY_MS = 60_000L

    fun isRetriable(error: Throwable): Boolean {
        val message = error.message.orEmpty().lowercase()
        if (error is IOException) return true
        if (message.contains("timeout") || message.contains("timed out")) return true
        if (message.contains("connection") || message.contains("unknownhost") || message.contains("network")) return true
        if (message.contains("http 5") || message.contains("http 408") || message.contains("http 429")) return true
        if (message.contains("incomplete segmented transfer") || message.contains("unexpected end")) return true
        return false
    }

    fun retryDelayMs(attempt: Int, baseDelayMs: Long, errorMessage: String?): Long {
        val msg = errorMessage.orEmpty()
        val retryAfter = Regex("retry-after-ms=(\\d+)").find(msg)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (retryAfter != null && retryAfter >= 0) return retryAfter.coerceAtMost(MAX_DELAY_MS)
        val exp = (attempt - 1).coerceIn(0, 10)
        val base = baseDelayMs.coerceAtLeast(0L)
        return (base shl exp).coerceAtMost(MAX_DELAY_MS)
    }

    fun retryAfterMillis(header: String?): Long {
        val raw = header?.trim().orEmpty()
        if (raw.isEmpty()) return 0L
        raw.toLongOrNull()?.let { secs -> return (secs * 1000L).coerceAtLeast(0L) }
        return runCatching {
            val date = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US)
                .apply { timeZone = java.util.TimeZone.getTimeZone("GMT") }
                .parse(raw)
            (date.time - System.currentTimeMillis()).coerceAtLeast(0L)
        }.getOrDefault(0L)
    }
}
