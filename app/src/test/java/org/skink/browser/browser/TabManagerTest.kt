package org.skink.browser.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class TabManagerTest {

    @Test
    fun resolveInputToUrl_handlesUrlsHostsAndQueries() {
        val template = "https://duckduckgo.com/?q=%s"
        assertEquals("https://example.com/a", TabManager.resolveInputToUrl("https://example.com/a", template))
        assertEquals("http://localhost:8080", TabManager.resolveInputToUrl("http://localhost:8080", template))
        assertEquals("https://mozilla.org", TabManager.resolveInputToUrl("mozilla.org", template))
        assertEquals("https://duckduckgo.com/?q=android+browser", TabManager.resolveInputToUrl("android browser", template))
    }
}
