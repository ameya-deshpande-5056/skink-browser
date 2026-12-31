package org.skink.browser.ui.screens

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.downloads.FileConflictPolicy
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.components.SkinkSectionHeader
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.components.humanReadableError
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsScreen(
    records: List<DownloadRecord>,
    torrents: List<TorrentItemState>,
    isPrivateTab: Boolean,
    askBeforeAddingTorrent: Boolean,
    onBack: () -> Unit,
    onAddDownload: (DownloadRequest) -> Unit,
    onAddMagnet: (uri: String, sequential: Boolean) -> Unit,
    onPickTorrentFile: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (DownloadRecord) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRemoveDownload: (id: String, deleteFile: Boolean) -> Unit,
    onPauseTorrent: (String) -> Unit,
    onResumeTorrent: (String) -> Unit,
    onRecheckTorrent: (String) -> Unit,
    onRemoveTorrent: (id: String, deleteFiles: Boolean) -> Unit,
    onOpenSourcePage: (String) -> Unit,
    alternateSpeedLimitBps: Long = 0L,
    onSetAlternateSpeedLimit: (Long) -> Unit = {},
    queueNames: List<String> = listOf("Main"),
    getQueueConcurrency: (String) -> Int = { 0 },
    isQueueEnabled: (String) -> Boolean = { true },
    onSetQueueConcurrency: (String, Int) -> Unit = { _, _ -> },
    onSetQueueEnabled: (String, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAddScreen by remember { mutableStateOf(false) }
    var showAdvancedAdd by remember { mutableStateOf(false) }
    var pendingMagnetConfirm by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var pendingDeleteConfirm by remember { mutableStateOf<List<String>?>(null) }
    var showQueueDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var speedLimitInput by remember { mutableStateOf("") }
    var queueEdits by remember { mutableStateOf<Map<String, Pair<Int, Boolean>>>(emptyMap()) }

    val selectionMode = selectedIds.isNotEmpty()

    if (showAddScreen) {
        AddDownloadScreen(
            showAdvancedInitially = showAdvancedAdd,
            onBack = { showAddScreen = false },
            onStartHttp = { req ->
                showAddScreen = false
                onAddDownload(req)
            },
            onStartMagnet = { uri, seq ->
                showAddScreen = false
                if (isPrivateTab || askBeforeAddingTorrent) {
                    pendingMagnetConfirm = uri to seq
                } else {
                    onAddMagnet(uri, seq)
                }
            },
            onPickTorrentFile = {
                showAddScreen = false
                onPickTorrentFile()
            }
        )
        return
    }

    SkinkFullScreenScaffold(
        title = if (selectionMode) "${selectedIds.size} selected" else "Downloads",
        onBack = {
            if (selectionMode) selectedIds = emptySet() else onBack()
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            if (selectionMode) {
                SkinkTouchIconButton(
                    icon = Icons.Rounded.Pause,
                    contentDescription = "Pause selected",
                    onClick = {
                        selectedIds.forEach { id ->
                            if (id.startsWith("dl:")) onPauseDownload(id.removePrefix("dl:"))
                            else onPauseTorrent(id.removePrefix("tr:"))
                        }
                        selectedIds = emptySet()
                    }
                )
                SkinkTouchIconButton(
                    icon = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume selected",
                    onClick = {
                        selectedIds.forEach { id ->
                            if (id.startsWith("dl:")) {
                                records.firstOrNull { it.id == id.removePrefix("dl:") }?.let(onResumeDownload)
                            } else {
                                onResumeTorrent(id.removePrefix("tr:"))
                            }
                        }
                        selectedIds = emptySet()
                    }
                )
                SkinkTouchIconButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Delete selected",
                    onClick = { pendingDeleteConfirm = selectedIds.toList() }
                )
            } else {
                if (records.isNotEmpty() || torrents.isNotEmpty()) {
                    SkinkTouchIconButton(
                        icon = Icons.Rounded.SelectAll,
                        contentDescription = "Select downloads",
                        onClick = {
                            selectedIds = records.map { "dl:${it.id}" }.toSet() +
                                torrents.map { "tr:${it.id}" }.toSet()
                        }
                    )
                }
                SkinkTouchIconButton(
                    icon = Icons.Rounded.Speed,
                    contentDescription = "Alternate speed limit",
                    onClick = {
                        speedLimitInput = if (alternateSpeedLimitBps > 0) (alternateSpeedLimitBps / 1024).toString() else ""
                        showSpeedDialog = true
                    }
                )
                SkinkTouchIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Manage queues",
                    onClick = {
                        queueEdits = queueNames.associateWith { name -> getQueueConcurrency(name) to isQueueEnabled(name) }
                        showQueueDialog = true
                    }
                )
                SkinkTouchIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Add download",
                    onClick = { showAdvancedAdd = false; showAddScreen = true }
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search downloads") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
            )

            val filteredRecords = records.filter {
                searchQuery.isBlank() ||
                    it.targetPath.contains(searchQuery, true) ||
                    it.url.contains(searchQuery, true) ||
                    it.category.contains(searchQuery, true)
            }
            val filteredTorrents = torrents.filter {
                searchQuery.isBlank() || it.name.contains(searchQuery, true)
            }

            if (filteredRecords.isEmpty() && filteredTorrents.isEmpty()) {
                SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = if (searchQuery.isBlank()) "No downloads yet" else "No matching downloads",
                    message = if (searchQuery.isBlank()) {
                        "Files and torrents you download will appear here."
                    } else {
                        "Try a different file name or category."
                    },
                    primaryActionLabel = if (searchQuery.isBlank()) "Add download" else "Clear search",
                    onPrimaryAction = {
                        if (searchQuery.isBlank()) showAddScreen = true else searchQuery = ""
                    }
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filteredRecords, key = { "dl:${it.id}" }) { rec ->
                        val key = "dl:${rec.id}"
                        val isSelected = key in selectedIds
                        val isContentUri = rec.targetPath.startsWith("content://")
                        val displayName = rec.displayName.ifBlank { if (isContentUri) "Downloaded file" else File(rec.targetPath).name }
                        val fileExists = isContentUri || File(rec.targetPath).exists()
                        val progress = if (rec.totalBytes > 0) {
                            (rec.completedBytes.toFloat() / rec.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - key else selectedIds + key
                                        }
                                    },
                                    onLongClick = {
                                        selectedIds = if (isSelected) selectedIds - key else selectedIds + key
                                    }
                                )
                                .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (selectionMode) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = if (isSelected) "Selected" else "Not selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(SkinkSpacing.sm))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(SkinkSpacing.xxs))
                                    Text(
                                        text = formatDownloadMeta(rec),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SkinkThemeTokens.semantic.mutedText
                                    )
                                }
                                if (!selectionMode) {
                                    when {
                                        rec.status.isActive -> {
                                            SkinkTouchIconButton(
                                                icon = Icons.Rounded.Pause,
                                                contentDescription = "Pause $displayName",
                                                onClick = { onPauseDownload(rec.id) }
                                            )
                                        }
                                        rec.status == DownloadStatus.PAUSED || rec.status == DownloadStatus.FAILED -> {
                                            SkinkTouchIconButton(
                                                icon = Icons.Rounded.PlayArrow,
                                                contentDescription = "Resume $displayName",
                                                onClick = { onResumeDownload(rec) }
                                            )
                                        }
                                        else -> {
                                            SkinkTouchIconButton(
                                                icon = Icons.Rounded.Close,
                                                contentDescription = "Remove $displayName",
                                                onClick = {
                                                    onRemoveDownload(rec.id, false)
                                                    scope.launch {
                                                        val res = snackbarHostState.showSnackbar(
                                                            message = "Removed $displayName",
                                                            actionLabel = "Undo"
                                                        )
                                                        if (res == SnackbarResult.ActionPerformed) {
                                                            onResumeDownload(rec)
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (rec.status.isActive && rec.totalBytes > 0) {
                                Spacer(Modifier.height(SkinkSpacing.xs))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            if (rec.status == DownloadStatus.FAILED && rec.errorMessage.isNotBlank()) {
                                Spacer(Modifier.height(SkinkSpacing.xs))
                                Text(
                                    text = humanReadableError(rec.errorMessage),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                TextButton(
                                    onClick = { onOpenSourcePage(rec.request.refreshTarget.ifBlank { rec.url }) },
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                ) {
                                    Icon(Icons.Rounded.Refresh, null)
                                    Spacer(Modifier.width(SkinkSpacing.xs))
                                    Text("Refresh link")
                                }
                            } else if (rec.status == DownloadStatus.COMPLETED && fileExists && !selectionMode) {
                                TextButton(
                                    onClick = {
                                        runCatching {
                                            val uri = if (isContentUri) {
                                                android.net.Uri.parse(rec.targetPath)
                                            } else {
                                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(rec.targetPath))
                                            }
                                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                                setDataAndType(uri, "*/*")
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Open with"))
                                        }
                                    },
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                ) {
                                    Text("Open with")
                                }
                            }
                        }
                        HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    }

                    items(filteredTorrents, key = { "tr:${it.id}" }) { t ->
                        val key = "tr:${t.id}"
                        val isSelected = key in selectedIds
                        val progress = if (t.totalBytes > 0) {
                            (t.downloadedBytes.toFloat() / t.totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - key else selectedIds + key
                                        }
                                    },
                                    onLongClick = {
                                        selectedIds = if (isSelected) selectedIds - key else selectedIds + key
                                    }
                                )
                                .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (selectionMode) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                        contentDescription = if (isSelected) "Selected" else "Not selected",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(SkinkSpacing.sm))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = t.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(SkinkSpacing.xxs))
                                    Text(
                                        text = formatTorrentMeta(t),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SkinkThemeTokens.semantic.mutedText
                                    )
                                }
                                if (!selectionMode) {
                                    if (t.status.isActive) {
                                        SkinkTouchIconButton(
                                            icon = Icons.Rounded.Pause,
                                            contentDescription = "Pause ${t.name}",
                                            onClick = { onPauseTorrent(t.id) }
                                        )
                                    } else {
                                        SkinkTouchIconButton(
                                            icon = Icons.Rounded.PlayArrow,
                                            contentDescription = "Resume ${t.name}",
                                            onClick = { onResumeTorrent(t.id) }
                                        )
                                    }
                                    SkinkTouchIconButton(
                                        icon = Icons.Rounded.Refresh,
                                        contentDescription = "Recheck ${t.name}",
                                        onClick = { onRecheckTorrent(t.id) }
                                    )
                                }
                            }
                            if (t.status.isActive && t.totalBytes > 0) {
                                Spacer(Modifier.height(SkinkSpacing.xs))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    }
                }
            }
        }
    }

    pendingMagnetConfirm?.let { (magnet, sequential) ->
        AlertDialog(
            onDismissRequest = { pendingMagnetConfirm = null },
            title = { Text(if (isPrivateTab) "Add torrent from private tab?" else "Add torrent?") },
            text = {
                Text(
                    buildString {
                        if (isPrivateTab) appendLine("You are adding a torrent from a private tab.")
                        appendLine("Peers in the swarm can see your IP address.")
                        append("Uploads run only on unmetered networks and stop at ratio 1.0.")
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingMagnetConfirm = null
                    onAddMagnet(magnet, sequential)
                }) { Text("Add torrent") }
            },
            dismissButton = {
                TextButton(onClick = { pendingMagnetConfirm = null }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteConfirm?.let { ids ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConfirm = null },
            title = { Text("Delete ${ids.size} item(s)?") },
            text = { Text("This removes the selected downloads from the list and deletes their downloaded files.") },
            confirmButton = {
                TextButton(onClick = {
                    ids.forEach { key ->
                        if (key.startsWith("dl:")) onRemoveDownload(key.removePrefix("dl:"), true)
                        else onRemoveTorrent(key.removePrefix("tr:"), true)
                    }
                    selectedIds = emptySet()
                    pendingDeleteConfirm = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteConfirm = null }) { Text("Cancel") }
            }
        )
    }

    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Alternate speed limit") },
            text = {
                Column {
                    Text("Total download speed limit in KiB/s. Empty or 0 turns it off.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(SkinkSpacing.sm))
                    OutlinedTextField(
                        value = speedLimitInput,
                        onValueChange = { speedLimitInput = it.filter(Char::isDigit) },
                        label = { Text("Limit (KiB/s)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSetAlternateSpeedLimit((speedLimitInput.toLongOrNull() ?: 0L) * 1024L)
                    showSpeedDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSpeedDialog = false }) { Text("Cancel") } }
        )
    }

    if (showQueueDialog) {
        AlertDialog(
            onDismissRequest = { showQueueDialog = false },
            title = { Text("Download queues") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    queueNames.forEach { name ->
                        val edit = queueEdits[name] ?: (0 to true)
                        Text(name, style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = if (edit.first == 0) "" else edit.first.toString(),
                                onValueChange = { v ->
                                    val parsed = v.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 64) ?: 0
                                    queueEdits = queueEdits + (name to (parsed to edit.second))
                                },
                                label = { Text("Max active (0 unlimited)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(
                                checked = edit.second,
                                onCheckedChange = { checked -> queueEdits = queueEdits + (name to (edit.first to checked)) }
                            )
                            Text("Enabled", style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(SkinkSpacing.sm))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    queueEdits.forEach { (name, edit) ->
                        onSetQueueConcurrency(name, edit.first)
                        onSetQueueEnabled(name, edit.second)
                    }
                    showQueueDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showQueueDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun TorrentFileSelectionDialog(
    fileName: String,
    files: List<org.skink.browser.torrent.TorrentFileEntry>,
    onDismiss: () -> Unit,
    onConfirm: (Set<Int>) -> Unit
) {
    var selected by remember { mutableStateOf(files.map { it.index }.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose files") },
        text = {
            Column {
                Text(fileName, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText)
                Spacer(Modifier.height(SkinkSpacing.sm))
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    files.forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = f.index in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + f.index else selected - f.index
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(f.path, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${f.sizeBytes / 1024} KiB",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selected.isNotEmpty(),
                onClick = { onConfirm(selected) }
            ) { Text("Add torrent") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddDownloadScreen(
    showAdvancedInitially: Boolean,
    onBack: () -> Unit,
    onStartHttp: (DownloadRequest) -> Unit,
    onStartMagnet: (String, Boolean) -> Unit,
    onPickTorrentFile: () -> Unit
) {
    var url by remember { mutableStateOf("") }
    var segments by remember { mutableStateOf("8") }
    var speedLimitKib by remember { mutableStateOf("0") }
    var proxyUrl by remember { mutableStateOf("") }
    var checksum by remember { mutableStateOf("") }
    var sequential by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(showAdvancedInitially) }
    var queueName by remember { mutableStateOf("Main") }
    var priorityText by remember { mutableStateOf("0") }
    var overwriteExisting by remember { mutableStateOf(false) }
    var sessionLimitMib by remember { mutableStateOf("0") }
    var openWithPackage by remember { mutableStateOf("") }

    SkinkFullScreenScaffold(
        title = "Add download",
        onBack = onBack,
        actions = {
            SkinkTouchIconButton(
                icon = Icons.Rounded.Tune,
                contentDescription = "Advanced options",
                onClick = { showAdvanced = !showAdvanced }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(SkinkSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.md)
        ) {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Link or magnet URI") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (url.startsWith("magnet:?", ignoreCase = true)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = sequential, onCheckedChange = { sequential = it })
                    Text("Sequential download", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    "Peers in the swarm can see your IP address.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.warning
                )
            } else if (showAdvanced) {
                SkinkSectionHeader("Advanced options")
                OutlinedTextField(
                    value = segments,
                    onValueChange = { segments = it.filter(Char::isDigit) },
                    label = { Text("Connections (1 to 32)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = speedLimitKib,
                    onValueChange = { speedLimitKib = it.filter(Char::isDigit) },
                    label = { Text("Speed limit (KiB/s, 0 for unlimited)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = proxyUrl,
                    onValueChange = { proxyUrl = it },
                    label = { Text("Proxy URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = checksum,
                    onValueChange = { checksum = it },
                    label = { Text("Expected SHA-256 (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = queueName,
                    onValueChange = { queueName = it },
                    label = { Text("Queue name (default Main)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priorityText,
                    onValueChange = { priorityText = it.filter { ch -> ch.isDigit() || ch == '-' }.take(4) },
                    label = { Text("Priority (-100 to 100)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sessionLimitMib,
                    onValueChange = { sessionLimitMib = it.filter(Char::isDigit) },
                    label = { Text("Session data limit (MiB, 0 unlimited)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = openWithPackage,
                    onValueChange = { openWithPackage = it },
                    label = { Text("Open with app package after completion (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = overwriteExisting, onCheckedChange = { overwriteExisting = it })
                    Text("Overwrite existing file", style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
            ) {
                Button(
                    onClick = {
                        val trimmed = url.trim()
                        if (trimmed.startsWith("magnet:?", true)) {
                            onStartMagnet(trimmed, sequential)
                        } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("ftp://")) {
                            onStartHttp(
                                DownloadRequest(
                                    url = trimmed,
                                    segments = segments.toIntOrNull()?.coerceIn(1, 32) ?: 8,
                                    speedLimitBytesPerSecond = (speedLimitKib.toLongOrNull() ?: 0L) * 1024L,
                                    proxyUrl = proxyUrl.trim(),
                                    expectedChecksum = checksum.trim(),
                                    queueName = queueName.trim().ifBlank { "Main" },
                                    priority = priorityText.toIntOrNull()?.coerceIn(-100, 100) ?: 0,
                                    fileConflictPolicy = if (overwriteExisting) FileConflictPolicy.OVERWRITE else FileConflictPolicy.AUTO_RENAME,
                                    sessionDataLimitBytes = (sessionLimitMib.toLongOrNull() ?: 0L) * 1024L * 1024L,
                                    completionIntentPackage = openWithPackage.trim()
                                )
                            )
                        }
                    },
                    enabled = url.isNotBlank(),
                    modifier = Modifier.weight(1f).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text("Start")
                }
                TextButton(
                    onClick = onPickTorrentFile,
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text("Open .torrent")
                }
            }
        }
    }
}

private fun formatDownloadMeta(rec: DownloadRecord): String {
    val stateLabel = rec.status.name.lowercase().replaceFirstChar { it.uppercase() }
    val sizePart = if (rec.totalBytes > 0) {
        "${formatBytes(rec.completedBytes)} of ${formatBytes(rec.totalBytes)}"
    } else {
        formatBytes(rec.completedBytes)
    }
    val speedBps = rec.speedBytesPerSec
    val speedPart = if (rec.status == DownloadStatus.DOWNLOADING && speedBps > 0.0) {
        " · ${formatBytes(speedBps.toLong())}/s"
    } else ""
    val etaPart = if (rec.status == DownloadStatus.DOWNLOADING && speedBps > 0.0 && rec.totalBytes > rec.completedBytes) {
        val secs = ((rec.totalBytes - rec.completedBytes) / speedBps).toLong()
        " · ${formatEta(secs)} left"
    } else ""
    return "$stateLabel · $sizePart$speedPart$etaPart"
}

private fun formatTorrentMeta(t: TorrentItemState): String {
    val stateLabel = t.status.name.lowercase().replaceFirstChar { it.uppercase() }
    val sizePart = "${formatBytes(t.downloadedBytes)} of ${formatBytes(t.totalBytes)}"
    val speedPart = if (t.status == DownloadStatus.DOWNLOADING && t.downloadRateBps > 0) {
        " · ${formatBytes(t.downloadRateBps.toLong())}/s"
    } else ""
    val etaPart = if (t.status == DownloadStatus.DOWNLOADING && t.downloadRateBps > 0 && t.totalBytes > t.downloadedBytes) {
        " · ${formatEta((t.totalBytes - t.downloadedBytes) / t.downloadRateBps)} left"
    } else ""
    return "Torrent · $stateLabel · $sizePart$speedPart$etaPart · Ratio ${"%.2f".format(t.ratio)}"
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KiB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MiB".format(mb)
    return "%.2f GiB".format(mb / 1024.0)
}

private fun formatEta(seconds: Long): String {
    if (seconds < 60) return "${seconds}s"
    val mins = seconds / 60
    if (mins < 60) return "${mins}m ${seconds % 60}s"
    return "${mins / 60}h ${mins % 60}m"
}
