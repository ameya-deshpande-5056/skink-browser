package org.skink.browser.ui.components

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.ui.adaptive.SkinkDestination
import org.skink.browser.ui.adaptive.SkinkWidthClass
import org.skink.browser.ui.theme.SkinkPillShape
import org.skink.browser.ui.theme.SkinkElevation
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens

enum class UiStateKind { LOADING, EMPTY, ERROR, OFFLINE, PERMISSION_DENIED }

@Composable
fun SkinkTouchIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .sizeIn(minWidth = SkinkSpacing.touchTargetMin, minHeight = SkinkSpacing.touchTargetMin)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                tint != null -> tint
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}

@Composable
fun SiteFavicon(
    url: String,
    title: String,
    isPrivate: Boolean = false,
    size: Dp = 18.dp,
    cornerRadius: Dp = 4.dp,
    modifier: Modifier = Modifier
) {
    val version by org.skink.browser.browser.FaviconCache.version.collectAsState()
    val bitmap = remember(url, isPrivate, version) {
        org.skink.browser.browser.FaviconCache.get(url, isPrivate)
    }
    LaunchedEffect(url, isPrivate, bitmap == null) {
        if (bitmap == null && !isPrivate && (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true))) {
            org.skink.browser.browser.FaviconCache.onLazyFetchRequested?.invoke(url)
        }
    }
    if (bitmap != null && !bitmap.isRecycled) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        SkinkMonogram(
            title = title,
            url = url,
            isPrivate = isPrivate,
            modifier = modifier.size(size)
        )
    }
}

@Composable
fun SkinkMonogram(
    title: String,
    url: String = "",
    modifier: Modifier = Modifier,
    isPrivate: Boolean = false
) {
    val label = monogramOf(title, hostOf(url))
    Box(
        modifier = modifier
            .size(SkinkSizes.monogramBox)
            .clip(SkinkShapes.small)
            .background(
                if (isPrivate) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (isPrivate) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SkinkDomainText(
    url: String,
    modifier: Modifier = Modifier
) {
    if (url.isBlank() || url == "about:blank") {
        Text(
            text = "Search or enter address",
            style = MaterialTheme.typography.bodyMedium,
            color = SkinkThemeTokens.semantic.mutedText,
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
            color = MaterialTheme.colorScheme.onSurface,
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
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)) {
            append(host)
        }
        if (tail.isNotEmpty()) {
            withStyle(SpanStyle(color = SkinkThemeTokens.semantic.mutedText)) {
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

@Composable
fun SkinkFullScreenScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
    showBack: Boolean = true,
    embedded: Boolean = false,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (embedded) Modifier.consumeWindowInsets(WindowInsets.statusBars)
                else Modifier.systemBarsPadding().imePadding()
            ),
        snackbarHost = snackbarHost,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = if (embedded) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SkinkSpacing.toolbarHeight)
                        .padding(horizontal = SkinkSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBack) {
                        SkinkTouchIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack
                        )
                    } else {
                        Spacer(Modifier.width(SkinkSpacing.md))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = SkinkSpacing.sm)
                            .semantics { heading() }
                    )
                    actions()
                }
                HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
            }
        },
        content = content
    )
}

@Composable
fun SkinkSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun SkinkSettingSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else SkinkThemeTokens.semantic.mutedText
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(SkinkSpacing.xxs))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText
                )
            }
        }
        Spacer(Modifier.width(SkinkSpacing.md))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun SkinkListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(
                leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(SkinkSizes.iconMd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(SkinkSpacing.md))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(SkinkSpacing.xxs))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(SkinkSpacing.sm))
            trailing()
        }
    }
}

@Composable
fun SkinkKeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SkinkThemeTokens.semantic.mutedText
        )
        Spacer(Modifier.height(SkinkSpacing.xxs))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor
        )
    }
}

@Composable
fun SkinkProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SkinkSizes.progressBarHeight)
            .clip(SkinkPillShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        val fraction = progress?.coerceIn(0f, 1f)
        if (fraction == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SkinkSizes.progressBarHeight)
                    .background(color.copy(alpha = 0.4f))
            )
        } else if (fraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(SkinkSizes.progressBarHeight)
                    .clip(SkinkPillShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun SkinkStatusBadge(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = SkinkPillShape,
        color = color.copy(alpha = 0.14f),
        contentColor = color
    ) {
        Row(
            modifier = Modifier
                .height(SkinkSizes.badgeHeight)
                .padding(horizontal = SkinkSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.xxs)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(SkinkSizes.iconXs))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

fun downloadCategoryIcon(category: String): ImageVector = when (category.lowercase()) {
    "compressed" -> Icons.Rounded.Archive
    "documents" -> Icons.Rounded.Description
    "music" -> Icons.Rounded.MusicNote
    "programs" -> Icons.Rounded.Android
    "video" -> Icons.Rounded.Movie
    "images" -> Icons.Rounded.Image
    else -> Icons.Rounded.Description
}

fun downloadStatusIcon(status: DownloadStatus): ImageVector = when (status) {
    DownloadStatus.QUEUED -> Icons.Rounded.Schedule
    DownloadStatus.CONNECTING -> Icons.Rounded.PlayArrow
    DownloadStatus.DOWNLOADING -> Icons.Rounded.PlayArrow
    DownloadStatus.PAUSED -> Icons.Rounded.Pause
    DownloadStatus.COMPLETED -> Icons.Rounded.CheckCircle
    DownloadStatus.FAILED -> Icons.Rounded.ErrorOutline
    DownloadStatus.CANCELED -> Icons.Rounded.Cancel
}

@Composable
fun downloadStatusColor(status: DownloadStatus): Color = when (status) {
    DownloadStatus.QUEUED -> SkinkThemeTokens.semantic.statusQueued
    DownloadStatus.CONNECTING, DownloadStatus.DOWNLOADING -> SkinkThemeTokens.semantic.statusDownloading
    DownloadStatus.PAUSED -> SkinkThemeTokens.semantic.statusPaused
    DownloadStatus.COMPLETED -> SkinkThemeTokens.semantic.statusCompleted
    DownloadStatus.FAILED -> SkinkThemeTokens.semantic.statusFailed
    DownloadStatus.CANCELED -> SkinkThemeTokens.semantic.statusCanceled
}

@Composable
fun SkinkDownloadStatusBadge(status: DownloadStatus, modifier: Modifier = Modifier) {
    SkinkStatusBadge(
        label = downloadStatusLabel(status),
        icon = downloadStatusIcon(status),
        color = downloadStatusColor(status),
        modifier = modifier
    )
}

@Composable
fun SkinkStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Column(modifier = modifier.widthIn(min = SkinkSizes.statTileMinWidth)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    modifier = Modifier.size(SkinkSizes.iconXs),
                    tint = SkinkThemeTokens.semantic.mutedText
                )
                Spacer(Modifier.width(SkinkSpacing.xs))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SkinkThemeTokens.semantic.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(SkinkSpacing.xxs))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> SkinkChoiceChips(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) },
                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            )
        }
    }
}

@Composable
fun SkinkSectionDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, color = SkinkThemeTokens.semantic.divider)
}

@Composable
fun SkinkStateView(
    kind: UiStateKind,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Box(
        modifier = modifier.fillMaxSize().padding(SkinkSpacing.xl),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.md)
        ) {
            when (kind) {
                UiStateKind.LOADING -> CircularProgressIndicator()
                UiStateKind.EMPTY -> Icon(Icons.Rounded.Inbox, null, modifier = Modifier.size(SkinkSpacing.stateIconSize), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                UiStateKind.ERROR -> Icon(Icons.Rounded.ErrorOutline, null, modifier = Modifier.size(SkinkSpacing.stateIconSize), tint = MaterialTheme.colorScheme.error)
                UiStateKind.OFFLINE -> Icon(Icons.Rounded.CloudOff, null, modifier = Modifier.size(SkinkSpacing.stateIconSize), tint = SkinkThemeTokens.semantic.warning)
                UiStateKind.PERMISSION_DENIED -> Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(SkinkSpacing.stateIconSize), tint = SkinkThemeTokens.semantic.warning)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Button(
                    onClick = onPrimaryAction,
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text(primaryActionLabel)
                }
            }
            if (secondaryActionLabel != null && onSecondaryAction != null) {
                TextButton(
                    onClick = onSecondaryAction,
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text(secondaryActionLabel)
                }
            }
        }
    }
}

@Composable
fun SkinkAppRail(
    selected: SkinkDestination,
    onSelect: (SkinkDestination) -> Unit,
    modifier: Modifier = Modifier,
    compactHeight: Boolean = false
) {
    Surface(
        modifier = modifier.width(SkinkSizes.navRailWidth).fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = SkinkElevation.none
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .then(if (compactHeight) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(vertical = SkinkSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
        ) {
            SkinkDestination.entries.forEach { destination ->
                val isSelected = destination == selected
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SkinkSizes.navRailItemHeight)
                        .selectable(
                            selected = isSelected,
                            onClick = { onSelect(destination) },
                            role = Role.Tab
                        )
                        .semantics { contentDescription = destination.label }
                        .padding(vertical = SkinkSpacing.xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(SkinkPillShape)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .widthIn(min = SkinkSpacing.touchTargetMin)
                            .height(SkinkSizes.iconLg)
                            .padding(horizontal = SkinkSpacing.sm),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = null,
                            modifier = Modifier.size(SkinkSizes.iconMd),
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(SkinkSpacing.xxs))
                    Text(
                        text = destination.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface
                        else SkinkThemeTokens.semantic.mutedText
                    )
                }
            }
        }
    }
}

/** Constrains long lists on large screens without stretching rows edge-to-edge. */
@Composable
fun SkinkReadableWidth(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(modifier = Modifier.widthIn(max = SkinkSizes.readableContentMaxWidth).fillMaxWidth()) {
            content()
        }
    }
}

@Composable
fun SkinkNumberStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    step: Int = 1,
    valueLabel: String = value.toString()
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
    ) {
        IconButton(
            onClick = { onValueChange((value - step).coerceIn(range.first, range.last)) },
            enabled = value > range.first,
            modifier = Modifier.sizeIn(minWidth = SkinkSpacing.touchTargetMin, minHeight = SkinkSpacing.touchTargetMin)
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease", modifier = Modifier.size(SkinkSizes.iconSm))
        }
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.titleSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = SkinkSizes.stepperValueWidth)
        )
        IconButton(
            onClick = { onValueChange((value + step).coerceIn(range.first, range.last)) },
            enabled = value < range.last,
            modifier = Modifier.sizeIn(minWidth = SkinkSpacing.touchTargetMin, minHeight = SkinkSpacing.touchTargetMin)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase", modifier = Modifier.size(SkinkSizes.iconSm))
        }
    }
}

fun humanReadableError(raw: String): String {
    val lower = raw.lowercase()
    return when {
        raw.isBlank() -> "Something went wrong."
        lower.contains("unknownhost") || lower.contains("network") || lower.contains("timeout") ->
            "You appear to be offline or the server took too long to respond."
        lower.contains("http 403") || lower.contains("http 401") ->
            "Access was denied by the server. Try refreshing the link from the source page."
        lower.contains("http 404") || lower.contains("http 410") ->
            "This link has expired or no longer exists. Try refreshing it from the source page."
        lower.contains("space") ->
            "Not enough free storage space to save this file."
        lower.contains("checksum") ->
            "The downloaded file did not match the expected checksum."
        lower.contains("magnet") || lower.contains("metadata") ->
            "The torrent metadata could not be loaded. Check the magnet link and your connection."
        else -> raw.replaceFirstChar { it.uppercase() }
    }
}
