package org.skink.browser.downloads

import java.net.URI

data class HlsKey(
    val method: String = "NONE",
    val uri: String = "",
    val ivHex: String = ""
)

data class HlsSegment(
    val index: Int,
    val uri: String,
    val durationSec: Double = 0.0,
    val byteRangeOffset: Long = -1L,
    val byteRangeLength: Long = -1L,
    val key: HlsKey = HlsKey(),
    val initSegmentUri: String = ""
)

data class HlsVariant(
    val uri: String,
    val bandwidth: Long,
    val resolution: String = "",
    val codecs: String = ""
)

data class HlsPlaylist(
    val isMaster: Boolean,
    val variants: List<HlsVariant> = emptyList(),
    val segments: List<HlsSegment> = emptyList(),
    val hasUnsupportedDrm: Boolean = false,
    val drmReason: String = ""
)

object HlsPlaylistParser {

    fun declaresUnsupportedDrm(content: String): Boolean {
        val upper = content.uppercase()
        return upper.contains("METHOD=SAMPLE-AES") ||
            upper.contains("EDEF8BA9-79D6-4ACE-A3C8-27DCD51D21ED") || // Widevine
            upper.contains("9A04F079-9840-4286-AB92-E65BE0885F95") || // PlayReady
            upper.contains("SKD://") ||
            upper.contains("COM.APPLE.STREAMINGKEYDELIVERY")
    }

    fun parse(content: String, baseUrl: String): HlsPlaylist {
        if (declaresUnsupportedDrm(content)) {
            return HlsPlaylist(isMaster = false, hasUnsupportedDrm = true, drmReason = "DRM-protected stream is unsupported")
        }
        val lines = content.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val isMaster = lines.any { it.startsWith("#EXT-X-STREAM-INF:") }
        if (isMaster) {
            val variants = mutableListOf<HlsVariant>()
            var i = 0
            while (i < lines.size) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-STREAM-INF:")) {
                    val bw = Regex("BANDWIDTH=(\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                    val res = Regex("RESOLUTION=([^,]+)").find(line)?.groupValues?.get(1).orEmpty()
                    val codecs = Regex("CODECS=\"([^\"]+)\"").find(line)?.groupValues?.get(1).orEmpty()
                    val nextUrl = lines.getOrNull(i + 1)?.takeIf { !it.startsWith("#") }
                    if (nextUrl != null) {
                        variants.add(HlsVariant(resolveUrl(baseUrl, nextUrl), bw, res, codecs))
                    }
                }
                i++
            }
            return HlsPlaylist(isMaster = true, variants = variants.sortedByDescending { it.bandwidth })
        }

        val segments = mutableListOf<HlsSegment>()
        var currentKey = HlsKey()
        var currentMap = ""
        var nextByteRangeOffset = -1L
        var pendingRangeOffset = -1L
        var pendingRangeLength = -1L
        var pendingDuration = 0.0
        var idx = 0

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-KEY:") -> {
                    val method = Regex("METHOD=([^,]+)").find(line)?.groupValues?.get(1).orEmpty()
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1).orEmpty()
                    val iv = Regex("IV=0[xX]([0-9A-Fa-f]+)").find(line)?.groupValues?.get(1).orEmpty()
                    currentKey = HlsKey(method, if (uri.isNotEmpty()) resolveUrl(baseUrl, uri) else "", iv)
                }
                line.startsWith("#EXT-X-MAP:") -> {
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1).orEmpty()
                    if (uri.isNotEmpty()) currentMap = resolveUrl(baseUrl, uri)
                }
                line.startsWith("#EXT-X-BYTERANGE:") -> {
                    val raw = line.substringAfter(":").split("@")
                    pendingRangeLength = raw[0].toLongOrNull() ?: -1L
                    pendingRangeOffset = raw.getOrNull(1)?.toLongOrNull() ?: nextByteRangeOffset
                    if (pendingRangeOffset >= 0 && pendingRangeLength > 0) {
                        nextByteRangeOffset = pendingRangeOffset + pendingRangeLength
                    }
                }
                line.startsWith("#EXTINF:") -> {
                    pendingDuration = line.substringAfter(":").substringBefore(",").toDoubleOrNull() ?: 0.0
                }
                !line.startsWith("#") -> {
                    segments.add(
                        HlsSegment(
                            index = idx++,
                            uri = resolveUrl(baseUrl, line),
                            durationSec = pendingDuration,
                            byteRangeOffset = pendingRangeOffset,
                            byteRangeLength = pendingRangeLength,
                            key = currentKey,
                            initSegmentUri = currentMap
                        )
                    )
                    pendingRangeOffset = -1L
                    pendingRangeLength = -1L
                    pendingDuration = 0.0
                }
            }
        }
        return HlsPlaylist(isMaster = false, segments = segments)
    }

    private fun resolveUrl(baseUrl: String, ref: String): String =
        runCatching { URI(baseUrl).resolve(ref).toString() }.getOrDefault(ref)
}
