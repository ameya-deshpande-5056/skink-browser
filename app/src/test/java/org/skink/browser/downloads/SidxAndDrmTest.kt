package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class SidxAndDrmTest {

    @Test
    fun sidxParser_buildsByteRangeSegmentsFromVersion0Box() {
        val bytes = buildSidx(
            version = 0,
            timescale = 1000,
            firstOffset = 0,
            entries = listOf(500 to 1000, 500 to 1500)
        )
        val segments = SidxParser.parse(bytes, "https://example.com/video.mp4", indexStartOffset = 100L)
        assertEquals(2, segments.size)
        // sidx box starts at 100, box size is 12 + 32 + 2 + 2 + 2*12? computed below.
        val first = segments[0]
        assertEquals(500L, first.byteRangeLength)
        assertEquals(first.byteRangeStart + 500L, segments[1].byteRangeStart)
        assertEquals(1.0, first.durationSec, 0.001)
        assertEquals(1.5, segments[1].durationSec, 0.001)
        assertTrue(first.byteRangeStart > 100L)
        assertEquals("https://example.com/video.mp4", first.uri)
    }

    @Test
    fun sidxParser_returnsEmptyForGarbage() {
        assertTrue(SidxParser.parse(ByteArray(4), "https://example.com/a.mp4", 0L).isEmpty())
        assertTrue(SidxParser.parse(ByteArray(64), "https://example.com/a.mp4", 0L).isEmpty())
    }

    @Test
    fun manifest_segmentBaseExtractsRangesAndInit() {
        val mpd = """
            <MPD mediaPresentationDuration="PT2S">
              <Period>
                <AdaptationSet mimeType="video/mp4">
                  <Representation id="v" bandwidth="1000">
                    <BaseURL>video.mp4</BaseURL>
                    <SegmentBase indexRange="100-199">
                      <Initialization range="0-99"/>
                    </SegmentBase>
                  </Representation>
                </AdaptationSet>
              </Period>
            </MPD>
        """.trimIndent()
        val parsed = DashManifestParser.parse(mpd, "https://example.com/a/manifest.mpd")
        val rep = parsed.representations.single()
        assertTrue(rep.isSegmentBase)
        assertEquals("0-99", rep.initRange)
        assertEquals("100-199", rep.indexRange)
        assertEquals("https://example.com/a/video.mp4", rep.singleFileUrl)
        assertEquals("https://example.com/a/video.mp4", rep.indexUrl)
        assertNotNull(DashManifestParser.parseRange("100-199"))
        assertEquals(100L to 199L, DashManifestParser.parseRange("100-199"))
        assertEquals(null, DashManifestParser.parseRange("bad"))
    }

    @Test
    fun manifest_ignoresGenericMp4ProtectionButRefusesWidevine() {
        val generic = """
            <MPD mediaPresentationDuration="PT4S">
              <Period>
                <AdaptationSet mimeType="video/mp4">
                  <ContentProtection schemeIdUri="urn:mpeg:dash:mp4protection:2011" value="cenc"/>
                  <SegmentTemplate timescale="1" duration="4" initialization="init.mp4" media="v-${'$'}Number${'$'}.m4s" startNumber="1"/>
                  <Representation id="v" bandwidth="1000"/>
                </AdaptationSet>
              </Period>
            </MPD>
        """.trimIndent()
        val ok = DashManifestParser.parse(generic, "https://example.com/m.mpd")
        assertFalse(ok.hasUnsupportedDrm)
        assertEquals(1, ok.representations.size)

        val widevine = generic.replace(
            "schemeIdUri=\"urn:mpeg:dash:mp4protection:2011\" value=\"cenc\"",
            "schemeIdUri=\"urn:uuid:edef8ba9-79d6-4ace-a3c8-27dcd51d21ed\" value=\"Widevine\""
        )
        val refused = DashManifestParser.parse(widevine, "https://example.com/m.mpd")
        assertTrue(refused.hasUnsupportedDrm)
    }

    private fun buildSidx(version: Int, timescale: Int, firstOffset: Long, entries: List<Pair<Int, Int>>): ByteArray {
        val size = 8 + 4 + 12 + 2 + 2 + entries.size * 12
        val buf = ByteBuffer.allocate(size)
        buf.putInt(size)
        buf.put("sidx".toByteArray(Charsets.US_ASCII))
        buf.putInt(version shl 24)
        buf.putInt(timescale)
        buf.putInt(0) // earliest_presentation_time
        buf.putInt(firstOffset.toInt())
        buf.putShort(0)
        buf.putShort(entries.size.toShort())
        entries.forEach { (refSize, duration) ->
            buf.putInt(refSize)
            buf.putInt(duration)
            buf.putInt(0x90000000.toInt())
        }
        return buf.array()
    }
}
