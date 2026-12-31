package org.skink.browser.downloads

/**
 * Minimal ISO BMFF `sidx` (Segment Index Box) parser for DASH SegmentBase
 * byte-range representations. Produces media subsegment byte ranges relative
 * to the media file.
 */
object SidxParser {

    fun parse(bytes: ByteArray, mediaUrl: String, indexStartOffset: Long): List<DashSegment> {
        if (bytes.size < 32) return emptyList()
        var pos = 0
        while (pos + 8 <= bytes.size) {
            var boxSize = readUInt32(bytes, pos).toLong()
            val type = String(bytes, pos + 4, 4, Charsets.US_ASCII)
            var header = 8
            if (boxSize == 1L) {
                if (pos + 16 > bytes.size) return emptyList()
                boxSize = readUInt64(bytes, pos + 8)
                header = 16
            } else if (boxSize == 0L) {
                boxSize = (bytes.size - pos).toLong()
            }
            if (boxSize < header || pos + boxSize > bytes.size) {
                // Box may be truncated by the requested range; parse what is present below if it is sidx.
                if (type != "sidx") return emptyList()
                boxSize = (bytes.size - pos).toLong().coerceAtLeast(header.toLong())
            }
            if (type == "sidx") {
                return parseSidxBox(bytes, pos, header, boxSize, mediaUrl, indexStartOffset)
            }
            pos += boxSize.toInt()
        }
        return emptyList()
    }

    private fun parseSidxBox(
        bytes: ByteArray,
        boxStart: Int,
        header: Int,
        boxSize: Long,
        mediaUrl: String,
        indexStartOffset: Long
    ): List<DashSegment> {
        var p = boxStart + header
        if (p + 4 > bytes.size) return emptyList()
        val version = bytes[p].toInt() and 0xFF
        p += 4 // version + flags
        val timescale: Long
        val firstOffset: Long
        if (version == 0) {
            if (p + 12 > bytes.size) return emptyList()
            timescale = readUInt32(bytes, p).toLong()
            p += 8 // timescale + earliest_presentation_time
            firstOffset = readUInt32(bytes, p).toLong()
            p += 4
        } else {
            if (p + 20 > bytes.size) return emptyList()
            timescale = readUInt32(bytes, p).toLong()
            p += 12 // timescale + earliest_presentation_time (64-bit)
            firstOffset = readUInt64(bytes, p)
            p += 8
        }
        if (p + 4 > bytes.size) return emptyList()
        p += 2 // reserved
        val referenceCount = readUInt16(bytes, p)
        p += 2
        if (timescale <= 0) return emptyList()

        val firstByte = indexStartOffset + boxSize + firstOffset
        var cursor = firstByte
        val segments = mutableListOf<DashSegment>()
        var idx = 0
        for (i in 0 until referenceCount) {
            if (p + 12 > bytes.size) break
            val ref = bytes[p].toInt() and 0x80 // reference_type bit
            val size = readUInt32(bytes, p).toLong() and 0x7FFFFFFFL
            val duration = readUInt32(bytes, p + 4).toLong()
            p += 12
            if (ref == 0 && size > 0) {
                segments.add(
                    DashSegment(
                        index = idx++,
                        uri = mediaUrl,
                        durationSec = duration.toDouble() / timescale,
                        byteRangeStart = cursor,
                        byteRangeLength = size
                    )
                )
                cursor += size
            }
        }
        return segments
    }

    private fun readUInt16(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 8) or (b[off + 1].toInt() and 0xFF)

    private fun readUInt32(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun readUInt64(b: ByteArray, off: Int): Long =
        ((readUInt32(b, off).toLong() and 0xFFFFFFFFL) shl 32) or
            (readUInt32(b, off + 4).toLong() and 0xFFFFFFFFL)
}
