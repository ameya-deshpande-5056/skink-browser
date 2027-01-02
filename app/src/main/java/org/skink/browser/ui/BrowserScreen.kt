package org.skink.browser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.print.PrintManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.skink.browser.BuildConfig
import org.skink.browser.browser.BrowserUiState
import org.skink.browser.browser.PageContextElement
import org.skink.browser.browser.TabManager
import org.skink.browser.browser.TabUiState
import org.skink.browser.data.BrowserStorage
import org.skink.browser.data.SavedTab
import org.skink.browser.data.TabGroupColor
import org.skink.browser.data.ToolbarShortcut
import org.skink.browser.data.downloadDohUrl
import org.skink.browser.downloads.DownloadEngine
import org.skink.browser.downloads.DownloadHttpClients
import org.skink.browser.downloads.DownloadFolderAccess
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadScheduler
import org.skink.browser.downloads.MeteredNetworkPolicy
import org.skink.browser.downloads.SiteGrabber
import org.skink.browser.downloads.SiteGrabberOptions
import org.skink.browser.extensions.ExtensionManager
import org.skink.browser.extensions.ExtensionUiState
import org.skink.browser.features.DataPortability
import org.skink.browser.features.ReadAloudController
import org.skink.browser.torrent.TorrentEngine
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.torrent.TorrentPolicySettings
import org.skink.browser.ui.adaptive.SkinkDestination
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import org.skink.browser.ui.adaptive.InternalPages
import org.skink.browser.ui.adaptive.rememberSkinkWindowInfo
import org.skink.browser.ui.components.SkinkDomainText
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.components.SkinkKeyValueRow
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.screens.AddressSuggestionPanel
import org.skink.browser.ui.screens.BookmarksScreen
import org.skink.browser.ui.screens.BrowserMenuContent
import org.skink.browser.ui.screens.DesktopOverflowMenuContent
import org.skink.browser.ui.screens.DesktopOverflowMenuPopup
import org.skink.browser.ui.screens.BrowserTabStrip
import org.skink.browser.ui.screens.DownloadsScreen
import org.skink.browser.ui.screens.ExtensionInstallDialog
import org.skink.browser.ui.screens.ExtensionPopupDialog
import org.skink.browser.ui.screens.ExtensionsScreen
import org.skink.browser.ui.screens.FilesScreen
import org.skink.browser.ui.screens.FindInPageBar
import org.skink.browser.ui.screens.HistoryScreen
import org.skink.browser.ui.screens.NewTabPage
import org.skink.browser.ui.screens.PageContextMenuContent
import org.skink.browser.ui.screens.PageInfoContent
import org.skink.browser.ui.screens.ReaderModeOverlay
import org.skink.browser.ui.screens.ReadingListOverlay
import org.skink.browser.ui.screens.SettingsScreen
import org.skink.browser.ui.screens.TabSwitcherScreen
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.isDesktopTabletLayout
import org.skink.browser.ui.theme.isPhoneLandscape
import org.skink.browser.ui.theme.SkinkElevation
import org.skink.browser.ui.theme.SkinkGroupColors
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import org.skink.browser.update.AppUpdater
import org.skink.browser.update.UpdateCheckResult
import java.io.File

private data class SiteGrabUiState(
    val startUrl: String,
    val done: Int = 0,
    val queued: Int = 0,
    val maxPages: Int = 30,
    val navigating: Boolean = false
)

private fun readClipboardUrl(context: Context): String? = runCatching {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return@runCatching null
    val clip = cm.primaryClip ?: return@runCatching null
    if (clip.itemCount == 0) return@runCatching null
    val text = clip.getItemAt(0).coerceToText(context)?.toString()?.trim().orEmpty()
    if (text.startsWith("http://") || text.startsWith("https://")) text else null
}.getOrNull()

private fun copyPlainText(context: Context, label: String, text: String) {
    runCatching {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

private fun sharePlainText(context: Context, text: String, title: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, title))
    }
}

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
    onRequestPrivateUnlock: (() -> Unit) -> Unit,
    onRequestDownload: (DownloadRequest) -> Unit = { downloadScheduler.schedule(it) },
    downloadLocation: DownloadFolderAccess.LocationInfo? = null,
    onChangeDownloadFolder: (() -> Unit)? = null,
    onUseAppDownloadFolder: (() -> Unit)? = null,
    pendingMagnetRequest: org.skink.browser.ui.screens.PendingMagnetRequest? = null,
    onUpdatePendingMagnet: (org.skink.browser.ui.screens.PendingMagnetRequest?) -> Unit = {}
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val windowInfo = rememberSkinkWindowInfo()
    val settings = uiState.settings
    val resolvedDownloadLocation = downloadLocation ?: DownloadFolderAccess.locationInfo(
        context = context,
        treeUri = settings.downloadTreeUri,
        savedLabel = settings.downloadFolderLabel,
        fallbackPath = downloadEngine.downloadDirectory()
    )

    val activeTab = remember(uiState.tabs, uiState.activeTabId) {
        uiState.tabs.firstOrNull { it.id == uiState.activeTabId }
    }
    val activeIsPrivate = activeTab?.isPrivate == true

    var destination by remember { mutableStateOf(SkinkDestination.BROWSER) }
    var isDesktopTabletShell by remember { mutableStateOf(false) }
    var omniboxLeftPx by remember { mutableFloatStateOf(0f) }
    var omniboxBottomPx by remember { mutableFloatStateOf(0f) }
    var omniboxWidthPx by remember { mutableStateOf(0) }
    val extAnchorBounds = remember { androidx.compose.runtime.mutableStateMapOf<String, Triple<Float, Float, Float>>() }
    var lastTriggeredExtId by remember { mutableStateOf<String?>(null) }
    var toolbarBottomInWindow by remember { mutableStateOf(0) }
    val closeDestination: () -> Unit = {
        destination = SkinkDestination.BROWSER
    }
    val openInBrowser: () -> Unit = {
        destination = SkinkDestination.BROWSER
    }
    var showTabSwitcher by remember { mutableStateOf(false) }
    val activeGeckoViewRef = remember { arrayOfNulls<GeckoView>(1) }
    val captureActiveTabPreview: () -> Unit = {
        val view = activeGeckoViewRef[0]
        val tabId = uiState.activeTabId
        if (view != null && view.session != null && tabId != null) {
            runCatching {
                view.capturePixels().accept({ bitmap ->
                    if (bitmap != null) tabManager.setTabPreview(tabId, bitmap)
                }, { _ -> })
            }
        }
    }
    LaunchedEffect(showTabSwitcher) {
        if (!showTabSwitcher) tabManager.clearTabPreviews()
    }
    LaunchedEffect(activeTab?.id, activeTab?.isLoading, activeTab?.progress) {
        val tab = activeTab
        if (tab != null && !tab.isLoading && tab.progress >= 100 && tab.url != "about:blank") {
            captureActiveTabPreview()
        }
    }
    LaunchedEffect(activeSession) {
        extensionManager.setActiveTab(activeSession)
    }
    var showMenu by remember { mutableStateOf(false) }
    var showPageInfo by remember { mutableStateOf(false) }
    var showReadingList by remember { mutableStateOf(false) }
    var showPasswords by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    val findQueryState = rememberTextFieldState()
    var isEditingAddress by remember { mutableStateOf(false) }
    LaunchedEffect(pendingMagnetRequest) {
        if (pendingMagnetRequest != null) {
            destination = SkinkDestination.DOWNLOADS
            showTabSwitcher = false
            isEditingAddress = false
            showMenu = false
        }
    }
    var clipboardUrl by remember { mutableStateOf<String?>(null) }
    val urlInputState = remember(activeTab?.id) { TextFieldState("") }
    val addressFocusRequester = remember { FocusRequester() }

    var updateState by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var updateInstalling by remember { mutableStateOf(false) }
    var updateJob by remember { mutableStateOf<Job?>(null) }
    var updateProgress by remember { mutableStateOf(0f) }

    var groupDialogTabId by remember { mutableStateOf<String?>(null) }
    var groupInput by remember { mutableStateOf("") }
    var groupColor by remember { mutableStateOf<TabGroupColor?>(null) }
    var inspectLinkElement by remember { mutableStateOf<PageContextElement?>(null) }
    var toolbarSwipeAccum by remember { mutableStateOf(0f) }
    var toolbarSwipeTriggered by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    val backupPassphraseState = rememberTextFieldState()
    var pendingBackupText by remember { mutableStateOf<String?>(null) }
    val restorePassphraseState = rememberTextFieldState()
    var domainRulesVersion by remember { mutableStateOf(0) }
    var siteGrab by remember { mutableStateOf<SiteGrabUiState?>(null) }
    var siteGrabJob by remember { mutableStateOf<Job?>(null) }
    var meteredPolicy by remember { mutableStateOf(downloadScheduler.meteredPolicy) }

    val isBookmarked = remember(uiState.bookmarks, activeTab?.url) {
        activeTab != null && uiState.bookmarks.any { it.url == activeTab.url }
    }

    LaunchedEffect(
        settings.askBeforeAddingTorrent,
        settings.torrentUploadOnlyOnUnmetered,
        settings.torrentStopSeedingRatio,
        settings.torrentMaxConnections,
        settings.torrentMoveCompletedToDir
    ) {
        torrentEngine.updatePolicy(
            TorrentPolicySettings(
                askBeforeAdding = settings.askBeforeAddingTorrent,
                uploadOnlyOnUnmetered = settings.torrentUploadOnlyOnUnmetered,
                stopSeedingAtRatio = settings.torrentStopSeedingRatio,
                maxConnections = settings.torrentMaxConnections,
                cacheSizeBlocks = torrentEngine.policy.cacheSizeBlocks,
                moveCompletedToDir = settings.torrentMoveCompletedToDir
            )
        )
    }

    LaunchedEffect(findQueryState, showFindBar) {
        if (!showFindBar) return@LaunchedEffect
        snapshotFlow { findQueryState.text.toString() }.collect { q -> tabManager.findInPage(q) }
    }

    LaunchedEffect(urlInputState, isEditingAddress) {
        if (!isEditingAddress) return@LaunchedEffect
        snapshotFlow { urlInputState.text.toString() }.collect { q -> tabManager.fetchSearchSuggestions(q) }
    }

    LaunchedEffect(isEditingAddress, activeTab?.id) {
        if (isEditingAddress) {
            urlInputState.setTextAndPlaceCursorAtEnd(activeTab?.url?.takeIf { it != "about:blank" }.orEmpty())
        } else {
            tabManager.clearSuggestions()
        }
    }

    LaunchedEffect(isEditingAddress) {
        if (isEditingAddress) {
            runCatching { addressFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(uiState.focusAddressBar) {
        if (uiState.focusAddressBar) {
            clipboardUrl = readClipboardUrl(context)
            isEditingAddress = true
            openInBrowser()
            tabManager.clearAddressBarFocus()
        }
    }

    val openEditor: () -> Unit = {
        clipboardUrl = readClipboardUrl(context)
        if (destination != SkinkDestination.BROWSER) {
            urlInputState.setTextAndPlaceCursorAtEnd(InternalPages.urlFor(destination))
        }
        isEditingAddress = true
    }
    val closeEditor: () -> Unit = {
        isEditingAddress = false
        focusManager.clearFocus()
    }
    val submitAddress: (String) -> Unit = { raw ->
        val input = raw.trim()
        if (input.isNotBlank()) {
            isEditingAddress = false
            focusManager.clearFocus()
            val internalDest = InternalPages.parseDestination(input)
            when {
                internalDest != null && internalDest != SkinkDestination.BROWSER -> {
                    showTabSwitcher = false
                    destination = internalDest
                }
                internalDest == SkinkDestination.BROWSER -> {
                    showTabSwitcher = false
                    destination = SkinkDestination.BROWSER
                    tabManager.loadInActiveTab("about:blank")
                }
                else -> tabManager.loadInput(input)
            }
            tabManager.clearSuggestions()
        }
    }

    val openPrivateNewTab: (String?) -> Unit = { url ->
        val action = {
            if (url.isNullOrBlank()) tabManager.newTab(isPrivate = true) else tabManager.newTab(url = url, isPrivate = true)
            openInBrowser()
        }
        if (settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
            onRequestPrivateUnlock { action() }
        } else {
            action()
        }
    }

    val openNormalNewTab: (String?) -> Unit = { url ->
        if (url.isNullOrBlank()) tabManager.newTab() else tabManager.newTab(url = url)
        openInBrowser()
    }

    val reopenClosed: (SavedTab) -> Unit = { saved ->
        val action = {
            tabManager.reopenClosedTab(saved)
            openInBrowser()
        }
        if (saved.isPrivate && settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
            onRequestPrivateUnlock { action() }
        } else {
            action()
        }
    }

    val shareCurrentPage: () -> Unit = {
        activeTab?.url?.takeIf { it.isNotBlank() && it != "about:blank" }?.let {
            sharePlainText(context, it, "Share link")
        }
    }

    val toggleBookmarkWithUndo: () -> Unit = {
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

    val handleKeyboardShortcut: (androidx.compose.ui.input.key.KeyEvent) -> Boolean = { event ->
        val action = resolveBrowserKeyboardShortcut(
            event = event,
            isCtrlOrMeta = event.isCtrlPressed || event.nativeKeyEvent.isMetaPressed,
            sidePanelOpen = false,
            browserDestination = destination == SkinkDestination.BROWSER,
            tabSwitcherOpen = showTabSwitcher,
            loading = activeTab?.isLoading == true,
            menuOpen = showMenu,
            editingAddress = isEditingAddress,
            contextMenuOpen = uiState.contextMenu != null
        )
        when (action) {
            BrowserKeyboardAction.OPEN_ADDRESS_EDITOR -> { openEditor(); true }
            BrowserKeyboardAction.NEW_TAB -> { tabManager.newTab(); openInBrowser(); true }
            BrowserKeyboardAction.NEW_PRIVATE_TAB -> { openPrivateNewTab(null); openInBrowser(); true }
            BrowserKeyboardAction.CLOSE_TAB -> {
                if (destination != SkinkDestination.BROWSER) destination = SkinkDestination.BROWSER
                else activeTab?.let { tabManager.closeTab(it.id) }
                true
            }
            BrowserKeyboardAction.REOPEN_CLOSED_TAB -> {
                uiState.recentlyClosed.firstOrNull()?.let { reopenClosed(it) }
                openInBrowser()
                true
            }
            BrowserKeyboardAction.NEXT_TAB -> { tabManager.switchAdjacentTab(1); true }
            BrowserKeyboardAction.PREVIOUS_TAB -> { tabManager.switchAdjacentTab(-1); true }
            BrowserKeyboardAction.RELOAD -> { tabManager.reload(); true }
            BrowserKeyboardAction.FIND_IN_PAGE -> { showFindBar = true; true }
            BrowserKeyboardAction.BOOKMARK_PAGE -> { toggleBookmarkWithUndo(); true }
            BrowserKeyboardAction.OPEN_DOWNLOADS -> {
                destination = SkinkDestination.DOWNLOADS
                true
            }
            BrowserKeyboardAction.OPEN_HISTORY -> {
                destination = SkinkDestination.HISTORY
                true
            }
            BrowserKeyboardAction.OPEN_SETTINGS -> {
                destination = SkinkDestination.SETTINGS
                true
            }
            BrowserKeyboardAction.CLOSE_SIDE_PANEL -> { destination = SkinkDestination.BROWSER; true }
            BrowserKeyboardAction.GO_TO_BROWSER -> { destination = SkinkDestination.BROWSER; true }
            BrowserKeyboardAction.CLOSE_TAB_SWITCHER -> { showTabSwitcher = false; true }
            BrowserKeyboardAction.STOP_LOADING -> { tabManager.stop(); true }
            BrowserKeyboardAction.CLOSE_MENU -> { showMenu = false; true }
            BrowserKeyboardAction.CLOSE_ADDRESS_EDITOR -> { closeEditor(); true }
            BrowserKeyboardAction.CLEAR_CONTEXT_MENU -> { tabManager.clearContextMenu(); true }
            null -> false
        }
    }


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

    val startSiteGrab: () -> Unit = {
        val pageUrl = activeTab?.url.orEmpty()
        if (pageUrl.startsWith("http://") || pageUrl.startsWith("https://")) {
            val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val outDir = File(baseDir, "sites")
            val maxPages = 30
            siteGrab = SiteGrabUiState(startUrl = pageUrl, maxPages = maxPages)
            tabManager.requestRenderedPage(timeoutMs = 20000L) { renderedResult ->
                val startRendered = renderedResult.getOrNull()
                siteGrabJob = scope.launch {
                    var navigated = false
                    val grabClient = DownloadHttpClients.build(
                        proxyUrl = settings.proxyUrl,
                        dohUrl = settings.downloadDohUrl(),
                        allowPrivateNetworkRedirects = false
                    )
                    val result = try {
                        SiteGrabber(grabClient, outDir).grab(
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
                                siteGrab = siteGrab?.copy(done = done, queued = queued, navigating = false)
                            }
                        },
                        renderedPageProvider = { linkedUrl ->
                            if (linkedUrl == pageUrl) {
                                null
                            } else {
                                navigated = true
                                scope.launch { siteGrab = siteGrab?.copy(navigating = true) }
                                tabManager.loadAndCaptureRenderedPage(linkedUrl).getOrNull()?.html
                            }
                        }
                    )
                    } finally {
                        DownloadHttpClients.shutdown(grabClient)
                    }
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

    val anyOverlayOpen = isEditingAddress || showTabSwitcher || showMenu || showPageInfo ||
        uiState.contextMenu != null || showReadingList || showPasswords || showFindBar ||
        destination != SkinkDestination.BROWSER || uiState.readerArticle != null
    BackHandler(enabled = anyOverlayOpen) {
        when {
            isEditingAddress -> closeEditor()
            showMenu -> showMenu = false
            showPageInfo -> showPageInfo = false
            uiState.contextMenu != null -> tabManager.clearContextMenu()
            showReadingList -> showReadingList = false
            showPasswords -> showPasswords = false
            showFindBar -> {
                showFindBar = false
                findQueryState.clearText()
                tabManager.clearFind()
            }
            uiState.readerArticle != null -> {
                readAloud.stop()
                tabManager.closeReaderMode()
            }
            showTabSwitcher -> showTabSwitcher = false
            destination != SkinkDestination.BROWSER -> openInBrowser()
        }
    }

    val showBackForDestination = !isDesktopTabletShell

    val destinationPane: @Composable (SkinkDestination, () -> Unit) -> Unit = { target, onClose ->
        when (target) {
            SkinkDestination.DOWNLOADS -> DownloadsScreen(
                records = dlRecords,
                torrents = torrents,
                isPrivateTab = activeIsPrivate,
                askBeforeAddingTorrent = settings.askBeforeAddingTorrent,
                onBack = onClose,
                onAddDownload = onRequestDownload,
                onAddMagnet = { uri, seq, streaming ->
                    torrentEngine.addMagnet(uri, sequential = seq, streaming = streaming, isPrivateTab = activeIsPrivate)
                },
                onRequestMagnetSheet = { uri ->
                    onUpdatePendingMagnet(
                        org.skink.browser.ui.screens.PendingMagnetRequest(
                            magnetUri = uri,
                            isPrivateTab = activeIsPrivate
                        )
                    )
                },
                forceTorrentsFilter = pendingMagnetRequest != null,
                onPickTorrentFile = onPickTorrentFile,
                onPauseDownload = { downloadEngine.pause(it) },
                onResumeDownload = { rec -> downloadEngine.enqueue(rec.request.copy(existingId = rec.id)) },
                onCancelDownload = { downloadEngine.cancel(it) },
                onRemoveDownload = { id, deleteFile -> downloadEngine.removeRecord(id, deleteFile) },
                onPauseTorrent = { torrentEngine.pause(it) },
                onResumeTorrent = { torrentEngine.resume(it) },
                onRecheckTorrent = { torrentEngine.recheck(it) },
                onReannounceTorrent = { torrentEngine.reannounce(it) },
                onSetTorrentSpeedLimits = { id, down, up ->
                    torrentEngine.setSpeedLimits(
                        id,
                        down.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        up.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    )
                },
                onSetTorrentFilePriority = { id, index, priority ->
                    torrentEngine.setFilePriority(id, index, priority)
                },
                onSetTorrentStreaming = { id, enabled ->
                    torrentEngine.setStreaming(id, enabled)
                },
                onRemoveTorrent = { id, deleteFiles -> torrentEngine.remove(id, deleteFiles) },
                onOpenSourcePage = { url ->
                    openInBrowser()
                    tabManager.newTab(url = url)
                },
                onReplaceExpiredUrl = { id, newUrl ->
                    downloadEngine.replaceExpiredUrlAndResume(id, newUrl)
                },
                alternateSpeedLimitBps = downloadEngine.alternateSpeedLimitBps,
                onSetAlternateSpeedLimit = { downloadEngine.setAlternateSpeedLimit(it) },
                queueNames = downloadScheduler.queueNames(),
                getQueueConcurrency = { downloadScheduler.getQueueConcurrency(it) },
                isQueueEnabled = { downloadScheduler.isQueueEnabled(it) },
                onSetQueueConcurrency = { name, value -> downloadScheduler.setQueueConcurrency(name, value) },
                onSetQueueEnabled = { name, enabled -> downloadScheduler.setQueueEnabled(name, enabled) },
                showBack = showBackForDestination,
                embedded = isDesktopTabletShell,
                onUpdateDownload = { rec, req -> downloadEngine.enqueue(req.copy(existingId = rec.id)) },
                onRenameDownload = { id, name -> downloadEngine.renameRecord(id, name) },
                downloadLocation = resolvedDownloadLocation,
                onChangeDownloadFolder = onChangeDownloadFolder,
                onUseAppDownloadFolder = onUseAppDownloadFolder,
                meteredPolicy = meteredPolicy,
                onSetMeteredPolicy = { policy ->
                    meteredPolicy = policy
                    downloadScheduler.setMeteredPolicy(policy)
                },
                torrentPolicy = TorrentPolicySettings(
                    askBeforeAdding = settings.askBeforeAddingTorrent,
                    uploadOnlyOnUnmetered = settings.torrentUploadOnlyOnUnmetered,
                    stopSeedingAtRatio = settings.torrentStopSeedingRatio,
                    maxConnections = settings.torrentMaxConnections,
                    cacheSizeBlocks = torrentEngine.policy.cacheSizeBlocks,
                    moveCompletedToDir = settings.torrentMoveCompletedToDir
                ),
                onUpdateTorrentPolicy = { policy ->
                    tabManager.updateSettings {
                        it.copy(
                            askBeforeAddingTorrent = policy.askBeforeAdding,
                            torrentUploadOnlyOnUnmetered = policy.uploadOnlyOnUnmetered,
                            torrentStopSeedingRatio = policy.stopSeedingAtRatio,
                            torrentMaxConnections = policy.maxConnections,
                            torrentMoveCompletedToDir = policy.moveCompletedToDir
                        )
                    }
                },
                downloadDirPath = downloadEngine.downloadDirectory(),
                onMoveTorrent = { id, targetDir -> torrentEngine.moveTorrent(id, targetDir) }
            )

            SkinkDestination.BOOKMARKS -> BookmarksScreen(
                bookmarks = uiState.bookmarks,
                onBack = onClose,
                onOpenUrl = { url ->
                    openInBrowser()
                    tabManager.loadInActiveTab(url)
                },
                onOpenInNewTab = { url -> openNormalNewTab(url) },
                onOpenInPrivateTab = { url -> openPrivateNewTab(url) },
                onRemoveBookmark = { url -> tabManager.removeBookmark(url) },
                onAddCurrentPage = toggleBookmarkWithUndo,
                canAddCurrentPage = activeTab?.url?.startsWith("http") == true,
                showBack = showBackForDestination,
                embedded = isDesktopTabletShell
            )

            SkinkDestination.HISTORY -> HistoryScreen(
                history = uiState.history,
                onBack = onClose,
                onOpenUrl = { url ->
                    openInBrowser()
                    tabManager.loadInActiveTab(url)
                },
                onOpenInNewTab = { url -> openNormalNewTab(url) },
                onRemoveHistory = { url -> tabManager.removeHistory(url) },
                onClearHistory = { tabManager.clearHistory() },
                showBack = showBackForDestination,
                embedded = isDesktopTabletShell
            )

            SkinkDestination.EXTENSIONS -> ExtensionsScreen(
                extState = extState,
                onBack = onClose,
                onPickXpiFile = onPickXpiFile,
                onRefresh = { extensionManager.refreshExtensions() },
                onCheckUpdates = { extensionManager.checkForExtensionUpdates() },
                onSetEnabled = { ext, enabled -> extensionManager.setEnabled(ext, enabled) },
                onSetAllowedInPrivate = { ext, allowed -> extensionManager.setAllowedInPrivate(ext, allowed) },
                onRemove = { ext -> extensionManager.remove(ext) },
                onOpenOptions = { ext ->
                    extensionManager.openOptions(ext)
                    openInBrowser()
                },
                onTriggerAction = { action -> extensionManager.triggerAction(action) },
                onTriggerPopupById = { id, name -> extensionManager.triggerExtensionPopupById(id, name) },
                onTogglePinned = { id, name -> extensionManager.togglePinned(id, name) },
                onClearStatusMessage = { extensionManager.clearStatusMessage() },
                showBack = showBackForDestination,
                embedded = isDesktopTabletShell
            )

            SkinkDestination.FILES -> FilesScreen(
                downloadTreeUri = settings.downloadTreeUri,
                fallbackPath = resolvedDownloadLocation.fallbackPath,
                onBack = onClose,
                showBack = showBackForDestination,
                embedded = isDesktopTabletShell
            )

            SkinkDestination.SETTINGS -> SettingsScreen(
                settings = settings,
                onBack = onClose,
                onUpdateSettings = { tabManager.updateSettings(it) },
                onClearBrowsingData = { tabManager.clearAllBrowsingData() },
                onCheckUpdates = { scope.launch { updateState = appUpdater.checkForUpdate() } },
                domainRules = remember(domainRulesVersion) { downloadEngine.domainRules },
                onAddDomainRule = { rule ->
                    downloadEngine.addDomainRule(rule)
                    domainRulesVersion++
                },
                onRemoveDomainRule = { rule ->
                    downloadEngine.removeDomainRule(rule)
                    domainRulesVersion++
                },
                downloadDirectory = resolvedDownloadLocation.fallbackPath,
                downloadLocation = resolvedDownloadLocation,
                onChangeDownloadFolder = onChangeDownloadFolder,
                onUseAppDownloadFolder = onUseAppDownloadFolder,
                onOpenDownloads = { destination = SkinkDestination.DOWNLOADS },
                onOpenExtensions = { destination = SkinkDestination.EXTENSIONS },
                onOpenPasswordsAndData = { showPasswords = true },
                showBack = showBackForDestination,
                embedded = isDesktopTabletShell
            )

            SkinkDestination.BROWSER -> {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    if (showTabSwitcher) {
                        TabSwitcherScreen(
                            uiState = uiState,
                            activePrivate = activeIsPrivate,
                            windowInfo = windowInfo,
                            tabPreviews = uiState.tabPreviews,
                            favicons = uiState.favicons,
                            onBack = { showTabSwitcher = false },
                            onSelectTab = { id ->
                                val tab = uiState.tabs.firstOrNull { it.id == id }
                                val action = {
                                    tabManager.selectTab(id)
                                    showTabSwitcher = false
                                    openInBrowser()
                                }
                                if (tab?.isPrivate == true && settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                    onRequestPrivateUnlock { action() }
                                } else {
                                    action()
                                }
                            },
                            onCloseTab = { id -> tabManager.closeTab(id) },
                            onCloseTabs = { ids -> tabManager.closeTabs(ids) },
                            onNewTab = { private ->
                                if (private) openPrivateNewTab(null)
                                else {
                                    tabManager.newTab()
                                    showTabSwitcher = false
                                    openInBrowser()
                                }
                            },
                            onAssignGroup = { tab ->
                                groupDialogTabId = tab.id
                                groupInput = tab.groupName.orEmpty()
                                groupColor = tab.groupColor
                            },
                            onMoveTab = { id, delta -> tabManager.moveTab(id, delta) },
                            onTogglePinned = { id -> tabManager.toggleTabPinned(id) },
                            onDuplicate = { id -> tabManager.duplicateTab(id) },
                            onReopenClosed = { saved -> reopenClosed(saved) },
                            onRequestPrivateUnlock = onRequestPrivateUnlock
                        )
                    } else {
                        val chrome = ChromeThemeTokens.colors
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val isExpandedChrome = isDesktopTabletLayout(maxWidth)
                            val compactLandscape = isPhoneLandscape(maxWidth)
                            val chromeWindowInfo = if (isExpandedChrome && windowInfo.isCompact) {
                                windowInfo.copy(widthClass = org.skink.browser.ui.adaptive.SkinkWidthClass.MEDIUM)
                            } else if (!isExpandedChrome && !windowInfo.isCompact) {
                                windowInfo.copy(widthClass = org.skink.browser.ui.adaptive.SkinkWidthClass.COMPACT)
                            } else {
                                windowInfo
                            }
                            val useBottomToolbar = !isExpandedChrome && settings.bottomToolbar
                            val density = LocalDensity.current
                            val haptic = LocalHapticFeedback.current
                            val toolbarSwipeThresholdPx = with(density) { 56.dp.toPx() }
                            val toolbarHeightPx = with(density) { 44.dp.toPx() }
                            var toolbarOffsetPx by remember { mutableFloatStateOf(0f) }
                            val collapseAllowed = compactLandscape && !uiState.isFullscreen && !isEditingAddress && !showMenu && !showFindBar
                            LaunchedEffect(collapseAllowed) {
                                if (!collapseAllowed) toolbarOffsetPx = 0f
                            }
                            val toolbarScrollConnection = remember(collapseAllowed, toolbarHeightPx) {
                                object : NestedScrollConnection {
                                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                                        if (!collapseAllowed) return Offset.Zero
                                        val delta = available.y
                                        val next = (toolbarOffsetPx + delta).coerceIn(-toolbarHeightPx, 0f)
                                        toolbarOffsetPx = next
                                        return Offset.Zero
                                    }
                                }
                            }
                            val toolbar: @Composable () -> Unit = {
                                if (!uiState.isFullscreen && !isEditingAddress && (!collapseAllowed || toolbarOffsetPx > -toolbarHeightPx + 1f)) {
                                    Column(modifier = Modifier.fillMaxWidth().background(chrome.toolbar)) {
                                        if (useBottomToolbar) {
                                            if (activeTab?.isLoading == true) {
                                                LinearProgressIndicator(
                                                    progress = { activeTab.progress / 100f },
                                                    color = chrome.progressIndicator,
                                                    trackColor = chrome.progressTrack,
                                                    modifier = Modifier.fillMaxWidth().height(2.dp)
                                                )
                                            } else {
                                                HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.5f))
                                            }
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    translationX = (toolbarSwipeAccum * 0.35f).coerceIn(-48f, 48f)
                                                }
                                                .pointerInput(toolbarSwipeThresholdPx, isEditingAddress) {
                                                    if (isEditingAddress) return@pointerInput
                                                    val velocityTracker = VelocityTracker()
                                                    detectHorizontalDragGestures(
                                                        onDragStart = {
                                                            toolbarSwipeAccum = 0f
                                                            toolbarSwipeTriggered = false
                                                            velocityTracker.resetTracking()
                                                        },
                                                        onHorizontalDrag = { change, dragAmount ->
                                                            change.consume()
                                                            toolbarSwipeAccum += dragAmount
                                                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                                                            if (!toolbarSwipeTriggered) {
                                                                when {
                                                                    toolbarSwipeAccum >= toolbarSwipeThresholdPx -> {
                                                                        toolbarSwipeTriggered = true
                                                                        captureActiveTabPreview()
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        tabManager.switchAdjacentTab(-1)
                                                                        tabManager.showToast("Previous tab")
                                                                    }
                                                                    toolbarSwipeAccum <= -toolbarSwipeThresholdPx -> {
                                                                        toolbarSwipeTriggered = true
                                                                        captureActiveTabPreview()
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        tabManager.switchAdjacentTab(1)
                                                                        tabManager.showToast("Next tab")
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        onDragEnd = {
                                                            if (!toolbarSwipeTriggered) {
                                                                val vx = velocityTracker.calculateVelocity().x
                                                                when {
                                                                    vx > 700f && toolbarSwipeAccum > 16f -> {
                                                                        captureActiveTabPreview()
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        tabManager.switchAdjacentTab(-1)
                                                                        tabManager.showToast("Previous tab")
                                                                    }
                                                                    vx < -700f && toolbarSwipeAccum < -16f -> {
                                                                        captureActiveTabPreview()
                                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                        tabManager.switchAdjacentTab(1)
                                                                        tabManager.showToast("Next tab")
                                                                    }
                                                                }
                                                            }
                                                            toolbarSwipeAccum = 0f
                                                            toolbarSwipeTriggered = false
                                                        },
                                                        onDragCancel = {
                                                            toolbarSwipeAccum = 0f
                                                            toolbarSwipeTriggered = false
                                                        }
                                                    )
                                                },
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            BrowserToolbarContent(
                                                windowInfo = chromeWindowInfo,
                                                activeTab = activeTab,
                                                isBookmarked = isBookmarked,
                                                tabCount = uiState.tabs.size,
                                                settings = settings,
                                                onBack = { if (!tabManager.goBack()) openInBrowser() },
                                                onForward = { tabManager.goForward() },
                                                onOpenEditor = openEditor,
                                                onReloadOrStop = { if (activeTab?.isLoading == true) tabManager.stop() else tabManager.reload() },
                                                onHome = { tabManager.loadInActiveTab("about:blank") },
                                                onBookmark = { toggleBookmarkWithUndo() },
                                                onDownloads = { destination = SkinkDestination.DOWNLOADS },
                                                onExtensions = { destination = SkinkDestination.EXTENSIONS },
                                                onTabs = {
                                                    captureActiveTabPreview()
                                                    showTabSwitcher = true
                                                    openInBrowser()
                                                },
                                                onShortcut = { shortcut ->
                                                    destination = when (shortcut) {
                                                        ToolbarShortcut.DOWNLOADS -> SkinkDestination.DOWNLOADS
                                                        ToolbarShortcut.BOOKMARKS -> SkinkDestination.BOOKMARKS
                                                        ToolbarShortcut.EXTENSIONS -> SkinkDestination.EXTENSIONS
                                                        ToolbarShortcut.TABS -> {
                                                            captureActiveTabPreview()
                                                            showTabSwitcher = true
                                                            SkinkDestination.BROWSER
                                                        }
                                                        ToolbarShortcut.NONE -> SkinkDestination.BROWSER
                                                    }
                                                },
                                                onMore = { showMenu = true },
                                                extActions = extState.actions.filter { it.extensionId in extState.pinnedIds },
                                                onTriggerExtensionAction = { extensionManager.triggerAction(it) },
                                                isOmniboxFocused = isEditingAddress,
                                                isCompactLandscape = compactLandscape
                                            )
                                        }
                                        if (!useBottomToolbar) {
                                            if (activeTab?.isLoading == true) {
                                                LinearProgressIndicator(
                                                    progress = { activeTab.progress / 100f },
                                                    color = chrome.progressIndicator,
                                                    trackColor = chrome.progressTrack,
                                                    modifier = Modifier.fillMaxWidth().height(2.dp)
                                                )
                                            } else {
                                                HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.5f))
                                            }
                                        }
                                    }
                                }
                            }

                            Scaffold(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .nestedScroll(toolbarScrollConnection)
                                    .then(
                                        if (uiState.isFullscreen || isDesktopTabletShell) Modifier
                                        else Modifier
                                            .statusBarsPadding()
                                            .navigationBarsPadding()
                                            .displayCutoutPadding()
                                            .imePadding()
                                    ),
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                containerColor = MaterialTheme.colorScheme.background,
                                topBar = {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        if (!uiState.isFullscreen && isExpandedChrome && !isDesktopTabletShell) {
                                            BrowserTabStrip(
                                                tabs = uiState.tabs.filter { it.isPrivate == activeIsPrivate },
                                                activeTabId = uiState.activeTabId,
                                                isPrivate = activeIsPrivate,
                                                onSelectTab = { id ->
                                                    val tab = uiState.tabs.firstOrNull { it.id == id }
                                                    val action = {
                                                        tabManager.selectTab(id)
                                                        openInBrowser()
                                                    }
                                                    if (tab?.isPrivate == true && settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                                        onRequestPrivateUnlock { action() }
                                                    } else {
                                                        action()
                                                    }
                                                },
                                                onCloseTab = { id -> tabManager.closeTab(id) },
                                                onNewTab = {
                                                    if (activeIsPrivate) openPrivateNewTab(null)
                                                    else {
                                                        tabManager.newTab()
                                                        openInBrowser()
                                                    }
                                                },
                                                onOpenSwitcher = {
                                                    captureActiveTabPreview()
                                                    showTabSwitcher = true
                                                }
                                            )
                                        }
                                        if (!useBottomToolbar && !isDesktopTabletShell) toolbar()
                                    if (shouldShowBookmarksBar(windowInfo, settings, uiState.bookmarks)) {
                                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState())
                                                    .padding(horizontal = SkinkSpacing.sm, vertical = SkinkSpacing.xxs),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                uiState.bookmarks.take(14).forEach { bookmark ->
                                                    TextButton(
                                                        onClick = { tabManager.loadInActiveTab(bookmark.url) },
                                                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                                    ) {
                                                        Text(
                                                            text = bookmark.title.ifBlank { org.skink.browser.ui.components.hostOf(bookmark.url) },
                                                            style = MaterialTheme.typography.labelMedium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                                    }
                                    if (showFindBar) {
                                        FindInPageBar(
                                            query = findQueryState,
                                            currentIndex = uiState.findCurrentIndex,
                                            totalMatches = uiState.findMatchCount,
                                            onPrevious = { tabManager.findNext(false) },
                                            onNext = { tabManager.findNext(true) },
                                            onClose = {
                                                showFindBar = false
                                                findQueryState.clearText()
                                                tabManager.clearFind()
                                            }
                                        )
                                    }
                                }
                            },
                            bottomBar = {
                                if (useBottomToolbar) toolbar()
                            }
                        ) { padding ->
                            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                                val errorCode = activeTab?.lastErrorCode
                                when {
                                    activeTab == null -> SkinkStateView(
                                        kind = UiStateKind.LOADING,
                                        title = "Opening browser",
                                        message = "Preparing your tabs…",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    errorCode != null && errorCode != 0 && !activeTab.isLoading -> SkinkStateView(
                                        kind = UiStateKind.ERROR,
                                        title = "Page did not load",
                                        message = "Check your connection or the address, then try again.",
                                        primaryActionLabel = "Try again",
                                        onPrimaryAction = { tabManager.reload() },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    activeTab.url == "about:blank" -> NewTabPage(
                                        bookmarks = uiState.bookmarks,
                                        history = uiState.history,
                                        recentlyClosed = uiState.recentlyClosed.filter { it.isPrivate == activeIsPrivate },
                                        recentDownloads = dlRecords,
                                        shortcuts = settings.startShortcuts,
                                        settings = settings,
                                        isPrivate = activeIsPrivate,
                                        windowInfo = windowInfo,
                                        onSearch = openEditor,
                                        onVoiceSearch = onVoiceSearch,
                                        onOpenUrl = { url -> tabManager.loadInActiveTab(url) },
                                        onOpenBookmarks = { destination = SkinkDestination.BOOKMARKS },
                                        onOpenDownloads = { destination = SkinkDestination.DOWNLOADS },
                                        onReopen = { saved -> reopenClosed(saved) },
                                        onEditShortcuts = { destination = SkinkDestination.SETTINGS }
                                    )
                                    activeSession != null -> AndroidView(
                                        factory = { ctx ->
                                            GeckoView(ctx).also { activeGeckoViewRef[0] = it }
                                        },
                                        update = { view ->
                                            activeGeckoViewRef[0] = view
                                            if (view.session !== activeSession) {
                                                if (view.session != null) view.releaseSession()
                                                view.setSession(activeSession)
                                            }
                                        },
                                        onRelease = { view ->
                                            if (activeGeckoViewRef[0] === view) activeGeckoViewRef[0] = null
                                            if (view.session != null) view.releaseSession()
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    else -> SkinkStateView(
                                        kind = UiStateKind.LOADING,
                                        title = "Loading page",
                                        message = "Please wait…",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                        }
                    }

                    val editorQuery = urlInputState.text.toString()
                    val editorHistoryMatches = remember(editorQuery, uiState.history) {
                        if (editorQuery.isBlank()) emptyList()
                        else uiState.history.filter { it.title.contains(editorQuery, true) || it.url.contains(editorQuery, true) }.take(5)
                    }
                    val editorBookmarkMatches = remember(editorQuery, uiState.bookmarks) {
                        if (editorQuery.isBlank()) emptyList()
                        else uiState.bookmarks.filter { it.title.contains(editorQuery, true) || it.url.contains(editorQuery, true) }.take(5)
                    }
                    if (isEditingAddress && !isDesktopTabletShell) {
                        val dockBottom = windowInfo.isCompact && settings.bottomToolbar
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.25f))
                                .clickable(onClick = closeEditor)
                                .imePadding(),
                            contentAlignment = if (dockBottom) Alignment.BottomCenter else Alignment.TopCenter
                        ) {
                            Box(modifier = Modifier.clickable(enabled = false) {}) {
                                AddressEditorContent(
                                    urlInputState = urlInputState,
                                    suggestions = uiState.suggestions,
                                    historyMatches = editorHistoryMatches,
                                    bookmarkMatches = editorBookmarkMatches,
                                    clipboardUrl = clipboardUrl,
                                    searchEngines = settings.customSearchEngines,
                                    currentTemplate = settings.searchEngineTemplate,
                                    onSelectEngine = { engine ->
                                        tabManager.updateSettings { it.copy(searchEngineTemplate = engine.template) }
                                    },
                                    onOpenUrl = { url -> submitAddress(url) },
                                    onSearchQuery = { q -> submitAddress(q) },
                                    onDismiss = closeEditor,
                                    onClose = closeEditor,
                                    onVoiceSearch = onVoiceSearch,
                                    onClearSuggestions = { tabManager.clearSuggestions() },
                                    onSubmit = { submitAddress(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val currentZoomPercent = remember(activeTab, uiState.siteSettings, uiState.privateHostZoom, settings.textScalePercent) {
        tabManager.zoomPercentForTab(activeTab)
    }

    val desktopOverflowMenu: @Composable () -> Unit = {
        val fallback = extAnchorBounds["__fallback__"]
        val fallbackRight = fallback?.first?.toInt() ?: 0
        DesktopOverflowMenuPopup(
            expanded = showMenu && isDesktopTabletShell,
            onDismiss = { showMenu = false },
            anchorRightInWindow = fallbackRight,
            toolbarBottomInWindow = toolbarBottomInWindow
        ) {
            DesktopOverflowMenuContent(
                isBookmarked = isBookmarked,
                hasPage = destination == SkinkDestination.BROWSER && activeTab?.url?.let { it != "about:blank" } == true,
                desktopMode = activeTab?.desktopMode == true,
                enabledExtensionCount = extState.extensions.count { it.enabled },
                zoomPercent = currentZoomPercent,
                isFullscreen = uiState.isFullscreen,
                onNewTab = {
                    showMenu = false
                    tabManager.newTab()
                    openInBrowser()
                },
                onNewPrivateTab = {
                    showMenu = false
                    openPrivateNewTab(null)
                },
                onOpenDestination = { dest ->
                    showMenu = false
                    destination = dest
                },
                onOpenReadingList = {
                    showMenu = false
                    showReadingList = true
                },
                onOpenPasswords = {
                    showMenu = false
                    showPasswords = true
                },
                onToggleBookmark = {
                    showMenu = false
                    toggleBookmarkWithUndo()
                },
                onFindInPage = {
                    showMenu = false
                    showFindBar = true
                },
                onTranslate = {
                    showMenu = false
                    tabManager.translateCurrentPage()
                },
                onReaderView = {
                    showMenu = false
                    tabManager.openReaderMode()
                },
                onToggleDesktop = {
                    showMenu = false
                    tabManager.toggleDesktopMode()
                },
                onSaveSiteOffline = {
                    showMenu = false
                    startSiteGrab()
                },
                onSavePdf = {
                    showMenu = false
                    val pdf = File(context.cacheDir, "page_${System.currentTimeMillis()}.pdf")
                    tabManager.saveCurrentPageAsPdf(pdf)
                },
                onPrint = {
                    showMenu = false
                    context.getSystemService(PrintManager::class.java)?.let { tabManager.printCurrentPage(it) }
                },
                onShare = {
                    showMenu = false
                    shareCurrentPage()
                },
                onAddHomeScreen = {
                    showMenu = false
                    tabManager.pinCurrentSiteToHomeScreen()
                },
                onPageInfo = {
                    showMenu = false
                    showPageInfo = true
                },
                onZoomChange = { percent ->
                    tabManager.setPageZoomPercent(activeTab, percent)
                },
                onToggleFullscreen = {
                    showMenu = false
                    tabManager.toggleFullscreen()
                }
            )
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().onPreviewKeyEvent(handleKeyboardShortcut)) {
        val isDesktopTablet = isDesktopTabletLayout(maxWidth)
        isDesktopTabletShell = isDesktopTablet
        if (isDesktopTablet) {
            val chrome = ChromeThemeTokens.colors
            val chromeWindowInfo = windowInfo.copy(
                widthClass = if (maxWidth >= 840.dp) org.skink.browser.ui.adaptive.SkinkWidthClass.EXPANDED
                else org.skink.browser.ui.adaptive.SkinkWidthClass.MEDIUM
            )
            val baseTabs = uiState.tabs.filter { it.isPrivate == activeIsPrivate }
            val internalTabId = if (destination != SkinkDestination.BROWSER) "__internal__${destination.name}" else null
            val internalUrl = if (internalTabId != null) InternalPages.urlFor(destination) else ""
            val stripTabs = if (internalTabId != null) {
                baseTabs + org.skink.browser.browser.TabUiState(
                    id = internalTabId,
                    title = destination.label,
                    url = internalUrl,
                    isPrivate = activeIsPrivate
                )
            } else {
                baseTabs
            }
            val displayTab = if (internalTabId != null) {
                org.skink.browser.browser.TabUiState(
                    id = internalTabId,
                    title = destination.label,
                    url = internalUrl,
                    isPrivate = activeIsPrivate
                )
            } else {
                activeTab
            }

            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .imePadding(),
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground
            ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (!uiState.isFullscreen) {
                    BrowserTabStrip(
                        tabs = stripTabs,
                        activeTabId = internalTabId ?: uiState.activeTabId,
                        isPrivate = activeIsPrivate,
                        favicons = uiState.favicons,
                        onSelectTab = { id ->
                            if (id.startsWith("__internal__")) return@BrowserTabStrip
                            val tab = uiState.tabs.firstOrNull { it.id == id }
                            val action = {
                                tabManager.selectTab(id)
                                showTabSwitcher = false
                                openInBrowser()
                            }
                            if (tab?.isPrivate == true && settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                onRequestPrivateUnlock { action() }
                            } else {
                                action()
                            }
                        },
                        onCloseTab = { id ->
                            if (id.startsWith("__internal__")) {
                                destination = SkinkDestination.BROWSER
                            } else {
                                tabManager.closeTab(id)
                            }
                        },
                        onNewTab = {
                            if (activeIsPrivate) {
                                openPrivateNewTab(null)
                            } else {
                                tabManager.newTab()
                                showTabSwitcher = false
                                openInBrowser()
                            }
                        },
                        onOpenSwitcher = {
                            captureActiveTabPreview()
                            showTabSwitcher = true
                            destination = SkinkDestination.BROWSER
                        },
                        onMoveTab = { id, delta ->
                            if (!id.startsWith("__internal__")) {
                                tabManager.moveTab(id, delta)
                            }
                        }
                    )
                    BrowserToolbarContent(
                        windowInfo = chromeWindowInfo,
                        activeTab = displayTab,
                        isBookmarked = isBookmarked,
                        tabCount = uiState.tabs.size,
                        settings = settings,
                        onBack = {
                            if (destination != SkinkDestination.BROWSER) {
                                destination = SkinkDestination.BROWSER
                            } else if (!tabManager.goBack()) {
                                openInBrowser()
                            }
                        },
                        onForward = { if (destination == SkinkDestination.BROWSER) tabManager.goForward() },
                        onOpenEditor = openEditor,
                        onReloadOrStop = {
                            if (destination == SkinkDestination.BROWSER) {
                                if (activeTab?.isLoading == true) tabManager.stop() else tabManager.reload()
                            }
                        },
                        onHome = {
                            openInBrowser()
                            tabManager.loadInActiveTab("about:blank")
                        },
                        onBookmark = { if (destination == SkinkDestination.BROWSER) toggleBookmarkWithUndo() },
                        onDownloads = { destination = SkinkDestination.DOWNLOADS },
                        onExtensions = { destination = SkinkDestination.EXTENSIONS },
                        onTabs = {
                            captureActiveTabPreview()
                            showTabSwitcher = true
                            openInBrowser()
                        },
                        onShortcut = {},
                        onMore = { showMenu = true },
                        extActions = extState.actions.filter { it.extensionId in extState.pinnedIds },
                        onTriggerExtensionAction = {
                            lastTriggeredExtId = it.extensionId
                            extensionManager.triggerAction(it)
                        },
                        isOmniboxFocused = isEditingAddress,
                        isCompactLandscape = false,
                        overflowMenu = null,
                        urlInputState = urlInputState,
                        onSubmitAddress = submitAddress,
                        onVoiceSearch = onVoiceSearch,
                        onOmniboxBoundsChanged = { left, bottom, width ->
                            omniboxLeftPx = left
                            omniboxBottomPx = bottom
                            omniboxWidthPx = width
                        },
                        onExtensionAnchorBoundsChanged = { key, right, bottom, centerX ->
                            extAnchorBounds[key] = Triple(right, bottom, centerX)
                        },
                        onToolbarBottomChanged = { bottom ->
                            toolbarBottomInWindow = bottom
                        }
                    )
                    if (destination == SkinkDestination.BROWSER && activeTab?.isLoading == true) {
                        LinearProgressIndicator(
                            progress = { activeTab.progress / 100f },
                            color = chrome.progressIndicator,
                            trackColor = chrome.progressTrack,
                            modifier = Modifier.fillMaxWidth().height(2.dp)
                        )
                    } else {
                        HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.5f))
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    destinationPane(destination) { destination = SkinkDestination.BROWSER }
                }
            }
            if (isEditingAddress) {
                val density = LocalDensity.current
                val editorQuery = urlInputState.text.toString()
                val editorHistoryMatches = remember(editorQuery, uiState.history) {
                    if (editorQuery.isBlank()) emptyList()
                    else uiState.history.filter { it.title.contains(editorQuery, true) || it.url.contains(editorQuery, true) }.take(5)
                }
                val editorBookmarkMatches = remember(editorQuery, uiState.bookmarks) {
                    if (editorQuery.isBlank()) emptyList()
                    else uiState.bookmarks.filter { it.title.contains(editorQuery, true) || it.url.contains(editorQuery, true) }.take(5)
                }
                val editorTabMatches = remember(editorQuery, uiState.tabs) {
                    if (editorQuery.isBlank()) emptyList()
                    else uiState.tabs.filter {
                        it.url != "about:blank" &&
                            (it.title.contains(editorQuery, true) || it.url.contains(editorQuery, true))
                    }.take(4)
                }
                val editorInternalMatches = remember(editorQuery) {
                    val all = listOf(
                        "Settings" to "about:settings",
                        "Downloads" to "about:downloads",
                        "Bookmarks" to "about:bookmarks",
                        "History" to "about:history",
                        "Extensions" to "about:extensions",
                        "Files" to "about:files",
                        "New tab" to "about:newtab"
                    )
                    if (editorQuery.isBlank()) emptyList()
                    else all.filter { (t, u) ->
                        t.contains(editorQuery, true) || u.contains(editorQuery, true)
                    }
                }
                LaunchedEffect(editorQuery) {
                    if (editorQuery.isBlank()) tabManager.clearSuggestions()
                    else tabManager.fetchSearchSuggestions(editorQuery)
                }
                val topOffsetPx = if (toolbarBottomInWindow > 0) toolbarBottomInWindow else omniboxBottomPx.toInt()
                val topOffsetDp = with(density) { topOffsetPx.toDp() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = topOffsetDp)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = closeEditor
                        )
                ) {
                    val dropdownWidth = with(density) { omniboxWidthPx.toDp() }.coerceAtLeast(280.dp)
                    Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shadowElevation = 8.dp,
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .offset { IntOffset(omniboxLeftPx.toInt(), 0) }
                            .width(dropdownWidth)
                            .heightIn(max = 380.dp)
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                                enabled = true,
                                onClick = {}
                            )
                    ) {
                        AddressSuggestionPanel(
                            query = editorQuery,
                            suggestions = uiState.suggestions,
                            historyMatches = editorHistoryMatches,
                            bookmarkMatches = editorBookmarkMatches,
                            openTabMatches = editorTabMatches,
                            internalMatches = editorInternalMatches,
                            clipboardUrl = clipboardUrl,
                            searchEngines = settings.customSearchEngines,
                            currentTemplate = settings.searchEngineTemplate,
                            onSelectEngine = { engine ->
                                tabManager.updateSettings { it.copy(searchEngineTemplate = engine.template) }
                            },
                            onOpenUrl = { url -> submitAddress(url) },
                            onSearchQuery = { q -> submitAddress(q) },
                            onDismiss = closeEditor
                        )
                    }
                }
            }
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground
            ) {
                destinationPane(destination) { destination = SkinkDestination.BROWSER }
            }
        }
    }

    // Shared overlays and dialogs

    uiState.readerArticle?.let { article ->
        ReaderModeOverlay(
            article = article,
            sourceUrl = activeTab?.url.orEmpty(),
            isSpeaking = isSpeaking,
            onToggleReadAloud = {
                if (isSpeaking) readAloud.stop()
                else readAloud.speak(article.paragraphs.joinToString(" "))
            },
            onStopReadAloud = { readAloud.stop() },
            onTranslate = { tabManager.translateCurrentPage() },
            onSavePdf = {
                val pdf = File(context.cacheDir, "page_${System.currentTimeMillis()}.pdf")
                tabManager.saveCurrentPageAsPdf(pdf)
            },
            onPrint = {
                context.getSystemService(PrintManager::class.java)?.let { tabManager.printCurrentPage(it) }
            },
            onClose = {
                readAloud.stop()
                tabManager.closeReaderMode()
            }
        )
    }

    if (extState.isInstalling && extState.pendingPrompt == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = if (settings.bottomToolbar && !windowInfo.isTablet) 72.dp else 20.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = ChromeThemeTokens.colors.activeTab,
                tonalElevation = SkinkElevation.bar,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    androidx.compose.material3.CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = ChromeThemeTokens.colors.omniboxFocusRing
                    )
                    Text(
                        text = extState.installStatusMessage ?: "Downloading and preparing extension…",
                        style = MaterialTheme.typography.bodySmall,
                        color = ChromeThemeTokens.colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    extState.pendingPrompt?.let { prompt -> ExtensionInstallDialog(prompt) }

    if (showMenu && isDesktopTabletShell) {
        desktopOverflowMenu()
    }

    extState.activePopupSession?.let { popupSession ->
        val anchor = lastTriggeredExtId?.let { extAnchorBounds[it] } ?: extAnchorBounds["__fallback__"]
        val resolvedBottom = if (toolbarBottomInWindow > 0) toolbarBottomInWindow.toFloat() else anchor?.second
        ExtensionPopupDialog(
            title = extState.activePopupTitle,
            session = popupSession,
            onClose = { extensionManager.closePopup() },
            anchorRightPx = anchor?.first,
            anchorBottomPx = resolvedBottom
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
                Column(verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                    OutlinedTextField(
                        value = groupInput,
                        onValueChange = { groupInput = it },
                        label = { Text("Group name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Group color",
                        style = MaterialTheme.typography.labelMedium,
                        color = SkinkThemeTokens.semantic.mutedText
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)) {
                        TabGroupColor.entries.forEach { option ->
                            FilterChip(
                                selected = groupColor == option,
                                onClick = { groupColor = option },
                                label = { Text(option.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(SkinkSpacing.sm)
                                            .background(SkinkGroupColors.colorOf(option), SkinkShapes.small)
                                    )
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    tabManager.assignTabGroup(
                        tabId,
                        groupInput.trim().ifBlank { null },
                        groupColor ?: TabGroupColor.BLUE
                    )
                    groupDialogTabId = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (groupInput.isNotBlank()) {
                        TextButton(onClick = {
                            tabManager.assignTabGroup(tabId, null)
                            groupInput = ""
                            groupColor = null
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
            dismissButton = {
                TextButton(onClick = { pendingBackupText = null; restorePassphraseState.clearText() }) { Text("Cancel") }
            }
        )
    }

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

    if (showMenu && !isDesktopTabletShell) {
        ModalBottomSheet(
            onDismissRequest = { showMenu = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = windowInfo.isLandscape)
        ) {
            BrowserMenuContent(
                isBookmarked = isBookmarked,
                hasPage = activeTab?.url?.let { it != "about:blank" } == true,
                desktopMode = activeTab?.desktopMode == true,
                downloadCount = dlRecords.size + torrents.size,
                bookmarkCount = uiState.bookmarks.size,
                extensionCount = extState.extensions.size,
                onNewTab = {
                    showMenu = false
                    tabManager.newTab()
                    openInBrowser()
                },
                onNewPrivateTab = {
                    showMenu = false
                    openPrivateNewTab(null)
                },
                onOpenDestination = { dest ->
                    showMenu = false
                    destination = dest
                },
                onOpenReadingList = {
                    showMenu = false
                    showReadingList = true
                },
                onOpenPasswords = {
                    showMenu = false
                    showPasswords = true
                },
                onToggleBookmark = {
                    showMenu = false
                    toggleBookmarkWithUndo()
                },
                onShare = {
                    showMenu = false
                    shareCurrentPage()
                },
                onFindInPage = {
                    showMenu = false
                    showFindBar = true
                },
                onToggleDesktop = {
                    showMenu = false
                    tabManager.toggleDesktopMode()
                },
                onSaveSiteOffline = {
                    showMenu = false
                    startSiteGrab()
                },
                onAddReadingList = {
                    showMenu = false
                    tabManager.addToReadingList()
                },
                onReaderView = {
                    showMenu = false
                    tabManager.openReaderMode()
                },
                onTranslate = {
                    showMenu = false
                    tabManager.translateCurrentPage()
                },
                onSavePdf = {
                    showMenu = false
                    val pdf = File(context.cacheDir, "page_${System.currentTimeMillis()}.pdf")
                    tabManager.saveCurrentPageAsPdf(pdf)
                },
                onPrint = {
                    showMenu = false
                    context.getSystemService(PrintManager::class.java)?.let { tabManager.printCurrentPage(it) }
                },
                onAddHomeScreen = {
                    showMenu = false
                    tabManager.pinCurrentSiteToHomeScreen()
                },
                onPageInfo = {
                    showMenu = false
                    showPageInfo = true
                },
                zoomPercent = currentZoomPercent,
                isFullscreen = uiState.isFullscreen,
                onZoomChange = { percent ->
                    tabManager.setPageZoomPercent(activeTab, percent)
                },
                onToggleFullscreen = {
                    showMenu = false
                    tabManager.toggleFullscreen()
                }
            )
        }
    }

    if (showPageInfo) {
        val host = activeTab?.url?.let { url ->
            runCatching { android.net.Uri.parse(url).host }.getOrNull().orEmpty()
        }.orEmpty()
        val siteSetting = uiState.siteSettings.firstOrNull { it.host.equals(host, ignoreCase = true) }
        ModalBottomSheet(
            onDismissRequest = { showPageInfo = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = windowInfo.isLandscape)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Page information",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md)
                )
                HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                PageInfoContent(
                    tab = activeTab,
                    siteSetting = siteSetting,
                    effectiveBlockAutoplay = siteSetting?.blockAutoplay ?: settings.blockAutoplay,
                    effectiveTrackingProtection = tabManager.isTrackingProtectionEnabledForTab(activeTab),
                    onToggleDesktopMode = { tabManager.toggleDesktopMode() },
                    onCopyUrl = {
                        activeTab?.url?.let { copyPlainText(context, "Page address", it) }
                    },
                    onToggleTrackingProtection = { enabled ->
                        tabManager.setTrackingProtectionForTabHost(activeTab, enabled)
                    }
                )
            }
        }
    }

    uiState.contextMenu?.let { cm ->
        ModalBottomSheet(
            onDismissRequest = { tabManager.clearContextMenu() },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = windowInfo.isLandscape)
        ) {
            PageContextMenuContent(
                element = cm,
                onOpenInCurrentTab = { url ->
                    tabManager.clearContextMenu()
                    tabManager.loadInActiveTab(url)
                },
                onOpenInNewTab = { url, private ->
                    tabManager.clearContextMenu()
                    if (private) openPrivateNewTab(url) else openNormalNewTab(url)
                },
                onDownloadUrl = { url ->
                    tabManager.clearContextMenu()
                    val referer = activeTab?.url?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    onRequestDownload(
                        DownloadRequest(
                            url = url,
                            pageTitle = activeTab?.title.orEmpty(),
                            headers = referer?.let { mapOf("Referer" to it) }.orEmpty()
                        )
                    )
                },
                onCopyText = { text ->
                    copyPlainText(context, "Link", text)
                    tabManager.clearContextMenu()
                    tabManager.showToast("Copied")
                },
                onShareText = { text ->
                    tabManager.clearContextMenu()
                    sharePlainText(context, text, "Share link")
                },
                onInspectLink = { element ->
                    inspectLinkElement = element
                },
                onReportUnsupported = {
                    tabManager.clearContextMenu()
                    tabManager.showToast("This page action is not supported")
                }
            )
        }
    }

    inspectLinkElement?.let { element ->
        val target = element.linkUri.ifBlank { element.srcUri }
        AlertDialog(
            onDismissRequest = { inspectLinkElement = null },
            title = { Text("Link information") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                    SkinkKeyValueRow("Address", target)
                    if (element.linkText.isNotBlank()) {
                        SkinkKeyValueRow("Link text", element.linkText)
                    }
                    if (element.altText.isNotBlank()) {
                        SkinkKeyValueRow("Alt text", element.altText)
                    }
                    if (element.title.isNotBlank()) {
                        SkinkKeyValueRow("Title", element.title)
                    }
                    val host = runCatching { java.net.URI(target).host }.getOrNull().orEmpty()
                    SkinkKeyValueRow("Host", host.ifBlank { "Not available" })
                    SkinkKeyValueRow(
                        "Media type",
                        when (element.type) {
                            GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE -> "Image"
                            GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO -> "Video"
                            GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO -> "Audio"
                            else -> if (element.linkUri.isNotBlank()) "Link" else "Not specified"
                        }
                    )
                }
            },
            confirmButton = {
                Row {
                    TextButton(
                        onClick = {
                            copyPlainText(context, "Link", target)
                            inspectLinkElement = null
                            tabManager.showToast("Link copied")
                        },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Copy link") }
                    TextButton(
                        onClick = { inspectLinkElement = null },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Close") }
                }
            }
        )
    }

    if (showReadingList) {
        ReadingListOverlay(
            items = uiState.readingList,
            onDismiss = { showReadingList = false },
            onAddCurrentPage = {
                tabManager.addToReadingList()
                showReadingList = false
            },
            onSaveCurrentOffline = {
                tabManager.addToReadingList(saveOffline = true)
                showReadingList = false
            },
            onOpenItem = { item ->
                tabManager.loadInput(item.url)
                showReadingList = false
                openInBrowser()
            },
            onRemoveItem = { item ->
                tabManager.removeFromReadingList(item.url)
            }
        )
    }

    if (showPasswords) {
        var showAddPasswordDialog by remember { mutableStateOf(false) }
        var newOrigin by remember { mutableStateOf("") }
        var newUsername by remember { mutableStateOf("") }
        var newPassword by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showPasswords = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = windowInfo.isLandscape)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SkinkSpacing.lg)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Passwords, autofill and data", style = MaterialTheme.typography.titleMedium)
                    TextButton(
                        onClick = {
                            newOrigin = activeTab?.url?.let { runCatching { java.net.URI(it).host }.getOrNull() }.orEmpty()
                            newUsername = ""
                            newPassword = ""
                            showAddPasswordDialog = true
                        }
                    ) { Text("Add") }
                }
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = SkinkSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.origin, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    c.username,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                            TextButton(onClick = {
                                copyPlainText(context, "Username", c.username)
                                tabManager.showToast("Username copied")
                            }) { Text("User") }
                            TextButton(onClick = {
                                copyPlainText(context, "Password", c.password)
                                tabManager.showToast("Password copied")
                            }) { Text("Copy") }
                        }
                    }
                }
                Spacer(Modifier.height(SkinkSpacing.md))
                Text("Bookmarks and passwords", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(SkinkSpacing.xs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                ) {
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                ) {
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
        if (showAddPasswordDialog) {
            val canSave = newOrigin.isNotBlank() && newUsername.isNotBlank() && newPassword.isNotBlank()
            AlertDialog(
                onDismissRequest = { showAddPasswordDialog = false },
                title = { Text("Add saved password") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                        OutlinedTextField(
                            value = newOrigin,
                            onValueChange = { newOrigin = it },
                            label = { Text("Site or domain") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newUsername,
                            onValueChange = { newUsername = it },
                            label = { Text("Username or email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = canSave,
                        onClick = {
                            tabManager.addCredential(newOrigin.trim(), newUsername.trim(), newPassword)
                            showAddPasswordDialog = false
                            tabManager.showToast("Password saved")
                        }
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showAddPasswordDialog = false }) { Text("Cancel") }
                }
            )
        }
    }
    pendingMagnetRequest?.let { magnetReq ->
        org.skink.browser.ui.screens.MagnetAddSheet(
            magnetUri = magnetReq.magnetUri,
            isPrivateTab = magnetReq.isPrivateTab,
            baseFolderLabel = resolvedDownloadLocation.label.ifBlank { "Downloads" },
            sortDownloadsByType = settings.categorizeDownloadsByType,
            torrentPolicy = TorrentPolicySettings(
                askBeforeAdding = settings.askBeforeAddingTorrent,
                uploadOnlyOnUnmetered = settings.torrentUploadOnlyOnUnmetered,
                stopSeedingAtRatio = settings.torrentStopSeedingRatio,
                maxConnections = settings.torrentMaxConnections,
                cacheSizeBlocks = torrentEngine.policy.cacheSizeBlocks,
                moveCompletedToDir = settings.torrentMoveCompletedToDir
            ),
            fetchMetadata = { uri -> torrentEngine.fetchMagnetMetadata(uri) },
            dhtNodesProvider = { torrentEngine.dhtNodesCount() },
            onDismiss = { onUpdatePendingMagnet(null) },
            onConfirm = { metadata, filePriorities, seq, stream ->
                val result = torrentEngine.addTorrentFile(
                    torrentBytes = metadata.torrentBytes,
                    sequential = seq,
                    streaming = stream,
                    isPrivateTab = magnetReq.isPrivateTab,
                    filePriorities = filePriorities
                )
                onUpdatePendingMagnet(null)
                result.onSuccess {
                    tabManager.showToast("Added ${metadata.name}")
                }.onFailure { err ->
                    tabManager.showToast("Could not add torrent: ${err.message ?: "unknown error"}")
                }
            },
            onAddWithoutMetadata = { seq, stream ->
                val result = torrentEngine.addMagnet(
                    magnetUri = magnetReq.magnetUri,
                    sequential = seq,
                    streaming = stream,
                    isPrivateTab = magnetReq.isPrivateTab
                )
                onUpdatePendingMagnet(null)
                result.onSuccess {
                    tabManager.showToast("Added magnet to queue — retrying metadata")
                }.onFailure { err ->
                    tabManager.showToast("Could not add magnet: ${err.message ?: "unknown error"}")
                }
            }
        )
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
                    Spacer(Modifier.height(SkinkSpacing.sm))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(SkinkSpacing.xs))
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
