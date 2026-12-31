package org.skink.browser.downloads

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.util.Locale

/**
 * Browser TLS/header camouflage + SSRF & cross-origin redirect guards.
 */
object BrowserCamouflage {
    enum class Profile { NONE, AUTO, CHROME, FIREFOX }

    fun parseProfile(value: String): Profile = when (value.trim().lowercase(Locale.US)) {
        "none" -> Profile.NONE
        "chrome" -> Profile.CHROME
        "firefox" -> Profile.FIREFOX
        else -> Profile.AUTO
    }

    fun resolveProfile(requested: Profile, userAgent: String): Profile {
        if (requested != Profile.AUTO) return requested
        return if (userAgent.contains("Firefox", ignoreCase = true)) Profile.FIREFOX else Profile.CHROME
    }

    fun defaultUserAgent(profile: Profile): String = when (profile) {
        Profile.FIREFOX -> "Mozilla/5.0 (Android 14; Mobile; rv:162.0) Gecko/162.0 Firefox/162.0"
        else -> "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"
    }

    fun buildOrderedHeaders(headers: Map<String, String>, profile: Profile): List<Pair<String, String>> {
        val filtered = headers.filterKeys { key ->
            !key.startsWith("_qtidm", ignoreCase = true) && !key.equals("Cookie", ignoreCase = true)
        }
        if (profile == Profile.NONE) return filtered.entries.map { it.key to it.value }

        val order = if (profile == Profile.FIREFOX) {
            listOf("User-Agent", "Accept", "Accept-Language", "Accept-Encoding", "Referer", "Origin")
        } else {
            listOf("User-Agent", "Accept", "Referer", "Origin", "Accept-Encoding", "Accept-Language")
        }
        val out = mutableListOf<Pair<String, String>>()
        val remaining = filtered.toMutableMap()
        order.forEach { key ->
            val match = remaining.keys.firstOrNull { it.equals(key, ignoreCase = true) }
            if (match != null) {
                out.add(match to remaining.remove(match)!!)
            }
        }
        remaining.forEach { (k, v) -> out.add(k to v) }
        return out
    }
}

object NetworkSecurity {
    fun isPrivateOrLoopbackAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress || addr.isMulticastAddress
        ) return true
        val bytes = addr.address
        if (addr is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // 100.64.0.0/10 CGNAT or 169.254.0.0/16 metadata
            if (b0 == 100 && b1 in 64..127) return true
            if (b0 == 169 && b1 == 254) return true
        }
        if (addr is Inet6Address && bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            if ((b0 and 0xFE) == 0xFC) return true // fc00::/7 unique local
        }
        return false
    }

    fun isSafeCrossOriginHeader(name: String): Boolean {
        val lower = name.lowercase(Locale.US)
        return lower != "authorization" && lower != "cookie" && lower != "proxy-authorization"
    }

    fun isSameOrigin(originalUrl: String, targetUrl: String): Boolean {
        val orig = runCatching { URI(originalUrl) }.getOrNull() ?: return false
        val dest = runCatching { URI(targetUrl) }.getOrNull() ?: return false
        fun effectivePort(u: URI): Int = if (u.port > 0) u.port else if (u.scheme.equals("https", true)) 443 else 80
        return orig.scheme.equals(dest.scheme, true) &&
            orig.host.equals(dest.host, true) &&
            effectivePort(orig) == effectivePort(dest)
    }

    fun applyCrossOriginHeaderPolicy(headers: MutableMap<String, String>, originalUrl: String, targetUrl: String) {
        val orig = runCatching { URI(originalUrl) }.getOrNull() ?: return
        val dest = runCatching { URI(targetUrl) }.getOrNull() ?: return
        val sameOrigin = orig.scheme.equals(dest.scheme, true) &&
            orig.host.equals(dest.host, true) &&
            orig.port == dest.port
        if (!sameOrigin) {
            val keys = headers.keys.filterNot { isSafeCrossOriginHeader(it) }
            keys.forEach { headers.remove(it) }
        }
    }

    fun toNetscapeCookieLine(c: CookieRecord): String =
        "${c.domain}\t${if (c.hostOnly) "FALSE" else "TRUE"}\t${c.path}\t${if (c.secure) "TRUE" else "FALSE"}\t${c.expirationDate}\t${c.name}\t${c.value}"
}
