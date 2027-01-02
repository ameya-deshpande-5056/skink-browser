package org.skink.browser.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.skink.browser.browser.PageContextElement
import org.skink.browser.browser.TabManager
import org.skink.browser.browser.TabUiState
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.DarkModeOption
import org.skink.browser.data.HistoryEntry
import org.skink.browser.data.SearchEngineEntry
import org.skink.browser.data.SiteSettingEntry
import org.skink.browser.ui.screens.AddressSuggestionPanel
import org.skink.browser.ui.screens.BrowserMenuContent
import org.skink.browser.ui.screens.DesktopOverflowMenuContent
import org.skink.browser.ui.screens.PageContextMenuContent
import org.skink.browser.ui.screens.PageInfoContent
import org.skink.browser.ui.theme.SkinkTheme
import androidx.compose.ui.test.onNodeWithContentDescription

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
    fun desktopOverflowMenu_showsAllSectionsHintsAndZoom() {
        var lastZoom = 125
        set {
            androidx.compose.foundation.layout.Box {
                androidx.compose.material3.DropdownMenu(
                    expanded = true,
                    onDismissRequest = {},
                    scrollState = androidx.compose.foundation.rememberScrollState()
                ) {
                    DesktopOverflowMenuContent(
                        isBookmarked = false,
                        hasPage = true,
                        desktopMode = true,
                        enabledExtensionCount = 2,
                        zoomPercent = lastZoom,
                        isFullscreen = false,
                        onNewTab = {},
                        onNewPrivateTab = {},
                        onOpenDestination = {},
                        onOpenReadingList = {},
                        onOpenPasswords = {},
                        onToggleBookmark = {},
                        onFindInPage = {},
                        onTranslate = {},
                        onReaderView = {},
                        onToggleDesktop = {},
                        onSaveSiteOffline = {},
                        onSavePdf = {},
                        onPrint = {},
                        onShare = {},
                        onAddHomeScreen = {},
                        onPageInfo = {},
                        onZoomChange = { lastZoom = it },
                        onToggleFullscreen = {}
                    )
                }
            }
        }
        composeRule.onNodeWithText("New tab").assertIsDisplayed()
        composeRule.onNodeWithText("Ctrl+T").assertIsDisplayed()
        composeRule.onNodeWithText("Ctrl+Shift+N").assertIsDisplayed()
        composeRule.onNodeWithText("Extensions").assertIsDisplayed()
        composeRule.onNodeWithText("2").assertIsDisplayed()
        composeRule.onNodeWithText("Save as PDF").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Print").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Zoom").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Page zoom slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reset zoom to 100%").performScrollTo().performClick()
        assertEquals(100, lastZoom)
        composeRule.onNodeWithText("Settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ctrl+,").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun desktopOverflowMenu_insideMaterialDropdownMenu_doesNotCrash() {
        set {
            androidx.compose.foundation.layout.Box {
                androidx.compose.material3.DropdownMenu(
                    expanded = true,
                    onDismissRequest = {},
                    scrollState = androidx.compose.foundation.rememberScrollState()
                ) {
                    DesktopOverflowMenuContent(
                        isBookmarked = false,
                        hasPage = true,
                        desktopMode = false,
                        enabledExtensionCount = 1,
                        zoomPercent = 100,
                        isFullscreen = false,
                        onNewTab = {},
                        onNewPrivateTab = {},
                        onOpenDestination = {},
                        onOpenReadingList = {},
                        onOpenPasswords = {},
                        onToggleBookmark = {},
                        onFindInPage = {},
                        onTranslate = {},
                        onReaderView = {},
                        onToggleDesktop = {},
                        onSaveSiteOffline = {},
                        onSavePdf = {},
                        onPrint = {},
                        onShare = {},
                        onAddHomeScreen = {},
                        onPageInfo = {},
                        onZoomChange = {},
                        onToggleFullscreen = {}
                    )
                }
            }
        }
        composeRule.onNodeWithText("New tab").assertIsDisplayed()
        composeRule.onNodeWithText("Zoom").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun belowToolbarPopupPositionProvider_neverFlipsUpwardAndClampsX() {
        val provider = org.skink.browser.ui.screens.BelowToolbarPopupPositionProvider(
            anchorRightInWindow = 980,
            toolbarBottomInWindow = 120,
            gapPx = 8,
            marginPx = 16,
            navBarBottomPx = 24,
            bottomMarginPx = 12,
            minHeightPx = 360
        )
        val pos = provider.calculatePosition(
            anchorBounds = androidx.compose.ui.unit.IntRect(0, 0, 1000, 120),
            windowSize = androidx.compose.ui.unit.IntSize(1000, 800),
            layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
            popupContentSize = androidx.compose.ui.unit.IntSize(300, 580)
        )
        assertEquals(680, pos.x)
        assertEquals(128, pos.y)
        assertEquals(636, provider.maxPopupHeightPx)

        val clampedLeft = provider.calculatePosition(
            anchorBounds = androidx.compose.ui.unit.IntRect(0, 0, 1000, 120),
            windowSize = androidx.compose.ui.unit.IntSize(200, 400),
            layoutDirection = androidx.compose.ui.unit.LayoutDirection.Ltr,
            popupContentSize = androidx.compose.ui.unit.IntSize(300, 500)
        )
        assertEquals(16, clampedLeft.x)
        assertEquals(128, clampedLeft.y)
        assertEquals(360, provider.maxPopupHeightPx)
    }

    @Test
    fun clampZoomPercent_snapsToFivePercentStepsAndBounds() {
        assertEquals(50, TabManager.clampZoomPercent(20))
        assertEquals(200, TabManager.clampZoomPercent(260))
        assertEquals(100, TabManager.clampZoomPercent(102))
        assertEquals(105, TabManager.clampZoomPercent(103))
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
