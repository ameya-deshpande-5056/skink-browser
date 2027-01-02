package org.skink.browser.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.skink.browser.browser.BrowserUiState
import org.skink.browser.browser.TabUiState
import org.skink.browser.data.SavedTab
import org.skink.browser.ui.adaptive.SkinkWindowInfo
import org.skink.browser.ui.components.ChromeTabShape
import org.skink.browser.ui.components.SiteFavicon
import org.skink.browser.ui.components.SkinkMonogram
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkStatusBadge
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.components.hostOf
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.DarkChromeColors
import org.skink.browser.ui.theme.LightChromeColors
import org.skink.browser.ui.theme.PrivateChromeColors
import org.skink.browser.ui.theme.isDesktopTabletLayout
import org.skink.browser.ui.theme.isPhoneLandscape
import org.skink.browser.ui.theme.SkinkGroupColors
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun TabSwitcherScreen(
    uiState: BrowserUiState,
    activePrivate: Boolean,
    windowInfo: SkinkWindowInfo,
    tabPreviews: Map<String, android.graphics.Bitmap> = emptyMap(),
    favicons: Map<String, android.graphics.Bitmap> = emptyMap(),
    onBack: () -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseTabs: (Set<String>) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onAssignGroup: (TabUiState) -> Unit,
    onMoveTab: (String, Int) -> Unit = { _, _ -> },
    onTogglePinned: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onReopenClosed: (SavedTab) -> Unit,
    onRequestPrivateUnlock: (() -> Unit) -> Unit
) {
    var showPrivate by remember(activePrivate) { mutableStateOf(activePrivate) }
    var query by remember { mutableStateOf("") }
    var grid by remember { mutableStateOf(uiState.settings.tabLayoutGrid) }
    var selectedGroup by remember { mutableStateOf<String?>(null) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCloseAllConfirm by remember { mutableStateOf(false) }
    var actionTab by remember { mutableStateOf<TabUiState?>(null) }
    var showMenu by remember { mutableStateOf(false) }

    val allModeTabs = remember(uiState.tabs, showPrivate) {
        uiState.tabs.filter { it.isPrivate == showPrivate }
    }
    val groups = remember(allModeTabs) {
        allModeTabs.mapNotNull { it.groupName?.takeIf { n -> n.isNotBlank() } }.distinct().sorted()
    }
    val visibleTabs = remember(allModeTabs, selectedGroup, query) {
        allModeTabs
            .filter { tab ->
                when (selectedGroup) {
                    null -> true
                    UNGROUPED_GROUP -> tab.groupName.isNullOrBlank()
                    else -> tab.groupName == selectedGroup
                }
            }
            .filter { tab ->
                query.isBlank() ||
                    tab.title.contains(query, ignoreCase = true) ||
                    tab.url.contains(query, ignoreCase = true)
            }
            .sortedWith(compareByDescending<TabUiState> { it.pinned })
    }

    val baseChrome = ChromeThemeTokens.colors
    val modeChrome = when {
        showPrivate -> PrivateChromeColors
        baseChrome.isPrivate -> if (uiState.settings.darkMode == org.skink.browser.data.DarkModeOption.LIGHT) LightChromeColors else DarkChromeColors
        else -> baseChrome
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = modeChrome.tabStrip,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = isDesktopTabletLayout(maxWidth)
        val isExpandedTablet = isTablet && maxWidth >= 840.dp
        val compactLandscape = isPhoneLandscape(maxWidth)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SkinkSpacing.toolbarHeight)
                    .background(modeChrome.toolbar)
                    .padding(horizontal = SkinkSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode) {
                    SkinkTouchIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Exit tab selection",
                        onClick = { selectionMode = false; selectedIds = emptySet() }
                    )
                    Text(
                        text = "${selectedIds.size} selected",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(horizontal = SkinkSpacing.sm)
                    )
                    SkinkTouchIconButton(
                        icon = Icons.AutoMirrored.Rounded.Label,
                        contentDescription = "Move selected tabs to a group",
                        onClick = {
                            val first = allModeTabs.firstOrNull { it.id in selectedIds }
                            if (first != null) onAssignGroup(first)
                        }
                    )
                    SkinkTouchIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close selected tabs",
                        onClick = {
                            val ids = selectedIds
                            selectedIds = emptySet()
                            selectionMode = false
                            onCloseTabs(ids)
                        }
                    )
                } else {
                    // Chrome Android tab grid header: + on left, centered borderless Normal/Private pill toggle, menu on right
                    SkinkTouchIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = if (showPrivate) "New private tab" else "New tab",
                        onClick = {
                            if (showPrivate) {
                                if (uiState.settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                    onRequestPrivateUnlock { onNewTab(true) }
                                } else onNewTab(true)
                            } else onNewTab(false)
                        }
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = modeChrome.omnibox
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val normalCount = uiState.tabs.count { !it.isPrivate }
                                Surface(
                                    shape = CircleShape,
                                    color = if (!showPrivate) modeChrome.activeTab else Color.Transparent,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { showPrivate = false; selectedGroup = null; selectedIds = emptySet() }
                                        .semantics { contentDescription = "Tabs, $normalCount open" }
                                ) {
                                    Text(
                                        text = "Tabs",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (!showPrivate) modeChrome.primaryText else modeChrome.secondaryText,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                }
                                val privateCount = uiState.tabs.count { it.isPrivate }
                                Surface(
                                    shape = CircleShape,
                                    color = if (showPrivate) modeChrome.activeTab else Color.Transparent,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            if (uiState.settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                                onRequestPrivateUnlock { showPrivate = true; selectedGroup = null; selectedIds = emptySet() }
                                            } else {
                                                showPrivate = true
                                                selectedGroup = null
                                                selectedIds = emptySet()
                                            }
                                        }
                                        .semantics { contentDescription = "Private tabs, $privateCount open" }
                                ) {
                                    Text(
                                        text = "Private",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (showPrivate) modeChrome.primaryText else modeChrome.secondaryText,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                    SkinkTouchIconButton(
                        icon = if (grid) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = if (grid) "Switch to list view" else "Switch to grid view",
                        onClick = { grid = !grid }
                    )
                    Box {
                        SkinkTouchIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Tab actions",
                            onClick = { showMenu = true }
                        )
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Select tabs") },
                                onClick = {
                                    showMenu = false
                                    selectionMode = true
                                    selectedIds = emptySet()
                                }
                            )
                            if (uiState.recentlyClosed.isNotEmpty()) {
                                DropdownMenuItem(
                                    text = { Text("Reopen last closed tab") },
                                    onClick = {
                                        showMenu = false
                                        onReopenClosed(uiState.recentlyClosed.first())
                                    }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Close all tabs") },
                                enabled = allModeTabs.isNotEmpty(),
                                onClick = {
                                    showMenu = false
                                    showCloseAllConfirm = true
                                }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)) {
                Surface(
                    shape = CircleShape,
                    color = modeChrome.omnibox,
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = modeChrome.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = modeChrome.primaryText),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(modeChrome.omniboxFocusRing),
                            modifier = Modifier.weight(1f),
                            decorationBox = { inner ->
                                if (query.isEmpty()) {
                                    Text("Search tabs", style = MaterialTheme.typography.bodyMedium, color = modeChrome.secondaryText)
                                }
                                inner()
                            }
                        )
                    }
                }
                if (groups.isNotEmpty()) {
                    Spacer(Modifier.height(SkinkSpacing.sm))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                    ) {
                        FilterChip(
                            selected = selectedGroup == null,
                            onClick = { selectedGroup = null },
                            label = { Text("All groups") },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        )
                        groups.forEach { group ->
                            FilterChip(
                                selected = selectedGroup == group,
                                onClick = { selectedGroup = group },
                                label = { Text(group) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Label, null, modifier = Modifier.size(SkinkSizes.iconXs)) },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            )
                        }
                        if (allModeTabs.any { it.groupName.isNullOrBlank() }) {
                            FilterChip(
                                selected = selectedGroup == UNGROUPED_GROUP,
                                onClick = { selectedGroup = UNGROUPED_GROUP },
                                label = { Text("Ungrouped") },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            )
                        }
                    }
                }
            }

            if (allModeTabs.isEmpty()) {
                SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = if (showPrivate) "No private tabs" else "No open tabs",
                    message = if (showPrivate) {
                        "Private tabs keep history, cookies, and site data out of your browsing session."
                    } else {
                        "Open a tab to start browsing."
                    },
                    primaryActionLabel = if (showPrivate) "New private tab" else "New tab",
                    onPrimaryAction = {
                        if (showPrivate) {
                            if (uiState.settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                onRequestPrivateUnlock { onNewTab(true) }
                            } else onNewTab(true)
                        } else onNewTab(false)
                    },
                    modifier = Modifier.weight(1f)
                )
            } else if (visibleTabs.isEmpty()) {
                SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No matching tabs",
                    message = "Try a different title, address, or group.",
                    primaryActionLabel = "Clear search",
                    onPrimaryAction = { query = ""; selectedGroup = null },
                    modifier = Modifier.weight(1f)
                )
            } else if (grid) {
                val gridCells = when {
                    compactLandscape -> GridCells.Adaptive(minSize = 180.dp)
                    !isTablet -> GridCells.Fixed(2)
                    isExpandedTablet -> GridCells.Fixed(4)
                    else -> GridCells.Fixed(3)
                }
                LazyVerticalGrid(
                    columns = gridCells,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = SkinkSpacing.md,
                        end = SkinkSpacing.md,
                        top = SkinkSpacing.xs,
                        bottom = SkinkSpacing.xl
                    ),
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                ) {
                    gridItems(visibleTabs, key = { it.id }) { tab ->
                        SwipeToCloseTabContainer(
                            tabKey = tab.id,
                            enabled = !selectionMode,
                            onClose = { onCloseTab(tab.id) }
                        ) {
                            TabGridCard(
                                tab = tab,
                                preview = tabPreviews[tab.id],
                                favicon = favicons[hostOf(tab.url).lowercase()],
                                isActive = tab.id == uiState.activeTabId,
                                selectionMode = selectionMode,
                                isSelected = tab.id in selectedIds,
                                onClick = {
                                    if (selectionMode) {
                                        selectedIds = if (tab.id in selectedIds) selectedIds - tab.id else selectedIds + tab.id
                                    } else {
                                        onSelectTab(tab.id)
                                    }
                                },
                                onLongClick = {
                                    if (selectionMode) {
                                        selectedIds = if (tab.id in selectedIds) selectedIds - tab.id else selectedIds + tab.id
                                    } else {
                                        actionTab = tab
                                    }
                                },
                                onMove = { delta -> onMoveTab(tab.id, delta) },
                                onClose = { onCloseTab(tab.id) },
                                allowDragReorder = !selectionMode && query.isBlank() && selectedGroup == null,
                                gridColumns = when {
                                    compactLandscape -> 3
                                    !isTablet -> 2
                                    isExpandedTablet -> 4
                                    else -> 3
                                }
                            )
                        }
                    }
                    if (uiState.recentlyClosed.isNotEmpty() && query.isBlank() && selectedGroup == null) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            RecentlyClosedSection(
                                recentlyClosed = uiState.recentlyClosed.take(4),
                                onReopen = onReopenClosed
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = SkinkSpacing.md,
                        end = SkinkSpacing.md,
                        top = SkinkSpacing.xs,
                        bottom = SkinkSpacing.xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                ) {
                    items(visibleTabs, key = { it.id }) { tab ->
                        TabListRow(
                            tab = tab,
                            preview = tabPreviews[tab.id],
                            favicon = favicons[hostOf(tab.url).lowercase()],
                            isActive = tab.id == uiState.activeTabId,
                            selectionMode = selectionMode,
                            isSelected = tab.id in selectedIds,
                            onClick = {
                                if (selectionMode) {
                                    selectedIds = if (tab.id in selectedIds) selectedIds - tab.id else selectedIds + tab.id
                                } else {
                                    onSelectTab(tab.id)
                                }
                            },
                            onLongClick = {
                                if (selectionMode) {
                                    selectedIds = if (tab.id in selectedIds) selectedIds - tab.id else selectedIds + tab.id
                                } else {
                                    actionTab = tab
                                }
                            },
                            onMove = { delta -> onMoveTab(tab.id, delta) },
                            onClose = { onCloseTab(tab.id) }
                        )
                    }
                    if (uiState.recentlyClosed.isNotEmpty() && query.isBlank() && selectedGroup == null) {
                        item {
                            RecentlyClosedSection(
                                recentlyClosed = uiState.recentlyClosed.take(4),
                                onReopen = onReopenClosed
                            )
                        }
                    }
                }
            }
        }
        }
    }

    actionTab?.let { tab ->
        val tabIdx = allModeTabs.indexOfFirst { it.id == tab.id }
        AlertDialog(
            onDismissRequest = { actionTab = null },
            title = { Text(tab.title.ifBlank { "Tab" }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    TextButton(
                        onClick = { actionTab = null; onMoveTab(tab.id, -1) },
                        enabled = tabIdx > 0,
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Move earlier") }
                    TextButton(
                        onClick = { actionTab = null; onMoveTab(tab.id, 1) },
                        enabled = tabIdx in 0 until allModeTabs.lastIndex,
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Move later") }
                    TextButton(
                        onClick = { actionTab = null; onTogglePinned(tab.id) },
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text(if (tab.pinned) "Unpin tab" else "Pin tab") }
                    TextButton(
                        onClick = { actionTab = null; onDuplicate(tab.id) },
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Duplicate tab") }
                    TextButton(
                        onClick = { actionTab = null; onAssignGroup(tab) },
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text(if (tab.groupName.isNullOrBlank()) "Add to group" else "Change group") }
                    TextButton(
                        onClick = { actionTab = null; onCloseTab(tab.id) },
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Close tab") }
                    TextButton(
                        onClick = {
                            actionTab = null
                            val others = allModeTabs.filter { it.id != tab.id }.map { it.id }.toSet()
                            onCloseTabs(others)
                        },
                        enabled = allModeTabs.size > 1,
                        modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Close other tabs") }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionTab = null }) { Text("Cancel") }
            }
        )
    }

    if (showCloseAllConfirm) {
        val targets = allModeTabs.map { it.id }.toSet()
        AlertDialog(
            onDismissRequest = { showCloseAllConfirm = false },
            title = { Text(if (showPrivate) "Close all private tabs?" else "Close all tabs?") },
            text = {
                Text(
                    if (showPrivate) {
                        "This closes ${targets.size} private tab(s). Private history and cookies are cleared."
                    } else {
                        "This closes ${targets.size} tab(s). You can restore closed tabs from Recently closed."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCloseAllConfirm = false
                        onCloseTabs(targets)
                    }
                ) { Text("Close all") }
            },
            dismissButton = {
                TextButton(onClick = { showCloseAllConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

private const val UNGROUPED_GROUP = "\u0000ungrouped"

@Composable
private fun SwipeToCloseTabContainer(
    tabKey: String,
    enabled: Boolean,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val offsetX = remember(tabKey) { Animatable(0f) }
    var cardWidthPx by remember(tabKey) { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .onSizeChanged { cardWidthPx = it.width.toFloat() }
            .graphicsLayer {
                translationX = offsetX.value
                val width = cardWidthPx.coerceAtLeast(1f)
                alpha = (1f - (abs(offsetX.value) / width) * 0.9f).coerceIn(0f, 1f)
            }
            .then(
                if (!enabled) Modifier
                else Modifier.pointerInput(tabKey, cardWidthPx) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var totalDx = 0f
                        var totalDy = 0f
                        var lockedHorizontal = false
                        var abandoned = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (lockedHorizontal) {
                                    val velocityX = velocityTracker.calculateVelocity().x
                                    val width = cardWidthPx.coerceAtLeast(1f)
                                    val dismissByDistance = abs(offsetX.value) > width * 0.35f
                                    val dismissByFling = abs(velocityX) > 600f
                                    if (dismissByDistance || dismissByFling) {
                                        val direction = when {
                                            offsetX.value != 0f -> if (offsetX.value > 0f) 1f else -1f
                                            velocityX >= 0f -> 1f
                                            else -> -1f
                                        }
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        scope.launch {
                                            offsetX.animateTo(
                                                targetValue = direction * width * 1.25f,
                                                animationSpec = tween(durationMillis = 160)
                                            )
                                            onClose()
                                        }
                                    } else {
                                        scope.launch {
                                            offsetX.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                    }
                                }
                                break
                            }
                            if (change.isConsumed) {
                                abandoned = true
                                break
                            }
                            val delta = change.positionChange()
                            totalDx += delta.x
                            totalDy += delta.y
                            velocityTracker.addPosition(change.uptimeMillis, change.position)

                            if (!lockedHorizontal) {
                                if (abs(totalDx) > touchSlop || abs(totalDy) > touchSlop) {
                                    if (abs(totalDx) > abs(totalDy)) {
                                        lockedHorizontal = true
                                    } else {
                                        abandoned = true
                                        break
                                    }
                                }
                            }
                            if (lockedHorizontal) {
                                change.consume()
                                scope.launch {
                                    offsetX.snapTo(offsetX.value + delta.x)
                                }
                            }
                        }
                        if (abandoned && offsetX.value != 0f) {
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                )
                            }
                        }
                    }
                }
            )
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabGridCard(
    tab: TabUiState,
    preview: android.graphics.Bitmap?,
    favicon: android.graphics.Bitmap? = null,
    isActive: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMove: (Int) -> Unit,
    onClose: () -> Unit,
    allowDragReorder: Boolean = false,
    gridColumns: Int = 2
) {
    val haptic = LocalHapticFeedback.current
    var isDragging by remember(tab.id) { mutableStateOf(false) }
    var dragOffsetX by remember(tab.id) { mutableStateOf(0f) }
    var dragOffsetY by remember(tab.id) { mutableStateOf(0f) }
    var cardWidthPx by remember(tab.id) { mutableStateOf(0f) }
    var cardHeightPx by remember(tab.id) { mutableStateOf(0f) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(SkinkSizes.tabPreviewHeight)
            .zIndex(if (isDragging) 2f else 0f)
            .onSizeChanged {
                cardWidthPx = it.width.toFloat()
                cardHeightPx = it.height.toFloat()
            }
            .graphicsLayer {
                translationX = dragOffsetX
                translationY = dragOffsetY
                scaleX = if (isDragging) 1.03f else 1f
                scaleY = if (isDragging) 1.03f else 1f
            }
            .then(
                if (!allowDragReorder) Modifier
                else Modifier.pointerInput(tab.id, gridColumns, cardWidthPx, cardHeightPx) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            isDragging = true
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetX += dragAmount.x
                            dragOffsetY += dragAmount.y
                            val xThreshold = (cardWidthPx * 0.55f).coerceAtLeast(80f)
                            val yThreshold = (cardHeightPx * 0.6f).coerceAtLeast(80f)
                            when {
                                dragOffsetX >= xThreshold -> {
                                    onMove(1)
                                    dragOffsetX -= xThreshold
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                dragOffsetX <= -xThreshold -> {
                                    onMove(-1)
                                    dragOffsetX += xThreshold
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                dragOffsetY >= yThreshold -> {
                                    onMove(gridColumns)
                                    dragOffsetY -= yThreshold
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                dragOffsetY <= -yThreshold -> {
                                    onMove(-gridColumns)
                                    dragOffsetY += yThreshold
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                        },
                        onDragCancel = {
                            isDragging = false
                            dragOffsetX = 0f
                            dragOffsetY = 0f
                        }
                    )
                }
            )
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isActive) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { selected = isActive },
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Single 36.dp top header strip: favicon + 1-line title + close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectionMode) {
                    Icon(
                        if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                SiteFavicon(
                    url = tab.url,
                    title = tab.title,
                    isPrivate = tab.isPrivate,
                    size = SkinkSizes.tabFaviconSize
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = tab.title.ifBlank { "Untitled" },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (tab.pinned) {
                    Icon(
                        Icons.Rounded.Bookmark,
                        contentDescription = "Pinned tab",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onClose)
                        .semantics { contentDescription = "Close ${tab.title}" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = SkinkThemeTokens.semantic.mutedText
                    )
                }
            }
            // Preview / domain body below header
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
            ) {
                if (preview != null && !preview.isRecycled) {
                    Image(
                        bitmap = preview.asImageBitmap(),
                        contentDescription = "Preview of ${tab.title.ifBlank { "tab" }}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = hostOf(tab.url).ifBlank { "New tab" },
                            style = MaterialTheme.typography.bodySmall,
                            color = SkinkThemeTokens.semantic.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
                val group = tab.groupName
                if (group != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(SkinkGroupColors.colorOf(tab.groupColor ?: org.skink.browser.data.TabGroupColor.BLUE), CircleShape)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = group,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) MaterialTheme.colorScheme.primary else SkinkThemeTokens.semantic.mutedText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabListRow(
    tab: TabUiState,
    preview: android.graphics.Bitmap?,
    favicon: android.graphics.Bitmap? = null,
    isActive: Boolean,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMove: (Int) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SkinkShapes.medium)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { selected = isActive },
        shape = SkinkShapes.medium,
        color = if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = SkinkSpacing.md, end = SkinkSpacing.xs, top = SkinkSpacing.sm, bottom = SkinkSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selectionMode) {
                Icon(
                    if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = if (isSelected) "Selected" else "Not selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(SkinkSizes.iconSm)
                )
                Spacer(Modifier.width(SkinkSpacing.sm))
            }
            if (preview != null && !preview.isRecycled) {
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Preview of ${tab.title.ifBlank { "tab" }}",
                    modifier = Modifier
                        .size(SkinkSizes.tabFaviconSize)
                        .clip(SkinkShapes.extraSmall),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter
                )
            } else {
                SiteFavicon(
                    url = tab.url,
                    title = tab.title,
                    isPrivate = tab.isPrivate,
                    size = SkinkSizes.tabFaviconSize
                )
            }
            Spacer(Modifier.width(SkinkSpacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = tab.title.ifBlank { "Untitled" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tab.pinned) {
                        Spacer(Modifier.width(SkinkSpacing.xs))
                        Icon(
                            Icons.Rounded.Bookmark,
                            contentDescription = "Pinned tab",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(SkinkSizes.iconXs)
                        )
                    }
                }
                val detail = buildString {
                    if (isActive) append("Active · ")
                    append(hostOf(tab.url).ifBlank { "New tab" })
                    tab.groupName?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                    if (tab.isPrivate) append(" · Private")
                }
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isActive) MaterialTheme.colorScheme.primary else SkinkThemeTokens.semantic.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(SkinkSizes.tabCloseSize)
                    .clip(SkinkShapes.small)
                    .pointerInput(tab.id) {
                        var accumulated = 0f
                        detectDragGestures(
                            onDragStart = { accumulated = 0f },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                accumulated += dragAmount.y
                                if (accumulated >= 56f) {
                                    onMove(1)
                                    accumulated = 0f
                                } else if (accumulated <= -56f) {
                                    onMove(-1)
                                    accumulated = 0f
                                }
                            }
                        )
                    }
                    .semantics { contentDescription = "Drag vertically to reorder tab" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.DragHandle,
                    contentDescription = null,
                    tint = SkinkThemeTokens.semantic.mutedText,
                    modifier = Modifier.size(SkinkSizes.iconSm)
                )
            }
            SkinkTouchIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close ${tab.title}",
                onClick = onClose
            )
        }
    }
}

@Composable
private fun RecentlyClosedSection(
    recentlyClosed: List<SavedTab>,
    onReopen: (SavedTab) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = SkinkSpacing.md)) {
        Text(
            text = "Recently closed",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(vertical = SkinkSpacing.sm)
        )
        recentlyClosed.forEach { saved ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    .clickable { onReopen(saved) }
                    .padding(vertical = SkinkSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SiteFavicon(
                    url = saved.url,
                    title = saved.title,
                    isPrivate = saved.isPrivate,
                    size = 20.dp
                )
                Spacer(Modifier.width(SkinkSpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        saved.title.ifBlank { hostOf(saved.url) },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        hostOf(saved.url),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Reopen",
                    modifier = Modifier.size(SkinkSizes.iconSm),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(SkinkSpacing.sm))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowserTabStrip(
    tabs: List<TabUiState>,
    activeTabId: String?,
    isPrivate: Boolean,
    favicons: Map<String, android.graphics.Bitmap> = emptyMap(),
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onOpenSwitcher: () -> Unit,
    onMoveTab: (String, Int) -> Unit = { _, _ -> }
) {
    val chrome = ChromeThemeTokens.colors
    val haptic = LocalHapticFeedback.current
    val activeIndex = tabs.indexOfFirst { it.id == activeTabId }
    val tabShape = remember { ChromeTabShape(cornerRadius = 10.dp) }
    val dividerColor = MaterialTheme.colorScheme.outlineVariant

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = chrome.tabStrip
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .displayCutoutPadding()
                .height(40.dp)
                .padding(top = 6.dp, start = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.Bottom
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy((-18).dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val active = tab.id == activeTabId
                        val interactionSource = remember(tab.id) { MutableInteractionSource() }
                        val hovered by interactionSource.collectIsHoveredAsState()
                        val pressed by interactionSource.collectIsPressedAsState()
                        val showLeftDivider = !active && index > 0 && index - 1 != activeIndex
                        val showTrailingDivider = !active && index == tabs.lastIndex
                        val groupColor = tab.groupName?.takeIf { it.isNotBlank() }?.let {
                            SkinkGroupColors.colorOf(tab.groupColor ?: org.skink.browser.data.TabGroupColor.BLUE)
                        }
                        var titleOverflows by remember(tab.id, tab.title) { mutableStateOf(false) }
                        val canReorder = !tab.id.startsWith("__internal__")
                        var isDraggingTab by remember(tab.id) { mutableStateOf(false) }
                        var tabDragOffsetX by remember(tab.id) { mutableStateOf(0f) }
                        var tabWidthPx by remember(tab.id) { mutableStateOf(0f) }

                        Box(
                            modifier = Modifier
                                .zIndex(when { isDraggingTab -> 2f; active -> 1f; else -> 0f })
                                .height(34.dp)
                                .widthIn(min = 96.dp, max = 240.dp)
                                .onSizeChanged { tabWidthPx = it.width.toFloat() }
                                .graphicsLayer {
                                    translationX = tabDragOffsetX
                                    scaleX = if (isDraggingTab) 1.03f else 1f
                                    scaleY = if (isDraggingTab) 1.03f else 1f
                                }
                                .then(
                                    if (!canReorder) Modifier
                                    else Modifier.pointerInput(tab.id, tabWidthPx) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                isDraggingTab = true
                                                tabDragOffsetX = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                tabDragOffsetX += dragAmount.x
                                                val stepPx = (tabWidthPx * 0.55f).coerceAtLeast(64f)
                                                if (tabDragOffsetX >= stepPx) {
                                                    onMoveTab(tab.id, 1)
                                                    tabDragOffsetX -= stepPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else if (tabDragOffsetX <= -stepPx) {
                                                    onMoveTab(tab.id, -1)
                                                    tabDragOffsetX += stepPx
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                            },
                                            onDragEnd = {
                                                isDraggingTab = false
                                                tabDragOffsetX = 0f
                                            },
                                            onDragCancel = {
                                                isDraggingTab = false
                                                tabDragOffsetX = 0f
                                            }
                                        )
                                    }
                                )
                                .then(
                                    if (active) {
                                        Modifier.background(chrome.activeTab, tabShape)
                                    } else if (hovered || pressed) {
                                        Modifier
                                            .padding(horizontal = 4.dp)
                                            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                                            .background(chrome.tabHoverBg)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clip(tabShape)
                                .combinedClickable(
                                    interactionSource = interactionSource,
                                    onClick = { onSelectTab(tab.id) },
                                    onLongClick = { onOpenSwitcher() }
                                )
                                .semantics {
                                    selected = active
                                    contentDescription = "${tab.title.ifBlank { "Tab" }}${if (active) ", active" else ""}"
                                }
                        ) {
                            if (showLeftDivider) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterStart)
                                        .padding(start = 18.dp)
                                        .width(1.dp)
                                        .height(16.dp)
                                        .background(dividerColor)
                                )
                            }
                            if (showTrailingDivider) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .padding(end = 9.dp)
                                        .width(1.dp)
                                        .height(16.dp)
                                        .background(dividerColor)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 18.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (groupColor != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(groupColor)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                } else {
                                    SiteFavicon(
                                        url = tab.url,
                                        title = tab.title,
                                        isPrivate = tab.isPrivate,
                                        size = 16.dp,
                                        cornerRadius = 4.dp
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .then(
                                            if (titleOverflows) {
                                                Modifier
                                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                                    .drawWithContent {
                                                        drawContent()
                                                        val fadeWidth = 16.dp.toPx().coerceAtMost(size.width)
                                                        drawRect(
                                                            brush = Brush.horizontalGradient(
                                                                colors = listOf(Color.Black, Color.Transparent),
                                                                startX = size.width - fadeWidth,
                                                                endX = size.width
                                                            ),
                                                            blendMode = BlendMode.DstIn
                                                        )
                                                    }
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    Text(
                                        text = tab.title.ifBlank { "New tab" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) chrome.primaryText else chrome.secondaryText,
                                        fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Clip,
                                        onTextLayout = { titleOverflows = it.hasVisualOverflow }
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .clickable { onCloseTab(tab.id) }
                                        .semantics { contentDescription = "Close ${tab.title}" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (tab.pinned) Icons.Rounded.Bookmark else Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = if (tab.pinned) chrome.omniboxFocusRing else chrome.iconTint
                                    )
                                }
                            }
                            if (groupColor != null) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(horizontal = 20.dp)
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .clip(CircleShape)
                                        .background(groupColor)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(6.dp))
                val addInteraction = remember { MutableInteractionSource() }
                val addHovered by addInteraction.collectIsHoveredAsState()
                val addPressed by addInteraction.collectIsPressedAsState()
                Box(
                    modifier = Modifier
                        .padding(bottom = 3.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (addHovered || addPressed) chrome.tabHoverBg else Color.Transparent)
                        .clickable(
                            interactionSource = addInteraction,
                            indication = null,
                            onClick = onNewTab
                        )
                        .semantics {
                            contentDescription = if (isPrivate) "New private tab" else "New tab"
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = chrome.iconTint
                    )
                }
            }
        }
    }
}

private fun monogramForTab(tab: TabUiState): String {
    val source = tab.title.trim().ifBlank { hostOf(tab.url) }.ifBlank { "T" }
    val letter = source.firstOrNull { it.isLetterOrDigit() } ?: 'T'
    return letter.uppercase(Locale.getDefault())
}
