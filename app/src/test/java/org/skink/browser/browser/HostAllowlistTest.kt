package org.skink.browser.browser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostAllowlistTest {

    @Test
    fun addonsHost_matchesOnlyMozillaAddonsHost() {
        assertTrue(TabManager.isAddonsMozillaOrg("addons.mozilla.org"))
        assertTrue(TabManager.isAddonsMozillaOrg("ADDONS.MOZILLA.ORG"))
        assertTrue(TabManager.isAddonsMozillaOrg("stage.addons.mozilla.org"))
        assertFalse(TabManager.isAddonsMozillaOrg("eviladdons.mozilla.org"))
        assertFalse(TabManager.isAddonsMozillaOrg("addons.mozilla.org.evil.test"))
        assertFalse(TabManager.isAddonsMozillaOrg("mozilla.org"))
        assertFalse(TabManager.isAddonsMozillaOrg(null))
    }
}
