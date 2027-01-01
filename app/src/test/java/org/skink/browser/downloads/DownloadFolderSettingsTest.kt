package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.BrowserStorage

@RunWith(RobolectricTestRunner::class)
class DownloadFolderSettingsTest {

    @Test
    fun downloadDestination_roundTripsAfterRestart() {
        val app = RuntimeEnvironment.getApplication()
        val storage = BrowserStorage(app)
        storage.saveSettings(
            BrowserSettings(
                downloadTreeUri = "content://org.skink.test.documents/tree/root",
                downloadFolderLabel = "Downloads",
                downloadFolderPrompted = true
            )
        )
        val loaded = BrowserStorage(app).loadSettings()
        assertEquals("content://org.skink.test.documents/tree/root", loaded.downloadTreeUri)
        assertEquals("Downloads", loaded.downloadFolderLabel)
        assertTrue(loaded.downloadFolderPrompted)

        storage.saveSettings(
            loaded.copy(
                downloadTreeUri = "",
                downloadFolderLabel = "",
                downloadFolderPrompted = true
            )
        )
        val fallback = BrowserStorage(app).loadSettings()
        assertEquals("", fallback.downloadTreeUri)
        assertEquals("", fallback.downloadFolderLabel)
        assertTrue(fallback.downloadFolderPrompted)
    }

    @Test
    fun extensionAndUniqueNameRulesAreStable() {
        assertEquals("annual.pdf", DownloadFolderAccess.preserveExtension("report.pdf", "annual"))
        assertEquals("annual.pdf", DownloadFolderAccess.preserveExtension("report.pdf", "annual.pdf"))
        assertEquals("notes.txt", DownloadFolderAccess.preserveExtension("notes.txt", "../notes"))
        assertEquals("photo (2).jpg", DownloadFolderAccess.uniqueName(setOf("photo.jpg", "photo (1).jpg"), "photo.jpg"))
        assertFalse(DownloadFolderAccess.preserveExtension("report.pdf", "annual").contains("/"))
    }
}
