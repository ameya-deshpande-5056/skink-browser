package org.skink.browser.downloads

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DownloadFolderAccessTest {

    private val context: Application = RuntimeEnvironment.getApplication()

    @Test
    fun treeUriToDirectory_returnsNullForBlankOrMalformedInput() {
        assertNull(DownloadFolderAccess.treeUriToDirectory(context, ""))
        assertNull(DownloadFolderAccess.treeUriToDirectory(context, "   "))
        assertNull(DownloadFolderAccess.treeUriToDirectory(context, "not-a-uri"))
        assertNull(DownloadFolderAccess.treeUriToDirectory(context, "content://authority/tree"))
    }

    @Test
    fun treeUriToDirectory_mapsFileSchemeToPath() {
        val file = DownloadFolderAccess.treeUriToDirectory(context, "file:///storage/emulated/0/Download")
        assertEquals(File("/storage/emulated/0/Download"), file)
    }

    @Test
    fun treeUriToDirectory_mapsPrimaryVolumeToExternalStorage() {
        val uri = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FSub"
        val file = DownloadFolderAccess.treeUriToDirectory(context, uri)
        assertEquals(File(android.os.Environment.getExternalStorageDirectory(), "Download/Sub"), file)
    }

    @Test
    fun treeUriToDirectory_mapsNonPrimaryVolumeToStorageMount() {
        val uri = "content://com.android.externalstorage.documents/tree/ABCD-1234%3ADocuments"
        val file = DownloadFolderAccess.treeUriToDirectory(context, uri)
        assertEquals(File("/storage/ABCD-1234", "Documents"), file)
    }

    @Test
    fun treeUriToDirectory_handlesVolumeRootWithoutRelativePath() {
        val uri = "content://com.android.externalstorage.documents/tree/primary%3A"
        val file = DownloadFolderAccess.treeUriToDirectory(context, uri)
        assertEquals(android.os.Environment.getExternalStorageDirectory(), file)
    }
}
