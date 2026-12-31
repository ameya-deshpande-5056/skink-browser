package org.skink.browser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrabChunkAssemblerTest {

    @Test
    fun assemblesOutOfOrderChunksAndChecksLength() {
        val a = GrabChunkAssembler()
        a.start("https://example.com/", "Title", expectedLength = 11, assets = listOf("https://example.com/a.png"))
        assertTrue(a.chunk(1, "world"))
        assertTrue(a.chunk(0, "hello "))
        val snap = a.finish(2).getOrThrow()
        assertEquals("hello world", snap.html)
        assertEquals("https://example.com/", snap.url)
        assertEquals("Title", snap.title)
        assertEquals(listOf("https://example.com/a.png"), snap.assets)
        assertFalse(a.isActive)
    }

    @Test
    fun finishFailsOnMissingChunkOrWrongSize() {
        val missing = GrabChunkAssembler()
        missing.start("https://example.com/", "T", 10, emptyList())
        missing.chunk(0, "only")
        assertTrue(missing.finish(2).isFailure)
        assertFalse(missing.isActive)

        val wrongSize = GrabChunkAssembler()
        wrongSize.start("https://example.com/", "T", 99, emptyList())
        wrongSize.chunk(0, "short")
        assertTrue(wrongSize.finish(1).isFailure)
    }

    @Test
    fun ignoresChunksForInactiveGrabAndResets() {
        val a = GrabChunkAssembler()
        assertFalse(a.chunk(0, "stray"))
        assertTrue(a.finish(1).isFailure)
        a.start("u", "t", 3, emptyList())
        a.reset()
        assertFalse(a.chunk(0, "abc"))
        assertTrue(a.finish(1).isFailure)
    }
}
