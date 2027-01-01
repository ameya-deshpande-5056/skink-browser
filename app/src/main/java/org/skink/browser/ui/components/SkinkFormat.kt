package org.skink.browser.ui.components

import org.skink.browser.downloads.DownloadStatus
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "Unknown"
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KiB", "MiB", "GiB", "TiB")
    var value = bytes / 1024.0
    var unitIndex = 0
    while (value >= 1024.0 && unitIndex < units.lastIndex) {
        value /= 1024.0
        unitIndex++
    }
    val pattern = if (value >= 100) "%.0f %s" else if (value >= 10) "%.1f %s" else "%.2f %s"
    return pattern.format(Locale.getDefault(), value, units[unitIndex])
}

fun formatSpeed(bytesPerSecond: Double): String {
    if (bytesPerSecond <= 0.0) return "0 B/s"
    return "${formatBytes(bytesPerSecond.toLong())}/s"
}

fun formatEta(seconds: Long): String {
    if (seconds < 0) return "Unknown"
    if (seconds < 60) return "${seconds}s"
    val mins = seconds / 60
    if (mins < 60) return "${mins}m ${seconds % 60}s"
    val hours = mins / 60
    if (hours < 24) return "${hours}h ${mins % 60}m"
    return "${hours / 24}d ${hours % 24}h"
}

fun formatPercent(fraction: Float): String = "${(fraction.coerceIn(0f, 1f) * 100f).roundToInt()}%"

fun formatDateTime(ms: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault()).format(Date(ms))

fun formatTime(ms: Long): String =
    DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault()).format(Date(ms))

fun formatDay(ms: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault()).format(Date(ms))

fun formatCount(value: Int): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

fun downloadStatusLabel(status: DownloadStatus): String = when (status) {
    DownloadStatus.QUEUED -> "Queued"
    DownloadStatus.CONNECTING -> "Connecting"
    DownloadStatus.DOWNLOADING -> "Downloading"
    DownloadStatus.PAUSED -> "Paused"
    DownloadStatus.COMPLETED -> "Completed"
    DownloadStatus.FAILED -> "Failed"
    DownloadStatus.CANCELED -> "Canceled"
}

fun hostOf(url: String): String {
    if (url.isBlank() || url == "about:blank") return ""
    return runCatching { android.net.Uri.parse(url).host }.getOrNull().orEmpty().removePrefix("www.")
}

fun monogramOf(title: String, fallback: String): String {
    val source = title.trim().ifBlank { fallback.trim() }
    val letter = source.firstOrNull { it.isLetterOrDigit() } ?: '?'
    return letter.uppercaseChar().toString()
}
