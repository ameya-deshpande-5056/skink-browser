package org.skink.browser.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DiagnosticsStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun saveReport_writesContentAndListsFiles() {
        val dir = tempFolder.newFolder("diag")
        val saved = DiagnosticsStore.saveReport(dir, "crash", "sample crash body")
        assertTrue(saved.exists())
        assertTrue(saved.name.startsWith("crash_"))
        assertEquals("sample crash body", saved.readText())
        assertEquals(listOf(saved.name), DiagnosticsStore.listReportsIn(dir).map { it.name })
    }

    @Test
    fun pruneOldFiles_keepsOnlyMaxRecent() {
        val dir = tempFolder.newFolder("prune")
        repeat(25) { idx ->
            val file = DiagnosticsStore.saveReport(dir, "log", "entry $idx")
            file.setLastModified(1_000L + idx * 1_000L)
        }
        val remaining = DiagnosticsStore.listReportsIn(dir)
        assertEquals(20, remaining.size)
        assertTrue(remaining.first().readText().contains("entry 24"))
    }

    @Test
    fun components_includeCoreEngines() {
        val names = DiagnosticsStore.components.map { it.name }
        assertTrue("GeckoView" in names)
        assertTrue("libtorrent4j" in names)
        assertTrue("FFmpeg (ffmpeg-ssl)" in names)
    }
}
