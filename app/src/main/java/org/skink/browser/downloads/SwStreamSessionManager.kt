package org.skink.browser.downloads

import java.io.File
import java.io.RandomAccessFile
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * Streams 32 KiB base64 chunks from ServiceWorker ReadableStreams directly to disk
 * via .qtidm-part staging with strict filename sanitization and sequence validation.
 */
class SwStreamSessionManager(private val outputDirectory: File) {

    data class StreamResult(
        val ok: Boolean,
        val error: String = "",
        val finalPath: String = ""
    )

    private data class Session(
        val streamId: String,
        val finalFile: File,
        val partFile: File,
        val expectedSize: Long,
        var bytesWritten: Long = 0L,
        var expectedSequence: Long = 0L,
        val raf: RandomAccessFile
    )

    private val sessions = ConcurrentHashMap<String, Session>()
    private val idRegex = Regex("^[A-Za-z0-9_-]{1,64}$")

    fun activeSessionCount(): Int = sessions.size

    fun handleBegin(streamId: String, rawFilename: String, expectedSize: Long): StreamResult {
        if (!idRegex.matches(streamId)) return StreamResult(false, "invalid-stream-id")
        if (sessions.size >= 8) return StreamResult(false, "too-many-streams")
        outputDirectory.mkdirs()
        val safeName = DownloadCategories.safeSuggestedFilename(rawFilename)
        val finalFile = allocateUniqueFile(outputDirectory, safeName)
        val partFile = File(outputDirectory, "${finalFile.name}.qtidm-part")
        val raf = RandomAccessFile(partFile, "rw")
        sessions[streamId] = Session(streamId, finalFile, partFile, expectedSize, raf = raf)
        return StreamResult(true, finalPath = finalFile.absolutePath)
    }

    fun handleChunk(streamId: String, sequence: Long, base64Data: String): StreamResult {
        val s = sessions[streamId] ?: return StreamResult(false, "unknown-stream")
        synchronized(s) {
            if (sequence != s.expectedSequence) return StreamResult(false, "sequence-mismatch")
            val bytes = runCatching { Base64.getDecoder().decode(base64Data) }
                .getOrElse { return StreamResult(false, "invalid-base64") }
            s.raf.seek(s.bytesWritten)
            s.raf.write(bytes)
            s.bytesWritten += bytes.size
            s.expectedSequence++
            return StreamResult(true)
        }
    }

    fun handleFinish(streamId: String): StreamResult {
        val s = sessions.remove(streamId) ?: return StreamResult(false, "unknown-stream")
        synchronized(s) {
            s.raf.close()
            if (s.expectedSize >= 0 && s.bytesWritten != s.expectedSize) {
                s.partFile.delete()
                return StreamResult(false, "size-mismatch")
            }
            if (!s.partFile.renameTo(s.finalFile)) {
                s.partFile.copyTo(s.finalFile, overwrite = true)
                s.partFile.delete()
            }
            return StreamResult(true, finalPath = s.finalFile.absolutePath)
        }
    }

    fun handleAbort(streamId: String): StreamResult {
        val s = sessions.remove(streamId) ?: return StreamResult(false, "unknown-stream")
        synchronized(s) {
            runCatching { s.raf.close() }
            s.partFile.delete()
            return StreamResult(true)
        }
    }

    fun abortAll() {
        sessions.keys.toList().forEach { handleAbort(it) }
    }

    private fun allocateUniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists() && !File(dir, "$name.qtidm-part").exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var n = 1
        while (candidate.exists() || File(dir, "${candidate.name}.qtidm-part").exists()) {
            candidate = File(dir, "$base ($n)$ext")
            n++
        }
        return candidate
    }
}
