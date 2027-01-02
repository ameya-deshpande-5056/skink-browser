package org.skink.browser.downloads

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors

class HlsInitSegmentTest {

    private val playlist = """
        #EXTM3U
        #EXT-X-VERSION:7
        #EXT-X-MAP:URI="init.mp4"
        #EXTINF:4.0,
        seg0.m4s
        #EXTINF:4.0,
        seg1.m4s
        #EXT-X-ENDLIST
    """.trimIndent()

    @Test
    fun hlsDownloader_writesInitSegmentBeforeMediaSegments() = runBlocking {
        val bodies = mapOf(
            "/index.m3u8" to playlist.toByteArray(),
            "/init.mp4" to "INIT".toByteArray(),
            "/seg0.m4s" to "SEG0".toByteArray(),
            "/seg1.m4s" to "SEG1".toByteArray()
        )
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newFixedThreadPool(4)
        server.createContext("/") { exchange: HttpExchange ->
            val body = bodies[exchange.requestURI.path]
            if (body == null) {
                exchange.sendResponseHeaders(404, -1)
            } else {
                exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
            exchange.close()
        }
        server.start()

        val dir = Files.createTempDirectory("skink_hls_init").toFile()
        try {
            val target = File(dir, "out.ts")
            val result = HlsDownloader(OkHttpClient()).download(
                playlistUrl = "http://127.0.0.1:${server.address.port}/index.m3u8",
                targetFile = target,
                stagingDir = File(dir, "staging")
            ) { _, _, _ -> }
            assertTrue("HLS download failed: ${result.exceptionOrNull()}", result.isSuccess)
            assertEquals("INITSEG0SEG1", target.readText())
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }
}
