package org.skink.browser.downloads

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashAndGrabberTest {

    private val sampleMpd = """
        <?xml version="1.0" encoding="UTF-8"?>
        <MPD xmlns="urn:mpeg:dash:schema:mpd:2011" type="static" mediaPresentationDuration="PT10S">
          <Period duration="PT10S">
            <AdaptationSet mimeType="video/mp4">
              <SegmentTemplate timescale="1" duration="4" initialization="init-video-${'$'}RepresentationID${'$'}.mp4" media="seg-${'$'}RepresentationID${'$'}-${'$'}Number%05d${'$'}.m4s" startNumber="1"/>
              <Representation id="v1" bandwidth="500000" codecs="avc1.4d401f"/>
              <Representation id="v2" bandwidth="2000000" codecs="avc1.64001f"/>
            </AdaptationSet>
            <AdaptationSet mimeType="audio/mp4">
              <SegmentTemplate timescale="1000" initialization="init-audio.mp4" media="a-${'$'}Time${'$'}.m4s">
                <SegmentTimeline>
                  <S t="0" d="2000" r="1"/>
                  <S d="1000"/>
                </SegmentTimeline>
              </SegmentTemplate>
              <Representation id="a1" bandwidth="128000"/>
            </AdaptationSet>
          </Period>
        </MPD>
    """.trimIndent()

    @Test
    fun dashParser_picksBestTracksAndBuildsTemplateUrls() {
        val manifest = DashManifestParser.parse(sampleMpd, "https://cdn.example.com/video/manifest.mpd")
        assertFalse(manifest.hasUnsupportedDrm)
        val (video, audio) = DashManifestParser.selectTracks(manifest)
        assertEquals("v2", video?.id)
        assertEquals("a1", audio?.id)
        assertEquals("https://cdn.example.com/video/init-video-v2.mp4", video?.initUrl)
        assertEquals(3, video?.segments?.size)
        assertEquals("https://cdn.example.com/video/seg-v2-00001.m4s", video?.segments?.first()?.uri)
        assertEquals("https://cdn.example.com/video/seg-v2-00003.m4s", video?.segments?.last()?.uri)
        assertEquals(3, audio?.segments?.size)
        assertEquals("https://cdn.example.com/video/a-0.m4s", audio?.segments?.first()?.uri)
        assertEquals("https://cdn.example.com/video/a-4000.m4s", audio?.segments?.last()?.uri)
    }

    @Test
    fun dashParser_parsesSegmentListAndRejectsDrm() {
        val listMpd = """
            <MPD mediaPresentationDuration="PT4S">
              <Period>
                <AdaptationSet mimeType="video/mp4">
                  <SegmentList>
                    <Initialization sourceURL="init.mp4"/>
                    <SegmentURL media="s1.m4s"/>
                    <SegmentURL media="s2.m4s"/>
                  </SegmentList>
                  <Representation id="v" bandwidth="1000"/>
                </AdaptationSet>
              </Period>
            </MPD>
        """.trimIndent()
        val parsed = DashManifestParser.parse(listMpd, "https://example.com/a/b/manifest.mpd")
        val rep = parsed.representations.single()
        assertEquals("https://example.com/a/b/init.mp4", rep.initUrl)
        assertEquals(listOf("https://example.com/a/b/s1.m4s", "https://example.com/a/b/s2.m4s"), rep.segments.map { it.uri })

        val drmMpd = """
            <MPD><Period><AdaptationSet mimeType="video/mp4">
              <ContentProtection schemeIdUri="urn:uuid:EDEF8BA9-79D6-4ACE-A3C8-27DCD51D21ED"/>
              <Representation id="v" bandwidth="1000"/>
            </AdaptationSet></Period></MPD>
        """.trimIndent()
        val drm = DashManifestParser.parse(drmMpd, "https://example.com/manifest.mpd")
        assertTrue(drm.hasUnsupportedDrm)
    }

    @Test
    fun dashParser_mergesMultiPeriodAndSelectsSubtitles() {
        val mpd = """
            <MPD mediaPresentationDuration="PT8S">
              <Period id="p1" duration="PT4S">
                <AdaptationSet mimeType="video/mp4">
                  <SegmentTemplate timescale="1" duration="4" initialization="init.mp4" media="v-${'$'}Number${'$'}.m4s" startNumber="1"/>
                  <Representation id="v" bandwidth="1000"/>
                </AdaptationSet>
              </Period>
              <Period id="p2" duration="PT4S">
                <AdaptationSet mimeType="video/mp4">
                  <SegmentTemplate timescale="1" duration="4" initialization="init.mp4" media="v-${'$'}Number${'$'}.m4s" startNumber="3"/>
                  <Representation id="v" bandwidth="1000"/>
                </AdaptationSet>
                <AdaptationSet contentType="text" lang="en">
                  <SegmentList><SegmentURL media="sub-1.vtt"/><SegmentURL media="sub-2.vtt"/></SegmentList>
                  <Representation id="en" bandwidth="0" mimeType="text/vtt"/>
                </AdaptationSet>
              </Period>
            </MPD>
        """.trimIndent()
        val parsed = DashManifestParser.parse(mpd, "https://example.com/a/manifest.mpd")
        val video = parsed.representations.first { it.id == "v" }
        assertEquals(2, video.segments.size)
        assertEquals(listOf("https://example.com/a/v-1.m4s", "https://example.com/a/v-3.m4s"), video.segments.map { it.uri })
        val subs = DashManifestParser.selectSubtitles(parsed)
        assertEquals(1, subs.size)
        assertEquals("text/vtt", subs.single().mimeType)
        val (bestVideo, bestAudio) = DashManifestParser.selectTracks(parsed)
        assertEquals("v", bestVideo?.id)
        assertTrue(bestAudio == null)
    }

    @Test
    fun dashHelpers_detectUrlAndTargetExtension() {
        assertTrue(DashDownloader.isDashUrl("https://example.com/v/manifest.mpd?token=1"))
        assertFalse(DashDownloader.isDashUrl("https://example.com/file.mp4"))
        assertEquals("manifest.mp4", DashDownloader.dashTargetFile(java.io.File("/tmp/manifest.mpd")).name)
        assertEquals("movie.mkv", DashDownloader.dashTargetFile(java.io.File("/tmp/movie.mkv")).name)
    }

    @Test
    fun siteGrabber_extractsSameOriginLinksAndAssets() {
        val html = """
            <html><body>
            <a href="/about">About</a>
            <a href="https://other.example/x">External</a>
            <a href="/about#team">About</a>
            <img src="img/logo.png" srcset="img/logo.png 1x, img/logo@2x.png 2x">
            <script src="https://other.example/app.js"></script>
            </body></html>
        """.trimIndent()
        val base = "https://example.com/docs/index.html"
        val links = SiteGrabber.extractLinks(html, base)
        assertEquals(listOf("https://example.com/about"), links)
        val assets = SiteGrabber.extractAssets(html, base)
        assertTrue("https://example.com/docs/img/logo.png" in assets)
        assertTrue("https://example.com/docs/img/logo@2x.png" in assets)
        assertTrue("https://other.example/app.js" in assets)

        val origin = java.net.URI("https://example.com/docs/")
        assertTrue(SiteGrabber.isSameOrigin(origin, "https://example.com/about"))
        assertFalse(SiteGrabber.isSameOrigin(origin, "https://sub.example.com/about"))
        assertFalse(SiteGrabber.isSameOrigin(origin, "http://example.com/about"))
    }

    @Test
    fun downloadRecord_serializesForPersistence() {
        val record = DownloadRecord(
            id = "abc",
            url = "https://example.com/file.mp4",
            targetPath = "/tmp/file.mp4",
            category = "Video",
            totalBytes = 100,
            completedBytes = 50,
            status = DownloadStatus.PAUSED,
            request = DownloadRequest(
                url = "https://example.com/file.mp4",
                existingId = "abc",
                headers = mapOf("Referer" to "https://example.com"),
                segments = 8,
                requestBody = byteArrayOf(1, 2, 3),
                fileConflictPolicy = FileConflictPolicy.AUTO_RENAME
            )
        )
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val text = json.encodeToString(record)
        val restored = json.decodeFromString<DownloadRecord>(text)
        assertEquals("abc", restored.id)
        assertEquals(DownloadStatus.PAUSED, restored.status)
        assertEquals("https://example.com", restored.request.headers["Referer"])
        assertNotNull(restored.request.requestBody)
        assertTrue(restored.request.requestBody.contentEquals(byteArrayOf(1, 2, 3)))
    }
}
