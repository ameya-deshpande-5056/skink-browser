package org.skink.browser.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.skink.browser.browser.TabManager
import org.skink.browser.ui.adaptive.InternalPages
import org.skink.browser.ui.adaptive.SkinkDestination

class InternalPagesTest {

    @Test
    fun urlFor_returnsCanonicalAboutUrls() {
        assertEquals("about:settings", InternalPages.urlFor(SkinkDestination.SETTINGS))
        assertEquals("about:files", InternalPages.urlFor(SkinkDestination.FILES))
        assertEquals("about:bookmarks", InternalPages.urlFor(SkinkDestination.BOOKMARKS))
        assertEquals("about:extensions", InternalPages.urlFor(SkinkDestination.EXTENSIONS))
        assertEquals("about:downloads", InternalPages.urlFor(SkinkDestination.DOWNLOADS))
        assertEquals("about:history", InternalPages.urlFor(SkinkDestination.HISTORY))
        assertEquals("about:blank", InternalPages.urlFor(SkinkDestination.BROWSER))
    }

    @Test
    fun parseDestination_supportsAboutAndLegacySkinkAliases() {
        assertEquals(SkinkDestination.SETTINGS, InternalPages.parseDestination("about:settings"))
        assertEquals(SkinkDestination.SETTINGS, InternalPages.parseDestination("ABOUT:SETTINGS"))
        assertEquals(SkinkDestination.SETTINGS, InternalPages.parseDestination("skink://settings"))
        assertEquals(SkinkDestination.FILES, InternalPages.parseDestination("about:files"))
        assertEquals(SkinkDestination.FILES, InternalPages.parseDestination("skink://files/"))
        assertEquals(SkinkDestination.BOOKMARKS, InternalPages.parseDestination("about:bookmarks"))
        assertEquals(SkinkDestination.EXTENSIONS, InternalPages.parseDestination("about:extensions"))
        assertEquals(SkinkDestination.EXTENSIONS, InternalPages.parseDestination("about:addons"))
        assertEquals(SkinkDestination.DOWNLOADS, InternalPages.parseDestination("about:downloads"))
        assertEquals(SkinkDestination.HISTORY, InternalPages.parseDestination("about:history"))
        assertEquals(SkinkDestination.BROWSER, InternalPages.parseDestination("about:newtab"))
        assertEquals(SkinkDestination.BROWSER, InternalPages.parseDestination("about:blank"))
        assertNull(InternalPages.parseDestination("https://example.com"))
        assertNull(InternalPages.parseDestination("settings"))
    }

    @Test
    fun canonicalDisplayUrl_normalizesInternalUrlsAndIgnoresWebUrls() {
        assertEquals("about:settings", InternalPages.canonicalDisplayUrl("skink://settings"))
        assertEquals("about:downloads", InternalPages.canonicalDisplayUrl("ABOUT:DOWNLOADS"))
        assertEquals("about:newtab", InternalPages.canonicalDisplayUrl("about:newtab"))
        assertEquals("about:newtab", InternalPages.canonicalDisplayUrl("skink://newtab"))
        assertEquals("about:blank", InternalPages.canonicalDisplayUrl("about:blank"))
        assertNull(InternalPages.canonicalDisplayUrl("https://duckduckgo.com"))
    }

    @Test
    fun resolveInputToUrl_preservesAboutAndMapsLegacySkinkScheme() {
        val search = "https://duckduckgo.com/?q=%s"
        assertEquals("about:settings", TabManager.resolveInputToUrl("about:settings", search))
        assertEquals("about:settings", TabManager.resolveInputToUrl("ABOUT:SETTINGS", search))
        assertEquals("about:downloads", TabManager.resolveInputToUrl("skink://downloads", search))
        assertEquals("about:extensions", TabManager.resolveInputToUrl("  about:extensions  ", search))
        assertEquals("https://example.com", TabManager.resolveInputToUrl("example.com", search))
    }
}
