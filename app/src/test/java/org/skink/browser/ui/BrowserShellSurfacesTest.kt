package org.skink.browser.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.skink.browser.browser.PageContextElement
import org.skink.browser.browser.TabUiState
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.DarkModeOption
import org.skink.browser.data.HistoryEntry
import org.skink.browser.data.SearchEngineEntry
import org.skink.browser.data.SiteSettingEntry
import org.skink.browser.ui.screens.AddressSuggestionPanel
import org.skink.browser.ui.screens.BrowserMenuContent
import org.skink.browser.ui.screens.PageContextMenuContent
import org.skink.browser.ui.screens.PageInfoContent
import org.skink.browser.ui.theme.SkinkTheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class BrowserShellSurfacesTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun set(content: @androidx.compose.runtime.Composable () -> Unit) {
        composeRule.setContent {
            SkinkTheme(darkModeOption = DarkModeOption.LIGHT, allowDynamicColor = false) {
                content()
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun addressSuggestionPanel_showsClipboardHistoryAndEngines() {
        set {
            AddressSuggestionPanel(
                query = "",
                suggestions = emptyList(),
                historyMatches = listOf(HistoryEntry("Example", "https://example.com")),
                bookmarkMatches = listOf(BookmarkEntry("Bookmark", "https://bookmark.example")),
                clipboardUrl = "https://clipboard.example",
                searchEngines = listOf(SearchEngineEntry("DuckDuckGo", "https://duckduckgo.com/?q=%s")),
                currentTemplate = "https://duckduckgo.com/?q=%s",
                onSelectEngine = {},
                onOpenUrl = {},
                onSearchQuery = {},
                onDismiss = {}
            )
        }
        composeRule.onNodeWithText("Paste and go").assertIsDisplayed()
        composeRule.onNodeWithText("Example").assertIsDisplayed()
        composeRule.onNodeWithText("Bookmark").assertIsDisplayed()
        composeRule.onNodeWithText("DuckDuckGo").assertIsDisplayed()
    }

    @Test
    fun browserMenuContent_showsCoreEntries() {
        set {
            BrowserMenuContent(
                isBookmarked = false,
                hasPage = true,
                desktopMode = false,
                downloadCount = 3,
                bookmarkCount = 2,
                extensionCount = 1,
                onNewTab = {},
                onNewPrivateTab = {},
                onOpenDestination = {},
                onOpenReadingList = {},
                onOpenPasswords = {},
                onToggleBookmark = {},
                onShare = {},
                onFindInPage = {},
                onToggleDesktop = {},
                onSaveSiteOffline = {},
                onAddReadingList = {},
                onReaderView = {},
                onTranslate = {},
                onSavePdf = {},
                onPrint = {},
                onAddHomeScreen = {},
                onPageInfo = {}
            )
        }
        composeRule.onAllNodesWithText("New tab").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Downloads").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Page information").onFirst().performScrollTo().assertIsDisplayed()
    }

    @Test
    fun pageInfoContent_showsSecureConnectionDetails() {
        set {
            PageInfoContent(
                tab = TabUiState(id = "t", url = "https://example.com", title = "Example Page"),
                siteSetting = SiteSettingEntry("example.com"),
                effectiveBlockAutoplay = true,
                effectiveTrackingProtection = true,
                onToggleDesktopMode = {},
                onCopyUrl = {}
            )
        }
        composeRule.onNodeWithText("Connection is secure").assertIsDisplayed()
        composeRule.onNodeWithText("Copy address").assertIsDisplayed()
        composeRule.onNodeWithText("Example Page").assertIsDisplayed()
    }

    @Test
    fun pageContextMenuContent_showsLinkActionsAndReport() {
        set {
            PageContextMenuContent(
                element = PageContextElement(
                    linkUri = "https://example.com/page",
                    linkText = "Example link",
                    baseUri = "https://example.com"
                ),
                onOpenInCurrentTab = {},
                onOpenInNewTab = { _, _ -> },
                onDownloadUrl = {},
                onCopyText = {},
                onShareText = {},
                onInspectLink = {},
                onReportUnsupported = {}
            )
        }
        composeRule.onNodeWithText("Open link").assertIsDisplayed()
        composeRule.onNodeWithText("Link information").assertIsDisplayed()
    }

    @Test
    fun pageContextMenuContent_emptyTargetShowsReportUnsupported() {
        set {
            PageContextMenuContent(
                element = PageContextElement(baseUri = "https://example.com"),
                onOpenInCurrentTab = {},
                onOpenInNewTab = { _, _ -> },
                onDownloadUrl = {},
                onCopyText = {},
                onShareText = {},
                onInspectLink = {},
                onReportUnsupported = {}
            )
        }
        composeRule.onNodeWithText("Report unsupported page action").assertIsDisplayed()
    }
}
