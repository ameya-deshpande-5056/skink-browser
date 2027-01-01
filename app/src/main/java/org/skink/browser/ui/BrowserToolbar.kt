package org.skink.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import org.skink.browser.browser.TabUiState
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.ToolbarShortcut
import org.skink.browser.ui.adaptive.SkinkWindowInfo
import org.skink.browser.ui.components.SkinkDomainText
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.theme.SkinkElevation
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens

@Composable
fun BrowserToolbarContent(
    windowInfo: SkinkWindowInfo,
    activeTab: TabUiState?,
    isBookmarked: Boolean,
    tabCount: Int,
    settings: BrowserSettings,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onOpenEditor: () -> Unit,
    onReloadOrStop: () -> Unit,
    onHome: () -> Unit,
    onBookmark: () -> Unit,
    onDownloads: () -> Unit,
    onExtensions: () -> Unit,
    onTabs: () -> Unit,
    onShortcut: (ToolbarShortcut) -> Unit,
    onMore: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = SkinkSpacing.toolbarHeight).padding(horizontal = SkinkSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkinkTouchIconButton(
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = "Back",
        enabled = activeTab?.canGoBack == true,
        onClick = onBack
    )
    if (!windowInfo.isCompact) {
        SkinkTouchIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = "Forward",
            enabled = activeTab?.canGoForward == true,
            onClick = onForward
        )
    }
    Surface(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = SkinkSpacing.addressBarHeight)
            .clip(SkinkShapes.extraLarge)
            .clickable(onClick = onOpenEditor)
            .semantics { contentDescription = "Address and search bar" },
        shape = SkinkShapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = SkinkElevation.none
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SkinkSpacing.md, vertical = SkinkSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isInsecureHttp = activeTab?.url?.startsWith("http://") == true
            val isHttps = activeTab?.url?.startsWith("https://") == true
            val securityIcon = when {
                activeTab?.isPrivate == true -> Icons.Rounded.VisibilityOff
                isInsecureHttp -> Icons.Rounded.WarningAmber
                isHttps -> Icons.Rounded.Lock
                else -> Icons.Rounded.Search
            }
            val securityTint = when {
                isInsecureHttp -> SkinkThemeTokens.semantic.warning
                isHttps && activeTab?.isPrivate != true -> SkinkThemeTokens.semantic.secure
                activeTab?.isPrivate == true -> MaterialTheme.colorScheme.primary
                else -> SkinkThemeTokens.semantic.mutedText
            }
            Icon(
                imageVector = securityIcon,
                contentDescription = when {
                    activeTab?.isPrivate == true -> "Private tab"
                    isInsecureHttp -> "Not secure"
                    isHttps -> "Secure connection"
                    else -> "Search or enter address"
                },
                modifier = Modifier.size(SkinkSizes.iconXs),
                tint = securityTint
            )
            Spacer(Modifier.width(SkinkSpacing.sm)) // need import? Modifier.width extension? It's androidx.compose.foundation.layout.width; need import. Oops.
            SkinkDomainText(
                url = activeTab?.url.orEmpty(),
                modifier = Modifier.weight(1f)
            )
        }
    }
    SkinkTouchIconButton(
        icon = if (activeTab?.isLoading == true) Icons.Rounded.Close else Icons.Rounded.Refresh,
        contentDescription = if (activeTab?.isLoading == true) "Stop loading" else "Reload",
        onClick = onReloadOrStop
    )
    if (!windowInfo.isCompact) {
        SkinkTouchIconButton(
            icon = Icons.Rounded.Home,
            contentDescription = "Home",
            onClick = onHome
        )
        SkinkTouchIconButton(
            icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
            contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark page",
            onClick = onBookmark
        )
        SkinkTouchIconButton(
            icon = Icons.Rounded.Download,
            contentDescription = "Downloads",
            onClick = onDownloads
        )
        SkinkTouchIconButton(
            icon = Icons.Rounded.Extension,
            contentDescription = "Extensions",
            onClick = onExtensions
        )
    }
    val shortcutInfo: Pair<androidx.compose.ui.graphics.vector.ImageVector, String>? = when (settings.toolbarShortcut) {
        ToolbarShortcut.NONE -> null
        ToolbarShortcut.DOWNLOADS -> Icons.Rounded.Download to "Open downloads"
        ToolbarShortcut.BOOKMARKS -> Icons.Rounded.Bookmark to "Open bookmarks"
        ToolbarShortcut.TABS -> Icons.AutoMirrored.Rounded.Label to "Open tabs"
        ToolbarShortcut.EXTENSIONS -> Icons.Rounded.Extension to "Open extensions"
    }
    shortcutInfo?.let { (icon, description) ->
        SkinkTouchIconButton(
            icon = icon,
            contentDescription = description,
            onClick = { onShortcut(settings.toolbarShortcut) }
        )
    }
    Box(
        modifier = Modifier
            .sizeIn(minWidth = SkinkSpacing.touchTargetMin, minHeight = SkinkSpacing.touchTargetMin)
            .clickable(onClick = onTabs)
            .semantics { contentDescription = "Tabs, $tabCount open" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(SkinkSizes.iconMd)
                .border(SkinkSizes.activeBorder, MaterialTheme.colorScheme.onSurface, SkinkShapes.extraSmall),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tabCount.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
    SkinkTouchIconButton(
        icon = Icons.Rounded.MoreVert,
        contentDescription = "More options",
        onClick = onMore
    )
    }
}