package org.skink.browser.downloads

import java.util.Locale

/**
 * 1DM-style file-type subfolder categorization for user-selected SAF download folders.
 */
object DownloadCategoryResolver {
    const val VIDEOS = "Videos"
    const val MUSIC = "Music"
    const val IMAGES = "Images"
    const val DOCUMENTS = "Documents"
    const val COMPRESSED = "Compressed"
    const val PROGRAMS = "Programs"
    const val TORRENTS = "Torrents"
    const val GENERAL = "General"

    private val videoExtensions = setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "flv", "ts", "m3u8", "mpd")
    private val musicExtensions = setOf("mp3", "flac", "m4a", "aac", "ogg", "opus", "wav", "wma")
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "avif", "heic")
    private val documentExtensions = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "epub", "rtf")
    private val compressedExtensions = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "zst")
    private val programExtensions = setOf("apk", "apks", "xapk", "exe", "msi", "dmg", "deb", "rpm", "appimage", "iso")
    private val torrentExtensions = setOf("torrent")
    private val genericExtensions = setOf("", "bin", "dat", "download", "tmp")

    fun resolveCategory(
        fileName: String,
        mimeType: String? = null,
        isTorrent: Boolean = false
    ): String {
        if (isTorrent) return TORRENTS

        val lowerName = fileName.trim().lowercase(Locale.US)
        if (lowerName.endsWith(".tar.gz") ||
            lowerName.endsWith(".tar.bz2") ||
            lowerName.endsWith(".tar.xz") ||
            lowerName.endsWith(".tar.zst")
        ) {
            return COMPRESSED
        }

        val ext = lowerName.substringAfterLast('.', missingDelimiterValue = "")
        if (ext.isNotEmpty() && ext !in genericExtensions) {
            categoryForExtension(ext)?.let { return it }
        }

        categoryForMimeType(mimeType)?.let { return it }

        return GENERAL
    }

    private fun categoryForExtension(ext: String): String? = when (ext) {
        in torrentExtensions -> TORRENTS
        in videoExtensions -> VIDEOS
        in musicExtensions -> MUSIC
        in imageExtensions -> IMAGES
        in documentExtensions -> DOCUMENTS
        in compressedExtensions -> COMPRESSED
        in programExtensions -> PROGRAMS
        else -> null
    }

    private fun categoryForMimeType(rawMime: String?): String? {
        val mime = rawMime?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
        if (mime.isEmpty()) return null
        return when {
            mime.startsWith("video/") -> VIDEOS
            mime.startsWith("audio/") -> MUSIC
            mime.startsWith("image/") -> IMAGES
            mime.startsWith("text/") || mime == "application/pdf" -> DOCUMENTS
            mime == "application/x-bittorrent" -> TORRENTS
            mime == "application/zip" ||
                mime == "application/x-7z-compressed" ||
                mime == "application/x-rar-compressed" ||
                mime == "application/gzip" ||
                mime == "application/x-tar" -> COMPRESSED
            mime == "application/vnd.android.package-archive" -> PROGRAMS
            else -> null
        }
    }
}
