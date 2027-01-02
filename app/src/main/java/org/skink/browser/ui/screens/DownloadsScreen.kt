package org.skink.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.StatFs
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.skink.browser.downloads.DownloadCategories
import org.skink.browser.BuildConfig
import org.skink.browser.downloads.DownloadFileActions
import org.skink.browser.downloads.DownloadFolderAccess
import org.skink.browser.downloads.DownloadListKeys
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.downloads.MeteredNetworkPolicy
import org.skink.browser.torrent.TorrentFilePriority
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.torrent.TorrentPolicySettings
import org.skink.browser.ui.adaptive.SkinkWindowInfo
import org.skink.browser.ui.adaptive.rememberSkinkWindowInfo
import org.skink.browser.ui.components.SkinkChoiceChips
import org.skink.browser.ui.components.SkinkDownloadStatusBadge
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.components.SkinkNumberStepper
import org.skink.browser.ui.components.SkinkProgressBar
import org.skink.browser.ui.components.SkinkSectionDivider
import org.skink.browser.ui.components.SkinkSectionHeader
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkStatItem
import org.skink.browser.ui.components.SkinkStatusBadge
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.components.downloadCategoryIcon
import org.skink.browser.ui.components.downloadStatusColor
import org.skink.browser.ui.components.formatBytes
import org.skink.browser.ui.components.formatEta
import org.skink.browser.ui.components.formatPercent
import org.skink.browser.ui.components.formatSpeed
import org.skink.browser.ui.components.hostOf
import org.skink.browser.ui.components.humanReadableError
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.isDesktopTabletLayout
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import java.io.File
import java.util.Locale
import kotlin.math.max

private enum class DownloadFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    QUEUED("Queued"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    PAUSED("Paused"),
    TORRENTS("Torrents")
}

private enum class DownloadSort(val label: String) {
    DATE("Newest"),
    NAME("Name"),
    SIZE("Size"),
    PROGRESS("Progress"),
    SPEED("Speed")
}

private val FILE_CATEGORIES = listOf("Video", "Music", "Documents", "Images", "Compressed", "Programs", "General")

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun DownloadsScreen(
    records: List<DownloadRecord>,
    torrents: List<TorrentItemState>,
    isPrivateTab: Boolean,
    askBeforeAddingTorrent: Boolean,
    onBack: () -> Unit,
    onAddDownload: (DownloadRequest) -> Unit,
    onAddMagnet: (uri: String, sequential: Boolean, streaming: Boolean) -> Unit,
    onRequestMagnetSheet: ((String) -> Unit)? = null,
    forceTorrentsFilter: Boolean = false,
    onPickTorrentFile: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (DownloadRecord) -> Unit,
    onCancelDownload: (String) -> Unit,
    onRemoveDownload: (id: String, deleteFile: Boolean) -> Unit,
    onPauseTorrent: (String) -> Unit,
    onResumeTorrent: (String) -> Unit,
    onRecheckTorrent: (String) -> Unit,
    onReannounceTorrent: (String) -> Unit = {},
    onSetTorrentSpeedLimits: ((String, Long, Long) -> Unit)? = null,
    onSetTorrentFilePriority: ((String, Int, TorrentFilePriority) -> Unit)? = null,
    onSetTorrentStreaming: ((String, Boolean) -> Unit)? = null,
    onRemoveTorrent: (id: String, deleteFiles: Boolean) -> Unit,
    onOpenSourcePage: (String) -> Unit,
    onReplaceExpiredUrl: ((String, String) -> Unit)? = null,
    alternateSpeedLimitBps: Long = 0L,
    onSetAlternateSpeedLimit: (Long) -> Unit = {},
    queueNames: List<String> = listOf("Main"),
    getQueueConcurrency: (String) -> Int = { 0 },
    isQueueEnabled: (String) -> Boolean = { true },
    onSetQueueConcurrency: (String, Int) -> Unit = { _, _ -> },
    onSetQueueEnabled: (String, Boolean) -> Unit = { _, _ -> },
    showBack: Boolean = true,
    embedded: Boolean = false,
    onUpdateDownload: ((DownloadRecord, DownloadRequest) -> Unit)? = null,
    onRenameDownload: ((String, String) -> Result<Unit>)? = null,
    downloadLocation: DownloadFolderAccess.LocationInfo? = null,
    onChangeDownloadFolder: (() -> Unit)? = null,
    onUseAppDownloadFolder: (() -> Unit)? = null,
    meteredPolicy: MeteredNetworkPolicy = MeteredNetworkPolicy.ALLOW,
    onSetMeteredPolicy: (MeteredNetworkPolicy) -> Unit = {},
    torrentPolicy: TorrentPolicySettings = TorrentPolicySettings(),
    onUpdateTorrentPolicy: (TorrentPolicySettings) -> Unit = {},
    downloadDirPath: String = "",
    onMoveTorrent: ((String, File) -> Result<Unit>)? = null
) {
    val context = LocalContext.current
    val windowInfo = rememberSkinkWindowInfo()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingMoveTorrentId by remember { mutableStateOf<String?>(null) }
    val moveFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val id = pendingMoveTorrentId
        pendingMoveTorrentId = null
        if (uri == null || id == null) return@rememberLauncherForActivityResult
        // Take persistable permission when the provider offers it; failures are not fatal because
        // torrent storage only needs the local path that libtorrent uses.
        DownloadFolderAccess.takePersistablePermission(context, uri)
        val converted = DownloadFolderAccess.treeUriToDirectory(context, uri.toString())
        val target = converted ?: run {
            // SAF fallback: providers that cannot be mapped to a local path cannot host torrent
            // storage. Fall back to the app download folder and tell the user.
            val fallback = downloadDirPath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }
                ?: context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
                ?: context.filesDir
            scope.launch {
                snackbarHostState.showSnackbar(
                    "The selected folder is not available as a local path. Moved torrent storage to the app download folder."
                )
            }
            fallback
        }
        target.mkdirs()
        val result = onMoveTorrent?.invoke(id, target)
        scope.launch {
            if (result == null) return@launch
            result.onSuccess {
                snackbarHostState.showSnackbar("Moved torrent storage to ${target.absolutePath}")
            }.onFailure { error ->
                snackbarHostState.showSnackbar(error.message ?: "Could not move torrent storage.")
            }
        }
    }

    var filter by remember { mutableStateOf(if (forceTorrentsFilter) DownloadFilter.TORRENTS else DownloadFilter.ALL) }
    LaunchedEffect(forceTorrentsFilter) {
        if (forceTorrentsFilter) filter = DownloadFilter.TORRENTS
    }
    var selectedQueue by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(DownloadSort.DATE) }
    var sortAscending by remember { mutableStateOf(false) }
    var fileCategory by remember { mutableStateOf<String?>(null) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var detailKey by remember { mutableStateOf<String?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showQueueScreen by remember { mutableStateOf(false) }
    var showTorrentConfig by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var pendingMagnetConfirm by remember { mutableStateOf<Pair<String, Pair<Boolean, Boolean>>?>(null) }
    var pendingDeleteConfirm by remember { mutableStateOf<Set<String>?>(null) }
    var pendingDeleteDownload by remember { mutableStateOf<DownloadRecord?>(null) }
    var pendingTorrentRemove by remember { mutableStateOf<TorrentItemState?>(null) }
    var speedLimitInput by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<DownloadRecord?>(null) }
    var renameInput by remember { mutableStateOf("") }

    val selectionMode = selectedKeys.isNotEmpty()
    val displayName: (DownloadRecord) -> String = { rec ->
        rec.displayName.ifBlank {
            if (rec.targetPath.startsWith("content://")) "Downloaded file" else File(rec.targetPath).name
        }
    }

    fun recordMatches(rec: DownloadRecord, f: DownloadFilter): Boolean = when (f) {
        DownloadFilter.ALL -> true
        DownloadFilter.TORRENTS -> false
        DownloadFilter.ACTIVE -> rec.status.isActive
        DownloadFilter.QUEUED -> rec.status == DownloadStatus.QUEUED
        DownloadFilter.COMPLETED -> rec.status == DownloadStatus.COMPLETED
        DownloadFilter.FAILED -> rec.status == DownloadStatus.FAILED
        DownloadFilter.PAUSED -> rec.status == DownloadStatus.PAUSED
    }

    fun torrentMatches(t: TorrentItemState, f: DownloadFilter): Boolean = when (f) {
        DownloadFilter.ALL, DownloadFilter.TORRENTS -> true
        DownloadFilter.ACTIVE -> t.status.isActive
        DownloadFilter.QUEUED -> t.status == DownloadStatus.QUEUED
        DownloadFilter.COMPLETED -> t.status == DownloadStatus.COMPLETED
        DownloadFilter.FAILED -> t.status == DownloadStatus.FAILED
        DownloadFilter.PAUSED -> t.status == DownloadStatus.PAUSED
    }

    fun filterCount(f: DownloadFilter): Int {
        if (f == DownloadFilter.ALL) return records.size + torrents.size
        if (f == DownloadFilter.TORRENTS) return torrents.size
        return records.count { recordMatches(it, f) } + torrents.count { torrentMatches(it, f) }
    }

    val filteredRecords = records
        .filter { rec ->
            recordMatches(rec, filter) &&
                (selectedQueue == null || rec.request.queueName.equals(selectedQueue, ignoreCase = true)) &&
                (query.isBlank() ||
                    displayName(rec).contains(query, true) ||
                    rec.targetPath.contains(query, true) ||
                    rec.url.contains(query, true) ||
                    rec.category.contains(query, true)) &&
                (fileCategory == null || rec.category.equals(fileCategory, true))
        }
        .let { list ->
            val sorted = when (sort) {
                DownloadSort.DATE -> list.sortedBy { it.createdAtMs }
                DownloadSort.NAME -> list.sortedBy { displayName(it).lowercase(Locale.getDefault()) }
                DownloadSort.SIZE -> list.sortedBy { it.totalBytes }
                DownloadSort.PROGRESS -> list.sortedBy { rec ->
                    if (rec.totalBytes > 0) rec.completedBytes.toFloat() / rec.totalBytes.toFloat() else 0f
                }
                DownloadSort.SPEED -> list.sortedBy { it.speedBytesPerSec }
            }
            if (sortAscending) sorted else sorted.reversed()
        }
    val filteredTorrents = torrents
        .filter { t ->
            torrentMatches(t, filter) && (query.isBlank() || t.name.contains(query, true))
        }
        .let { list ->
            val sorted = when (sort) {
                DownloadSort.DATE -> list
                DownloadSort.NAME -> list.sortedBy { it.name.lowercase(Locale.getDefault()) }
                DownloadSort.SIZE -> list.sortedBy { it.totalBytes }
                DownloadSort.PROGRESS -> list.sortedBy { t ->
                    if (t.totalBytes > 0) t.downloadedBytes.toFloat() / t.totalBytes.toFloat() else 0f
                }
                DownloadSort.SPEED -> list.sortedBy { it.downloadRateBps }
            }
            if (sortAscending) sorted else sorted.reversed()
        }

    val detailRecord = detailKey?.takeIf { it.startsWith("dl:") }?.removePrefix("dl:")
        ?.let { id -> records.firstOrNull { it.id == id } }
    val detailTorrent = detailKey?.takeIf { it.startsWith("tr:") }?.removePrefix("tr:")
        ?.let { id -> torrents.firstOrNull { it.id == id } }

    val storagePath = downloadDirPath.ifBlank {
        context.getExternalFilesDir(null)?.absolutePath ?: context.filesDir.absolutePath
    }
    val freeBytes = remember(storagePath) {
        runCatching { StatFs(storagePath).availableBytes }.getOrNull()
    }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun copyText(label: String, value: String) {
        runCatching {
            val cm = context.getSystemService(ClipboardManager::class.java)
            cm?.setPrimaryClip(ClipData.newPlainText(label, value))
        }
        showMessage("Copied")
    }

    fun openWith(rec: DownloadRecord) {
        DownloadFileActions.open(context, rec.targetPath, displayName(rec)).onFailure { error ->
            showMessage(error.message ?: "No app can open this file")
        }
    }

    fun share(rec: DownloadRecord) {
        DownloadFileActions.share(context, rec.url, rec.targetPath, displayName(rec)).onFailure { error ->
            showMessage(error.message ?: "Could not share this download")
        }
    }

    fun removeDownloadFromList(rec: DownloadRecord) {
        onRemoveDownload(rec.id, false)
        if (detailKey == DownloadListKeys.forDownload(rec.id)) detailKey = null
        scope.launch {
            val result = snackbarHostState.showSnackbar(
                message = "Removed ${displayName(rec)}",
                actionLabel = "Undo"
            )
            if (result == SnackbarResult.ActionPerformed) {
                onResumeDownload(rec)
            }
        }
    }

    fun requestDeleteDownloadFile(rec: DownloadRecord) {
        pendingDeleteDownload = rec
    }

    fun performDeleteDownloadFile(rec: DownloadRecord) {
        onRemoveDownload(rec.id, true)
        if (detailKey == DownloadListKeys.forDownload(rec.id)) detailKey = null
    }

    fun requestRename(rec: DownloadRecord) {
        renameTarget = rec
        renameInput = displayName(rec)
    }

    fun requestRemoveTorrent(torrent: TorrentItemState) {
        pendingTorrentRemove = torrent
    }

    fun handleRowClick(key: String) {
        if (selectionMode) {
            selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
        } else {
            detailKey = key
        }
    }

    fun handleRowLongClick(key: String) {
        selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key
    }

    if (showAddDialog) {
        AddDownloadDialog(
            isPrivateTab = isPrivateTab,
            queueNames = queueNames,
            onDismiss = { showAddDialog = false },
            onStartHttp = { req ->
                showAddDialog = false
                onAddDownload(req)
            },
            onStartMagnet = { uri, sequential, streaming ->
                showAddDialog = false
                if (onRequestMagnetSheet != null) {
                    onRequestMagnetSheet(uri)
                } else if (isPrivateTab || askBeforeAddingTorrent) {
                    pendingMagnetConfirm = uri to (sequential to streaming)
                } else {
                    onAddMagnet(uri, sequential, streaming)
                }
            },
            onPickTorrentFile = {
                showAddDialog = false
                onPickTorrentFile()
            }
        )
    }

    if (showQueueScreen) {
        QueueManagementScreen(
            queueNames = queueNames,
            getQueueConcurrency = getQueueConcurrency,
            isQueueEnabled = isQueueEnabled,
            onSetQueueConcurrency = onSetQueueConcurrency,
            onSetQueueEnabled = onSetQueueEnabled,
            meteredPolicy = meteredPolicy,
            onSetMeteredPolicy = onSetMeteredPolicy,
            alternateSpeedLimitBps = alternateSpeedLimitBps,
            onOpenSpeedLimit = {
                speedLimitInput = if (alternateSpeedLimitBps > 0) (alternateSpeedLimitBps / 1024).toString() else ""
                showSpeedDialog = true
            },
            onBack = { showQueueScreen = false }
        )
    } else {
    val actions: @Composable RowScope.() -> Unit = {
        if (selectionMode) {
            SkinkTouchIconButton(
                icon = Icons.Rounded.Pause,
                contentDescription = "Pause selected",
                onClick = {
                    selectedKeys.forEach { key ->
                        if (key.startsWith("dl:")) onPauseDownload(key.removePrefix("dl:"))
                        else onPauseTorrent(key.removePrefix("tr:"))
                    }
                    selectedKeys = emptySet()
                }
            )
            SkinkTouchIconButton(
                icon = Icons.Rounded.PlayArrow,
                contentDescription = "Resume selected",
                onClick = {
                    selectedKeys.forEach { key ->
                        if (key.startsWith("dl:")) {
                            records.firstOrNull { DownloadListKeys.forDownload(it.id) == key }?.let(onResumeDownload)
                        } else {
                            onResumeTorrent(key.removePrefix("tr:"))
                        }
                    }
                    selectedKeys = emptySet()
                }
            )
            SkinkTouchIconButton(
                icon = Icons.Rounded.Delete,
                contentDescription = "Delete selected",
                onClick = { pendingDeleteConfirm = selectedKeys }
            )
        } else {
            Box {
                SkinkTouchIconButton(
                    icon = Icons.Rounded.FilterList,
                    contentDescription = "Sort and filter downloads",
                    onClick = { showSortMenu = true }
                )
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    Text(
                        "Sort by",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    DownloadSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(if (sort == option) "✓ ${option.label}" else option.label) },
                            onClick = {
                                if (sort == option) sortAscending = !sortAscending else {
                                    sort = option
                                    sortAscending = option == DownloadSort.NAME
                                }
                                showSortMenu = false
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (sortAscending) "Order: Ascending" else "Order: Descending") },
                        onClick = { sortAscending = !sortAscending }
                    )
                    HorizontalDivider()
                    Text(
                        "File type",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    DropdownMenuItem(
                        text = { Text(if (fileCategory == null) "✓ All types" else "All types") },
                        onClick = { fileCategory = null; showSortMenu = false }
                    )
                    FILE_CATEGORIES.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(if (fileCategory == category) "✓ $category" else category) },
                            onClick = { fileCategory = category; showSortMenu = false }
                        )
                    }
                }
            }
            SkinkTouchIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Add download",
                onClick = { showAddDialog = true }
            )
            Box {
                SkinkTouchIconButton(
                    icon = Icons.Rounded.MoreVert,
                    contentDescription = "More download actions",
                    onClick = { showMoreMenu = true }
                )
                DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                    if (filteredRecords.isNotEmpty() || filteredTorrents.isNotEmpty()) {
                        DropdownMenuItem(
                            text = { Text("Select all") },
                            leadingIcon = { Icon(Icons.Rounded.SelectAll, null) },
                            onClick = {
                                showMoreMenu = false
                                selectedKeys = filteredRecords.map { DownloadListKeys.forDownload(it.id) }.toSet() +
                                    filteredTorrents.map { DownloadListKeys.forTorrent(it.id) }.toSet()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Manage queues") },
                        leadingIcon = { Icon(Icons.Rounded.Tune, null) },
                        onClick = { showMoreMenu = false; showQueueScreen = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Torrent settings") },
                        leadingIcon = { Icon(Icons.Rounded.SwapVert, null) },
                        onClick = { showMoreMenu = false; showTorrentConfig = true }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                if (alternateSpeedLimitBps > 0) {
                                    "Speed limit: ${formatSpeed(alternateSpeedLimitBps.toDouble())}"
                                } else "Alternate speed limit"
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Speed, null) },
                        onClick = {
                            showMoreMenu = false
                            speedLimitInput = if (alternateSpeedLimitBps > 0) (alternateSpeedLimitBps / 1024).toString() else ""
                            showSpeedDialog = true
                        }
                    )
                }
            }
        }
    }

    val availableQueues = remember(queueNames, records) {
        (queueNames + records.map { it.request.queueName.ifBlank { "Main" } })
            .distinct()
            .filter { it.isNotBlank() }
    }
    val chrome = ChromeThemeTokens.colors
    val scaffoldTitle = if (selectionMode) "${selectedKeys.size} selected" else "Downloads"
    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxSize(),
        color = chrome.omnibox,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useTwoPane = isDesktopTabletLayout(maxWidth)
        if (!useTwoPane && (detailRecord != null || detailTorrent != null)) {
            val rec = detailRecord
            if (rec != null) {
                DownloadDetailsPane(
                    record = rec,
                    showBack = true,
                    onBack = { detailKey = null },
                    onPause = { onPauseDownload(rec.id) },
                    onResume = { onResumeDownload(rec) },
                    onCancel = { onCancelDownload(rec.id) },
                    onOpenWith = { openWith(rec) },
                    onShare = { share(rec) },
                    onRequestRemove = { deleteFile ->
                        if (deleteFile) requestDeleteDownloadFile(rec) else removeDownloadFromList(rec)
                    },
                    onOpenSourcePage = { onOpenSourcePage(rec.request.refreshTarget.ifBlank { rec.url }) },
                    onUpdateRequest = onUpdateDownload?.let { updater -> { req -> updater(rec, req) } },
                    onCopyText = { copyText("Download link", it) },
                    onRename = { requestRename(rec) },
                    onReplaceExpiredUrl = onReplaceExpiredUrl?.let { replacer ->
                        { newUrl ->
                            replacer(rec.id, newUrl)
                            showMessage("Link updated — resuming download")
                        }
                    }
                )
            } else {
                val torrent = detailTorrent
                if (torrent != null) {
                    TorrentDetailsPane(
                        torrent = torrent,
                        showBack = true,
                        onBack = { detailKey = null },
                        onPause = { onPauseTorrent(torrent.id) },
                        onResume = { onResumeTorrent(torrent.id) },
                        onRecheck = { onRecheckTorrent(torrent.id) },
                        onRequestRemove = { requestRemoveTorrent(torrent) },
                        onReannounce = { onReannounceTorrent(torrent.id) },
                        onSetSpeedLimits = onSetTorrentSpeedLimits?.let { setLimits ->
                            { down, up -> setLimits(torrent.id, down, up) }
                        },
                        onSetFilePriority = onSetTorrentFilePriority?.let { setPriority ->
                            { index, priority -> setPriority(torrent.id, index, priority) }
                        },
                        onSetStreaming = onSetTorrentStreaming?.let { setStream ->
                            { enabled -> setStream(torrent.id, enabled) }
                        },
                        onCopyText = { copyText("Copied", it) },
                        onMoveStorage = {
                            pendingMoveTorrentId = torrent.id
                            moveFolderLauncher.launch(null)
                        },
                        stopSeedingAtRatio = torrentPolicy.stopSeedingAtRatio
                    )
                }
            }
        } else {
            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (embedded) Modifier
                        else Modifier.statusBarsPadding().navigationBarsPadding().imePadding()
                    ),
                containerColor = chrome.omnibox,
                contentColor = MaterialTheme.colorScheme.onSurface,
                contentWindowInsets = if (embedded) androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column(modifier = Modifier.fillMaxWidth().background(chrome.toolbar)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showBack || selectionMode) {
                                SkinkTouchIconButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = chrome.iconTint,
                                    onClick = { if (selectionMode) selectedKeys = emptySet() else onBack() }
                                )
                            } else {
                                Spacer(Modifier.width(12.dp))
                            }
                            Text(
                                text = scaffoldTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = chrome.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                            )
                            actions()
                        }
                        HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.6f))
                    }
                }
            ) { padding ->
                Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                    DownloadFiltersAndSummary(
                        records = records,
                        torrents = torrents,
                        filter = filter,
                        onFilterChange = { filter = it },
                        availableQueues = availableQueues,
                        selectedQueue = selectedQueue,
                        onSelectQueue = { selectedQueue = it },
                        meteredPolicy = meteredPolicy,
                        query = query,
                        onQueryChange = { query = it },
                        freeBytes = freeBytes,
                        isPrivateTab = isPrivateTab,
                        countFor = { filterCount(it) }
                    )
                    if (downloadLocation?.accessLost == true) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                            ) {
                                Text(
                                    "Download folder access lost",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    "Skink cannot access ${downloadLocation.label.ifBlank { "the selected folder" }}. Android may have revoked permission or the folder is unavailable. Choose a replacement folder to keep downloading.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                                    if (onChangeDownloadFolder != null) {
                                        TextButton(
                                            onClick = onChangeDownloadFolder,
                                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                        ) { Text("Choose folder") }
                                    }
                                    if (onUseAppDownloadFolder != null) {
                                        TextButton(
                                            onClick = onUseAppDownloadFolder,
                                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                        ) { Text("Use app folder") }
                                    }
                                }
                            }
                        }
                    }
                    if (useTwoPane) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            DownloadListContent(
                                filteredRecords = filteredRecords,
                                filteredTorrents = filteredTorrents,
                                allRecords = records,
                                allTorrents = torrents,
                                filter = filter,
                                query = query,
                                fileCategory = fileCategory,
                                selectionMode = selectionMode,
                                selectedKeys = selectedKeys,
                                detailKey = detailKey,
                                displayName = displayName,
                                isTwoPane = true,
                                stopSeedingAtRatio = torrentPolicy.stopSeedingAtRatio,
                                meteredPolicy = meteredPolicy,
                                onRowClick = { handleRowClick(it) },
                                onRowLongClick = { handleRowLongClick(it) },
                                onClearFilters = {
                                    query = ""
                                    fileCategory = null
                                    selectedQueue = null
                                    filter = DownloadFilter.ALL
                                },
                                onAddDownload = { showAddDialog = true },
                                onPauseDownload = onPauseDownload,
                                onResumeDownload = onResumeDownload,
                                onOpenWith = { openWith(it) },
                                onShare = { share(it) },
                                onCopyLink = { copyText("Download link", it.url) },
                                onRemoveFromList = { removeDownloadFromList(it) },
                                onRequestDeleteFile = { requestDeleteDownloadFile(it) },
                                onRenameDownload = { requestRename(it) },
                                onOpenSourcePage = onOpenSourcePage,
                                onPauseTorrent = onPauseTorrent,
                                onResumeTorrent = onResumeTorrent,
                                onRecheckTorrent = onRecheckTorrent,
                                onSetTorrentFilePriority = onSetTorrentFilePriority,
                                onRequestRemoveTorrent = { requestRemoveTorrent(it) },
                                modifier = Modifier.weight(0.42f).fillMaxHeight()
                            )
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .fillMaxHeight()
                                    .background(chrome.tabDivider.copy(alpha = 0.6f))
                            )
                            Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                                when {
                                    detailRecord != null -> DownloadDetailsPane(
                                        record = detailRecord,
                                        showBack = false,
                                        onBack = { detailKey = null },
                                        onPause = { onPauseDownload(detailRecord.id) },
                                        onResume = { onResumeDownload(detailRecord) },
                                        onCancel = { onCancelDownload(detailRecord.id) },
                                        onOpenWith = { openWith(detailRecord) },
                                        onShare = { share(detailRecord) },
                                        onRequestRemove = { deleteFile ->
                                            if (deleteFile) requestDeleteDownloadFile(detailRecord)
                                            else removeDownloadFromList(detailRecord)
                                        },
                                        onOpenSourcePage = {
                                            onOpenSourcePage(detailRecord.request.refreshTarget.ifBlank { detailRecord.url })
                                        },
                                        onUpdateRequest = onUpdateDownload?.let { updater ->
                                            { req -> updater(detailRecord, req) }
                                        },
                                        onCopyText = { copyText("Download link", it) },
                                        onRename = { requestRename(detailRecord) },
                                        onReplaceExpiredUrl = onReplaceExpiredUrl?.let { replacer ->
                                            { newUrl ->
                                                replacer(detailRecord.id, newUrl)
                                                showMessage("Link updated — resuming download")
                                            }
                                        }
                                    )
                                    detailTorrent != null -> TorrentDetailsPane(
                                        torrent = detailTorrent,
                                        showBack = false,
                                        onBack = { detailKey = null },
                                        onPause = { onPauseTorrent(detailTorrent.id) },
                                        onResume = { onResumeTorrent(detailTorrent.id) },
                                        onRecheck = { onRecheckTorrent(detailTorrent.id) },
                                        onRequestRemove = { requestRemoveTorrent(detailTorrent) },
                                        onReannounce = { onReannounceTorrent(detailTorrent.id) },
                                        onSetSpeedLimits = onSetTorrentSpeedLimits?.let { setLimits ->
                                            { down, up -> setLimits(detailTorrent.id, down, up) }
                                        },
                                        onSetFilePriority = onSetTorrentFilePriority?.let { setPriority ->
                                            { index, priority -> setPriority(detailTorrent.id, index, priority) }
                                        },
                                        onSetStreaming = onSetTorrentStreaming?.let { setStream ->
                                            { enabled -> setStream(detailTorrent.id, enabled) }
                                        },
                                        onCopyText = { copyText("Copied", it) },
                                        onMoveStorage = {
                                            pendingMoveTorrentId = detailTorrent.id
                                            moveFolderLauncher.launch(null)
                                        },
                                        stopSeedingAtRatio = torrentPolicy.stopSeedingAtRatio
                                    )
                                    else -> SkinkStateView(
                                        kind = UiStateKind.EMPTY,
                                        title = "Select an item",
                                        message = "Choose a download or torrent to inspect segments or toggle per-file priorities.",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    } else {
                        DownloadListContent(
                            filteredRecords = filteredRecords,
                            filteredTorrents = filteredTorrents,
                            allRecords = records,
                            allTorrents = torrents,
                            filter = filter,
                            query = query,
                            fileCategory = fileCategory,
                            selectionMode = selectionMode,
                            selectedKeys = selectedKeys,
                            detailKey = detailKey,
                            displayName = displayName,
                            isTwoPane = false,
                            stopSeedingAtRatio = torrentPolicy.stopSeedingAtRatio,
                            meteredPolicy = meteredPolicy,
                            onRowClick = { handleRowClick(it) },
                            onRowLongClick = { handleRowLongClick(it) },
                            onClearFilters = {
                                query = ""
                                fileCategory = null
                                selectedQueue = null
                                filter = DownloadFilter.ALL
                            },
                            onAddDownload = { showAddDialog = true },
                            onPauseDownload = onPauseDownload,
                            onResumeDownload = onResumeDownload,
                            onOpenWith = { openWith(it) },
                            onShare = { share(it) },
                            onCopyLink = { copyText("Download link", it.url) },
                            onRemoveFromList = { removeDownloadFromList(it) },
                            onRequestDeleteFile = { requestDeleteDownloadFile(it) },
                            onRenameDownload = { requestRename(it) },
                            onOpenSourcePage = onOpenSourcePage,
                            onPauseTorrent = onPauseTorrent,
                            onResumeTorrent = onResumeTorrent,
                            onRecheckTorrent = onRecheckTorrent,
                            onSetTorrentFilePriority = onSetTorrentFilePriority,
                            onRequestRemoveTorrent = { requestRemoveTorrent(it) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
    }
    }

    renameTarget?.let { rec ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename file") },
            text = {
                Column {
                    Text(
                        "Enter a new file name. Skink keeps the original extension if you leave it out.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText
                    )
                    Spacer(Modifier.height(SkinkSpacing.sm))
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = { renameInput = it },
                        label = { Text("File name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = renameInput.isNotBlank(),
                    onClick = {
                        val result = onRenameDownload?.invoke(rec.id, renameInput)
                            ?: Result.failure(IllegalStateException("Renaming is not available."))
                        result.onSuccess {
                            renameTarget = null
                            showMessage("Renamed to ${renameInput.trim()}")
                        }.onFailure { error ->
                            showMessage(error.message ?: "Could not rename the file")
                        }
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(
                    onClick = { renameTarget = null },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }

    pendingMagnetConfirm?.let { (magnet, payload) ->
        val (initialSequential, streaming) = payload
        var confirmSequential by remember(magnet) { mutableStateOf(initialSequential) }
        var privateAcknowledged by remember(magnet) { mutableStateOf(!isPrivateTab) }
        val chrome = ChromeThemeTokens.colors
        AlertDialog(
            onDismissRequest = { pendingMagnetConfirm = null },
            containerColor = chrome.activeTab,
            title = {
                Text(
                    if (isPrivateTab && !privateAcknowledged) "Private tab confirmation"
                    else if (isPrivateTab) "Add torrent from private tab?"
                    else "Add torrent?",
                    color = chrome.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isPrivateTab && !privateAcknowledged) {
                        Surface(
                            color = chrome.omniboxFocusRing.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Rounded.VisibilityOff,
                                    contentDescription = null,
                                    tint = chrome.omniboxFocusRing,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "This magnet was opened from a private tab. Skink will not persist it to your torrent history, but BitTorrent still exposes your IP address to peers in the swarm.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = chrome.primaryText
                                )
                            }
                        }
                    } else {
                        Surface(
                            color = SkinkThemeTokens.semantic.warning.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(12.dp),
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
                                    "IP visibility warning: peers in the torrent swarm can see your public IP address while this torrent is active.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = chrome.primaryText
                                )
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChromeTagChip(
                                label = if (torrentPolicy.uploadOnlyOnUnmetered) "Unmetered upload only" else "Uploads on any network",
                                accent = chrome.omniboxFocusRing
                            )
                            ChromeTagChip(
                                label = "Stop at ${String.format(Locale.US, "%.1f", torrentPolicy.stopSeedingAtRatio)} ratio",
                                accent = chrome.secondaryText
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { confirmSequential = !confirmSequential },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = confirmSequential,
                                onCheckedChange = { confirmSequential = it }
                            )
                            Text(
                                "Download pieces in order (sequential)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = chrome.primaryText
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isPrivateTab && !privateAcknowledged) {
                            privateAcknowledged = true
                        } else {
                            pendingMagnetConfirm = null
                            onAddMagnet(magnet, confirmSequential, streaming)
                        }
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text(if (isPrivateTab && !privateAcknowledged) "Continue" else "Add torrent")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingMagnetConfirm = null },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }

    pendingDeleteConfirm?.let { keys ->
        AlertDialog(
            onDismissRequest = { pendingDeleteConfirm = null },
            title = { Text("Delete ${keys.size} item(s)?") },
            text = { Text("This removes the selected items from the list and deletes their downloaded files. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        keys.forEach { key ->
                            if (key.startsWith("dl:")) onRemoveDownload(key.removePrefix("dl:"), true)
                            else onRemoveTorrent(key.removePrefix("tr:"), true)
                        }
                        if (keys.any { it == detailKey }) detailKey = null
                        selectedKeys = emptySet()
                        pendingDeleteConfirm = null
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteConfirm = null },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }

    pendingDeleteDownload?.let { rec ->
        AlertDialog(
            onDismissRequest = { pendingDeleteDownload = null },
            title = { Text("Delete file?") },
            text = { Text("This removes ${displayName(rec)} from the list and deletes the downloaded file. This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteDownload = null
                        performDeleteDownloadFile(rec)
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Delete file") }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteDownload = null },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }

    pendingTorrentRemove?.let { torrent ->
        AlertDialog(
            onDismissRequest = { pendingTorrentRemove = null },
            title = { Text("Remove torrent?") },
            text = { Text("Remove ${torrent.name} from the list? You can keep the downloaded files or delete them.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingTorrentRemove = null
                        onRemoveTorrent(torrent.id, true)
                        if (detailKey == "tr:${torrent.id}") detailKey = null
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Delete files") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = { pendingTorrentRemove = null },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Cancel") }
                    TextButton(
                        onClick = {
                            pendingTorrentRemove = null
                            onRemoveTorrent(torrent.id, false)
                            if (detailKey == DownloadListKeys.forTorrent(torrent.id)) detailKey = null
                        },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Keep files") }
                }
            }
        )
    }

    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            title = { Text("Alternate speed limit") },
            text = {
                Column {
                    Text(
                        "Total download speed limit in KiB/s. Empty or 0 turns it off.",
                        style = MaterialTheme.typography.bodySmall
                    )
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
                TextButton(
                    onClick = {
                        onSetAlternateSpeedLimit((speedLimitInput.toLongOrNull() ?: 0L) * 1024L)
                        showSpeedDialog = false
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSpeedDialog = false },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }

    if (showTorrentConfig) {
        TorrentConfigurationDialog(
            policy = torrentPolicy,
            onSave = { updated ->
                onUpdateTorrentPolicy(updated)
                showTorrentConfig = false
            },
            onDismiss = { showTorrentConfig = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadFiltersAndSummary(
    records: List<DownloadRecord>,
    torrents: List<TorrentItemState>,
    filter: DownloadFilter,
    onFilterChange: (DownloadFilter) -> Unit,
    availableQueues: List<String>,
    selectedQueue: String?,
    onSelectQueue: (String?) -> Unit,
    meteredPolicy: MeteredNetworkPolicy,
    query: String,
    onQueryChange: (String) -> Unit,
    freeBytes: Long?,
    isPrivateTab: Boolean,
    countFor: (DownloadFilter) -> Int
) {
    val chrome = ChromeThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(chrome.toolbar)
            .padding(bottom = 8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search downloads", color = chrome.secondaryText) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = chrome.iconTint, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DownloadFilter.entries.forEach { option ->
                val count = countFor(option)
                FilterChip(
                    selected = filter == option && selectedQueue == null,
                    onClick = {
                        onFilterChange(option)
                        if (option == DownloadFilter.TORRENTS) onSelectQueue(null)
                    },
                    label = {
                        Text(
                            "${option.label} $count",
                            style = MaterialTheme.typography.labelMedium.tabular()
                        )
                    },
                    modifier = Modifier.sizeIn(minHeight = 36.dp)
                )
            }
            if (availableQueues.size > 1) {
                availableQueues.forEach { queue ->
                    val qCount = records.count { it.request.queueName.equals(queue, ignoreCase = true) }
                    FilterChip(
                        selected = selectedQueue == queue,
                        onClick = { onSelectQueue(if (selectedQueue == queue) null else queue) },
                        label = {
                            Text(
                                "$queue $qCount",
                                style = MaterialTheme.typography.labelMedium.tabular()
                            )
                        },
                        modifier = Modifier.sizeIn(minHeight = 36.dp)
                    )
                }
            }
        }
        if (meteredPolicy != MeteredNetworkPolicy.ALLOW || isPrivateTab) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (meteredPolicy != MeteredNetworkPolicy.ALLOW) {
                    ChromeTagChip(
                        label = if (meteredPolicy == MeteredNetworkPolicy.PAUSE_ACTIVE) "Metered: Pause active" else "Metered: Hold new",
                        accent = SkinkThemeTokens.semantic.warning,
                        icon = Icons.Rounded.SignalCellularAlt
                    )
                }
                if (isPrivateTab) {
                    ChromeTagChip(
                        label = "Private session",
                        accent = chrome.omniboxFocusRing,
                        icon = Icons.Rounded.VisibilityOff
                    )
                }
            }
        }
        if (records.isNotEmpty() || torrents.isNotEmpty()) {
            val totalDown = records.filter { it.status == DownloadStatus.DOWNLOADING }.sumOf { it.speedBytesPerSec } +
                torrents.sumOf { it.downloadRateBps.toDouble() }
            val totalUp = torrents.sumOf { it.uploadRateBps }.toDouble()
            val activeCount = records.count { it.status.isActive } + torrents.count { it.status.isActive }
            val queuedCount = records.count { it.status == DownloadStatus.QUEUED } + torrents.count { it.status == DownloadStatus.QUEUED }
            Surface(
                color = chrome.omnibox,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (filter == DownloadFilter.TORRENTS) {
                        val totalDownloaded = torrents.sumOf { it.downloadedBytes }
                        val totalUploaded = torrents.sumOf { it.uploadedBytes }
                        val aggregateRatio = if (totalDownloaded > 0) totalUploaded.toFloat() / totalDownloaded.toFloat() else 0f
                        SkinkStatItem("Download", formatSpeed(totalDown), icon = Icons.Rounded.PlayArrow)
                        SkinkStatItem("Upload", formatSpeed(totalUp), icon = Icons.Rounded.SwapVert)
                        SkinkStatItem("Active", activeCount.toString())
                        SkinkStatItem("Peers", torrents.sumOf { it.numPeers }.toString())
                        SkinkStatItem("Seeds", torrents.sumOf { it.numSeeds }.toString())
                        SkinkStatItem("Ratio", String.format(Locale.US, "%.2f", aggregateRatio))
                    } else {
                        SkinkStatItem("Download", formatSpeed(totalDown), icon = Icons.Rounded.PlayArrow)
                        if (torrents.isNotEmpty() || totalUp > 0.0) {
                            SkinkStatItem("Upload", formatSpeed(totalUp), icon = Icons.Rounded.SwapVert)
                        }
                        SkinkStatItem("Active", activeCount.toString())
                        SkinkStatItem("Queued", queuedCount.toString())
                        if (freeBytes != null && freeBytes > 0) {
                            SkinkStatItem("Free", formatBytes(freeBytes))
                        }
                    }
                }
            }
        }
    }
    HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.5f))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadListContent(
    filteredRecords: List<DownloadRecord>,
    filteredTorrents: List<TorrentItemState>,
    allRecords: List<DownloadRecord>,
    allTorrents: List<TorrentItemState>,
    filter: DownloadFilter,
    query: String,
    fileCategory: String?,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    detailKey: String?,
    displayName: (DownloadRecord) -> String,
    isTwoPane: Boolean,
    stopSeedingAtRatio: Float,
    meteredPolicy: MeteredNetworkPolicy,
    onRowClick: (String) -> Unit,
    onRowLongClick: (String) -> Unit,
    onClearFilters: () -> Unit,
    onAddDownload: () -> Unit,
    onPauseDownload: (String) -> Unit,
    onResumeDownload: (DownloadRecord) -> Unit,
    onOpenWith: (DownloadRecord) -> Unit,
    onShare: (DownloadRecord) -> Unit,
    onCopyLink: (DownloadRecord) -> Unit,
    onRemoveFromList: (DownloadRecord) -> Unit,
    onRequestDeleteFile: (DownloadRecord) -> Unit,
    onRenameDownload: (DownloadRecord) -> Unit,
    onOpenSourcePage: (String) -> Unit,
    onPauseTorrent: (String) -> Unit,
    onResumeTorrent: (String) -> Unit,
    onRecheckTorrent: (String) -> Unit,
    onSetTorrentFilePriority: ((String, Int, TorrentFilePriority) -> Unit)?,
    onRequestRemoveTorrent: (TorrentItemState) -> Unit,
    modifier: Modifier = Modifier
) {
    val chrome = ChromeThemeTokens.colors
    if (filteredRecords.isEmpty() && filteredTorrents.isEmpty()) {
        val hasAny = allRecords.isNotEmpty() || allTorrents.isNotEmpty()
        val filtered = query.isNotBlank() || fileCategory != null || filter != DownloadFilter.ALL
        val title = when {
            !hasAny -> "No downloads yet"
            query.isNotBlank() -> "No matching downloads"
            filter == DownloadFilter.ACTIVE -> "No active downloads"
            filter == DownloadFilter.QUEUED -> "Nothing in the queue"
            filter == DownloadFilter.COMPLETED -> "No completed downloads"
            filter == DownloadFilter.FAILED -> "No failed downloads"
            filter == DownloadFilter.PAUSED -> "No paused downloads"
            filter == DownloadFilter.TORRENTS -> "No torrents yet"
            else -> "No matching downloads"
        }
        val message = when {
            !hasAny -> "Files and torrents you download appear here. Use Add to start a download or open a .torrent file."
            query.isNotBlank() -> "Try a different file name, link, or category."
            filter == DownloadFilter.ACTIVE -> "Downloads that are running or queued appear here."
            filter == DownloadFilter.QUEUED -> "Downloads waiting for a free queue slot appear here."
            filter == DownloadFilter.COMPLETED -> "Finished downloads appear here."
            filter == DownloadFilter.FAILED -> "Downloads that stopped with an error appear here."
            filter == DownloadFilter.PAUSED -> "Paused downloads appear here."
            filter == DownloadFilter.TORRENTS -> "Magnet links and .torrent files you add appear here."
            else -> "Try a different search or file type."
        }
        SkinkStateView(
            kind = UiStateKind.EMPTY,
            title = title,
            message = message,
            primaryActionLabel = if (hasAny && filtered) "Show all downloads" else "Add download",
            onPrimaryAction = if (hasAny && filtered) onClearFilters else onAddDownload,
            modifier = modifier
        )
        return
    }

    if (BuildConfig.DEBUG) {
        DownloadListKeys.requireUnique(
            filteredRecords.map { DownloadListKeys.forDownload(it.id) } +
                filteredTorrents.map { DownloadListKeys.forTorrent(it.id) }
        )
    }
    LazyColumn(
        modifier = modifier.background(chrome.omnibox),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val showBothHeaders = filter == DownloadFilter.ALL && filteredRecords.isNotEmpty() && filteredTorrents.isNotEmpty()
        if (filteredRecords.isNotEmpty()) {
            if (showBothHeaders) {
                item(key = "header-downloads") {
                    Text(
                        "Files",
                        style = MaterialTheme.typography.titleSmall,
                        color = chrome.omniboxFocusRing,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
            items(filteredRecords, key = { DownloadListKeys.forDownload(it.id) }) { rec ->
                val key = DownloadListKeys.forDownload(rec.id)
                DownloadRowItem(
                    record = rec,
                    displayName = displayName(rec),
                    selectionMode = selectionMode,
                    isSelected = key in selectedKeys,
                    isCurrent = detailKey == key,
                    meteredPolicy = meteredPolicy,
                    onClick = { onRowClick(key) },
                    onLongClick = { onRowLongClick(key) },
                    onPause = { onPauseDownload(rec.id) },
                    onResume = { onResumeDownload(rec) },
                    onOpenWith = { onOpenWith(rec) },
                    onShare = { onShare(rec) },
                    onCopyLink = { onCopyLink(rec) },
                    onRemoveFromList = { onRemoveFromList(rec) },
                    onRequestDelete = { onRequestDeleteFile(rec) },
                    onRename = { onRenameDownload(rec) },
                    onOpenSourcePage = { onOpenSourcePage(rec.request.refreshTarget.ifBlank { rec.url }) }
                )
            }
        }
        if (filteredTorrents.isNotEmpty()) {
            if (showBothHeaders) {
                item(key = "header-torrents") {
                    Text(
                        "Torrents",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                    )
                }
            }
            items(filteredTorrents, key = { DownloadListKeys.forTorrent(it.id) }) { torrent ->
                val key = DownloadListKeys.forTorrent(torrent.id)
                TorrentRowItem(
                    torrent = torrent,
                    selectionMode = selectionMode,
                    isSelected = key in selectedKeys,
                    isCurrent = detailKey == key,
                    allowInlineExpand = !isTwoPane,
                    stopSeedingAtRatio = stopSeedingAtRatio,
                    onClick = { onRowClick(key) },
                    onLongClick = { onRowLongClick(key) },
                    onPause = { onPauseTorrent(torrent.id) },
                    onResume = { onResumeTorrent(torrent.id) },
                    onRecheck = { onRecheckTorrent(torrent.id) },
                    onSetFilePriority = onSetTorrentFilePriority?.let { setPriority ->
                        { index, priority -> setPriority(torrent.id, index, priority) }
                    },
                    onRequestRemove = { onRequestRemoveTorrent(torrent) }
                )
            }
        }
    }
}


private data class SwipeRowAction(
    val label: String,
    val icon: ImageVector,
    val color: Color,
    val onClick: () -> Unit
)

@Composable
private fun SwipeActionRow(
    action: SwipeRowAction?,
    content: @Composable () -> Unit
) {
    var offsetX by remember(action?.label) { mutableStateOf(0f) }
    Box(modifier = Modifier.fillMaxWidth()) {
        if (action != null && offsetX < -4f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(action.color.copy(alpha = 0.16f))
                    .padding(horizontal = SkinkSpacing.lg),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(action.icon, contentDescription = null, tint = action.color, modifier = Modifier.size(SkinkSizes.iconSm))
                Spacer(Modifier.width(SkinkSpacing.xs))
                Text(action.label, style = MaterialTheme.typography.labelLarge, color = action.color)
            }
        }
        Box(
            modifier = Modifier
                .graphicsLayer { translationX = offsetX }
                .pointerInput(action?.label) {
                    if (action == null) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offsetX = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            if (dragAmount < 0f || offsetX < 0f) {
                                change.consume()
                                offsetX = (offsetX + dragAmount).coerceIn(-140f, 0f)
                            }
                        },
                        onDragEnd = {
                            if (offsetX <= -96f) action.onClick()
                            offsetX = 0f
                        },
                        onDragCancel = { offsetX = 0f }
                    )
                }
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun DownloadRowItem(
    record: DownloadRecord,
    displayName: String,
    selectionMode: Boolean,
    isSelected: Boolean,
    isCurrent: Boolean,
    meteredPolicy: MeteredNetworkPolicy,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpenWith: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onRemoveFromList: () -> Unit,
    onRequestDelete: () -> Unit,
    onRename: () -> Unit,
    onOpenSourcePage: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    var showMenu by remember { mutableStateOf(false) }
    val fraction = if (record.totalBytes > 0) {
        (record.completedBytes.toFloat() / record.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val remaining = if (record.totalBytes > 0) (record.totalBytes - record.completedBytes).coerceAtLeast(0L) else -1L
    val etaSeconds = if (record.status == DownloadStatus.DOWNLOADING && record.speedBytesPerSec > 0.0 && remaining > 0) {
        (remaining / record.speedBytesPerSec).toLong()
    } else -1L
    val sourceHost = remember(record.url) { hostOf(record.url) }
    val mediaStage = remember(record.url, record.displayName, record.errorMessage, record.status) {
        mediaStreamBadgeOf(record)
    }
    val expiredHost = remember(record.url, record.request.refreshTarget, record.errorMessage, record.status) {
        expiredHostProviderOf(record)
    }
    val statusColor = downloadStatusColor(record.status)

    val swipeAction = if (selectionMode) null else when {
        record.status.isActive -> SwipeRowAction("Pause", Icons.Rounded.Pause, chrome.omniboxFocusRing) { onPause() }
        record.status == DownloadStatus.PAUSED || record.status == DownloadStatus.FAILED ->
            SwipeRowAction("Resume", Icons.Rounded.PlayArrow, chrome.omniboxFocusRing) { onResume() }
        record.status == DownloadStatus.COMPLETED ->
            SwipeRowAction("Share", Icons.Rounded.Share, chrome.omniboxFocusRing) { onShare() }
        else -> null
    }
    SwipeActionRow(swipeAction) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .then(
                    if (isCurrent || isSelected) {
                        Modifier.border(1.5.dp, chrome.omniboxFocusRing, RoundedCornerShape(16.dp))
                    } else {
                        Modifier
                    }
                )
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .semantics { selected = isSelected || isCurrent },
            shape = RoundedCornerShape(16.dp),
            color = chrome.activeTab
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (selectionMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = chrome.omniboxFocusRing,
                        modifier = Modifier.padding(top = 6.dp).size(22.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(chrome.omnibox),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        downloadCategoryIcon(record.category),
                        contentDescription = "${record.category} file",
                        modifier = Modifier.size(20.dp),
                        tint = chrome.iconTint
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = chrome.primaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (sourceHost.isNotBlank()) {
                        Text(
                            text = sourceHost,
                            style = MaterialTheme.typography.labelSmall,
                            color = chrome.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChromeStatusPill(
                            label = downloadDisplayStatus(record.status),
                            color = statusColor
                        )
                        if (mediaStage != null) {
                            ChromeTagChip(
                                label = mediaStage.badgeLabel,
                                accent = chrome.omniboxFocusRing
                            )
                        }
                        if (record.request.queueName.isNotBlank() && record.request.queueName != "Main") {
                            ChromeTagChip(label = record.request.queueName)
                        }
                        if (record.segments.size > 1 && record.status.isActive) {
                            ChromeTagChip(label = "${record.segments.size} conns")
                        }
                        if (meteredPolicy != MeteredNetworkPolicy.ALLOW && record.status == DownloadStatus.PAUSED) {
                            ChromeTagChip(
                                label = "Metered",
                                accent = SkinkThemeTokens.semantic.warning
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            val sizePart = if (record.totalBytes > 0) {
                                "${formatBytes(record.completedBytes)} / ${formatBytes(record.totalBytes)}"
                            } else formatBytes(record.completedBytes)
                            append(sizePart)
                            if (record.status == DownloadStatus.DOWNLOADING) {
                                append(" · ${formatSpeed(record.speedBytesPerSec)}")
                                if (etaSeconds >= 0) append(" · ${formatEta(etaSeconds)}")
                            } else if (mediaStage != null && record.status.isActive) {
                                append(" · ${mediaStage.stageDetail}")
                            } else if (record.totalBytes > 0 && record.status != DownloadStatus.COMPLETED) {
                                append(" · ${formatPercent(fraction)}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = chrome.secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (record.totalBytes > 0 && (record.status.isActive || record.status == DownloadStatus.PAUSED)) {
                        SegmentMapBar(
                            segments = record.segments,
                            fallbackProgress = fraction,
                            fallbackColor = statusColor,
                            heightDp = 6
                        )
                    } else if (record.status == DownloadStatus.CONNECTING && record.totalBytes <= 0) {
                        SkinkProgressBar(progress = null, color = chrome.omniboxFocusRing)
                    }
                    if (record.status == DownloadStatus.FAILED && record.errorMessage.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Icon(
                                        Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(top = 2.dp).size(14.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (expiredHost != null) "$expiredHost link expired — refresh from source page"
                                        else humanReadableError(record.errorMessage),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                TextButton(
                                    onClick = onOpenSourcePage,
                                    modifier = Modifier.sizeIn(minHeight = 36.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Refresh link")
                                }
                            }
                        }
                    }
                }
                if (!selectionMode) {
                    Spacer(Modifier.width(4.dp))
                    when {
                        record.status.isActive -> SkinkTouchIconButton(
                            icon = Icons.Rounded.Pause,
                            contentDescription = "Pause $displayName",
                            tint = chrome.iconTint,
                            onClick = onPause
                        )
                        record.status == DownloadStatus.PAUSED || record.status == DownloadStatus.FAILED ||
                            record.status == DownloadStatus.CANCELED -> SkinkTouchIconButton(
                            icon = Icons.Rounded.PlayArrow,
                            contentDescription = if (record.status == DownloadStatus.FAILED) "Retry $displayName" else "Resume $displayName",
                            tint = chrome.iconTint,
                            onClick = onResume
                        )
                        else -> Box {
                            SkinkTouchIconButton(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = "Actions for $displayName",
                                tint = chrome.iconTint,
                                onClick = { showMenu = true }
                            )
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Open with") },
                                    leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                                    onClick = { showMenu = false; onOpenWith() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                    onClick = { showMenu = false; onShare() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy link") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                    onClick = { showMenu = false; onCopyLink() }
                                )
                                if (record.status == DownloadStatus.COMPLETED) {
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                        onClick = { showMenu = false; onRename() }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text("Remove from list") },
                                    leadingIcon = { Icon(Icons.Rounded.Cancel, null) },
                                    onClick = { showMenu = false; onRemoveFromList() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete file") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = { showMenu = false; onRequestDelete() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun TorrentRowItem(
    torrent: TorrentItemState,
    selectionMode: Boolean,
    isSelected: Boolean,
    isCurrent: Boolean,
    allowInlineExpand: Boolean,
    stopSeedingAtRatio: Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRecheck: () -> Unit,
    onSetFilePriority: ((Int, TorrentFilePriority) -> Unit)?,
    onRequestRemove: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    var showMenu by remember { mutableStateOf(false) }
    var filesExpanded by remember(torrent.id) { mutableStateOf(false) }
    val fraction = if (torrent.totalBytes > 0) {
        (torrent.downloadedBytes.toFloat() / torrent.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val statusColor = if (torrent.seeding) Color(0xFF1E8E3E) else downloadStatusColor(torrent.status)
    val transportChips = remember(torrent.sequential, torrent.streaming, torrent.peers, torrent.trackers, torrent.numPeers) {
        torrentTransportChips(torrent)
    }

    val swipeAction = if (selectionMode) null else if (torrent.status.isActive) {
        SwipeRowAction("Pause", Icons.Rounded.Pause, chrome.omniboxFocusRing) { onPause() }
    } else {
        SwipeRowAction("Resume", Icons.Rounded.PlayArrow, chrome.omniboxFocusRing) { onResume() }
    }
    SwipeActionRow(swipeAction) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .then(
                    if (isCurrent || isSelected) {
                        Modifier.border(1.5.dp, chrome.omniboxFocusRing, RoundedCornerShape(16.dp))
                    } else {
                        Modifier
                    }
                )
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .semantics { selected = isSelected || isCurrent },
            shape = RoundedCornerShape(16.dp),
            color = chrome.activeTab
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    if (selectionMode) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = if (isSelected) "Selected" else "Not selected",
                            tint = chrome.omniboxFocusRing,
                            modifier = Modifier.padding(top = 6.dp).size(22.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(chrome.omnibox),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.SwapVert,
                            contentDescription = "Torrent",
                            modifier = Modifier.size(20.dp),
                            tint = chrome.omniboxFocusRing
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = torrent.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = chrome.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ChromeStatusPill(
                                label = torrentDisplayStatus(torrent),
                                color = statusColor
                            )
                            transportChips.forEach { chip ->
                                ChromeTagChip(
                                    label = chip,
                                    accent = if (chip == "Sequential" || chip == "Streaming") chrome.omniboxFocusRing else chrome.secondaryText
                                )
                            }
                        }
                        Text(
                            text = buildString {
                                if (torrent.totalBytes > 0) {
                                    append("${formatBytes(torrent.downloadedBytes)} / ${formatBytes(torrent.totalBytes)}")
                                } else {
                                    append(if (torrent.status == DownloadStatus.CONNECTING) "Resolving magnet metadata" else "Waiting for metadata")
                                }
                                if (torrent.downloadRateBps > 0 || torrent.uploadRateBps > 0) {
                                    append(" · ↓ ${formatSpeed(torrent.downloadRateBps.toDouble())}")
                                    append(" ↑ ${formatSpeed(torrent.uploadRateBps.toDouble())}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = chrome.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Peers ${torrent.numPeers} · Seeds ${torrent.numSeeds}",
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            color = chrome.secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (torrent.totalBytes > 0) {
                            SkinkProgressBar(progress = fraction, color = statusColor)
                        } else if (torrent.status == DownloadStatus.CONNECTING) {
                            SkinkProgressBar(progress = null, color = chrome.omniboxFocusRing)
                        }
                        TorrentRatioBar(
                            ratio = torrent.ratio,
                            targetRatio = stopSeedingAtRatio
                        )
                        if (torrent.status == DownloadStatus.FAILED && torrent.errorMessage.isNotBlank()) {
                            Text(
                                humanReadableError(torrent.errorMessage),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!selectionMode) {
                        Spacer(Modifier.width(4.dp))
                        val showQuickAction = torrent.status.isActive ||
                            torrent.status == DownloadStatus.PAUSED || torrent.status == DownloadStatus.FAILED
                        if (showQuickAction) {
                            if (torrent.status.isActive) {
                                SkinkTouchIconButton(
                                    icon = Icons.Rounded.Pause,
                                    contentDescription = "Pause ${torrent.name}",
                                    tint = chrome.iconTint,
                                    onClick = onPause
                                )
                            } else {
                                SkinkTouchIconButton(
                                    icon = Icons.Rounded.PlayArrow,
                                    contentDescription = "Resume ${torrent.name}",
                                    tint = chrome.iconTint,
                                    onClick = onResume
                                )
                            }
                        }
                        Box {
                            SkinkTouchIconButton(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = "Actions for ${torrent.name}",
                                tint = chrome.iconTint,
                                onClick = { showMenu = true }
                            )
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Recheck") },
                                    leadingIcon = { Icon(Icons.Rounded.Refresh, null) },
                                    onClick = { showMenu = false; onRecheck() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Remove torrent") },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                    onClick = { showMenu = false; onRequestRemove() }
                                )
                            }
                        }
                    }
                }
                if (allowInlineExpand && torrent.files.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { filesExpanded = !filesExpanded }
                            .padding(top = 6.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Files (${torrent.files.size})",
                            style = MaterialTheme.typography.labelMedium.tabular(),
                            color = chrome.omniboxFocusRing,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (filesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (filesExpanded) "Collapse files" else "Expand files",
                            tint = chrome.iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (filesExpanded) {
                        Spacer(Modifier.height(4.dp))
                        torrent.files.forEach { file ->
                            val isIncluded = file.priority != TorrentFilePriority.IGNORE
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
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
                                    Spacer(Modifier.width(4.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = file.path,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = chrome.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatBytes(file.downloadedBytes)} / ${formatBytes(file.sizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall.tabular(),
                                            color = chrome.secondaryText
                                        )
                                    }
                                }
                                if (onSetFilePriority != null) {
                                    Row(
                                        modifier = Modifier.padding(start = 36.dp, top = 2.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(
                                            TorrentFilePriority.IGNORE,
                                            TorrentFilePriority.NORMAL,
                                            TorrentFilePriority.HIGH
                                        ).forEach { prio ->
                                            FilterChip(
                                                selected = file.priority == prio,
                                                onClick = { onSetFilePriority(file.index, prio) },
                                                label = { Text(prio.label, style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.sizeIn(minHeight = 28.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QueueManagementScreen(
    queueNames: List<String>,
    getQueueConcurrency: (String) -> Int,
    isQueueEnabled: (String) -> Boolean,
    onSetQueueConcurrency: (String, Int) -> Unit,
    onSetQueueEnabled: (String, Boolean) -> Unit,
    meteredPolicy: MeteredNetworkPolicy,
    onSetMeteredPolicy: (MeteredNetworkPolicy) -> Unit,
    alternateSpeedLimitBps: Long,
    onOpenSpeedLimit: () -> Unit,
    onBack: () -> Unit
) {
    var addedQueues by remember { mutableStateOf(listOf<String>()) }
    var showAddQueue by remember { mutableStateOf(false) }
    var newQueueName by remember { mutableStateOf("") }
    val allQueues = (queueNames + addedQueues).distinct().sorted()

    SkinkFullScreenScaffold(
        title = "Queues",
        onBack = onBack,
        actions = {
            SkinkTouchIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Add queue",
                onClick = { newQueueName = ""; showAddQueue = true }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = SkinkSpacing.xxl)
        ) {
            SkinkSectionHeader("Metered networks")
            Text(
                "Controls how downloads behave on mobile data. Wi-Fi and other unmetered networks are not affected.",
                style = MaterialTheme.typography.bodySmall,
                color = SkinkThemeTokens.semantic.mutedText,
                modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
            )
            SkinkChoiceChips(
                options = listOf(
                    MeteredNetworkPolicy.ALLOW to "Allow",
                    MeteredNetworkPolicy.HOLD_NEW to "Hold new",
                    MeteredNetworkPolicy.PAUSE_ACTIVE to "Pause active"
                ),
                selected = meteredPolicy,
                onSelect = onSetMeteredPolicy,
                modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
            )
            Text(
                when (meteredPolicy) {
                    MeteredNetworkPolicy.ALLOW -> "Downloads continue on mobile data."
                    MeteredNetworkPolicy.HOLD_NEW -> "New downloads wait for an unmetered network."
                    MeteredNetworkPolicy.PAUSE_ACTIVE -> "Active downloads pause on mobile data and resume when the network is unmetered."
                },
                style = MaterialTheme.typography.bodySmall,
                color = SkinkThemeTokens.semantic.mutedText,
                modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
            )

            SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
            SkinkSectionHeader("Speed")
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Alternate speed limit", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (alternateSpeedLimitBps > 0) formatSpeed(alternateSpeedLimitBps.toDouble()) else "Unlimited",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText
                    )
                }
                OutlinedButton(
                    onClick = onOpenSpeedLimit,
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Change") }
            }

            SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
            SkinkSectionHeader("Queues")
            Text(
                "Max active is the number of downloads this queue can run at the same time. 0 means unlimited. Disabled queues keep waiting items.",
                style = MaterialTheme.typography.bodySmall,
                color = SkinkThemeTokens.semantic.mutedText,
                modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
            )
            allQueues.forEach { name ->
                val concurrency = getQueueConcurrency(name)
                val enabled = isQueueEnabled(name)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = SkinkShapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                ) {
                    Column(modifier = Modifier.padding(SkinkSpacing.md)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (enabled) "Enabled" else "Disabled",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                            Switch(checked = enabled, onCheckedChange = { onSetQueueEnabled(name, it) })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = SkinkSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Max active", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    if (concurrency == 0) "Unlimited" else concurrency.toString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                            SkinkNumberStepper(
                                value = concurrency,
                                onValueChange = { onSetQueueConcurrency(name, it.coerceIn(0, 64)) },
                                range = 0..64,
                                valueLabel = if (concurrency == 0) "∞" else concurrency.toString()
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(SkinkSpacing.sm))
            OutlinedButton(
                onClick = { newQueueName = ""; showAddQueue = true },
                modifier = Modifier
                    .padding(horizontal = SkinkSpacing.lg)
                    .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            ) { Text("Add queue") }
        }
    }

    if (showAddQueue) {
        AlertDialog(
            onDismissRequest = { showAddQueue = false },
            title = { Text("Add queue") },
            text = {
                OutlinedTextField(
                    value = newQueueName,
                    onValueChange = { newQueueName = it },
                    label = { Text("Queue name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newQueueName.trim().isNotBlank() && newQueueName.trim() !in allQueues,
                    onClick = {
                        val name = newQueueName.trim()
                        addedQueues = addedQueues + name
                        onSetQueueConcurrency(name, 0)
                        onSetQueueEnabled(name, true)
                        showAddQueue = false
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddQueue = false },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }
}
