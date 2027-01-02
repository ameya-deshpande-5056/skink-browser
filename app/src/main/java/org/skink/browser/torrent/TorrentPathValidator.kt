package org.skink.browser.torrent

import java.io.File
import java.io.IOException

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

    /**
     * Resolves a torrent entry name under [saveDir] for deletion. Returns null when the
     * name is unsafe or the resolved path escapes [saveDir].
     */
    fun safeTargetInside(saveDir: File, name: String): File? {
        if (!isSafeEntryPath(name)) return null
        return try {
            val base = saveDir.canonicalFile
            val target = File(base, name).canonicalFile
            if (target == base) return null
            if (!target.path.startsWith(base.path + File.separator)) return null
            target
        } catch (_: IOException) {
            null
        }
    }
}
