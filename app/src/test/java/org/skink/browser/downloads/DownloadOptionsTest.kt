package org.skink.browser.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Proxy
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Collections

class DownloadOptionsTest {

    @Test
    fun retryPolicy_backoffAndRetryAfter() {
        assertTrue(RetryPolicy.isRetriable(IOException("connection reset")))
        assertTrue(RetryPolicy.isRetriable(RuntimeException("HTTP 503")))
        assertFalse(RetryPolicy.isRetriable(RuntimeException("HTTP 404")))
        assertEquals(1000L, RetryPolicy.retryDelayMs(1, 1000L, "HTTP 503"))
        assertEquals(4000L, RetryPolicy.retryDelayMs(3, 1000L, "HTTP 503"))
        assertEquals(5000L, RetryPolicy.retryDelayMs(2, 1000L, "HTTP 429 retry-after-ms=5000"))
        assertEquals(120_000L, RetryPolicy.retryAfterMillis("120"))
        assertEquals(0L, RetryPolicy.retryAfterMillis("not-a-date"))
        assertTrue(RetryPolicy.retryDelayMs(20, 1000L, null) <= RetryPolicy.MAX_DELAY_MS)
    }

    @Test
    fun proxyUrl_parsesHttpSocksAndRejectsInvalid() {
        val http = DownloadEngine.parseProxy("http://proxy.example:3128")
        assertNotNull(http)
        assertEquals(Proxy.Type.HTTP, http!!.type())
        assertEquals("proxy.example", (http.address() as java.net.InetSocketAddress).hostString)
        assertEquals(3128, (http.address() as java.net.InetSocketAddress).port)

        val socks = DownloadEngine.parseProxy("socks5://127.0.0.1:9050")
        assertEquals(Proxy.Type.SOCKS, socks!!.type())
        assertEquals(9050, (socks.address() as java.net.InetSocketAddress).port)

        val bare = DownloadEngine.parseProxy("proxy.example:8080")
        assertEquals(8080, (bare!!.address() as java.net.InetSocketAddress).port)

        assertNull(DownloadEngine.parseProxy(""))
        assertNull(DownloadEngine.parseProxy("   "))
    }

    @Test
    fun dohResolver_parsesJsonAnswers() {
        val body = """
            {"Status":0,"Answer":[
              {"name":"example.com.","type":1,"TTL":60,"data":"93.184.216.34"},
              {"name":"example.com.","type":28,"TTL":60,"data":"2606:2800:220:1:248:1893:25c8:1946"},
              {"name":"example.com.","type":5,"TTL":60,"data":"other.example."},
              {"name":"example.com.","type":1,"TTL":60,"data":"localhost"},
              {"name":"example.com.","type":1,"TTL":60,"data":"::1"},
              {"name":"example.com.","type":28,"TTL":60,"data":"127.0.0.1"},
              {"name":"example.com.","type":1,"TTL":60,"data":"999.999.999.999"}
            ]}
        """.trimIndent()
        val addrs = DohResolver.parseDnsJson(body)
        assertEquals(2, addrs.size)
        assertTrue(addrs.any { it.hostAddress == "93.184.216.34" })
        assertTrue(addrs.any { it.address.size == 16 })
        assertTrue(DohResolver.parseDnsJson("not json").isEmpty())
        assertTrue(DohResolver.parseDnsJson("{}").isEmpty())
    }

    @Test
    fun dohLookup_queriesBothAddressFamiliesWithoutSystemDnsFallback() {
        ServerSocket(0).use { server ->
            val requestTargets = Collections.synchronizedList(mutableListOf<String>())
            val responder = Thread {
                repeat(2) {
                    server.accept().use { socket ->
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))
                        val firstLine = reader.readLine().orEmpty()
                        while (true) {
                            val headerLine = reader.readLine() ?: break
                            if (headerLine.isEmpty()) break
                        }
                        val target = firstLine.split(' ').getOrNull(1).orEmpty()
                        requestTargets += target
                        val type = URLDecoder.decode(target.substringAfter("type="), StandardCharsets.UTF_8)
                        val body = if (type == "AAAA") {
                            "{\"Answer\":[{\"type\":28,\"data\":\"2001:4860:4860::8888\"}]}"
                        } else {
                            "{\"Answer\":[{\"type\":1,\"data\":\"8.8.8.8\"}]}"
                        }
                        val bytes = body.toByteArray(StandardCharsets.UTF_8)
                        socket.getOutputStream().apply {
                            write("HTTP/1.1 200 OK\r\nContent-Type: application/dns-json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray(StandardCharsets.US_ASCII))
                            write(bytes)
                            flush()
                        }
                    }
                }
            }
            responder.start()
            val resolver = DohResolver("http://127.0.0.1:${server.localPort}/dns-query", okhttp3.OkHttpClient())
            val result = resolver.lookup("example.test")
            responder.join(2_000)
            assertEquals(2, result.size)
            assertTrue(requestTargets.any { it.endsWith("type=A") })
            assertTrue(requestTargets.any { it.contains("type=AAAA") })
        }
    }

    @Test
    fun dohLookup_rejectsInvalidEndpointInsteadOfUsingSystemDns() {
        val resolver = DohResolver("not a URL", okhttp3.OkHttpClient())
        try {
            resolver.lookup("example.test")
            throw AssertionError("Expected invalid DoH endpoint to fail")
        } catch (expected: java.net.UnknownHostException) {
            assertEquals("Invalid DoH endpoint", expected.message)
        }
    }

    @Test
    fun sameOriginCheck_handlesSchemesHostsAndDefaultPorts() {
        assertTrue(NetworkSecurity.isSameOrigin("https://example.com/a", "https://example.com:443/b"))
        assertFalse(NetworkSecurity.isSameOrigin("https://example.com/a", "http://example.com/b"))
        assertFalse(NetworkSecurity.isSameOrigin("https://example.com/a", "https://cdn.example.com/b"))
        assertFalse(NetworkSecurity.isSameOrigin("https://example.com/a", "https://example.com:8443/b"))
    }

    @Test
    fun planner_honorsDynamicSegmentationOff() {
        val planner = SegmentPlanner(totalSize = 10L * 1024 * 1024, dynamicSegmentationEnabled = false)
        val first = planner.assign(worker = 1, nowMs = 0L)
        assertNotNull(first)
        // No extra workers can split the single segment when dynamic segmentation is disabled.
        assertNull(planner.assign(worker = 2, nowMs = 0L))
        assertNull(planner.assign(worker = 3, nowMs = 0L))
    }

    @Test
    fun externalSchemes_onlyAllowedListOpen() {
        assertTrue(org.skink.browser.browser.TabManager.isAllowedExternalScheme("mailto"))
        assertTrue(org.skink.browser.browser.TabManager.isAllowedExternalScheme("tel"))
        assertTrue(org.skink.browser.browser.TabManager.isAllowedExternalScheme("intent"))
        assertFalse(org.skink.browser.browser.TabManager.isAllowedExternalScheme("evil-scheme"))
        assertFalse(org.skink.browser.browser.TabManager.isAllowedExternalScheme("file"))
    }
}
