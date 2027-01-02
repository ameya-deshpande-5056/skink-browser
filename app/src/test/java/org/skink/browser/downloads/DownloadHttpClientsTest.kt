package org.skink.browser.downloads

import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.DohOption
import org.skink.browser.data.downloadDohUrl
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ServerSocket
import kotlin.concurrent.thread

class DownloadHttpClientsTest {

    @Test
    fun client_blocksLoopbackHostnameByDefault() {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        try {
            val client = DownloadHttpClients.build()
            try {
                val err = runCatching {
                    client.newCall(Request.Builder().url("http://localhost:${server.localPort}/").build())
                        .execute()
                        .close()
                }.exceptionOrNull()
                assertNotNull(err)
                val failure = err ?: error("expected a failure")
                assertTrue(
                    "expected SSRF block message, got: $failure",
                    causeChain(failure).any { it.contains("Blocked private/loopback", ignoreCase = true) }
                )
            } finally {
                DownloadHttpClients.shutdown(client)
            }
        } finally {
            server.close()
        }
    }

    @Test
    fun client_blocksLiteralLoopbackIpByDefault() {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        try {
            val client = DownloadHttpClients.build()
            try {
                val err = runCatching {
                    client.newCall(Request.Builder().url("http://127.0.0.1:${server.localPort}/").build())
                        .execute()
                        .close()
                }.exceptionOrNull()
                assertNotNull(err)
                val failure = err ?: error("expected a failure")
                assertTrue(
                    "expected SSRF block message for literal IP, got: $failure",
                    causeChain(failure).any { it.contains("Blocked private/loopback", ignoreCase = true) }
                )
            } finally {
                DownloadHttpClients.shutdown(client)
            }
        } finally {
            server.close()
        }
    }

    @Test
    fun client_blocksIpv6LiteralLoopbackIpByDefault() {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        try {
            val client = DownloadHttpClients.build()
            try {
                val err = runCatching {
                    client.newCall(Request.Builder().url("http://[::1]:${server.localPort}/").build())
                        .execute()
                        .close()
                }.exceptionOrNull()
                assertNotNull(err)
                val failure = err ?: error("expected a failure")
                assertTrue(
                    "expected SSRF block message for IPv6 literal, got: $failure",
                    causeChain(failure).any { it.contains("Blocked private/loopback", ignoreCase = true) }
                )
            } finally {
                DownloadHttpClients.shutdown(client)
            }
        } finally {
            server.close()
        }
    }

    @Test
    fun client_allowsLoopbackOnlyWhenPolicyOptsIn() {
        val server = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        val worker = thread {
            runCatching {
                server.accept().use { socket ->
                    BufferedReader(InputStreamReader(socket.getInputStream())).readLine()
                    socket.getOutputStream().write(
                        "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\nok".toByteArray()
                    )
                    socket.getOutputStream().flush()
                }
            }
        }
        try {
            val client = DownloadHttpClients.build(allowPrivateNetworkRedirects = true)
            try {
                client.newCall(Request.Builder().url("http://127.0.0.1:${server.localPort}/").build())
                    .execute()
                    .use { resp ->
                        assertEquals(200, resp.code)
                        assertEquals("ok", resp.body.string())
                    }
            } finally {
                DownloadHttpClients.shutdown(client)
            }
        } finally {
            server.close()
            worker.join(2000)
        }
    }

    @Test
    fun client_appliesHttpAndSocksProxy() {
        val httpClient = DownloadHttpClients.build(proxyUrl = "http://proxy.example:3128")
        try {
            val proxy = httpClient.proxy
            assertNotNull(proxy)
            assertEquals(Proxy.Type.HTTP, proxy!!.type())
            assertEquals("proxy.example", (proxy.address() as InetSocketAddress).hostString)
            assertEquals(3128, (proxy.address() as InetSocketAddress).port)
        } finally {
            DownloadHttpClients.shutdown(httpClient)
        }
        val socksClient = DownloadHttpClients.build(proxyUrl = "socks5://127.0.0.1:9050")
        try {
            assertEquals(Proxy.Type.SOCKS, socksClient.proxy!!.type())
        } finally {
            DownloadHttpClients.shutdown(socksClient)
        }
    }

    @Test
    fun client_rejectsInvalidDohEndpoint() {
        val client = DownloadHttpClients.build(dohUrl = "not a url")
        try {
            val err = runCatching {
                client.newCall(Request.Builder().url("http://example.invalid/").build()).execute().close()
            }.exceptionOrNull()
            assertNotNull(err)
            val failure = err ?: error("expected a failure")
            assertTrue(
                "expected invalid DoH error, got: $failure",
                causeChain(failure).any { it.contains("Invalid DoH endpoint", ignoreCase = true) }
            )
        } finally {
            DownloadHttpClients.shutdown(client)
        }
    }

    @Test
    fun browserSettings_mapsDohOptionToResolverUrl() {
        assertEquals("", BrowserSettings().downloadDohUrl())
        assertEquals(
            "https://mozilla.cloudflare-dns.com/dns-query",
            BrowserSettings(dohOption = DohOption.CLOUDFLARE).downloadDohUrl()
        )
        assertEquals(
            "https://dns.quad9.net/dns-query",
            BrowserSettings(dohOption = DohOption.QUAD9).downloadDohUrl()
        )
        assertEquals(
            "https://doh.example/dns-query",
            BrowserSettings(dohOption = DohOption.CUSTOM, dohCustomUrl = "https://doh.example/dns-query").downloadDohUrl()
        )
        assertEquals(
            "",
            BrowserSettings(dohOption = DohOption.CUSTOM, dohCustomUrl = "http://doh.example/dns-query").downloadDohUrl()
        )
    }

    private fun causeChain(error: Throwable): List<String> {
        val messages = mutableListOf<String>()
        var current: Throwable? = error
        while (current != null) {
            current.message?.let { messages.add(it) }
            current = current.cause
        }
        return messages
    }
}
