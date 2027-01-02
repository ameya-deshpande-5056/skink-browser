package org.skink.browser.downloads

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.net.URLDecoder
import java.util.Locale

@Serializable
enum class DownloadStatus {
    QUEUED,
    CONNECTING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED;

    val isTerminal: Boolean get() = this == COMPLETED || this == FAILED || this == CANCELED
    val isActive: Boolean get() = this == QUEUED || this == CONNECTING || this == DOWNLOADING
}

@Serializable
enum class FileConflictPolicy {
    AUTO_RENAME,
    OVERWRITE,
    SKIP
}

enum class MeteredNetworkPolicy {
    ALLOW,
    HOLD_NEW,
    PAUSE_ACTIVE
}

@Serializable
data class SegmentInfo(
    val index: Int = 0,
    val start: Long = 0,
    val end: Long = 0,
    val written: Long = 0,
    val durableWritten: Long = 0,
    val status: DownloadStatus = DownloadStatus.QUEUED
)

@Serializable
data class CookieRecord(
    val name: String,
    val value: String,
    val domain: String,
    val hostOnly: Boolean = false,
    val path: String = "/",
    val secure: Boolean = false,
    val httpOnly: Boolean = false,
    val session: Boolean = false,
    val expirationDate: Long = 0
)

data class DohPreset(
    val id: String,
    val name: String,
    val url: String
)

object DohPresets {
    val all = listOf(
        DohPreset("system", "System DNS", ""),
        DohPreset("cloudflare", "Cloudflare", "https://cloudflare-dns.com/dns-query"),
        DohPreset("google", "Google", "https://dns.google/dns-query"),
        DohPreset("quad9", "Quad9", "https://dns.quad9.net/dns-query"),
        DohPreset("custom", "Custom", "")
    )

    fun resolve(presetOrUrl: String): String {
        val trimmed = presetOrUrl.trim()
        if (trimmed.isEmpty() || trimmed.equals("system", ignoreCase = true)) return ""
        all.firstOrNull { it.id.equals(trimmed, ignoreCase = true) && it.url.isNotEmpty() }?.let { return it.url }
        return trimmed
    }
}

@Serializable
data class DomainRule(
    val domain: String,
    val includeSubdomains: Boolean = true,
    val maxSegments: Int = 0,
    val maxConcurrentDownloads: Int = 0,
    val speedLimitBytesPerSecond: Long = 0,
    val customUserAgent: String = "",
    val customHeaders: Map<String, String> = emptyMap()
) {
    fun matchesHost(host: String): Boolean {
        val h = normalizeDomain(host)
        val d = normalizeDomain(domain)
        if (h.isEmpty() || d.isEmpty()) return false
        return h == d || (includeSubdomains && h.endsWith(".$d"))
    }

    companion object {
        fun normalizeDomain(raw: String): String = raw.trim().lowercase(Locale.US).trimStart('.')

        fun findBestMatch(rules: List<DomainRule>, host: String): DomainRule? {
            return rules
                .filter { it.matchesHost(host) }
                .maxByOrNull { normalizeDomain(it.domain).length }
        }
    }
}

@Serializable
data class DownloadRequest(
    val scheduleId: String = "",
    val existingId: String = "",
    val url: String,
    val refreshTarget: String = "",
    val siteAdapterToken: String = "",
    val siteAdapterHint: String = "",
    val pageTitle: String = "",
    val browserTlsProfile: String = "auto",
    val enableSemanticNaming: Boolean = true,
    val targetPath: String = "",
    val category: String = "",
    val queueName: String = "Main",
    val username: String = "",
    val password: String = "",
    val proxyUrl: String = "",
    val dohUrl: String = "",
    val checksumAlgorithm: String = "sha256",
    val expectedChecksum: String = "",
    val completionIntentPackage: String = "",
    val completionMoveDirectory: String = "",
    val httpMethod: String = "GET",
    val requestBody: ByteArray = ByteArray(0),
    val scheduledAtMs: Long = 0L,
    val windowStartSec: Int = 0,
    val windowEndSec: Int = 86399,
    val allowedWeekdays: Int = 0x7f,
    val headers: Map<String, String> = emptyMap(),
    val segments: Int = 8,
    val perHostConnectionLimit: Int = 16,
    val dynamicSegmentation: Boolean = true,
    val removeRecordOnCompletion: Boolean = false,
    val maxRetries: Int = 5,
    val retryBaseDelayMs: Int = 1000,
    val connectTimeoutSeconds: Int = 15,
    val lowSpeedTimeoutSeconds: Int = 60,
    val maximumRedirects: Int = 20,
    val allowPrivateNetworkRedirects: Boolean = false,
    val insecureSkipSslVerification: Boolean = false,
    val priority: Int = 0,
    val repeatIntervalSeconds: Int = 0,
    val fileConflictPolicy: FileConflictPolicy = FileConflictPolicy.AUTO_RENAME,
    val speedLimitBytesPerSecond: Long = 0,
    val sessionDataLimitBytes: Long = 0,
    val expectedTotalBytes: Long = -1,
    val entityTag: String = "",
    val lastModified: String = "",
    val cookies: List<CookieRecord> = emptyList(),
    val resumeSegments: List<SegmentInfo> = emptyList(),
    val isPrivateTab: Boolean = false
)

@Serializable
data class DownloadRecord(
    val id: String,
    val url: String,
    val targetPath: String,
    val category: String,
    val totalBytes: Long = -1,
    val completedBytes: Long = 0,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    /** True only when the metered-network policy paused this record. Not saved to disk. */
    @Transient val pausedByMetered: Boolean = false,
    val speedBytesPerSec: Double = 0.0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis(),
    val segments: List<SegmentInfo> = emptyList(),
    val request: DownloadRequest,
    val errorMessage: String = "",
    val displayName: String = "",
    val mimeType: String = "",
    val httpStatusCode: Int = 0,
    val serverFileName: String = "",
    val completedAtMs: Long = 0L,
    val retryCount: Int = 0,
    val actualChecksum: String = ""
)

object DownloadCategories {
    private val compressed = setOf("7z", "bz2", "gz", "iso", "rar", "tar", "xz", "zip", "zst")
    private val documents = setOf(
        "csv", "doc", "docx", "epub", "html", "md", "ods", "odt",
        "pdf", "ppt", "pptx", "rtf", "srt", "txt", "vtt", "xls", "xlsx"
    )
    private val music = setOf("aac", "flac", "m4a", "mp3", "oga", "ogg", "opus", "wav", "wma")
    private val programs = setOf("apk", "appimage", "bin", "deb", "exe", "flatpak", "flatpakref", "msi", "rpm", "run", "sh")
    private val videos = setOf("avi", "flv", "m2ts", "m3u8", "m4v", "mkv", "mov", "mp4", "mpd", "mpeg", "mpg", "ts", "webm", "wmv")
    private val images = setOf("avif", "bmp", "gif", "heic", "jpeg", "jpg", "png", "svg", "tif", "tiff", "webp")

    fun categoryForName(name: String, isAdaptiveMedia: Boolean = false): String {
        if (isAdaptiveMedia) return "Video"
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when {
            ext in compressed -> "Compressed"
            ext in documents -> "Documents"
            ext in music -> "Music"
            ext in programs -> "Programs"
            ext in videos -> "Video"
            ext in images -> "Images"
            else -> "General"
        }
    }

    fun mimeTypeForName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "7z" -> "application/x-7z-compressed"
            "rar" -> "application/vnd.rar"
            "apk" -> "application/vnd.android.package-archive"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "txt" -> "text/plain"
            "html" -> "text/html"
            else -> "application/octet-stream"
        }
    }

    fun extensionFromMime(mimeType: String): String {
        val clean = mimeType.substringBefore(';').trim().lowercase(Locale.US)
        return when (clean) {
            "video/mp4" -> "mp4"
            "video/webm" -> "webm"
            "video/x-matroska" -> "mkv"
            "video/quicktime" -> "mov"
            "video/mp2t" -> "ts"
            "audio/mp4", "audio/x-m4a" -> "m4a"
            "audio/mpeg" -> "mp3"
            "audio/opus" -> "opus"
            "audio/ogg" -> "ogg"
            "audio/flac" -> "flac"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/aac" -> "aac"
            "application/pdf" -> "pdf"
            "application/zip" -> "zip"
            "application/x-7z-compressed" -> "7z"
            "application/vnd.rar", "application/x-rar-compressed" -> "rar"
            "application/gzip" -> "gz"
            "application/vnd.android.package-archive" -> "apk"
            "image/png" -> "png"
            "image/jpeg" -> "jpg"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "text/vtt" -> "vtt"
            "application/x-subrip" -> "srt"
            else -> ""
        }
    }

    fun safeSuggestedFilename(value: String): String {
        val decoded = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
        val leaf = decoded.substringAfterLast('/').substringAfterLast('\\')
            .replace("..", "")
            .replace(Regex("[/\\\\:*?\"<>|\\x00-\\x1f]"), "_")
            .trim()
        return leaf.ifEmpty { "download.bin" }
    }
}
