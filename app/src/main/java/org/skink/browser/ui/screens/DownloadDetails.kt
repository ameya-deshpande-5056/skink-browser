package org.skink.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.skink.browser.downloads.DownloadCategories
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.downloads.FileConflictPolicy
import org.skink.browser.torrent.TorrentFilePriority
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.ui.components.SkinkDownloadStatusBadge
import org.skink.browser.ui.components.SkinkKeyValueRow
import org.skink.browser.ui.components.SkinkNumberStepper
import org.skink.browser.ui.components.SkinkProgressBar
import org.skink.browser.ui.components.SkinkSectionDivider
import org.skink.browser.ui.components.SkinkSettingSwitchRow
import org.skink.browser.ui.components.SkinkStatusBadge
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.downloadCategoryIcon
import org.skink.browser.ui.components.downloadStatusColor
import org.skink.browser.ui.components.downloadStatusLabel
import org.skink.browser.ui.components.formatBytes
import org.skink.browser.ui.components.formatDateTime
import org.skink.browser.ui.components.formatEta
import org.skink.browser.ui.components.formatPercent
import org.skink.browser.ui.components.formatSpeed
import org.skink.browser.ui.components.humanReadableError
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.SkinkPillShape
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import java.io.File
import java.util.Locale

@Composable
private fun CompactDetailCell(label: String, value: String, modifier: Modifier = Modifier) {
    val chrome = ChromeThemeTokens.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = chrome.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.bodyMedium.tabular(), color = chrome.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DetailsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = SkinkSpacing.lg, end = SkinkSpacing.lg, top = SkinkSpacing.lg, bottom = SkinkSpacing.xs)
    )
}

@Composable
private fun DetailsTopBar(
    title: String,
    showBack: Boolean,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = if (showBack) SkinkSpacing.xs else SkinkSpacing.lg, end = SkinkSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBack) {
            SkinkTouchIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = SkinkSpacing.sm)
        )
        actions()
    }
    HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadDetailsPane(
    record: DownloadRecord,
    showBack: Boolean,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    onRequestRemove: (deleteFile: Boolean) -> Unit,
    onOpenSourcePage: () -> Unit,
    onUpdateRequest: ((DownloadRequest) -> Unit)? = null,
    onCopyText: (String) -> Unit = {},
    onRename: (() -> Unit)? = null,
    onReplaceExpiredUrl: ((String) -> Unit)? = null
) {
    var showMenu by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }
    var showReplaceUrl by remember { mutableStateOf(false) }
    var replaceUrlInput by remember(record.id, record.url) { mutableStateOf("") }
    val isContentUri = record.targetPath.startsWith("content://")
    val displayName = record.displayName.ifBlank {
        if (isContentUri) "Downloaded file" else File(record.targetPath).name
    }
    val fileExists = isContentUri || File(record.targetPath).exists()
    val fraction = if (record.totalBytes > 0) {
        (record.completedBytes.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val remainingBytes = if (record.totalBytes > 0) (record.totalBytes - record.completedBytes).coerceAtLeast(0L) else -1L
    val etaSeconds = if (record.status == DownloadStatus.DOWNLOADING && record.speedBytesPerSec > 0.0 && remainingBytes > 0) {
        (remainingBytes / record.speedBytesPerSec).toLong()
    } else -1L
    val averageSpeed = if (record.completedBytes > 0 && record.status == DownloadStatus.COMPLETED) {
        val endTime = if (record.completedAtMs > 0) record.completedAtMs else record.updatedAtMs
        val elapsed = (endTime - record.createdAtMs).coerceAtLeast(1L)
        record.completedBytes * 1000.0 / elapsed
    } else 0.0
    val mimeType = record.mimeType.ifBlank {
        if (record.status == DownloadStatus.COMPLETED) DownloadCategories.mimeTypeForName(displayName) else ""
    }

    val chrome = ChromeThemeTokens.colors
    val mediaStage = remember(record.url, record.displayName, record.errorMessage, record.status) {
        mediaStreamBadgeOf(record)
    }
    val expiredHost = remember(record.url, record.request.refreshTarget, record.errorMessage, record.status) {
        expiredHostProviderOf(record)
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = chrome.omnibox,
        contentWindowInsets = if (showBack) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(chrome.toolbar)
            ) {
                DetailsTopBar(title = "Download details", showBack = showBack, onBack = onBack) {
                    Box {
                        SkinkTouchIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Download actions",
                            tint = chrome.iconTint,
                            onClick = { showMenu = true }
                        )
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Copy link") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                onClick = { showMenu = false; onCopyText(record.url) }
                            )
                            if (record.status == DownloadStatus.FAILED) {
                                DropdownMenuItem(
                                    text = { Text("Refresh link") },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                    onClick = { showMenu = false; onOpenSourcePage() }
                                )
                            }
                            if (onRename != null && record.status == DownloadStatus.COMPLETED) {
                                DropdownMenuItem(
                                    text = { Text("Rename") },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                    onClick = { showMenu = false; onRename() }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Remove from list") },
                                leadingIcon = { Icon(Icons.Rounded.Cancel, null) },
                                onClick = { showMenu = false; onRequestRemove(false) }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete file") },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = { showMenu = false; onRequestRemove(true) }
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = SkinkSpacing.xxl)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(SkinkSizes.iconTileLarge)
                            .clip(RoundedCornerShape(14.dp))
                            .background(chrome.activeTab),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            downloadCategoryIcon(record.category),
                            contentDescription = null,
                            modifier = Modifier.size(SkinkSizes.iconMd),
                            tint = chrome.iconTint
                        )
                    }
                    Spacer(Modifier.width(SkinkSpacing.md))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = chrome.primaryText,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ChromeStatusPill(
                                label = downloadDisplayStatus(record.status),
                                color = downloadStatusColor(record.status)
                            )
                            if (mediaStage != null) {
                                ChromeTagChip(label = mediaStage.badgeLabel, accent = chrome.omniboxFocusRing)
                            }
                            if (expiredHost != null) {
                                ChromeTagChip(label = "$expiredHost link expired", accent = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg)) {
                    if (record.status == DownloadStatus.CONNECTING && record.totalBytes <= 0) {
                        SkinkProgressBar(progress = null, color = chrome.omniboxFocusRing)
                    } else if (record.totalBytes > 0) {
                        SegmentMapBar(
                            segments = record.segments,
                            fallbackProgress = fraction,
                            fallbackColor = downloadStatusColor(record.status),
                            heightDp = 8
                        )
                        Spacer(Modifier.height(SkinkSpacing.xs))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatPercent(fraction), style = MaterialTheme.typography.titleSmall.tabular(), color = chrome.primaryText)
                            Text(
                                "${formatBytes(record.completedBytes)} of ${formatBytes(record.totalBytes)}",
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                color = chrome.secondaryText
                            )
                        }
                    } else {
                        Text(
                            if (record.completedBytes > 0) "${formatBytes(record.completedBytes)} downloaded" else "Waiting for file size",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = chrome.secondaryText
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                ) {
                    when {
                        record.status.isActive -> {
                            Button(
                                onClick = onPause,
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) {
                                Icon(Icons.Rounded.Pause, null, modifier = Modifier.size(SkinkSizes.iconSm))
                                Spacer(Modifier.width(SkinkSpacing.xs))
                                Text("Pause")
                            }
                            OutlinedButton(
                                onClick = onCancel,
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) {
                                Icon(Icons.Rounded.Cancel, null, modifier = Modifier.size(SkinkSizes.iconSm))
                                Spacer(Modifier.width(SkinkSpacing.xs))
                                Text("Cancel")
                            }
                        }
                        record.status == DownloadStatus.PAUSED -> {
                            Button(
                                onClick = onResume,
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(SkinkSizes.iconSm))
                                Spacer(Modifier.width(SkinkSpacing.xs))
                                Text("Resume")
                            }
                            OutlinedButton(
                                onClick = onCancel,
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Cancel") }
                        }
                        record.status == DownloadStatus.FAILED -> {
                            Button(
                                onClick = onResume,
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(SkinkSizes.iconSm))
                                Spacer(Modifier.width(SkinkSpacing.xs))
                                Text("Retry")
                            }
                            OutlinedButton(
                                onClick = onOpenSourcePage,
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Open source page") }
                            if (onReplaceExpiredUrl != null) {
                                OutlinedButton(
                                    onClick = {
                                        replaceUrlInput = ""
                                        showReplaceUrl = true
                                    },
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                ) { Text("Replace link") }
                            }
                        }
                        record.status == DownloadStatus.CANCELED -> {
                            Button(
                                onClick = onResume,
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Resume") }
                        }
                        record.status == DownloadStatus.COMPLETED -> {
                            if (fileExists) {
                                Button(
                                    onClick = onOpenWith,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                ) {
                                    Icon(
                                        Icons.Rounded.OpenInNew,
                                        null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(SkinkSizes.iconSm)
                                    )
                                    Spacer(Modifier.width(SkinkSpacing.xs))
                                    Text("Open with", color = MaterialTheme.colorScheme.onPrimary)
                                }
                            }
                            OutlinedButton(
                                onClick = onShare,
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) {
                                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(SkinkSizes.iconSm))
                                Spacer(Modifier.width(SkinkSpacing.xs))
                                Text("Share")
                            }
                        }
                    }
                }

                if (record.status == DownloadStatus.FAILED && record.errorMessage.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = SkinkShapes.medium,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                    ) {
                        Column(modifier = Modifier.padding(SkinkSpacing.md)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(SkinkSizes.iconSm)
                                )
                                Spacer(Modifier.width(SkinkSpacing.sm))
                                Text(
                                    "Download failed",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Spacer(Modifier.height(SkinkSpacing.xs))
                            Text(
                                humanReadableError(record.errorMessage),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            if (humanReadableError(record.errorMessage) != record.errorMessage) {
                                Spacer(Modifier.height(SkinkSpacing.xs))
                                Text(
                                    record.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            TextButton(onClick = onOpenSourcePage) {
                                Text("Refresh link", color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("Transfer")
                if (record.status == DownloadStatus.COMPLETED) {
                    val connCount = if (record.segments.isNotEmpty()) record.segments.size else record.request.segments.coerceAtLeast(1)
                    Surface(
                        color = chrome.activeTab,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SkinkSpacing.lg, vertical = 4.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CompactDetailCell("Total size", if (record.totalBytes > 0) formatBytes(record.totalBytes) else formatBytes(record.completedBytes), Modifier.weight(1f))
                                CompactDetailCell("Connections used", connCount.toString(), Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CompactDetailCell("Average speed", if (averageSpeed > 0.0) formatSpeed(averageSpeed) else "—", Modifier.weight(1f))
                                CompactDetailCell("Completed", formatDateTime(if (record.completedAtMs > 0) record.completedAtMs else record.updatedAtMs), Modifier.weight(1f))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CompactDetailCell("Started", formatDateTime(record.createdAtMs), Modifier.weight(1f))
                                CompactDetailCell("Retries", record.retryCount.toString(), Modifier.weight(1f))
                            }
                        }
                    }
                } else {
                    SkinkKeyValueRow("Status", downloadStatusLabel(record.status))
                    SkinkKeyValueRow(
                        "Speed",
                        if (record.status == DownloadStatus.DOWNLOADING) formatSpeed(record.speedBytesPerSec) else "Not active"
                    )
                    SkinkKeyValueRow(
                        "Downloaded",
                        if (record.totalBytes > 0) {
                            "${formatBytes(record.completedBytes)} of ${formatBytes(record.totalBytes)}"
                        } else formatBytes(record.completedBytes)
                    )
                    SkinkKeyValueRow(
                        "Remaining",
                        if (remainingBytes >= 0) formatBytes(remainingBytes) else "Unknown"
                    )
                    SkinkKeyValueRow(
                        "Estimated time",
                        if (etaSeconds >= 0) formatEta(etaSeconds) else "Not available"
                    )
                    SkinkKeyValueRow(
                        "Connections",
                        if (record.segments.isEmpty()) {
                            "${record.request.segments} requested"
                        } else {
                            val activeSegments = record.segments.count {
                                it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.CONNECTING
                            }
                            "$activeSegments active of ${record.segments.size} segments"
                        }
                    )
                    SkinkKeyValueRow("Started", formatDateTime(record.createdAtMs))
                    SkinkKeyValueRow("Last update", formatDateTime(record.updatedAtMs))
                    SkinkKeyValueRow("Retries", record.retryCount.toString())
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("File")
                SkinkKeyValueRow("Name", displayName)
                SkinkKeyValueRow("Type", record.category)
                SkinkKeyValueRow("MIME type", mimeType.ifBlank { "Not available" })
                SkinkKeyValueRow("Server file name", record.serverFileName.ifBlank { "Not provided" })
                SkinkKeyValueRow("HTTP status", if (record.httpStatusCode > 0) record.httpStatusCode.toString() else "Not available")
                SkinkKeyValueRow("Size", if (record.totalBytes > 0) formatBytes(record.totalBytes) else "Unknown")
                SkinkKeyValueRow("Destination", record.targetPath)
                SkinkKeyValueRow("Source URL", record.url)
                if (record.request.pageTitle.isNotBlank()) {
                    SkinkKeyValueRow("Page title", record.request.pageTitle)
                }
                Row(modifier = Modifier.padding(horizontal = SkinkSpacing.lg)) {
                    TextButton(
                        onClick = { onCopyText(record.url) },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(SkinkSizes.iconSm))
                        Spacer(Modifier.width(SkinkSpacing.xs))
                        Text("Copy link")
                    }
                    if (record.targetPath.isNotBlank()) {
                        TextButton(
                            onClick = { onCopyText(record.targetPath) },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(SkinkSizes.iconSm))
                            Spacer(Modifier.width(SkinkSpacing.xs))
                            Text(if (isContentUri) "Copy file URI" else "Copy file path")
                        }
                    }
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("Segments (${record.segments.size})")
                if (record.segments.isEmpty()) {
                    if (record.status != DownloadStatus.COMPLETED) {
                        Text(
                            if (record.request.segments > 1) {
                                "Waiting for server range response. If unsupported, this download uses one connection."
                            } else {
                                "This download uses a single connection."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SkinkThemeTokens.semantic.mutedText,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                        )
                    } else {
                        Text(
                            "Completed with ${record.request.segments.coerceAtLeast(1)} connection(s).",
                            style = MaterialTheme.typography.bodySmall,
                            color = chrome.secondaryText,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                        )
                    }
                } else {
                    if (record.segments.size == 1 && record.request.segments > 1) {
                        Surface(
                            color = SkinkThemeTokens.semantic.warning.copy(alpha = 0.12f),
                            shape = SkinkShapes.medium,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                        ) {
                            Text(
                                "This server did not support segmented downloading. Skink used one connection.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(SkinkSpacing.md)
                            )
                        }
                    }
                    record.segments.forEach { segment ->
                        val segTotal = (segment.end - segment.start + 1).coerceAtLeast(1L)
                        val segFraction = (segment.written.toFloat() / segTotal.toFloat()).coerceIn(0f, 1f)
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "#${segment.index + 1} · ${formatBytes(segment.start)}–${formatBytes(segment.end)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    downloadStatusLabel(segment.status),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = downloadStatusColor(segment.status)
                                )
                            }
                            Spacer(Modifier.height(SkinkSpacing.xxs))
                            SkinkProgressBar(progress = segFraction, color = downloadStatusColor(segment.status))
                            Spacer(Modifier.height(SkinkSpacing.xxs))
                            Text(
                                "${formatBytes(segment.written)} written",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkinkThemeTokens.semantic.mutedText
                            )
                        }
                    }
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("Options")
                SkinkKeyValueRow("Parallel connections", record.request.segments.toString())
                SkinkKeyValueRow("Dynamic splitting", if (record.request.dynamicSegmentation) "On" else "Off")
                SkinkKeyValueRow(
                    "Speed limit",
                    if (record.request.speedLimitBytesPerSecond > 0) "${formatBytes(record.request.speedLimitBytesPerSecond)}/s" else "Unlimited"
                )
                SkinkKeyValueRow("Queue", record.request.queueName)
                SkinkKeyValueRow("Priority", record.request.priority.toString())
                SkinkKeyValueRow("Retry attempts", record.request.maxRetries.toString())
                SkinkKeyValueRow(
                    "If the file exists",
                    when (record.request.fileConflictPolicy) {
                        FileConflictPolicy.AUTO_RENAME -> "Rename the new file"
                        FileConflictPolicy.OVERWRITE -> "Overwrite the existing file"
                        FileConflictPolicy.SKIP -> "Skip the download"
                    }
                )
                SkinkKeyValueRow("File naming", if (record.request.enableSemanticNaming) "Use page title and file contents" else "Keep server file name")
                SkinkKeyValueRow(
                    "Expected checksum",
                    record.request.expectedChecksum.ifBlank { "None" }.let { value ->
                        if (value == "None") value else "${record.request.checksumAlgorithm.uppercase()} · $value"
                    }
                )
                if (record.actualChecksum.isNotBlank()) {
                    val verified = record.request.expectedChecksum.isNotBlank()
                    SkinkKeyValueRow(
                        "Checksum",
                        "${record.request.checksumAlgorithm.uppercase()} · ${record.actualChecksum}" +
                            if (verified) " · Verified" else ""
                    )
                }
                SkinkKeyValueRow("TLS verification", if (record.request.insecureSkipSslVerification) "Skipped" else "Strict")
                if (record.request.proxyUrl.isNotBlank()) {
                    SkinkKeyValueRow("Proxy", "Set")
                }
                SkinkKeyValueRow(
                    "Schedule",
                    if (record.request.scheduledAtMs > 0) "Starts ${formatDateTime(record.request.scheduledAtMs)}" else "Start now"
                )
                if (record.request.repeatIntervalSeconds > 0) {
                    SkinkKeyValueRow("Repeat", "Every ${formatEta(record.request.repeatIntervalSeconds.toLong())}")
                }
                if (record.request.sessionDataLimitBytes > 0) {
                    SkinkKeyValueRow("Session data limit", formatBytes(record.request.sessionDataLimitBytes))
                }
                if (onUpdateRequest != null) {
                    Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)) {
                        OutlinedButton(
                            onClick = { showEdit = true },
                            enabled = !record.status.isActive,
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Edit download options") }
                        if (record.status.isActive) {
                            Text(
                                "Pause the download before you change its options.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SkinkThemeTokens.semantic.mutedText,
                                modifier = Modifier.padding(top = SkinkSpacing.xs)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEdit && onUpdateRequest != null) {
        EditDownloadOptionsDialog(
            record = record,
            onDismiss = { showEdit = false },
            onSave = { updated ->
                showEdit = false
                onUpdateRequest(updated)
            }
        )
    }

    if (showReplaceUrl && onReplaceExpiredUrl != null) {
        val trimmedUrl = replaceUrlInput.trim()
        val isValidHttp = trimmedUrl.startsWith("http://", ignoreCase = true) ||
            trimmedUrl.startsWith("https://", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { showReplaceUrl = false },
            title = { Text("Replace expired link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                    Text(
                        "Paste a fresh download URL from the source page to resume this transfer in place.",
                        style = MaterialTheme.typography.bodySmall,
                        color = chrome.secondaryText
                    )
                    OutlinedTextField(
                        value = replaceUrlInput,
                        onValueChange = { replaceUrlInput = it },
                        label = { Text("New download URL") },
                        placeholder = { Text("https://…") },
                        singleLine = true,
                        isError = trimmedUrl.isNotEmpty() && !isValidHttp,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (trimmedUrl.isNotEmpty() && !isValidHttp) {
                        Text(
                            "Enter an http:// or https:// URL.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = isValidHttp,
                    onClick = {
                        showReplaceUrl = false
                        onReplaceExpiredUrl(trimmedUrl)
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Resume") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showReplaceUrl = false },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EditDownloadOptionsDialog(
    record: DownloadRecord,
    onDismiss: () -> Unit,
    onSave: (DownloadRequest) -> Unit
) {
    var segments by remember { mutableStateOf(record.request.segments.coerceIn(1, 32)) }
    var speedLimitKib by remember {
        mutableStateOf(
            if (record.request.speedLimitBytesPerSecond > 0) (record.request.speedLimitBytesPerSecond / 1024).toString() else ""
        )
    }
    var queueName by remember { mutableStateOf(record.request.queueName.ifBlank { "Main" }) }
    var retries by remember { mutableStateOf(record.request.maxRetries.coerceIn(0, 20)) }
    var priority by remember { mutableStateOf(record.request.priority.coerceIn(-100, 100)) }
    var conflictPolicy by remember { mutableStateOf(record.request.fileConflictPolicy) }
    var semanticNaming by remember { mutableStateOf(record.request.enableSemanticNaming) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download options") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Parallel connections", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    SkinkNumberStepper(
                        value = segments,
                        onValueChange = { segments = it.coerceIn(1, 32) },
                        range = 1..32
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = SkinkSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Priority", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    SkinkNumberStepper(
                        value = priority,
                        onValueChange = { priority = it.coerceIn(-100, 100) },
                        range = -100..100,
                        step = 10
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = SkinkSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Retry attempts", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    SkinkNumberStepper(
                        value = retries,
                        onValueChange = { retries = it.coerceIn(0, 20) },
                        range = 0..20
                    )
                }
                OutlinedTextField(
                    value = queueName,
                    onValueChange = { queueName = it },
                    label = { Text("Queue") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = SkinkSpacing.sm)
                )
                OutlinedTextField(
                    value = speedLimitKib,
                    onValueChange = { speedLimitKib = it.filter(Char::isDigit) },
                    label = { Text("Speed limit (KiB/s, empty for unlimited)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = SkinkSpacing.sm)
                )
                Text(
                    "If the file exists",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = SkinkSpacing.md, bottom = SkinkSpacing.xs)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                    listOf(
                        FileConflictPolicy.AUTO_RENAME to "Rename",
                        FileConflictPolicy.OVERWRITE to "Overwrite",
                        FileConflictPolicy.SKIP to "Skip"
                    ).forEach { (policy, label) ->
                        FilterChip(
                            selected = conflictPolicy == policy,
                            onClick = { conflictPolicy = policy },
                            label = { Text(label) },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        )
                    }
                }
                SkinkSettingSwitchRow(
                    title = "Use page title for the file name",
                    checked = semanticNaming,
                    onCheckedChange = { semanticNaming = it }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        record.request.copy(
                            segments = segments.coerceIn(1, 32),
                            speedLimitBytesPerSecond = (speedLimitKib.toLongOrNull() ?: 0L) * 1024L,
                            queueName = queueName.trim().ifBlank { "Main" },
                            priority = priority.coerceIn(-100, 100),
                            maxRetries = retries.coerceIn(0, 20),
                            fileConflictPolicy = conflictPolicy,
                            enableSemanticNaming = semanticNaming
                        )
                    )
                },
                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            ) { Text("Save and resume") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TorrentDetailsPane(
    torrent: TorrentItemState,
    showBack: Boolean,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRecheck: () -> Unit,
    onRequestRemove: () -> Unit,
    onReannounce: () -> Unit = {},
    onSetSpeedLimits: ((Long, Long) -> Unit)? = null,
    onSetFilePriority: ((Int, TorrentFilePriority) -> Unit)? = null,
    onSetStreaming: ((Boolean) -> Unit)? = null,
    onCopyText: (String) -> Unit = {},
    onMoveStorage: () -> Unit = {},
    stopSeedingAtRatio: Float = 1.0f
) {
    val chrome = ChromeThemeTokens.colors
    val fraction = if (torrent.totalBytes > 0) {
        (torrent.downloadedBytes.toFloat() / torrent.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    var showPeerAddresses by remember { mutableStateOf(false) }
    var showLimits by remember { mutableStateOf(false) }
    var downLimitInput by remember { mutableStateOf("") }
    var upLimitInput by remember { mutableStateOf("") }
    val magnet = torrent.magnetUri.ifBlank {
        if (torrent.infoHash.isNotBlank()) {
            val encodedName = runCatching { java.net.URLEncoder.encode(torrent.name, "UTF-8") }.getOrDefault("")
            "magnet:?xt=urn:btih:${torrent.infoHash}" + if (encodedName.isNotBlank()) "&dn=$encodedName" else ""
        } else ""
    }
    val missingPieces = (torrent.piecesTotal - torrent.piecesHave).coerceAtLeast(0)

    Surface(modifier = Modifier.fillMaxSize(), color = chrome.omnibox) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(chrome.toolbar)
                    .then(if (showBack) Modifier.statusBarsPadding() else Modifier)
            ) {
                DetailsTopBar(title = "Torrent details", showBack = showBack, onBack = onBack) {
                    SkinkTouchIconButton(
                        icon = Icons.Rounded.Delete,
                        contentDescription = "Remove torrent",
                        tint = chrome.iconTint,
                        onClick = onRequestRemove
                    )
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .then(if (showBack) Modifier.navigationBarsPadding().imePadding() else Modifier)
                    .padding(bottom = SkinkSpacing.xxl)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(SkinkSizes.iconTileLarge)
                            .clip(SkinkShapes.medium)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.SwapVert,
                            contentDescription = null,
                            modifier = Modifier.size(SkinkSizes.iconMd),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(Modifier.width(SkinkSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = torrent.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(SkinkSpacing.xs))
                        Row(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                            SkinkDownloadStatusBadge(torrent.status)
                            if (torrent.sequential) {
                                Text(
                                    "Sequential",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                        }
                    }
                }
                Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg)) {
                    if (torrent.totalBytes > 0) {
                        SkinkProgressBar(progress = fraction, color = downloadStatusColor(torrent.status))
                        Spacer(Modifier.height(SkinkSpacing.xs))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(formatPercent(fraction), style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${formatBytes(torrent.downloadedBytes)} of ${formatBytes(torrent.totalBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SkinkThemeTokens.semantic.mutedText
                            )
                        }
                    } else {
                        Text(
                            if (torrent.status == DownloadStatus.CONNECTING) "Resolving magnet metadata…" else "Waiting for metadata",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkinkThemeTokens.semantic.mutedText
                        )
                        Spacer(Modifier.height(SkinkSpacing.xs))
                        SkinkProgressBar(progress = null, color = chrome.omniboxFocusRing)
                    }
                    Spacer(Modifier.height(8.dp))
                    TorrentRatioBar(
                        ratio = torrent.ratio,
                        targetRatio = stopSeedingAtRatio
                    )
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                ) {
                    if (torrent.status.isActive) {
                        Button(onClick = onPause, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) {
                            Icon(Icons.Rounded.Pause, null, modifier = Modifier.size(SkinkSizes.iconSm))
                            Spacer(Modifier.width(SkinkSpacing.xs))
                            Text("Pause")
                        }
                    } else {
                        Button(onClick = onResume, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(SkinkSizes.iconSm))
                            Spacer(Modifier.width(SkinkSpacing.xs))
                            Text("Resume")
                        }
                    }
                    OutlinedButton(onClick = onRecheck, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(SkinkSizes.iconSm))
                        Spacer(Modifier.width(SkinkSpacing.xs))
                        Text("Recheck")
                    }
                    OutlinedButton(onClick = onReannounce, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) {
                        Text("Reannounce")
                    }
                    if (onSetSpeedLimits != null) {
                        OutlinedButton(
                            onClick = {
                                downLimitInput = if (torrent.downloadLimitBps > 0) (torrent.downloadLimitBps / 1024).toString() else ""
                                upLimitInput = if (torrent.uploadLimitBps > 0) (torrent.uploadLimitBps / 1024).toString() else ""
                                showLimits = true
                            },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Speed limits") }
                    }
                    OutlinedButton(onClick = onRequestRemove, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) {
                        Text("Remove")
                    }
                    OutlinedButton(onClick = onMoveStorage, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) {
                        Text("Move storage")
                    }
                }
                if (torrent.errorMessage.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = SkinkShapes.medium,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                    ) {
                        Column(modifier = Modifier.padding(SkinkSpacing.md)) {
                            Text("Torrent error", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.height(SkinkSpacing.xs))
                            Text(
                                humanReadableError(torrent.errorMessage),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("General")
                SkinkKeyValueRow("Name", torrent.name)
                SkinkKeyValueRow("Info hash", torrent.infoHash.ifBlank { "Waiting for metadata" })
                SkinkKeyValueRow("State", downloadStatusLabel(torrent.status) + if (torrent.seeding) " · Seeding" else "")
                SkinkKeyValueRow("Total size", if (torrent.totalBytes > 0) formatBytes(torrent.totalBytes) else "Unknown")
                SkinkKeyValueRow("Downloaded", formatBytes(torrent.downloadedBytes))
                SkinkKeyValueRow("Uploaded", formatBytes(torrent.uploadedBytes))
                SkinkKeyValueRow("Ratio", String.format(Locale.US, "%.2f", torrent.ratio))
                SkinkKeyValueRow("Download speed", formatSpeed(torrent.downloadRateBps.toDouble()))
                SkinkKeyValueRow("Upload speed", formatSpeed(torrent.uploadRateBps.toDouble()))
                SkinkKeyValueRow("Overall progress", if (torrent.totalBytes > 0) formatPercent(fraction) else "Waiting for metadata")
                SkinkKeyValueRow("Save location", torrent.saveDir)
                SkinkKeyValueRow("Added", formatDateTime(torrent.addedAtMs))
                SkinkKeyValueRow("Completed", if (torrent.completedAtMs > 0) formatDateTime(torrent.completedAtMs) else "Not yet")
                SkinkKeyValueRow("Connections", torrent.numConnections.toString())
                SkinkKeyValueRow("Queue position", if (torrent.queuePosition >= 0) (torrent.queuePosition + 1).toString() else "Not queued")
                SkinkKeyValueRow("Sequential download", if (torrent.sequential) "On" else "Off")
                if (onSetStreaming != null) {
                    SkinkSettingSwitchRow(
                        title = "Streaming-oriented",
                        subtitle = "Prioritize sequential pieces for playback while downloading",
                        checked = torrent.streaming,
                        onCheckedChange = onSetStreaming
                    )
                } else {
                    SkinkKeyValueRow("Streaming-oriented", if (torrent.streaming) "On" else "Off")
                }
                if (torrent.moveCompletedToDir.isNotBlank()) {
                    SkinkKeyValueRow("Move after download", torrent.moveCompletedToDir)
                }
                SkinkKeyValueRow(
                    "Download limit",
                    if (torrent.downloadLimitBps > 0) "${formatBytes(torrent.downloadLimitBps.toLong())}/s" else "No per-torrent limit"
                )
                SkinkKeyValueRow(
                    "Upload limit",
                    if (torrent.uploadLimitBps > 0) "${formatBytes(torrent.uploadLimitBps.toLong())}/s" else "No per-torrent limit"
                )
                Row(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)) {
                    if (torrent.infoHash.isNotBlank()) {
                        TextButton(
                            onClick = { onCopyText(torrent.infoHash) },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(SkinkSizes.iconSm))
                            Spacer(Modifier.width(SkinkSpacing.xs))
                            Text("Copy info hash")
                        }
                    }
                    if (magnet.isNotBlank()) {
                        TextButton(
                            onClick = { onCopyText(magnet) },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(SkinkSizes.iconSm))
                            Spacer(Modifier.width(SkinkSpacing.xs))
                            Text("Copy magnet link")
                        }
                    }
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("Pieces")
                if (torrent.piecesTotal > 0) {
                    SkinkKeyValueRow("Piece count", torrent.piecesTotal.toString())
                    SkinkKeyValueRow("Piece size", if (torrent.pieceSizeBytes > 0) formatBytes(torrent.pieceSizeBytes) else "Not reported")
                    SkinkKeyValueRow("Completed pieces", torrent.piecesHave.toString())
                    SkinkKeyValueRow("Missing pieces", missingPieces.toString())
                } else {
                    Text(
                        "Piece information appears after the torrent metadata loads.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }
                if (torrent.pieceAvailability.isNotEmpty()) {
                    SkinkKeyValueRow("Availability samples", torrent.pieceAvailability.size.toString())
                    SkinkKeyValueRow("Minimum availability", torrent.pieceAvailability.min().toString())
                    SkinkKeyValueRow("Maximum availability", torrent.pieceAvailability.max().toString())
                    SkinkKeyValueRow(
                        "Average availability",
                        String.format(Locale.US, "%.2f", torrent.pieceAvailability.average())
                    )
                } else if (torrent.piecesTotal > 0) {
                    Text(
                        "Piece availability is not reported yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("Files (${torrent.files.size})")
                if (torrent.files.isEmpty()) {
                    Text(
                        "The file list appears after the torrent metadata loads.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                } else {
                    torrent.files.forEach { file ->
                        val fileFraction = if (file.sizeBytes > 0) {
                            (file.downloadedBytes.toFloat() / file.sizeBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        val isIncluded = file.priority != TorrentFilePriority.IGNORE
                        Surface(
                            color = chrome.activeTab,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = SkinkSpacing.lg, vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Checkbox(
                                        checked = isIncluded,
                                        enabled = onSetFilePriority != null,
                                        onCheckedChange = { checked ->
                                            onSetFilePriority?.invoke(
                                                file.index,
                                                if (checked) TorrentFilePriority.NORMAL else TorrentFilePriority.IGNORE
                                            )
                                        },
                                        modifier = Modifier.size(32.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            file.path,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = chrome.primaryText
                                        )
                                        Text(
                                            "${formatBytes(file.downloadedBytes)} of ${formatBytes(file.sizeBytes)} · ${formatPercent(fileFraction)}",
                                            style = MaterialTheme.typography.bodySmall.tabular(),
                                            color = chrome.secondaryText
                                        )
                                    }
                                }
                                if (onSetFilePriority != null) {
                                    Row(
                                        modifier = Modifier.padding(start = 38.dp, top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            TorrentFilePriority.IGNORE,
                                            TorrentFilePriority.NORMAL,
                                            TorrentFilePriority.HIGH
                                        ).forEach { option ->
                                            FilterChip(
                                                selected = file.priority == option,
                                                onClick = { onSetFilePriority(file.index, option) },
                                                label = { Text(option.label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.sizeIn(minHeight = 32.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Spacer(Modifier.height(4.dp))
                                    ChromeTagChip(label = file.priority.label)
                                }
                                Spacer(Modifier.height(6.dp))
                                SkinkProgressBar(progress = fileFraction, color = downloadStatusColor(torrent.status))
                            }
                        }
                    }
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("Trackers (${torrent.trackers.size})")
                SkinkKeyValueRow(
                    "Announce status",
                    if (torrent.announcingToTrackers) "Announcing" else "Idle"
                )
                if (torrent.nextAnnounceEpochMs > 0) {
                    SkinkKeyValueRow("Next announce", formatDateTime(torrent.nextAnnounceEpochMs))
                }
                if (torrent.trackers.isEmpty()) {
                    Text(
                        "No trackers are reported yet. DHT and peer exchange can still find peers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                } else {
                    torrent.trackers.forEach { tracker ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    tracker.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (tracker.tier > 0) "Tier ${tracker.tier}" else "Default tier",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                            if (tracker.isCurrent) {
                                SkinkStatusBadge(
                                    label = "Current",
                                    icon = Icons.Rounded.Refresh,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                DetailsSectionTitle("Peers (${torrent.peers.size})")
                SkinkSettingSwitchRow(
                    title = "Show peer addresses",
                    subtitle = "Peer addresses stay hidden unless you turn this on",
                    checked = showPeerAddresses,
                    onCheckedChange = { showPeerAddresses = it }
                )
                if (torrent.peers.isEmpty()) {
                    Text(
                        "No connected peers are reported right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                } else {
                    torrent.peers.forEach { peer ->
                        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (showPeerAddresses) peer.address.ifBlank { "Address not reported" } else "Address hidden",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    peer.connectionType.lowercase(Locale.US).replace('_', ' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                            Text(
                                listOfNotNull(
                                    peer.client.takeIf { it.isNotBlank() },
                                    "${formatBytes(peer.downloadedBytes)} down",
                                    "${formatBytes(peer.uploadedBytes)} up",
                                    "${formatSpeed(peer.downloadRateBps.toDouble())} ↓",
                                    "${formatSpeed(peer.uploadRateBps.toDouble())} ↑"
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = SkinkThemeTokens.semantic.mutedText
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLimits && onSetSpeedLimits != null) {
        AlertDialog(
            onDismissRequest = { showLimits = false },
            title = { Text("Torrent speed limits") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                    Text(
                        "Limits are in KiB/s. Empty or 0 means no per-torrent limit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText
                    )
                    OutlinedTextField(
                        value = downLimitInput,
                        onValueChange = { downLimitInput = it.filter(Char::isDigit) },
                        label = { Text("Download limit (KiB/s)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = upLimitInput,
                        onValueChange = { upLimitInput = it.filter(Char::isDigit) },
                        label = { Text("Upload limit (KiB/s)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val down = (downLimitInput.toLongOrNull() ?: 0L) * 1024L
                        val up = (upLimitInput.toLongOrNull() ?: 0L) * 1024L
                        onSetSpeedLimits(down, up)
                        showLimits = false
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLimits = false },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }
}
