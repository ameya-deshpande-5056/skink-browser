package org.skink.browser.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.skink.browser.browser.BrowserUiState
import org.skink.browser.browser.TabUiState
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.DarkModeOption
import org.skink.browser.data.HistoryEntry
import org.skink.browser.data.SavedTab
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.ui.adaptive.skinkWindowInfoFor
import org.skink.browser.ui.screens.DownloadsScreen
import org.skink.browser.ui.screens.NewTabPage
import org.skink.browser.ui.screens.SettingsScreen
import org.skink.browser.ui.screens.TabSwitcherScreen
import org.skink.browser.ui.theme.SkinkTheme
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class UiScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val sampleDownloads = listOf(
        DownloadRecord(
            id = "1",
            url = "https://releases.ubuntu.com/24.04/ubuntu-24.04-desktop-amd64.iso",
            targetPath = "/storage/emulated/0/Download/ubuntu-24.04-desktop-amd64.iso",
            category = "Compressed",
            totalBytes = 5_000_000_000L,
            completedBytes = 2_450_000_000L,
            status = DownloadStatus.DOWNLOADING,
            speedBytesPerSec = 8_500_000.0,
            request = DownloadRequest(url = "https://releases.ubuntu.com/24.04/ubuntu-24.04-desktop-amd64.iso")
        ),
        DownloadRecord(
            id = "2",
            url = "https://www.mediafire.com/file/abc/dataset-archive-with-very-long-descriptive-filename.tar.gz",
            targetPath = "/storage/emulated/0/Download/dataset-archive-with-very-long-descriptive-filename.tar.gz",
            category = "Compressed",
            totalBytes = 120_000_000L,
            completedBytes = 40_000_000L,
            status = DownloadStatus.FAILED,
            errorMessage = "MediaFire page changed and no download link was found. Refresh the link from the source page.",
            request = DownloadRequest(url = "https://www.mediafire.com/file/abc/dataset-archive.tar.gz")
        )
    )

    private val sampleTorrents = listOf(
        TorrentItemState(
            id = "t1",
            infoHash = "abcdef",
            name = "debian-12.8.0-amd64-netinst.iso",
            saveDir = "/storage/emulated/0/Download",
            totalBytes = 660_000_000L,
            downloadedBytes = 660_000_000L,
            ratio = 0.42f,
            status = DownloadStatus.COMPLETED
        )
    )

    @Test
    fun downloads_light() {
        renderAndAssert("downloads_light.png", DarkModeOption.LIGHT, 1.0f, { SampleDownloads() }) {
            composeRule.onAllNodesWithText("Downloads").onFirst().assertIsDisplayed()
            composeRule.onAllNodesWithText("Refresh link").onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun downloads_dark() {
        renderAndAssert("downloads_dark.png", DarkModeOption.DARK, 1.0f, { SampleDownloads() }) {
            composeRule.onAllNodesWithText("Downloads").onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun downloads_200pct() {
        renderAndAssert("downloads_200pct.png", DarkModeOption.LIGHT, 2.0f, { SampleDownloads() }) {
            composeRule.onAllNodesWithText("Downloads").onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun settings_light() {
        renderAndAssert("settings_light.png", DarkModeOption.LIGHT, 1.0f, { SampleSettings() }) {
            composeRule.onNodeWithText("Settings").assertIsDisplayed()
            composeRule.onNodeWithText("Appearance").performClick()
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText("Bottom address bar").onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun settings_dark() {
        renderAndAssert("settings_dark.png", DarkModeOption.DARK, 1.0f, { SampleSettings() }) {
            composeRule.onNodeWithText("Settings").assertIsDisplayed()
        }
    }

    @Test
    fun settings_200pct() {
        renderAndAssert("settings_200pct.png", DarkModeOption.LIGHT, 2.0f, { SampleSettings() }) {
            composeRule.onNodeWithText("Settings").assertIsDisplayed()
        }
    }

    @Test
    fun newtab_phone_light() {
        renderAndAssert("newtab_phone_light.png", DarkModeOption.LIGHT, 1.0f, { SampleNewTabPage() }) {
            composeRule.onNodeWithText("Skink").assertIsDisplayed()
        }
    }

    @Test
    fun tab_switcher_light() {
        renderAndAssert("tab_switcher_light.png", DarkModeOption.LIGHT, 1.0f, { SampleTabSwitcher() }) {
            composeRule.onAllNodesWithText("Tabs").onFirst().assertIsDisplayed()
        }
    }

    @Test
    fun browser_home_light_and_dark() {
        renderAndAssert("browser_light.png", DarkModeOption.LIGHT, 1.0f, { SampleBrowserHome() }) {
            composeRule.onNodeWithText("Skink").assertIsDisplayed()
        }
    }

    @Composable
    private fun SampleNewTabPage() {
        val settings = BrowserSettings()
        NewTabPage(
            bookmarks = listOf(
                BookmarkEntry(url = "https://developer.android.com/", title = "Android Developers"),
                BookmarkEntry(url = "https://developer.mozilla.org/", title = "MDN Web Docs")
            ),
            history = listOf(
                HistoryEntry(url = "https://duckduckgo.com/?q=skink", title = "Skink – DuckDuckGo", visitedAtMs = 1_700_000_000_000L),
                HistoryEntry(url = "https://en.wikipedia.org/wiki/Web_browser", title = "Web browser – Wikipedia", visitedAtMs = 1_700_000_100_000L)
            ),
            recentlyClosed = listOf(
                SavedTab(id = "c1", url = "https://www.mozilla.org/", title = "Mozilla"),
                SavedTab(id = "c2", url = "https://www.qbittorrent.org/", title = "qBittorrent")
            ),
            recentDownloads = sampleDownloads,
            shortcuts = settings.startShortcuts,
            settings = settings,
            isPrivate = false,
            windowInfo = skinkWindowInfoFor(390, 844),
            onSearch = {},
            onVoiceSearch = {},
            onOpenUrl = {},
            onOpenBookmarks = {},
            onOpenDownloads = {},
            onReopen = {},
            onEditShortcuts = {}
        )
    }

    @Composable
    private fun SampleTabSwitcher() {
        val tabs = listOf(
            TabUiState(id = "1", url = "https://duckduckgo.com/?q=skink+browser", title = "Skink Browser – DuckDuckGo", lastActiveAtMs = 300),
            TabUiState(id = "2", url = "https://en.wikipedia.org/wiki/Web_browser", title = "Web browser – Wikipedia", groupName = "Reading", lastActiveAtMs = 200),
            TabUiState(id = "3", url = "https://www.mozilla.org/en-US/firefox/", title = "Firefox – Mozilla", pinned = true, lastActiveAtMs = 100),
            TabUiState(id = "4", url = "https://addons.mozilla.org/", title = "Mozilla Add-ons for Firefox", groupName = "Reading", lastActiveAtMs = 50)
        )
        TabSwitcherScreen(
            uiState = BrowserUiState(tabs = tabs, activeTabId = "1", settings = BrowserSettings()),
            activePrivate = false,
            windowInfo = skinkWindowInfoFor(390, 844),
            onBack = {},
            onSelectTab = {},
            onCloseTab = {},
            onCloseTabs = {},
            onNewTab = {},
            onAssignGroup = {},
            onTogglePinned = {},
            onDuplicate = {},
            onReopenClosed = {},
            onRequestPrivateUnlock = { it() }
        )
    }

    @Composable
    private fun SampleBrowserHome() {
        val ctx = composeRule.activity
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val settings = BrowserSettings()
        androidx.compose.material3.Scaffold(
            bottomBar = {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.material3.HorizontalDivider()
                    androidx.compose.foundation.layout.Row(
                        modifier = androidx.compose.ui.Modifier
                            .fillMaxWidth()
                            .height(org.skink.browser.ui.theme.SkinkSpacing.toolbarHeight)
                            .padding(horizontal = org.skink.browser.ui.theme.SkinkSpacing.xs),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        org.skink.browser.ui.components.SkinkTouchIconButton(
                            icon = androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            enabled = false,
                            onClick = {}
                        )
                        androidx.compose.material3.Surface(
                            modifier = androidx.compose.ui.Modifier
                                .weight(1f)
                                .height(org.skink.browser.ui.theme.SkinkSpacing.addressBarHeight),
                            shape = org.skink.browser.ui.theme.SkinkShapes.extraLarge,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            androidx.compose.foundation.layout.Row(
                                modifier = androidx.compose.ui.Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = org.skink.browser.ui.theme.SkinkSpacing.md),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                androidx.compose.material3.Icon(
                                    androidx.compose.material.icons.Icons.Rounded.Lock,
                                    contentDescription = "Secure",
                                    modifier = androidx.compose.ui.Modifier.size(16.dp)
                                )
                                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.width(org.skink.browser.ui.theme.SkinkSpacing.sm))
                                org.skink.browser.ui.components.SkinkDomainText("https://duckduckgo.com/?q=skink")
                            }
                        }
                        org.skink.browser.ui.components.SkinkTouchIconButton(
                            icon = androidx.compose.material.icons.Icons.Rounded.Refresh,
                            contentDescription = "Reload",
                            onClick = {}
                        )
                    }
                }
            }
        ) { pad ->
            androidx.compose.foundation.layout.Column(
                modifier = androidx.compose.ui.Modifier.fillMaxSize().padding(pad),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
            ) {
                androidx.compose.material3.Text("Skink", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            }
        }
    }

    @Composable
    private fun SampleDownloads() {
        DownloadsScreen(
            records = sampleDownloads,
            torrents = sampleTorrents,
            isPrivateTab = false,
            askBeforeAddingTorrent = true,
            onBack = {},
            onAddDownload = {},
            onAddMagnet = { _, _, _ -> },
            onPickTorrentFile = {},
            onPauseDownload = {},
            onResumeDownload = {},
            onCancelDownload = {},
            onRemoveDownload = { _, _ -> },
            onPauseTorrent = {},
            onResumeTorrent = {},
            onRecheckTorrent = {},
            onRemoveTorrent = { _, _ -> },
            onOpenSourcePage = {}
        )
    }

    @Composable
    private fun SampleSettings() {
        SettingsScreen(
            settings = BrowserSettings(),
            onBack = {},
            onUpdateSettings = {},
            onClearBrowsingData = {},
            onCheckUpdates = {}
        )
    }

    private fun renderAndAssert(
        filename: String,
        darkMode: DarkModeOption,
        fontScale: Float,
        content: @Composable () -> Unit,
        assertions: () -> Unit
    ) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density.density, fontScale = fontScale)
            ) {
                SkinkTheme(darkModeOption = darkMode, allowDynamicColor = false) {
                    content()
                }
            }
        }
        composeRule.waitForIdle()
        assertions()

        val decor = composeRule.activity.window.decorView
        val w = decor.width.coerceAtLeast(1)
        val h = decor.height.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bitmap))
        val outDir = File("build/reports/screenshots").apply { mkdirs() }
        File(outDir, filename).outputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}
