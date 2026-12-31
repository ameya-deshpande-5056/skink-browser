package org.skink.browser.features

import java.util.Base64
import org.skink.browser.data.BookmarkEntry
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Chrome/Firefox bookmark HTML & password CSV import/export, plus passphrase-encrypted
 * local backup & restore (PBKDF2-HMAC-SHA256 + AES-256-GCM).
 */
object DataPortability {

    private val anchorRegex = Regex("""<A\s+[^>]*HREF="([^"]+)"[^>]*>([^<]*)</A>""", RegexOption.IGNORE_CASE)

    fun exportBookmarksHtml(bookmarks: List<BookmarkEntry>): String = buildString {
        appendLine("<!DOCTYPE NETSCAPE-Bookmark-file-1>")
        appendLine("<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">")
        appendLine("<TITLE>Skink Bookmarks</TITLE>")
        appendLine("<H1>Bookmarks</H1>")
        appendLine("<DL><p>")
        bookmarks.forEach { b ->
            val safeUrl = b.url.replace("\"", "%22")
            val safeTitle = b.title.replace("<", "&lt;").replace(">", "&gt;")
            appendLine("    <DT><A HREF=\"$safeUrl\" ADD_DATE=\"${b.createdAtMs / 1000}\">$safeTitle</A>")
        }
        appendLine("</DL><p>")
    }

    fun importBookmarksHtml(html: String): List<BookmarkEntry> {
        return anchorRegex.findAll(html).mapNotNull { match ->
            val url = match.groupValues[1].trim()
            val title = match.groupValues[2].trim().ifEmpty { url }
            if (url.startsWith("http://") || url.startsWith("https://")) {
                BookmarkEntry(url = url, title = title)
            } else null
        }.toList()
    }

    fun exportPasswordsCsv(credentials: List<SavedCredential>): String = buildString {
        appendLine("url,username,password")
        credentials.forEach { c ->
            appendLine("${csvEscape(c.origin)},${csvEscape(c.username)},${csvEscape(c.password)}")
        }
    }

    fun importPasswordsCsv(csv: String): List<SavedCredential> {
        val lines = csv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size <= 1) return emptyList()
        val header = parseCsvLine(lines.first()).map { it.lowercase() }
        val urlIdx = header.indexOfFirst { it == "url" || it == "origin" }.coerceAtLeast(0)
        val userIdx = header.indexOfFirst { it == "username" }.coerceAtLeast(1)
        val passIdx = header.indexOfFirst { it == "password" }.coerceAtLeast(2)
        return lines.drop(1).mapNotNull { line ->
            val cols = parseCsvLine(line)
            val url = cols.getOrNull(urlIdx).orEmpty()
            val user = cols.getOrNull(userIdx).orEmpty()
            val pass = cols.getOrNull(passIdx).orEmpty()
            if (url.isNotBlank() && pass.isNotEmpty()) {
                SavedCredential(UUID.randomUUID().toString(), url, user, pass)
            } else null
        }
    }

    fun encryptBackup(plainJson: String, passphrase: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val ct = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        return listOf(
            "SKINK_BACKUP_V1",
            Base64.getEncoder().encodeToString(salt),
            Base64.getEncoder().encodeToString(cipher.iv),
            Base64.getEncoder().encodeToString(ct)
        ).joinToString(":")
    }

    fun decryptBackup(bundle: String, passphrase: String): String {
        val parts = bundle.trim().split(":")
        require(parts.size == 4 && parts[0] == "SKINK_BACKUP_V1") { "Invalid backup format" }
        val salt = Base64.getDecoder().decode(parts[1])
        val iv = Base64.getDecoder().decode(parts[2])
        val ct = Base64.getDecoder().decode(parts[3])
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 120_000, 256)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun csvEscape(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '"') {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    cur.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            } else if (ch == ',' && !inQuotes) {
                out.add(cur.toString())
                cur.clear()
            } else {
                cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }
}
