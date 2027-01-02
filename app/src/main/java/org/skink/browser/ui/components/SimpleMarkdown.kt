package org.skink.browser.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.skink.browser.ui.theme.ChromeThemeTokens

private val REF_DEF_REGEX = Regex("""^\[([^\]]+)]:\s+(https?://\S+)\s*$""")
private val INLINE_TOKEN_REGEX = Regex("""(\[([^\]]+)]\((https?://[^)\s]+)\)|\*\*([^*]+)\*\*|`([^`]+)`)""")

/**
 * Lightweight, dependency-free Markdown renderer for in-app changelogs and release notes.
 * Supports headings (`#`..`####`), bullet lists (`- `), horizontal rules (`---`),
 * `**bold**`, `` `inline code` ``, inline links `[text](url)`, and reference links `[id]: url`.
 */
@Composable
fun SimpleMarkdownView(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val chrome = ChromeThemeTokens.colors
    val context = LocalContext.current

    val (lines, refLinks) = remember(markdown) {
        val refs = mutableMapOf<String, String>()
        val contentLines = mutableListOf<String>()
        for (raw in markdown.lines()) {
            val match = REF_DEF_REGEX.matchEntire(raw.trim())
            if (match != null) {
                refs[match.groupValues[1]] = match.groupValues[2]
            } else {
                contentLines += raw
            }
        }
        contentLines to refs
    }

    val openUrl: (String) -> Unit = { url ->
        if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (rawLine in lines) {
            val line = rawLine.trimEnd()
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> Spacer(Modifier.height(2.dp))
                trimmed == "---" || trimmed == "***" -> HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = chrome.tabDivider.copy(alpha = 0.5f)
                )
                trimmed.startsWith("#### ") -> Text(
                    text = renderInline(trimmed.removePrefix("#### "), refLinks, chrome.omniboxFocusRing, chrome.omnibox, openUrl),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = chrome.primaryText,
                    modifier = Modifier.padding(top = 6.dp)
                )
                trimmed.startsWith("### ") -> Text(
                    text = renderInline(trimmed.removePrefix("### "), refLinks, chrome.omniboxFocusRing, chrome.omnibox, openUrl),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = chrome.omniboxFocusRing,
                    modifier = Modifier.padding(top = 8.dp)
                )
                trimmed.startsWith("## ") -> Text(
                    text = renderInline(trimmed.removePrefix("## "), refLinks, chrome.omniboxFocusRing, chrome.omnibox, openUrl),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = chrome.primaryText,
                    modifier = Modifier.padding(top = 10.dp)
                )
                trimmed.startsWith("# ") -> Text(
                    text = renderInline(trimmed.removePrefix("# "), refLinks, chrome.omniboxFocusRing, chrome.omnibox, openUrl),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = chrome.primaryText,
                    modifier = Modifier.padding(top = 4.dp)
                )
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            "•",
                            style = MaterialTheme.typography.bodySmall,
                            color = chrome.omniboxFocusRing,
                            modifier = Modifier.padding(top = 1.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = renderInline(trimmed.drop(2), refLinks, chrome.omniboxFocusRing, chrome.omnibox, openUrl),
                            style = MaterialTheme.typography.bodySmall,
                            color = chrome.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> Text(
                    text = renderInline(trimmed, refLinks, chrome.omniboxFocusRing, chrome.omnibox, openUrl),
                    style = MaterialTheme.typography.bodySmall,
                    color = chrome.secondaryText
                )
            }
        }
    }
}

private fun renderInline(
    text: String,
    refLinks: Map<String, String>,
    linkColor: androidx.compose.ui.graphics.Color,
    codeBg: androidx.compose.ui.graphics.Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    val refOrInline = Regex("""(\[([^\]]+)]\((https?://[^)\s]+)\)|\[([^\]]+)]|\*\*([^*]+)\*\*|`([^`]+)`)""")
    for (match in refOrInline.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val inlineLabel = match.groupValues[2]
        val inlineUrl = match.groupValues[3]
        val refLabel = match.groupValues[4]
        val boldText = match.groupValues[5]
        val codeText = match.groupValues[6]

        when {
            inlineUrl.isNotEmpty() -> {
                val start = length
                append(inlineLabel)
                addLink(
                    LinkAnnotation.Clickable(
                        tag = inlineUrl,
                        styles = TextLinkStyles(style = SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)),
                        linkInteractionListener = { onOpenUrl(inlineUrl) }
                    ),
                    start,
                    length
                )
            }
            refLabel.isNotEmpty() && refLinks.containsKey(refLabel) -> {
                val url = refLinks[refLabel]!!
                val start = length
                append(refLabel)
                addLink(
                    LinkAnnotation.Clickable(
                        tag = url,
                        styles = TextLinkStyles(style = SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold)),
                        linkInteractionListener = { onOpenUrl(url) }
                    ),
                    start,
                    length
                )
            }
            boldText.isNotEmpty() -> {
                val start = length
                append(boldText)
                addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, length)
            }
            codeText.isNotEmpty() -> {
                val start = length
                append(codeText)
                addStyle(
                    SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg),
                    start,
                    length
                )
            }
            else -> append(match.value)
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}
