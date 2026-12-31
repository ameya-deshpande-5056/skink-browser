package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BlobEndReplyTest {

    private fun makeBlob(): BlobDownload {
        val f = File.createTempFile("blob", ".bin")
        f.writeText("x")
        return BlobDownload(
            url = "blob:x",
            fileName = "a.bin",
            mimeType = "application/octet-stream",
            pageTitle = "",
            isPrivateTab = false,
            file = f
        )
    }

    @Test
    fun successCase() {
        val blob = makeBlob()
        val reply = BlobEndReply.from(Result.success(blob))
        assertTrue(reply.ok)
        assertEquals(null, reply.error)
    }

    @Test
    fun failureCase() {
        val ex = IllegalStateException("boom")
        val reply = BlobEndReply.from(Result.failure(ex))
        assertFalse(reply.ok)
        assertEquals("boom", reply.error)
    }

    @Test
    fun failureCaseDefaultError() {
        val reply = BlobEndReply.from(Result.failure(Exception()))
        assertFalse(reply.ok)
        assertEquals("Blob download failed", reply.error)
    }

    @Test
    fun exceptionCase() {
        val ex = RuntimeException("kaboom")
        val reply = BlobEndReply.fromException(ex)
        assertFalse(reply.ok)
        assertEquals("kaboom", reply.error)
    }

    @Test
    fun exceptionCaseDefaultError() {
        val reply = BlobEndReply.fromException(RuntimeException())
        assertFalse(reply.ok)
        assertEquals("Blob download failed", reply.error)
    }
}