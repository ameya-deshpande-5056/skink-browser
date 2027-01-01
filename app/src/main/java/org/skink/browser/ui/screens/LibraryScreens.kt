package org.skink.browser.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import kotlinx.coroutines.launch
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.HistoryEntry
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.components.SkinkMonogram
import org.skink.browser.ui.components.SkinkReadableWidth
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.components.formatDay
import org.skink.browser.ui.components.formatTime
import org.skink.browser.ui.components.hostOf
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens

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
    showBack: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var query by remember { mutableStateOf("") }
    val filtered = bookmarks.filter {
        query.isBlank() ||
            it.title.contains(query, true) ||
            it.url.contains(query, true)
    }

    SkinkFullScreenScaffold(
        title = "Bookmarks",
        onBack = onBack,
        showBack = showBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            if (onAddCurrentPage != null && canAddCurrentPage) {
                SkinkTouchIconButton(
                    icon = Icons.Rounded.BookmarkBorder,
                    contentDescription = "Bookmark current page",
                    onClick = onAddCurrentPage
                )
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (bookmarks.isNotEmpty()) {
                SkinkReadableWidth {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search bookmarks") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }
            }
            when {
                bookmarks.isEmpty() -> SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No bookmarks yet",
                    message = "Bookmark pages to keep them one tap away.",
                    modifier = Modifier.weight(1f)
                )
                filtered.isEmpty() -> SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No matching bookmarks",
                    message = "Try a different title or address.",
                    primaryActionLabel = "Clear search",
                    onPrimaryAction = { query = "" },
                    modifier = Modifier.weight(1f)
                )
                else -> SkinkReadableWidth(modifier = Modifier.weight(1f)) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(filtered, key = { it.url }) { bookmark ->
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
                            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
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
    var showMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = SkinkSpacing.lg, end = SkinkSpacing.xs, top = SkinkSpacing.sm, bottom = SkinkSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkinkMonogram(title = bookmark.title, url = bookmark.url)
        Spacer(Modifier.width(SkinkSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                bookmark.title.ifBlank { hostOf(bookmark.url) },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                bookmark.url,
                style = MaterialTheme.typography.bodySmall,
                color = SkinkThemeTokens.semantic.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            SkinkTouchIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "Actions for ${bookmark.title}",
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
    showBack: Boolean = true
) {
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

    SkinkFullScreenScaffold(
        title = "History",
        onBack = onBack,
        showBack = showBack,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        actions = {
            if (history.isNotEmpty()) {
                TextButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Clear") }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (history.isNotEmpty()) {
                SkinkReadableWidth {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search history") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }
            }
            when {
                history.isEmpty() -> SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No history yet",
                    message = "Sites you visit in normal tabs appear here. Private tabs never add history.",
                    modifier = Modifier.weight(1f)
                )
                filtered.isEmpty() -> SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No matching history",
                    message = "Try a different page title or address.",
                    primaryActionLabel = "Clear search",
                    onPrimaryAction = { query = "" },
                    modifier = Modifier.weight(1f)
                )
                else -> SkinkReadableWidth(modifier = Modifier.weight(1f)) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        grouped.forEach { (day, entries) ->
                            item(key = "day-$day") {
                                Text(
                                    day,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                                )
                            }
                            items(entries, key = { "${it.url}_${it.visitedAtMs}" }) { entry ->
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
                                HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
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
            title = { Text("Clear history?") },
            text = { Text("This removes all browsing history from Skink. Cookies and site data are not changed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearHistory()
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Clear history") }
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
    var showMenu by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = SkinkSpacing.lg, end = SkinkSpacing.xs, top = SkinkSpacing.sm, bottom = SkinkSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(SkinkSizes.monogramBox)
                .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.History,
                contentDescription = null,
                tint = SkinkThemeTokens.semantic.mutedText,
                modifier = Modifier.size(SkinkSizes.iconSm)
            )
        }
        Spacer(Modifier.width(SkinkSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                entry.title.ifBlank { hostOf(entry.url) },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${formatTime(entry.visitedAtMs)} · ${hostOf(entry.url)}",
                style = MaterialTheme.typography.bodySmall,
                color = SkinkThemeTokens.semantic.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            SkinkTouchIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "Actions for ${entry.title}",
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
