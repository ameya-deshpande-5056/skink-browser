package org.skink.browser.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.skink.browser.downloads.DownloadRecord
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadStatus
import org.skink.browser.torrent.TorrentItemState
import org.skink.browser.ui.screens.DownloadsScreen
import org.skink.browser.ui.theme.SkinkTheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class DownloadListUiRegressionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun downloadsScreen_rendersLargeMixedListWithoutDuplicateKeys() {
        val records = (0 until 250).map { index ->
            DownloadRecord(
                id = "download-$index",
                url = "https://example.com/file-$index.bin",
                targetPath = "/storage/emulated/0/Android/data/org.skink.browser/files/Download/file-$index.bin",
                category = if (index % 2 == 0) "Video" else "Music",
                totalBytes = 10_000L + index,
                completedBytes = if (index % 3 == 0) 10_000L + index else index * 10L,
                status = if (index % 3 == 0) DownloadStatus.COMPLETED else DownloadStatus.DOWNLOADING,
                displayName = "file-$index.bin",
                request = DownloadRequest(url = "https://example.com/file-$index.bin")
            )
        }
        val torrents = (0 until 25).map { index ->
            TorrentItemState(
                id = "torrent-$index",
                infoHash = "hash-$index",
                name = "task-$index",
                saveDir = "/storage/emulated/0/Android/data/org.skink.browser/files/Download",
                totalBytes = 100_000L + index,
                downloadedBytes = 25_000L,
                numPeers = 4,
                numSeeds = 2,
                numLeeches = 2,
                piecesTotal = 100,
                piecesHave = 25,
                status = DownloadStatus.DOWNLOADING
            )
        }
        composeRule.setContent {
            SkinkTheme {
                DownloadsScreen(
                    records = records,
                    torrents = torrents,
                    isPrivateTab = false,
                    askBeforeAddingTorrent = true,
                    onBack = {},
                    onAddDownload = {},
                    onAddMagnet = { _, _, _ -> },
                    onPickTorrentFile = {},
                    onPauseDownload = {},
                    onResumeDownload = {},
                    onCancelDownload = {},
                    onRemoveDownload = { _, _ -> },
                    onPauseTorrent = {},
                    onResumeTorrent = {},
                    onRecheckTorrent = {},
                    onRemoveTorrent = { _, _ -> },
                    onOpenSourcePage = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("Downloads").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Files").onFirst().assertIsDisplayed()
    }
}
