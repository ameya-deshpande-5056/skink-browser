package org.skink.browser.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.geckoview.ContentBlocking
import org.skink.browser.SkinkApplication
import org.skink.browser.browser.BrowserUiState
import org.skink.browser.browser.TabUiState

class TrackingProtectionTest {

    @Test
    fun effectiveTrackingProtectionLevel_defaultsToStandardAndHonorsLegacyOff() {
        val defaultSettings = BrowserSettings()
        assertEquals(TrackingProtectionLevel.STANDARD, defaultSettings.effectiveTrackingProtectionLevel())

        val legacyOff = BrowserSettings(trackingProtectionEnabled = false, trackingProtectionLevel = TrackingProtectionLevel.STRICT)
        assertEquals(TrackingProtectionLevel.OFF, legacyOff.effectiveTrackingProtectionLevel())

        val explicitStrict = BrowserSettings(trackingProtectionEnabled = true, trackingProtectionLevel = TrackingProtectionLevel.STRICT)
        assertEquals(TrackingProtectionLevel.STRICT, explicitStrict.effectiveTrackingProtectionLevel())

        val explicitOff = BrowserSettings(trackingProtectionEnabled = true, trackingProtectionLevel = TrackingProtectionLevel.OFF)
        assertEquals(TrackingProtectionLevel.OFF, explicitOff.effectiveTrackingProtectionLevel())
    }

    @Test
    fun mapTrackingProtectionConfig_mapsAllThreeLevels() {
        val off = SkinkApplication.mapTrackingProtectionConfig(TrackingProtectionLevel.OFF)
        assertEquals(ContentBlocking.AntiTracking.NONE, off.antiTracking)
        assertEquals(ContentBlocking.CookieBehavior.ACCEPT_ALL, off.cookieBehavior)
        assertFalse(off.strictSocial)

        val standard = SkinkApplication.mapTrackingProtectionConfig(TrackingProtectionLevel.STANDARD)
        assertEquals(ContentBlocking.AntiTracking.DEFAULT, standard.antiTracking)
        assertEquals(ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS, standard.cookieBehavior)
        assertFalse(standard.strictSocial)

        val strict = SkinkApplication.mapTrackingProtectionConfig(TrackingProtectionLevel.STRICT)
        assertEquals(ContentBlocking.AntiTracking.STRICT, strict.antiTracking)
        assertEquals(ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS, strict.cookieBehavior)
        assertTrue(strict.strictSocial)
    }

    @Test
    fun privateAndNormalExceptions_remainSeparateInState() {
        val normalSite = SiteSettingEntry(host = "nyaa.si", trackingProtection = false)
        val state = BrowserUiState(
            tabs = listOf(
                TabUiState(id = "n1", url = "https://nyaa.si/", isPrivate = false),
                TabUiState(id = "p1", url = "https://animepahe.pw/", isPrivate = true)
            ),
            siteSettings = listOf(normalSite),
            privateTrackingExemptHosts = setOf("animepahe.pw")
        )
        assertFalse(state.siteSettings.first { it.host == "nyaa.si" }.trackingProtection)
        assertTrue("animepahe.pw" in state.privateTrackingExemptHosts)
        assertTrue(state.siteSettings.none { it.host == "animepahe.pw" })
    }
}
