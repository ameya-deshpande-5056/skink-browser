package org.skink.browser.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import kotlinx.coroutines.launch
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeOff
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
import androidx.compose.ui.draw.clip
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
import org.skink.browser.ui.theme.ChromeThemeTokens
import org.skink.browser.ui.theme.isDesktopTabletLayout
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
    onOpenPasswordsAndData: (() -> Unit)? = null,
    showBack: Boolean = true,
    embedded: Boolean = false
) {
    val chrome = ChromeThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<SettingsCategory?>(null) }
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

    val filteredCategories = remember(searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) SettingsCategory.entries
        else SettingsCategory.entries.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.subtitle.contains(q, ignoreCase = true) ||
                categoryKeywords(it).contains(q, ignoreCase = true)
        }
    }

    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxSize(),
        color = chrome.omnibox,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (embedded) Modifier
                else Modifier.statusBarsPadding().navigationBarsPadding().imePadding()
            )
    ) {
        val twoPane = isDesktopTabletLayout(maxWidth)
        val isExpandedPane = maxWidth >= 840.dp
        val activeCategory = if (twoPane) {
            selected?.takeIf { it in filteredCategories } ?: filteredCategories.firstOrNull() ?: SettingsCategory.GENERAL
        } else {
            selected
        }

        val categoryContent: @Composable (SettingsCategory, Boolean) -> Unit = { category, paneShowBack ->
            SettingsCategoryContent(
                category = category,
                settings = settings,
                showBack = paneShowBack,
                onBack = { if (twoPane) onBack() else selected = null },
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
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
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(if (isExpandedPane) SkinkSizes.settingsNavWidth else SkinkSizes.settingsNavWidthMedium)
                        .fillMaxHeight()
                        .background(chrome.toolbar)
                ) {
                    SettingsHeaderWithSearch(
                        title = "Settings",
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        showBack = showBack,
                        onBack = onBack,
                        showSearch = true
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filteredCategories, key = { it.name }) { category ->
                            val isSelected = category == activeCategory
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) chrome.omniboxFocusRing.copy(alpha = 0.14f)
                                        else androidx.compose.ui.graphics.Color.Transparent
                                    )
                                    .clickable { selected = category }
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    category.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) chrome.omniboxFocusRing else chrome.iconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    category.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isSelected) chrome.omniboxFocusRing else chrome.primaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(chrome.tabDivider.copy(alpha = 0.55f))
                )
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    categoryContent(activeCategory ?: SettingsCategory.GENERAL, false)
                }
            }
        } else {
            val category = activeCategory
            if (category == null) {
                Column(modifier = Modifier.fillMaxSize().background(chrome.omnibox)) {
                    SettingsHeaderWithSearch(
                        title = "Settings",
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        showBack = showBack,
                        onBack = onBack,
                        showSearch = true
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item(key = "categories-card") {
                            SettingsGroupCard {
                                if (filteredCategories.isEmpty()) {
                                    Text(
                                        "No settings match \"$searchQuery\".",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = chrome.secondaryText,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                } else {
                                    filteredCategories.forEachIndexed { index, cat ->
                                        SettingsActionRow(
                                            title = cat.title,
                                            subtitle = cat.subtitle,
                                            icon = cat.icon,
                                            onClick = { selected = cat }
                                        )
                                        if (index < filteredCategories.lastIndex) {
                                            SettingsRowDivider()
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "footer") {
                            Text(
                                "Skink ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = chrome.secondaryText,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                categoryContent(category, true)
            }
        }
    }
    }

    if (showAddRule) {
        AlertDialog(
            onDismissRequest = { showAddRule = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = chrome.activeTab,
            title = { Text("Add download rule", color = chrome.primaryText) },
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
            shape = RoundedCornerShape(24.dp),
            containerColor = chrome.activeTab,
            title = { Text("Add start page shortcut", color = chrome.primaryText) },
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
            shape = RoundedCornerShape(24.dp),
            containerColor = chrome.activeTab,
            title = { Text("Add search engine", color = chrome.primaryText) },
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
            shape = RoundedCornerShape(24.dp),
            containerColor = chrome.activeTab,
            title = { Text("Clear all browsing data?", color = chrome.primaryText) },
            text = { Text("This permanently deletes your browsing history, cookies, and cached site data. Bookmarks, downloads, and settings are not removed.", color = chrome.secondaryText) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearBrowsingData()
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Clear data", color = MaterialTheme.colorScheme.error) }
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
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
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
    val chrome = ChromeThemeTokens.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(chrome.omnibox)
    ) {
        SettingsHeaderWithSearch(
            title = category.title,
            searchQuery = searchQuery,
            onSearchQueryChange = onSearchQueryChange,
            showBack = showBack,
            onBack = onBack,
            showSearch = showBack
        )
        Column(
            modifier = Modifier
                .weight(1f)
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
                            Text(
                                shortcut.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                shortcut.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                    val chrome = ChromeThemeTokens.colors
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsGroupCard(title = "Current local protections") {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val tpLevel = settings.effectiveTrackingProtectionLevel()
                                SettingsProtectionChip(
                                    label = when (tpLevel) {
                                        org.skink.browser.data.TrackingProtectionLevel.OFF -> "Tracking: Off"
                                        org.skink.browser.data.TrackingProtectionLevel.STANDARD -> "Tracking: Standard"
                                        org.skink.browser.data.TrackingProtectionLevel.STRICT -> "Tracking: Strict"
                                    },
                                    active = tpLevel != org.skink.browser.data.TrackingProtectionLevel.OFF,
                                    icon = Icons.Rounded.Shield
                                )
                                SettingsProtectionChip(
                                    label = if (settings.safeBrowsingEnabled) "Safe Browsing" else "Safe Browsing off",
                                    active = settings.safeBrowsingEnabled,
                                    icon = Icons.Rounded.Security
                                )
                                SettingsProtectionChip(
                                    label = when (settings.httpsOnly) {
                                        HttpsOnlyOption.ALL -> "HTTPS-Only: All"
                                        HttpsOnlyOption.PRIVATE_ONLY -> "HTTPS-Only: Private"
                                        HttpsOnlyOption.OFF -> "HTTPS-Only: Off"
                                    },
                                    active = settings.httpsOnly != HttpsOnlyOption.OFF,
                                    icon = Icons.Rounded.Https
                                )
                                SettingsProtectionChip(
                                    label = if (settings.dohOption != DohOption.OFF) "DoH active" else "System DNS",
                                    active = settings.dohOption != DohOption.OFF,
                                    icon = Icons.Rounded.Dns
                                )
                                SettingsProtectionChip(
                                    label = if (settings.gpcEnabled) "GPC signal" else "GPC off",
                                    active = settings.gpcEnabled,
                                    icon = Icons.Rounded.PrivacyTip
                                )
                            }
                        }

                        SettingsGroupCard(title = "Tracking & connections") {
                            val tpLevel = settings.effectiveTrackingProtectionLevel()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SettingsIconCircle(icon = Icons.Rounded.Shield)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Enhanced tracking protection",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = when (tpLevel) {
                                                org.skink.browser.data.TrackingProtectionLevel.OFF ->
                                                    "Disabled in GeckoView — rely on extensions like uBlock Origin"
                                                org.skink.browser.data.TrackingProtectionLevel.STANDARD ->
                                                    "Balanced protection against known trackers and cryptominers"
                                                org.skink.browser.data.TrackingProtectionLevel.STRICT ->
                                                    "Strongest blocking — may break embedded players and challenge pages"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        org.skink.browser.data.TrackingProtectionLevel.OFF to "Off",
                                        org.skink.browser.data.TrackingProtectionLevel.STANDARD to "Standard",
                                        org.skink.browser.data.TrackingProtectionLevel.STRICT to "Strict"
                                    ).forEach { (level, label) ->
                                        val selected = tpLevel == level
                                        Surface(
                                            shape = CircleShape,
                                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    onUpdateSettings {
                                                        it.copy(
                                                            trackingProtectionLevel = level,
                                                            trackingProtectionEnabled = level != org.skink.browser.data.TrackingProtectionLevel.OFF
                                                        )
                                                    }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                                    else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Text(
                                "Cookie prompts are handled via content-blocker filter lists rather than an engine banner toggle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = chrome.secondaryText,
                                modifier = Modifier.padding(start = 64.dp, end = 16.dp, bottom = 10.dp)
                            )
                            SettingsRowDivider()
                            SettingsSwitchRow(
                                title = "Safe Browsing",
                                subtitle = "Warn about malware, phishing, and harmful sites",
                                icon = Icons.Rounded.Security,
                                checked = settings.safeBrowsingEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(safeBrowsingEnabled = v) } }
                            )
                            SettingsRowDivider()
                            SettingsSwitchRow(
                                title = "Global Privacy Control",
                                subtitle = "Send a Do Not Sell or Share header to websites",
                                icon = Icons.Rounded.PrivacyTip,
                                checked = settings.gpcEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(gpcEnabled = v) } }
                            )
                            SettingsRowDivider()
                            SettingsSwitchRow(
                                title = "Block autoplay",
                                subtitle = "Stop videos and audio from playing automatically",
                                icon = Icons.Rounded.VolumeOff,
                                checked = settings.blockAutoplay,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(blockAutoplay = v) } }
                            )
                        }

                        SettingsGroupCard(title = "HTTPS-Only mode") {
                            SettingsRadioOptionRow(
                                title = "Off",
                                subtitle = "Allow unencrypted HTTP pages without warning",
                                icon = Icons.Rounded.Https,
                                selected = settings.httpsOnly == HttpsOnlyOption.OFF,
                                onSelect = { onUpdateSettings { it.copy(httpsOnly = HttpsOnlyOption.OFF) } }
                            )
                            SettingsRowDivider()
                            SettingsRadioOptionRow(
                                title = "Private tabs only",
                                subtitle = "Upgrade connections in private browsing sessions",
                                icon = Icons.Rounded.Https,
                                selected = settings.httpsOnly == HttpsOnlyOption.PRIVATE_ONLY,
                                onSelect = { onUpdateSettings { it.copy(httpsOnly = HttpsOnlyOption.PRIVATE_ONLY) } }
                            )
                            SettingsRowDivider()
                            SettingsRadioOptionRow(
                                title = "All tabs (Strict)",
                                subtitle = "Upgrade every connection and warn before loading HTTP",
                                icon = Icons.Rounded.Https,
                                selected = settings.httpsOnly == HttpsOnlyOption.ALL,
                                onSelect = { onUpdateSettings { it.copy(httpsOnly = HttpsOnlyOption.ALL) } }
                            )
                        }

                        SettingsGroupCard(title = "Private browsing & lock") {
                            SettingsSwitchRow(
                                title = "Biometric lock for private tabs",
                                subtitle = "Require device unlock before viewing private tabs",
                                icon = Icons.Rounded.Fingerprint,
                                checked = settings.biometricLockPrivateTabs,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(biometricLockPrivateTabs = v) } }
                            )
                            SettingsRowDivider()
                            SettingsSwitchRow(
                                title = "Block screenshots in private tabs",
                                subtitle = "Hide private tabs in recents and prevent screenshots",
                                icon = Icons.Rounded.NoPhotography,
                                checked = settings.blockScreenshotsInPrivate,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(blockScreenshotsInPrivate = v) } }
                            )
                        }

                        SettingsGroupCard(title = "Browsing data & system") {
                            SettingsSwitchRow(
                                title = "Clear browsing data on exit",
                                subtitle = "Remove history, cookies, and cache when closing",
                                icon = Icons.Rounded.DeleteSweep,
                                checked = settings.clearDataOnExit,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(clearDataOnExit = v) } }
                            )
                            SettingsRowDivider()
                            SettingsActionRow(
                                title = "Clear all browsing data",
                                subtitle = "Delete history, cookies, and cached site data now",
                                icon = Icons.Rounded.DeleteSweep,
                                destructive = true,
                                onClick = onClearBrowsingData
                            )
                            SettingsRowDivider()
                            SettingsActionRow(
                                title = "Set as default browser",
                                subtitle = "Open system default browser settings",
                                icon = Icons.Rounded.OpenInBrowser,
                                onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
                            )
                        }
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
                    SkinkSettingSwitchRow(
                        title = "Sort downloads into subfolders",
                        subtitle = "Group saved files into Videos, Music, Images, Documents, Compressed, Programs, Torrents, and General",
                        checked = settings.categorizeDownloadsByType,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(categorizeDownloadsByType = v) } }
                    )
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
                    val chrome = ChromeThemeTokens.colors
                    val customDohInvalid = settings.dohOption == DohOption.CUSTOM &&
                        settings.dohCustomUrl.isNotBlank() &&
                        !isValidCustomDohUrl(settings.dohCustomUrl)
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SettingsGroupCard(title = "DNS-over-HTTPS (DoH)") {
                            SettingsRadioOptionRow(
                                title = "System DNS",
                                subtitle = "Use the network's default DNS resolver",
                                icon = Icons.Rounded.Dns,
                                selected = settings.dohOption == DohOption.OFF,
                                onSelect = { onUpdateSettings { it.copy(dohOption = DohOption.OFF) } }
                            )
                            SettingsRowDivider()
                            SettingsRadioOptionRow(
                                title = "Cloudflare",
                                subtitle = "https://cloudflare-dns.com/dns-query",
                                icon = Icons.Rounded.Dns,
                                selected = settings.dohOption == DohOption.CLOUDFLARE,
                                onSelect = { onUpdateSettings { it.copy(dohOption = DohOption.CLOUDFLARE) } }
                            )
                            SettingsRowDivider()
                            SettingsRadioOptionRow(
                                title = "Quad9",
                                subtitle = "https://dns.quad9.net/dns-query",
                                icon = Icons.Rounded.Dns,
                                selected = settings.dohOption == DohOption.QUAD9,
                                onSelect = { onUpdateSettings { it.copy(dohOption = DohOption.QUAD9) } }
                            )
                            SettingsRowDivider()
                            SettingsRadioOptionRow(
                                title = "Google",
                                subtitle = "https://dns.google/dns-query",
                                icon = Icons.Rounded.Dns,
                                selected = settings.dohOption == DohOption.GOOGLE,
                                onSelect = { onUpdateSettings { it.copy(dohOption = DohOption.GOOGLE) } }
                            )
                            SettingsRowDivider()
                            SettingsRadioOptionRow(
                                title = "Custom provider",
                                subtitle = "Specify an HTTPS DNS-over-HTTPS endpoint",
                                icon = Icons.Rounded.Dns,
                                selected = settings.dohOption == DohOption.CUSTOM,
                                onSelect = { onUpdateSettings { it.copy(dohOption = DohOption.CUSTOM) } }
                            )
                            if (settings.dohOption == DohOption.CUSTOM) {
                                OutlinedTextField(
                                    value = settings.dohCustomUrl,
                                    onValueChange = { v -> onUpdateSettings { it.copy(dohCustomUrl = v.trim()) } },
                                    label = { Text("Custom DoH URL (https://…)") },
                                    isError = customDohInvalid,
                                    supportingText = {
                                        Text(
                                            if (customDohInvalid) "Enter a valid https:// URL with a hostname."
                                            else "Resolver validation stays enforced by the network engine."
                                        )
                                    },
                                    singleLine = true,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                )
                            }
                            Text(
                                "DNS-over-HTTPS encrypts domain lookups. Downloads and Reader view follow the same DoH option.",
                                style = MaterialTheme.typography.bodySmall,
                                color = chrome.secondaryText,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }

                        SettingsGroupCard(title = "Proxy (downloads and reader view)") {
                            OutlinedTextField(
                                value = settings.proxyUrl,
                                onValueChange = { v -> onUpdateSettings { it.copy(proxyUrl = v.trim()) } },
                                label = { Text("Proxy URL (http://host:port or socks5://host:port)") },
                                singleLine = true,
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                            Text(
                                "Used by downloads without a per-request proxy and by Reader view fetches. Leave blank for direct connections.",
                                style = MaterialTheme.typography.bodySmall,
                                color = chrome.secondaryText,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                            )
                        }

                        SettingsGroupCard(title = "Vault, import & encrypted backup") {
                            if (onOpenPasswordsAndData != null) {
                                SettingsActionRow(
                                    title = "Local autofill vault & data tools",
                                    subtitle = "Encrypted backup, bookmark & credential import/export",
                                    icon = Icons.Rounded.Key,
                                    onClick = onOpenPasswordsAndData
                                )
                                SettingsRowDivider()
                            }
                            SettingsActionRow(
                                title = "Privacy and security settings",
                                subtitle = "Tracking protection, HTTPS-Only, biometric lock",
                                icon = Icons.Rounded.Policy,
                                onClick = onOpenPrivacy
                            )
                        }

                        SettingsGroupCard(title = "Web engine") {
                            Text(
                                "GeckoView renders webpages and runs WebExtensions; libtorrent4j powers BitTorrent. Desktop site mode is available per tab from the menu and Page information.",
                                style = MaterialTheme.typography.bodySmall,
                                color = chrome.secondaryText,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                SettingsCategory.ABOUT -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val scope = androidx.compose.runtime.rememberCoroutineScope()
                    var reports by remember { mutableStateOf(org.skink.browser.features.DiagnosticsStore.listReports(context)) }
                    var viewingReport by remember { mutableStateOf<java.io.File?>(null) }
                    var showReleaseNotes by remember { mutableStateOf(false) }
                    var confirmClearLogs by remember { mutableStateOf(false) }
                    var pendingExportFile by remember { mutableStateOf<java.io.File?>(null) }
                    val exportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain")
                    ) { uri ->
                        val src = pendingExportFile
                        pendingExportFile = null
                        if (uri != null && src != null && src.exists()) {
                            runCatching {
                                context.contentResolver.openOutputStream(uri)?.use { out ->
                                    src.inputStream().use { input -> input.copyTo(out) }
                                }
                            }.onSuccess {
                                android.widget.Toast.makeText(context, "Saved ${src.name}", android.widget.Toast.LENGTH_SHORT).show()
                            }.onFailure {
                                android.widget.Toast.makeText(context, "Failed to save log", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        }
                    }

                    SettingsGroupCard(title = "About Skink") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "Skink Browser ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Package: ${BuildConfig.APPLICATION_ID}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}) · ${android.os.Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (AppUpdater.isBuildStale()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    "This build is over 60 days old. Check GitHub Releases for an update.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        SettingsRowDivider()
                        SettingsActionRow(
                            title = "Check for updates (${BuildConfig.VERSION_NAME})",
                            subtitle = "Downloaded from GitHub Releases and verified before install",
                            icon = Icons.Rounded.Refresh,
                            onClick = onCheckUpdates
                        )
                        SettingsRowDivider()
                        SettingsActionRow(
                            title = "Release notes & changelog",
                            subtitle = "View what changed in each release",
                            icon = Icons.Rounded.Info,
                            onClick = { showReleaseNotes = true }
                        )
                    }

                    SettingsGroupCard(title = "Diagnostics") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                (if (settings.safeBrowsingEnabled) "Safe Browsing is active." else "Safe Browsing is off.") +
                                    " Passkeys are not working until Google approves ${BuildConfig.APPLICATION_ID} for privileged browser access.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Cookie prompts are handled via content-blocker filter lists rather than an engine banner toggle.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SettingsGroupCard(title = "External components & dependencies") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            org.skink.browser.features.DiagnosticsStore.components.forEachIndexed { idx, comp ->
                                if (idx > 0) SettingsRowDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            comp.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (comp.license.isNotBlank()) {
                                            Text(
                                                comp.license,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        comp.version,
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = chrome.omniboxFocusRing
                                    )
                                }
                            }
                        }
                    }

                    SettingsGroupCard(title = "Logs & crash reports") {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Logs and crash reports are saved locally on your device. Nothing is uploaded automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                                val result = org.skink.browser.features.DiagnosticsStore.captureLogSnapshot(context)
                                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                    reports = org.skink.browser.features.DiagnosticsStore.listReports(context)
                                                    result.onSuccess { f ->
                                                        android.widget.Toast.makeText(context, "Saved ${f.name}", android.widget.Toast.LENGTH_SHORT).show()
                                                    }.onFailure { err ->
                                                        android.widget.Toast.makeText(context, "Log capture failed: ${err.message}", android.widget.Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f).sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                    ) {
                                        Text("Record log snapshot")
                                    }
                                    if (reports.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = { confirmClearLogs = true },
                                            modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                                        ) { Text("Clear all") }
                                    }
                                }
                                if (reports.isEmpty()) {
                                    Text(
                                        "No saved logs or crash reports yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (reports.isNotEmpty()) {
                                reports.forEach { file ->
                                    SettingsRowDivider()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { viewingReport = file }
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                file.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${(file.length() / 1024L).coerceAtLeast(1L)} KB",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        TextButton(onClick = {
                                            pendingExportFile = file
                                            exportLauncher.launch(file.name)
                                        }) { Text("Save") }
                                        TextButton(onClick = {
                                            val text = runCatching { file.readText() }.getOrDefault("")
                                            val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(android.content.Intent.EXTRA_SUBJECT, file.name)
                                                putExtra(android.content.Intent.EXTRA_TEXT, text.take(100_000))
                                            }
                                            context.startActivity(android.content.Intent.createChooser(share, "Share log"))
                                        }) { Text("Share") }
                                    }
                                }
                            }
                        }
                    }

                    viewingReport?.let { file ->
                        val preview = remember(file) {
                            runCatching { file.readText().take(20_000) }.getOrDefault("Could not read file.")
                        }
                        AlertDialog(
                            onDismissRequest = { viewingReport = null },
                            title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 360.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    Text(
                                        preview,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                                        color = chrome.primaryText
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { viewingReport = null }) { Text("Close") }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    org.skink.browser.features.DiagnosticsStore.deleteReport(file)
                                    reports = org.skink.browser.features.DiagnosticsStore.listReports(context)
                                    viewingReport = null
                                }) { Text("Delete") }
                            }
                        )
                    }

                    if (showReleaseNotes) {
                        val changelogMd = remember {
                            runCatching {
                                context.assets.open("CHANGELOG.md").bufferedReader().use { it.readText() }
                            }.getOrDefault("# Changelog\n\nNo bundled release notes found.")
                        }
                        AlertDialog(
                            onDismissRequest = { showReleaseNotes = false },
                            title = { Text("Release notes & changelog") },
                            text = {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 460.dp)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    org.skink.browser.ui.components.SimpleMarkdownView(markdown = changelogMd)
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showReleaseNotes = false }) { Text("Close") }
                            }
                        )
                    }

                    if (confirmClearLogs) {
                        AlertDialog(
                            onDismissRequest = { confirmClearLogs = false },
                            title = { Text("Clear all saved logs?") },
                            text = { Text("This deletes ${reports.size} saved log and crash report file(s) from this device.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    org.skink.browser.features.DiagnosticsStore.clearAll(context)
                                    reports = emptyList()
                                    confirmClearLogs = false
                                }) { Text("Clear all") }
                            },
                            dismissButton = {
                                TextButton(onClick = { confirmClearLogs = false }) { Text("Cancel") }
                            }
                        )
                    }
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

private fun categoryKeywords(category: SettingsCategory): String = when (category) {
    SettingsCategory.GENERAL -> "startup new tab shortcuts bookmarks downloads closed"
    SettingsCategory.SEARCH -> "search engine duckduckgo google wikipedia suggestions custom"
    SettingsCategory.APPEARANCE -> "theme dark light dynamic color bottom toolbar tabs grid font scale"
    SettingsCategory.PRIVACY -> "tracking strict cookie filter safe browsing gpc autoplay https biometric lock screenshot clear exit"
    SettingsCategory.DOWNLOADS -> "storage folder saf rules domain torrent seeding ratio peers queue"
    SettingsCategory.EXTENSIONS -> "add-ons manifest permissions private"
    SettingsCategory.ADVANCED -> "dns doh cloudflare quad9 google custom proxy vault backup import export passwords"
    SettingsCategory.ABOUT -> "version update diagnostics geckoview libtorrent"
}
