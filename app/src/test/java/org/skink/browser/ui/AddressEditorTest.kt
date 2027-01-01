package org.skink.browser.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.HistoryEntry
import org.junit.Rule
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class AddressEditorTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun emptyState() {
        composeRule.setContent {
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.LIGHT,
                allowDynamicColor = false
            ) {
                AddressEditorContent(
                urlInputState = rememberTextFieldState(),
                suggestions = emptyList(),
                historyMatches = emptyList(),
                bookmarkMatches = emptyList(),
                clipboardUrl = null,
                searchEngines = emptyList(),
                currentTemplate = "",
                onSelectEngine = {},
                onOpenUrl = {},
                onSearchQuery = {},
                onDismiss = {},
                onClose = {},
                onVoiceSearch = {},
                onClearSuggestions = {},
                onSubmit = {}
                )
            }
        }
        composeRule.onNodeWithText("Search or enter address").assertExists()
        composeRule.onNodeWithContentDescription("Voice search").assertExists()
        composeRule.onNodeWithContentDescription("Clear address").assertDoesNotExist()
    }

    @Test
    fun urlState() {
        composeRule.setContent {
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.LIGHT,
                allowDynamicColor = false
            ) {
                AddressEditorContent(
                urlInputState = rememberTextFieldState("https://example.com"),
                suggestions = emptyList(),
                historyMatches = emptyList(),
                bookmarkMatches = emptyList(),
                clipboardUrl = null,
                searchEngines = emptyList(),
                currentTemplate = "",
                onSelectEngine = {},
                onOpenUrl = {},
                onSearchQuery = {},
                onDismiss = {},
                onClose = {},
                onVoiceSearch = {},
                onClearSuggestions = {},
                onSubmit = {}
                )
            }
        }
        composeRule.onNodeWithContentDescription("Clear address").assertExists()
        composeRule.onNodeWithContentDescription("Voice search").assertDoesNotExist()
    }

    @Test
    fun suggestionState() {
        composeRule.setContent {
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.LIGHT,
                allowDynamicColor = false
            ) {
                AddressEditorContent(
                urlInputState = rememberTextFieldState("skink"),
                suggestions = listOf("Example suggestion"),
                historyMatches = listOf(HistoryEntry("History Title", "https://history.example")),
                bookmarkMatches = listOf(BookmarkEntry("Bookmark Title", "https://bookmark.example")),
                clipboardUrl = null,
                searchEngines = emptyList(),
                currentTemplate = "",
                onSelectEngine = {},
                onOpenUrl = {},
                onSearchQuery = {},
                onDismiss = {},
                onClose = {},
                onVoiceSearch = {},
                onClearSuggestions = {},
                onSubmit = {}
            )
            }
        }
        composeRule.onNodeWithText("Search for \"skink\"").assertExists()
        composeRule.onNodeWithText("Example suggestion").assertExists()
        composeRule.onNodeWithText("History Title").assertExists()
        composeRule.onNodeWithText("Bookmark Title").assertExists()
    }
}
