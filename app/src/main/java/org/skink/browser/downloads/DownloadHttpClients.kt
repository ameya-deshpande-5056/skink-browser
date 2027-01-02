package org.skink.browser.downloads

import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Builds the HTTP client used by downloads and other in-app page fetches.
 * It applies the shared network policy: HTTP/SOCKS proxy, JSON DoH resolving,
 * SSRF blocking of private/loopback addresses, redirect hop limit and optional
 * cross-origin header stripping.
 */
object DownloadHttpClients {

    class RedirectTag(
        val originalUrl: String,
        val maxRedirects: Int,
        val hops: AtomicInteger = AtomicInteger(0)
    )

    fun build(
        proxyUrl: String = "",
        dohUrl: String = "",
        allowPrivateNetworkRedirects: Boolean = false,
        insecureSkipSslVerification: Boolean = false,
        connectTimeoutSeconds: Long = 15,
        readTimeoutSeconds: Long = 60,
        perHostConnectionLimit: Int = 16
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(connectTimeoutSeconds.coerceAtLeast(1), TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds.coerceAtLeast(1), TimeUnit.SECONDS)
            .followRedirects(true)
            .dispatcher(Dispatcher().apply {
                maxRequestsPerHost = perHostConnectionLimit.coerceIn(1, 128)
            })
            .addInterceptor(privateAddressGuard(allowPrivateNetworkRedirects))
            .addNetworkInterceptor(redirectInterceptor())
            .addNetworkInterceptor(privateAddressGuard(allowPrivateNetworkRedirects))
        DownloadEngine.parseProxy(proxyUrl)?.let { builder.proxy(it) }
        val baseDns: Dns = if (dohUrl.isNotBlank()) DohResolver.create(dohUrl) else Dns.SYSTEM
        builder.dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val addrs = baseDns.lookup(hostname)
                if (allowPrivateNetworkRedirects) return addrs
                val safe = addrs.filterNot { NetworkSecurity.isPrivateOrLoopbackAddress(it) }
                if (safe.isEmpty()) error("Blocked private/loopback address for $hostname")
                return safe
            }
        })
        if (insecureSkipSslVerification) {
            val trustAll = object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
            val sslContext = SSLContext.getInstance("TLS").apply {
                init(null, arrayOf<TrustManager>(trustAll), null)
            }
            builder.sslSocketFactory(sslContext.socketFactory, trustAll)
            builder.hostnameVerifier { _, _ -> true }
        }
        return builder.build()
    }

    /** Releases the dispatcher threads and pooled connections of a one-off client. */
    fun shutdown(client: OkHttpClient) {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }

    /**
     * OkHttp skips the Dns lookup for literal IP hosts, so the DNS filter alone does not
     * block URLs such as http://127.0.0.1. Check literal hosts here before any connection.
     */
    private fun privateAddressGuard(allowPrivate: Boolean): Interceptor = Interceptor { chain ->
        val request = chain.request()
        if (!allowPrivate) {
            val host = request.url.host
            val literal = parseIpLiteral(host)
            if (literal != null && NetworkSecurity.isPrivateOrLoopbackAddress(literal)) {
                throw java.io.IOException("Blocked private/loopback address for $host")
            }
        }
        chain.proceed(request)
    }

    private fun parseIpLiteral(host: String): InetAddress? {
        val trimmed = host.removePrefix("[").removeSuffix("]")
        val isIpv4 = trimmed.matches(Regex("\\d{1,3}(\\.\\d{1,3}){3}"))
        val isIpv6 = trimmed.contains(':') && trimmed.matches(Regex("[0-9a-fA-F:.%]+"))
        if (!isIpv4 && !isIpv6) return null
        return runCatching { InetAddress.getByName(trimmed) }.getOrNull()
    }

    private fun redirectInterceptor(): Interceptor = Interceptor { chain ->
        val request = chain.request()
        val tag = request.tag(RedirectTag::class.java)
            ?: return@Interceptor chain.proceed(request)
        val hops = tag.hops.incrementAndGet()
        if (hops > tag.maxRedirects + 1) {
            throw java.io.IOException("Too many redirects (max ${tag.maxRedirects})")
        }
        var outgoing = request
        if (!NetworkSecurity.isSameOrigin(tag.originalUrl, request.url.toString())) {
            val b = request.newBuilder()
            b.removeHeader("Authorization")
            b.removeHeader("Cookie")
            b.removeHeader("Proxy-Authorization")
            outgoing = b.build()
        }
        chain.proceed(outgoing)
    }
}
