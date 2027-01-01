package org.skink.browser.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class FilesScreenTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test
    fun filesScreen_emptyFallbackDirectory_showsEmptyState() {
        val dir = File(composeRule.activity.cacheDir, "empty-files").apply { mkdirs() }
        composeRule.setContent {
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.LIGHT,
                allowDynamicColor = false
            ) {
                org.skink.browser.ui.screens.FilesScreen(
                    downloadTreeUri = "",
                    fallbackPath = dir.absolutePath,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No downloaded files found yet.").assertIsDisplayed()
    }

    @Test
    fun filesScreen_deleteRemovesFileAndShowsEmptyState() {
        val dir = File(composeRule.activity.cacheDir, "delete-files").apply { mkdirs() }
        val file = File(dir, "sample.txt").apply { writeText("hello") }
        composeRule.setContent {
            org.skink.browser.ui.theme.SkinkTheme(
                darkModeOption = org.skink.browser.data.DarkModeOption.LIGHT,
                allowDynamicColor = false
            ) {
                org.skink.browser.ui.screens.FilesScreen(
                    downloadTreeUri = "",
                    fallbackPath = dir.absolutePath,
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("sample.txt").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Delete").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Delete").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No downloaded files found yet.").assertIsDisplayed()
        org.junit.Assert.assertFalse(file.exists())
    }
}