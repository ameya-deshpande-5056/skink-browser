package org.skink.browser.browser

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Origin-keyed (`scheme://host[:port]`) favicon cache.
 *
 * - Normal mode: in-memory [LruCache] (128 entries, <= 64x64 px) backed by PNG files
 *   under `cacheDir/favicons/<sha256(origin)>.png`.
 * - Private mode: strictly separate in-memory map cleared when the last private tab
 *   closes. Never reads from or writes to the disk cache.
 */
object FaviconCache {
    const val MAX_ENTRIES = 128
    const val MAX_ICON_BYTES = 256 * 1024
    private const val MAX_DIMENSION_PX = 64

    private val normalCache = object : LruCache<String, Bitmap>(MAX_ENTRIES) {
        override fun sizeOf(key: String, value: Bitmap): Int = 1
    }
    private val privateCache = ConcurrentHashMap<String, Bitmap>()
    private val failedOrigins = ConcurrentHashMap.newKeySet<String>()
    private val inFlightOrigins = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var diskDir: File? = null

    @Volatile
    var onLazyFetchRequested: ((url: String) -> Unit)? = null

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun init(cacheDir: File) {
        diskDir = cacheDir.apply { mkdirs() }
    }

    /** Returns normalized `scheme://host[:port]` for http/https URLs, or null for all other schemes. */
    fun normalizeOrigin(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase()?.takeIf { it.isNotBlank() } ?: return null
        val port = uri.port
        val includePort = port > 0 && !((scheme == "http" && port == 80) || (scheme == "https" && port == 443))
        return if (includePort) "$scheme://$host:$port" else "$scheme://$host"
    }

    /** Resolves safe HTTP/HTTPS candidate icon URLs: declared page icons first, then `<origin>/favicon.ico`. */
    fun resolveCandidates(pageUrl: String, declaredIconHrefs: List<String> = emptyList()): List<String> {
        val origin = normalizeOrigin(pageUrl) ?: return emptyList()
        val result = LinkedHashSet<String>()
        declaredIconHrefs.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
                result.add(trimmed)
            }
        }
        result.add("$origin/favicon.ico")
        return result.toList()
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Looks up a favicon by page URL (checking memory first; normal mode may also check disk). */
    fun get(url: String, isPrivate: Boolean): Bitmap? {
        val origin = normalizeOrigin(url) ?: return null
        if (isPrivate) {
            return privateCache[origin]?.takeIf { !it.isRecycled }
        }
        return normalCache.get(origin)?.takeIf { !it.isRecycled }
    }

    /** Loads a normal-mode cached icon from disk into memory if present. Never called for private mode. */
    fun loadFromDisk(origin: String): Bitmap? {
        val dir = diskDir ?: return null
        val file = File(dir, "${sha256Hex(origin)}.png")
        if (!file.exists() || file.length() <= 0L || file.length() > MAX_ICON_BYTES) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        val bmp = decodeSafely(bytes) ?: return null
        normalCache.put(origin, bmp)
        bumpVersion()
        return bmp
    }

    fun shouldFetch(origin: String, isPrivate: Boolean, hasDeclaredIcons: Boolean = false): Boolean {
        val memHit = if (isPrivate) privateCache[origin] else normalCache.get(origin)
        if (memHit != null && !memHit.isRecycled) return false
        if (!hasDeclaredIcons && failedOrigins.contains(origin)) return false
        return inFlightOrigins.add(origin)
    }

    fun markFailed(origin: String) {
        inFlightOrigins.remove(origin)
        failedOrigins.add(origin)
    }

    fun put(origin: String, bitmap: Bitmap, isPrivate: Boolean) {
        val scaled = scaleDownIfNeeded(bitmap)
        if (isPrivate) {
            privateCache[origin] = scaled
        } else {
            normalCache.put(origin, scaled)
            saveToDisk(origin, scaled)
        }
        failedOrigins.remove(origin)
        inFlightOrigins.remove(origin)
        bumpVersion()
    }

    /** Safely decodes icon bytes with strict size limit, bounds check, and <= 64px downsampling. */
    fun decodeSafely(bytes: ByteArray): Bitmap? {
        if (bytes.isEmpty() || bytes.size > MAX_ICON_BYTES) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return@runCatching null
            var sampleSize = 1
            while (maxOf(w / sampleSize, h / sampleSize) > MAX_DIMENSION_PX * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@runCatching null
            scaleDownIfNeeded(decoded)
        }.getOrNull()
    }

    fun clearPrivate() {
        if (privateCache.isNotEmpty()) {
            privateCache.clear()
            bumpVersion()
        }
    }

    fun snapshot(): Map<String, Bitmap> {
        val out = LinkedHashMap<String, Bitmap>()
        synchronized(normalCache) {
            normalCache.snapshot().forEach { (k, v) ->
                if (!v.isRecycled) out[k] = v
            }
        }
        privateCache.forEach { (k, v) ->
            if (!v.isRecycled) out[k] = v
        }
        return out
    }

    private fun saveToDisk(origin: String, bitmap: Bitmap) {
        val dir = diskDir ?: return
        runCatching {
            dir.mkdirs()
            val outFile = File(dir, "${sha256Hex(origin)}.png")
            outFile.outputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= MAX_DIMENSION_PX) return bitmap
        val ratio = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun bumpVersion() {
        _version.value = _version.value + 1
    }
}
