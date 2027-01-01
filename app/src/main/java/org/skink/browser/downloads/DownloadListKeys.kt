package org.skink.browser.downloads

/** Stable Compose LazyList keys for the mixed download/torrent list. */
object DownloadListKeys {
    fun forDownload(id: String): String = "dl:$id"

    fun forTorrent(id: String): String = "tr:$id"

    /** Development check that catches duplicate keys before Compose throws. */
    fun requireUnique(keys: Iterable<String>) {
        val seen = HashSet<String>()
        for (key in keys) {
            check(seen.add(key)) { "Duplicate download list key: $key" }
        }
    }
}
