package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadCategoryResolverTest {

    @Test
    fun mapsCommonExtensionsCaseInsensitively() {
        assertEquals(DownloadCategoryResolver.VIDEOS, DownloadCategoryResolver.resolveCategory("movie.MP4"))
        assertEquals(DownloadCategoryResolver.VIDEOS, DownloadCategoryResolver.resolveCategory("clip.mkv"))
        assertEquals(DownloadCategoryResolver.VIDEOS, DownloadCategoryResolver.resolveCategory("stream.m3u8"))
        assertEquals(DownloadCategoryResolver.MUSIC, DownloadCategoryResolver.resolveCategory("song.FLAC"))
        assertEquals(DownloadCategoryResolver.MUSIC, DownloadCategoryResolver.resolveCategory("track.opus"))
        assertEquals(DownloadCategoryResolver.IMAGES, DownloadCategoryResolver.resolveCategory("photo.HEIC"))
        assertEquals(DownloadCategoryResolver.IMAGES, DownloadCategoryResolver.resolveCategory("icon.SVG"))
        assertEquals(DownloadCategoryResolver.DOCUMENTS, DownloadCategoryResolver.resolveCategory("report.PDF"))
        assertEquals(DownloadCategoryResolver.DOCUMENTS, DownloadCategoryResolver.resolveCategory("notes.md"))
        assertEquals(DownloadCategoryResolver.COMPRESSED, DownloadCategoryResolver.resolveCategory("backup.7Z"))
        assertEquals(DownloadCategoryResolver.PROGRAMS, DownloadCategoryResolver.resolveCategory("app.APK"))
        assertEquals(DownloadCategoryResolver.PROGRAMS, DownloadCategoryResolver.resolveCategory("tool.AppImage"))
        assertEquals(DownloadCategoryResolver.PROGRAMS, DownloadCategoryResolver.resolveCategory("linux.ISO"))
    }

    @Test
    fun mapsDoubleCompressedExtensions() {
        assertEquals(DownloadCategoryResolver.COMPRESSED, DownloadCategoryResolver.resolveCategory("archive.tar.gz"))
        assertEquals(DownloadCategoryResolver.COMPRESSED, DownloadCategoryResolver.resolveCategory("src.TAR.XZ"))
        assertEquals(DownloadCategoryResolver.COMPRESSED, DownloadCategoryResolver.resolveCategory("data.tar.bz2"))
        assertEquals(DownloadCategoryResolver.COMPRESSED, DownloadCategoryResolver.resolveCategory("dump.tar.zst"))
    }

    @Test
    fun fallsBackToMimeTypeForMissingOrGenericExtensions() {
        assertEquals(DownloadCategoryResolver.VIDEOS, DownloadCategoryResolver.resolveCategory("download.bin", "video/mp4"))
        assertEquals(DownloadCategoryResolver.MUSIC, DownloadCategoryResolver.resolveCategory("audio", "audio/mpeg; charset=utf-8"))
        assertEquals(DownloadCategoryResolver.IMAGES, DownloadCategoryResolver.resolveCategory("pic.bin", "image/webp"))
        assertEquals(DownloadCategoryResolver.DOCUMENTS, DownloadCategoryResolver.resolveCategory("readme", "text/plain"))
        assertEquals(DownloadCategoryResolver.DOCUMENTS, DownloadCategoryResolver.resolveCategory("doc.bin", "application/pdf"))
    }

    @Test
    fun classifiesTorrentsByExtensionFlagAndMime() {
        assertEquals(DownloadCategoryResolver.TORRENTS, DownloadCategoryResolver.resolveCategory("ubuntu.torrent"))
        assertEquals(DownloadCategoryResolver.TORRENTS, DownloadCategoryResolver.resolveCategory("ubuntu.iso", isTorrent = true))
        assertEquals(DownloadCategoryResolver.TORRENTS, DownloadCategoryResolver.resolveCategory("file.bin", "application/x-bittorrent"))
    }

    @Test
    fun fallsBackToGeneralWhenUnknown() {
        assertEquals(DownloadCategoryResolver.GENERAL, DownloadCategoryResolver.resolveCategory("blob.unknownext"))
        assertEquals(DownloadCategoryResolver.GENERAL, DownloadCategoryResolver.resolveCategory("file.bin", "application/octet-stream"))
        assertEquals(DownloadCategoryResolver.GENERAL, DownloadCategoryResolver.resolveCategory("noext", null))
    }
}
