package org.skink.browser.ui.components

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens

enum class UiStateKind { LOADING, EMPTY, ERROR, OFFLINE, PERMISSION_DENIED }

@Composable
fun SkinkTouchIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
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
            tint = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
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
    content: @Composable (androidx.compose.foundation.layout.PaddingValues) -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding(),
        snackbarHost = snackbarHost,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(SkinkSpacing.toolbarHeight)
                        .padding(horizontal = SkinkSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkinkTouchIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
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
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun SkinkStateView(
    kind: UiStateKind,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    primaryActionLabel: String? = null,
    onPrimaryAction: (() -> Unit)? = null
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
                UiStateKind.EMPTY -> Icon(Icons.Rounded.Inbox, null, modifier = Modifier.size(SkinkSpacing.stateIconSize), tint = SkinkThemeTokens.semantic.mutedText)
                UiStateKind.ERROR -> Icon(Icons.Rounded.ErrorOutline, null, modifier = Modifier.size(SkinkSpacing.stateIconSize), tint = MaterialTheme.colorScheme.error)
                UiStateKind.OFFLINE -> Icon(Icons.Rounded.CloudOff, null, modifier = Modifier.size(SkinkSpacing.stateIconSize), tint = SkinkThemeTokens.semantic.warning)
                UiStateKind.PERMISSION_DENIED -> Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(SkinkSpacing.stateIconSize), tint = SkinkThemeTokens.semantic.warning)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = SkinkThemeTokens.semantic.mutedText,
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
        else -> raw.replaceFirstChar { it.uppercase() }
    }
}
