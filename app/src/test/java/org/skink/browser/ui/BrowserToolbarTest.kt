package org.skink.browser.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.unit.height
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class BrowserToolbarTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private fun windowInfo(tablet: Boolean) = org.skink.browser.ui.adaptive.SkinkWindowInfo(
        widthClass = if (tablet) org.skink.browser.ui.adaptive.SkinkWidthClass.EXPANDED
        else org.skink.browser.ui.adaptive.SkinkWidthClass.COMPACT,
        heightClass = org.skink.browser.ui.adaptive.SkinkHeightClass.MEDIUM,
        widthDp = if (tablet) 1000 else 390,
        heightDp = 800
    )

    private fun setToolbar(tablet: Boolean, isBookmarked: Boolean = false) {
        composeRule.setContent {
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.LIGHT,
                allowDynamicColor = false
            ) {
                BrowserToolbarContent(
                    windowInfo = windowInfo(tablet),
                    activeTab = org.skink.browser.browser.TabUiState(id = "t", url = "https://example.com"),
                    isBookmarked = isBookmarked,
                    tabCount = 2,
                    settings = org.skink.browser.data.BrowserSettings(),
                    onBack = {},
                    onForward = {},
                    onOpenEditor = {},
                    onReloadOrStop = {},
                    onHome = {},
                    onBookmark = {},
                    onDownloads = {},
                    onExtensions = {},
                    onTabs = {},
                    onShortcut = {},
                    onMore = {}
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun phoneToolbar_showsCoreButtonsOnly() {
        setToolbar(tablet = false)
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Forward").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Address and search bar").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reload").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Tabs, 2 open").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed()

        composeRule.onAllNodesWithContentDescription("Home").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Bookmark page").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Downloads").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Extensions").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp-xhdpi")
    fun tabletToolbar_showsDesktopButtons() {
        setToolbar(tablet = true)
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Forward").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reload").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Bookmark page").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Downloads").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed()

        // Removed from desktop tablet toolbar per Chrome desktop layout
        composeRule.onAllNodesWithContentDescription("Home").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Extensions").assertCountEquals(0)
        composeRule.onAllNodesWithContentDescription("Tabs, 2 open").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w844dp-h390dp-xhdpi")
    fun landscapePhone_staysOnCompactToolbar() {
        setToolbar(tablet = true)
        composeRule.onNodeWithContentDescription("Back").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Forward").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Reload").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Tabs, 2 open").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("More options").assertIsDisplayed()

        composeRule.onAllNodesWithContentDescription("Downloads").assertCountEquals(0)
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp-xhdpi")
    fun tabletToolbar_bookmarkedStateChangesLabel() {
        setToolbar(tablet = true, isBookmarked = true)
        composeRule.onNodeWithContentDescription("Remove bookmark").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp-xhdpi")
    fun tabletToolbar_displaysAboutInternalUrl() {
        composeRule.setContent {
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.DARK,
                allowDynamicColor = false
            ) {
                BrowserToolbarContent(
                    windowInfo = windowInfo(tablet = true),
                    activeTab = org.skink.browser.browser.TabUiState(id = "i", title = "Settings", url = "about:settings"),
                    isBookmarked = false,
                    tabCount = 1,
                    settings = org.skink.browser.data.BrowserSettings(),
                    onBack = {},
                    onForward = {},
                    onOpenEditor = {},
                    onReloadOrStop = {},
                    onHome = {},
                    onBookmark = {},
                    onDownloads = {},
                    onExtensions = {},
                    onTabs = {},
                    onShortcut = {},
                    onMore = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("about:settings").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1000dp-h800dp-xhdpi")
    fun tabletToolbar_inlineOmniboxEditingShowsClearAndInput() {
        var boundsReported = false
        composeRule.setContent {
            val state = androidx.compose.foundation.text.input.rememberTextFieldState("https://example.com")
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.DARK,
                allowDynamicColor = false
            ) {
                BrowserToolbarContent(
                    windowInfo = windowInfo(tablet = true),
                    activeTab = org.skink.browser.browser.TabUiState(id = "t", url = "https://example.com"),
                    isBookmarked = false,
                    tabCount = 1,
                    settings = org.skink.browser.data.BrowserSettings(),
                    onBack = {},
                    onForward = {},
                    onOpenEditor = {},
                    onReloadOrStop = {},
                    onHome = {},
                    onBookmark = {},
                    onDownloads = {},
                    onExtensions = {},
                    onTabs = {},
                    onShortcut = {},
                    onMore = {},
                    isOmniboxFocused = true,
                    urlInputState = state,
                    onOmniboxBoundsChanged = { _, _, width -> if (width > 0) boundsReported = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Type address or search query").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Clear address").assertIsDisplayed()
        assertTrue("Expected non-zero omnibox bounds to be reported", boundsReported)
    }

    @Test
    fun phoneToolbar_inScaffoldTopBar_doesNotExpandOverContent() {
        composeRule.setContent {
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.LIGHT,
                allowDynamicColor = false
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        BrowserToolbarContent(
                            windowInfo = windowInfo(tablet = false),
                            activeTab = org.skink.browser.browser.TabUiState(
                                id = "t",
                                url = "https://duckduckgo.com/?q=qwerty"
                            ),
                            isBookmarked = false,
                            tabCount = 1,
                            settings = org.skink.browser.data.BrowserSettings(),
                            onBack = {},
                            onForward = {},
                            onOpenEditor = {},
                            onReloadOrStop = {},
                            onHome = {},
                            onBookmark = {},
                            onDownloads = {},
                            onExtensions = {},
                            onTabs = {},
                            onShortcut = {},
                            onMore = {}
                        )
                    }
                ) { padding ->
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        Text("Page content")
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val addressBar = composeRule.onNodeWithContentDescription("Address and search bar")
            .assertIsDisplayed()
        val bounds = addressBar.getBoundsInRoot()
        assertTrue("Expected compact address bar height, got ${bounds.height}", bounds.height <= 72.dp)
        composeRule.onNodeWithText("Page content").assertIsDisplayed()
    }
}