package org.skink.browser.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BrowserStorageTest {

    @Test
    fun saveSession_neverPersistsPrivateTabsOrPrivateActiveTab() {
        val storage = BrowserStorage(RuntimeEnvironment.getApplication())
        val session = SavedSession(
            tabs = listOf(
                SavedTab(id = "private1", url = "https://secret.example", title = "Secret", isPrivate = true),
                SavedTab(id = "public1", url = "https://example.com", title = "Example", sessionStateJson = "{\"history\":[]}")
            ),
            activeTabId = "private1",
            recentlyClosed = listOf(
                SavedTab(id = "closed-private", url = "https://private.example", title = "Private", isPrivate = true),
                SavedTab(id = "closed-public", url = "https://public.example", title = "Public")
            )
        )
        storage.saveSession(session)
        val loaded = storage.loadSession()
        assertEquals(listOf("public1"), loaded.tabs.map { it.id })
        assertEquals("public1", loaded.activeTabId)
        assertEquals(listOf("closed-public"), loaded.recentlyClosed.map { it.id })
        assertFalse(loaded.toString().contains("secret.example"))
        assertFalse(loaded.toString().contains("private.example"))
        assertEquals("{\"history\":[]}", loaded.tabs.single().sessionStateJson)
    }

    @Test
    fun legacySessionWithDuplicateTabIds_isDeduplicatedOnLoad() {
        val app = RuntimeEnvironment.getApplication()
        val storage = BrowserStorage(app)
        val dir = java.io.File(app.filesDir, "skink_state").apply { mkdirs() }
        val duplicateId = "59232187-6cbb-470e-b122-5073c9e2fbb6"
        val raw = kotlinx.serialization.json.Json { encodeDefaults = true }
            .encodeToString(
                SavedSession(
                    tabs = listOf(
                        SavedTab(id = duplicateId, url = "https://example.com/a", title = "A"),
                        SavedTab(id = duplicateId, url = "https://example.com/a", title = "A"),
                        SavedTab(id = "second", url = "https://example.org", title = "B")
                    ),
                    activeTabId = duplicateId,
                    recentlyClosed = listOf(
                        SavedTab(id = duplicateId, url = "https://example.com/a", title = "A"),
                        SavedTab(id = duplicateId, url = "https://example.com/a", title = "A")
                    )
                )
            )
        java.io.File(dir, "session.json").writeText(raw)

        val loaded = storage.loadSession()
        assertEquals(listOf(duplicateId, "second"), loaded.tabs.map { it.id })
        assertEquals(listOf(duplicateId), loaded.recentlyClosed.map { it.id })
        assertEquals(duplicateId, loaded.activeTabId)

        storage.saveSession(
            SavedSession(
                tabs = listOf(
                    SavedTab(id = "dup", url = "https://a.example", title = "A"),
                    SavedTab(id = "dup", url = "https://a.example", title = "A")
                ),
                activeTabId = "dup"
            )
        )
        assertEquals(listOf("dup"), storage.loadSession().tabs.map { it.id })
    }

    @Test
    fun session_roundTripPersistsTabGroupColor() {
        val storage = BrowserStorage(RuntimeEnvironment.getApplication())
        storage.saveSession(
            SavedSession(
                tabs = listOf(
                    SavedTab(
                        id = "grouped",
                        url = "https://example.com",
                        title = "Grouped",
                        groupName = "Work",
                        groupColor = TabGroupColor.TEAL
                    )
                ),
                activeTabId = "grouped"
            )
        )
        val loaded = storage.loadSession()
        assertEquals("Work", loaded.tabs.single().groupName)
        assertEquals(TabGroupColor.TEAL, loaded.tabs.single().groupColor)
    }

    @Test
    fun settings_roundTripPersistsSecurityFlags() {
        val storage = BrowserStorage(RuntimeEnvironment.getApplication())
        storage.saveSettings(
            BrowserSettings(
                safeBrowsingEnabled = false,
                trackingProtectionEnabled = false,
                httpsOnly = HttpsOnlyOption.ALL,
                dohOption = DohOption.CUSTOM,
                dohCustomUrl = "https://doh.example/dns-query"
            )
        )
        val loaded = storage.loadSettings()
        assertFalse(loaded.safeBrowsingEnabled)
        assertFalse(loaded.trackingProtectionEnabled)
        assertEquals(HttpsOnlyOption.ALL, loaded.httpsOnly)
        assertEquals(DohOption.CUSTOM, loaded.dohOption)
        assertEquals("https://doh.example/dns-query", loaded.dohCustomUrl)
        assertTrue(loaded.biometricLockPrivateTabs.not())
    }
}
