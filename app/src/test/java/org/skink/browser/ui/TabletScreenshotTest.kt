package org.skink.browser.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.DarkModeOption
import org.skink.browser.data.HistoryEntry
import org.skink.browser.data.SavedTab
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.extensions.ExtensionIssue
import org.skink.browser.extensions.ExtensionItem
import org.skink.browser.extensions.ExtensionUiState
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.ui.adaptive.skinkWindowInfoFor
import org.skink.browser.ui.screens.DownloadsScreen
import org.skink.browser.ui.screens.ExtensionsScreen
import org.skink.browser.ui.screens.NewTabPage
import org.skink.browser.ui.screens.SettingsScreen
import org.skink.browser.ui.theme.SkinkTheme
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1024dp-h768dp-hdpi")
class TabletScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val sampleDownloads = listOf(
        DownloadRecord(
            id = "1",
            url = "https://releases.ubuntu.com/24.04/ubuntu-24.04-desktop-amd64.iso",
            targetPath = "/storage/emulated/0/Download/ubuntu-24.04-desktop-amd64.iso",
            category = "Programs",
            totalBytes = 5_000_000_000L,
            completedBytes = 2_450_000_000L,
            status = DownloadStatus.DOWNLOADING,
            speedBytesPerSec = 8_500_000.0,
            segments = listOf(
                org.skink.browser.downloads.SegmentInfo(index = 0, start = 0, end = 625_000_000, written = 420_000_000, status = DownloadStatus.DOWNLOADING),
                org.skink.browser.downloads.SegmentInfo(index = 1, start = 625_000_001, end = 1_250_000_000, written = 380_000_000, status = DownloadStatus.DOWNLOADING),
                org.skink.browser.downloads.SegmentInfo(index = 2, start = 1_250_000_001, end = 1_875_000_000, written = 300_000_000, status = DownloadStatus.QUEUED),
                org.skink.browser.downloads.SegmentInfo(index = 3, start = 1_875_000_001, end = 2_500_000_000, written = 275_000_000, status = DownloadStatus.QUEUED)
            ),
            request = DownloadRequest(url = "https://releases.ubuntu.com/24.04/ubuntu-24.04-desktop-amd64.iso")
        ),
        DownloadRecord(
            id = "2",
            url = "https://www.mediafire.com/file/abc/dataset-archive.tar.gz",
            targetPath = "/storage/emulated/0/Download/dataset-archive.tar.gz",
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
            infoHash = "abcdef1234567890",
            name = "debian-12.8.0-amd64-netinst.iso",
            saveDir = "/storage/emulated/0/Download",
            totalBytes = 660_000_000L,
            downloadedBytes = 420_000_000L,
            uploadedBytes = 80_000_000L,
            downloadRateBps = 1_200_000,
            uploadRateBps = 120_000,
            ratio = 0.42f,
            numPeers = 18,
            numSeeds = 6,
            numLeeches = 12,
            piecesTotal = 1258,
            piecesHave = 800,
            currentTracker = "udp://tracker.example.org:1337/announce",
            trackers = listOf(
                org.skink.browser.torrent.TorrentTracker("udp://tracker.example.org:1337/announce", tier = 0, isCurrent = true),
                org.skink.browser.torrent.TorrentTracker("https://backup.tracker.example.net/announce", tier = 1, isCurrent = false)
            ),
            status = DownloadStatus.DOWNLOADING
        )
    )

    private val sampleExtensions = listOf(
        ExtensionItem(
            id = "reading@example.org",
            name = "Reading Mode Helper",
            version = "1.4.2",
            enabled = true,
            allowedInPrivate = true,
            optionsPageUrl = "moz-extension://reading/options.html",
            openOptionsInTab = true,
            developer = "Example Tools",
            description = "Cleans up article pages and saves a reading list for later. This extension asks for access to all sites so it can work wherever you open an article.",
            homepageUrl = "https://example.org/reading-mode",
            requiredPermissions = listOf("storage", "tabs", "contextMenus"),
            requiredOrigins = listOf("https://*.example.com/*", "https://*.example.org/*"),
            optionalPermissions = listOf("bookmarks"),
            grantedOptionalPermissions = emptyList()
        ),
        ExtensionItem(
            id = "session@example.org",
            name = "Tab Session Keeper",
            version = "0.9.1",
            enabled = false,
            allowedInPrivate = false,
            optionsPageUrl = null,
            openOptionsInTab = false,
            developer = "Example Tools",
            description = "Saves tab groups and restores them later.",
            requiredPermissions = listOf("tabs", "sessions"),
            requiredOrigins = emptyList()
        )
    )

    @Test
    fun downloads_tablet_two_pane() {
        renderAndShot("downloads_tablet_two_pane.png") {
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
                onOpenSourcePage = {},
                showBack = false,
                downloadDirPath = "/storage/emulated/0/Android/data/org.skink.browser/files/Download"
            )
        }
        composeRule.onNodeWithText("ubuntu-24.04-desktop-amd64.iso").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Download details").onFirst().assertIsDisplayed()
        saveScreenshot("downloads_tablet_details.png")
    }

    @Test
    fun settings_tablet_two_pane() {
        renderAndShot("settings_tablet_general.png") {
            SettingsScreen(
                settings = BrowserSettings(),
                onBack = {},
                onUpdateSettings = {},
                onClearBrowsingData = {},
                onCheckUpdates = {}
            )
        }
        composeRule.onNodeWithText("Appearance").performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Bottom address bar").onFirst().assertIsDisplayed()
        saveScreenshot("settings_tablet_appearance.png")
    }

    @Test
    fun extensions_tablet_two_pane() {
        renderAndShot("extensions_tablet_list.png") {
            ExtensionsScreen(
                extState = ExtensionUiState(
                    extensions = sampleExtensions,
                    issues = listOf(ExtensionIssue(message = "Background update check failed: network unavailable", extensionId = "session@example.org"))
                ),
                onBack = {},
                onPickXpiFile = {},
                showBack = false
            )
        }
        composeRule.onNodeWithText("Reading Mode Helper", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Permissions").assertIsDisplayed()
        composeRule.onNodeWithText("Controls").assertIsDisplayed()
        saveScreenshot("extensions_tablet_details.png")
    }

    @Test
    fun newtab_tablet() {
        val settings = BrowserSettings()
        renderAndShot("newtab_tablet.png") {
            NewTabPage(
                bookmarks = listOf(
                    BookmarkEntry(url = "https://developer.android.com/", title = "Android Developers"),
                    BookmarkEntry(url = "https://developer.mozilla.org/", title = "MDN Web Docs"),
                    BookmarkEntry(url = "https://www.qbittorrent.org/", title = "qBittorrent")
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
                windowInfo = skinkWindowInfoFor(1024, 768),
                onSearch = {},
                onVoiceSearch = {},
                onOpenUrl = {},
                onOpenBookmarks = {},
                onOpenDownloads = {},
                onReopen = {},
                onEditShortcuts = {}
            )
        }
        composeRule.onNodeWithText("Skink").assertIsDisplayed()
    }

    private fun renderAndShot(filename: String, content: @Composable () -> Unit) {
        composeRule.setContent {
            SkinkTheme(darkModeOption = DarkModeOption.LIGHT, allowDynamicColor = false) {
                content()
            }
        }
        composeRule.waitForIdle()
        saveScreenshot(filename)
    }

    private fun saveScreenshot(filename: String) {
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
