package org.skink.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.HistoryEntry
import org.skink.browser.ui.components.SiteFavicon
import org.skink.browser.ui.components.SkinkMonogram
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.components.formatDay
import org.skink.browser.ui.components.formatTime
import org.skink.browser.ui.components.hostOf
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.SkinkSpacing

private fun copyToClipboard(context: Context, text: String) {
    runCatching {
        val cm = context.getSystemService(ClipboardManager::class.java)
        cm?.setPrimaryClip(ClipData.newPlainText("Skink", text))
    }
}

private fun shareText(context: Context, text: String, title: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, title))
    }
}

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntry>,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onOpenInPrivateTab: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onAddCurrentPage: (() -> Unit)? = null,
    canAddCurrentPage: Boolean = false,
    showBack: Boolean = true,
    embedded: Boolean = false
) {
    val chrome = ChromeThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var query by remember { mutableStateOf("") }
    val filtered = bookmarks.filter {
        query.isBlank() ||
            it.title.contains(query, true) ||
            it.url.contains(query, true)
    }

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
                    modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBack) {
                        SkinkTouchIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = chrome.iconTint,
                            onClick = onBack
                        )
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = "Bookmarks",
                        style = MaterialTheme.typography.titleLarge,
                        color = chrome.primaryText,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    if (onAddCurrentPage != null && canAddCurrentPage) {
                        SkinkTouchIconButton(
                            icon = Icons.Rounded.BookmarkBorder,
                            contentDescription = "Bookmark current page",
                            tint = chrome.iconTint,
                            onClick = onAddCurrentPage
                        )
                    }
                }
                if (bookmarks.isNotEmpty()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search bookmarks", color = chrome.secondaryText) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = chrome.iconTint, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = chrome.iconTint, modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                    )
                }
                HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.55f))
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                bookmarks.isEmpty() -> SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No bookmarks yet",
                    message = "Bookmark pages to keep them one tap away.",
                    modifier = Modifier.fillMaxSize()
                )
                filtered.isEmpty() -> SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No matching bookmarks",
                    message = "Try a different title or address.",
                    primaryActionLabel = "Clear search",
                    onPrimaryAction = { query = "" },
                    modifier = Modifier.fillMaxSize()
                )
                else -> LazyColumn(
                    modifier = Modifier.widthIn(max = 960.dp).fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "bookmarks-card") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = chrome.activeTab,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                filtered.forEachIndexed { index, bookmark ->
                                    BookmarkRow(
                                        bookmark = bookmark,
                                        onClick = { onOpenUrl(bookmark.url) },
                                        onOpenInNewTab = { onOpenInNewTab(bookmark.url) },
                                        onOpenInPrivateTab = { onOpenInPrivateTab(bookmark.url) },
                                        onCopy = {
                                            copyToClipboard(context, bookmark.url)
                                            scope.launch { snackbarHostState.showSnackbar("Link copied") }
                                        },
                                        onShare = { shareText(context, bookmark.url, "Share bookmark") },
                                        onRemove = {
                                            onRemoveBookmark(bookmark.url)
                                            scope.launch { snackbarHostState.showSnackbar("Bookmark removed") }
                                        }
                                    )
                                    if (index < filtered.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = chrome.tabDivider.copy(alpha = 0.35f),
                                            modifier = Modifier.padding(horizontal = 12.dp)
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

@Composable
private fun BookmarkRow(
    bookmark: BookmarkEntry,
    onClick: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onOpenInPrivateTab: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    var showMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SiteFavicon(url = bookmark.url, title = bookmark.title, size = 24.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                bookmark.title.ifBlank { hostOf(bookmark.url) },
                style = MaterialTheme.typography.titleSmall,
                color = chrome.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                bookmark.url,
                style = MaterialTheme.typography.bodySmall,
                color = chrome.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            SkinkTouchIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "Actions for ${bookmark.title}",
                tint = chrome.iconTint,
                onClick = { showMenu = true }
            )
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Open in new tab") },
                    leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                    onClick = { showMenu = false; onOpenInNewTab() }
                )
                DropdownMenuItem(
                    text = { Text("Open in private tab") },
                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null) },
                    onClick = { showMenu = false; onOpenInPrivateTab() }
                )
                DropdownMenuItem(
                    text = { Text("Copy link") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                    onClick = { showMenu = false; onCopy() }
                )
                DropdownMenuItem(
                    text = { Text("Share") },
                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                    onClick = { showMenu = false; onShare() }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Remove bookmark") },
                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                    onClick = { showMenu = false; onRemove() }
                )
            }
        }
    }
}

@Composable
fun HistoryScreen(
    history: List<HistoryEntry>,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenInNewTab: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    showBack: Boolean = true,
    embedded: Boolean = false
) {
    val chrome = ChromeThemeTokens.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var query by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    val filtered = history.filter {
        query.isBlank() ||
            it.title.contains(query, true) ||
            it.url.contains(query, true)
    }
    val grouped = filtered.groupBy { formatDay(it.visitedAtMs) }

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
                    modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBack) {
                        SkinkTouchIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = chrome.iconTint,
                            onClick = onBack
                        )
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = "History",
                        style = MaterialTheme.typography.titleLarge,
                        color = chrome.primaryText,
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    if (history.isNotEmpty()) {
                        TextButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Clear", color = MaterialTheme.colorScheme.error) }
                    }
                }
                if (history.isNotEmpty()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search history", color = chrome.secondaryText) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = chrome.iconTint, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = chrome.iconTint, modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                    )
                }
                HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.55f))
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            when {
                history.isEmpty() -> SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No history yet",
                    message = "Sites you visit in normal tabs appear here. Private tabs never add history.",
                    modifier = Modifier.fillMaxSize()
                )
                filtered.isEmpty() -> SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No matching history",
                    message = "Try a different page title or address.",
                    primaryActionLabel = "Clear search",
                    onPrimaryAction = { query = "" },
                    modifier = Modifier.fillMaxSize()
                )
                else -> LazyColumn(
                    modifier = Modifier.widthIn(max = 960.dp).fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    grouped.forEach { (day, entries) ->
                        item(key = "day-card-$day") {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    day,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = chrome.omniboxFocusRing,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = chrome.activeTab,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(0.5.dp, chrome.tabDivider.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        entries.forEachIndexed { index, entry ->
                                            HistoryRow(
                                                entry = entry,
                                                onClick = { onOpenUrl(entry.url) },
                                                onOpenInNewTab = { onOpenInNewTab(entry.url) },
                                                onCopy = {
                                                    copyToClipboard(context, entry.url)
                                                    scope.launch { snackbarHostState.showSnackbar("Link copied") }
                                                },
                                                onShare = { shareText(context, entry.url, "Share link") },
                                                onRemove = { onRemoveHistory(entry.url) }
                                            )
                                            if (index < entries.lastIndex) {
                                                HorizontalDivider(
                                                    thickness = 1.dp,
                                                    color = chrome.tabDivider.copy(alpha = 0.35f),
                                                    modifier = Modifier.padding(horizontal = 12.dp)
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

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = chrome.activeTab,
            title = { Text("Clear history?", color = chrome.primaryText) },
            text = { Text("This removes all browsing history from Skink. Cookies and site data are not changed.", color = chrome.secondaryText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Clear history", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirm = false },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    onClick: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRemove: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    var showMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(chrome.omnibox),
            contentAlignment = Alignment.Center
        ) {
            SiteFavicon(url = entry.url, title = entry.title, size = 20.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.title.ifBlank { hostOf(entry.url) },
                style = MaterialTheme.typography.titleSmall,
                color = chrome.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${formatTime(entry.visitedAtMs)} · ${hostOf(entry.url)}",
                style = MaterialTheme.typography.bodySmall.tabular(),
                color = chrome.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            SkinkTouchIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "Actions for ${entry.title}",
                tint = chrome.iconTint,
                onClick = { showMenu = true }
            )
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text("Open in new tab") },
                    leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                    onClick = { showMenu = false; onOpenInNewTab() }
                )
                DropdownMenuItem(
                    text = { Text("Copy link") },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                    onClick = { showMenu = false; onCopy() }
                )
                DropdownMenuItem(
                    text = { Text("Share") },
                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                    onClick = { showMenu = false; onShare() }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Remove from history") },
                    leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                    onClick = { showMenu = false; onRemove() }
                )
            }
        }
    }
}
