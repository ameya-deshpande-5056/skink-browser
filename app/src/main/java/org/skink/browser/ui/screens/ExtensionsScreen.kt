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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.skink.browser.extensions.ExtensionActionItem
import org.skink.browser.extensions.ExtensionIssue
import org.skink.browser.extensions.ExtensionItem
import org.skink.browser.extensions.ExtensionUiState
import org.skink.browser.ui.components.SkinkStateView
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.components.UiStateKind
import org.skink.browser.ui.components.formatDateTime
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.isDesktopTabletLayout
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
    onTriggerPopupById: ((String, String) -> Unit)? = null,
    onTogglePinned: ((String, String) -> Unit)? = null,
    onClearStatusMessage: () -> Unit = {},
    showBack: Boolean = true,
    embedded: Boolean = false
) {
    val chrome = ChromeThemeTokens.colors
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(extState.statusMessage) {
        val msg = extState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var showErrors by remember { mutableStateOf(false) }
    var pendingRemove by remember { mutableStateOf<ExtensionItem?>(null) }

    val selected = extState.extensions.firstOrNull { it.id == selectedId }
    if (selectedId != null && selected == null) selectedId = null
    val filtered = extState.extensions.filter { ext ->
        query.isBlank() ||
            ext.name.contains(query, true) ||
            ext.id.contains(query, true) ||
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
                onTriggerPopupById = onTriggerPopupById,
                onCheckUpdates = onCheckUpdates,
                onRequestRemove = { pendingRemove = ext }
            )
        }
    }

    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxSize(),
        color = chrome.omnibox,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (embedded) Modifier
                else Modifier.statusBarsPadding().navigationBarsPadding().imePadding()
            )
    ) {
        val twoPane = isDesktopTabletLayout(maxWidth)
        if (twoPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(0.42f).fillMaxHeight()) {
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
                        onSetAllowedInPrivate = onSetAllowedInPrivate,
                        onOpenOptions = onOpenOptions,
                        onTriggerAction = onTriggerAction,
                        onTogglePinned = onTogglePinned,
                        onRequestRemove = { pendingRemove = it },
                        onShowErrors = { showErrors = true }
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(chrome.tabDivider.copy(alpha = 0.55f))
                )
                Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                    if (selected != null) {
                        detailPane(false)
                    } else {
                        SkinkStateView(
                            kind = UiStateKind.EMPTY,
                            title = "Select an extension",
                            message = "Choose an extension to inspect its permissions, private mode setting, and controls.",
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
                onSetAllowedInPrivate = onSetAllowedInPrivate,
                onOpenOptions = onOpenOptions,
                onTriggerAction = onTriggerAction,
                onTogglePinned = onTogglePinned,
                onRequestRemove = { pendingRemove = it },
                onShowErrors = { showErrors = true }
            )
        }
    }
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(12.dp)
    )
    }
    }

    if (showErrors) {
        AlertDialog(
            onDismissRequest = { showErrors = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = chrome.activeTab,
            title = { Text("Extension errors", color = chrome.primaryText) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    if (extState.issues.isEmpty()) {
                        Text("No extension errors are reported.", color = chrome.secondaryText)
                    } else {
                        extState.issues.reversed().forEach { issue ->
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                Text(issue.message, style = MaterialTheme.typography.bodyMedium, color = chrome.primaryText)
                                Text(
                                    formatDateTime(issue.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chrome.secondaryText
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
            shape = RoundedCornerShape(24.dp),
            containerColor = chrome.activeTab,
            title = { Text("Remove extension?", color = chrome.primaryText) },
            text = {
                Text(
                    "This removes ${ext.name} and its local data from Skink. You can install it again from addons.mozilla.org or a local .xpi file.",
                    color = chrome.secondaryText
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
                ) { Text("Remove", color = MaterialTheme.colorScheme.error) }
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
    onSetAllowedInPrivate: (ExtensionItem, Boolean) -> Unit,
    onOpenOptions: (ExtensionItem) -> Unit,
    onTriggerAction: (ExtensionActionItem) -> Unit,
    onTogglePinned: ((String, String) -> Unit)? = null,
    onRequestRemove: (ExtensionItem) -> Unit,
    onShowErrors: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    val enabledCount = extState.extensions.count { it.enabled }

    Column(modifier = Modifier.fillMaxSize().background(chrome.omnibox)) {
        // Header + pill search bar
        Column(modifier = Modifier.fillMaxWidth().background(chrome.toolbar)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 4.dp),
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
                    text = "Extensions",
                    style = MaterialTheme.typography.titleLarge,
                    color = chrome.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                SkinkTouchIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Check for extension updates",
                    tint = chrome.iconTint,
                    onClick = onRefresh
                )
                SkinkTouchIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Install extension from file",
                    tint = chrome.iconTint,
                    onClick = onPickXpiFile
                )
            }
            if (extState.extensions.isNotEmpty()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search by name or ID", color = chrome.secondaryText) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = chrome.iconTint, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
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
            // Compact auto-update / status bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${extState.extensions.size} installed · $enabledCount enabled",
                    style = MaterialTheme.typography.labelMedium,
                    color = chrome.secondaryText,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onRefresh,
                    modifier = Modifier.sizeIn(minHeight = 32.dp)
                ) {
                    Text("Check updates", color = chrome.omniboxFocusRing, style = MaterialTheme.typography.labelMedium)
                }
            }
            HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.55f))
        }

        if (extState.issues.isNotEmpty()) {
            Surface(
                color = SkinkThemeTokens.semantic.warning.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = SkinkThemeTokens.semantic.warning,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${extState.issues.size} extension issue(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = chrome.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onShowErrors) { Text("View") }
                }
            }
        }

        extState.statusMessage?.let { message ->
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = chrome.secondaryText,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        if (extState.extensions.isEmpty()) {
            SkinkStateView(
                kind = UiStateKind.EMPTY,
                title = "No extensions installed",
                message = "Install add-ons from addons.mozilla.org or pick a local .xpi file.",
                primaryActionLabel = "Install .xpi",
                onPrimaryAction = onPickXpiFile,
                modifier = Modifier.weight(1f)
            )
        } else if (filtered.isEmpty()) {
            SkinkStateView(
                kind = UiStateKind.EMPTY,
                title = "No matching extensions",
                message = "Try a different extension name or ID.",
                primaryActionLabel = "Clear search",
                onPrimaryAction = { onQueryChange("") },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { ext ->
                    val isSelected = ext.id == selectedId
                    val extActions = extState.actions.filter { it.extensionId == ext.id }
                    ExtensionCard(
                        ext = ext,
                        isSelected = isSelected,
                        hasAction = extActions.isNotEmpty(),
                        isPinned = ext.id in extState.pinnedIds,
                        onClick = { onSelect(ext.id) },
                        onSetEnabled = { onSetEnabled(ext, it) },
                        onTogglePinned = { onTogglePinned?.invoke(ext.id, ext.name) },
                        onTriggerAction = { extActions.firstOrNull()?.let(onTriggerAction) },
                        onOpenOptions = { onOpenOptions(ext) },
                        onTogglePrivate = { onSetAllowedInPrivate(ext, !ext.allowedInPrivate) },
                        onRequestRemove = { onRequestRemove(ext) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtensionCard(
    ext: ExtensionItem,
    isSelected: Boolean,
    hasAction: Boolean,
    isPinned: Boolean = false,
    onClick: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onTogglePinned: () -> Unit = {},
    onTriggerAction: () -> Unit,
    onOpenOptions: () -> Unit,
    onTogglePrivate: () -> Unit,
    onRequestRemove: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(
                if (isSelected) {
                    Modifier.border(1.5.dp, chrome.omniboxFocusRing, RoundedCornerShape(16.dp))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) chrome.omniboxFocusRing.copy(alpha = 0.08f) else chrome.activeTab
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(chrome.omnibox),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = ext.icon
                    if (bmp != null && !bmp.isRecycled) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = if (ext.enabled) chrome.omniboxFocusRing else chrome.iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = ext.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = chrome.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (ext.version.isNotBlank()) {
                            ChromeTagChip(label = "v${ext.version}")
                        }
                    }
                    Text(
                        text = ext.description.ifBlank { permissionSummary(ext) },
                        style = MaterialTheme.typography.bodySmall,
                        color = chrome.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = ext.enabled,
                    onCheckedChange = onSetEnabled,
                    modifier = Modifier.semantics {
                        contentDescription = if (ext.enabled) "Disable ${ext.name}" else "Enable ${ext.name}"
                    }
                )
            }
            HorizontalDivider(thickness = 1.dp, color = chrome.tabDivider.copy(alpha = 0.35f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (ext.allowedInPrivate) "Private: Allowed" else "Private: Off",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (ext.allowedInPrivate) chrome.omniboxFocusRing else chrome.secondaryText,
                    modifier = Modifier.weight(1f)
                )
                if (hasAction) {
                    ExtensionCircleButton(
                        icon = Icons.Rounded.PushPin,
                        contentDescription = if (isPinned) "Unpin ${ext.name} from toolbar" else "Pin ${ext.name} to toolbar",
                        tint = if (isPinned) chrome.omniboxFocusRing else chrome.iconTint,
                        onClick = onTogglePinned
                    )
                }
                if (!ext.optionsPageUrl.isNullOrBlank()) {
                    ExtensionCircleButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Open options for ${ext.name}",
                        onClick = onOpenOptions
                    )
                }
                ExtensionCircleButton(
                    icon = Icons.Rounded.VisibilityOff,
                    contentDescription = if (ext.allowedInPrivate) "Disallow ${ext.name} in private tabs" else "Allow ${ext.name} in private tabs",
                    tint = if (ext.allowedInPrivate) chrome.omniboxFocusRing else chrome.iconTint,
                    onClick = onTogglePrivate
                )
                ExtensionCircleButton(
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Remove ${ext.name}",
                    tint = MaterialTheme.colorScheme.error,
                    onClick = onRequestRemove
                )
            }
        }
    }
}

@Composable
private fun ExtensionCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color? = null,
    onClick: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(chrome.omnibox)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint ?: chrome.iconTint,
            modifier = Modifier.size(18.dp)
        )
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
    issues: List<ExtensionIssue>,
    statusMessage: String?,
    showBack: Boolean,
    onBack: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetAllowedInPrivate: (Boolean) -> Unit,
    onOpenOptions: () -> Unit,
    onTriggerAction: (ExtensionActionItem) -> Unit,
    onTriggerPopupById: ((String, String) -> Unit)? = null,
    onCheckUpdates: () -> Unit,
    onRequestRemove: () -> Unit
) {
    val chrome = ChromeThemeTokens.colors
    Column(modifier = Modifier.fillMaxSize().background(chrome.omnibox)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(chrome.toolbar)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBack) {
                SkinkTouchIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back to extensions",
                    tint = chrome.iconTint,
                    onClick = onBack
                )
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Text(
                text = "Extension details",
                style = MaterialTheme.typography.titleMedium,
                color = chrome.primaryText,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
            )
            SkinkTouchIconButton(
                icon = Icons.Rounded.Delete,
                contentDescription = "Remove ${ext.name}",
                tint = MaterialTheme.colorScheme.error,
                onClick = onRequestRemove
            )
        }
        HorizontalDivider(color = chrome.tabDivider.copy(alpha = 0.55f))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SettingsGroupCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(chrome.omnibox),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = ext.icon
                        if (bmp != null && !bmp.isRecycled) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.size(34.dp),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = chrome.omniboxFocusRing,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(ext.name, style = MaterialTheme.typography.titleLarge, color = chrome.primaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val meta = listOfNotNull(
                            ext.developer.takeIf { it.isNotBlank() }?.let { "By $it" },
                            ext.version.takeIf { it.isNotBlank() }?.let { "v$it" }
                        ).joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.bodySmall, color = chrome.secondaryText)
                        }
                        Text(ext.id, style = MaterialTheme.typography.labelSmall, color = chrome.secondaryText)
                    }
                }
                if (ext.description.isNotBlank()) {
                    SettingsRowDivider()
                    Text(
                        ext.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = chrome.primaryText,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            SettingsGroupCard(title = "Controls") {
                SettingsSwitchRow(
                    title = "Enabled",
                    subtitle = "Allow this extension to run on pages you visit",
                    icon = Icons.Rounded.Extension,
                    checked = ext.enabled,
                    onCheckedChange = onSetEnabled
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    title = "Allow in private browsing",
                    subtitle = "Run this extension in private tabs",
                    icon = if (ext.allowedInPrivate) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    checked = ext.allowedInPrivate,
                    onCheckedChange = onSetAllowedInPrivate
                )
                SettingsRowDivider()
                FlowRow(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!ext.optionsPageUrl.isNullOrBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = chrome.omnibox,
                            modifier = Modifier.clip(CircleShape).clickable(onClick = onOpenOptions)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.OpenInBrowser, null, tint = chrome.iconTint, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Options", style = MaterialTheme.typography.labelLarge, color = chrome.primaryText)
                            }
                        }
                    }
                    if (actions.isNotEmpty() || onTriggerPopupById != null) {
                        Surface(
                            shape = CircleShape,
                            color = chrome.omniboxFocusRing.copy(alpha = if (actions.isNotEmpty()) 0.16f else 0.08f),
                            modifier = Modifier.clip(CircleShape).clickable {
                                if (actions.isNotEmpty()) onTriggerAction(actions.first())
                                else onTriggerPopupById?.invoke(ext.id, ext.name)
                            }
                        ) {
                            Text(
                                "Open popup",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (actions.isNotEmpty()) chrome.omniboxFocusRing else chrome.secondaryText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = chrome.omnibox,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onCheckUpdates)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Refresh, null, tint = chrome.iconTint, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check updates", style = MaterialTheme.typography.labelLarge, color = chrome.primaryText)
                        }
                    }
                }
            }

            SettingsGroupCard(title = "Permissions") {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ext.requiredPermissions.isEmpty() && ext.requiredOrigins.isEmpty()) {
                        Text(
                            "This extension requests no special permissions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = chrome.primaryText
                        )
                    }
                    ext.requiredPermissions.forEach { permission -> PermissionDetailRow(permission) }
                    if (ext.requiredOrigins.isNotEmpty()) {
                        Text("Site access", style = MaterialTheme.typography.titleSmall, color = chrome.primaryText)
                        ext.requiredOrigins.forEach { origin -> PermissionDetailRow(origin) }
                    }
                    if (ext.optionalPermissions.isNotEmpty() || ext.optionalOrigins.isNotEmpty()) {
                        Text("Optional permissions", style = MaterialTheme.typography.titleSmall, color = chrome.primaryText)
                        (ext.optionalPermissions + ext.optionalOrigins).forEach { permission ->
                            val granted = permission in ext.grantedOptionalPermissions
                            PermissionDetailRow(permission, grantedLabel = if (granted) "Granted" else "Not granted")
                        }
                    }
                }
            }

            SettingsGroupCard(title = "Errors") {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (issues.isEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SkinkThemeTokens.semantic.secure,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("No reported errors.", style = MaterialTheme.typography.bodyMedium, color = chrome.primaryText)
                        }
                    } else {
                        issues.reversed().forEach { issue ->
                            Column {
                                Text(issue.message, style = MaterialTheme.typography.bodyMedium, color = chrome.primaryText)
                                Text(
                                    formatDateTime(issue.timestampMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chrome.secondaryText
                                )
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                Button(
                    onClick = onRequestRemove,
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) {
                    Text("Remove extension")
                }
            }
        }
    }
}

@Composable
private fun PermissionDetailRow(permission: String, grantedLabel: String? = null) {
    val chrome = ChromeThemeTokens.colors
    val sensitive = isSensitivePermission(permission)
    val notGranted = grantedLabel == "Not granted"
    val readable = humanPermission(permission)
    Row(
        modifier = Modifier.fillMaxWidth(),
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
                notGranted -> chrome.secondaryText
                sensitive -> SkinkThemeTokens.semantic.warning
                else -> SkinkThemeTokens.semantic.secure
            },
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(readable, style = MaterialTheme.typography.bodyMedium, color = chrome.primaryText)
            if (readable != permission && !permission.contains("://")) {
                Text(permission, style = MaterialTheme.typography.labelSmall, color = chrome.secondaryText)
            }
            if (grantedLabel != null) {
                Text(grantedLabel, style = MaterialTheme.typography.labelSmall, color = chrome.secondaryText)
            }
        }
    }
}

private fun isSensitivePermission(permission: String): Boolean {
    val lower = permission.lowercase()
    return permission == "<all_urls>" || permission == "*://*/*" ||
        lower in setOf("tabs", "cookies", "history", "downloads", "webrequest", "webrequestblocking", "proxy", "management", "clipboardread", "scripting")
}
