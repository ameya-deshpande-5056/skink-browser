package org.skink.browser.browser

import android.graphics.Bitmap
import android.util.LruCache
import kotlin.math.roundToInt

/**
 * Strictly in-memory LRU cache of downscaled tab preview thumbnails.
 * Bitmaps are never serialized or written to disk.
 */
object TabThumbnailCache {
    const val MAX_THUMBNAIL_WIDTH_PX = 420
    private const val MAX_CACHE_BYTES = 12 * 1024 * 1024 // 12 MiB cap

    private val privateIds = mutableSetOf<String>()

    private val cache = object : LruCache<String, Bitmap>(MAX_CACHE_BYTES) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount.coerceAtLeast(1)
    }

    @Synchronized
    fun put(tabId: String, source: Bitmap, isPrivate: Boolean) {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return
        val scaled = downscale(source, MAX_THUMBNAIL_WIDTH_PX, useRgb565 = !isPrivate)
        cache.put(tabId, scaled)
        if (isPrivate) {
            privateIds.add(tabId)
        } else {
            privateIds.remove(tabId)
        }
    }

    @Synchronized
    fun get(tabId: String): Bitmap? {
        val bmp = cache.get(tabId)
        if (bmp != null && bmp.isRecycled) {
            cache.remove(tabId)
            privateIds.remove(tabId)
            return null
        }
        return bmp
    }

    @Synchronized
    fun evict(tabId: String) {
        cache.remove(tabId)
        privateIds.remove(tabId)
    }

    @Synchronized
    fun evictAll(tabIds: Collection<String>) {
        tabIds.forEach {
            cache.remove(it)
            privateIds.remove(it)
        }
    }

    @Synchronized
    fun clearPrivate() {
        privateIds.toList().forEach { id ->
            cache.remove(id)
        }
        privateIds.clear()
    }

    @Synchronized
    fun snapshot(): Map<String, Bitmap> = cache.snapshot().filterValues { !it.isRecycled }

    internal fun downscale(source: Bitmap, maxWidthPx: Int, useRgb565: Boolean): Bitmap {
        val targetWidth = source.width.coerceAtMost(maxWidthPx)
        val scale = targetWidth.toFloat() / source.width.toFloat()
        val targetHeight = (source.height * scale).roundToInt().coerceAtLeast(1)
        val resized = if (targetWidth < source.width) {
            Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
        } else {
            source
        }
        return if (useRgb565 && resized.config != Bitmap.Config.RGB_565) {
            val rgb565 = resized.copy(Bitmap.Config.RGB_565, false)
            if (rgb565 != null) rgb565 else resized
        } else {
            resized
        }
    }
}
