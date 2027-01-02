package org.skink.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.skink.browser.torrent.FolderSelectionState
import org.skink.browser.torrent.MagnetMetadata
import org.skink.browser.torrent.TorrentFilePriority
import org.skink.browser.torrent.TorrentFileTree
import org.skink.browser.torrent.TorrentPolicySettings
import org.skink.browser.torrent.TorrentTreeNode
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.formatBytes
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import java.util.Locale

data class PendingMagnetRequest(
    val magnetUri: String,
    val isPrivateTab: Boolean
)

@Composable
fun MagnetAddSheet(
    magnetUri: String,
    isPrivateTab: Boolean,
    baseFolderLabel: String,
    sortDownloadsByType: Boolean,
    torrentPolicy: TorrentPolicySettings,
    fetchMetadata: suspend (String) -> Result<MagnetMetadata>,
    dhtNodesProvider: () -> Long,
    onDismiss: () -> Unit,
    onConfirm: (
        metadata: MagnetMetadata,
        filePriorities: Map<Int, TorrentFilePriority>,
        sequential: Boolean,
        streaming: Boolean
    ) -> Unit,
    onAddWithoutMetadata: ((sequential: Boolean, streaming: Boolean) -> Unit)? = null
) {
    val chrome = ChromeThemeTokens.colors
    var loading by remember(magnetUri) { mutableStateOf(true) }
    var metadata by remember(magnetUri) { mutableStateOf<MagnetMetadata?>(null) }
    var errorMessage by remember(magnetUri) { mutableStateOf<String?>(null) }
    var dhtNodes by remember(magnetUri) { mutableLongStateOf(dhtNodesProvider()) }
    var fetchAttempt by remember(magnetUri) { mutableStateOf(0) }

    var priorities by remember(magnetUri) { mutableStateOf<Map<Int, TorrentFilePriority>>(emptyMap()) }
    var expandedFolders by remember(magnetUri) { mutableStateOf<Set<String>>(emptySet()) }
    var sequential by remember(magnetUri) { mutableStateOf(false) }
    var streaming by remember(magnetUri) { mutableStateOf(false) }
    var privateAcknowledged by remember(magnetUri) { mutableStateOf(!isPrivateTab) }

    LaunchedEffect(magnetUri, fetchAttempt) {
        loading = true
        errorMessage = null
        metadata = null
        val result = fetchMetadata(magnetUri)
        result.onSuccess { meta ->
            metadata = meta
            priorities = meta.files.associate { it.index to TorrentFilePriority.NORMAL }
            val roots = TorrentFileTree.build(meta.files)
            expandedFolders = TorrentFileTree.allFolderPaths(roots)
            loading = false
        }.onFailure { err ->
            errorMessage = err.message ?: "Could not fetch torrent metadata"
            loading = false
        }
    }

    LaunchedEffect(loading) {
        while (loading) {
            dhtNodes = dhtNodesProvider()
            delay(1000L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 560.dp)
                .heightIn(max = 680.dp)
                .imePadding()
                .navigationBarsPadding(),
            shape = RoundedCornerShape(24.dp),
            color = chrome.activeTab
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = metadata?.name?.ifBlank { "Add magnet torrent" } ?: "Add magnet torrent",
                        style = MaterialTheme.typography.titleMedium,
                        color = chrome.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = magnetUri,
                        style = MaterialTheme.typography.bodySmall,
                        color = chrome.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                SkinkTouchIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Cancel",
                    tint = chrome.iconTint,
                    onClick = onDismiss
                )
            }

            // High-contrast IP visibility warning banner
            Surface(
                color = SkinkThemeTokens.semantic.warning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = SkinkThemeTokens.semantic.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "IP visibility warning: peers in the BitTorrent swarm can see your public IP address while this torrent is active.",
                        style = MaterialTheme.typography.bodySmall,
                        color = chrome.primaryText
                    )
                }
            }

            // Private tab banner
            if (isPrivateTab) {
                Surface(
                    color = chrome.omniboxFocusRing.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { privateAcknowledged = !privateAcknowledged }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = privateAcknowledged,
                            onCheckedChange = { privateAcknowledged = it }
                        )
                        Icon(
                            Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = chrome.omniboxFocusRing,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Private tab: never saved to disk or history. Acknowledge to continue.",
                            style = MaterialTheme.typography.bodySmall,
                            color = chrome.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when {
                loading -> {
                    Surface(
                        color = chrome.omnibox,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Fetching torrent metadata…",
                                style = MaterialTheme.typography.titleSmall,
                                color = chrome.primaryText
                            )
                            LinearProgressIndicator(
                                color = chrome.progressIndicator,
                                trackColor = chrome.progressTrack,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (dhtNodes > 0) "DHT active · $dhtNodes nodes" else "Connecting to DHT & peers…",
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    color = chrome.secondaryText
                                )
                                TextButton(onClick = onDismiss) { Text("Cancel") }
                            }
                        }
                    }
                }

                errorMessage != null -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = errorMessage ?: "Metadata fetch failed",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (onAddWithoutMetadata != null && privateAcknowledged) {
                                    TextButton(onClick = { onAddWithoutMetadata(sequential, streaming) }) {
                                        Text("Add & retry")
                                    }
                                }
                                TextButton(onClick = { fetchAttempt++ }) { Text("Retry") }
                            }
                        }
                    }
                }

                metadata != null -> {
                    val meta = metadata!!
                    val roots = remember(meta.files) { TorrentFileTree.build(meta.files) }
                    val visibleNodes = remember(roots, expandedFolders) {
                        TorrentFileTree.flattenVisible(roots, expandedFolders)
                    }
                    val summary = remember(meta.files, priorities) {
                        TorrentFileTree.summarize(meta.files, priorities)
                    }
                    val destinationLabel = remember(baseFolderLabel, meta.name, sortDownloadsByType) {
                        TorrentFileTree.formatSaveDestination(baseFolderLabel, meta.name, sortDownloadsByType)
                    }

                    // Destination readout
                    Surface(
                        color = chrome.omnibox,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = chrome.iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = destinationLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = chrome.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Quick selection actions + summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${summary.selectedFiles} of ${summary.totalFiles} files · ${formatBytes(summary.selectedBytes)} / ${formatBytes(summary.totalBytes)}",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = chrome.secondaryText,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                priorities = meta.files.associate { file ->
                                    val existing = priorities[file.index]
                                    file.index to if (existing == TorrentFilePriority.HIGH) TorrentFilePriority.HIGH else TorrentFilePriority.NORMAL
                                }
                            },
                            modifier = Modifier.sizeIn(minHeight = 36.dp)
                        ) { Text("Select all") }
                        TextButton(
                            onClick = {
                                priorities = meta.files.associate { it.index to TorrentFilePriority.IGNORE }
                            },
                            modifier = Modifier.sizeIn(minHeight = 36.dp)
                        ) { Text("Select none") }
                    }

                    // Collapsible folder / file tree
                    Surface(
                        color = chrome.omnibox,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 120.dp, max = 320.dp)
                    ) {
                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                            items(visibleNodes, key = { node ->
                                when (node) {
                                    is TorrentTreeNode.Folder -> "dir:${node.path}"
                                    is TorrentTreeNode.FileNode -> "file:${node.fileIndex}"
                                }
                            }) { node ->
                                when (node) {
                                    is TorrentTreeNode.Folder -> {
                                        val expanded = node.path in expandedFolders
                                        val selState = TorrentFileTree.folderSelectionState(node, priorities)
                                        val selectedInFolder = node.fileIndices.count {
                                            (priorities[it] ?: TorrentFilePriority.NORMAL) != TorrentFilePriority.IGNORE
                                        }
                                        val toggleState = when (selState) {
                                            FolderSelectionState.ALL -> ToggleableState.On
                                            FolderSelectionState.PARTIAL -> ToggleableState.Indeterminate
                                            FolderSelectionState.NONE -> ToggleableState.Off
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    expandedFolders = if (expanded) expandedFolders - node.path
                                                    else expandedFolders + node.path
                                                }
                                                .padding(start = (8 + node.depth * 16).dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                if (expanded) Icons.Rounded.ExpandMore else Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = chrome.iconTint,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            TriStateCheckbox(
                                                state = toggleState,
                                                onClick = {
                                                    val nextPrio = if (selState == FolderSelectionState.ALL) {
                                                        TorrentFilePriority.IGNORE
                                                    } else {
                                                        TorrentFilePriority.NORMAL
                                                    }
                                                    priorities = priorities.toMutableMap().apply {
                                                        node.fileIndices.forEach { put(it, nextPrio) }
                                                    }
                                                }
                                            )
                                            Icon(
                                                if (expanded) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                                                contentDescription = null,
                                                tint = chrome.omniboxFocusRing,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    node.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium,
                                                    color = chrome.primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "$selectedInFolder/${node.fileIndices.size} files · ${formatBytes(node.totalBytes)}",
                                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                                    color = chrome.secondaryText
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.35f))
                                    }

                                    is TorrentTreeNode.FileNode -> {
                                        val prio = priorities[node.fileIndex] ?: TorrentFilePriority.NORMAL
                                        val checked = prio != TorrentFilePriority.IGNORE
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    priorities = priorities.toMutableMap().apply {
                                                        put(node.fileIndex, if (checked) TorrentFilePriority.IGNORE else TorrentFilePriority.NORMAL)
                                                    }
                                                }
                                                .padding(start = (24 + node.depth * 16).dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { isChecked ->
                                                    priorities = priorities.toMutableMap().apply {
                                                        put(node.fileIndex, if (isChecked) TorrentFilePriority.NORMAL else TorrentFilePriority.IGNORE)
                                                    }
                                                }
                                            )
                                            Icon(
                                                Icons.Rounded.Description,
                                                contentDescription = null,
                                                tint = if (checked) chrome.iconTint else chrome.secondaryText.copy(alpha = 0.5f),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    node.name,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (checked) chrome.primaryText else chrome.secondaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (checked) formatBytes(node.sizeBytes) else "${formatBytes(node.sizeBytes)} · Skip",
                                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                                    color = chrome.secondaryText
                                                )
                                            }
                                            if (checked) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    PriorityMiniPill(
                                                        label = "Normal",
                                                        selected = prio == TorrentFilePriority.NORMAL,
                                                        onClick = {
                                                            priorities = priorities.toMutableMap().apply {
                                                                put(node.fileIndex, TorrentFilePriority.NORMAL)
                                                            }
                                                        }
                                                    )
                                                    PriorityMiniPill(
                                                        label = "High",
                                                        selected = prio == TorrentFilePriority.HIGH,
                                                        onClick = {
                                                            priorities = priorities.toMutableMap().apply {
                                                                put(node.fileIndex, TorrentFilePriority.HIGH)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.25f))
                                    }
                                }
                            }
                        }
                    }

                    // Sequential & Streaming toggles + seed policy readout
                    Surface(
                        color = chrome.omnibox,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Sequential download", style = MaterialTheme.typography.bodySmall, color = chrome.primaryText)
                                Switch(checked = sequential, onCheckedChange = { sequential = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Streaming mode", style = MaterialTheme.typography.bodySmall, color = chrome.primaryText)
                                Switch(checked = streaming, onCheckedChange = {
                                    streaming = it
                                    if (it) sequential = true
                                })
                            }
                            Text(
                                text = buildString {
                                    append(if (torrentPolicy.uploadOnlyOnUnmetered) "Unmetered-only upload" else "Upload allowed on metered")
                                    append(" · Auto-stop at ratio ")
                                    append(String.format(Locale.US, "%.1f", torrentPolicy.stopSeedingAtRatio))
                                },
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = chrome.secondaryText,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }

                    // Primary Add & Start action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onDismiss) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            enabled = summary.selectedFiles > 0 && privateAcknowledged,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = CircleShape,
                            onClick = { onConfirm(meta, priorities, sequential, streaming) },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) {
                            Text("Add & Start")
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun PriorityMiniPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    Surface(
        shape = CircleShape,
        color = if (selected) chrome.omniboxFocusRing.copy(alpha = 0.2f) else chrome.activeTab,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) chrome.omniboxFocusRing else chrome.secondaryText,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
