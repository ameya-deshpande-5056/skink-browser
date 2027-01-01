package org.skink.browser.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.skink.browser.BuildConfig
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.DarkModeOption
import org.skink.browser.data.DohOption
import org.skink.browser.data.HttpsOnlyOption
import org.skink.browser.data.SearchEngineEntry
import org.skink.browser.data.StartShortcut
import org.skink.browser.data.ToolbarShortcut
import org.skink.browser.downloads.DownloadFolderAccess
import org.skink.browser.downloads.DomainRule
import org.skink.browser.ui.adaptive.SkinkWidthClass
import org.skink.browser.ui.adaptive.rememberSkinkWindowInfo
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.components.SkinkSectionDivider
import org.skink.browser.ui.components.SkinkSectionHeader
import org.skink.browser.ui.components.SkinkSettingSwitchRow
import androidx.compose.material3.Surface
import org.skink.browser.ui.components.SkinkTouchIconButton
import org.skink.browser.ui.theme.SkinkShapes
import org.skink.browser.ui.theme.SkinkSizes
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import org.skink.browser.update.AppUpdater

enum class SettingsCategory(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    GENERAL("General", "Startup, new tab page, start shortcuts", Icons.Rounded.Settings),
    SEARCH("Search engines", "Default engine, suggestions, custom engines", Icons.Rounded.Search),
    APPEARANCE("Appearance", "Theme, dynamic colour, toolbar, tabs, fonts", Icons.Rounded.Palette),
    PRIVACY("Privacy and security", "Tracking protection, HTTPS, private browsing, data", Icons.Rounded.Security),
    DOWNLOADS("Downloads", "Storage, rules, torrents, queues", Icons.Rounded.Download),
    EXTENSIONS("Extensions", "Installed add-ons, permissions, updates", Icons.Rounded.Extension),
    ADVANCED("Advanced", "DNS, web engine, backup and import", Icons.Rounded.Build),
    ABOUT("About and diagnostics", "Version, updates, compatibility", Icons.Rounded.Info)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: BrowserSettings,
    onBack: () -> Unit,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onClearBrowsingData: () -> Unit,
    onCheckUpdates: () -> Unit,
    domainRules: List<DomainRule> = emptyList(),
    onAddDomainRule: (DomainRule) -> Unit = {},
    onRemoveDomainRule: (DomainRule) -> Unit = {},
    downloadDirectory: String = "",
    downloadLocation: DownloadFolderAccess.LocationInfo? = null,
    onChangeDownloadFolder: (() -> Unit)? = null,
    onUseAppDownloadFolder: (() -> Unit)? = null,
    onOpenDownloads: (() -> Unit)? = null,
    onOpenExtensions: (() -> Unit)? = null,
    onOpenPasswordsAndData: (() -> Unit)? = null
) {
    val windowInfo = rememberSkinkWindowInfo()
    val twoPane = windowInfo.widthClass != SkinkWidthClass.COMPACT
    var selected by remember { mutableStateOf<SettingsCategory?>(if (twoPane) SettingsCategory.GENERAL else null) }
    LaunchedEffect(twoPane) {
        if (twoPane && selected == null) selected = SettingsCategory.GENERAL
    }
    val context = LocalContext.current

    var showAddRule by remember { mutableStateOf(false) }
    var ruleDomain by remember { mutableStateOf("") }
    var ruleSegments by remember { mutableStateOf("") }
    var ruleSpeedKib by remember { mutableStateOf("") }
    var ruleSubdomains by remember { mutableStateOf(true) }
    var showAddShortcut by remember { mutableStateOf(false) }
    var shortcutTitle by remember { mutableStateOf("") }
    var shortcutUrl by remember { mutableStateOf("") }
    var showAddEngine by remember { mutableStateOf(false) }
    var engineName by remember { mutableStateOf("") }
    var engineTemplate by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }

    val categoryContent: @Composable (SettingsCategory, Boolean) -> Unit = { category, paneShowBack ->
        SettingsCategoryContent(
            category = category,
            settings = settings,
            showBack = paneShowBack,
            onBack = { if (twoPane) onBack() else selected = null },
            onUpdateSettings = onUpdateSettings,
            onClearBrowsingData = { showClearConfirm = true },
            onCheckUpdates = onCheckUpdates,
            domainRules = domainRules,
            onOpenAddRule = {
                ruleDomain = ""; ruleSegments = ""; ruleSpeedKib = ""; ruleSubdomains = true
                showAddRule = true
            },
            onRemoveDomainRule = onRemoveDomainRule,
            onOpenAddShortcut = {
                shortcutTitle = ""; shortcutUrl = ""
                showAddShortcut = true
            },
            onOpenAddEngine = {
                engineName = ""; engineTemplate = ""
                showAddEngine = true
            },
            downloadDirectory = downloadDirectory,
            downloadLocation = downloadLocation,
            onChangeDownloadFolder = onChangeDownloadFolder,
            onUseAppDownloadFolder = onUseAppDownloadFolder,
            onOpenDownloads = onOpenDownloads,
            onOpenExtensions = onOpenExtensions,
            onOpenPasswordsAndData = onOpenPasswordsAndData,
            onOpenSearch = { selected = SettingsCategory.SEARCH },
            onOpenAppearance = { selected = SettingsCategory.APPEARANCE },
            onOpenPrivacy = { selected = SettingsCategory.PRIVACY }
        )
    }

    if (twoPane) {
        Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            Column(
                modifier = Modifier
                    .width(if (windowInfo.isExpandedWidth) SkinkSizes.settingsNavWidth else SkinkSizes.settingsNavWidthMedium)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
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
                        "Settings",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.sm).semantics { heading() }
                    )
                }
                HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(SettingsCategory.entries, key = { it.name }) { category ->
                        val isSelected = category == selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = category }
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.surfaceContainerHighest
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .padding(horizontal = SkinkSpacing.md, vertical = SkinkSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                category.icon,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else SkinkThemeTokens.semantic.mutedText,
                                modifier = Modifier.size(SkinkSizes.iconSm)
                            )
                            Spacer(Modifier.width(SkinkSpacing.md))
                            Text(
                                category.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .width(SkinkSpacing.dividerThickness)
                    .fillMaxHeight()
                    .background(SkinkThemeTokens.semantic.divider)
            )
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                categoryContent(selected ?: SettingsCategory.GENERAL, false)
            }
        }
    } else {
        val category = selected
        if (category == null) {
            SkinkFullScreenScaffold(title = "Settings", onBack = onBack, showBack = true) { padding ->
                LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                    items(SettingsCategory.entries, key = { it.name }) { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = cat }
                                .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(SkinkSizes.iconTile)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(cat.icon, contentDescription = null, modifier = Modifier.size(SkinkSizes.iconSm), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(Modifier.width(SkinkSpacing.md))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    cat.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = SkinkThemeTokens.semantic.mutedText,
                                modifier = Modifier.size(SkinkSizes.iconMd)
                            )
                        }
                        HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    }
                    item(key = "footer") {
                        Text(
                            "Skink ${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkinkThemeTokens.semantic.mutedText,
                            modifier = Modifier.padding(SkinkSpacing.xl)
                        )
                    }
                }
            }
        } else {
            categoryContent(category, true)
        }
    }

    if (showAddRule) {
        AlertDialog(
            onDismissRequest = { showAddRule = false },
            title = { Text("Add download rule") },
            text = {
                Column {
                    OutlinedTextField(
                        value = ruleDomain,
                        onValueChange = { ruleDomain = it },
                        label = { Text("Domain (example.com)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(SkinkSpacing.xs))
                    OutlinedTextField(
                        value = ruleSegments,
                        onValueChange = { ruleSegments = it.filter(Char::isDigit) },
                        label = { Text("Max connections (empty = no limit)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(SkinkSpacing.xs))
                    OutlinedTextField(
                        value = ruleSpeedKib,
                        onValueChange = { ruleSpeedKib = it.filter(Char::isDigit) },
                        label = { Text("Speed limit KiB/s (empty = no limit)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = ruleSubdomains, onCheckedChange = { ruleSubdomains = it })
                        Text("Include subdomains", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = ruleDomain.isNotBlank(),
                    onClick = {
                        onAddDomainRule(
                            DomainRule(
                                domain = DomainRule.normalizeDomain(ruleDomain),
                                includeSubdomains = ruleSubdomains,
                                maxSegments = ruleSegments.toIntOrNull()?.coerceIn(1, 32) ?: 0,
                                speedLimitBytesPerSecond = (ruleSpeedKib.toLongOrNull() ?: 0L) * 1024L
                            )
                        )
                        showAddRule = false
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddRule = false }, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) { Text("Cancel") }
            }
        )
    }

    if (showAddShortcut) {
        AlertDialog(
            onDismissRequest = { showAddShortcut = false },
            title = { Text("Add start page shortcut") },
            text = {
                Column {
                    OutlinedTextField(
                        value = shortcutTitle,
                        onValueChange = { shortcutTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(SkinkSpacing.xs))
                    OutlinedTextField(
                        value = shortcutUrl,
                        onValueChange = { shortcutUrl = it },
                        label = { Text("URL (https://…)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = shortcutTitle.isNotBlank() && shortcutUrl.isNotBlank(),
                    onClick = {
                        val url = if (shortcutUrl.startsWith("http://") || shortcutUrl.startsWith("https://")) shortcutUrl.trim()
                        else "https://${shortcutUrl.trim()}"
                        onUpdateSettings { s -> s.copy(startShortcuts = s.startShortcuts + StartShortcut(shortcutTitle.trim(), url)) }
                        showAddShortcut = false
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddShortcut = false }, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) { Text("Cancel") }
            }
        )
    }

    if (showAddEngine) {
        val valid = engineName.isNotBlank() && engineTemplate.contains("%s")
        AlertDialog(
            onDismissRequest = { showAddEngine = false },
            title = { Text("Add search engine") },
            text = {
                Column {
                    OutlinedTextField(
                        value = engineName,
                        onValueChange = { engineName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(SkinkSpacing.xs))
                    OutlinedTextField(
                        value = engineTemplate,
                        onValueChange = { engineTemplate = it },
                        label = { Text("Search URL template") },
                        supportingText = { Text("Use %s where the query goes, for example https://example.com/search?q=%s") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = valid,
                    onClick = {
                        onUpdateSettings { s ->
                            s.copy(customSearchEngines = s.customSearchEngines + SearchEngineEntry(engineName.trim(), engineTemplate.trim()))
                        }
                        showAddEngine = false
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddEngine = false }, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all browsing data?") },
            text = { Text("This permanently deletes your browsing history, cookies, and cached site data. Bookmarks, downloads, and settings are not removed.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearBrowsingData()
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Clear data") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }, modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)) { Text("Cancel") }
            }
        )
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsCategoryContent(
    category: SettingsCategory,
    settings: BrowserSettings,
    showBack: Boolean,
    onBack: () -> Unit,
    onUpdateSettings: ((BrowserSettings) -> BrowserSettings) -> Unit,
    onClearBrowsingData: () -> Unit,
    onCheckUpdates: () -> Unit,
    domainRules: List<DomainRule>,
    onOpenAddRule: () -> Unit,
    onRemoveDomainRule: (DomainRule) -> Unit,
    onOpenAddShortcut: () -> Unit,
    onOpenAddEngine: () -> Unit,
    downloadDirectory: String,
    downloadLocation: DownloadFolderAccess.LocationInfo?,
    onChangeDownloadFolder: (() -> Unit)?,
    onUseAppDownloadFolder: (() -> Unit)?,
    onOpenDownloads: (() -> Unit)?,
    onOpenExtensions: (() -> Unit)?,
    onOpenPasswordsAndData: (() -> Unit)?,
    onOpenSearch: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val context = LocalContext.current
    SkinkFullScreenScaffold(title = category.title, onBack = onBack, showBack = showBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = SkinkSpacing.xxl)
        ) {
            when (category) {
                SettingsCategory.GENERAL -> {
                    SkinkSectionHeader("New tab page")
                    SkinkSettingSwitchRow(
                        title = "Start page shortcuts",
                        subtitle = "Show favourite shortcuts on new empty tabs",
                        checked = settings.showStartPageShortcuts,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showStartPageShortcuts = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Frequently visited",
                        subtitle = "Show sites you visit most often",
                        checked = settings.showNtpFrequentlyVisited,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showNtpFrequentlyVisited = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Bookmarks",
                        subtitle = "Show recent bookmarks",
                        checked = settings.showNtpBookmarks,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showNtpBookmarks = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Recent downloads",
                        subtitle = "Show your latest downloads and torrents",
                        checked = settings.showNtpRecentDownloads,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showNtpRecentDownloads = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Recently closed tabs",
                        subtitle = "Show tabs you can reopen",
                        checked = settings.showNtpRecentlyClosed,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showNtpRecentlyClosed = v) } }
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Start shortcuts")
                    if (settings.startShortcuts.isEmpty()) {
                        Text(
                            "No start page shortcuts yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkinkThemeTokens.semantic.mutedText,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                        )
                    }
                    settings.startShortcuts.forEach { shortcut ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(shortcut.title, style = MaterialTheme.typography.bodyMedium)
                                Text(shortcut.url, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(
                                onClick = {
                                    onUpdateSettings { s -> s.copy(startShortcuts = s.startShortcuts.filterNot { it == shortcut }) }
                                },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Remove") }
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenAddShortcut,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Add shortcut") }
                    SkinkSectionDivider()
                    SkinkSectionHeader("Startup and memory")
                    Text(
                        "Close old tabs",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkChoiceRow(
                        options = listOf(0 to "Never", 7 to "After 7 days", 30 to "After 30 days"),
                        selected = settings.closeOldTabsDays,
                        onSelect = { v -> onUpdateSettings { it.copy(closeOldTabsDays = v) } }
                    )
                    Text(
                        "Skink restores your normal tabs when you open it again and unloads inactive tabs when memory is low.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SettingsLinkRow("Search engines", "Default engine and suggestions", onOpenSearch)
                    SettingsLinkRow("New tab page appearance", "Theme, toolbar and tab layout", onOpenAppearance)
                }

                SettingsCategory.SEARCH -> {
                    SkinkSectionHeader("Default search engine")
                    settings.customSearchEngines.forEach { engine ->
                        val selected = settings.searchEngineTemplate == engine.template
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateSettings { it.copy(searchEngineTemplate = engine.template) } }
                                .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(engine.name, style = MaterialTheme.typography.bodyLarge)
                                Text(engine.template, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (selected) {
                                Text("Default", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            } else {
                                TextButton(
                                    onClick = {
                                        onUpdateSettings { s ->
                                            s.copy(customSearchEngines = s.customSearchEngines.filterNot { it.template == engine.template && it.name == engine.name })
                                        }
                                    },
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                ) { Text("Remove") }
                            }
                        }
                        HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
                    }
                    OutlinedButton(
                        onClick = onOpenAddEngine,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Add search engine") }
                    SkinkSettingSwitchRow(
                        title = "Search suggestions",
                        subtitle = "Show query suggestions while typing in normal tabs",
                        checked = settings.searchSuggestionsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(searchSuggestionsEnabled = v) } }
                    )
                    Text(
                        "Custom engines need a search URL with %s where the query goes. Search suggestions are requests to your current search engine and are disabled in private tabs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }

                SettingsCategory.APPEARANCE -> {
                    SkinkSectionHeader("Theme")
                    SkinkChoiceRow(
                        options = DarkModeOption.entries.map { it to modeLabel(it) },
                        selected = settings.darkMode,
                        onSelect = { v -> onUpdateSettings { it.copy(darkMode = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Dynamic colour",
                        subtitle = "Use colours from your wallpaper on Android 12 and later",
                        checked = settings.allowDynamicColor,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(allowDynamicColor = v) } }
                    )
                    Text(
                        "Private tabs always use a separate dark purple theme so they are easy to recognise.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Toolbar")
                    SkinkSettingSwitchRow(
                        title = "Bottom address bar",
                        subtitle = "Keep controls within reach on phones; tablets use a top toolbar",
                        checked = settings.bottomToolbar,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(bottomToolbar = v) } }
                    )
                    Text(
                        "Toolbar shortcut",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkChoiceRow(
                        options = listOf(
                            ToolbarShortcut.NONE to "None",
                            ToolbarShortcut.DOWNLOADS to "Downloads",
                            ToolbarShortcut.BOOKMARKS to "Bookmarks",
                            ToolbarShortcut.TABS to "Tabs",
                            ToolbarShortcut.EXTENSIONS to "Extensions"
                        ),
                        selected = settings.toolbarShortcut,
                        onSelect = { v -> onUpdateSettings { it.copy(toolbarShortcut = v) } }
                    )
                    Text(
                        "The shortcut adds one button beside the menu, for example to open Downloads in one tap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Tabs")
                    Text(
                        "Tab layout",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkChoiceRow(
                        options = listOf(true to "Grid previews", false to "List"),
                        selected = settings.tabLayoutGrid,
                        onSelect = { v -> onUpdateSettings { it.copy(tabLayoutGrid = v) } }
                    )
                    Text(
                        "Tablets always show a horizontal tab strip above the webpage. This setting controls the tab switcher on phones and when you open tab overview.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Font size")
                    Text(
                        "Page text scale",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkChoiceRow(
                        options = listOf(85 to "85%", 100 to "100%", 115 to "115%", 130 to "130%"),
                        selected = settings.textScalePercent,
                        onSelect = { v -> onUpdateSettings { it.copy(textScalePercent = v) } }
                    )
                    Text(
                        "Changes the default text size for webpages. Android font scaling in system settings is also respected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }

                SettingsCategory.PRIVACY -> {
                    SkinkSectionHeader("Tracking protection")
                    SkinkSettingSwitchRow(
                        title = "Enhanced tracking protection",
                        subtitle = "Block known trackers, cryptominers, and fingerprinters",
                        checked = settings.trackingProtectionEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(trackingProtectionEnabled = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Safe Browsing",
                        subtitle = "Warn about malware, phishing, and harmful sites",
                        checked = settings.safeBrowsingEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(safeBrowsingEnabled = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Global Privacy Control",
                        subtitle = "Send a Do Not Sell or Share signal to websites",
                        checked = settings.gpcEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(gpcEnabled = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Block autoplay",
                        subtitle = "Prevent videos and audio from playing automatically",
                        checked = settings.blockAutoplay,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(blockAutoplay = v) } }
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Private browsing")
                    SkinkSettingSwitchRow(
                        title = "Biometric lock for private tabs",
                        subtitle = "Require device unlock before viewing private tabs",
                        checked = settings.biometricLockPrivateTabs,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(biometricLockPrivateTabs = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Block screenshots in private tabs",
                        subtitle = "Hide private tabs in the recent apps list and block screenshots",
                        checked = settings.blockScreenshotsInPrivate,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(blockScreenshotsInPrivate = v) } }
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("HTTPS-Only mode")
                    SkinkChoiceRow(
                        options = listOf(
                            HttpsOnlyOption.OFF to "Off",
                            HttpsOnlyOption.PRIVATE_ONLY to "Private tabs",
                            HttpsOnlyOption.ALL to "All tabs"
                        ),
                        selected = settings.httpsOnly,
                        onSelect = { v -> onUpdateSettings { it.copy(httpsOnly = v) } }
                    )
                    Text(
                        "When on, Skink upgrades connections to HTTPS and shows a warning before loading an HTTP-only page.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Site permissions and data")
                    Text(
                        "Sites ask for camera, microphone, location, and notification access when they need it. You can allow or deny each request.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSettingSwitchRow(
                        title = "Clear browsing data on exit",
                        subtitle = "Remove history, cookies, and cache when closing Skink",
                        checked = settings.clearDataOnExit,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(clearDataOnExit = v) } }
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)
                    ) {
                        OutlinedButton(
                            onClick = onClearBrowsingData,
                            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Clear all browsing data") }
                        OutlinedButton(
                            onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) },
                            modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Set as default browser") }
                    }
                }

                SettingsCategory.DOWNLOADS -> {
                    SkinkSectionHeader("Download location")
                    val location = downloadLocation ?: downloadDirectory.takeIf { it.isNotBlank() }?.let {
                        DownloadFolderAccess.LocationInfo(
                            treeUri = "",
                            label = "",
                            fallbackPath = it,
                            status = DownloadFolderAccess.AccessStatus.APP_FOLDER
                        )
                    }
                    if (location != null) {
                        Column(
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                        ) {
                            Text(
                                "Save downloaded files to",
                                style = MaterialTheme.typography.bodySmall,
                                color = SkinkThemeTokens.semantic.mutedText
                            )
                            Text(location.displayLabel, style = MaterialTheme.typography.titleMedium)
                            Text(
                                when {
                                    location.accessLost -> "Access lost"
                                    location.usesCustomFolder -> "Selected folder · Android keeps access after restart"
                                    else -> location.displayPath
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (location.accessLost) MaterialTheme.colorScheme.error else SkinkThemeTokens.semantic.mutedText
                            )
                        }
                        if (location.accessLost) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = SkinkShapes.medium,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                            ) {
                                Text(
                                    "Skink cannot access this folder. Android may have revoked permission, or the folder is unavailable. Choose a replacement folder to keep downloading, or use the app download folder.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(SkinkSpacing.md)
                                )
                            }
                        }
                        FlowRow(
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
                        ) {
                            if (onChangeDownloadFolder != null) {
                                Button(
                                    onClick = onChangeDownloadFolder,
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                ) { Text("Change folder") }
                            }
                            if (onUseAppDownloadFolder != null && (location.usesCustomFolder || location.accessLost)) {
                                OutlinedButton(
                                    onClick = onUseAppDownloadFolder,
                                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                ) { Text("Use app folder") }
                            }
                        }
                    }
                    Text(
                        "Android does not allow apps to select protected folders such as Android/data or Android/obb. If you decline folder selection, Skink saves files to its app download folder. Torrents always use the app folder because the torrent engine needs direct file access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    if (onOpenDownloads != null) {
                        OutlinedButton(
                            onClick = onOpenDownloads,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Open downloads and queues") }
                    }
                    SkinkSectionDivider()
                    SkinkSectionHeader("Download engine")
                    Text(
                        "Downloads use multiple segments when the server supports ranged requests. Not every server supports segmented downloads, and more connections do not always mean faster speeds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Download rules")
                    Text(
                        "Site rules set per-domain connection limits and speed limits. Changes apply to new connections.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    if (domainRules.isEmpty()) {
                        Text(
                            "No site rules yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SkinkThemeTokens.semantic.mutedText,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                        )
                    }
                    domainRules.forEach { rule ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.domain, style = MaterialTheme.typography.bodyMedium)
                                val parts = buildList {
                                    if (rule.includeSubdomains) add("subdomains")
                                    if (rule.maxSegments > 0) add("${rule.maxSegments} connections")
                                    if (rule.speedLimitBytesPerSecond > 0) add("${rule.speedLimitBytesPerSecond / 1024} KiB/s")
                                }
                                Text(
                                    parts.joinToString(" · ").ifBlank { "No limits" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SkinkThemeTokens.semantic.mutedText
                                )
                            }
                            TextButton(
                                onClick = { onRemoveDomainRule(rule) },
                                modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                            ) { Text("Remove") }
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenAddRule,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Add rule") }
                    SkinkSectionDivider()
                    SkinkSectionHeader("BitTorrent")
                    SkinkSettingSwitchRow(
                        title = "Ask before adding torrents",
                        subtitle = "Confirm magnet links and .torrent files before they start",
                        checked = settings.askBeforeAddingTorrent,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(askBeforeAddingTorrent = v) } }
                    )
                    SkinkSettingSwitchRow(
                        title = "Upload only on unmetered networks",
                        subtitle = "Pause seeding when your connection is metered",
                        checked = settings.torrentUploadOnlyOnUnmetered,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(torrentUploadOnlyOnUnmetered = v) } }
                    )
                    Text(
                        "Stop seeding at ratio",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkChoiceRow(
                        options = listOf(0.5f to "0.5", 1.0f to "1.0", 1.5f to "1.5", 2.0f to "2.0", 0f to "Never"),
                        selected = settings.torrentStopSeedingRatio,
                        onSelect = { v -> onUpdateSettings { it.copy(torrentStopSeedingRatio = v) } }
                    )
                    Text(
                        "Maximum peers per torrent",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkChoiceRow(
                        options = listOf(30 to "30", 60 to "60", 100 to "100", 200 to "200"),
                        selected = settings.torrentMaxConnections,
                        onSelect = { v -> onUpdateSettings { it.copy(torrentMaxConnections = v) } }
                    )
                    Text(
                        "Torrent commands such as pause, limits, and queue management are in the Downloads section. Uploads run over the BitTorrent network and peers can see your IP address.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }

                SettingsCategory.EXTENSIONS -> {
                    SkinkSectionHeader("Extensions")
                    Text(
                        "Skink supports Manifest V2 background pages and Manifest V3 service workers through GeckoView. Toolbar actions, popups, options pages, and permission requests come from each extension's manifest.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    if (onOpenExtensions != null) {
                        OutlinedButton(
                            onClick = onOpenExtensions,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Manage extensions") }
                    }
                    SkinkSectionDivider()
                    SkinkSectionHeader("What Skink can show")
                    Text(
                        "• Installed extensions with name, developer, version, and enabled state\n" +
                            "• Required permissions and host access from the manifest\n" +
                            "• Optional permissions that an extension can request later\n" +
                            "• Extension errors reported by the engine\n" +
                            "• Private browsing permission per extension",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    Text(
                        "Manifest version, service worker status, and per-site access controls are not exposed by GeckoView, so Skink does not show controls that the engine cannot enforce.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Permissions in private tabs")
                    Text(
                        "Extensions are off in private tabs unless you allow them in the extension details screen. Installed extensions update through the extension manager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }

                SettingsCategory.ADVANCED -> {
                    SkinkSectionHeader("DNS-over-HTTPS")
                    SkinkChoiceRow(
                        options = listOf(
                            DohOption.OFF to "System",
                            DohOption.CLOUDFLARE to "Cloudflare",
                            DohOption.QUAD9 to "Quad9",
                            DohOption.GOOGLE to "Google",
                            DohOption.CUSTOM to "Custom"
                        ),
                        selected = settings.dohOption,
                        onSelect = { v -> onUpdateSettings { it.copy(dohOption = v) } }
                    )
                    if (settings.dohOption == DohOption.CUSTOM) {
                        OutlinedTextField(
                            value = settings.dohCustomUrl,
                            onValueChange = { v -> onUpdateSettings { it.copy(dohCustomUrl = v.trim()) } },
                            label = { Text("Custom DoH URL (https://…)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                        )
                    }
                    Text(
                        "DNS-over-HTTPS encrypts domain lookups. If the selected resolver is unreachable, pages may fail to load until you choose another option.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Web engine")
                    Text(
                        "Skink uses GeckoView for page rendering and WebExtensions, and libtorrent4j for BitTorrent. JavaScript runs per site and can be turned off per site only where the engine supports it; desktop site mode is available per tab from the browser menu and Page information.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Passwords, import and backup")
                    if (onOpenPasswordsAndData != null) {
                        OutlinedButton(
                            onClick = onOpenPasswordsAndData,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                        ) { Text("Passwords and data tools") }
                    }
                    Text(
                        "Export or import bookmarks and passwords, and create or restore encrypted local backups from the data tools screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Privacy and security shortcuts")
                    SettingsLinkRow("Privacy and security settings", "HTTPS-Only, tracking protection, site permissions", onOpenPrivacy)
                }

                SettingsCategory.ABOUT -> {
                    SkinkSectionHeader("About Skink")
                    Text(
                        "Skink Browser ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    Text(
                        "Package: ${BuildConfig.APPLICATION_ID}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    SkinkSectionDivider()
                    SkinkSectionHeader("Diagnostics")
                    Text(
                        (if (settings.safeBrowsingEnabled) "Safe Browsing is active." else "Safe Browsing is off.") +
                            " Passkeys are not working until Google approves ${BuildConfig.APPLICATION_ID} for privileged browser access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    Text(
                        "Web engine: GeckoView (Manifest V2 and V3 extensions). Torrent engine: libtorrent4j.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                    if (AppUpdater.isBuildStale()) {
                        Text(
                            "This build is over 60 days old. Check GitHub Releases for an update.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                        )
                    }
                    SkinkSectionDivider()
                    SkinkSectionHeader("Updates")
                    OutlinedButton(
                        onClick = onCheckUpdates,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm).fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                    ) { Text("Check for updates (${BuildConfig.VERSION_NAME})") }
                    Text(
                        "Updates are downloaded from GitHub Releases and verified before installation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText,
                        modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SkinkChoiceRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs),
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
private fun SettingsLinkRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText)
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = SkinkThemeTokens.semantic.mutedText,
            modifier = Modifier.size(SkinkSizes.iconMd)
        )
    }
}

private fun modeLabel(option: DarkModeOption): String = when (option) {
    DarkModeOption.SYSTEM -> "System"
    DarkModeOption.LIGHT -> "Light"
    DarkModeOption.DARK -> "Dark"
}
