package org.skink.browser.ui

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.skink.browser.browser.TabUiState
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.HttpsOnlyOption
import org.skink.browser.data.ToolbarShortcut
import org.skink.browser.extensions.ExtensionActionItem
import org.skink.browser.ui.adaptive.SkinkWindowInfo
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.SkinkThemeTokens

private val ExpandedToolbarHeight: Dp = 46.dp
private val CompactToolbarHeight: Dp = 56.dp
private val CompactLandscapeToolbarHeight: Dp = 44.dp
private val ExpandedOmniboxHeight: Dp = 34.dp
private val CompactOmniboxHeight: Dp = 40.dp
private val CompactLandscapeOmniboxHeight: Dp = 34.dp
private val ExpandedIconButtonSize: Dp = 32.dp
private val ExpandedIconSize: Dp = 18.dp
private val CompactIconSize: Dp = 20.dp
private val TabBadgeBoxSize: Dp = 24.dp
private val TabBadgeBorderWidth: Dp = 1.5.dp
private val TabBadgeCornerRadius: Dp = 6.dp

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
    onMore: () -> Unit,
    extActions: List<ExtensionActionItem> = emptyList(),
    onTriggerExtensionAction: (ExtensionActionItem) -> Unit = {},
    isOmniboxFocused: Boolean = false,
    isCompactLandscape: Boolean = false
) {
    val chrome = ChromeThemeTokens.colors
    val isExpanded = !windowInfo.isCompact
    val compactSlim = !isExpanded && isCompactLandscape
    val toolbarHeight = when {
        isExpanded -> ExpandedToolbarHeight
        compactSlim -> CompactLandscapeToolbarHeight
        else -> CompactToolbarHeight
    }
    val omniboxHeight = when {
        isExpanded -> ExpandedOmniboxHeight
        compactSlim -> CompactLandscapeOmniboxHeight
        else -> CompactOmniboxHeight
    }
    val iconSize = if (isExpanded || compactSlim) ExpandedIconSize else CompactIconSize
    val httpsOnlyActive = when (settings.httpsOnly) {
        HttpsOnlyOption.ALL -> true
        HttpsOnlyOption.PRIVATE_ONLY -> activeTab?.isPrivate == true
        HttpsOnlyOption.OFF -> false
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(toolbarHeight)
            .background(chrome.toolbar)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ToolbarCircleIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            enabled = activeTab?.canGoBack == true,
            isExpanded = isExpanded || compactSlim,
            iconSize = iconSize,
            onClick = onBack
        )
        if (isExpanded) {
            ToolbarCircleIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Forward",
                enabled = activeTab?.canGoForward == true,
                isExpanded = true,
                iconSize = ExpandedIconSize,
                onClick = onForward
            )
            ToolbarCircleIconButton(
                icon = if (activeTab?.isLoading == true) Icons.Rounded.Close else Icons.Rounded.Refresh,
                contentDescription = if (activeTab?.isLoading == true) "Stop loading" else "Reload",
                enabled = true,
                isExpanded = true,
                iconSize = ExpandedIconSize,
                onClick = onReloadOrStop
            )
        }

        // Pill Omnibox
        Surface(
            modifier = Modifier
                .weight(1f)
                .height(omniboxHeight)
                .clip(CircleShape)
                .then(
                    if (isOmniboxFocused) {
                        Modifier.border(1.5.dp, chrome.omniboxFocusRing, CircleShape)
                    } else {
                        Modifier
                    }
                )
                .clickable(onClick = onOpenEditor)
                .semantics { contentDescription = "Address and search bar" },
            shape = CircleShape,
            color = chrome.omnibox,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val url = activeTab?.url.orEmpty()
                val isInsecureHttp = url.startsWith("http://")
                val isHttps = url.startsWith("https://")
                val isPrivate = activeTab?.isPrivate == true
                val securityIcon = when {
                    isPrivate -> Icons.Rounded.VisibilityOff
                    isInsecureHttp -> Icons.Rounded.WarningAmber
                    isHttps && httpsOnlyActive -> Icons.Rounded.Https
                    isHttps -> Icons.Rounded.Lock
                    else -> Icons.Rounded.Search
                }
                val securityTint = when {
                    isInsecureHttp -> SkinkThemeTokens.semantic.warning
                    isPrivate -> chrome.omniboxFocusRing
                    isHttps -> chrome.iconTint
                    else -> chrome.secondaryText
                }
                Icon(
                    imageVector = securityIcon,
                    contentDescription = when {
                        isPrivate -> "Private tab"
                        isInsecureHttp -> "Not secure"
                        isHttps && httpsOnlyActive -> "HTTPS-Only secure connection"
                        isHttps -> "Secure connection"
                        else -> "Search or enter address"
                    },
                    modifier = Modifier.size(16.dp),
                    tint = securityTint
                )
                Spacer(Modifier.width(8.dp))
                ChromeOmniboxDomainText(
                    url = url,
                    primaryColor = chrome.primaryText,
                    secondaryColor = chrome.secondaryText,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (!isExpanded) {
            extActions.take(3).forEach { act ->
                ExtensionToolbarBadgeButton(
                    action = act,
                    onClick = { onTriggerExtensionAction(act) }
                )
            }
            ToolbarCircleIconButton(
                icon = if (activeTab?.isLoading == true) Icons.Rounded.Close else Icons.Rounded.Refresh,
                contentDescription = if (activeTab?.isLoading == true) "Stop loading" else "Reload",
                enabled = true,
                isExpanded = compactSlim,
                iconSize = iconSize,
                onClick = onReloadOrStop
            )
        } else {
            // Pinned extension action icons on expanded/tablet toolbar.
            extActions.take(4).forEach { act ->
                ExtensionToolbarBadgeButton(
                    action = act,
                    onClick = { onTriggerExtensionAction(act) }
                )
            }
            ToolbarCircleIconButton(
                icon = Icons.Rounded.Home,
                contentDescription = "Home",
                enabled = true,
                isExpanded = true,
                iconSize = ExpandedIconSize,
                onClick = onHome
            )
            ToolbarCircleIconButton(
                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = if (isBookmarked) "Remove bookmark" else "Bookmark page",
                enabled = true,
                isExpanded = true,
                iconSize = ExpandedIconSize,
                tint = if (isBookmarked) chrome.omniboxFocusRing else null,
                onClick = onBookmark
            )
            ToolbarCircleIconButton(
                icon = Icons.Rounded.Download,
                contentDescription = "Downloads",
                enabled = true,
                isExpanded = true,
                iconSize = ExpandedIconSize,
                onClick = onDownloads
            )
            ToolbarCircleIconButton(
                icon = Icons.Rounded.Extension,
                contentDescription = "Extensions",
                enabled = true,
                isExpanded = true,
                iconSize = ExpandedIconSize,
                onClick = onExtensions
            )
        }

        val shortcutInfo: Pair<ImageVector, String>? = when (settings.toolbarShortcut) {
            ToolbarShortcut.NONE -> null
            ToolbarShortcut.DOWNLOADS -> Icons.Rounded.Download to "Open downloads"
            ToolbarShortcut.BOOKMARKS -> Icons.Rounded.Bookmark to "Open bookmarks"
            ToolbarShortcut.TABS -> Icons.AutoMirrored.Rounded.Label to "Open tabs"
            ToolbarShortcut.EXTENSIONS -> Icons.Rounded.Extension to "Open extensions"
        }
        shortcutInfo?.let { (icon, description) ->
            ToolbarCircleIconButton(
                icon = icon,
                contentDescription = description,
                enabled = true,
                isExpanded = isExpanded,
                iconSize = iconSize,
                onClick = { onShortcut(settings.toolbarShortcut) }
            )
        }

        // Rounded-square tab-switcher badge showing live open-tab count.
        val tabBadgeLabel = if (tabCount > 99) ":D" else tabCount.toString()
        Box(
            modifier = Modifier
                .sizeIn(
                    minWidth = if (isExpanded) ExpandedIconButtonSize else 40.dp,
                    minHeight = if (isExpanded) ExpandedIconButtonSize else 44.dp
                )
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, radius = 20.dp),
                    role = Role.Button,
                    onClick = onTabs
                )
                .semantics { contentDescription = "Tabs, $tabCount open" },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(TabBadgeBoxSize)
                    .border(
                        width = TabBadgeBorderWidth,
                        color = chrome.iconTint,
                        shape = RoundedCornerShape(TabBadgeCornerRadius)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tabBadgeLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 12.sp
                    ),
                    color = chrome.iconTint,
                    maxLines = 1
                )
            }
        }

        ToolbarCircleIconButton(
            icon = Icons.Rounded.MoreVert,
            contentDescription = "More options",
            enabled = true,
            isExpanded = isExpanded || compactSlim,
            iconSize = iconSize,
            onClick = onMore
        )
    }
}

@Composable
private fun ToolbarCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    isExpanded: Boolean,
    iconSize: Dp,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    val buttonSize = if (isExpanded) ExpandedIconButtonSize else 40.dp
    val resolvedTint = when {
        !enabled -> chrome.iconDisabledTint
        tint != null -> tint
        else -> chrome.iconTint
    }
    Box(
        modifier = Modifier
            .size(buttonSize)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, radius = buttonSize / 2),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            tint = resolvedTint
        )
    }
}

@Composable
private fun ExtensionToolbarBadgeButton(
    action: ExtensionActionItem,
    onClick: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    val monogram = action.title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "E"
    val badge = action.badgeText?.takeIf { it.isNotBlank() }
    Box(
        modifier = Modifier
            .size(ExpandedIconButtonSize)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = 16.dp),
                role = Role.Button,
                onClick = onClick
            )
            .semantics { contentDescription = action.title + (badge?.let { ", $it" }.orEmpty()) },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (action.icon != null) Color.Transparent else chrome.newTabButtonBg),
            contentAlignment = Alignment.Center
        ) {
            val iconBmp = action.icon
            if (iconBmp != null && !iconBmp.isRecycled) {
                Image(
                    bitmap = iconBmp.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Text(
                    text = monogram,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = chrome.primaryText,
                    maxLines = 1
                )
            }
        }
        if (badge != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 1.dp, end = 1.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 3.dp, vertical = 1.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badge.take(3),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun ChromeOmniboxDomainText(
    url: String,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    if (url.isBlank() || url == "about:blank") {
        Text(
            text = "Search or enter address",
            style = MaterialTheme.typography.bodyMedium,
            color = secondaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }
    val parsed = runCatching { Uri.parse(url) }.getOrNull()
    val host = parsed?.host.orEmpty()
    if (host.isEmpty()) {
        Text(
            text = url,
            style = MaterialTheme.typography.bodyMedium,
            color = primaryColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }
    val tail = buildString {
        parsed?.encodedPath?.takeIf { it.isNotEmpty() && it != "/" }?.let { append(it) }
        parsed?.encodedQuery?.takeIf { it.isNotEmpty() }?.let { append("?$it") }
    }
    val annotated = buildAnnotatedString {
        withStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Normal)) {
            append(host)
        }
        if (tail.isNotEmpty()) {
            withStyle(SpanStyle(color = secondaryColor)) {
                append(tail)
            }
        }
    }
    Text(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
