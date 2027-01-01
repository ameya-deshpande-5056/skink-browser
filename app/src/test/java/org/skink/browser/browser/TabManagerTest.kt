package org.skink.browser.browser

import android.graphics.Bitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TabManagerTest {

    @Test
    fun resolveInputToUrl_handlesUrlsHostsAndQueries() {
        val template = "https://duckduckgo.com/?q=%s"
        assertEquals("https://example.com/a", TabManager.resolveInputToUrl("https://example.com/a", template))
        assertEquals("http://localhost:8080", TabManager.resolveInputToUrl("http://localhost:8080", template))
        assertEquals("https://mozilla.org", TabManager.resolveInputToUrl("mozilla.org", template))
        assertEquals("https://duckduckgo.com/?q=android+browser", TabManager.resolveInputToUrl("android browser", template))
    }

    @Test
    fun appendTabIfAbsent_doesNotDuplicateRestoredTabId() {
        val id = "59232187-6cbb-470e-b122-5073c9e2fbb6"
        val restored = TabUiState(id = id, url = "https://example.com", title = "Example", isUnloaded = true)
        val opened = TabUiState(id = id, url = "https://example.com", title = "Example")
        val merged = TabManager.appendTabIfAbsent(listOf(restored), opened)
        assertEquals(listOf(id), merged.map { it.id })

        val newId = "11111111-2222-3333-4444-555555555555"
        val added = TabManager.appendTabIfAbsent(merged, TabUiState(id = newId, url = "https://example.org", title = "Other"))
        assertEquals(listOf(id, newId), added.map { it.id })
        assertEquals(added.size, added.map { it.id }.toSet().size)
    }

    @Test
    fun reorderTabByOffset_movesWithinSameModeOnly() {
        val tabs = listOf(
            TabUiState(id = "a", isPrivate = false),
            TabUiState(id = "p", isPrivate = true),
            TabUiState(id = "b", isPrivate = false),
            TabUiState(id = "c", isPrivate = false)
        )
        assertEquals(
            listOf("b", "p", "a", "c"),
            TabManager.reorderTabByOffset(tabs, "a", 1).map { it.id }
        )
        assertEquals(
            listOf("a", "p", "c", "b"),
            TabManager.reorderTabByOffset(tabs, "b", 1).map { it.id }
        )
        assertEquals(tabs, TabManager.reorderTabByOffset(tabs, "c", 1))
    }

    @Test
    fun tabPreview_setAndClear() {
        val bitmap = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        val withPreview = TabManager.setTabPreview(emptyMap(), "tab-1", bitmap)
        assertEquals(bitmap, withPreview["tab-1"])
        val cleared = TabManager.setTabPreview(withPreview, "tab-1", null)
        assertTrue(cleared.isEmpty())
    }

    @Test
    fun tabPreview_cleanupOnCloseRemovesOnlyClosedTabs() {
        val first = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val second = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val previews = mapOf("a" to first, "b" to second)
        val cleaned = TabManager.removeTabPreviews(previews, setOf("a"))
        assertEquals(mapOf("b" to second), cleaned)
    }

    @Test
    fun tabPreview_boundsStoredPreviews() {
        var previews = emptyMap<String, Bitmap>()
        val bitmaps = (1..9).map { Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) }
        bitmaps.forEachIndexed { index, bitmap ->
            previews = TabManager.setTabPreview(previews, "tab-${index + 1}", bitmap)
        }
        assertEquals(TabManager.MAX_TAB_PREVIEWS, previews.size)
        assertTrue("tab-1" !in previews)
        assertTrue("tab-9" in previews)
    }
}
