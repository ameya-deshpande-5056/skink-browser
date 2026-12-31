package org.skink.browser.downloads

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URI
import java.util.ArrayDeque

data class SiteGrabberOptions(
    val depth: Int = 1,
    val maxPages: Int = 30,
    val saveAssets: Boolean = false,
    val jsRendered: Boolean = false
)

data class SiteGrabResult(
    val savedPages: List<File>,
    val discoveredAssets: List<String>,
    val jsRenderedUnavailable: Boolean = false,
    val renderedPages: Int = 0
)

/**
 * Same-origin crawler that saves static HTML pages and discovers page assets
 * (href, src, srcset). JS-rendered DOM capture is not available until a
 * GeckoView script-evaluation bridge exists; that mode reports the limitation.
 */
class SiteGrabber(
    private val http: OkHttpClient = OkHttpClient(),
    private val outputDir: File
) {
    suspend fun grab(
        startUrl: String,
        options: SiteGrabberOptions = SiteGrabberOptions(),
        onProgress: (done: Int, queued: Int) -> Unit = { _, _ -> },
        renderedHtml: String? = null,
        prefetchedAssets: List<String> = emptyList(),
        renderedPageProvider: (suspend (String) -> String?)? = null
    ): Result<SiteGrabResult> = withContext(Dispatchers.IO) {
        val outcome = runCatching {
            ensureActive()
            val origin = URI(startUrl)
            val scheme = origin.scheme?.lowercase()
            require(scheme == "http" || scheme == "https") { "Only HTTP and HTTPS pages can be saved" }
            val maxDepth = options.depth.coerceIn(0, 5)
            val maxPages = options.maxPages.coerceIn(1, 200)
            val startKey = normalizeUrl(startUrl)

            val visited = mutableSetOf<String>()
            val saved = mutableListOf<File>()
            val assets = linkedSetOf<String>()
            var renderedPages = 0
            if (options.saveAssets) {
                prefetchedAssets.filter { it.startsWith("http://") || it.startsWith("https://") }.forEach { assets.add(it) }
            }
            data class Item(val url: String, val depth: Int)
            val queue = ArrayDeque<Item>()
            queue.add(Item(startUrl, 0))

            while (queue.isNotEmpty() && saved.size < maxPages) {
                ensureActive()
                val item = queue.removeFirst()
                val key = normalizeUrl(item.url)
                if (!visited.add(key)) continue
                if (!isSameOrigin(origin, item.url)) continue

                val rendered = when {
                    key == startKey && renderedHtml != null -> renderedHtml.takeIf { it.isNotBlank() }
                    key != startKey && renderedPageProvider != null && !looksNonHtml(item.url) -> {
                        try {
                            renderedPageProvider.invoke(item.url)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }?.takeIf { it.isNotBlank() }
                    }
                    else -> null
                }
                val fetched = if (rendered != null) {
                    renderedPages += 1
                    rendered
                } else {
                    val request = Request.Builder().url(item.url).build()
                    runCatching {
                        http.newCall(request).execute().use { resp ->
                            val ct = resp.header("Content-Type").orEmpty()
                            if (!resp.isSuccessful || (ct.isNotEmpty() && !ct.contains("html", true))) {
                                null
                            } else {
                                resp.body.string().takeIf { it.isNotBlank() }
                            }
                        }
                    }.getOrNull()
                } ?: continue

                val target = fileForUrl(item.url) ?: continue
                val parent = outputDir.canonicalFile
                val canon = target.canonicalFile
                if (!canon.path.startsWith(parent.path + File.separator) && canon != parent) continue
                target.parentFile?.mkdirs()
                target.writeText(fetched)
                saved.add(target)
                onProgress(saved.size, queue.size)

                val pageLinks = extractLinks(fetched, item.url)
                if (options.saveAssets) {
                    assets.addAll(extractAssets(fetched, item.url))
                }
                if (item.depth < maxDepth) {
                    pageLinks.forEach { link ->
                        val norm = normalizeUrl(link)
                        if (norm !in visited && queue.size + saved.size < maxPages * 4) {
                            queue.add(Item(link, item.depth + 1))
                        }
                    }
                }
            }
            require(saved.isNotEmpty()) { "No HTML pages could be saved from $startUrl" }
            if (options.saveAssets && assets.isNotEmpty()) {
                File(outputDir, "assets.txt").apply { parentFile?.mkdirs() }.writeText(assets.joinToString("\n"))
            }
            SiteGrabResult(
                savedPages = saved,
                discoveredAssets = assets.toList(),
                jsRenderedUnavailable = options.jsRendered && renderedPages == 0,
                renderedPages = renderedPages
            )
        }
        outcome.onFailure { if (it is CancellationException) throw it }
        outcome
    }

    private fun fileForUrl(url: String): File? = runCatching {
        val uri = URI(url)
        val host = (uri.host ?: "site").replace(Regex("[^A-Za-z0-9._-]"), "_")
        val rawPath = uri.path.orEmpty()
        val segments = rawPath.split('/').filter { it.isNotBlank() && it != "." && it != ".." }
            .map { it.replace(Regex("[^A-Za-z0-9._-]"), "_") }
        val leafName: String
        val dirs: List<String>
        if (segments.isEmpty()) {
            leafName = "index.html"
            dirs = emptyList()
        } else if (rawPath.endsWith("/") || segments.last().contains('.') && !segments.last().endsWith(".html", true)) {
            leafName = if (segments.last().endsWith(".html", true)) segments.last() else "index.html"
            dirs = if (segments.last().endsWith(".html", true)) segments.dropLast(1) else segments
        } else {
            leafName = "${segments.last()}.html"
            dirs = segments.dropLast(1)
        }
        File(File(outputDir, host), (dirs + leafName).joinToString(File.separator))
    }.getOrNull()

    companion object {
        private val hrefRegex = Regex("""<a\b[^>]*\bhref\s*=\s*["']([^"'#]+)["']""", RegexOption.IGNORE_CASE)
        private val assetRegex = Regex("""\b(?:href|src)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val srcsetRegex = Regex("""\bsrcset\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
        private val entityAmp = Regex("&amp;", RegexOption.IGNORE_CASE)

        fun normalizeUrl(url: String): String {
            val cleaned = url.substringBefore('#')
            return if (cleaned.endsWith("/") && cleaned.length > "https://x/".length) cleaned.dropLast(1) else cleaned
        }

        fun isSameOrigin(origin: URI, candidate: String): Boolean = runCatching {
            val c = URI(candidate)
            val aScheme = origin.scheme?.lowercase()
            val cScheme = c.scheme?.lowercase()
            if (cScheme != "http" && cScheme != "https") return false
            if (aScheme == null || aScheme != cScheme) return false
            if (!origin.host.equals(c.host, ignoreCase = true)) return false
            val aPort = if (origin.port > 0) origin.port else defaultPort(aScheme)
            val cPort = if (c.port > 0) c.port else defaultPort(cScheme)
            aPort == cPort
        }.getOrDefault(false)

        private fun defaultPort(scheme: String) = if (scheme == "https") 443 else 80

        private val nonHtmlExt = Regex(
            """\.(zip|7z|rar|tar|gz|xz|zst|bz2|iso|pdf|apk|epub|mp4|mkv|webm|m4a|mp3|flac|png|jpe?g|gif|webp|svg|ico|css|js|json|xml)(\?.*)?$""",
            RegexOption.IGNORE_CASE
        )

        fun looksNonHtml(url: String): Boolean = runCatching { URI(url).path.orEmpty() }.getOrDefault(url).let { nonHtmlExt.containsMatchIn(it) }

        fun extractLinks(html: String, baseUrl: String): List<String> {
            val base = runCatching { URI(baseUrl) }.getOrNull() ?: return emptyList()
            return hrefRegex.findAll(html).mapNotNull { m ->
                val raw = entityAmp.replace(m.groupValues[1].trim(), "&")
                runCatching { base.resolve(raw).toString() }
                    .getOrNull()
                    ?.takeIf { (it.startsWith("http://") || it.startsWith("https://")) && isSameOrigin(base, it) }
            }.distinct().toList()
        }

        fun extractAssets(html: String, baseUrl: String): List<String> {
            val base = runCatching { URI(baseUrl) }.getOrNull() ?: return emptyList()
            val out = linkedSetOf<String>()
            assetRegex.findAll(html).forEach { m ->
                val raw = entityAmp.replace(m.groupValues[1].trim(), "&")
                runCatching { base.resolve(raw).toString() }.getOrNull()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?.let { out.add(it) }
            }
            srcsetRegex.findAll(html).forEach { m ->
                m.groupValues[1].split(',').forEach { candidate ->
                    val raw = entityAmp.replace(candidate.trim().substringBefore(' ').trim(), "&")
                    runCatching { base.resolve(raw).toString() }.getOrNull()
                        ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                        ?.let { out.add(it) }
                }
            }
            return out.toList()
        }
    }
}
