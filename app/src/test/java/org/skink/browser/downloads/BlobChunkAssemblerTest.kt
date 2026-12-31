package org.skink.browser.downloads

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Base64

class BlobChunkAssemblerTest {

    private fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    @Test
    fun assemblesChunksAndResolvesFileName() {
        val dir = Files.createTempDirectory("skink-blob").toFile()
        try {
            val a = BlobChunkAssembler(dir)
            assertTrue(
                a.start(
                    blobId = "b1",
                    url = "blob:https://example.com/1",
                    fileName = "report",
                    mimeType = "application/pdf",
                    expectedBytes = 12,
                    pageTitle = "Page",
                    isPrivateTab = false
                )
            )
            assertTrue(a.chunk("b1", 0, b64("hello ".toByteArray())))
            assertTrue(a.chunk("b1", 1, b64("world!".toByteArray())))
            val result = a.finish("b1", 2).getOrThrow()
            assertEquals("report.pdf", result.fileName)
            assertEquals("application/pdf", result.mimeType)
            assertEquals("blob:https://example.com/1", result.url)
            assertArrayEquals("hello world!".toByteArray(), result.file.readBytes())
            assertFalse(a.isActive)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun rejectsWrongSizeMissingChunkAndBadBase64() {
        val dir = Files.createTempDirectory("skink-blob2").toFile()
        try {
            val wrongSize = BlobChunkAssembler(dir)
            wrongSize.start("b1", "blob:x", "a.bin", "", 99, "", false)
            assertTrue(wrongSize.chunk("b1", 0, b64("short".toByteArray())))
            assertTrue(wrongSize.finish("b1", 1).isFailure)
            assertFalse(wrongSize.isActive)

            val missing = BlobChunkAssembler(dir)
            missing.start("b2", "blob:y", "a.bin", "", -1, "", false)
            assertTrue(missing.chunk("b2", 0, b64("a".toByteArray())))
            assertTrue(missing.finish("b2", 2).isFailure)

            val bad = BlobChunkAssembler(dir)
            bad.start("b3", "blob:z", "a.bin", "", -1, "", false)
            assertFalse(bad.chunk("b3", 0, "!!!not-base64!!!"))
            assertFalse(bad.finish("b3", 1).isSuccess)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun staleChunkDoesNotCancelNewTransfer() {
        val dir = Files.createTempDirectory("skink-blob3").toFile()
        try {
            val a = BlobChunkAssembler(dir)
            a.start("old", "blob:old", "old.bin", "", -1, "", false)
            a.start("new", "blob:new", "new.bin", "", -1, "", false)
            assertFalse(a.chunk("old", 0, b64("x".toByteArray())))
            a.cancelIfActive("old")
            assertTrue(a.isActive)
            assertTrue(a.chunk("new", 0, b64("ok".toByteArray())))
            val res = a.finish("new", 1).getOrThrow()
            assertEquals("ok", res.file.readText())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun failDeletesStagingFileAndResets() {
        val dir = Files.createTempDirectory("skink-blob4").toFile()
        try {
            val a = BlobChunkAssembler(dir)
            a.start("b1", "blob:x", "a.bin", "", -1, "", false)
            assertTrue(a.chunk("b1", 0, b64("data".toByteArray())))
            val res = a.fail("b1", "fetch failed")
            assertTrue(res!!.isFailure)
            assertFalse(a.isActive)
            assertTrue(dir.listFiles().orEmpty().isEmpty())
            assertEquals("download.mp4", BlobChunkAssembler.resolveFileName("", "video/mp4"))
            assertEquals("clip.mp4", BlobChunkAssembler.resolveFileName("clip", "video/mp4"))
            assertEquals("clip.mov", BlobChunkAssembler.resolveFileName("clip.mov", "video/mp4"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun finishFailuresDeleteStagingAndReset() {
        val dir = Files.createTempDirectory("skink-blob5").toFile()
        try {
            // Unknown blob id.
            val a = BlobChunkAssembler(dir)
            a.start("b1", "blob:x", "a.bin", "", -1, "", false)
            assertTrue(a.chunk("b1", 0, b64("data".toByteArray())))
            assertTrue(a.finish("wrong", 1).isFailure)
            assertTrue(a.isActive)

            // Missing chunk (total > received).
            val missingDir = File(dir, "missing").apply { mkdirs() }
            val b = BlobChunkAssembler(missingDir)
            b.start("b2", "blob:y", "a.bin", "", -1, "", false)
            assertTrue(b.chunk("b2", 0, b64("data".toByteArray())))
            val missing = b.finish("b2", 2)
            assertTrue(missing.isFailure)
            assertFalse(b.isActive)
            assertTrue(missingDir.listFiles().orEmpty().none { it.name.endsWith(".part") })

            // Size mismatch.
            val mismatchDir = File(dir, "mismatch").apply { mkdirs() }
            val c = BlobChunkAssembler(mismatchDir)
            c.start("b3", "blob:z", "a.bin", "application/octet-stream", 10, "", false)
            assertTrue(c.chunk("b3", 0, b64("short".toByteArray())))
            val mismatch = c.finish("b3", 1)
            assertTrue(mismatch.isFailure)
            assertFalse(c.isActive)
            assertTrue(mismatchDir.listFiles().orEmpty().none { it.name.endsWith(".part") })

            // No active transfer.
            val d = BlobChunkAssembler(dir)
            assertTrue(d.finish("none", 0).isFailure)
        } finally {
            dir.deleteRecursively()
        }
    }
}
