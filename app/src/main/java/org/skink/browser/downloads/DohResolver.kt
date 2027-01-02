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
    override fun lookup(hostname: String): List<InetAddress> {
        if (hostname.isEmpty()) throw UnknownHostException("Empty hostname")
        val base = dohUrl.toHttpUrlOrNull()
            ?: throw UnknownHostException("Invalid DoH endpoint")
        val addresses = listOf("A", "AAAA").flatMap { type ->
            val url = base.newBuilder()
                .addQueryParameter("name", hostname)
                .addQueryParameter("type", type)
                .build()
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .build()
            runCatching {
                bootstrap.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) emptyList()
                    else parseDnsJson(resp.body.string())
                }
            }.getOrDefault(emptyList())
        }.distinctBy { it.hostAddress }
        if (addresses.isEmpty()) {
            throw UnknownHostException("DoH lookup failed for $hostname")
        }
        return addresses
    }

    companion object {
        /** Shared bootstrap client so repeated DoH resolvers do not create a client each time. */
        private val sharedBootstrap: OkHttpClient by lazy { OkHttpClient() }

        fun create(dohUrl: String, bootstrap: OkHttpClient = sharedBootstrap): Dns = DohResolver(dohUrl, bootstrap)

        fun parseDnsJson(body: String): List<InetAddress> {
            return runCatching {
                val root = Json.parseToJsonElement(body).jsonObject
                val answers = root["Answer"]?.jsonArray ?: return emptyList()
                answers.mapNotNull { el ->
                    val obj = el.jsonObject
                    val type = obj["type"]?.jsonPrimitive?.content?.toIntOrNull()
                    if (type == 1 || type == 28) {
                        obj["data"]?.jsonPrimitive?.content?.let { raw ->
                            parseAddressLiteral(raw, type)
                        }
                    } else null
                }
            }.getOrDefault(emptyList())
        }

        /** Parse only numeric DNS answer literals; getByName(hostname) would perform another DNS lookup. */
        private fun parseAddressLiteral(raw: String, type: Int): InetAddress? {
            return when (type) {
                1 -> {
                    val octets = raw.split('.')
                    if (octets.size != 4) return null
                    val bytes = octets.map { it.toIntOrNull()?.takeIf { value -> value in 0..255 } ?: return null }
                    InetAddress.getByAddress(bytes.map { it.toByte() }.toByteArray())
                }
                28 -> if (raw.contains(':') && raw.matches(Regex("[0-9a-fA-F:.]+"))) {
                    runCatching { InetAddress.getByName(raw).takeIf { it.address.size == 16 } }.getOrNull()
                } else null
                else -> null
            }
        }
    }
}
