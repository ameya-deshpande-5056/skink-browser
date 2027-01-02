package org.skink.browser.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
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
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.skink.browser.browser.PageContextElement
import org.skink.browser.browser.TabUiState
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.HistoryEntry
import org.skink.browser.data.SavedTab
import org.skink.browser.data.SearchEngineEntry
import org.skink.browser.data.SiteSettingEntry
import org.skink.browser.data.StartShortcut
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.extensions.PendingExtensionPrompt
import org.skink.browser.ui.adaptive.SkinkDestination
import org.skink.browser.ui.adaptive.SkinkWindowInfo
import org.skink.browser.ui.components.SkinkDownloadStatusBadge
import org.skink.browser.ui.components.SkinkKeyValueRow
import org.skink.browser.ui.components.SkinkListRow
import org.skink.browser.ui.components.SkinkMonogram
import org.skink.browser.ui.components.SkinkProgressBar
import org.skink.browser.ui.components.SkinkSectionDivider
import org.skink.browser.ui.components.SkinkSectionHeader
import org.skink.browser.ui.components.SkinkSettingSwitchRow
import org.skink.browser.ui.components.SkinkStatusBadge
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.formatBytes
import org.skink.browser.ui.components.formatPercent
import org.skink.browser.ui.components.formatSpeed
import org.skink.browser.ui.components.hostOf
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.isTabletLayout
import org.skink.browser.ui.theme.SkinkElevation
import org.skink.browser.ui.theme.SkinkPillShape
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewTabPage(
    bookmarks: List<BookmarkEntry>,
    history: List<HistoryEntry>,
    recentlyClosed: List<SavedTab>,
    recentDownloads: List<DownloadRecord>,
    shortcuts: List<StartShortcut>,
    settings: BrowserSettings,
    isPrivate: Boolean,
    windowInfo: SkinkWindowInfo,
    onSearch: () -> Unit,
    onVoiceSearch: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenDownloads: () -> Unit,
    onReopen: (SavedTab) -> Unit,
    onEditShortcuts: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = SkinkSizes.readableContentMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = SkinkSpacing.xl, vertical = SkinkSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.lg)
        ) {
            Spacer(Modifier.height(20.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Skink",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }
                )
                if (isPrivate) {
                    SkinkStatusBadge(
                        label = "Private browsing",
                        icon = Icons.Rounded.VisibilityOff,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Full-width borderless 52.dp pill search bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(SkinkPillShape)
                    .clickable(onClick = onSearch)
                    .semantics { contentDescription = "Search or enter address" },
                shape = SkinkPillShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(start = 18.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = SkinkThemeTokens.semantic.mutedText
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (isPrivate) "Search privately or enter address" else "Search or enter address",
                        style = MaterialTheme.typography.bodyLarge,
                        color = SkinkThemeTokens.semantic.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    SkinkTouchIconButton(
                        icon = Icons.Rounded.Mic,
                        contentDescription = "Voice search",
                        onClick = onVoiceSearch
                    )
                }
            }

            val favourites = remember(shortcuts) { shortcuts }
            val frequentlyVisited = remember(history) {
                history.map { hostOf(it.url) }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(4)
            }
            val ntpBookmarks = remember(bookmarks) { bookmarks.take(4) }
            val ntpDownloads = remember(recentDownloads) { recentDownloads.take(3) }
            val ntpClosed = remember(recentlyClosed) { recentlyClosed.take(3) }

            val combinedTiles = remember(favourites, frequentlyVisited, settings.showStartPageShortcuts, settings.showNtpFrequentlyVisited) {
                buildList {
                    if (settings.showStartPageShortcuts) {
                        favourites.forEach { add(it.title to it.url) }
                    }
                    if (settings.showNtpFrequentlyVisited) {
                        frequentlyVisited.forEach { host ->
                            val url = "https://$host"
                            if (none { it.second.equals(url, ignoreCase = true) || hostOf(it.second).equals(host, ignoreCase = true) }) {
                                add(host to url)
                            }
                        }
                    }
                }.take(8)
            }

            val favouritesSection: @Composable () -> Unit = {
                if (combinedTiles.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkinkSectionHeader(
                            title = "Shortcuts",
                            actionLabel = if (settings.showStartPageShortcuts) "Edit" else null,
                            onAction = if (settings.showStartPageShortcuts) onEditShortcuts else null,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.none)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            combinedTiles.chunked(4).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { (label, url) ->
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(SkinkShapes.medium)
                                                .clickable { onOpenUrl(url) }
                                                .padding(vertical = 6.dp)
                                                .semantics { contentDescription = "Open $label" },
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                SkinkMonogram(title = label, url = url)
                                            }
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                    repeat(4 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val frequentSection: @Composable () -> Unit = {}

            val bookmarksSection: @Composable () -> Unit = {
                if (settings.showNtpBookmarks && ntpBookmarks.isNotEmpty()) {
                    Column {
                        SkinkSectionHeader(
                            title = "Bookmarks",
                            actionLabel = "All",
                            onAction = onOpenBookmarks,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.none)
                        )
                        ntpBookmarks.forEach { bookmark ->
                            SkinkListRow(
                                title = bookmark.title.ifBlank { hostOf(bookmark.url) },
                                subtitle = hostOf(bookmark.url),
                                leadingIcon = Icons.Rounded.Bookmark,
                                onClick = { onOpenUrl(bookmark.url) }
                            )
                        }
                    }
                }
            }

            val downloadsSection: @Composable () -> Unit = {
                if (settings.showNtpRecentDownloads && ntpDownloads.isNotEmpty()) {
                    Column {
                        SkinkSectionHeader(
                            title = "Recent downloads",
                            actionLabel = "All",
                            onAction = onOpenDownloads,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.none)
                        )
                        ntpDownloads.forEach { rec ->
                            val name = rec.displayName.ifBlank {
                                if (rec.targetPath.startsWith("content://")) "Downloaded file"
                                else File(rec.targetPath).name
                            }
                            val fraction = if (rec.totalBytes > 0) {
                                (rec.completedBytes.toFloat() / rec.totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onOpenDownloads)
                                    .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(SkinkSizes.iconSm),
                                        tint = SkinkThemeTokens.semantic.mutedText
                                    )
                                    Spacer(Modifier.width(SkinkSpacing.sm))
                                    Text(
                                        name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(SkinkSpacing.sm))
                                    SkinkDownloadStatusBadge(rec.status)
                                }
                                Spacer(Modifier.height(SkinkSpacing.xs))
                                if (rec.status.isActive) {
                                    SkinkProgressBar(progress = fraction)
                                    Spacer(Modifier.height(SkinkSpacing.xs))
                                }
                                Text(
                                    buildString {
                                        append(formatPercent(fraction))
                                        if (rec.status == org.skink.browser.downloads.DownloadStatus.DOWNLOADING) {
                                            append(" · ${formatSpeed(rec.speedBytesPerSec)}")
                                        } else if (rec.totalBytes > 0) {
                                            append(" · ${formatBytes(rec.totalBytes)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                        }
                    }
                }
            }

            val closedSection: @Composable () -> Unit = {
                if (settings.showNtpRecentlyClosed && ntpClosed.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SkinkSectionHeader(
                            title = "Recently closed",
                            modifier = Modifier.padding(horizontal = SkinkSpacing.none)
                        )
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                ntpClosed.forEachIndexed { index, saved ->
                                    SkinkListRow(
                                        title = saved.title.ifBlank { hostOf(saved.url) },
                                        subtitle = hostOf(saved.url),
                                        leadingIcon = Icons.Rounded.History,
                                        onClick = { onReopen(saved) }
                                    )
                                    if (index < ntpClosed.lastIndex) {
                                        HorizontalDivider(
                                            thickness = 1.dp,
                                            color = SkinkThemeTokens.semantic.divider,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (windowInfo.isExpandedWidth) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.xl)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SkinkSpacing.lg)
                    ) {
                        favouritesSection()
                        frequentSection()
                        closedSection()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(SkinkSpacing.lg)
                    ) {
                        downloadsSection()
                        bookmarksSection()
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(SkinkSpacing.lg)) {
                    favouritesSection()
                    frequentSection()
                    downloadsSection()
                    bookmarksSection()
                    closedSection()
                }
            }

            if (!settings.showStartPageShortcuts &&
                (!settings.showNtpFrequentlyVisited || frequentlyVisited.isEmpty()) &&
                (!settings.showNtpBookmarks || ntpBookmarks.isEmpty()) &&
                (!settings.showNtpRecentDownloads || ntpDownloads.isEmpty()) &&
                (!settings.showNtpRecentlyClosed || ntpClosed.isEmpty())
            ) {
                Text(
                    "New tab page sections are hidden. Change them in Settings > General.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun AddressSuggestionPanel(
    query: String,
    suggestions: List<String>,
    historyMatches: List<HistoryEntry>,
    bookmarkMatches: List<BookmarkEntry>,
    clipboardUrl: String?,
    searchEngines: List<SearchEngineEntry>,
    currentTemplate: String,
    onSelectEngine: (SearchEngineEntry) -> Unit,
    onOpenUrl: (String) -> Unit,
    onSearchQuery: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = SkinkSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = SkinkSizes.sheetMaxWidth)
                    .fillMaxWidth()
            ) {
                if (!clipboardUrl.isNullOrBlank() && query.isBlank()) {
                    SuggestionHeader("Clipboard")
                    SuggestionRow(
                        title = "Paste and go",
                        subtitle = clipboardUrl,
                        icon = Icons.Rounded.ContentCopy,
                        onClick = { onDismiss(); onOpenUrl(clipboardUrl) }
                    )
                }

                if (searchEngines.isNotEmpty()) {
                    SuggestionHeader("Search with")
                    FlowRow(
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                        horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                    ) {
                        searchEngines.forEach { engine ->
                            val selected = currentTemplate == engine.template
                            Surface(
                                shape = SkinkPillShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .clip(SkinkPillShape)
                                    .clickable { onSelectEngine(engine) }
                                    .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) {
                                Text(
                                    text = engine.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                                )
                            }
                        }
                    }
                }

                if (query.isNotBlank()) {
                    SuggestionHeader("Search")
                    val currentEngine = searchEngines.firstOrNull { it.template == currentTemplate }?.name
                    SuggestionRow(
                        title = "Search for \"$query\"",
                        subtitle = currentEngine?.let { "With $it" } ?: "With your search engine",
                        icon = Icons.Rounded.Search,
                        onClick = { onDismiss(); onSearchQuery(query) }
                    )
                }

                if (suggestions.isNotEmpty()) {
                    SuggestionHeader("Suggestions")
                    suggestions.forEach { suggestion ->
                        SuggestionRow(
                            title = suggestion,
                            subtitle = null,
                            icon = Icons.Rounded.Search,
                            onClick = { onDismiss(); onSearchQuery(suggestion) }
                        )
                    }
                }

                if (bookmarkMatches.isNotEmpty()) {
                    SuggestionHeader("Bookmarks")
                    bookmarkMatches.forEach { bookmark ->
                        SuggestionRow(
                            title = bookmark.title.ifBlank { hostOf(bookmark.url) },
                            subtitle = bookmark.url,
                            icon = Icons.Rounded.Bookmark,
                            onClick = { onDismiss(); onOpenUrl(bookmark.url) }
                        )
                    }
                }

                if (historyMatches.isNotEmpty()) {
                    SuggestionHeader("History")
                    historyMatches.forEach { entry ->
                        SuggestionRow(
                            title = entry.title.ifBlank { hostOf(entry.url) },
                            subtitle = entry.url,
                            icon = Icons.Rounded.History,
                            onClick = { onDismiss(); onOpenUrl(entry.url) }
                        )
                    }
                }

                if (query.isBlank() && clipboardUrl.isNullOrBlank() && suggestions.isEmpty()) {
                    Text(
                        text = "Type to search or enter an address. Search suggestions come from your search engine.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(SkinkSpacing.lg)
                    )
                }
            }
        }
    }
}

@Composable
private fun SuggestionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = SkinkThemeTokens.semantic.mutedText,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
            .semantics { heading() }
    )
}

@Composable
private fun SuggestionRow(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            .clickable(onClick = onClick)
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(SkinkSizes.iconSm),
            tint = SkinkThemeTokens.semantic.mutedText
        )
        Spacer(Modifier.width(SkinkSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun FindInPageBar(
    query: TextFieldState,
    currentIndex: Int,
    totalMatches: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = SkinkSpacing.md, vertical = SkinkSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            state = query,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = MaterialTheme.typography.bodyMedium.fontSize),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f).semantics { contentDescription = "Find in page" },
            decorator = { inner ->
                if (query.text.isEmpty()) {
                    Text("Find in page", color = SkinkThemeTokens.semantic.mutedText, style = MaterialTheme.typography.bodyMedium)
                }
                inner()
            }
        )
        Text(
            text = if (totalMatches > 0) "${currentIndex.coerceAtLeast(1)}/$totalMatches" else "0/0",
            style = MaterialTheme.typography.labelSmall,
            color = SkinkThemeTokens.semantic.mutedText,
            modifier = Modifier.padding(horizontal = SkinkSpacing.sm)
        )
        TextButton(onClick = onPrevious, enabled = totalMatches > 0, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) {
            Text("Previous")
        }
        TextButton(onClick = onNext, enabled = totalMatches > 0, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) {
            Text("Next")
        }
        SkinkTouchIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Close find bar",
            onClick = onClose
        )
    }
}

@Composable
fun BrowserMenuContent(
    isBookmarked: Boolean,
    hasPage: Boolean,
    desktopMode: Boolean,
    downloadCount: Int,
    bookmarkCount: Int,
    extensionCount: Int,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenDestination: (SkinkDestination) -> Unit,
    onOpenReadingList: () -> Unit,
    onOpenPasswords: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShare: () -> Unit,
    onFindInPage: () -> Unit,
    onToggleDesktop: () -> Unit,
    onSaveSiteOffline: () -> Unit,
    onAddReadingList: () -> Unit,
    onReaderView: () -> Unit,
    onTranslate: () -> Unit,
    onSavePdf: () -> Unit,
    onPrint: () -> Unit,
    onAddHomeScreen: () -> Unit,
    onPageInfo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = SkinkSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = SkinkSizes.sheetMaxWidth)
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.sm, vertical = SkinkSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
            ) {
                QuickActionTile(
                    icon = Icons.Rounded.Add,
                    label = "New tab",
                    onClick = onNewTab,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.VisibilityOff,
                    label = "Private",
                    onClick = onNewPrivateTab,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.Download,
                    label = "Downloads",
                    onClick = { onOpenDestination(SkinkDestination.DOWNLOADS) },
                    badge = downloadCount.takeIf { it > 0 }?.toString(),
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Rounded.Bookmark,
                    label = "Bookmarks",
                    onClick = { onOpenDestination(SkinkDestination.BOOKMARKS) },
                    badge = bookmarkCount.takeIf { it > 0 }?.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
            SkinkSectionDivider()

            SkinkSectionHeader("Page")
            MenuRow(
                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                label = if (isBookmarked) "Remove bookmark" else "Bookmark page",
                enabled = hasPage,
                onClick = onToggleBookmark
            )
            MenuRow(Icons.Rounded.Share, "Share", enabled = hasPage, onClick = onShare)
            MenuRow(Icons.Rounded.FindInPage, "Find in page", enabled = hasPage, onClick = onFindInPage)
            MenuRow(
                icon = Icons.Rounded.DesktopWindows,
                label = if (desktopMode) "Mobile site" else "Desktop site",
                enabled = hasPage,
                onClick = onToggleDesktop
            )
            MenuRow(Icons.AutoMirrored.Rounded.MenuBook, "Reader view", enabled = hasPage, onClick = onReaderView)
            MenuRow(Icons.Rounded.Translate, "Translate page", enabled = hasPage, onClick = onTranslate)
            MenuRow(Icons.AutoMirrored.Rounded.MenuBook, "Add to reading list", enabled = hasPage, onClick = onAddReadingList)
            MenuRow(Icons.Rounded.Download, "Save site offline", enabled = hasPage, onClick = onSaveSiteOffline)
            MenuRow(Icons.Rounded.PictureAsPdf, "Save as PDF", enabled = hasPage, onClick = onSavePdf)
            MenuRow(Icons.Rounded.Print, "Print", enabled = hasPage, onClick = onPrint)
            MenuRow(Icons.Rounded.Home, "Add to home screen", enabled = hasPage, onClick = onAddHomeScreen)
            MenuRow(Icons.Rounded.Info, "Page information", enabled = hasPage, onClick = onPageInfo)

            SkinkSectionDivider()
            SkinkSectionHeader("Library")
            MenuRow(Icons.Rounded.Download, "Downloads", trailing = downloadCount.takeIf { it > 0 }?.toString(), onClick = {
                onOpenDestination(SkinkDestination.DOWNLOADS)
            })
            MenuRow(Icons.Rounded.Bookmark, "Bookmarks", trailing = bookmarkCount.takeIf { it > 0 }?.toString(), onClick = {
                onOpenDestination(SkinkDestination.BOOKMARKS)
            })
            MenuRow(Icons.Rounded.History, "History", onClick = { onOpenDestination(SkinkDestination.HISTORY) })
            MenuRow(Icons.AutoMirrored.Rounded.MenuBook, "Reading list", onClick = onOpenReadingList)
            MenuRow(Icons.Rounded.Extension, "Extensions", trailing = extensionCount.takeIf { it > 0 }?.toString(), onClick = {
                onOpenDestination(SkinkDestination.EXTENSIONS)
            })
            MenuRow(Icons.Rounded.Lock, "Passwords", onClick = onOpenPasswords)

            SkinkSectionDivider()
            MenuRow(Icons.Rounded.Settings, "Settings", onClick = { onOpenDestination(SkinkDestination.SETTINGS) })
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null
) {
    Column(
        modifier = modifier
            .clip(SkinkShapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = SkinkSpacing.sm)
            .sizeIn(minHeight = SkinkSpacing.touchTargetMin),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .size(SkinkSizes.iconTile)
                    .clip(SkinkShapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(SkinkSizes.iconMd))
            }
            if (badge != null) {
                Text(
                    badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .clip(SkinkPillShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = SkinkSpacing.xs)
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    trailing: String? = null,
    onClick: () -> Unit
) {
    val contentColor = if (enabled) MaterialTheme.colorScheme.onSurface else SkinkThemeTokens.semantic.mutedText
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(SkinkSizes.iconSm),
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else SkinkThemeTokens.semantic.mutedText
        )
        Spacer(Modifier.width(SkinkSpacing.md))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = contentColor, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = SkinkThemeTokens.semantic.mutedText)
        }
    }
}

@Composable
fun PageInfoContent(
    tab: TabUiState?,
    siteSetting: SiteSettingEntry?,
    effectiveBlockAutoplay: Boolean,
    effectiveTrackingProtection: Boolean,
    onToggleDesktopMode: () -> Unit,
    onCopyUrl: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = SkinkSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = SkinkSizes.sheetMaxWidth)
                .fillMaxWidth()
                .padding(horizontal = SkinkSpacing.lg)
        ) {
            val url = tab?.url.orEmpty()
            val secure = url.startsWith("https://")
            val insecure = url.startsWith("http://")
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = SkinkSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icon = when {
                    tab?.isPrivate == true -> Icons.Rounded.VisibilityOff
                    insecure -> Icons.Rounded.WarningAmber
                    secure -> Icons.Rounded.Lock
                    else -> Icons.Rounded.Info
                }
                val tint = when {
                    insecure -> SkinkThemeTokens.semantic.warning
                    secure && tab?.isPrivate != true -> SkinkThemeTokens.semantic.secure
                    else -> MaterialTheme.colorScheme.primary
                }
                Surface(
                    shape = SkinkPillShape,
                    color = tint.copy(alpha = 0.14f),
                    modifier = Modifier.size(SkinkSizes.iconTileLarge)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(SkinkSizes.iconMd))
                    }
                }
                Spacer(Modifier.width(SkinkSpacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            tab?.isPrivate == true && insecure -> "Private tab · Not secure"
                            tab?.isPrivate == true -> "Private tab · Encrypted"
                            insecure -> "Not secure"
                            secure -> "Connection is secure"
                            else -> "Page information"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = when {
                            insecure -> "Traffic to this site is not encrypted."
                            secure -> "This site uses HTTPS."
                            else -> "No connection details are available."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText
                    )
                }
            }
            SkinkSectionDivider()
            SkinkKeyValueRow("Page title", tab?.title?.ifBlank { "Untitled" } ?: "No page")
            SkinkKeyValueRow("Address", url.ifBlank { "about:blank" })
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
            ) {
                OutlinedButton(
                    onClick = onCopyUrl,
                    enabled = url.isNotBlank(),
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(SkinkSizes.iconSm))
                    Spacer(Modifier.width(SkinkSpacing.xs))
                    Text("Copy address")
                }
            }
            SkinkSectionDivider()
            Text(
                "Site settings",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
            )
            SkinkSettingSwitchRow(
                title = "Desktop site",
                subtitle = "Ask this site for its desktop layout",
                checked = tab?.desktopMode == true,
                onCheckedChange = { onToggleDesktopMode() }
            )
            SkinkKeyValueRow(
                "Autoplay",
                if (effectiveBlockAutoplay) "Blocked on this site" else "Allowed on this site"
            )
            SkinkKeyValueRow(
                "Tracking protection",
                if (effectiveTrackingProtection) "Enabled for this site" else "Off for this site"
            )
            if (tab?.isPrivate == true) {
                SkinkSectionDivider()
                Text(
                    "Private tabs do not save history, cookies, or site data after you close them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    modifier = Modifier.padding(SkinkSpacing.lg)
                )
            }
            if (siteSetting == null) {
                Text(
                    "No custom site rules are saved for this page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
                )
            }
        }
    }
}

@Composable
fun PageContextMenuContent(
    element: PageContextElement,
    onOpenInCurrentTab: (String) -> Unit,
    onOpenInNewTab: (String, Boolean) -> Unit,
    onDownloadUrl: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onInspectLink: (PageContextElement) -> Unit = {},
    onReportUnsupported: () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = SkinkSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = SkinkSizes.sheetMaxWidth)
                .fillMaxWidth()
        ) {
            val header = when {
                element.linkText.isNotBlank() -> element.linkText
                element.linkUri.isNotBlank() -> element.linkUri
                element.altText.isNotBlank() -> element.altText
                element.srcUri.isNotBlank() -> element.srcUri
                element.title.isNotBlank() -> element.title
                else -> "Page item"
            }
            Text(
                text = header,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md)
            )
            SkinkSectionDivider()
            if (element.linkUri.isNotBlank() && element.linkUri != element.baseUri) {
                MenuRow(Icons.Rounded.Link, "Open link", onClick = { onOpenInCurrentTab(element.linkUri) })
                MenuRow(Icons.Rounded.Add, "Open in new tab", onClick = { onOpenInNewTab(element.linkUri, false) })
                MenuRow(Icons.Rounded.VisibilityOff, "Open in private tab", onClick = { onOpenInNewTab(element.linkUri, true) })
                MenuRow(Icons.Rounded.Download, "Download link", onClick = { onDownloadUrl(element.linkUri) })
                MenuRow(Icons.Rounded.ContentCopy, "Copy link address", onClick = { onCopyText(element.linkUri) })
                MenuRow(Icons.Rounded.Share, "Share link", onClick = { onShareText(element.linkUri) })
                MenuRow(Icons.Rounded.Link, "Link information", onClick = { onInspectLink(element) })
            }
            if (element.srcUri.isNotBlank()) {
                val isImage = element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_IMAGE
                val isVideo = element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_VIDEO
                val isAudio = element.type == GeckoSession.ContentDelegate.ContextElement.TYPE_AUDIO
                if (element.srcUri != element.linkUri) {
                    val mediaLabel = when {
                        isImage -> "image"
                        isVideo -> "video"
                        isAudio -> "audio"
                        else -> "file"
                    }
                    MenuRow(Icons.Rounded.Add, "Open $mediaLabel in new tab", onClick = { onOpenInNewTab(element.srcUri, false) })
                    MenuRow(Icons.Rounded.VisibilityOff, "Open $mediaLabel in private tab", onClick = { onOpenInNewTab(element.srcUri, true) })
                    MenuRow(Icons.Rounded.Download, "Save $mediaLabel", onClick = { onDownloadUrl(element.srcUri) })
                    MenuRow(Icons.Rounded.ContentCopy, "Copy $mediaLabel address", onClick = { onCopyText(element.srcUri) })
                    MenuRow(Icons.Rounded.Share, "Share $mediaLabel link", onClick = { onShareText(element.srcUri) })
                    MenuRow(Icons.Rounded.Link, "Inspect $mediaLabel link", onClick = { onInspectLink(element) })
                }
            }
            if (element.linkText.isNotBlank() && element.linkText != element.linkUri) {
                MenuRow(Icons.Rounded.ContentCopy, "Copy link text", onClick = { onCopyText(element.linkText) })
            }
            if (element.linkUri.isBlank() && element.srcUri.isBlank()) {
                Text(
                    "No link or media is under this point. Use the browser menu for page actions such as share, find in page, or save page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    modifier = Modifier.padding(SkinkSpacing.lg)
                )
            }
            if (element.linkUri.isBlank() && element.srcUri.isBlank() || element.linkUri == element.baseUri && element.srcUri.isBlank()) {
                MenuRow(
                    Icons.Rounded.Link,
                    "Report unsupported page action",
                    onClick = onReportUnsupported
                )
            }
        }
    }
}

fun humanPermission(permission: String): String {
    val lower = permission.lowercase()
    return when {
        permission == "<all_urls>" || permission == "*://*/*" ->
            "Read and change data on all websites"
        lower.contains("://") -> "Access data on $permission"
        lower == "tabs" -> "Read your open tabs and their addresses"
        lower == "storage" -> "Store extension data on this device"
        lower == "activetab" -> "Access the current tab after you click the extension"
        lower == "webrequest" || lower == "webrequestblocking" -> "Observe or block network requests"
        lower == "declarativenetrequest" -> "Filter or modify network requests"
        lower == "scripting" -> "Run scripts on websites"
        lower == "cookies" -> "Read and change cookies"
        lower == "history" -> "Read and change your browsing history"
        lower == "bookmarks" -> "Read and change bookmarks"
        lower == "downloads" -> "Manage downloads"
        lower == "notifications" -> "Show notifications"
        lower == "clipboardread" || lower == "clipboardwrite" -> "Read or change the clipboard"
        lower == "nativemessaging" -> "Exchange messages with other apps"
        lower == "alarms" -> "Schedule background work"
        lower == "contextmenus" -> "Add browser menu items"
        lower == "management" -> "Manage extensions"
        lower == "privacy" -> "Read and change privacy settings"
        lower == "proxy" -> "Control proxy settings"
        lower == "sessions" -> "Read recently closed tabs"
        lower == "topsites" -> "Read frequently visited sites"
        lower == "webnavigation" -> "Read browsing navigation"
        lower == "unlimitedstorage" -> "Store large amounts of extension data"
        lower == "idle" -> "Know when the device is idle"
        lower == "menus" -> "Add browser menu items"
        lower == "theme" -> "Change the browser theme"
        else -> permission.replace('_', ' ').replaceFirstChar { it.uppercase() }
    }
}

private fun isSensitivePermission(permission: String): Boolean {
    val lower = permission.lowercase()
    return permission == "<all_urls>" || permission == "*://*/*" ||
        lower in setOf("tabs", "cookies", "history", "downloads", "webrequest", "webrequestblocking", "proxy", "management", "clipboardread", "scripting")
}

@Composable
fun ExtensionInstallDialog(
    prompt: PendingExtensionPrompt
) {
    val chrome = ChromeThemeTokens.colors
    val required = prompt.requiredPermissions.ifEmpty {
        prompt.permissions.filterNot { it in prompt.requiredOrigins || it.contains("://") }
    }
    val origins = prompt.requiredOrigins.ifEmpty { prompt.permissions.filter { it.contains("://") } }
    Dialog(
        onDismissRequest = { prompt.onDecision(false) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(SkinkSpacing.lg)
                .widthIn(max = SkinkSizes.dialogMaxWidth)
                .fillMaxWidth()
                .heightIn(max = SkinkSizes.dialogMaxHeight),
            shape = RoundedCornerShape(24.dp),
            color = chrome.activeTab,
            tonalElevation = SkinkElevation.bar
        ) {
            Column(modifier = Modifier.padding(24.dp).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(chrome.omnibox),
                        contentAlignment = Alignment.Center
                    ) {
                        val promptIcon = prompt.icon
                        if (promptIcon != null && !promptIcon.isRecycled) {
                            Image(
                                bitmap = promptIcon.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(30.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = chrome.omniboxFocusRing,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Add extension", style = MaterialTheme.typography.labelMedium, color = chrome.secondaryText)
                        Text(
                            prompt.extensionName.ifBlank { prompt.title },
                            style = MaterialTheme.typography.titleLarge,
                            color = chrome.primaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val meta = listOfNotNull(
                            prompt.developer.takeIf { it.isNotBlank() }?.let { "By $it" },
                            prompt.version.takeIf { it.isNotBlank() }?.let { "v$it" }
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = chrome.secondaryText)
                        }
                    }
                }
                if (prompt.description.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(prompt.description, style = MaterialTheme.typography.bodyMedium, color = chrome.primaryText)
                }
                Spacer(Modifier.height(12.dp))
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
                            "Only add extensions you trust. Extensions can read or change data on the sites you visit.",
                            style = MaterialTheme.typography.bodySmall,
                            color = chrome.primaryText
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Permissions requested", style = MaterialTheme.typography.titleSmall, color = chrome.omniboxFocusRing)
                Spacer(Modifier.height(6.dp))
                if (required.isEmpty() && origins.isEmpty() && prompt.optionalPermissions.isEmpty()) {
                    Text("This extension requests no special permissions.", style = MaterialTheme.typography.bodyMedium, color = chrome.primaryText)
                }
                (required + origins).distinct().forEach { permission ->
                    PermissionRow(permission)
                }
                if (prompt.optionalPermissions.isNotEmpty() || prompt.optionalOrigins.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Optional permissions", style = MaterialTheme.typography.titleSmall, color = chrome.omniboxFocusRing)
                    Text(
                        "The extension can ask for these later. You can deny them when asked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = chrome.secondaryText
                    )
                    Spacer(Modifier.height(4.dp))
                    (prompt.optionalPermissions + prompt.optionalOrigins).distinct().forEach { permission ->
                        PermissionRow(permission)
                    }
                }
                if (prompt.dataCollectionPermissions.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Data collection", style = MaterialTheme.typography.titleSmall, color = chrome.omniboxFocusRing)
                    prompt.dataCollectionPermissions.forEach { entry ->
                        Text(
                            humanPermission(entry),
                            style = MaterialTheme.typography.bodyMedium,
                            color = chrome.primaryText,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = { prompt.onDecision(false) },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { prompt.onDecision(true) },
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Install") }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(permission: String) {
    val chrome = ChromeThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (isSensitivePermission(permission)) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (isSensitivePermission(permission)) SkinkThemeTokens.semantic.warning else SkinkThemeTokens.semantic.secure,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(humanPermission(permission), style = MaterialTheme.typography.bodyMedium, color = chrome.primaryText)
            if (humanPermission(permission) != permission) {
                Text(permission, style = MaterialTheme.typography.labelSmall, color = chrome.secondaryText)
            }
        }
    }
}

@Composable
fun ExtensionPopupDialog(
    title: String,
    session: GeckoSession,
    onClose: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onClose)
        ) {
            val isTablet = isTabletLayout(maxWidth)
            Surface(
                modifier = if (isTablet) {
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 60.dp, end = 12.dp, bottom = 16.dp)
                        .widthIn(max = SkinkSizes.popupWidth)
                        .fillMaxWidth()
                        .heightIn(min = SkinkSizes.popupMinHeight, max = SkinkSizes.popupMaxHeight)
                        .border(1.dp, chrome.tabDivider, RoundedCornerShape(16.dp))
                        .clickable(enabled = false) {}
                } else {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 560.dp)
                        .clickable(enabled = false) {}
                },
                shape = if (isTablet) RoundedCornerShape(16.dp) else RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = chrome.activeTab,
                tonalElevation = SkinkElevation.bar
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (!isTablet) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp, bottom = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(chrome.tabDivider)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(start = 12.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(chrome.omnibox),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = chrome.omniboxFocusRing,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = title.ifBlank { "Extension" },
                            style = MaterialTheme.typography.titleMedium,
                            color = chrome.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        SkinkTouchIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close extension popup",
                            tint = chrome.iconTint,
                            onClick = onClose
                        )
                    }
                    HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.5f))
                    AndroidView(
                        factory = { ctx -> GeckoView(ctx).apply { setSession(session) } },
                        update = { view ->
                            if (view.session !== session) {
                                if (view.session != null) view.releaseSession()
                                view.setSession(session)
                            }
                        },
                        onRelease = { view ->
                            if (view.session != null) view.releaseSession()
                        },
                        modifier = Modifier.fillMaxWidth().weight(1f)
                    )
                }
            }
        }
    }
}
