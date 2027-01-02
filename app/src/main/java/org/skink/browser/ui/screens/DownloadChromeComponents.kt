package org.skink.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.downloads.SegmentInfo
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.ui.components.downloadStatusColor
import org.skink.browser.ui.theme.ChromeThemeTokens
import java.util.Locale

internal fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
internal fun ChromeStatusPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(12.dp),
                tint = color
            )
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp
            ).tabular(),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ChromeTagChip(
    label: String,
    modifier: Modifier = Modifier,
    accent: Color? = null,
    icon: ImageVector? = null
) {
    val chrome = ChromeThemeTokens.colors
    val tint = accent ?: chrome.secondaryText
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .border(0.75.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(11.dp),
                tint = tint
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Medium
            ).tabular(),
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact horizontal multi-connection segment visualizer (up to 32 segments).
 * Each cell represents one segment's written proportion with color matching its state.
 */
@Composable
internal fun SegmentMapBar(
    segments: List<SegmentInfo>,
    fallbackProgress: Float,
    fallbackColor: Color,
    modifier: Modifier = Modifier,
    heightDp: Int = 6
) {
    val chrome = ChromeThemeTokens.colors
    val visibleSegments = if (segments.size > 32) segments.take(32) else segments

    if (visibleSegments.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .clip(CircleShape)
                .background(chrome.omnibox)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fallbackProgress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(fallbackColor)
            )
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(CircleShape),
        horizontalArrangement = Arrangement.spacedBy(1.5.dp)
    ) {
        visibleSegments.forEach { seg ->
            val segTotal = (seg.end - seg.start + 1).coerceAtLeast(1L)
            val segFraction = (seg.written.toFloat() / segTotal.toFloat()).coerceIn(0f, 1f)
            val segColor = downloadStatusColor(seg.status)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(chrome.tabDivider.copy(alpha = 0.25f))
            ) {
                if (segFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(segFraction)
                            .fillMaxHeight()
                            .background(segColor)
                    )
                }
            }
        }
    }
}

@Composable
internal fun TorrentRatioBar(
    ratio: Float,
    targetRatio: Float,
    modifier: Modifier = Modifier
) {
    val chrome = ChromeThemeTokens.colors
    val safeTarget = targetRatio.coerceAtLeast(0.1f)
    val fraction = (ratio / safeTarget).coerceIn(0f, 1f)
    val reached = ratio >= safeTarget
    val barColor = if (reached) Color(0xFF1E8E3E) else chrome.omniboxFocusRing

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Share ratio ${String.format(Locale.US, "%.2f", ratio)} / ${String.format(Locale.US, "%.1f", safeTarget)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp).tabular(),
                color = chrome.secondaryText
            )
            if (reached) {
                Text(
                    text = "Auto-stop reached",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = barColor
                )
            }
        }
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(chrome.tabDivider.copy(alpha = 0.25f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
    }
}

internal data class MediaStreamStage(
    val badgeLabel: String,
    val stageDetail: String
)

internal fun mediaStreamBadgeOf(record: DownloadRecord): MediaStreamStage? {
    val urlLower = record.url.lowercase(Locale.US)
    val nameLower = record.displayName.lowercase(Locale.US)
    val errLower = record.errorMessage.lowercase(Locale.US)
    val isHls = urlLower.contains(".m3u8") || nameLower.endsWith(".m3u8") || urlLower.contains("hls")
    val isDash = urlLower.contains(".mpd") || nameLower.endsWith(".mpd")
    val isRemux = errLower.contains("remux") || errLower.contains("ffmpeg") ||
        (isHls && record.status == DownloadStatus.COMPLETED)

    val isAes128 = errLower.contains("aes-128") || errLower.contains("aes128") || urlLower.contains("aes128")

    return when {
        isRemux && record.status.isActive -> MediaStreamStage("Remuxing", "FFmpeg container remux")
        isHls && isAes128 -> MediaStreamStage("HLS · AES-128", "Encrypted stream segments")
        isHls -> MediaStreamStage(
            "HLS",
            if (record.status == DownloadStatus.DOWNLOADING) "Downloading stream segments" else "Adaptive stream"
        )
        isDash -> MediaStreamStage(
            "DASH",
            if (record.status == DownloadStatus.DOWNLOADING) "Downloading media segments" else "Adaptive stream"
        )
        else -> null
    }
}

internal fun expiredHostProviderOf(record: DownloadRecord): String? {
    if (record.status != DownloadStatus.FAILED) return null
    val urlLower = record.url.lowercase(Locale.US)
    val targetLower = record.request.refreshTarget.lowercase(Locale.US)
    val errLower = record.errorMessage.lowercase(Locale.US)
    val looksExpired = errLower.contains("403") || errLower.contains("410") ||
        errLower.contains("expired") || errLower.contains("refresh") ||
        errLower.contains("changed") || errLower.contains("link")
    if (!looksExpired) return null
    return when {
        urlLower.contains("mediafire") || targetLower.contains("mediafire") -> "MediaFire"
        urlLower.contains("drive.google") || urlLower.contains("googleusercontent") || targetLower.contains("drive.google") -> "Google Drive"
        urlLower.contains("gofile") || targetLower.contains("gofile") -> "GoFile"
        else -> null
    }
}

internal fun torrentDisplayStatus(torrent: TorrentItemState): String = when {
    torrent.totalBytes <= 0L && torrent.status == DownloadStatus.CONNECTING -> "Metadata"
    torrent.seeding -> "Seeding"
    torrent.status == DownloadStatus.DOWNLOADING -> "Downloading"
    torrent.status == DownloadStatus.PAUSED -> "Paused"
    torrent.status == DownloadStatus.QUEUED -> "Queued"
    torrent.status == DownloadStatus.COMPLETED -> "Completed"
    torrent.status == DownloadStatus.FAILED -> "Failed"
    else -> "Queued"
}

internal fun downloadDisplayStatus(status: DownloadStatus): String = when (status) {
    DownloadStatus.DOWNLOADING, DownloadStatus.CONNECTING -> "Active"
    DownloadStatus.PAUSED -> "Paused"
    DownloadStatus.QUEUED -> "Queued"
    DownloadStatus.FAILED -> "Failed"
    DownloadStatus.COMPLETED -> "Completed"
    DownloadStatus.CANCELED -> "Canceled"
}

internal fun torrentTransportChips(torrent: TorrentItemState): List<String> {
    val chips = mutableListOf<String>()
    if (torrent.sequential) chips.add("Sequential")
    if (torrent.streaming) chips.add("Streaming")
    val hasDht = torrent.peers.any { it.connectionType.contains("DHT", ignoreCase = true) } ||
        (torrent.trackers.isEmpty() && torrent.numPeers > 0)
    val hasPex = torrent.peers.any { it.connectionType.contains("PEX", ignoreCase = true) }
    val hasEncrypted = torrent.peers.any {
        it.connectionType.contains("ENC", ignoreCase = true) ||
            it.connectionType.contains("RC4", ignoreCase = true) ||
            it.connectionType.contains("SSL", ignoreCase = true)
    }
    if (hasDht) chips.add("DHT")
    if (hasPex) chips.add("PEX")
    if (hasEncrypted) chips.add("Encrypted")
    return chips
}
