package org.skink.browser.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.BrowserSettings
import org.skink.browser.ui.adaptive.SkinkWindowInfo

enum class BrowserKeyboardAction {
    OPEN_ADDRESS_EDITOR,
    CLOSE_MENU,
    CLOSE_ADDRESS_EDITOR,
    CLEAR_CONTEXT_MENU,
    NEW_TAB,
    NEW_PRIVATE_TAB,
    CLOSE_TAB,
    REOPEN_CLOSED_TAB,
    NEXT_TAB,
    PREVIOUS_TAB,
    RELOAD,
    FIND_IN_PAGE,
    BOOKMARK_PAGE,
    OPEN_DOWNLOADS,
    OPEN_HISTORY,
    OPEN_SETTINGS,
    CLOSE_SIDE_PANEL,
    GO_TO_BROWSER,
    CLOSE_TAB_SWITCHER,
    STOP_LOADING
}

fun resolveBrowserKeyboardShortcut(
    event: KeyEvent,
    isCtrlOrMeta: Boolean,
    sidePanelOpen: Boolean,
    browserDestination: Boolean,
    tabSwitcherOpen: Boolean,
    loading: Boolean,
    menuOpen: Boolean = false,
    editingAddress: Boolean = false,
    contextMenuOpen: Boolean = false
): BrowserKeyboardAction? {
    if (event.type != KeyEventType.KeyDown) return null
    if (isCtrlOrMeta) {
        return when (event.key) {
            Key.L -> BrowserKeyboardAction.OPEN_ADDRESS_EDITOR
            Key.T -> if (event.isShiftPressed) BrowserKeyboardAction.REOPEN_CLOSED_TAB
            else BrowserKeyboardAction.NEW_TAB
            Key.N -> if (event.isShiftPressed) BrowserKeyboardAction.NEW_PRIVATE_TAB else null
            Key.W -> BrowserKeyboardAction.CLOSE_TAB
            Key.R -> BrowserKeyboardAction.RELOAD
            Key.F -> BrowserKeyboardAction.FIND_IN_PAGE
            Key.D -> BrowserKeyboardAction.BOOKMARK_PAGE
            Key.J -> BrowserKeyboardAction.OPEN_DOWNLOADS
            Key.H -> BrowserKeyboardAction.OPEN_HISTORY
            Key.Comma -> BrowserKeyboardAction.OPEN_SETTINGS
            Key.Tab -> if (event.isShiftPressed) BrowserKeyboardAction.PREVIOUS_TAB
            else BrowserKeyboardAction.NEXT_TAB
            else -> null
        }
    }
    if (event.key == Key.Escape) {
        return when {
            sidePanelOpen -> BrowserKeyboardAction.CLOSE_SIDE_PANEL
            !browserDestination -> BrowserKeyboardAction.GO_TO_BROWSER
            tabSwitcherOpen -> BrowserKeyboardAction.CLOSE_TAB_SWITCHER
            loading -> BrowserKeyboardAction.STOP_LOADING
            menuOpen -> BrowserKeyboardAction.CLOSE_MENU
            editingAddress -> BrowserKeyboardAction.CLOSE_ADDRESS_EDITOR
            contextMenuOpen -> BrowserKeyboardAction.CLEAR_CONTEXT_MENU
            else -> null
        }
    }
    return null
}

fun shouldShowBookmarksBar(
    windowInfo: SkinkWindowInfo,
    settings: BrowserSettings,
    bookmarks: List<BookmarkEntry>
): Boolean = windowInfo.isTablet && settings.showBookmarksBar && bookmarks.isNotEmpty()
