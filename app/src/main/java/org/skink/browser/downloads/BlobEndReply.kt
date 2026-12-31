package org.skink.browser.downloads

/**
 * Pure, testable description of the reply returned to the content script for a
 * `blobEnd` message. TabManager converts it to the JSONObject sent over GeckoView.
 */
data class BlobEndReply(
    val ok: Boolean,
    val error: String? = null
) {
    companion object {
        fun from(result: Result<BlobDownload>): BlobEndReply {
            return if (result.isSuccess) {
                BlobEndReply(ok = true)
            } else {
                BlobEndReply(ok = false, error = result.exceptionOrNull()?.message ?: "Blob download failed")
            }
        }

        fun fromException(error: Throwable): BlobEndReply {
            return BlobEndReply(ok = false, error = error.message ?: "Blob download failed")
        }
    }
}