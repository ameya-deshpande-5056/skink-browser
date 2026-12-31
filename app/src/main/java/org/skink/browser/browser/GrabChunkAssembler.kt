package org.skink.browser.browser

/**
 * Reassembles chunked rendered-page messages sent by the capture extension
 * over native messaging. Chunks may arrive out of order; the result is checked
 * against the expected UTF-16 length reported in the start message.
 */
class GrabChunkAssembler {
    private var active = false
    private var expectedLength = -1
    private var url = ""
    private var title = ""
    private var assets: List<String> = emptyList()
    private val chunks = mutableMapOf<Int, String>()

    val isActive: Boolean get() = active

    fun start(url: String, title: String, expectedLength: Int, assets: List<String>) {
        this.active = true
        this.url = url
        this.title = title
        this.expectedLength = expectedLength
        this.assets = assets
        chunks.clear()
    }

    fun chunk(seq: Int, text: String): Boolean {
        if (!active || seq < 0) return false
        chunks[seq] = text
        return true
    }

    fun finish(total: Int): Result<RenderedPageSnapshot> {
        if (!active) return Result.failure(IllegalStateException("No page capture in progress"))
        if (total < 0) {
            reset()
            return Result.failure(IllegalStateException("Missing chunk count"))
        }
        val builder = StringBuilder()
        var missing = false
        for (i in 0 until total) {
            val part = chunks[i]
            if (part == null) {
                missing = true
                break
            }
            builder.append(part)
        }
        val html = builder.toString()
        val urlValue = url
        val titleValue = title
        val assetsValue = assets
        val expected = expectedLength
        reset()
        if (missing) {
            return Result.failure(IllegalStateException("Incomplete page capture"))
        }
        if (expected >= 0 && html.length != expected) {
            return Result.failure(IllegalStateException("Page capture size mismatch"))
        }
        return Result.success(RenderedPageSnapshot(urlValue, titleValue, html, assetsValue))
    }

    fun fail(message: String): Result<RenderedPageSnapshot> {
        reset()
        return Result.failure(IllegalStateException(message))
    }

    fun reset() {
        active = false
        expectedLength = -1
        url = ""
        title = ""
        assets = emptyList()
        chunks.clear()
    }
}
