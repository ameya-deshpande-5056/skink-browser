package org.skink.browser.downloads

import java.io.File
import java.io.FileOutputStream
import java.util.Base64
import java.util.UUID

data class BlobDownload(
    val url: String,
    val fileName: String,
    val mimeType: String,
    val pageTitle: String,
    val isPrivateTab: Boolean,
    val file: File
)

/**
 * Collects base64 blob content sent by the capture extension in ordered chunks.
 * Chunks are decoded and written straight to a staging file so large blobs do not
 * stay in memory. Only one blob transfer is active at a time; a new start message
 * aborts and deletes any unfinished transfer.
 */
class BlobChunkAssembler(private val stagingDir: File) {
    private var stream: FileOutputStream? = null
    private var tempFile: File? = null
    private var blobId: String = ""
    private var url: String = ""
    private var fileName: String = ""
    private var mimeType: String = ""
    private var pageTitle: String = ""
    private var isPrivateTab: Boolean = false
    private var expectedBytes: Long = -1L
    private var written: Long = 0L
    private var nextSeq: Int = 0

    val isActive: Boolean get() = stream != null

    @Synchronized
    fun start(
        blobId: String,
        url: String,
        fileName: String,
        mimeType: String,
        expectedBytes: Long,
        pageTitle: String,
        isPrivateTab: Boolean
    ): Boolean {
        if (blobId.isBlank()) return false
        cancel()
        return runCatching {
            stagingDir.mkdirs()
            val file = File(stagingDir, "blob_${UUID.randomUUID()}.part")
            stream = FileOutputStream(file)
            tempFile = file
            this.blobId = blobId
            this.url = url
            this.mimeType = mimeType
            this.fileName = resolveFileName(fileName, mimeType)
            this.pageTitle = pageTitle
            this.isPrivateTab = isPrivateTab
            this.expectedBytes = expectedBytes
            written = 0L
            nextSeq = 0
            true
        }.getOrElse {
            cancel()
            false
        }
    }

    @Synchronized
    fun chunk(blobId: String, seq: Int, base64: String): Boolean {
        val out = stream ?: return false
        if (blobId != this.blobId) return false
        if (seq != nextSeq) return false
        val bytes = runCatching { Base64.getDecoder().decode(base64) }.getOrNull() ?: return false
        if (expectedBytes >= 0 && written + bytes.size > expectedBytes) return false
        return runCatching {
            out.write(bytes)
            written += bytes.size
            nextSeq += 1
            true
        }.getOrDefault(false)
    }

    @Synchronized
    fun finish(blobId: String, total: Int): Result<BlobDownload> {
        val out = stream ?: return Result.failure(IllegalStateException("No blob download in progress"))
        if (blobId != this.blobId) return Result.failure(IllegalStateException("Unknown blob download"))
        return runCatching {
            out.flush()
            out.close()
            stream = null
            check(total >= 0 && total == nextSeq) { "Incomplete blob download" }
            check(expectedBytes < 0 || written == expectedBytes) { "Blob size mismatch" }
            val file = tempFile ?: error("Missing blob staging file")
            val result = BlobDownload(
                url = url,
                fileName = fileName,
                mimeType = mimeType,
                pageTitle = pageTitle,
                isPrivateTab = isPrivateTab,
                file = file
            )
            resetState()
            result
        }.onFailure { cancel() }
    }

    @Synchronized
    fun fail(blobId: String, message: String): Result<BlobDownload>? {
        if (stream == null || blobId != this.blobId) return null
        cancel()
        return Result.failure(IllegalStateException(message.ifBlank { "Blob download failed" }))
    }

    @Synchronized
    fun cancelIfActive(blobId: String) {
        if (blobId.isNotBlank() && blobId == this.blobId) cancel()
    }

    @Synchronized
    fun cancel() {
        try {
            stream?.close()
        } catch (_: Exception) {
            // Closing a failed stream can itself throw.
        }
        stream = null
        tempFile?.delete()
        resetState()
    }

    private fun resetState() {
        tempFile = null
        blobId = ""
        url = ""
        fileName = ""
        mimeType = ""
        pageTitle = ""
        isPrivateTab = false
        expectedBytes = -1L
        written = 0L
        nextSeq = 0
    }

    companion object {
        fun resolveFileName(rawName: String, mimeType: String): String {
            val trimmed = rawName.trim()
            val ext = DownloadCategories.extensionFromMime(mimeType)
            if (trimmed.isEmpty()) return if (ext.isEmpty()) "download.bin" else "download.$ext"
            val safe = DownloadCategories.safeSuggestedFilename(trimmed)
            val hasExt = safe.substringAfterLast('.', "").let { it.isNotEmpty() && it.length < safe.length }
            if (ext.isEmpty() || hasExt) return safe
            return "$safe.$ext"
        }
    }
}
