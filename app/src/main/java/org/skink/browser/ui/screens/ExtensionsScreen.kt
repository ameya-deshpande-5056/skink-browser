package org.skink.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.skink.browser.extensions.ExtensionActionItem
import org.skink.browser.extensions.ExtensionItem
import org.skink.browser.extensions.ExtensionUiState
import org.skink.browser.ui.adaptive.rememberSkinkWindowInfo
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.components.SkinkMonogram
import org.skink.browser.ui.components.SkinkSectionDivider
import org.skink.browser.ui.components.SkinkSectionHeader
import org.skink.browser.ui.components.SkinkSettingSwitchRow
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.components.formatDateTime
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens

@Composable
fun ExtensionsScreen(
    extState: ExtensionUiState,
    onBack: () -> Unit,
    onPickXpiFile: () -> Unit,
    onRefresh: () -> Unit = {},
    onCheckUpdates: () -> Unit = {},
    onSetEnabled: (ExtensionItem, Boolean) -> Unit = { _, _ -> },
    onSetAllowedInPrivate: (ExtensionItem, Boolean) -> Unit = { _, _ -> },
    onRemove: (ExtensionItem) -> Unit = {},
    onOpenOptions: (ExtensionItem) -> Unit = {},
    onTriggerAction: (ExtensionActionItem) -> Unit = {},
    showBack: Boolean = true
) {
    val windowInfo = rememberSkinkWindowInfo()
    var selectedId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<ExtensionItem?>(null) }

    val selected = extState.extensions.firstOrNull { it.id == selectedId }
    if (selectedId != null && selected == null) selectedId = null
    val filtered = extState.extensions.filter { ext ->
        query.isBlank() ||
            ext.name.contains(query, true) ||
            ext.developer.contains(query, true) ||
            ext.description.contains(query, true)
    }

    val detailPane: @Composable (Boolean) -> Unit = { paneShowBack ->
        selected?.let { ext ->
            ExtensionDetailPane(
                ext = ext,
                actions = extState.actions.filter { it.extensionId == ext.id },
                issues = extState.issues.filter { it.extensionId == ext.id || it.extensionId.isBlank() },
                statusMessage = extState.statusMessage,
                showBack = paneShowBack,
                onBack = { selectedId = null },
                onSetEnabled = { onSetEnabled(ext, it) },
                onSetAllowedInPrivate = { onSetAllowedInPrivate(ext, it) },
                onOpenOptions = { onOpenOptions(ext) },
                onTriggerAction = onTriggerAction,
                onCheckUpdates = onCheckUpdates,
                onRequestRemove = { pendingRemove = ext }
            )
        }
    }

    if (windowInfo.supportsTwoPane) {
        Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.width(SkinkSizes.listPaneWidth).fillMaxHeight()) {
                ExtensionListPane(
                    extState = extState,
                    filtered = filtered,
                    query = query,
                    onQueryChange = { query = it },
                    selectedId = selectedId,
                    showBack = showBack,
                    onBack = onBack,
                    onSelect = { selectedId = it },
                    onPickXpiFile = onPickXpiFile,
                    onRefresh = { onRefresh(); onCheckUpdates() },
                    onSetEnabled = onSetEnabled,
                    onShowErrors = { showErrors = true }
                )
            }
            Box(
                modifier = Modifier
                    .width(SkinkSpacing.dividerThickness)
                    .fillMaxHeight()
                    .background(SkinkThemeTokens.semantic.divider)
            )
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                if (selected != null) {
                    detailPane(false)
                } else {
                    SkinkStateView(
                        kind = UiStateKind.EMPTY,
                        title = "Select an extension",
                        message = "Choose an extension to see its permissions, controls, and errors.",
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    } else if (selected != null) {
        detailPane(true)
    } else {
        ExtensionListPane(
            extState = extState,
            filtered = filtered,
            query = query,
            onQueryChange = { query = it },
            selectedId = selectedId,
            showBack = showBack,
            onBack = onBack,
            onSelect = { selectedId = it },
            onPickXpiFile = onPickXpiFile,
            onRefresh = { onRefresh(); onCheckUpdates() },
            onSetEnabled = onSetEnabled,
            onShowErrors = { showErrors = true }
        )
    }

    if (showErrors) {
        AlertDialog(
            onDismissRequest = { showErrors = false },
            title = { Text("Extension errors") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (extState.issues.isEmpty()) {
                        Text("No extension errors are reported.")
                    } else {
                        extState.issues.reversed().forEach { issue ->
                            Column(modifier = Modifier.padding(vertical = SkinkSpacing.xs)) {
                                Text(issue.message, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    formatDateTime(issue.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showErrors = false },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Close") }
            }
        )
    }

    pendingRemove?.let { ext ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text("Remove extension?") },
            text = {
                Text(
                    "This removes ${ext.name} and its extension data from Skink. You can install it again from addons.mozilla.org or a local file."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingRemove = null
                        if (selectedId == ext.id) selectedId = null
                        onRemove(ext)
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemove = null },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun ExtensionListPane(
    extState: ExtensionUiState,
    filtered: List<ExtensionItem>,
    query: String,
    onQueryChange: (String) -> Unit,
    selectedId: String?,
    showBack: Boolean,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onPickXpiFile: () -> Unit,
    onRefresh: () -> Unit,
    onSetEnabled: (ExtensionItem, Boolean) -> Unit,
    onShowErrors: () -> Unit
) {
    val enabledCount = extState.extensions.count { it.enabled }
    SkinkFullScreenScaffold(
        title = "Extensions",
        onBack = onBack,
        showBack = showBack,
        actions = {
            SkinkTouchIconButton(
                icon = Icons.Rounded.Refresh,
                contentDescription = "Check for extension updates",
                onClick = onRefresh
            )
            SkinkTouchIconButton(
                icon = Icons.Rounded.Add,
                contentDescription = "Install extension from file",
                onClick = onPickXpiFile
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (extState.extensions.isNotEmpty()) {
                Text(
                    "${extState.extensions.size} installed · $enabledCount enabled",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search extensions") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                )
            }
            if (extState.issues.isNotEmpty()) {
                Surface(
                    color = SkinkThemeTokens.semantic.warning.copy(alpha = 0.12f),
                    shape = SkinkShapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.padding(SkinkSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = SkinkThemeTokens.semantic.warning,
                            modifier = Modifier.size(SkinkSizes.iconSm)
                        )
                        Spacer(Modifier.width(SkinkSpacing.sm))
                        Text(
                            "${extState.issues.size} extension issue(s)",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onShowErrors,
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("View errors") }
                    }
                }
            }
            extState.statusMessage?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                )
            }
            if (extState.extensions.isEmpty()) {
                SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No extensions installed",
                    message = "Install add-ons from addons.mozilla.org or a local .xpi file. Manifest V2 and V3 extensions are supported.",
                    primaryActionLabel = "Install .xpi",
                    onPrimaryAction = onPickXpiFile,
                    modifier = Modifier.weight(1f)
                )
            } else if (filtered.isEmpty()) {
                SkinkStateView(
                    kind = UiStateKind.EMPTY,
                    title = "No matching extensions",
                    message = "Try a different name or developer.",
                    primaryActionLabel = "Clear search",
                    onPrimaryAction = { onQueryChange("") },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.id }) { ext ->
                        val selected = ext.id == selectedId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(ext.id) }
                                .background(
                                    if (selected) MaterialTheme.colorScheme.surfaceContainerLow
                                    else MaterialTheme.colorScheme.background
                                )
                                .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SkinkMonogram(title = ext.name, modifier = Modifier.size(SkinkSizes.iconTileLarge))
                            Spacer(Modifier.width(SkinkSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = listOfNotNull(
                                        ext.name,
                                        ext.version.takeIf { it.isNotBlank() }?.let { "v$it" }
                                    ).joinToString(" "),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ext.developer.isNotBlank()) {
                                    Text(
                                        "By ${ext.developer}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SkinkThemeTokens.semantic.mutedText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    permissionSummary(ext),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                                if (ext.allowedInPrivate) {
                                    Text(
                                        "Allowed in private browsing",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(Modifier.width(SkinkSpacing.sm))
                            Switch(
                                checked = ext.enabled,
                                onCheckedChange = { onSetEnabled(ext, it) },
                                modifier = Modifier.semantics {
                                    contentDescription = if (ext.enabled) "Disable ${ext.name}" else "Enable ${ext.name}"
                                }
                            )
                        }
                        HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    }
                }
            }
        }
    }
}

private fun permissionSummary(ext: ExtensionItem): String {
    val perms = ext.requiredPermissions.size
    val origins = ext.requiredOrigins.size
    return when {
        perms == 0 && origins == 0 -> "No special permissions"
        origins == 0 -> "$perms permission(s)"
        perms == 0 -> "Access to $origins site rule(s)"
        else -> "$perms permission(s) · $origins site rule(s)"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExtensionDetailPane(
    ext: ExtensionItem,
    actions: List<ExtensionActionItem>,
    issues: List<org.skink.browser.extensions.ExtensionIssue>,
    statusMessage: String?,
    showBack: Boolean,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetAllowedInPrivate: (Boolean) -> Unit,
    onOpenOptions: () -> Unit,
    onTriggerAction: (ExtensionActionItem) -> Unit,
    onCheckUpdates: () -> Unit,
    onRequestRemove: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (showBack) SkinkSpacing.xs else SkinkSpacing.lg, end = SkinkSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBack) {
                    SkinkTouchIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to extensions",
                        onClick = onBack
                    )
                }
                Text(
                    text = "Extension details",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(horizontal = SkinkSpacing.sm)
                )
            }
            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = SkinkSpacing.xxl)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
                    verticalAlignment = Alignment.Top
                ) {
                    SkinkMonogram(title = ext.name, modifier = Modifier.size(SkinkSizes.iconTileLarge))
                    Spacer(Modifier.width(SkinkSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ext.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val meta = listOfNotNull(
                            ext.developer.takeIf { it.isNotBlank() }?.let { "By $it" },
                            ext.version.takeIf { it.isNotBlank() }?.let { "Version $it" }
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText)
                        }
                    }
                }
                if (ext.description.isNotBlank()) {
                    Text(
                        ext.description,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }
                if (ext.homepageUrl.isNotBlank()) {
                    Text(
                        "Homepage: ${ext.homepageUrl}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }
                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))

                SkinkSectionHeader("Controls")
                SkinkSettingSwitchRow(
                    title = "Enabled",
                    subtitle = "Let this extension run on the pages you visit",
                    checked = ext.enabled,
                    onCheckedChange = onSetEnabled
                )
                SkinkSettingSwitchRow(
                    title = "Allow in private browsing",
                    subtitle = "Run this extension in private tabs",
                    checked = ext.allowedInPrivate,
                    onCheckedChange = onSetAllowedInPrivate
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                ) {
                    if (!ext.optionsPageUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onOpenOptions,
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Options") }
                    }
                    if (actions.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onTriggerAction(actions.first()) },
                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Open popup or action") }
                    }
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(SkinkSizes.iconSm))
                        Spacer(Modifier.width(SkinkSpacing.xs))
                        Text("Check for updates")
                    }
                    OutlinedButton(
                        onClick = onRequestRemove,
                        modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) {
                        Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(SkinkSizes.iconSm))
                        Spacer(Modifier.width(SkinkSpacing.xs))
                        Text("Remove extension")
                    }
                }
                if (statusMessage != null) {
                    Text(
                        statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                SkinkSectionHeader("Permissions")
                if (ext.requiredPermissions.isEmpty() && ext.requiredOrigins.isEmpty()) {
                    Text(
                        "This extension requests no special permissions.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }
                ext.requiredPermissions.forEach { permission -> PermissionDetailRow(permission) }
                if (ext.requiredOrigins.isNotEmpty()) {
                    Text(
                        "Site access",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    Text(
                        "Host access comes from the extension manifest. Skink shows the exact rules the extension requested.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    ext.requiredOrigins.forEach { origin -> PermissionDetailRow(origin) }
                }
                if (ext.optionalPermissions.isNotEmpty() || ext.optionalOrigins.isNotEmpty()) {
                    Text(
                        "Optional permissions",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    Text(
                        "The extension can request these later. Skink asks you before granting them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    (ext.optionalPermissions + ext.optionalOrigins).forEach { permission ->
                        val granted = permission in ext.grantedOptionalPermissions
                        PermissionDetailRow(permission, grantedLabel = if (granted) "Granted" else "Not granted")
                    }
                }

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                SkinkSectionHeader("Compatibility")
                Text(
                    "Skink supports Manifest V2 background pages and Manifest V3 service workers through GeckoView. Toolbar actions, popups, and options pages come from the extension itself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText,
                    modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                )

                SkinkSectionDivider(modifier = Modifier.padding(top = SkinkSpacing.sm))
                SkinkSectionHeader("Errors")
                if (issues.isEmpty()) {
                    Row(
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = SkinkThemeTokens.semantic.secure,
                            modifier = Modifier.size(SkinkSizes.iconSm)
                        )
                        Spacer(Modifier.width(SkinkSpacing.sm))
                        Text("No reported errors.", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    issues.reversed().forEach { issue ->
                        Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)) {
                            Text(issue.message, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                formatDateTime(issue.timestampMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = SkinkThemeTokens.semantic.mutedText
                            )
                        }
                    }
                }
                Spacer(Modifier.height(SkinkSpacing.lg))
                Button(
                    onClick = onRequestRemove,
                    modifier = Modifier
                        .padding(horizontal = SkinkSpacing.lg)
                        .sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text("Remove extension")
                }
            }
        }
    }
}

@Composable
private fun PermissionDetailRow(permission: String, grantedLabel: String? = null) {
    val sensitive = isSensitivePermission(permission)
    val notGranted = grantedLabel == "Not granted"
    val readable = humanPermission(permission)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = when {
                notGranted -> Icons.Rounded.RadioButtonUnchecked
                sensitive -> Icons.Rounded.WarningAmber
                else -> Icons.Rounded.CheckCircle
            },
            contentDescription = null,
            tint = when {
                notGranted -> SkinkThemeTokens.semantic.mutedText
                sensitive -> SkinkThemeTokens.semantic.warning
                else -> SkinkThemeTokens.semantic.secure
            },
            modifier = Modifier.size(SkinkSizes.iconSm)
        )
        Spacer(Modifier.width(SkinkSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(readable, style = MaterialTheme.typography.bodyMedium)
            if (readable != permission && !permission.contains("://")) {
                Text(permission, style = MaterialTheme.typography.labelSmall, color = SkinkThemeTokens.semantic.mutedText)
            }
            if (grantedLabel != null) {
                Text(grantedLabel, style = MaterialTheme.typography.labelSmall, color = SkinkThemeTokens.semantic.mutedText)
            }
        }
    }
}

private fun isSensitivePermission(permission: String): Boolean {
    val lower = permission.lowercase()
    return permission == "<all_urls>" || permission == "*://*/*" ||
        lower in setOf("tabs", "cookies", "history", "downloads", "webrequest", "webrequestblocking", "proxy", "management", "clipboardread", "scripting")
}
