package org.skink.browser.downloads

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.UnknownHostException

/**
 * DNS-over-HTTPS resolver for downloads using the JSON DNS API
 * (?name=...&type=A) supported by Cloudflare, Google and Quad9 DoH endpoints.
 */
class DohResolver(
    private val dohUrl: String,
    private val bootstrap: OkHttpClient
) : Dns {
    private val json = Json { ignoreUnknownKeys = true }

    override fun lookup(hostname: String): List<InetAddress> {
        if (hostname.isEmpty()) throw UnknownHostException("Empty hostname")
        val base = dohUrl.toHttpUrlOrNull() ?: return Dns.SYSTEM.lookup(hostname)
        val url = base.newBuilder()
            .addQueryParameter("name", hostname)
            .addQueryParameter("type", "A")
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/dns-json")
            .build()
        val body = runCatching {
            bootstrap.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body.string()
            }
        }.getOrNull() ?: throw UnknownHostException("DoH lookup failed for $hostname")
        val addresses = parseDnsJson(body)
        if (addresses.isEmpty()) throw UnknownHostException("DoH returned no addresses for $hostname")
        return addresses
    }

    companion object {
        fun create(dohUrl: String, bootstrap: OkHttpClient = OkHttpClient()): Dns = DohResolver(dohUrl, bootstrap)

        fun parseDnsJson(body: String): List<InetAddress> {
            return runCatching {
                val root = Json.parseToJsonElement(body).jsonObject
                val answers = root["Answer"]?.jsonArray ?: return emptyList()
                answers.mapNotNull { el ->
                    val obj = el.jsonObject
                    val type = obj["type"]?.jsonPrimitive?.content?.toIntOrNull()
                    if (type == 1 || type == 28) {
                        obj["data"]?.jsonPrimitive?.content?.let { raw ->
                            runCatching { InetAddress.getByName(raw) }.getOrNull()
                        }
                    } else null
                }
            }.getOrDefault(emptyList())
        }
    }
}
