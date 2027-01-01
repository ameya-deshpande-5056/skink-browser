package org.skink.browser.downloads

import java.util.Locale

/**
 * Exact parity port of qtIDM's 64-byte magic-byte sniffer & semantic file naming.
 */
object FileNaming {
    const val MAGIC_HEADER_SIZE = 64

    private val meaninglessNames = setOf(
        "videoplayback", "download", "download.bin", "download.php",
        "file", "index", "get", "stream", "media", "blob"
    )
    private val uuidRegex = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$", RegexOption.IGNORE_CASE)
    private val hexHashRegex = Regex("^[0-9a-f]{16,64}$", RegexOption.IGNORE_CASE)
    private val numericRegex = Regex("^\\d{4,}$")
    private val zipPreservedExts = setOf("docx", "xlsx", "pptx", "epub", "apk", "jar", "odt", "ods")
    private val genericExts = setOf("", "bin", "php", "asp", "aspx", "jsp", "cgi", "do", "action")

    fun sniffExtensionFromMagicBytes(bytes: ByteArray): String {
        if (bytes.size < 4) return ""
        fun b(i: Int) = bytes[i].toInt() and 0xFF
        fun ascii(start: Int, len: Int): String =
            if (bytes.size >= start + len) String(bytes, start, len, Charsets.US_ASCII) else ""

        // EBML (MKV / WebM)
        if (b(0) == 0x1A && b(1) == 0x45 && b(2) == 0xDF && b(3) == 0xA3) {
            val headerStr = String(bytes, 0, minOf(bytes.size, 64), Charsets.ISO_8859_1)
            return if (headerStr.contains("webm", ignoreCase = true)) "webm" else "mkv"
        }
        // ISO BMFF (ftyp)
        if (bytes.size >= 12 && ascii(4, 4) == "ftyp") {
            val brand = ascii(8, 4).lowercase(Locale.US)
            return when {
                brand.startsWith("m4a") -> "m4a"
                brand.startsWith("m4v") -> "m4v"
                brand.startsWith("qt") -> "mov"
                else -> "mp4"
            }
        }
        // ZIP / 7z / RAR / PDF / GZIP / XZ / ZSTD / BZIP2
        if (b(0) == 0x50 && b(1) == 0x4B && (b(2) == 0x03 || b(2) == 0x05 || b(2) == 0x07)) return "zip"
        if (bytes.size >= 6 && b(0) == 0x37 && b(1) == 0x7A && b(2) == 0xBC && b(3) == 0xAF && b(4) == 0x27 && b(5) == 0x1C) return "7z"
        if (bytes.size >= 6 && ascii(0, 4) == "Rar!") return "rar"
        if (ascii(0, 4) == "%PDF") return "pdf"
        if (b(0) == 0x1F && b(1) == 0x8B) return "gz"
        if (bytes.size >= 6 && b(0) == 0xFD && b(1) == 0x37 && b(2) == 0x7A && b(3) == 0x58 && b(4) == 0x5A && b(5) == 0x00) return "xz"
        if (b(0) == 0x28 && b(1) == 0xB5 && b(2) == 0x2F && b(3) == 0xFD) return "zst"
        if (ascii(0, 3) == "BZh") return "bz2"
        // Images
        if (b(0) == 0x89 && ascii(1, 3) == "PNG") return "png"
        if (b(0) == 0xFF && b(1) == 0xD8 && b(2) == 0xFF) return "jpg"
        if (ascii(0, 4) == "GIF8") return "gif"
        if (bytes.size >= 12 && ascii(0, 4) == "RIFF" && ascii(8, 4) == "WEBP") return "webp"
        if (bytes.size >= 12 && ascii(0, 4) == "RIFF" && ascii(8, 4) == "AVI ") return "avi"
        if (bytes.size >= 12 && ascii(0, 4) == "RIFF" && ascii(8, 4) == "WAVE") return "wav"
        // Audio / Video / DB
        if (ascii(0, 4) == "fLaC") return "flac"
        if (ascii(0, 4) == "OggS") return "ogg"
        if (ascii(0, 3) == "ID3" || (b(0) == 0xFF && (b(1) and 0xE0) == 0xE0)) return "mp3"
        if (ascii(0, 3) == "FLV") return "flv"
        if (bytes.size >= 16 && ascii(0, 15) == "SQLite format 3") return "sqlite"
        return ""
    }

    fun isMeaninglessFilename(filename: String): Boolean {
        val base = filename.substringBeforeLast('.').lowercase(Locale.US).trim()
        return base.isEmpty() ||
            base in meaninglessNames ||
            filename.lowercase(Locale.US) in meaninglessNames ||
            uuidRegex.matches(base) ||
            hexHashRegex.matches(base) ||
            numericRegex.matches(base)
    }

    fun hasGenericOrMissingExtension(filename: String): Boolean {
        val ext = filename.substringAfterLast('.', "").lowercase(Locale.US)
        return ext in genericExts
    }

    /**
     * Extracts a server-provided file name from a Content-Disposition header.
     * Returns an empty string when the header has no usable filename.
     */
    fun contentDispositionFilename(header: String): String {
        if (header.isBlank()) return ""
        val extended = Regex("""filename\*\s*=\s*(?:UTF-8''|utf-8'')?([^;]+)""", RegexOption.IGNORE_CASE)
            .find(header)?.groupValues?.getOrNull(1)?.trim()?.trim('"')?.trim()
        val plain = Regex("""filename\s*=\s*"?([^";]+)"?""", RegexOption.IGNORE_CASE)
            .find(header)?.groupValues?.getOrNull(1)?.trim()
        val raw = extended?.takeIf { it.isNotBlank() } ?: plain?.takeIf { it.isNotBlank() } ?: return ""
        return DownloadCategories.safeSuggestedFilename(raw)
    }

    fun resolveSemanticFilename(
        currentFilename: String,
        pageTitle: String,
        magicHeader: ByteArray,
        contentDispositionName: String = "",
        mimeType: String = ""
    ): String {
        val candidate = contentDispositionName.takeIf { it.isNotBlank() } ?: currentFilename
        val currentExt = candidate.substringAfterLast('.', "").lowercase(Locale.US)
        val sniffedExt = sniffExtensionFromMagicBytes(magicHeader)
        val mimeExt = DownloadCategories.extensionFromMime(mimeType)

        val finalExt = when {
            sniffedExt == "zip" && currentExt in zipPreservedExts -> currentExt
            sniffedExt.isNotEmpty() -> sniffedExt
            !hasGenericOrMissingExtension(candidate) -> currentExt
            mimeExt.isNotEmpty() -> mimeExt
            else -> currentExt.ifEmpty { "bin" }
        }

        val baseName = if (isMeaninglessFilename(candidate) && pageTitle.isNotBlank()) {
            DownloadCategories.safeSuggestedFilename(pageTitle).substringBeforeLast('.')
        } else {
            DownloadCategories.safeSuggestedFilename(candidate).substringBeforeLast('.')
        }.ifEmpty { "download" }

        return "$baseName.$finalExt"
    }
}
