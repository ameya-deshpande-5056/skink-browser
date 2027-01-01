package org.skink.browser.ui

import org.junit.runner.RunWith

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.type
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.skink.browser.data.BrowserSettings
import org.skink.browser.ui.adaptive.SkinkHeightClass
import org.skink.browser.ui.adaptive.SkinkWidthClass
import org.skink.browser.ui.adaptive.SkinkWindowInfo

@RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class BrowserInteractionTest {

    private fun keyEvent(code: Int, shift: Boolean = false): KeyEvent {
        val native = AndroidKeyEvent(
            0,
            0,
            AndroidKeyEvent.ACTION_DOWN,
            code,
            0,
            if (shift) AndroidKeyEvent.META_SHIFT_ON else 0
        )
        return KeyEvent(native)
    }

    @Test
    fun keyboardShortcut_ctrlL_opensAddressEditor() {
        val event = keyEvent(AndroidKeyEvent.KEYCODE_L)
        val action = resolveBrowserKeyboardShortcut(
            event = event,
            isCtrlOrMeta = true,
            sidePanelOpen = false,
            browserDestination = true,
            tabSwitcherOpen = false,
            loading = false
        )
        assertEquals(BrowserKeyboardAction.OPEN_ADDRESS_EDITOR, action)
    }

    @Test
    fun keyboardShortcut_escape_closesSidePanelFirst() {
        val event = keyEvent(AndroidKeyEvent.KEYCODE_ESCAPE)
        val action = resolveBrowserKeyboardShortcut(
            event = event,
            isCtrlOrMeta = false,
            sidePanelOpen = true,
            browserDestination = false,
            tabSwitcherOpen = true,
            loading = true
        )
        assertEquals(BrowserKeyboardAction.CLOSE_SIDE_PANEL, action)
    }

    @Test
    fun keyboardShortcut_escape_stopsLoadingWhenNothingElseOpen() {
        val event = keyEvent(AndroidKeyEvent.KEYCODE_ESCAPE)
        val action = resolveBrowserKeyboardShortcut(
            event = event,
            isCtrlOrMeta = false,
            sidePanelOpen = false,
            browserDestination = true,
            tabSwitcherOpen = false,
            loading = true
        )
        assertEquals(BrowserKeyboardAction.STOP_LOADING, action)
    }

    @Test
    fun keyboardShortcut_ctrlShiftN_opensPrivateTab() {
        val event = keyEvent(AndroidKeyEvent.KEYCODE_N, shift = true)
        val action = resolveBrowserKeyboardShortcut(
            event = event,
            isCtrlOrMeta = true,
            sidePanelOpen = false,
            browserDestination = true,
            tabSwitcherOpen = false,
            loading = false
        )
        assertEquals(BrowserKeyboardAction.NEW_PRIVATE_TAB, action)
    }

    @Test
    fun keyboardShortcut_ctrlN_withoutShift_doesNothing() {
        val event = keyEvent(AndroidKeyEvent.KEYCODE_N)
        val action = resolveBrowserKeyboardShortcut(
            event = event,
            isCtrlOrMeta = true,
            sidePanelOpen = false,
            browserDestination = true,
            tabSwitcherOpen = false,
            loading = false
        )
        assertNull(action)
    }

    @Test
    fun bookmarksBar_visibleOnlyOnTabletWithSettingAndBookmarks() {
        val windowInfo = SkinkWindowInfo(widthClass = SkinkWidthClass.EXPANDED, heightClass = SkinkHeightClass.MEDIUM, widthDp = 1000, heightDp = 800)
        assertTrue(shouldShowBookmarksBar(windowInfo, BrowserSettings(showBookmarksBar = true), listOf(org.skink.browser.data.BookmarkEntry("A", "https://a"))))
        assertFalse(shouldShowBookmarksBar(windowInfo, BrowserSettings(showBookmarksBar = false), listOf(org.skink.browser.data.BookmarkEntry("A", "https://a"))))
        assertFalse(shouldShowBookmarksBar(SkinkWindowInfo(widthClass = SkinkWidthClass.COMPACT, heightClass = SkinkHeightClass.MEDIUM, widthDp = 390, heightDp = 844), BrowserSettings(showBookmarksBar = true), listOf(org.skink.browser.data.BookmarkEntry("A", "https://a"))))
        assertFalse(shouldShowBookmarksBar(windowInfo, BrowserSettings(showBookmarksBar = true), emptyList()))
    }

}