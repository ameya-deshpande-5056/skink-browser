package org.skink.browser.downloads

/**
 * Lazy-loaded JNI bridge to LGPL-2.1 FFmpeg libavformat remuxer.
 * Loaded only when an HLS/DASH remux job runs (0 MB idle RAM).
 */
object NativeRemuxer {
    @Volatile
    private var loaded = false

    private fun ensureLoaded() {
        if (!loaded) {
            synchronized(this) {
                if (!loaded) {
                    System.loadLibrary("skink_remux")
                    loaded = true
                }
            }
        }
    }

    @JvmStatic
    external fun remux(videoIn: String, audioIn: String?, outPath: String, faststart: Boolean): Int

    fun remuxSafe(videoIn: String, audioIn: String?, outPath: String, faststart: Boolean): Int {
        ensureLoaded()
        return remux(videoIn, audioIn, outPath, faststart)
    }
}
