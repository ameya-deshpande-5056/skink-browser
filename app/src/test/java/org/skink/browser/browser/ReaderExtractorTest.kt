package org.skink.browser.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderExtractorTest {

    @Test
    fun extract_prefersArticleAndSkipsScriptsAndNavigation() {
        val html = """
            <html><head><title>Site title</title>
            <script>var secret = "should not appear";</script>
            <style>.x { color: red; }</style></head>
            <body>
              <nav><a href="/">Home</a></nav>
              <article>
                <h1>Real headline &amp; more</h1>
                <p>This is the first paragraph of the article and it is long enough.</p>
                <p>Second paragraph &quot;quoted&quot; text that also passes the length check.</p>
              </article>
              <footer>Footer text that should be removed from the reader output.</footer>
            </body></html>
        """.trimIndent()
        val extracted = ReaderExtractor.extract(html, "Fallback")
        assertEquals("Real headline & more", extracted.title)
        assertEquals(2, extracted.paragraphs.size)
        assertTrue(extracted.paragraphs.first().startsWith("This is the first paragraph"))
        assertTrue(extracted.paragraphs[1].contains("\"quoted\""))
        assertFalse(extracted.paragraphs.any { it.contains("secret") })
        assertFalse(extracted.paragraphs.any { it.contains("Footer") })
    }

    @Test
    fun extract_withoutArticleFallsBackToBodyAndTitleTag() {
        val html = """
            <html><head><title>Plain page</title></head>
            <body>
              <p>Body paragraph one is long enough to be kept by the extractor.</p>
              <p>Body paragraph two is also long enough to be kept by the extractor.</p>
            </body></html>
        """.trimIndent()
        val extracted = ReaderExtractor.extract(html, "Fallback")
        assertEquals("Plain page", extracted.title)
        assertEquals(2, extracted.paragraphs.size)
    }

    @Test
    fun extract_withNoTextReportsEmptyParagraphs() {
        val extracted = ReaderExtractor.extract("<html><body><script>x</script></body></html>", "Fallback")
        assertEquals("Fallback", extracted.title)
        assertTrue(extracted.paragraphs.isEmpty())
    }
}
