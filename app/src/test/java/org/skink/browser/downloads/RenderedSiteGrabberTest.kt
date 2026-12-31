package org.skink.browser.downloads

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files

class RenderedSiteGrabberTest {

    private inline fun withServer(block: (port: Int) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/app") { ex ->
            val body = "<html><body><p>static only</p></body></html>".toByteArray()
            ex.responseHeaders.add("Content-Type", "text/html")
            ex.sendResponseHeaders(200, body.size.toLong())
            ex.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            block(server.address.port)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun grab_usesRenderedHtmlAndPrefetchedAssetsForStartPage() = runBlocking {
        val dir = Files.createTempDirectory("skink-grab").toFile()
        try {
            withServer { port ->
                val start = "http://127.0.0.1:$port/app"
                val rendered = "<!DOCTYPE html><html><body><div id=\"js\">rendered content</div><img src=\"/hero.png\"></body></html>"
                val result = SiteGrabber(outputDir = dir).grab(
                    startUrl = start,
                    options = SiteGrabberOptions(depth = 0, maxPages = 5, saveAssets = true),
                    renderedHtml = rendered,
                    prefetchedAssets = listOf("http://127.0.0.1:$port/hero.png")
                ).getOrThrow()
                assertEquals(1, result.savedPages.size)
                assertTrue(result.savedPages.single().readText().contains("rendered content"))
                assertFalse(result.jsRenderedUnavailable)
                assertTrue(result.discoveredAssets.any { it.endsWith("/hero.png") })
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun grab_usesProviderForLinkedPagesAndCountsRendered() = runBlocking {
        val dir = Files.createTempDirectory("skink-grab3").toFile()
        try {
            withServer { port ->
                val start = "http://127.0.0.1:$port/app"
                val linked = "http://127.0.0.1:$port/next"
                val renderedStart = "<!DOCTYPE html><html><body><a href=\"/next\">Next</a><div id=\"js\">start rendered</div></body></html>"
                val linkedHtml = "<!DOCTYPE html><html><body><div id=\"js\">linked rendered</div></body></html>"
                val asked = mutableListOf<String>()
                val result = SiteGrabber(outputDir = dir).grab(
                    startUrl = start,
                    options = SiteGrabberOptions(depth = 1, maxPages = 5, saveAssets = true, jsRendered = true),
                    renderedHtml = renderedStart,
                    renderedPageProvider = { url ->
                        asked.add(url)
                        if (url == linked) linkedHtml else null
                    }
                ).getOrThrow()
                assertEquals(listOf(linked), asked)
                assertEquals(2, result.savedPages.size)
                assertEquals(2, result.renderedPages)
                assertFalse(result.jsRenderedUnavailable)
                assertTrue(result.savedPages.any { it.readText().contains("linked rendered") })
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun grab_ignoresProviderForNonHtmlLinks() {
        assertTrue(SiteGrabber.looksNonHtml("https://example.com/file.zip"))
        assertTrue(SiteGrabber.looksNonHtml("https://example.com/image.png?size=large"))
        assertFalse(SiteGrabber.looksNonHtml("https://example.com/article"))
        assertFalse(SiteGrabber.looksNonHtml("https://example.com/page.html"))
    }

    @Test
    fun grab_rethrowsCancellationFromLinkedPageProvider() = runBlocking {
        val dir = Files.createTempDirectory("skink-grab4").toFile()
        try {
            withServer { port ->
                val start = "http://127.0.0.1:$port/app"
                val renderedStart = "<!DOCTYPE html><html><body><a href=\"/next\">Next</a></body></html>"
                var cancelled = false
                try {
                    val result = SiteGrabber(outputDir = dir).grab(
                        startUrl = start,
                        options = SiteGrabberOptions(depth = 1, maxPages = 5, jsRendered = true),
                        renderedHtml = renderedStart,
                        renderedPageProvider = { throw CancellationException("canceled") }
                    ).getOrThrow()
                    assertTrue(result.savedPages.isNotEmpty())
                } catch (_: CancellationException) {
                    cancelled = true
                }
                assertTrue(cancelled)
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun grab_flagsJsRenderedUnavailableWithoutRenderedHtml() = runBlocking {
        val dir = Files.createTempDirectory("skink-grab2").toFile()
        try {
            withServer { port ->
                val start = "http://127.0.0.1:$port/app"
                val result = SiteGrabber(outputDir = dir).grab(
                    startUrl = start,
                    options = SiteGrabberOptions(depth = 0, maxPages = 5, jsRendered = true)
                ).getOrThrow()
                assertTrue(result.jsRenderedUnavailable)
                assertTrue(result.savedPages.single().readText().contains("static only"))
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
