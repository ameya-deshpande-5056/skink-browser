package org.skink.browser.torrent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TorrentFileTreeTest {

    @Test
    fun build_groupsFoldersAndAggregatesSizesAndIndices() {
        val entries = listOf(
            TorrentFileEntry(0, "Album/CD1/track01.flac", 100L),
            TorrentFileEntry(1, "Album/CD1/track02.flac", 200L),
            TorrentFileEntry(2, "Album/cover.jpg", 50L)
        )
        val roots = TorrentFileTree.build(entries)
        assertEquals(1, roots.size)
        val album = roots[0] as TorrentTreeNode.Folder
        assertEquals("Album", album.name)
        assertEquals(350L, album.totalBytes)
        assertEquals(listOf(0, 1, 2), album.fileIndices)
        assertEquals(2, album.children.size)
        val cd1 = album.children[0] as TorrentTreeNode.Folder
        assertEquals("CD1", cd1.name)
        assertEquals("Album/CD1", cd1.path)
        assertEquals(300L, cd1.totalBytes)
        assertEquals(listOf(0, 1), cd1.fileIndices)
        val cover = album.children[1] as TorrentTreeNode.FileNode
        assertEquals("cover.jpg", cover.name)
        assertEquals(50L, cover.sizeBytes)
    }

    @Test
    fun folderSelectionState_handlesAllPartialNone() {
        val entries = listOf(
            TorrentFileEntry(0, "Show/ep1.mkv", 1000L),
            TorrentFileEntry(1, "Show/ep2.mkv", 1000L)
        )
        val show = TorrentFileTree.build(entries).single() as TorrentTreeNode.Folder

        assertEquals(
            FolderSelectionState.ALL,
            TorrentFileTree.folderSelectionState(show, mapOf(0 to TorrentFilePriority.NORMAL, 1 to TorrentFilePriority.HIGH))
        )
        assertEquals(
            FolderSelectionState.PARTIAL,
            TorrentFileTree.folderSelectionState(show, mapOf(0 to TorrentFilePriority.IGNORE, 1 to TorrentFilePriority.NORMAL))
        )
        assertEquals(
            FolderSelectionState.NONE,
            TorrentFileTree.folderSelectionState(show, mapOf(0 to TorrentFilePriority.IGNORE, 1 to TorrentFilePriority.IGNORE))
        )
    }

    @Test
    fun flattenVisible_respectsCollapsedFolders() {
        val entries = listOf(
            TorrentFileEntry(0, "Dir/a.bin", 10L),
            TorrentFileEntry(1, "Dir/b.bin", 20L),
            TorrentFileEntry(2, "readme.txt", 5L)
        )
        val roots = TorrentFileTree.build(entries)
        val collapsed = TorrentFileTree.flattenVisible(roots, emptySet())
        assertEquals(listOf("Dir", "readme.txt"), collapsed.map { it.name })

        val expanded = TorrentFileTree.flattenVisible(roots, setOf("Dir"))
        assertEquals(listOf("Dir", "a.bin", "b.bin", "readme.txt"), expanded.map { it.name })
    }

    @Test
    fun summarize_countsOnlySelectedFilesAndBytes() {
        val entries = listOf(
            TorrentFileEntry(0, "a.mkv", 500L),
            TorrentFileEntry(1, "b.mkv", 300L),
            TorrentFileEntry(2, "c.srt", 20L)
        )
        val priorities = mapOf(
            0 to TorrentFilePriority.HIGH,
            1 to TorrentFilePriority.IGNORE,
            2 to TorrentFilePriority.NORMAL
        )
        val summary = TorrentFileTree.summarize(entries, priorities)
        assertEquals(2, summary.selectedFiles)
        assertEquals(3, summary.totalFiles)
        assertEquals(520L, summary.selectedBytes)
        assertEquals(820L, summary.totalBytes)
    }

    @Test
    fun formatSaveDestination_respectsSortDownloadsByType() {
        assertEquals(
            "MyDownloads/Torrents/LinuxISO",
            TorrentFileTree.formatSaveDestination("MyDownloads", "LinuxISO", sortDownloadsByType = true)
        )
        assertEquals(
            "MyDownloads/LinuxISO",
            TorrentFileTree.formatSaveDestination("MyDownloads/", "/LinuxISO/", sortDownloadsByType = false)
        )
        assertTrue(
            TorrentFileTree.formatSaveDestination("", "", sortDownloadsByType = true).endsWith("/Torrents/Torrent")
        )
    }
}
