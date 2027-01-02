package org.skink.browser.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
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
        color = modeChrome.tabStrip
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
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
                    SkinkTouchIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to browser",
                        onClick = onBack
                    )
                    Text(
                        text = if (showPrivate) "Private tabs" else "Tabs",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f).padding(horizontal = SkinkSpacing.sm)
                    )
                    SkinkTouchIconButton(
                        icon = if (grid) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = if (grid) "Switch to list view" else "Switch to grid view",
                        onClick = { grid = !grid }
                    )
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
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search tabs") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(SkinkSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                ) {
                    FilterChip(
                        selected = !showPrivate,
                        onClick = { showPrivate = false; selectedGroup = null; selectedIds = emptySet() },
                        label = { Text("Normal (${uiState.tabs.count { !it.isPrivate }})") },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    )
                    FilterChip(
                        selected = showPrivate,
                        onClick = {
                            if (uiState.settings.biometricLockPrivateTabs && !uiState.privateTabsUnlocked) {
                                onRequestPrivateUnlock { showPrivate = true; selectedGroup = null; selectedIds = emptySet() }
                            } else {
                                showPrivate = true
                                selectedGroup = null
                                selectedIds = emptySet()
                            }
                        },
                        label = { Text("Private (${uiState.tabs.count { it.isPrivate }})") },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    )
                }
                if (groups.isNotEmpty()) {
                    Spacer(Modifier.height(SkinkSpacing.xs))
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
                val columns = when {
                    !windowInfo.isTablet -> 2
                    windowInfo.isExpandedWidth -> 4
                    else -> 3
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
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
                        TabGridCard(
                            tab = tab,
                            preview = tabPreviews[tab.id],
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

    actionTab?.let { tab ->
        AlertDialog(
            onDismissRequest = { actionTab = null },
            title = { Text(tab.title.ifBlank { "Tab" }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabGridCard(
    tab: TabUiState,
    preview: android.graphics.Bitmap?,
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
            .height(SkinkSizes.tabPreviewHeight)
            .clip(SkinkShapes.medium)
            .then(
                if (isActive) Modifier.border(SkinkSizes.activeBorder, MaterialTheme.colorScheme.primary, SkinkShapes.medium)
                else Modifier
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { selected = isActive },
        shape = SkinkShapes.medium,
        color = if (isActive) MaterialTheme.colorScheme.surfaceContainerHigh
        else MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(SkinkSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectionMode) {
                    Icon(
                        if (isSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                        contentDescription = if (isSelected) "Selected" else "Not selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(SkinkSizes.iconSm)
                    )
                    Spacer(Modifier.width(SkinkSpacing.sm))
                }
                SkinkMonogram(title = tab.title, url = tab.url, isPrivate = tab.isPrivate)
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .size(SkinkSizes.tabCloseSize)
                        .clip(SkinkShapes.small)
                        .pointerInput(tab.id) {
                            var accumulated = 0f
                            detectHorizontalDragGestures(
                                onDragStart = { accumulated = 0f },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    accumulated += dragAmount
                                    if (accumulated >= 64f) {
                                        onMove(1)
                                        accumulated = 0f
                                    } else if (accumulated <= -64f) {
                                        onMove(-1)
                                        accumulated = 0f
                                    }
                                }
                            )
                        }
                        .semantics { contentDescription = "Drag horizontally to reorder tab" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.size(SkinkSizes.iconSm)
                    )
                }
                if (tab.pinned) {
                    Icon(
                        Icons.Rounded.Bookmark,
                        contentDescription = "Pinned tab",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(SkinkSizes.iconSm)
                    )
                }
                if (tab.isPrivate) {
                    Icon(
                        Icons.Rounded.VisibilityOff,
                        contentDescription = "Private tab",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(SkinkSizes.iconSm)
                    )
                }
            }
            preview?.takeIf { !it.isRecycled }?.let { bitmap ->
                DisposableEffect(bitmap) {
                    onDispose {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Preview of ${tab.title.ifBlank { "tab" }}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SkinkSizes.tabPreviewThumbnailHeight)
                        .clip(SkinkShapes.small),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.height(SkinkSpacing.xs))
            }
            Spacer(Modifier.height(SkinkSpacing.sm))
            Text(
                text = tab.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.height(SkinkSpacing.xs))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = hostOf(tab.url).ifBlank { "New tab" },
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val group = tab.groupName
                    val active = if (isActive) "Active" else ""
                    val detail = listOfNotNull(active.takeIf { it.isNotBlank() }, group).joinToString(" · ")
                    if (detail.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (group != null) {
                                Box(
                                    modifier = Modifier
                                        .size(SkinkSpacing.sm)
                                        .background(SkinkGroupColors.colorOf(tab.groupColor ?: org.skink.browser.data.TabGroupColor.BLUE), SkinkShapes.small)
                                )
                                Spacer(Modifier.width(SkinkSpacing.xxs))
                            }
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) MaterialTheme.colorScheme.primary else SkinkThemeTokens.semantic.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .size(SkinkSizes.tabCloseSize)
                        .clip(SkinkShapes.small)
                        .clickable(onClick = onClose)
                        .semantics { contentDescription = "Close ${tab.title}" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(SkinkSizes.iconSm),
                        tint = SkinkThemeTokens.semantic.mutedText
                    )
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
                DisposableEffect(preview) {
                    onDispose {
                        if (!preview.isRecycled) preview.recycle()
                    }
                }
                Image(
                    bitmap = preview.asImageBitmap(),
                    contentDescription = "Preview of ${tab.title.ifBlank { "tab" }}",
                    modifier = Modifier
                        .size(SkinkSizes.tabFaviconSize)
                        .clip(SkinkShapes.extraSmall),
                    contentScale = ContentScale.Crop
                )
            } else {
                SkinkMonogram(title = tab.title, url = tab.url, isPrivate = tab.isPrivate)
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
                Icon(
                    Icons.Rounded.History,
                    contentDescription = null,
                    modifier = Modifier.size(SkinkSizes.iconSm),
                    tint = SkinkThemeTokens.semantic.mutedText
                )
                Spacer(Modifier.width(SkinkSpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        saved.title.ifBlank { hostOf(saved.url) },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        hostOf(saved.url),
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.Rounded.Add, contentDescription = "Reopen", modifier = Modifier.size(SkinkSizes.iconSm))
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
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onOpenSwitcher: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    val activeIndex = tabs.indexOfFirst { it.id == activeTabId }
    val tabShape = remember { ChromeTabShape(cornerRadius = 10.dp) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = chrome.tabStrip
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                        val showLeftDivider = !active && index > 0 && index - 1 != activeIndex
                        val groupColor = tab.groupName?.takeIf { it.isNotBlank() }?.let {
                            SkinkGroupColors.colorOf(tab.groupColor ?: org.skink.browser.data.TabGroupColor.BLUE)
                        }

                        Box(
                            modifier = Modifier
                                .zIndex(if (active) 1f else 0f)
                                .height(34.dp)
                                .widthIn(min = 96.dp, max = 240.dp)
                                .then(
                                    if (active) {
                                        Modifier.background(chrome.activeTab, tabShape)
                                    } else if (hovered) {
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
                                        .background(chrome.tabDivider)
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
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (tab.isPrivate) chrome.omniboxFocusRing.copy(alpha = 0.22f)
                                                else chrome.tabDivider.copy(alpha = 0.45f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (tab.isPrivate) {
                                            Icon(
                                                Icons.Rounded.VisibilityOff,
                                                contentDescription = null,
                                                modifier = Modifier.size(11.dp),
                                                tint = chrome.omniboxFocusRing
                                            )
                                        } else {
                                            Text(
                                                monogramForTab(tab),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = chrome.primaryText
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    text = tab.title.ifBlank { "New tab" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) chrome.primaryText else chrome.secondaryText,
                                    fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .clickable { onCloseTab(tab.id) }
                                        .semantics { contentDescription = "Close ${tab.title}" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (tab.pinned) Icons.Rounded.Bookmark else Icons.Rounded.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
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
                Box(
                    modifier = Modifier
                        .padding(bottom = 3.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(chrome.newTabButtonBg)
                        .clickable(onClick = onNewTab)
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
            Box(
                modifier = Modifier
                    .padding(start = 4.dp, bottom = 3.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenSwitcher)
                    .semantics { contentDescription = "All tabs, ${tabs.size} open" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = chrome.iconTint
                )
            }
        }
    }
}

private fun monogramForTab(tab: TabUiState): String {
    val source = tab.title.trim().ifBlank { hostOf(tab.url) }.ifBlank { "T" }
    val letter = source.firstOrNull { it.isLetterOrDigit() } ?: 'T'
    return letter.uppercase(Locale.getDefault())
}
