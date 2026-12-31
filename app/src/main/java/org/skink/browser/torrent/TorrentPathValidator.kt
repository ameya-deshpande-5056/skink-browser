package org.skink.browser.torrent

/**
 * Validates torrent file paths against path traversal, drive prefixes, and absolute paths.
 */
object TorrentPathValidator {
    private val drivePrefix = Regex("^[A-Za-z]:[/\\\\]")

    fun isSafeEntryPath(rawPath: String): Boolean {
        if (rawPath.isBlank()) return false
        val normalized = rawPath.replace('\\', '/')
        if (normalized.startsWith("/") || drivePrefix.containsMatchIn(normalized)) return false
        val segments = normalized.split('/')
        if (segments.any { it == ".." || it == "." || it.contains('\u0000') }) return false
        return true
    }
}
