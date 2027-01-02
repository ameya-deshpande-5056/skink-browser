package org.skink.browser.browser

/**
 * Extracts readable article text from a fetched HTML document for Reader view.
 * It prefers the <article> or <main> container, skips scripts, styles and navigation,
 * and keeps headings, paragraphs, list items and quotes.
 */
object ReaderExtractor {
    data class Extracted(val title: String, val paragraphs: List<String>)

    private val flags = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    private val comments = Regex("<!--.*?-->", flags)
    private val droppedBlocks = Regex(
        "<(script|style|noscript|svg|nav|header|footer|aside|form|iframe|template)\\b[^>]*>.*?</\\1\\s*>",
        flags
    )
    private val articleContainer = Regex("<article\\b[^>]*>(.*?)</article\\s*>", flags)
    private val mainContainer = Regex("<main\\b[^>]*>(.*?)</main\\s*>", flags)
    private val h1Regex = Regex("<h1\\b[^>]*>(.*?)</h1\\s*>", flags)
    private val documentTitle = Regex("<title\\b[^>]*>(.*?)</title\\s*>", flags)
    private val blockRegex = Regex("<(h1|h2|h3|p|li|blockquote)\\b[^>]*>(.*?)</\\1\\s*>", flags)
    private val anyTag = Regex("<[^>]+>")
    private val whitespace = Regex("\\s+")

    private val entities = mapOf(
        "&nbsp;" to " ",
        "&amp;" to "&",
        "&lt;" to "<",
        "&gt;" to ">",
        "&quot;" to "\"",
        "&#39;" to "'",
        "&#x27;" to "'",
        "&apos;" to "'",
        "&hellip;" to "…",
        "&mdash;" to "—",
        "&ndash;" to "–",
        "&rsquo;" to "'",
        "&lsquo;" to "'",
        "&ldquo;" to "\"",
        "&rdquo;" to "\""
    )

    fun extract(
        html: String,
        fallbackTitle: String,
        maxParagraphs: Int = 200,
        minLength: Int = 40
    ): Extracted {
        val cleaned = comments.replace(droppedBlocks.replace(html, " "), " ")
        val container = articleContainer.find(cleaned)?.groupValues?.getOrNull(1)
            ?: mainContainer.find(cleaned)?.groupValues?.getOrNull(1)
            ?: Regex("<body\\b[^>]*>(.*?)</body\\s*>", flags).find(cleaned)?.groupValues?.getOrNull(1)
            ?: cleaned
        val blocks = blockRegex.findAll(container).mapNotNull { match ->
            toText(match.groupValues[2]).takeIf { it.length >= minLength }
        }.toList()
        val paragraphs = if (blocks.isEmpty()) {
            toText(container).split(whitespace).filter { it.isNotEmpty() }.let { words ->
                words.chunked(120).map { it.joinToString(" ") }.filter { it.length >= minLength }
            }
        } else blocks
        val headline = h1Regex.find(cleaned)?.let { toText(it.groupValues[1]) }
            ?.takeIf { it.isNotBlank() }
            ?: documentTitle.find(cleaned)?.let { toText(it.groupValues[1]) }?.takeIf { it.isNotBlank() }
            ?: fallbackTitle
        return Extracted(
            title = headline.ifBlank { fallbackTitle },
            paragraphs = paragraphs.take(maxParagraphs.coerceAtLeast(1))
        )
    }

    private fun toText(fragment: String): String {
        var text = anyTag.replace(fragment, " ")
        entities.forEach { (entity, value) -> text = text.replace(entity, value) }
        return whitespace.replace(text, " ").trim()
    }
}
