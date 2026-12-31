package org.skink.browser.downloads

import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import java.net.URI
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.ceil

data class DashSegment(
    val index: Int,
    val uri: String,
    val durationSec: Double = 0.0,
    val byteRangeStart: Long = -1L,
    val byteRangeLength: Long = -1L
)

data class DashRepresentation(
    val id: String,
    val mimeType: String,
    val bandwidth: Long,
    val codecs: String = "",
    val initUrl: String = "",
    val segments: List<DashSegment> = emptyList(),
    val singleFileUrl: String = "",
    val initRange: String = "",
    val indexRange: String = "",
    val indexUrl: String = "",
    val isSegmentBase: Boolean = false
) {
    val isVideo: Boolean get() = mimeType.startsWith("video/")
    val isAudio: Boolean get() = mimeType.startsWith("audio/")
}

data class DashManifest(
    val representations: List<DashRepresentation> = emptyList(),
    val hasUnsupportedDrm: Boolean = false,
    val drmReason: String = ""
)

/**
 * Minimal DASH (MPD) parser covering SegmentTemplate ($Number$/$Time$/$RepresentationID$/$Bandwidth$,
 * SegmentTimeline and constant duration), SegmentList, and single-file representations.
 */
object DashManifestParser {

    private val templateToken = Regex("\\$([A-Za-z0-9]+)(?:%0(\\d+)d)?\\$")
    private val isoDuration = Regex(
        "^P(?:(\\d+(?:\\.\\d+)?)D)?(?:T(?:(\\d+(?:\\.\\d+)?)H)?(?:(\\d+(?:\\.\\d+)?)M)?(?:(\\d+(?:\\.\\d+)?)S)?)?$",
        RegexOption.IGNORE_CASE
    )

    fun parse(xml: String, manifestUrl: String): DashManifest {
        val doc = runCatching {
            DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isExpandEntityReferences = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            }.newDocumentBuilder().parse(InputSource(StringReader(xml)))
        }.getOrElse { return DashManifest() }
        val root = doc.documentElement ?: return DashManifest()

        val drmMarkers = listOf(
            "edef8ba9", "widevine", "9a04f079", "playready", "fairplay",
            "skd://", "streamingkeydelivery", "sample-aes", "e2719d58", "clearkey"
        )
        val drmElement = allElements(root, "ContentProtection").firstOrNull { el ->
            val haystack = (el.getAttribute("schemeIdUri") + " " + el.getAttribute("value") + " " + el.textContent).lowercase()
            drmMarkers.any { haystack.contains(it) }
        }
        if (drmElement != null) {
            val scheme = drmElement.getAttribute("schemeIdUri")
            return DashManifest(
                hasUnsupportedDrm = true,
                drmReason = "DRM-protected DASH stream is unsupported${if (scheme.isNotBlank()) " ($scheme)" else ""}"
            )
        }

        val mpdBase = resolve(childText(root, "BaseURL").orEmpty(), manifestUrl)
        val periods = children(root, "Period").ifEmpty { listOf(root) }
        val mpdDuration = parseIsoDuration(root.getAttribute("mediaPresentationDuration"))
        val reps = mutableListOf<DashRepresentation>()
        val repIndex = linkedMapOf<String, Int>()
        periods.forEach { period ->
        val periodBase = resolve(childText(period, "BaseURL").orEmpty(), mpdBase)
        val periodDurationSec = parseIsoDuration(period.getAttribute("duration")) ?: mpdDuration
        children(period, "AdaptationSet").forEach { adapt ->
            val adaptBase = resolve(childText(adapt, "BaseURL").orEmpty(), periodBase)
            val adaptMime = adapt.getAttribute("mimeType").trim()
            val adaptType = adapt.getAttribute("contentType").trim()
            val templateEl = child(adapt, "SegmentTemplate")
            val listEl = child(adapt, "SegmentList")
            val adaptBaseEl = child(adapt, "SegmentBase")
            val template = templateEl?.let { parseTemplate(it, periodDurationSec) }

            children(adapt, "Representation").forEach { rep ->
                val repBase = resolve(childText(rep, "BaseURL").orEmpty(), adaptBase)
                val repMime = rep.getAttribute("mimeType").trim().ifBlank { adaptMime }.ifBlank {
                    when {
                        adaptType.equals("video", true) -> "video/mp4"
                        adaptType.equals("audio", true) -> "audio/mp4"
                        adaptType.equals("text", true) || adaptType.equals("subtitle", true) -> "text/vtt"
                        else -> ""
                    }
                }
                val id = rep.getAttribute("id").ifBlank { "0" }
                val bandwidth = rep.getAttribute("bandwidth").toLongOrNull() ?: 0L
                val codecs = rep.getAttribute("codecs").trim().ifBlank { adapt.getAttribute("codecs").trim() }

                var initUrl = ""
                val segments = mutableListOf<DashSegment>()

                val listInit = listEl?.let { childText(it, "Initialization") }
                val listInitUrl = listEl?.let { child(it, "Initialization") }?.getAttribute("sourceURL").orEmpty()
                if (templateEl != null && template != null) {
                    val initTemplate = templateEl.getAttribute("initialization")
                    if (initTemplate.isNotBlank()) {
                        initUrl = resolve(substituteTemplate(initTemplate, null, null, bandwidth, id), repBase)
                    }
                    val mediaTemplate = templateEl.getAttribute("media")
                    if (mediaTemplate.isNotBlank() && template.segmentCount > 0) {
                        for (i in 0 until template.segmentCount) {
                            val number = template.startNumber + i
                            val time = if (template.times.isNotEmpty()) template.times[i] else i.toLong() * template.duration
                            val uri = substituteTemplate(mediaTemplate, number, time, bandwidth, id)
                            segments.add(
                                DashSegment(
                                    index = i,
                                    uri = resolve(uri, repBase),
                                    durationSec = template.segmentDurations.getOrElse(i) { template.durationSec }
                                )
                            )
                        }
                    }
                } else if (listEl != null) {
                    if (listInitUrl.isNotBlank() || !listInit.isNullOrBlank()) {
                        initUrl = resolve(listInitUrl.ifBlank { listInit.orEmpty() }, repBase)
                    }
                    children(listEl, "SegmentURL").forEachIndexed { idx, segEl ->
                        val media = segEl.getAttribute("media").ifBlank { segEl.getAttribute("mediaRange") }
                        if (media.isNotBlank() && !media.startsWith("bytes=")) {
                            segments.add(DashSegment(idx, resolve(media, repBase)))
                        }
                    }
                }

                val segBaseEl = child(rep, "SegmentBase") ?: adaptBaseEl
                var initRange = ""
                var indexRange = ""
                var indexUrl = ""
                var isSegmentBase = false
                if (templateEl == null && listEl == null && segBaseEl != null) {
                    isSegmentBase = true
                    initRange = (child(segBaseEl, "Initialization") ?: child(adapt, "Initialization"))
                        ?.getAttribute("range").orEmpty()
                    val repIndexEl = child(segBaseEl, "RepresentationIndex")
                    indexRange = repIndexEl?.getAttribute("range")?.ifBlank { segBaseEl.getAttribute("indexRange") }
                        ?: segBaseEl.getAttribute("indexRange")
                    val indexSource = repIndexEl?.getAttribute("sourceURL").orEmpty()
                    indexUrl = if (indexSource.isNotBlank()) resolve(indexSource, repBase) else repBase
                }

                val singleFile = when {
                    segments.isNotEmpty() -> ""
                    repBase != adaptBase || child(rep, "BaseURL") != null -> repBase
                    listEl == null && templateEl == null -> repBase
                    else -> ""
                }

                val key = "$id|$repMime"
                val existingIdx = repIndex[key]
                if (existingIdx != null && (segments.isNotEmpty() || reps[existingIdx].segments.isNotEmpty())) {
                    val existing = reps[existingIdx]
                    val offset = existing.segments.size
                    val merged = existing.segments + segments.mapIndexed { i, seg -> seg.copy(index = offset + i) }
                    reps[existingIdx] = existing.copy(
                        initUrl = existing.initUrl.ifBlank { initUrl },
                        segments = merged,
                        singleFileUrl = if (merged.isEmpty()) existing.singleFileUrl.ifBlank { singleFile } else ""
                    )
                } else {
                    repIndex[key] = reps.size
                    reps.add(
                        DashRepresentation(
                            id = id,
                            mimeType = repMime,
                            bandwidth = bandwidth,
                            codecs = codecs,
                            initUrl = initUrl,
                            segments = segments,
                            singleFileUrl = singleFile,
                            initRange = initRange,
                            indexRange = indexRange,
                            indexUrl = indexUrl,
                            isSegmentBase = isSegmentBase
                        )
                    )
                }
            }
        }
        }
        return DashManifest(representations = reps)
    }

    fun selectSubtitles(manifest: DashManifest): List<DashRepresentation> {
        return manifest.representations.filter { rep ->
            val mime = rep.mimeType.lowercase()
            rep.segments.isNotEmpty() || rep.singleFileUrl.isNotBlank()
        }.filter { rep ->
            val mime = rep.mimeType.lowercase()
            mime.startsWith("text/") || mime.contains("ttml") || mime.contains("vtt") || mime.contains("subtitle")
        }
    }

    fun selectTracks(manifest: DashManifest): Pair<DashRepresentation?, DashRepresentation?> {
        val usable = manifest.representations.filter { it.segments.isNotEmpty() || it.singleFileUrl.isNotBlank() }
        val video = usable.filter { it.isVideo }.maxByOrNull { it.bandwidth }
        val audio = usable.filter { it.isAudio }.maxByOrNull { it.bandwidth }
        if (video != null || audio != null) return video to audio
        val media = usable.filterNot { rep ->
            val mime = rep.mimeType.lowercase()
            mime.startsWith("text/") || mime.contains("ttml") || mime.contains("vtt")
        }
        return media.maxByOrNull { it.bandwidth } to null
    }

    fun parseIsoDuration(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val m = isoDuration.matchEntire(raw.trim()) ?: return null
        val days = m.groupValues[1].toDoubleOrNull() ?: 0.0
        val hours = m.groupValues[2].toDoubleOrNull() ?: 0.0
        val mins = m.groupValues[3].toDoubleOrNull() ?: 0.0
        val secs = m.groupValues[4].toDoubleOrNull() ?: 0.0
        return days * 86400 + hours * 3600 + mins * 60 + secs
    }

    fun substituteTemplate(template: String, number: Long?, time: Long?, bandwidth: Long, repId: String): String {
        val escaped = template.replace("$$", "\u0000")
        val replaced = templateToken.replace(escaped) { m ->
            val name = m.groupValues[1]
            val width = m.groupValues[2].toIntOrNull()
            val value = when (name) {
                "Number" -> number?.let { formatNumber(it, width) }
                "Time" -> time?.let { formatNumber(it, width) }
                "Bandwidth" -> formatNumber(bandwidth, width)
                "RepresentationID" -> repId
                else -> null
            }
            value ?: m.value
        }
        return replaced.replace("\u0000", "$")
    }

    private fun formatNumber(value: Long, width: Int?): String =
        if (width != null && width > 0) value.toString().padStart(width, '0') else value.toString()

    private data class TemplateInfo(
        val startNumber: Long,
        val segmentCount: Int,
        val timeList: List<Long>,
        val duration: Long,
        val durationSec: Double
    ) {
        val times: List<Long> get() = timeList
        val segmentDurations: List<Double> get() = List(timeList.size) { durationSec }
    }

    private fun parseTemplate(template: Element, periodDurationSec: Double?): TemplateInfo {
        val startNumber = template.getAttribute("startNumber").toLongOrNull() ?: 1L
        val timescale = template.getAttribute("timescale").toLongOrNull()?.takeIf { it > 0 } ?: 1L
        val duration = template.getAttribute("duration").toLongOrNull() ?: 0L
        val durationSec = if (duration > 0) duration.toDouble() / timescale else 0.0
        val timeline = child(template, "SegmentTimeline")
        if (timeline != null) {
            val times = mutableListOf<Long>()
            var cursor = 0L
            children(timeline, "S").forEach { s ->
                val d = s.getAttribute("d").toLongOrNull() ?: return@forEach
                val t = s.getAttribute("t").toLongOrNull()
                if (t != null) cursor = t
                val r = s.getAttribute("r").toLongOrNull() ?: 0L
                val repeats = if (r < 0) 1000 else r.coerceAtMost(1000)
                for (i in 0..repeats) {
                    times.add(cursor)
                    cursor += d
                }
            }
            return TemplateInfo(startNumber, times.size, times, duration, durationSec)
        }
        val count = if (durationSec > 0 && periodDurationSec != null && periodDurationSec > 0) {
            ceil(periodDurationSec / durationSec).toInt().coerceAtMost(100_000)
        } else 0
        return TemplateInfo(startNumber, count, emptyList(), duration, durationSec)
    }

    private fun resolve(ref: String, base: String): String {
        if (ref.isBlank()) return base
        return runCatching { URI(base).resolve(ref.trim()).toString() }.getOrDefault(ref)
    }

    private fun childText(el: Element, name: String): String? = child(el, name)?.textContent?.trim()

    private fun child(el: Element, name: String): Element? {
        val nodes = el.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            if (n is Element && (n.localName == name || n.nodeName == name)) return n
        }
        return null
    }

    private fun children(el: Element, name: String): List<Element> {
        val out = mutableListOf<Element>()
        val nodes = el.childNodes
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            if (n is Element && (n.localName == name || n.nodeName == name)) out.add(n)
        }
        return out
    }

    private fun firstDescendant(el: Element, name: String): Element? = allElements(el, name).firstOrNull()

    private fun allElements(el: Element, name: String): List<Element> {
        val out = mutableListOf<Element>()
        val nodes = el.getElementsByTagName("*")
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            if (n is Element && (n.localName == name || n.nodeName == name)) out.add(n)
        }
        return out
    }

    /** Parses a byte range attribute like "1000-2000" (inclusive). */
    fun parseRange(range: String): Pair<Long, Long>? {
        val parts = range.trim().split('-')
        if (parts.size != 2) return null
        val start = parts[0].toLongOrNull() ?: return null
        val end = parts[1].toLongOrNull() ?: return null
        if (start < 0 || end < start) return null
        return start to end
    }
}
