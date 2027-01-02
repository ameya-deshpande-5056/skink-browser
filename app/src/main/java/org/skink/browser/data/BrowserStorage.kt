package org.skink.browser.data

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class BookmarkEntry(
    val url: String,
    val title: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class HistoryEntry(
    val url: String,
    val title: String,
    val visitedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class ReadingListEntry(
    val url: String,
    val title: String,
    val offlineFileName: String? = null,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class StartShortcut(
    val title: String,
    val url: String
)

@Serializable
data class SearchEngineEntry(
    val name: String,
    val template: String
)

@Serializable
data class SiteSettingEntry(
    val host: String,
    val desktopMode: Boolean = false,
    val blockAutoplay: Boolean = true,
    val trackingProtection: Boolean = true,
    val zoomPercent: Int = 100
)

@Serializable
enum class TabGroupColor { BLUE, GREEN, ORANGE, PURPLE, RED, TEAL }

@Serializable
data class SavedTab(
    val id: String,
    val url: String,
    val title: String,
    val isPrivate: Boolean = false,
    val desktopMode: Boolean = false,
    val groupName: String? = null,
    val groupColor: TabGroupColor? = null,
    val pinned: Boolean = false,
    val lastActiveAtMs: Long = System.currentTimeMillis(),
    val sessionStateJson: String? = null
)

@Serializable
data class SavedSession(
    val tabs: List<SavedTab> = emptyList(),
    val activeTabId: String? = null,
    val recentlyClosed: List<SavedTab> = emptyList()
)

@Serializable
enum class DarkModeOption { SYSTEM, LIGHT, DARK }

@Serializable
enum class HttpsOnlyOption { OFF, PRIVATE_ONLY, ALL }

@Serializable
enum class TrackingProtectionLevel { OFF, STANDARD, STRICT }

@Serializable
enum class DohOption { OFF, CLOUDFLARE, QUAD9, GOOGLE, CUSTOM }

@Serializable
enum class ToolbarShortcut { NONE, DOWNLOADS, BOOKMARKS, TABS, EXTENSIONS }

@Serializable
data class BrowserSettings(
    val searchSuggestionsEnabled: Boolean = true,
    val trackingProtectionEnabled: Boolean = true,
    val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STANDARD,
    val safeBrowsingEnabled: Boolean = true,
    val darkMode: DarkModeOption = DarkModeOption.SYSTEM,
    val searchEngineTemplate: String = "https://duckduckgo.com/?q=%s",
    val customSearchEngines: List<SearchEngineEntry> = listOf(
        SearchEngineEntry("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
        SearchEngineEntry("Google", "https://www.google.com/search?q=%s"),
        SearchEngineEntry("Wikipedia", "https://en.wikipedia.org/wiki/Special:Search?search=%s")
    ),
    val bottomToolbar: Boolean = true,
    val allowDynamicColor: Boolean = true,
    val toolbarShortcut: ToolbarShortcut = ToolbarShortcut.NONE,
    val tabLayoutGrid: Boolean = true,
    val pullToRefreshEnabled: Boolean = true,
    val httpsOnly: HttpsOnlyOption = HttpsOnlyOption.PRIVATE_ONLY,
    val dohOption: DohOption = DohOption.OFF,
    val dohCustomUrl: String = "",
    val proxyUrl: String = "",
    val gpcEnabled: Boolean = true,
    val blockAutoplay: Boolean = true,
    val clearDataOnExit: Boolean = false,
    val biometricLockPrivateTabs: Boolean = false,
    val blockScreenshotsInPrivate: Boolean = false,
    val closeOldTabsDays: Int = 0, // 0 = never
    val textScalePercent: Int = 100,
    val onboardingCompleted: Boolean = false,
    val showStartPageShortcuts: Boolean = true,
    val showNtpFrequentlyVisited: Boolean = true,
    val showNtpBookmarks: Boolean = true,
    val showBookmarksBar: Boolean = true,
    val showNtpRecentDownloads: Boolean = true,
    val showNtpRecentlyClosed: Boolean = true,
    val askBeforeAddingTorrent: Boolean = true,
    val torrentUploadOnlyOnUnmetered: Boolean = true,
    val torrentStopSeedingRatio: Float = 1.0f,
    val torrentMaxConnections: Int = 100,
    val torrentMoveCompletedToDir: String = "",
    val downloadTreeUri: String = "",
    val downloadFolderLabel: String = "",
    val downloadFolderPrompted: Boolean = false,
    val categorizeDownloadsByType: Boolean = true,
    val startShortcuts: List<StartShortcut> = listOf(
        StartShortcut("DuckDuckGo", "https://duckduckgo.com"),
        StartShortcut("Wikipedia", "https://en.wikipedia.org"),
        StartShortcut("Mozilla Add-ons", "https://addons.mozilla.org")
    )
) {
    fun effectiveTrackingProtectionLevel(): TrackingProtectionLevel =
        if (!trackingProtectionEnabled) TrackingProtectionLevel.OFF else trackingProtectionLevel
}

/** The DoH endpoint used by the download engine and other OkHttp fetches for this setting. */
fun BrowserSettings.downloadDohUrl(): String = when (dohOption) {
    DohOption.OFF -> ""
    DohOption.CLOUDFLARE -> "https://mozilla.cloudflare-dns.com/dns-query"
    DohOption.QUAD9 -> "https://dns.quad9.net/dns-query"
    DohOption.GOOGLE -> "https://dns.google/dns-query"
    DohOption.CUSTOM -> dohCustomUrl.takeIf { it.startsWith("https://") }.orEmpty()
}

/**
 * Minimal, dependency-free JSON file store with atomic temp-file replacement.
 */
class BrowserStorage(context: Context) {
    private val dir = File(context.filesDir, "skink_state").apply { mkdirs() }
    val offlineDir = File(context.filesDir, "offline_pages").apply { mkdirs() }
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val bookmarksFile = File(dir, "bookmarks.json")
    private val historyFile = File(dir, "history.json")
    private val readingListFile = File(dir, "reading_list.json")
    private val siteSettingsFile = File(dir, "site_settings.json")
    private val sessionFile = File(dir, "session.json")
    private val settingsFile = File(dir, "settings.json")

    fun loadBookmarks(): List<BookmarkEntry> = readOrDefault(bookmarksFile, emptyList())
    fun saveBookmarks(items: List<BookmarkEntry>) = writeAtomic(bookmarksFile, items)

    fun loadHistory(): List<HistoryEntry> = readOrDefault(historyFile, emptyList())
    fun saveHistory(items: List<HistoryEntry>) = writeAtomic(historyFile, items.take(500))

    fun loadReadingList(): List<ReadingListEntry> = readOrDefault(readingListFile, emptyList())
    fun saveReadingList(items: List<ReadingListEntry>) = writeAtomic(readingListFile, items)

    fun loadSiteSettings(): List<SiteSettingEntry> = readOrDefault(siteSettingsFile, emptyList())
    fun saveSiteSettings(items: List<SiteSettingEntry>) = writeAtomic(siteSettingsFile, items)

    fun loadSession(): SavedSession = sanitizeSavedSession(readOrDefault(sessionFile, SavedSession()))
    fun saveSession(session: SavedSession) {
        writeAtomic(sessionFile, sanitizeSavedSession(session))
    }

    fun loadSettings(): BrowserSettings = readOrDefault(settingsFile, BrowserSettings())
    fun saveSettings(settings: BrowserSettings) = writeAtomic(settingsFile, settings)

    fun exportAllStateJson(): String {
        val payload = mapOf(
            "bookmarks" to json.encodeToString(loadBookmarks()),
            "readingList" to json.encodeToString(loadReadingList()),
            "siteSettings" to json.encodeToString(loadSiteSettings()),
            "settings" to json.encodeToString(loadSettings())
        )
        return json.encodeToString(payload)
    }

    fun importAllStateJson(raw: String) {
        val payload = json.decodeFromString<Map<String, String>>(raw)
        payload["bookmarks"]?.let { saveBookmarks(json.decodeFromString(it)) }
        payload["readingList"]?.let { saveReadingList(json.decodeFromString(it)) }
        payload["siteSettings"]?.let { saveSiteSettings(json.decodeFromString(it)) }
        payload["settings"]?.let { saveSettings(json.decodeFromString(it)) }
    }

    private inline fun <reified T> readOrDefault(file: File, default: T): T {
        if (!file.exists()) return default
        return runCatching { json.decodeFromString<T>(file.readText()) }.getOrDefault(default)
    }

    private inline fun <reified T> writeAtomic(file: File, value: T) {
        val tmp = File(dir, "${file.name}.tmp")
        tmp.writeText(json.encodeToString(value))
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
    }
}

private fun sanitizeSavedSession(session: SavedSession): SavedSession {
    val publicTabs = session.tabs
        .filterNot { it.isPrivate }
        .distinctBy { it.id }
    val activeId = publicTabs.firstOrNull { it.id == session.activeTabId }?.id
        ?: publicTabs.firstOrNull()?.id
    val closedPublic = session.recentlyClosed
        .filterNot { it.isPrivate }
        .distinctBy { it.id }
        .take(20)
    return SavedSession(publicTabs, activeId, closedPublic)
}
