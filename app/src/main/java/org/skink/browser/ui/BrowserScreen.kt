package org.skink.browser.ui

import android.content.Intent
import android.os.Environment
import android.print.PrintManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.skink.browser.BuildConfig
import org.skink.browser.browser.BrowserUiState
import org.skink.browser.browser.TabManager
import org.skink.browser.data.BrowserStorage
import org.skink.browser.downloads.DownloadEngine
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadScheduler
import org.skink.browser.downloads.SiteGrabber
import org.skink.browser.downloads.SiteGrabberOptions
import org.skink.browser.extensions.ExtensionManager
import org.skink.browser.extensions.ExtensionUiState
import org.skink.browser.features.DataPortability
import org.skink.browser.features.ReadAloudController
import org.skink.browser.torrent.TorrentEngine
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.ui.components.SkinkDomainText
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.screens.DownloadsScreen
import org.skink.browser.ui.screens.SettingsScreen
import org.skink.browser.ui.theme.SkinkElevation
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import org.skink.browser.update.AppUpdater
import org.skink.browser.update.UpdateCheckResult
import okhttp3.OkHttpClient
import java.io.File

private enum class ActiveSheet { NONE, TABS, BOOKMARKS, HISTORY, READING_LIST, EXTENSIONS, PASSWORDS }
private enum class ActiveFullScreen { NONE, DOWNLOADS, SETTINGS }

private data class SiteGrabUiState(
    val startUrl: String,
    val done: Int = 0,
    val queued: Int = 0,
    val maxPages: Int = 30,
    val navigating: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BrowserScreen(
    uiState: BrowserUiState,
    extState: ExtensionUiState,
    dlRecords: List<DownloadRecord>,
    torrents: List<TorrentItemState>,
    isSpeaking: Boolean,
    activeSession: GeckoSession?,
    tabManager: TabManager,
    extensionManager: ExtensionManager,
    downloadEngine: DownloadEngine,
    downloadScheduler: DownloadScheduler,
    torrentEngine: TorrentEngine,
    readAloud: ReadAloudController,
    appUpdater: AppUpdater,
    storage: BrowserStorage,
    onPickXpiFile: () -> Unit,
    onPickTorrentFile: () -> Unit,
    onVoiceSearch: () -> Unit,
    onRequestPrivateUnlock: (() -> Unit) -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab = remember(uiState.tabs, uiState.activeTabId) {
        uiState.tabs.firstOrNull { it.id == uiState.activeTabId }
    }
    var isEditingAddress by remember(activeTab?.id) { mutableStateOf(false) }
    val urlInputState = remember(activeTab?.id, activeTab?.url) {
        TextFieldState(activeTab?.url?.takeIf { it != "about:blank" }.orEmpty())
    }
    LaunchedEffect(urlInputState) {
        snapshotFlow { urlInputState.text.toString() }.collect { q ->
            tabManager.fetchSearchSuggestions(q)
        }
    }
    var showMenu by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    var activeFullScreen by remember { mutableStateOf(ActiveFullScreen.NONE) }
    var showFindBar by remember { mutableStateOf(false) }
    val findQueryState = rememberTextFieldState()
    LaunchedEffect(findQueryState, showFindBar) {
        if (!showFindBar) return@LaunchedEffect
        snapshotFlow { findQueryState.text.toString() }.collect { q -> tabManager.findInPage(q) }
    }
    var tabSearchQuery by remember { mutableStateOf("") }
    var updateState by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var updateInstalling by remember { mutableStateOf(false) }
    var updateJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var updateProgress by remember { mutableStateOf(0f) }
    var groupDialogTabId by remember { mutableStateOf<String?>(null) }
    var groupInput by remember { mutableStateOf("") }
    var showBackupDialog by remember { mutableStateOf(false) }
    val backupPassphraseState = rememberTextFieldState()
    var pendingBackupText by remember { mutableStateOf<String?>(null) }
    val restorePassphraseState = rememberTextFieldState()
    var domainRulesVersion by remember { mutableStateOf(0) }
    var siteGrab by remember { mutableStateOf<SiteGrabUiState?>(null) }
    var siteGrabJob by remember { mutableStateOf<Job?>(null) }

    val cancelSiteGrab: () -> Unit = {
        val state = siteGrab
        siteGrab = null
        siteGrabJob?.cancel()
        siteGrabJob = null
        tabManager.cancelRenderedGrab()
        if (state != null) {
            tabManager.stop()
            tabManager.loadInActiveTab(state.startUrl)
            tabManager.showToast("Site save canceled. Start page restored.")
        }
    }

    val exportBookmarksLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(DataPortability.exportBookmarksHtml(tabManager.state.value.bookmarks).toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open file")
        }.onSuccess { tabManager.showToast("Bookmarks exported") }
            .onFailure { tabManager.showToast("Bookmark export failed") }
    }
    val exportPasswordsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(DataPortability.exportPasswordsCsv(tabManager.state.value.vault.credentials).toByteArray(Charsets.UTF_8))
            } ?: error("Cannot open file")
        }.onSuccess { tabManager.showToast("Passwords exported") }
            .onFailure { tabManager.showToast("Password export failed") }
    }
    val importBookmarksLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Cannot read file")
            val items = DataPortability.importBookmarksHtml(text)
            tabManager.importBookmarks(items)
            items.size
        }.onSuccess { count -> tabManager.showToast("Imported $count bookmarks") }
            .onFailure { tabManager.showToast("Bookmark import failed") }
    }
    val importPasswordsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Cannot read file")
            val items = DataPortability.importPasswordsCsv(text)
            tabManager.importCredentials(items)
            items.size
        }.onSuccess { count -> tabManager.showToast("Imported $count passwords") }
            .onFailure { tabManager.showToast("Password import failed") }
    }
    val createBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val bundle = DataPortability.encryptBackup(tabManager.exportAllStateJson(), backupPassphraseState.text.toString())
            context.contentResolver.openOutputStream(uri)?.use { out -> out.write(bundle.toByteArray(Charsets.UTF_8)) }
                ?: error("Cannot open file")
        }.onSuccess {
            backupPassphraseState.clearText()
            tabManager.showToast("Encrypted backup saved")
        }.onFailure { tabManager.showToast("Backup failed") }
    }
    val openBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Cannot read file")
        }.onSuccess { pendingBackupText = it }
            .onFailure { tabManager.showToast("Cannot read backup file") }
    }

    val isBookmarked = remember(uiState.bookmarks, activeTab?.url) {
        activeTab != null && uiState.bookmarks.any { it.url == activeTab.url }
    }
    val addressFocusRequester = remember { FocusRequester() }

    LaunchedEffect(isEditingAddress) {
        if (isEditingAddress) {
            try {
                addressFocusRequester.requestFocus()
            } catch (_: Exception) {
                // Focus can fail if the field is not attached yet.
            }
        }
    }
    LaunchedEffect(uiState.focusAddressBar) {
        if (uiState.focusAddressBar) {
            isEditingAddress = true
            tabManager.clearAddressBarFocus()
        }
    }

    if (activeFullScreen == ActiveFullScreen.DOWNLOADS) {
        DownloadsScreen(
            records = dlRecords,
            torrents = torrents,
            isPrivateTab = activeTab?.isPrivate == true,
            askBeforeAddingTorrent = torrentEngine.policy.askBeforeAdding,
            onBack = { activeFullScreen = ActiveFullScreen.NONE },
            onAddDownload = { req -> downloadScheduler.schedule(req) },
            onAddMagnet = { uri, seq ->
                torrentEngine.addMagnet(uri, sequential = seq, isPrivateTab = activeTab?.isPrivate == true)
            },
            onPickTorrentFile = onPickTorrentFile,
            onPauseDownload = { downloadEngine.pause(it) },
            onResumeDownload = { rec -> downloadEngine.enqueue(rec.request.copy(existingId = rec.id)) },
            onCancelDownload = { downloadEngine.cancel(it) },
            onRemoveDownload = { id, deleteFile -> downloadEngine.removeRecord(id, deleteFile) },
            onPauseTorrent = { torrentEngine.pause(it) },
            onResumeTorrent = { torrentEngine.resume(it) },
            onRecheckTorrent = { torrentEngine.recheck(it) },
            onRemoveTorrent = { id, deleteFiles -> torrentEngine.remove(id, deleteFiles) },
            onOpenSourcePage = { url ->
                activeFullScreen = ActiveFullScreen.NONE
                tabManager.newTab(url = url)
            },
            alternateSpeedLimitBps = downloadEngine.alternateSpeedLimitBps,
            onSetAlternateSpeedLimit = { downloadEngine.setAlternateSpeedLimit(it) },
            queueNames = downloadScheduler.queueNames(),
            getQueueConcurrency = { downloadScheduler.getQueueConcurrency(it) },
            isQueueEnabled = { downloadScheduler.isQueueEnabled(it) },
            onSetQueueConcurrency = { name, value -> downloadScheduler.setQueueConcurrency(name, value) },
            onSetQueueEnabled = { name, enabled -> downloadScheduler.setQueueEnabled(name, enabled) }
        )
        return
    }

    if (activeFullScreen == ActiveFullScreen.SETTINGS) {
        SettingsScreen(
            settings = uiState.settings,
            onBack = { activeFullScreen = ActiveFullScreen.NONE },
            onUpdateSettings = { tabManager.updateSettings(it) },
            onClearBrowsingData = { tabManager.clearAllBrowsingData() },
            onCheckUpdates = {
                scope.launch { updateState = appUpdater.checkForUpdate() }
            },
            domainRules = remember(domainRulesVersion) { downloadEngine.domainRules },
            onAddDomainRule = { rule ->
                downloadEngine.addDomainRule(rule)
                domainRulesVersion++
            },
            onRemoveDomainRule = { rule ->
                downloadEngine.removeDomainRule(rule)
                domainRulesVersion++
            }
        )
        updateState?.let { res ->
            UpdateStatusDialog(
                result = res,
                installing = updateInstalling,
                progress = updateProgress,
                onDismiss = { if (!updateInstalling) updateState = null },
                onInstall = { avail ->
                    updateInstalling = true
                    updateProgress = 0f
                    updateJob = scope.launch {
                        val result = appUpdater.downloadVerifyAndInstall(avail) { done, total ->
                            if (total > 0) updateProgress = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        }
                        updateInstalling = false
                        if (result.isSuccess) {
                            updateState = null
                        } else {
                            updateState = UpdateCheckResult.Error(result.exceptionOrNull()?.message ?: "Update download canceled")
                        }
                    }
                },
                onCancelUpdate = {
                    appUpdater.cancelUpdateDownload()
                    updateJob?.cancel()
                    updateInstalling = false
                    updateProgress = 0f
                    updateState = null
                }
            )
        }
        return
    }

    val toolbarBar: @Composable () -> Unit = {
        if (!uiState.isFullscreen) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                val isWide = maxWidth >= 600.dp
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (uiState.settings.bottomToolbar) {
                        if (activeTab?.isLoading == true) {
                            LinearProgressIndicator(
                                progress = { activeTab.progress / 100f },
                                modifier = Modifier.fillMaxWidth().height(SkinkSpacing.progressHeight)
                            )
                        } else {
                            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                        }
                    }

                    if (uiState.suggestions.isNotEmpty() && isEditingAddress) {
                        Column(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)) {
                            uiState.suggestions.forEach { suggestion ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                        .clickable {
                                            urlInputState.setTextAndPlaceCursorAtEnd(suggestion)
                                            isEditingAddress = false
                                            focusManager.clearFocus()
                                            tabManager.loadInput(suggestion)
                                        }
                                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(SkinkSpacing.md))
                                    Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    if (showFindBar) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = SkinkSpacing.md, vertical = SkinkSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                state = findQueryState,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.weight(1f),
                                decorator = { inner ->
                                    if (findQueryState.text.isEmpty()) {
                                        Text("Find in page", color = SkinkThemeTokens.semantic.mutedText)
                                    }
                                    inner()
                                }
                            )
                            Text(
                                "${uiState.findCurrentIndex}/${uiState.findMatchCount}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = SkinkSpacing.sm)
                            )
                            TextButton(onClick = { tabManager.findNext(false) }) { Text("Prev") }
                            TextButton(onClick = { tabManager.findNext(true) }) { Text("Next") }
                            SkinkTouchIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close find",
                                onClick = { showFindBar = false; findQueryState.clearText(); tabManager.clearFind() }
                            )
                        }
                    }

                    if (extState.actions.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.sm, vertical = SkinkSpacing.xxs),
                            horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                        ) {
                            extState.actions.forEach { act ->
                                AssistChip(
                                    onClick = { extensionManager.triggerAction(act) },
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin),
                                    label = {
                                        val badge = act.badgeText?.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
                                        Text("${act.title.take(16)}$badge", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(SkinkSpacing.toolbarHeight)
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    if (dragAmount > 60f) tabManager.switchAdjacentTab(-1)
                                    else if (dragAmount < -60f) tabManager.switchAdjacentTab(1)
                                }
                            }
                            .padding(horizontal = SkinkSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SkinkTouchIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            enabled = activeTab?.canGoBack == true,
                            onClick = { tabManager.goBack() }
                        )
                        if (isWide) {
                            SkinkTouchIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Forward",
                                enabled = activeTab?.canGoForward == true,
                                onClick = { tabManager.goForward() }
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(SkinkSpacing.addressBarHeight)
                                .clickable { isEditingAddress = true },
                            shape = SkinkShapes.extraLarge,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            tonalElevation = SkinkElevation.none
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = SkinkSpacing.md),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val isInsecureHttp = activeTab?.url?.startsWith("http://") == true
                                Icon(
                                    imageVector = when {
                                        activeTab?.isPrivate == true -> Icons.Rounded.VisibilityOff
                                        isInsecureHttp -> Icons.Rounded.WarningAmber
                                        else -> Icons.Rounded.Lock
                                    },
                                    contentDescription = when {
                                        activeTab?.isPrivate == true -> "Private tab"
                                        isInsecureHttp -> "Not secure"
                                        else -> "Secure connection"
                                    },
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isInsecureHttp) SkinkThemeTokens.semantic.warning else SkinkThemeTokens.semantic.secure
                                )
                                Spacer(Modifier.width(SkinkSpacing.sm))
                                if (isEditingAddress) {
                                    BasicTextField(
                                        state = urlInputState,
                                        lineLimits = TextFieldLineLimits.SingleLine,
                                        textStyle = TextStyle(
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontSize = MaterialTheme.typography.bodyMedium.fontSize
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                        onKeyboardAction = KeyboardActionHandler {
                                            isEditingAddress = false
                                            focusManager.clearFocus()
                                            tabManager.loadInput(urlInputState.text.toString())
                                        },
                                        modifier = Modifier.weight(1f).focusRequester(addressFocusRequester),
                                        decorator = { inner ->
                                            if (urlInputState.text.isEmpty()) {
                                                Text(
                                                    "Search or enter address",
                                                    color = SkinkThemeTokens.semantic.mutedText,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                            inner()
                                        }
                                    )
                                    if (urlInputState.text.isEmpty()) {
                                        SkinkTouchIconButton(
                                            icon = Icons.Rounded.Mic,
                                            contentDescription = "Voice search",
                                            onClick = onVoiceSearch
                                        )
                                    } else {
                                        SkinkTouchIconButton(
                                            icon = Icons.Rounded.Close,
                                            contentDescription = "Clear address",
                                            onClick = { urlInputState.clearText(); tabManager.clearSuggestions() }
                                        )
                                    }
                                } else {
                                    SkinkDomainText(
                                        url = activeTab?.url.orEmpty(),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        SkinkTouchIconButton(
                            icon = if (activeTab?.isLoading == true) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = if (activeTab?.isLoading == true) "Stop loading" else "Reload",
                            onClick = { if (activeTab?.isLoading == true) tabManager.stop() else tabManager.reload() }
                        )

                        Box(
                            modifier = Modifier
                                .sizeIn(minWidth = SkinkSpacing.touchTargetMin, minHeight = SkinkSpacing.touchTargetMin)
                                .clickable { activeSheet = ActiveSheet.TABS }
                                .semantics { contentDescription = "Tabs, ${uiState.tabs.size} open" },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(SkinkShapes.extraSmall)
                                    .border(1.5.dp, MaterialTheme.colorScheme.onSurface, SkinkShapes.extraSmall),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = uiState.tabs.size.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Box {
                            SkinkTouchIconButton(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = "More options",
                                onClick = { showMenu = true }
                            )
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("New tab") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, null) },
                                    onClick = { showMenu = false; tabManager.newTab() }
                                )
                                DropdownMenuItem(
                                    text = { Text("New private tab") },
                                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                                    onClick = {
                                        showMenu = false
                                        if (uiState.settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                            onRequestPrivateUnlock { tabManager.newTab(isPrivate = true) }
                                        } else {
                                            tabManager.newTab(isPrivate = true)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Downloads (${dlRecords.size + torrents.size})") },
                                    leadingIcon = { Icon(Icons.Rounded.Download, null) },
                                    onClick = { showMenu = false; activeFullScreen = ActiveFullScreen.DOWNLOADS }
                                )
                                DropdownMenuItem(
                                    text = { Text("Bookmarks") },
                                    leadingIcon = { Icon(Icons.Rounded.Bookmark, null) },
                                    onClick = { showMenu = false; activeSheet = ActiveSheet.BOOKMARKS }
                                )
                                DropdownMenuItem(
                                    text = { Text("History") },
                                    leadingIcon = { Icon(Icons.Rounded.History, null) },
                                    onClick = { showMenu = false; activeSheet = ActiveSheet.HISTORY }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isBookmarked) "Remove bookmark" else "Bookmark page") },
                                    leadingIcon = { Icon(if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null) },
                                    onClick = {
                                        showMenu = false
                                        val wasBookmarked = isBookmarked
                                        tabManager.toggleBookmarkCurrent()
                                        scope.launch {
                                            val res = snackbarHostState.showSnackbar(
                                                message = if (wasBookmarked) "Bookmark removed" else "Bookmarked",
                                                actionLabel = "Undo"
                                            )
                                            if (res == SnackbarResult.ActionPerformed) tabManager.toggleBookmarkCurrent()
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                    onClick = {
                                        showMenu = false
                                        val url = activeTab?.url ?: return@DropdownMenuItem
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, url)
                                        }
                                        context.startActivity(Intent.createChooser(send, "Share link"))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Find in page") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                    onClick = { showMenu = false; showFindBar = !showFindBar }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (activeTab?.desktopMode == true) "Mobile site" else "Desktop site") },
                                    leadingIcon = { Icon(Icons.Rounded.DesktopWindows, null) },
                                    onClick = { showMenu = false; tabManager.toggleDesktopMode() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Save site offline") },
                                    leadingIcon = { Icon(Icons.Rounded.Download, null) },
                                    onClick = {
                                        showMenu = false
                                        val pageUrl = activeTab?.url ?: return@DropdownMenuItem
                                        if (!pageUrl.startsWith("http://") && !pageUrl.startsWith("https://")) return@DropdownMenuItem
                                        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                                        val outDir = File(baseDir, "sites")
                                        val maxPages = 30
                                        siteGrab = SiteGrabUiState(startUrl = pageUrl, maxPages = maxPages)
                                        tabManager.requestRenderedPage(timeoutMs = 20000L) { renderedResult ->
                                            val startRendered = renderedResult.getOrNull()
                                            siteGrabJob = scope.launch {
                                                var navigated = false
                                                val result = SiteGrabber(OkHttpClient(), outDir).grab(
                                                    startUrl = pageUrl,
                                                    options = SiteGrabberOptions(
                                                        depth = 1,
                                                        maxPages = maxPages,
                                                        saveAssets = true,
                                                        jsRendered = true
                                                    ),
                                                    renderedHtml = startRendered?.html,
                                                    prefetchedAssets = startRendered?.assets.orEmpty(),
                                                    onProgress = { done, queued ->
                                                        scope.launch {
                                                            siteGrab = siteGrab?.copy(
                                                                done = done,
                                                                queued = queued,
                                                                navigating = false
                                                            )
                                                        }
                                                    },
                                                    renderedPageProvider = { linkedUrl ->
                                                        if (linkedUrl == pageUrl) {
                                                            null
                                                        } else {
                                                            navigated = true
                                                            scope.launch {
                                                                siteGrab = siteGrab?.copy(navigating = true)
                                                            }
                                                            tabManager.loadAndCaptureRenderedPage(linkedUrl).getOrNull()?.html
                                                        }
                                                    }
                                                )
                                                if (!isActive) return@launch
                                                siteGrabJob = null
                                                siteGrab = null
                                                if (navigated) {
                                                    tabManager.loadInActiveTab(pageUrl)
                                                    tabManager.showToast("Restored original page")
                                                }
                                                result.onSuccess { r ->
                                                    tabManager.showToast(
                                                        "Saved ${r.savedPages.size} page(s) to Downloads/sites (${r.renderedPages} rendered)"
                                                    )
                                                }.onFailure { e ->
                                                    tabManager.showToast("Site save failed: ${e.message ?: "unknown error"}")
                                                }
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Add to reading list") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, null) },
                                    onClick = { showMenu = false; tabManager.addToReadingList() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Reading list") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, null) },
                                    onClick = { showMenu = false; activeSheet = ActiveSheet.READING_LIST }
                                )
                                DropdownMenuItem(
                                    text = { Text("Add to home screen") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                    onClick = { showMenu = false; tabManager.pinCurrentSiteToHomeScreen() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Reader view") },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.MenuBook, null) },
                                    onClick = { showMenu = false; tabManager.openReaderMode() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Translate page") },
                                    leadingIcon = { Icon(Icons.Rounded.Translate, null) },
                                    onClick = { showMenu = false; tabManager.translateCurrentPage() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Save as PDF") },
                                    leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                                    onClick = {
                                        showMenu = false
                                        val pdf = File(context.cacheDir, "page_${System.currentTimeMillis()}.pdf")
                                        tabManager.saveCurrentPageAsPdf(pdf)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Print") },
                                    leadingIcon = { Icon(Icons.Rounded.Print, null) },
                                    onClick = {
                                        showMenu = false
                                        context.getSystemService(PrintManager::class.java)?.let { tabManager.printCurrentPage(it) }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Extensions (${extState.extensions.size})") },
                                    leadingIcon = { Icon(Icons.Rounded.Extension, null) },
                                    onClick = { showMenu = false; extensionManager.refreshExtensions(); activeSheet = ActiveSheet.EXTENSIONS }
                                )
                                DropdownMenuItem(
                                    text = { Text("Passwords") },
                                    leadingIcon = { Icon(Icons.Rounded.Lock, null) },
                                    onClick = { showMenu = false; activeSheet = ActiveSheet.PASSWORDS }
                                )
                                DropdownMenuItem(
                                    text = { Text("Settings") },
                                    leadingIcon = { Icon(Icons.Rounded.Settings, null) },
                                    onClick = { showMenu = false; activeFullScreen = ActiveFullScreen.SETTINGS }
                                )
                            }
                        }
                    }

                    if (!uiState.settings.bottomToolbar) {
                        if (activeTab?.isLoading == true) {
                            LinearProgressIndicator(
                                progress = { activeTab.progress / 100f },
                                modifier = Modifier.fillMaxWidth().height(SkinkSpacing.progressHeight)
                            )
                        } else {
                            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .then(if (uiState.isFullscreen) Modifier else Modifier.systemBarsPadding().imePadding()),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { if (!uiState.settings.bottomToolbar) toolbarBar() },
        bottomBar = { if (uiState.settings.bottomToolbar) toolbarBar() }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            if (activeTab?.url == "about:blank" && uiState.settings.showStartPageShortcuts) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(SkinkSpacing.xl),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Skink", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(SkinkSpacing.lg))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                    ) {
                        uiState.settings.startShortcuts.forEach { shortcut ->
                            AssistChip(
                                onClick = { tabManager.loadInput(shortcut.url) },
                                label = { Text(shortcut.title) },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            )
                        }
                    }
                }
            } else if (activeSession != null) {
                AndroidView(
                    factory = { ctx -> GeckoView(ctx) },
                    update = { view -> if (view.session !== activeSession) view.setSession(activeSession) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    uiState.readerArticle?.let { article ->
        SkinkFullScreenScaffold(
            title = article.title,
            onBack = { readAloud.stop(); tabManager.closeReaderMode() },
            actions = {
                TextButton(
                    onClick = {
                        if (isSpeaking) readAloud.stop()
                        else readAloud.speak(article.paragraphs.joinToString(" "))
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text(if (isSpeaking) "Stop" else "Read aloud") }
            }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .verticalScroll(rememberScrollState())
                    .padding(SkinkSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SkinkSpacing.md)
            ) {
                article.paragraphs.forEach { p ->
                    Text(p, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }

    extState.pendingPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { prompt.onDecision(false) },
            title = { Text(prompt.title) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (prompt.permissions.isEmpty()) {
                        Text("This extension requests no special permissions.")
                    } else {
                        Text("Permissions requested:")
                        Spacer(Modifier.height(SkinkSpacing.xs))
                        prompt.permissions.forEach { perm ->
                            Text("• $perm", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { prompt.onDecision(true) }) { Text("Allow") } },
            dismissButton = { TextButton(onClick = { prompt.onDecision(false) }) { Text("Deny") } }
        )
    }

    extState.activePopupSession?.let { popupSession ->
        AlertDialog(
            onDismissRequest = { extensionManager.closePopup() },
            title = { Text("Extension") },
            text = {
                Box(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                    AndroidView(
                        factory = { ctx -> GeckoView(ctx).apply { setSession(popupSession) } },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            },
            confirmButton = { TextButton(onClick = { extensionManager.closePopup() }) { Text("Close") } }
        )
    }

    uiState.pendingExternalLink?.let { link ->
        AlertDialog(
            onDismissRequest = { tabManager.respondExternalLink(false) },
            title = { Text("Open external app?") },
            text = { Text("This link is not a web page: $link") },
            confirmButton = { TextButton(onClick = { tabManager.respondExternalLink(true) }) { Text("Open") } },
            dismissButton = { TextButton(onClick = { tabManager.respondExternalLink(false) }) { Text("Cancel") } }
        )
    }

    uiState.pendingPermission?.let { prompt ->
        AlertDialog(
            onDismissRequest = { prompt.onDecision(false) },
            title = { Text("Site permission") },
            text = { Text(prompt.title) },
            confirmButton = { TextButton(onClick = { prompt.onDecision(true) }) { Text("Allow") } },
            dismissButton = { TextButton(onClick = { prompt.onDecision(false) }) { Text("Deny") } }
        )
    }

    groupDialogTabId?.let { tabId ->
        AlertDialog(
            onDismissRequest = { groupDialogTabId = null },
            title = { Text("Tab group") },
            text = {
                OutlinedTextField(
                    value = groupInput,
                    onValueChange = { groupInput = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    tabManager.assignTabGroup(tabId, groupInput.trim().ifBlank { null })
                    groupDialogTabId = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (groupInput.isNotBlank()) {
                        TextButton(onClick = {
                            tabManager.assignTabGroup(tabId, null)
                            groupInput = ""
                            groupDialogTabId = null
                        }) { Text("Remove") }
                    }
                    TextButton(onClick = { groupDialogTabId = null }) { Text("Cancel") }
                }
            }
        )
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            title = { Text("Create encrypted backup") },
            text = {
                Column {
                    Text("Choose a passphrase. You need it to restore this backup.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(SkinkSpacing.sm))
                    OutlinedSecureTextField(
                        state = backupPassphraseState,
                        label = { Text("Passphrase") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = backupPassphraseState.text.length >= 8,
                    onClick = {
                        showBackupDialog = false
                        createBackupLauncher.launch("skink_backup.txt")
                    }
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showBackupDialog = false }) { Text("Cancel") } }
        )
    }

    siteGrab?.let { grab ->
        AlertDialog(
            onDismissRequest = { cancelSiteGrab() },
            title = { Text("Save site offline") },
            text = {
                Column {
                    val status = when {
                        grab.navigating -> "Loading linked page in the tab…"
                        grab.done == 0 -> "Capturing start page…"
                        else -> "Saving linked pages…"
                    }
                    Text(status)
                    Spacer(Modifier.height(SkinkSpacing.sm))
                    Text(
                        "Saved ${grab.done} of up to ${grab.maxPages} page(s). ${grab.queued} waiting.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(SkinkSpacing.sm))
                    LinearProgressIndicator(
                        progress = { (grab.done.toFloat() / grab.maxPages).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { cancelSiteGrab() }) { Text("Cancel") } }
        )
    }

    pendingBackupText?.let { backupText ->
        AlertDialog(
            onDismissRequest = { pendingBackupText = null; restorePassphraseState.clearText() },
            title = { Text("Restore encrypted backup") },
            text = {
                Column {
                    Text("Enter the backup passphrase.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(SkinkSpacing.sm))
                    OutlinedSecureTextField(
                        state = restorePassphraseState,
                        label = { Text("Passphrase") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = restorePassphraseState.text.isNotBlank(),
                    onClick = {
                        val ok = runCatching {
                            val plain = DataPortability.decryptBackup(backupText, restorePassphraseState.text.toString())
                            tabManager.importAllStateJson(plain)
                        }.getOrDefault(false)
                        pendingBackupText = null
                        restorePassphraseState.clearText()
                        tabManager.showToast(if (ok) "Backup restored" else "Restore failed: wrong passphrase or damaged file")
                    }
                ) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pendingBackupText = null; restorePassphraseState.clearText() }) { Text("Cancel") } }
        )
    }

    if (activeSheet != ActiveSheet.NONE) {
        ModalBottomSheet(onDismissRequest = { activeSheet = ActiveSheet.NONE }) {
            when (activeSheet) {
                ActiveSheet.TABS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Tabs (${uiState.tabs.size})", style = MaterialTheme.typography.titleMedium)
                        Row {
                            if (uiState.recentlyClosed.isNotEmpty()) {
                                TextButton(onClick = { tabManager.reopenLastClosedTab(); activeSheet = ActiveSheet.NONE }) {
                                    Text("Reopen")
                                }
                            }
                            TextButton(onClick = {
                                activeSheet = ActiveSheet.NONE
                                if (uiState.settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                    onRequestPrivateUnlock { tabManager.newTab(isPrivate = true) }
                                } else {
                                    tabManager.newTab(isPrivate = true)
                                }
                            }) {
                                Text("Private")
                            }
                            TextButton(onClick = { tabManager.newTab(); activeSheet = ActiveSheet.NONE }) {
                                Text("New tab")
                            }
                        }
                    }
                    OutlinedTextField(
                        value = tabSearchQuery,
                        onValueChange = { tabSearchQuery = it },
                        placeholder = { Text("Search tabs") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    val filteredTabs = uiState.tabs.filter {
                        tabSearchQuery.isBlank() ||
                            it.title.contains(tabSearchQuery, ignoreCase = true) ||
                            it.url.contains(tabSearchQuery, ignoreCase = true)
                    }
                    LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = SkinkSpacing.xl)) {
                        items(filteredTabs, key = { it.id }) { tab ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                    .clickable {
                                        activeSheet = ActiveSheet.NONE
                                        if (tab.isPrivate && uiState.settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                            onRequestPrivateUnlock { tabManager.selectTab(tab.id) }
                                        } else {
                                            tabManager.selectTab(tab.id)
                                        }
                                    }
                                    .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (tab.isPrivate) {
                                    Icon(Icons.Rounded.VisibilityOff, "Private tab", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(SkinkSpacing.sm))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val grp = tab.groupName?.let { "$it · " }.orEmpty()
                                    Text("$grp${tab.title}", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(tab.url, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                SkinkTouchIconButton(
                                    icon = Icons.AutoMirrored.Rounded.Label,
                                    contentDescription = "Set group for ${tab.title}",
                                    onClick = {
                                        groupDialogTabId = tab.id
                                        groupInput = tab.groupName.orEmpty()
                                    }
                                )
                                SkinkTouchIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "Close ${tab.title}",
                                    onClick = {
                                        tabManager.closeTab(tab.id)
                                        scope.launch {
                                            val res = snackbarHostState.showSnackbar("Tab closed", actionLabel = "Undo")
                                            if (res == SnackbarResult.ActionPerformed) tabManager.reopenLastClosedTab()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                ActiveSheet.BOOKMARKS -> {
                    Text("Bookmarks", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(SkinkSpacing.lg))
                    HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    if (uiState.bookmarks.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                            SkinkStateView(
                                kind = UiStateKind.EMPTY,
                                title = "No bookmarks yet",
                                message = "Pages you bookmark will appear here."
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = SkinkSpacing.xl)) {
                            items(uiState.bookmarks, key = { it.url }) { b ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                        .clickable { tabManager.loadInput(b.url); activeSheet = ActiveSheet.NONE }
                                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(b.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(b.url, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    SkinkTouchIconButton(
                                        icon = Icons.Rounded.Close,
                                        contentDescription = "Remove ${b.title}",
                                        onClick = { tabManager.removeBookmark(b.url) }
                                    )
                                }
                            }
                        }
                    }
                }

                ActiveSheet.HISTORY -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("History", style = MaterialTheme.typography.titleMedium)
                        if (uiState.history.isNotEmpty()) {
                            TextButton(onClick = { tabManager.clearHistory() }) { Text("Clear") }
                        }
                    }
                    HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    if (uiState.history.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                            SkinkStateView(
                                kind = UiStateKind.EMPTY,
                                title = "No history yet",
                                message = "Sites you visit in normal tabs appear here."
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = SkinkSpacing.xl)) {
                            items(uiState.history, key = { "${it.url}_${it.visitedAtMs}" }) { h ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                        .clickable { tabManager.loadInput(h.url); activeSheet = ActiveSheet.NONE }
                                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                                ) {
                                    Text(h.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(h.url, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                ActiveSheet.READING_LIST -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reading list", style = MaterialTheme.typography.titleMedium)
                        Row {
                            TextButton(onClick = {
                                tabManager.addToReadingList(saveOffline = true)
                                activeSheet = ActiveSheet.NONE
                            }) { Text("Save offline") }
                            TextButton(onClick = {
                                tabManager.addToReadingList()
                                activeSheet = ActiveSheet.NONE
                            }) { Text("Add page") }
                        }
                    }
                    HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    if (uiState.readingList.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                            SkinkStateView(
                                kind = UiStateKind.EMPTY,
                                title = "No saved pages yet",
                                message = "Add the current page to read it later or save it offline."
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = SkinkSpacing.xl)) {
                            items(uiState.readingList, key = { it.url }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                        .clickable { tabManager.loadInput(item.url); activeSheet = ActiveSheet.NONE }
                                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            if (item.offlineFileName != null) "Saved offline · ${item.url}" else item.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SkinkThemeTokens.semantic.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    SkinkTouchIconButton(
                                        icon = Icons.Rounded.Close,
                                        contentDescription = "Remove ${item.title}",
                                        onClick = { tabManager.removeFromReadingList(item.url) }
                                    )
                                }
                            }
                        }
                    }
                }

                ActiveSheet.EXTENSIONS -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Extensions", style = MaterialTheme.typography.titleMedium)
                        Row {
                            TextButton(onClick = onPickXpiFile) { Text("Install .xpi") }
                            TextButton(onClick = { extensionManager.checkForExtensionUpdates() }) { Text("Update") }
                        }
                    }
                    HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    if (extState.extensions.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                            SkinkStateView(
                                kind = UiStateKind.EMPTY,
                                title = "No extensions installed",
                                message = "Install add-ons from addons.mozilla.org or a local .xpi file.",
                                primaryActionLabel = "Install .xpi",
                                onPrimaryAction = onPickXpiFile
                            )
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = SkinkSpacing.xl)) {
                            items(extState.extensions, key = { it.id }) { ext ->
                                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${ext.name} ${ext.version}", style = MaterialTheme.typography.titleSmall)
                                            Text(ext.id, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText)
                                        }
                                        Switch(checked = ext.enabled, onCheckedChange = { extensionManager.setEnabled(ext, it) })
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                                        TextButton(onClick = { extensionManager.setAllowedInPrivate(ext, !ext.allowedInPrivate) }) {
                                            Text(if (ext.allowedInPrivate) "Private: on" else "Private: off")
                                        }
                                        if (!ext.optionsPageUrl.isNullOrBlank()) {
                                            TextButton(onClick = { extensionManager.openOptions(ext); activeSheet = ActiveSheet.NONE }) {
                                                Text("Options")
                                            }
                                        }
                                        TextButton(onClick = { extensionManager.remove(ext) }) { Text("Remove") }
                                    }
                                }
                                HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                            }
                        }
                    }
                }

                ActiveSheet.PASSWORDS -> {
                    Column(modifier = Modifier.fillMaxWidth().padding(SkinkSpacing.lg).verticalScroll(rememberScrollState())) {
                        Text("Passwords, autofill and data", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(SkinkSpacing.xs))
                        Text(
                            "Passkeys are not working until Google approves ${BuildConfig.APPLICATION_ID} for privileged browser access.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkinkThemeTokens.semantic.mutedText
                        )
                        Spacer(Modifier.height(SkinkSpacing.md))
                        if (uiState.vault.credentials.isEmpty()) {
                            Text("No saved passwords yet.", style = MaterialTheme.typography.bodyMedium)
                        } else {
                            uiState.vault.credentials.forEach { c ->
                                Text("${c.origin} · ${c.username}", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Spacer(Modifier.height(SkinkSpacing.md))
                        Text("Bookmarks and passwords", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(SkinkSpacing.xs))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                            OutlinedButton(
                                onClick = { exportBookmarksLauncher.launch("skink_bookmarks.html") },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Export bookmarks") }
                            OutlinedButton(
                                onClick = { importBookmarksLauncher.launch(arrayOf("text/html", "text/plain", "*/*")) },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Import bookmarks") }
                            OutlinedButton(
                                onClick = { exportPasswordsLauncher.launch("skink_passwords.csv") },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Export passwords") }
                            OutlinedButton(
                                onClick = { importPasswordsLauncher.launch(arrayOf("text/csv", "text/plain", "*/*")) },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Import passwords") }
                        }
                        Spacer(Modifier.height(SkinkSpacing.md))
                        Text("Encrypted local backup", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(SkinkSpacing.xs))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                            OutlinedButton(
                                onClick = { showBackupDialog = true },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Create backup") }
                            OutlinedButton(
                                onClick = { openBackupLauncher.launch(arrayOf("text/plain", "*/*")) },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Restore backup") }
                        }
                        Spacer(Modifier.height(SkinkSpacing.xl))
                    }
                }

                ActiveSheet.NONE -> Unit
            }
        }
    }
}

@Composable
private fun UpdateStatusDialog(
    result: UpdateCheckResult,
    installing: Boolean,
    progress: Float = 0f,
    onDismiss: () -> Unit,
    onInstall: (UpdateCheckResult.Available) -> Unit,
    onCancelUpdate: () -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Skink update") },
        text = {
            Column {
                when (result) {
                    is UpdateCheckResult.Available -> Text("Version ${result.version} (${result.apkAsset.name}) is ready to verify and install.")
                    UpdateCheckResult.UpToDate -> Text("Skink ${BuildConfig.VERSION_NAME} is up to date.")
                    is UpdateCheckResult.Error -> Text("Could not check for updates: ${result.message}")
                }
                if (installing && result is UpdateCheckResult.Available) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("${(progress * 100).toInt()}% downloaded", style = MaterialTheme.typography.labelSmall)
                }
            }
        },
        confirmButton = {
            if (result is UpdateCheckResult.Available) {
                TextButton(enabled = !installing, onClick = { onInstall(result) }) {
                    Text(if (installing) "Downloading…" else "Install")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = {
            if (result is UpdateCheckResult.Available) {
                if (installing) {
                    TextButton(onClick = onCancelUpdate) { Text("Cancel") }
                } else {
                    TextButton(onClick = onDismiss) { Text("Later") }
                }
            }
        }
    )
}
