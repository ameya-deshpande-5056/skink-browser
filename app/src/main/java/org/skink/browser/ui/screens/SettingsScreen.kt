package org.skink.browser.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import org.skink.browser.BuildConfig
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.DarkModeOption
import org.skink.browser.data.DohOption
import org.skink.browser.data.HttpsOnlyOption
import org.skink.browser.data.StartShortcut
import org.skink.browser.downloads.DomainRule
import org.skink.browser.ui.components.SkinkFullScreenScaffold
import org.skink.browser.ui.components.SkinkSectionHeader
import org.skink.browser.ui.components.SkinkSettingSwitchRow
import org.skink.browser.ui.theme.SkinkSpacing
import org.skink.browser.ui.theme.SkinkThemeTokens
import org.skink.browser.update.AppUpdater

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
    onRemoveDomainRule: (DomainRule) -> Unit = {}
) {
    val context = LocalContext.current
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAddRule by remember { mutableStateOf(false) }
    var ruleDomain by remember { mutableStateOf("") }
    var ruleSegments by remember { mutableStateOf("") }
    var ruleSpeedKib by remember { mutableStateOf("") }
    var ruleSubdomains by remember { mutableStateOf(true) }
    var showAddShortcut by remember { mutableStateOf(false) }
    var shortcutTitle by remember { mutableStateOf("") }
    var shortcutUrl by remember { mutableStateOf("") }

    SkinkFullScreenScaffold(title = "Settings", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            SkinkSectionHeader("Toolbar and appearance")
            SkinkSettingSwitchRow(
                title = "Bottom address bar",
                subtitle = "Keep controls within reach for one-handed use",
                checked = settings.bottomToolbar,
                onCheckedChange = { v -> onUpdateSettings { it.copy(bottomToolbar = v) } }
            )
            SkinkSettingSwitchRow(
                title = "Start page shortcuts",
                subtitle = "Show quick links on new empty tabs",
                checked = settings.showStartPageShortcuts,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showStartPageShortcuts = v) } }
            )
            Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)) {
                settings.startShortcuts.forEach { shortcut ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(shortcut.title, style = MaterialTheme.typography.bodyMedium)
                            Text(shortcut.url, style = MaterialTheme.typography.bodySmall, color = SkinkThemeTokens.semantic.mutedText)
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
                    onClick = { shortcutTitle = ""; shortcutUrl = ""; showAddShortcut = true },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Add shortcut") }
            }
            Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(SkinkSpacing.xs))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                    DarkModeOption.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.darkMode == mode,
                            onClick = { onUpdateSettings { it.copy(darkMode = mode) } },
                            label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }

            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
            SkinkSectionHeader("Search")
            SkinkSettingSwitchRow(
                title = "Search suggestions",
                subtitle = "Show query suggestions while typing in normal tabs",
                checked = settings.searchSuggestionsEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(searchSuggestionsEnabled = v) } }
            )

            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
            SkinkSectionHeader("Privacy and security")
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
            SkinkSettingSwitchRow(
                title = "Clear browsing data on exit",
                subtitle = "Remove history, cookies, and cache when closing Skink",
                checked = settings.clearDataOnExit,
                onCheckedChange = { v -> onUpdateSettings { it.copy(clearDataOnExit = v) } }
            )

            Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)) {
                Text("HTTPS-Only mode", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(SkinkSpacing.xs))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                    HttpsOnlyOption.entries.forEach { opt ->
                        val label = when (opt) {
                            HttpsOnlyOption.OFF -> "Off"
                            HttpsOnlyOption.PRIVATE_ONLY -> "Private tabs"
                            HttpsOnlyOption.ALL -> "All tabs"
                        }
                        FilterChip(
                            selected = settings.httpsOnly == opt,
                            onClick = { onUpdateSettings { it.copy(httpsOnly = opt) } },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)) {
                Text("DNS-over-HTTPS", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(SkinkSpacing.xs))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(SkinkSpacing.sm)) {
                    listOf(DohOption.OFF, DohOption.CLOUDFLARE, DohOption.QUAD9, DohOption.GOOGLE, DohOption.CUSTOM).forEach { opt ->
                        val label = when (opt) {
                            DohOption.OFF -> "System"
                            DohOption.CLOUDFLARE -> "Cloudflare"
                            DohOption.QUAD9 -> "Quad9"
                            DohOption.GOOGLE -> "Google"
                            DohOption.CUSTOM -> "Custom"
                        }
                        FilterChip(
                            selected = settings.dohOption == opt,
                            onClick = { onUpdateSettings { it.copy(dohOption = opt) } },
                            label = { Text(label) }
                        )
                    }
                }
                if (settings.dohOption == DohOption.CUSTOM) {
                    Spacer(Modifier.height(SkinkSpacing.xs))
                    OutlinedTextField(
                        value = settings.dohCustomUrl,
                        onValueChange = { v -> onUpdateSettings { it.copy(dohCustomUrl = v.trim()) } },
                        label = { Text("Custom DoH URL (https://…)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm)) {
                OutlinedButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Clear all browsing data") }
                Spacer(Modifier.height(SkinkSpacing.sm))
                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Set as default browser") }
            }

            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
            SkinkSectionHeader("Download rules")
            Column(modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.xs)) {
                if (domainRules.isEmpty()) {
                    Text(
                        "No site rules yet. Rules set per-site connection count and speed limit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SkinkThemeTokens.semantic.mutedText
                    )
                }
                domainRules.forEach { rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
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
                    onClick = {
                        ruleDomain = ""; ruleSegments = ""; ruleSpeedKib = ""; ruleSubdomains = true
                        showAddRule = true
                    },
                    modifier = Modifier.sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Add rule") }
            }

            HorizontalDivider(color = SkinkThemeTokens.semantic.divider)
            SkinkSectionHeader("Safety check and updates")
            Column(
                modifier = Modifier.padding(horizontal = SkinkSpacing.lg, vertical = SkinkSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(SkinkSpacing.xs)
            ) {
                Text(
                    (if (settings.safeBrowsingEnabled) "Safe Browsing is active." else "Safe Browsing is off.") +
                        " Passkeys are not working until Google approves ${BuildConfig.APPLICATION_ID} for privileged browser access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SkinkThemeTokens.semantic.mutedText
                )
                if (AppUpdater.isBuildStale()) {
                    Text(
                        "This build is over 60 days old. Check GitHub Releases for an update.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(SkinkSpacing.xs))
                OutlinedButton(
                    onClick = onCheckUpdates,
                    modifier = Modifier.fillMaxWidth().sizeIn(minHeight = SkinkSpacing.touchTargetMin)
                ) { Text("Check for updates (${BuildConfig.VERSION_NAME})") }
            }
            Spacer(Modifier.height(SkinkSpacing.xl))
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
                    OutlinedTextField(
                        value = ruleSegments,
                        onValueChange = { ruleSegments = it.filter(Char::isDigit) },
                        label = { Text("Max connections (empty = no limit)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddRule = false }) { Text("Cancel") } }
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
                        val url = if (shortcutUrl.startsWith("http://") || shortcutUrl.startsWith("https://")) shortcutUrl.trim() else "https://${shortcutUrl.trim()}"
                        onUpdateSettings { s ->
                            s.copy(startShortcuts = s.startShortcuts + StartShortcut(shortcutTitle.trim(), url))
                        }
                        showAddShortcut = false
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddShortcut = false }) { Text("Cancel") } }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all browsing data?") },
            text = { Text("This permanently deletes your browsing history, cookies, and cached site data.") },
            confirmButton = {
                TextButton(onClick = {
                    showClearConfirm = false
                    onClearBrowsingData()
                }) { Text("Clear data") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
