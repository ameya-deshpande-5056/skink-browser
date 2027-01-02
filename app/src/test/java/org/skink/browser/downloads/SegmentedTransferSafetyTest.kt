package org.skink.browser.downloads

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowStatFs
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.Executors

/**
 * A server that reports Range support in the probe but answers real ranged requests
 * with HTTP 200 must not corrupt the file. The engine restarts as one connection.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SegmentedTransferSafetyTest {

    @Test
    fun rangeIgnoredServer_restartsAsSingleConnectionAndWritesCorrectBytes() {
        val payload = ByteArray(96 * 1024) { index -> ((index % 200) + 20).toByte() }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newFixedThreadPool(4)
        server.createContext("/file.bin") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            when {
                exchange.requestMethod.equals("HEAD", true) -> {
                    exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                    exchange.responseHeaders.add("Content-Length", payload.size.toString())
                    exchange.responseHeaders.add("Accept-Ranges", "bytes")
                    exchange.sendResponseHeaders(200, -1)
                    exchange.close()
                }
                range == "bytes=0-0" -> {
                    exchange.responseHeaders.add("Content-Type", "application/octet-stream")
                    exchange.responseHeaders.add("Content-Range", "bytes 0-0/${payload.size}")
                    exchange.sendResponseHeaders(206, 1)
                    exchange.responseBody.use { it.write(payload, 0, 1) }
                }
                else -> {
                    // Ignore Range: always answer 200 with the whole body.
                    respondFull(exchange, payload)
                }
            }
        }
        server.start()

        val dir = Files.createTempDirectory("skink_range_test").toFile()
        ShadowStatFs.registerStats(dir, 1_000_000, 900_000, 900_000)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val engine = DownloadEngine(dir, scope)
            val id = engine.enqueue(
                DownloadRequest(
                    url = "http://127.0.0.1:${server.address.port}/file.bin",
                    segments = 8,
                    allowPrivateNetworkRedirects = true,
                    maxRetries = 0
                )
            )
            val record = awaitTerminal(engine, id)
            assertEquals(record.errorMessage, DownloadStatus.COMPLETED, record.status)
            val saved = File(record.targetPath)
            assertEquals(payload.size.toLong(), saved.length())
            assertArrayEquals(payload, saved.readBytes())
        } finally {
            scope.cancel()
            server.stop(0)
            ShadowStatFs.reset()
            dir.deleteRecursively()
        }
    }

    private fun respondFull(exchange: HttpExchange, payload: ByteArray) {
        exchange.responseHeaders.add("Content-Type", "application/octet-stream")
        exchange.responseHeaders.add("Content-Length", payload.size.toString())
        exchange.sendResponseHeaders(200, payload.size.toLong())
        exchange.responseBody.use { it.write(payload) }
    }

    private fun awaitTerminal(engine: DownloadEngine, id: String, timeoutMs: Long = 20_000): DownloadRecord {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val record = engine.records.value.firstOrNull { it.id == id }
            if (record != null && record.status.isTerminal) return record
            Thread.sleep(25)
        }
        error("Timed out waiting for download: ${engine.records.value.map { it.id to it.status }}")
    }
}
