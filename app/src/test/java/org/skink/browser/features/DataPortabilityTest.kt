package org.skink.browser.features

import org.junit.Assert.assertEquals
import org.junit.Test
import org.skink.browser.data.BookmarkEntry

class DataPortabilityTest {

    @Test
    fun bookmarksHtml_roundTrips() {
        val items = listOf(
            BookmarkEntry("https://mozilla.org", "Mozilla", 1_700_000_000_000L),
            BookmarkEntry("https://example.com", "Example", 1_700_000_001_000L)
        )
        val html = DataPortability.exportBookmarksHtml(items)
        val parsed = DataPortability.importBookmarksHtml(html)
        assertEquals(2, parsed.size)
        assertEquals("https://mozilla.org", parsed[0].url)
        assertEquals("Example", parsed[1].title)
    }

    @Test
    fun passwordsCsv_roundTrips() {
        val creds = listOf(SavedCredential("1", "https://example.com", "alice", "s3cr3t,pass"))
        val csv = DataPortability.exportPasswordsCsv(creds)
        val parsed = DataPortability.importPasswordsCsv(csv)
        assertEquals(1, parsed.size)
        assertEquals("https://example.com", parsed[0].origin)
        assertEquals("alice", parsed[0].username)
        assertEquals("s3cr3t,pass", parsed[0].password)
    }

    @Test
    fun encryptedBackup_roundTripsWithPassphrase() {
        val payload = """{"bookmarks":["a","b"]}"""
        val bundle = DataPortability.encryptBackup(payload, "correct-horse-battery-staple")
        val decrypted = DataPortability.decryptBackup(bundle, "correct-horse-battery-staple")
        assertEquals(payload, decrypted)
    }
}
