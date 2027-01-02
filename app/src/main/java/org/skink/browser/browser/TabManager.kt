package org.skink.browser.browser

import android.graphics.Bitmap

import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.print.PrintManager
import androidx.core.app.NotificationCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.Autofill
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebNotification
import org.mozilla.geckoview.WebNotificationDelegate
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import org.skink.browser.MainActivity
import org.skink.browser.R
import org.skink.browser.SkinkApplication
import org.skink.browser.data.BookmarkEntry
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.BrowserStorage
import org.skink.browser.data.HistoryEntry
import org.skink.browser.data.ReadingListEntry
import org.skink.browser.data.SavedSession
import org.skink.browser.data.SavedTab
import org.skink.browser.data.SiteSettingEntry
import org.skink.browser.data.TabGroupColor
import org.skink.browser.downloads.BlobChunkAssembler
import org.skink.browser.downloads.BlobDownload
import org.skink.browser.downloads.BlobEndReply
import org.skink.browser.data.downloadDohUrl
import org.skink.browser.downloads.DownloadCategories
import org.skink.browser.downloads.DownloadHttpClients
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.features.AutofillVaultData
import org.skink.browser.features.KeystoreVault
import org.skink.browser.features.SavedCredential
import java.io.File
import java.net.URLEncoder
import java.util.UUID
import kotlin.coroutines.resume

data class RenderedPageSnapshot(
    val url: String,
    val title: String,
    val html: String,
    val assets: List<String>
)

data class TabUiState(
    val id: String,
    val url: String = "about:blank",
    val title: String = "New Tab",
    val isPrivate: Boolean = false,
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val desktopMode: Boolean = false,
    val groupName: String? = null,
    val groupColor: TabGroupColor? = null,
    val pinned: Boolean = false,
    val isUnloaded: Boolean = false,
    val lastActiveAtMs: Long = System.currentTimeMillis(),
    val lastErrorCategory: Int? = null,
    val lastErrorCode: Int? = null
)

data class PendingPermissionPrompt(
    val title: String,
    val onDecision: (Boolean) -> Unit
)

data class ReaderArticle(
    val title: String,
    val paragraphs: List<String>
)

data class PageContextElement(
    val linkUri: String = "",
    val srcUri: String = "",
    val title: String = "",
    val altText: String = "",
    val linkText: String = "",
    val baseUri: String = "",
    val type: Int = 0
)

data class BrowserUiState(
    val tabs: List<TabUiState> = emptyList(),
    val recentlyClosed: List<SavedTab> = emptyList(),
    val activeTabId: String? = null,
    val isFullscreen: Boolean = false,
    val hasActiveMedia: Boolean = false,
    val privateTabsUnlocked: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val bookmarks: List<BookmarkEntry> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val readingList: List<ReadingListEntry> = emptyList(),
    val siteSettings: List<SiteSettingEntry> = emptyList(),
    val privateHostZoom: Map<String, Int> = emptyMap(),
    val privateTrackingExemptHosts: Set<String> = emptySet(),
    val settings: BrowserSettings = BrowserSettings(),
    val vault: AutofillVaultData = AutofillVaultData(),
    val pendingPermission: PendingPermissionPrompt? = null,
    val readerArticle: ReaderArticle? = null,
    val findMatchCount: Int = 0,
    val findCurrentIndex: Int = 0,
    val toastMessage: String? = null,
    val focusAddressBar: Boolean = false,
    val pendingExternalLink: String? = null,
    val contextMenu: PageContextElement? = null,
    val tabPreviews: Map<String, Bitmap> = emptyMap(),
    val favicons: Map<String, Bitmap> = emptyMap()
)

class TabManager(
    private val appContext: Context,
    private val runtime: GeckoRuntime,
    private val storage: BrowserStorage,
    private val vault: KeystoreVault,
    private val scope: CoroutineScope,
    private val onInstallXpiUrl: ((Uri) -> Unit),
    private val onExternalDownload: ((DownloadRequest) -> Unit),
    private val onExternalMagnet: ((String, Boolean) -> Unit),
    private val onExternalBlob: ((BlobDownload) -> Unit) = {},
    private val onRequestFileUpload: ((Array<String>?, Boolean, (Array<Uri>?) -> Unit) -> Unit),
    private val onRequestAndroidPermissions: ((Array<String>, (Boolean) -> Unit) -> Unit),
    private val onRuntimeSettingsChanged: ((BrowserSettings) -> Unit),
    private val onSessionCreated: (GeckoSession) -> Unit = {},
    private val onOpenExternalLink: ((String) -> Unit) = {}
) {
    private val sessions = mutableMapOf<String, GeckoSession>()
    private val savedSessionStates = mutableMapOf<String, String>()
    private val json = Json { ignoreUnknownKeys = true }
    private var suggestionJob: Job? = null

    private val _state = MutableStateFlow(
        BrowserUiState(
            bookmarks = storage.loadBookmarks(),
            history = storage.loadHistory(),
            readingList = storage.loadReadingList(),
            siteSettings = storage.loadSiteSettings(),
            settings = storage.loadSettings(),
            vault = vault.load()
        )
    )
    val state: StateFlow<BrowserUiState> = _state.asStateFlow()

    init {
        attachRuntimeDelegates()
        installBuiltInCaptureExtension()
        restoreOrCreateInitialTab()
    }

    @Volatile private var captureAction: WebExtension.Action? = null
    private var pendingRenderedGrab: ((Result<RenderedPageSnapshot>) -> Unit)? = null
    private var pendingGrabToken: Any? = null
    private val grabAssembler = GrabChunkAssembler()
    private val blobAssembler = BlobChunkAssembler(File(appContext.cacheDir, "blob_staging"))

    init {
        FaviconCache.init(File(appContext.cacheDir, "favicons"))
        FaviconCache.onLazyFetchRequested = { url -> fetchFaviconForUrl(url, isPrivate = false) }
    }
    private val pageLoadWaiters = mutableMapOf<String, MutableList<CompletableDeferred<Boolean>>>()
    @Volatile private var suppressHistoryRecording = false

    private fun installBuiltInCaptureExtension() {
        runtime.webExtensionController
            .installBuiltIn("resource://android/assets/extensions/skink-capture/")
            .accept { ext ->
                ext ?: return@accept
                ext.setActionDelegate(object : WebExtension.ActionDelegate {
                    override fun onBrowserAction(
                        extension: WebExtension,
                        session: GeckoSession?,
                        action: WebExtension.Action
                    ) {
                        captureAction = action
                    }
                })
                ext.setMessageDelegate(object : WebExtension.MessageDelegate {
                    override fun onMessage(
                        nativeApp: String,
                        message: Any,
                        sender: WebExtension.MessageSender
                    ): GeckoResult<Any>? {
                        val obj = message as? org.json.JSONObject ?: return null
                        when (obj.optString("type")) {
                            "grabPageStart" -> {
                                handleGrabStart(obj)
                                return null
                            }
                            "grabPageChunk" -> {
                                handleGrabChunk(obj)
                                return null
                            }
                            "grabPageEnd" -> {
                                handleGrabEnd(obj)
                                return null
                            }
                            "grabPage" -> {
                                handleGrabPageMessage(obj)
                                return null
                            }
                            "blobStart" -> {
                                handleBlobStart(obj)
                                return null
                            }
                            "blobChunk" -> {
                                handleBlobChunk(obj)
                                return null
                            }
                            "blobEnd" -> {
                                return handleBlobEnd(obj)
                            }
                            "blobError" -> {
                                handleBlobError(obj)
                                return null
                            }
                            "mediaCaptured" -> {
                                showToast("Media detected. Downloading media file.")
                            }
                            "faviconCandidates" -> {
                                val pageUrl = obj.optString("url")
                                val iconsArr = obj.optJSONArray("icons")
                                val icons = buildList {
                                    if (iconsArr != null) {
                                        for (i in 0 until iconsArr.length()) {
                                            val href = iconsArr.optString(i)
                                            if (href.isNotBlank()) add(href)
                                        }
                                    }
                                }
                                val activePrivate = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId }?.isPrivate == true
                                if (pageUrl.isNotBlank()) {
                                    fetchFaviconForUrl(pageUrl, activePrivate, icons)
                                }
                                return null
                            }
                        }
                        val url = obj.optString("url")
                        if (url.isBlank()) return null
                        val activePrivate = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId }?.isPrivate == true
                        if (url.startsWith("magnet:?", ignoreCase = true)) {
                            onExternalMagnet(url, activePrivate)
                            return null
                        }
                        val headers = mutableMapOf<String, String>()
                        obj.optString("referrer").takeIf { it.isNotBlank() }?.let { headers["Referer"] = it }
                        onExternalDownload(
                            DownloadRequest(
                                url = url,
                                pageTitle = obj.optString("pageTitle"),
                                headers = headers,
                                isPrivateTab = activePrivate
                            )
                        )
                        return null
                    }
                }, "skink_capture")
            }
    }

    private fun handleBlobStart(obj: org.json.JSONObject) {
        val activePrivate = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId }?.isPrivate == true
        blobAssembler.start(
            blobId = obj.optString("blobId"),
            url = obj.optString("url"),
            fileName = obj.optString("filename"),
            mimeType = obj.optString("mimeType"),
            expectedBytes = obj.optLong("size", -1L),
            pageTitle = obj.optString("pageTitle"),
            isPrivateTab = activePrivate
        )
    }

    private fun handleBlobChunk(obj: org.json.JSONObject) {
        val ok = blobAssembler.chunk(
            blobId = obj.optString("blobId"),
            seq = obj.optInt("seq", -1),
            base64 = obj.optString("chunk")
        )
        if (!ok) blobAssembler.cancelIfActive(obj.optString("blobId"))
    }

    private fun handleBlobEnd(obj: org.json.JSONObject): GeckoResult<Any>? {
        val result = blobAssembler.finish(obj.optString("blobId"), obj.optInt("total", -1))
        return try {
            result.onSuccess { blob ->
                onExternalBlob(blob)
                showToast("Saved ${blob.fileName}")
            }.onFailure { err ->
                showToast("Blob download failed: ${err.message ?: "unknown error"}")
            }
            val reply = BlobEndReply.from(result)
            val json = org.json.JSONObject().apply {
                put("ok", reply.ok)
                if (!reply.ok) put("error", reply.error ?: "Blob download failed")
            }
            GeckoResult.fromValue(json)
        } catch (e: Exception) {
            showToast("Blob download failed: ${e.message ?: "unknown error"}")
            val reply = BlobEndReply.fromException(e)
            val json = org.json.JSONObject().apply {
                put("ok", reply.ok)
                if (!reply.ok) put("error", reply.error ?: "Blob download failed")
            }
            GeckoResult.fromValue(json)
        }
    }

    private fun handleBlobError(obj: org.json.JSONObject) {
        val blobId = obj.optString("blobId")
        val message = obj.optString("error").ifBlank { "This blob cannot be fetched" }
        blobAssembler.fail(blobId, message)
        showToast("Blob download failed: $message")
    }

    private fun attachRuntimeDelegates() {
        runtime.webNotificationDelegate = object : WebNotificationDelegate {
            override fun onShowNotification(notification: WebNotification) {
                val nm = appContext.getSystemService(NotificationManager::class.java) ?: return
                val built = NotificationCompat.Builder(appContext, SkinkApplication.CHANNEL_WEB_NOTIFICATIONS)
                    .setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle(notification.title ?: "Skink")
                    .setContentText(notification.text ?: "")
                    .setAutoCancel(true)
                    .build()
                nm.notify(notification.tag.hashCode(), built)
            }
        }
    }

    private fun restoreOrCreateInitialTab() {
        val saved = storage.loadSession()
        val now = System.currentTimeMillis()
        val cutoffDays = _state.value.settings.closeOldTabsDays
        val filtered = (if (cutoffDays > 0) {
            val cutoffMs = now - cutoffDays * 24L * 3600L * 1000L
            saved.tabs.filter { it.lastActiveAtMs >= cutoffMs }
        } else saved.tabs).filterNot { it.isPrivate }.distinctBy { it.id }

        _state.update { it.copy(recentlyClosed = saved.recentlyClosed.distinctBy { it.id }) }

        if (filtered.isEmpty()) {
            newTab(url = "about:blank", isPrivate = false)
            return
        }
        // Restore tabs lazily: only the active tab opens a GeckoSession at startup to save memory.
        savedSessionStates.clear()
        filtered.forEach { st ->
            if (!st.sessionStateJson.isNullOrBlank()) savedSessionStates[st.id] = st.sessionStateJson
        }
        _state.update { s ->
            s.copy(
                tabs = filtered.map { st ->
                    TabUiState(
                        id = st.id,
                        url = st.url,
                        title = st.title,
                        isPrivate = false,
                        desktopMode = st.desktopMode,
                        groupName = st.groupName,
                        groupColor = st.groupColor,
                        pinned = st.pinned,
                        isUnloaded = true,
                        lastActiveAtMs = st.lastActiveAtMs
                    )
                },
                activeTabId = saved.activeTabId?.takeIf { id -> filtered.any { it.id == id } } ?: filtered.first().id
            )
        }
        selectTab(_state.value.activeTabId!!)
    }

    fun getActiveSession(): GeckoSession? = _state.value.activeTabId?.let { sessions[it] }

    private fun parseAssets(obj: org.json.JSONObject): List<String> {
        val assets = mutableListOf<String>()
        obj.optJSONArray("assets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val a = arr.optString(i)
                if (a.isNotBlank()) assets.add(a)
            }
        }
        return assets
    }

    private fun handleGrabStart(obj: org.json.JSONObject) {
        if (pendingRenderedGrab == null) return
        grabAssembler.start(
            url = obj.optString("url"),
            title = obj.optString("title"),
            expectedLength = obj.optInt("length", -1),
            assets = parseAssets(obj)
        )
    }

    private fun handleGrabChunk(obj: org.json.JSONObject) {
        if (pendingRenderedGrab == null) return
        grabAssembler.chunk(obj.optInt("seq", -1), obj.optString("chunk"))
    }

    private fun handleGrabEnd(obj: org.json.JSONObject) {
        val callback = pendingRenderedGrab ?: run {
            grabAssembler.reset()
            return
        }
        pendingRenderedGrab = null
        pendingGrabToken = null
        callback(grabAssembler.finish(obj.optInt("total", -1)))
    }

    private fun handleGrabPageMessage(obj: org.json.JSONObject) {
        val callback = pendingRenderedGrab
        pendingRenderedGrab = null
        pendingGrabToken = null
        grabAssembler.reset()
        if (callback == null) return
        val html = obj.optString("html")
        val ok = obj.optBoolean("ok", true)
        if (!ok || html.isBlank()) {
            val error = obj.optString("error").ifBlank { "Page returned no HTML" }
            callback(Result.failure(IllegalStateException(error)))
            return
        }
        callback(
            Result.success(
                RenderedPageSnapshot(
                    url = obj.optString("url"),
                    title = obj.optString("title"),
                    html = html,
                    assets = parseAssets(obj)
                )
            )
        )
    }

    /**
     * Asks the built-in capture extension to serialize the active page DOM after scripts ran.
     * The trigger is a WebExtension browser action click; the result comes back over native messaging.
     */
    fun requestRenderedPage(timeoutMs: Long = 20000L, onResult: (Result<RenderedPageSnapshot>) -> Unit) {
        requestRenderedPageInternal(Any(), timeoutMs, onResult)
    }

    private fun requestRenderedPageInternal(
        token: Any,
        timeoutMs: Long,
        onResult: (Result<RenderedPageSnapshot>) -> Unit
    ) {
        val action = captureAction
        if (action == null) {
            onResult(Result.failure(IllegalStateException("Page capture extension is not ready")))
            return
        }
        grabAssembler.reset()
        pendingRenderedGrab = onResult
        pendingGrabToken = token
        try {
            action.click()
        } catch (e: Exception) {
            if (pendingGrabToken === token) {
                pendingRenderedGrab = null
                pendingGrabToken = null
                onResult(Result.failure(e))
            }
            return
        }
        scope.launch {
            delay(timeoutMs)
            if (pendingGrabToken === token) {
                pendingRenderedGrab = null
                pendingGrabToken = null
                grabAssembler.reset()
                onResult(Result.failure(IllegalStateException("Page capture timed out")))
            }
        }
    }

    /** Clears any pending page capture so late extension messages are ignored. */
    fun cancelRenderedGrab() {
        pendingRenderedGrab = null
        pendingGrabToken = null
        grabAssembler.reset()
    }

    suspend fun captureRenderedPage(timeoutMs: Long = 20000L): Result<RenderedPageSnapshot> =
        suspendCancellableCoroutine { cont ->
            val token = Any()
            requestRenderedPageInternal(token, timeoutMs) { res ->
                if (cont.isActive) cont.resume(res)
            }
            cont.invokeOnCancellation {
                if (pendingGrabToken === token) {
                    pendingRenderedGrab = null
                    pendingGrabToken = null
                    grabAssembler.reset()
                }
            }
        }

    fun loadInActiveTab(url: String) {
        val activeId = _state.value.activeTabId ?: return
        val session = sessions[activeId] ?: return
        if (url.isNotBlank()) {
            updateTab(activeId) {
                it.copy(
                    url = url,
                    isLoading = url != "about:blank",
                    progress = if (url == "about:blank") 0 else 10,
                    lastErrorCategory = null,
                    lastErrorCode = null
                )
            }
        }
        session.loadUri(url)
    }

    /** Loads a URL in the active tab and waits until GeckoView reports the page stop. */
    suspend fun loadActiveTabAndWait(url: String, timeoutMs: Long = 20000L): Boolean =
        withContext(Dispatchers.Main.immediate) {
            val tabId = _state.value.activeTabId ?: return@withContext false
            val session = sessions[tabId] ?: return@withContext false
            val deferred = CompletableDeferred<Boolean>()
            synchronized(pageLoadWaiters) {
                pageLoadWaiters.getOrPut(tabId) { mutableListOf() }.add(deferred)
            }
            val previousSuppress = suppressHistoryRecording
            suppressHistoryRecording = true
            try {
                session.loadUri(url)
                withTimeoutOrNull(timeoutMs) { deferred.await() } ?: false
            } finally {
                suppressHistoryRecording = previousSuppress
                synchronized(pageLoadWaiters) {
                    pageLoadWaiters[tabId]?.remove(deferred)
                }
            }
        }

    /** Loads a linked page in the active tab, lets scripts run, then returns its rendered DOM. */
    suspend fun loadAndCaptureRenderedPage(
        url: String,
        loadTimeoutMs: Long = 20000L,
        settleMs: Long = 350L,
        captureTimeoutMs: Long = 20000L
    ): Result<RenderedPageSnapshot> = withContext(Dispatchers.Main.immediate) {
        val loaded = loadActiveTabAndWait(url, loadTimeoutMs)
        if (!loaded) return@withContext Result.failure(IllegalStateException("Page load failed: $url"))
        delay(settleMs)
        captureRenderedPage(captureTimeoutMs)
    }

    fun newTab(
        url: String = "about:blank",
        isPrivate: Boolean = false,
        groupName: String? = null,
        groupColor: TabGroupColor? = null,
        sessionStateJson: String? = null,
        pinned: Boolean = false
    ): String {
        val id = UUID.randomUUID().toString()
        createSessionTab(
            id = id,
            url = url,
            title = if (isPrivate) "Private Tab" else "New Tab",
            isPrivate = isPrivate,
            groupName = groupName,
            groupColor = groupColor,
            sessionStateJson = sessionStateJson,
            pinned = pinned
        )
        if (sessionStateJson.isNullOrBlank() && url.isNotBlank() && url != "about:blank") {
            sessions[id]?.loadUri(url)
        }
        selectTab(id)
        persistSession()
        return id
    }

    private fun createPendingSessionTab(url: String, isPrivate: Boolean): GeckoSession {
        val id = UUID.randomUUID().toString()
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(_state.value.settings.trackingProtectionEnabled)
            .build()
        val session = GeckoSession(settings)
        attachDelegates(id, session, isPrivate)
        sessions[id] = session
        val tab = TabUiState(
            id = id,
            url = url,
            title = if (isPrivate) "Private tab" else "New tab",
            isPrivate = isPrivate
        )
        _state.update { s ->
            s.copy(
                tabs = appendTabIfAbsent(s.tabs, tab),
                activeTabId = id
            )
        }
        return session
    }

    private fun createSessionTab(
        id: String,
        url: String,
        title: String,
        isPrivate: Boolean,
        desktopMode: Boolean = false,
        groupName: String? = null,
        groupColor: TabGroupColor? = null,
        sessionStateJson: String? = null,
        pinned: Boolean = false
    ) {
        val settings = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(isTrackingProtectionEnabledForUrl(url, isPrivate))
            .userAgentMode(
                if (desktopMode) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
                else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            )
            .viewportMode(
                if (desktopMode) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
                else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
            )
            .build()

        val session = GeckoSession(settings)
        attachDelegates(id, session, isPrivate)
        session.open(runtime)
        onSessionCreated(session)
        val restored = if (!sessionStateJson.isNullOrBlank()) {
            GeckoSession.SessionState.fromString(sessionStateJson)?.also { session.restoreState(it) }
        } else null
        if (restored == null && url.isNotBlank() && url != "about:blank") {
            session.loadUri(url)
        }
        sessions[id] = session
        val tab = TabUiState(
            id = id,
            url = url,
            title = title,
            isPrivate = isPrivate,
            desktopMode = desktopMode,
            groupName = groupName,
            groupColor = groupColor,
            pinned = pinned
        )
        _state.update { s ->
            // Restored tabs already have a placeholder entry. Opening their session must
            // not append a second entry with the same id.
            s.copy(tabs = appendTabIfAbsent(s.tabs, tab))
        }
    }

    private fun attachDelegates(tabId: String, session: GeckoSession, isPrivate: Boolean) {
        session.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onHistoryStateChange(
                session: GeckoSession,
                history: GeckoSession.HistoryDelegate.HistoryList
            ) {
                val serialized = (history as? GeckoSession.SessionState)?.toString() ?: return
                if (isPrivate) return
                savedSessionStates[tabId] = serialized
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> {
                val uri = Uri.parse(request.uri)
                if (isAddonsMozillaOrg(uri.host) &&
                    uri.path?.endsWith(".xpi", ignoreCase = true) == true
                ) {
                    onInstallXpiUrl(uri)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                val scheme = uri.scheme?.lowercase()
                if (scheme == "magnet") {
                    onExternalMagnet(request.uri, isPrivate)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                if (scheme != null && scheme !in INTERNAL_SCHEMES) {
                    if (isAllowedExternalScheme(scheme)) {
                        _state.update { it.copy(pendingExternalLink = request.uri) }
                    }
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                return GeckoResult.fromValue(AllowOrDeny.ALLOW)
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                val cleanUrl = url ?: return
                updateTab(tabId) { it.copy(url = cleanUrl, lastErrorCategory = null, lastErrorCode = null) }
                session.settings.useTrackingProtection = isTrackingProtectionEnabledForUrl(cleanUrl, isPrivate)
                if (tabId == _state.value.activeTabId) {
                    applyEffectiveZoomForTab(_state.value.tabs.firstOrNull { it.id == tabId })
                }
                if (!isPrivate && cleanUrl.startsWith("http") && !suppressHistoryRecording) {
                    recordHistory(cleanUrl, _state.value.tabs.firstOrNull { it.id == tabId }?.title ?: cleanUrl)
                }
                if (cleanUrl.startsWith("http")) {
                    fetchFaviconForUrl(cleanUrl, isPrivate)
                }
                persistSession()
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                updateTab(tabId) { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                updateTab(tabId) { it.copy(canGoForward = canGoForward) }
            }

            override fun onNewSession(session: GeckoSession, uri: String): GeckoResult<GeckoSession> {
                // GeckoView requires an UNOPENED GeckoSession from onNewSession; GeckoView opens & loads it.
                val pending = createPendingSessionTab(url = uri, isPrivate = isPrivate)
                return GeckoResult.fromValue(pending)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                updateTab(tabId) {
                    it.copy(lastErrorCategory = error.category, lastErrorCode = error.code)
                }
                return null
            }
        }

        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                updateTab(tabId) {
                    it.copy(
                        url = if (url.isNotBlank()) url else it.url,
                        isLoading = true,
                        progress = 10,
                        lastErrorCategory = null,
                        lastErrorCode = null
                    )
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                updateTab(tabId) { it.copy(progress = progress, isLoading = progress in 1..99) }
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                updateTab(tabId) { it.copy(isLoading = false, progress = 100) }
                _state.value.tabs.firstOrNull { it.id == tabId }?.let { tab ->
                    if (tab.url.startsWith("http")) fetchFaviconForUrl(tab.url, tab.isPrivate)
                }
                val waiters = synchronized(pageLoadWaiters) { pageLoadWaiters.remove(tabId) }
                waiters?.forEach { it.complete(success) }
                persistSession()
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onContextMenu(
                session: GeckoSession,
                screenX: Int,
                screenY: Int,
                element: GeckoSession.ContentDelegate.ContextElement
            ) {
                _state.update {
                    it.copy(
                        contextMenu = PageContextElement(
                            linkUri = (element.linkUri ?: "").toString(),
                            srcUri = (element.srcUri ?: "").toString(),
                            title = (element.title ?: "").toString(),
                            altText = (element.altText ?: "").toString(),
                            linkText = (element.linkText ?: "").toString(),
                            baseUri = (element.baseUri ?: "").toString(),
                            type = element.type
                        )
                    )
                }
            }

            override fun onTitleChange(session: GeckoSession, title: String?) {
                val cleanTitle = title?.takeIf { it.isNotBlank() } ?: return
                updateTab(tabId) { it.copy(title = cleanTitle) }
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                _state.update { it.copy(isFullscreen = fullScreen) }
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val uri = response.uri
                if (uri.startsWith("magnet:", ignoreCase = true)) {
                    onExternalMagnet(uri, isPrivate)
                    return
                }
                val contentLength = response.headers["Content-Length"]?.toLongOrNull() ?: -1L
                val disposition = response.headers["Content-Disposition"].orEmpty()
                val suggested = Regex("""filename\*?=(?:UTF-8''|")?([^";]+)""", RegexOption.IGNORE_CASE)
                    .find(disposition)?.groupValues?.getOrNull(1)?.trim().orEmpty()
                val safeName = if (suggested.isNotBlank()) DownloadCategories.safeSuggestedFilename(suggested) else ""
                onExternalDownload(
                    DownloadRequest(
                        url = uri,
                        pageTitle = safeName,
                        expectedTotalBytes = contentLength,
                        isPrivateTab = isPrivate
                    )
                )
            }
        }

        session.translationsSessionDelegate = object : org.mozilla.geckoview.TranslationsController.SessionTranslation.Delegate {
            override fun onTranslationStateChange(
                session: GeckoSession,
                translationState: org.mozilla.geckoview.TranslationsController.SessionTranslation.TranslationState?
            ) {
                translationState?.detectedLanguages?.let { detected ->
                    detectedLanguages[tabId] = detected
                }
            }
        }

        session.mediaSessionDelegate = object : MediaSession.Delegate {
            override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
                _state.update { it.copy(hasActiveMedia = true) }
            }

            override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
                _state.update { it.copy(hasActiveMedia = false) }
            }
        }

        session.autofillDelegate = object : Autofill.Delegate {
            override fun onSessionStart(session: GeckoSession) {
                // Handled by Android AutofillManager + local KeystoreVault UI
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<out String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                val perms = permissions?.map { it }?.toTypedArray() ?: emptyArray()
                onRequestAndroidPermissions(perms) { granted ->
                    if (granted) callback.grant() else callback.reject()
                }
            }

            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int> {
                val host = Uri.parse(perm.uri).host ?: perm.uri
                if (perm.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE ||
                    perm.permission == GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE
                ) {
                    val block = siteSettingFor(host)?.blockAutoplay ?: _state.value.settings.blockAutoplay
                    return GeckoResult.fromValue(
                        if (block) GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                        else GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                    )
                }

                val result = GeckoResult<Int>()
                val label = when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> "location"
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> "notifications"
                    GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> "protected media"
                    else -> "site permission"
                }
                _state.update {
                    it.copy(
                        pendingPermission = PendingPermissionPrompt("Allow $host to access $label?") { allow ->
                            _state.update { s -> s.copy(pendingPermission = null) }
                            result.complete(
                                if (allow) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                                else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                            )
                        }
                    )
                }
                return result
            }
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val multiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
                onRequestFileUpload(prompt.mimeTypes, multiple) { uris ->
                    if (uris == null || uris.isEmpty()) {
                        result.complete(prompt.dismiss())
                    } else if (multiple) {
                        result.complete(prompt.confirm(appContext, uris))
                    } else {
                        result.complete(prompt.confirm(appContext, uris.first()))
                    }
                }
                return result
            }
        }
    }

    fun selectTab(id: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return
        applyEffectiveZoomForTab(tab)
        if (tab.isUnloaded || !sessions.containsKey(id)) {
            createSessionTab(
                id = tab.id,
                url = tab.url,
                title = tab.title,
                isPrivate = tab.isPrivate,
                desktopMode = tab.desktopMode,
                groupName = tab.groupName,
                groupColor = tab.groupColor,
                sessionStateJson = savedSessionStates[tab.id],
                pinned = tab.pinned
            )
            updateTab(id) { it.copy(isUnloaded = false, lastActiveAtMs = System.currentTimeMillis()) }
        } else {
            updateTab(id) { it.copy(lastActiveAtMs = System.currentTimeMillis()) }
        }
        sessions.forEach { (tabId, session) -> session.setActive(tabId == id) }
        _state.update { it.copy(activeTabId = id, isFullscreen = false) }
        persistSession()
    }

    fun switchAdjacentTab(delta: Int) {
        val tabs = _state.value.tabs
        if (tabs.size < 2) return
        val idx = tabs.indexOfFirst { it.id == _state.value.activeTabId }
        if (idx < 0) return
        val next = (idx + delta).coerceIn(0, tabs.lastIndex)
        if (next != idx) selectTab(tabs[next].id)
    }

    fun setTabPreview(tabId: String, bitmap: Bitmap?) {
        val isPrivate = _state.value.tabs.firstOrNull { it.id == tabId }?.isPrivate == true
        if (bitmap == null) {
            TabThumbnailCache.evict(tabId)
        } else {
            TabThumbnailCache.put(tabId, bitmap, isPrivate = isPrivate)
        }
        _state.update { s ->
            s.copy(tabPreviews = TabThumbnailCache.snapshot())
        }
    }

    /**
     * Refreshes preview snapshot from the in-memory LRU cache without recycling shared bitmaps.
     */
    fun clearTabPreviews() {
        // Keep thumbnails cached in TabThumbnailCache; only clear private entries if no private tabs exist.
        if (_state.value.tabs.none { it.isPrivate }) {
            TabThumbnailCache.clearPrivate()
        }
    }

    fun assignTabGroup(tabId: String, groupName: String?, groupColor: TabGroupColor? = null) {
        updateTab(tabId) {
            val cleanName = groupName?.takeIf { g -> g.isNotBlank() }
            it.copy(
                groupName = cleanName,
                groupColor = if (cleanName == null) null else (groupColor ?: it.groupColor ?: TabGroupColor.BLUE)
            )
        }
        persistSession()
    }

    /** Moves a tab by [offset] positions among tabs of the same public/private mode. */
    fun moveTab(id: String, offset: Int) {
        if (offset == 0) return
        var changed = false
        _state.update { s ->
            val updated = reorderTabByOffset(s.tabs, id, offset)
            changed = updated != s.tabs
            if (changed) s.copy(tabs = updated) else s
        }
        if (changed) persistSession()
    }

    fun closeTab(id: String) {
        closeTabs(setOf(id))
    }

    fun closeTabs(ids: Set<String>) {
        if (ids.isEmpty()) return
        val closing = _state.value.tabs.filter { it.id in ids }
        if (closing.isEmpty()) return
        val cachedStates = closing.associate { it.id to savedSessionStates.remove(it.id) }
        closing.forEach { sessions.remove(it.id)?.close() }
        TabThumbnailCache.evictAll(ids)
        _state.update { s ->
            val remaining = s.tabs.filterNot { it.id in ids }
            if (remaining.none { it.isPrivate }) {
                TabThumbnailCache.clearPrivate()
                FaviconCache.clearPrivate()
            }
            val clearedPrivateZoom = if (remaining.none { it.isPrivate }) emptyMap() else s.privateHostZoom
            val clearedPrivateExempt = if (remaining.none { it.isPrivate }) emptySet() else s.privateTrackingExemptHosts
            val nextActive = if (s.activeTabId in ids) remaining.lastOrNull()?.id else s.activeTabId
            val updatedPreviews = TabThumbnailCache.snapshot()
            val newlyClosed = closing
                .filter { !it.isPrivate && it.url != "about:blank" }
                .map { tab ->
                    SavedTab(
                        id = tab.id,
                        url = tab.url,
                        title = tab.title,
                        desktopMode = tab.desktopMode,
                        groupName = tab.groupName,
                        groupColor = tab.groupColor,
                        pinned = tab.pinned,
                        sessionStateJson = cachedStates[tab.id]
                    )
                }
            val closedList = (newlyClosed + s.recentlyClosed).take(20)
            s.copy(
                tabs = remaining,
                activeTabId = nextActive,
                recentlyClosed = closedList,
                tabPreviews = updatedPreviews,
                favicons = FaviconCache.snapshot(),
                privateHostZoom = clearedPrivateZoom,
                privateTrackingExemptHosts = clearedPrivateExempt
            )
        }
        if (_state.value.tabs.isEmpty()) {
            newTab()
        } else {
            _state.value.activeTabId?.let { selectTab(it) }
            persistSession()
        }
    }

    fun duplicateTab(id: String): String? {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return null
        return newTab(
            url = tab.url,
            isPrivate = tab.isPrivate,
            groupName = tab.groupName,
            groupColor = tab.groupColor,
            sessionStateJson = savedSessionStates[id],
            pinned = tab.pinned
        )
    }

    fun toggleTabPinned(id: String) {
        updateTab(id) { it.copy(pinned = !it.pinned) }
        persistSession()
    }

    fun clearContextMenu() {
        _state.update { it.copy(contextMenu = null) }
    }

    fun reopenClosedTab(saved: SavedTab) {
        _state.update { it.copy(recentlyClosed = it.recentlyClosed.filterNot { it.id == saved.id }) }
        newTab(
            url = saved.url,
            isPrivate = false,
            groupName = saved.groupName,
            groupColor = saved.groupColor,
            sessionStateJson = saved.sessionStateJson,
            pinned = saved.pinned
        )
    }

    fun closeSession(session: GeckoSession) {
        val id = sessions.entries.firstOrNull { it.value === session }?.key ?: return
        closeTab(id)
    }

    fun bindAllSessions(block: (GeckoSession) -> Unit) {
        sessions.values.forEach(block)
    }

    fun reopenLastClosedTab() {
        val last = _state.value.recentlyClosed.firstOrNull() ?: return
        reopenClosedTab(last)
    }

    fun unloadInactiveTabs() {
        val activeId = _state.value.activeTabId
        _state.value.tabs
            .filter { it.id != activeId && !it.isUnloaded && !it.isPrivate }
            .forEach { tab ->
                sessions[tab.id]?.flushSessionState()
                sessions.remove(tab.id)?.close()
                updateTab(tab.id) { it.copy(isUnloaded = true) }
            }
    }

    fun respondExternalLink(allow: Boolean) {
        val link = _state.value.pendingExternalLink ?: return
        _state.update { it.copy(pendingExternalLink = null) }
        if (allow) onOpenExternalLink(link)
    }

    fun requestExternalLink(uri: String) {
        if (isAllowedExternalScheme(Uri.parse(uri).scheme?.lowercase().orEmpty())) {
            _state.update { it.copy(pendingExternalLink = uri) }
        }
    }

    fun handleMagnet(url: String, isPrivate: Boolean = false) {
        if (url.startsWith("magnet:", ignoreCase = true)) onExternalMagnet(url, isPrivate)
    }

    fun requestAddressBarFocus() {
        _state.update { it.copy(focusAddressBar = true) }
    }

    fun clearAddressBarFocus() {
        _state.update { it.copy(focusAddressBar = false) }
    }

    fun unlockPrivateTabs() {
        _state.update { it.copy(privateTabsUnlocked = true) }
    }

    fun loadInput(input: String) {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return
        if (trimmed.startsWith("magnet:", ignoreCase = true)) {
            val activeIsPrivate = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId }?.isPrivate == true
            onExternalMagnet(trimmed, activeIsPrivate)
            clearSuggestions()
            return
        }
        val targetUrl = resolveInputToUrl(trimmed, _state.value.settings.searchEngineTemplate)
        val activeId = _state.value.activeTabId
        if (activeId != null) {
            updateTab(activeId) {
                it.copy(
                    url = targetUrl,
                    isLoading = targetUrl != "about:blank",
                    progress = if (targetUrl == "about:blank") 0 else 10,
                    lastErrorCategory = null,
                    lastErrorCode = null
                )
            }
            sessions[activeId]?.loadUri(targetUrl)
        }
        clearSuggestions()
    }

    fun goBack(): Boolean {
        val tab = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId } ?: return false
        if (!tab.canGoBack) return false
        getActiveSession()?.goBack()
        return true
    }

    fun goForward() = getActiveSession()?.goForward()
    fun reload() = getActiveSession()?.reload()
    fun stop() = getActiveSession()?.stop()

    fun toggleFullscreen() {
        _state.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun toggleDesktopMode() {
        val activeId = _state.value.activeTabId ?: return
        val current = _state.value.tabs.firstOrNull { it.id == activeId } ?: return
        val next = !current.desktopMode
        sessions[activeId]?.settings?.let { sessionSettings ->
            sessionSettings.userAgentMode =
                if (next) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
            sessionSettings.viewportMode =
                if (next) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
        updateTab(activeId) { it.copy(desktopMode = next) }
        sessions[activeId]?.reload()
        persistSession()
    }

    fun findInPage(query: String) {
        val session = getActiveSession() ?: return
        if (query.isBlank()) {
            session.finder.clear()
            _state.update { it.copy(findMatchCount = 0, findCurrentIndex = 0) }
            return
        }
        session.finder.find(query, 0).accept { res ->
            _state.update { it.copy(findMatchCount = res?.total ?: 0, findCurrentIndex = res?.current ?: 0) }
        }
    }

    fun findNext(forward: Boolean) {
        val flags = if (forward) 0 else GeckoSession.FINDER_FIND_BACKWARDS
        getActiveSession()?.finder?.find(null, flags)?.accept { res ->
            _state.update { it.copy(findMatchCount = res?.total ?: 0, findCurrentIndex = res?.current ?: 0) }
        }
    }

    fun clearFind() {
        getActiveSession()?.finder?.clear()
        _state.update { it.copy(findMatchCount = 0, findCurrentIndex = 0) }
    }

    /** In-app fetches use the download network policy: proxy, DoH and SSRF blocking. */
    private fun buildPolicyHttpClient(): OkHttpClient {
        val settings = _state.value.settings
        return DownloadHttpClients.build(
            proxyUrl = settings.proxyUrl,
            dohUrl = settings.downloadDohUrl(),
            allowPrivateNetworkRedirects = false
        )
    }

    fun openReaderMode() {
        val tab = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId } ?: return
        if (!tab.url.startsWith("http")) {
            showToast("Reader view works on web pages only")
            return
        }
        val url = tab.url
        showToast("Opening reader view…")
        scope.launch {
            val extracted = withContext(Dispatchers.IO) {
                val client = buildPolicyHttpClient()
                try {
                    runCatching {
                        client.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                            if (!resp.isSuccessful) error("HTTP ${resp.code}")
                            ReaderExtractor.extract(resp.body.string(), tab.title)
                        }
                    }.getOrNull()
                } finally {
                    DownloadHttpClients.shutdown(client)
                }
            }
            if (extracted == null || extracted.paragraphs.isEmpty()) {
                showToast("Reader view could not extract text from this page")
                return@launch
            }
            _state.update {
                it.copy(
                    readerArticle = ReaderArticle(
                        title = extracted.title.ifBlank { tab.title },
                        paragraphs = extracted.paragraphs
                    )
                )
            }
        }
    }

    fun closeReaderMode() {
        _state.update { it.copy(readerArticle = null) }
    }

    private val detectedLanguages = mutableMapOf<String, org.mozilla.geckoview.TranslationsController.SessionTranslation.DetectedLanguages>()

    fun translateCurrentPage(targetLang: String = java.util.Locale.getDefault().language.ifBlank { "en" }) {
        val tabId = _state.value.activeTabId ?: return
        val session = getActiveSession() ?: return
        val detected = detectedLanguages[tabId]
        val fromLang = detected?.docLangTag?.takeIf { it.isNotBlank() }
        if (fromLang == null) {
            showToast("Page language not detected yet — wait for the page to finish loading.")
            return
        }
        if (detected.isDocLangTagSupported == false) {
            showToast("On-device translation does not support '$fromLang' yet.")
            return
        }
        if (fromLang.equals(targetLang, ignoreCase = true) || fromLang.substringBefore('-').equals(targetLang.substringBefore('-'), ignoreCase = true)) {
            showToast("This page is already in $targetLang.")
            return
        }
        showToast("Translating $fromLang → $targetLang…")
        session.sessionTranslation?.translate(fromLang, targetLang, null)?.accept(
            { showToast("Translated page to $targetLang") },
            { err -> showToast("Translation failed: ${err?.message ?: "model unavailable"}") }
        ) ?: showToast("On-device translation is unavailable on this device.")
    }

    fun saveCurrentPageAsPdf(destFile: File) {
        val session = getActiveSession() ?: return
        session.saveAsPdf().accept(
            { stream ->
                scope.launch(Dispatchers.IO) {
                    runCatching {
                        stream?.use { input -> destFile.outputStream().use { input.copyTo(it) } }
                    }.onSuccess { showToast("Saved PDF: ${destFile.name}") }
                }
            },
            { showToast("Failed to save PDF") }
        )
    }

    fun printCurrentPage(printManager: PrintManager) {
        val session = getActiveSession() ?: return
        val tab = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId } ?: return
        session.saveAsPdf().accept(
            { stream ->
                val tmpPdf = File(appContext.cacheDir, "print_preview.pdf")
                scope.launch(Dispatchers.IO) {
                    stream?.use { input -> tmpPdf.outputStream().use { input.copyTo(it) } }
                    withContext(Dispatchers.Main) {
                        val adapter = org.skink.browser.features.PdfFilePrintAdapter(tmpPdf, tab.title)
                        printManager.print(tab.title, adapter, null)
                    }
                }
            },
            { showToast("Print failed") }
        )
    }

    fun addToReadingList(saveOffline: Boolean = false) {
        val tab = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId } ?: return
        if (!tab.url.startsWith("http")) return
        val offlineFile = if (saveOffline) "page_${tab.url.hashCode()}.html" else null
        if (offlineFile != null) {
            scope.launch(Dispatchers.IO) {
                val client = buildPolicyHttpClient()
                try {
                    runCatching {
                        client.newCall(Request.Builder().url(tab.url).build()).execute().use { resp ->
                            resp.body.string().let { html ->
                                File(storage.offlineDir, offlineFile).writeText(html)
                            }
                        }
                    }.getOrNull()
                } finally {
                    DownloadHttpClients.shutdown(client)
                }
            }
        }
        _state.update { s ->
            val updated = (listOf(ReadingListEntry(tab.url, tab.title, offlineFile)) +
                s.readingList.filterNot { it.url == tab.url })
            storage.saveReadingList(updated)
            s.copy(readingList = updated)
        }
        showToast(if (saveOffline) "Saved for offline reading" else "Added to reading list")
    }

    fun pinCurrentSiteToHomeScreen() {
        val tab = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId } ?: return
        if (!tab.url.startsWith("http")) return
        val launchIntent = android.content.Intent(appContext, MainActivity::class.java).apply {
            action = android.content.Intent.ACTION_VIEW
            data = Uri.parse(tab.url)
        }
        val shortcut = ShortcutInfoCompat.Builder(appContext, "site_${tab.url.hashCode()}")
            .setShortLabel(tab.title.take(24))
            .setIcon(IconCompat.createWithResource(appContext, R.drawable.ic_launcher_foreground))
            .setIntent(launchIntent)
            .build()
        ShortcutManagerCompat.requestPinShortcut(appContext, shortcut, null)
    }

    fun clearAllBrowsingData() {
        runtime.storageController.clearData(StorageController.ClearFlags.ALL)
        storage.saveHistory(emptyList())
        _state.update { it.copy(history = emptyList()) }
        showToast("Browsing data cleared")
    }

    fun removeFromReadingList(url: String) {
        _state.update { s ->
            val removed = s.readingList.firstOrNull { it.url == url }
            removed?.offlineFileName?.let { name -> File(storage.offlineDir, name).delete() }
            val updated = s.readingList.filterNot { it.url == url }
            storage.saveReadingList(updated)
            s.copy(readingList = updated)
        }
    }

    fun toggleBookmarkCurrent() {
        val tab = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId } ?: return
        if (tab.url == "about:blank") return
        _state.update { s ->
            val exists = s.bookmarks.any { it.url == tab.url }
            val updated = if (exists) s.bookmarks.filterNot { it.url == tab.url }
            else listOf(BookmarkEntry(tab.url, tab.title)) + s.bookmarks
            storage.saveBookmarks(updated)
            s.copy(bookmarks = updated)
        }
    }

    fun importBookmarks(items: List<BookmarkEntry>) {
        _state.update { s ->
            val merged = (items + s.bookmarks).distinctBy { it.url }
            storage.saveBookmarks(merged)
            s.copy(bookmarks = merged)
        }
    }

    fun importCredentials(items: List<SavedCredential>) {
        _state.update { s ->
            val merged = (items + s.vault.credentials).distinctBy { "${it.origin}|${it.username}" }
            val newVault = s.vault.copy(credentials = merged)
            vault.save(newVault)
            s.copy(vault = newVault)
        }
    }

    fun addCredential(origin: String, username: String, password: String) {
        val item = SavedCredential(UUID.randomUUID().toString(), origin, username, password)
        importCredentials(listOf(item))
    }

    fun removeBookmark(url: String) {
        _state.update { s ->
            val updated = s.bookmarks.filterNot { it.url == url }
            storage.saveBookmarks(updated)
            s.copy(bookmarks = updated)
        }
    }

    fun removeHistory(url: String) {
        _state.update { s ->
            val updated = s.history.filterNot { it.url == url }
            storage.saveHistory(updated)
            s.copy(history = updated)
        }
    }

    fun clearHistory() {
        storage.saveHistory(emptyList())
        _state.update { it.copy(history = emptyList()) }
    }

    fun reloadStateFromStorage() {
        val loaded = _state.value.copy(
            bookmarks = storage.loadBookmarks(),
            history = storage.loadHistory(),
            readingList = storage.loadReadingList(),
            siteSettings = storage.loadSiteSettings(),
            settings = storage.loadSettings(),
            vault = vault.load()
        )
        _state.value = loaded
        sessions.values.forEach { it.settings.useTrackingProtection = loaded.settings.trackingProtectionEnabled }
        onRuntimeSettingsChanged(loaded.settings)
    }

    fun exportAllStateJson(): String = storage.exportAllStateJson()

    fun importAllStateJson(raw: String): Boolean = runCatching {
        storage.importAllStateJson(raw)
        reloadStateFromStorage()
        true
    }.getOrDefault(false)

    fun updateSettings(transform: (BrowserSettings) -> BrowserSettings) {
        val updated = transform(_state.value.settings)
        storage.saveSettings(updated)
        sessions.forEach { (id, session) ->
            val tab = _state.value.tabs.firstOrNull { it.id == id }
            session.settings.useTrackingProtection = isTrackingProtectionEnabledForTab(tab)
        }
        onRuntimeSettingsChanged(updated)
        _state.update { it.copy(settings = updated) }
    }

    fun fetchSearchSuggestions(query: String) {
        suggestionJob?.cancel()
        val activeTab = _state.value.tabs.firstOrNull { it.id == _state.value.activeTabId }
        if (!_state.value.settings.searchSuggestionsEnabled ||
            activeTab?.isPrivate == true ||
            query.isBlank() ||
            query.contains('.') ||
            query.startsWith("http")
        ) {
            clearSuggestions()
            return
        }
        suggestionJob = scope.launch {
            delay(180)
            val results = withContext(Dispatchers.IO) {
                val client = buildPolicyHttpClient()
                try {
                    runCatching {
                        val encoded = URLEncoder.encode(query, "UTF-8")
                        val req = Request.Builder()
                            .url("https://duckduckgo.com/ac/?q=$encoded&type=list")
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) return@use emptyList()
                            val body = resp.body.string()
                            val arr = json.parseToJsonElement(body).jsonArray
                            if (arr.size >= 2) arr[1].jsonArray.map { it.jsonPrimitive.content }.take(5)
                            else emptyList()
                        }
                    }.getOrDefault(emptyList())
                } finally {
                    DownloadHttpClients.shutdown(client)
                }
            }
            _state.update { it.copy(suggestions = results) }
        }
    }

    fun clearSuggestions() {
        suggestionJob?.cancel()
        _state.update { it.copy(suggestions = emptyList()) }
    }

    fun showToast(msg: String) {
        _state.update { it.copy(toastMessage = msg) }
    }

    fun clearToast() {
        _state.update { it.copy(toastMessage = null) }
    }

    fun persistSession() {
        val savedTabs = _state.value.tabs
            .filterNot { it.isPrivate }
            .map { tab ->
                SavedTab(
                    id = tab.id,
                    url = tab.url,
                    title = tab.title,
                    isPrivate = false,
                    desktopMode = tab.desktopMode,
                    groupName = tab.groupName,
                    groupColor = tab.groupColor,
                    pinned = tab.pinned,
                    lastActiveAtMs = tab.lastActiveAtMs,
                    sessionStateJson = savedSessionStates[tab.id]
                )
            }
        storage.saveSession(SavedSession(savedTabs, _state.value.activeTabId, _state.value.recentlyClosed))
    }

    private fun siteSettingFor(host: String): SiteSettingEntry? =
        _state.value.siteSettings.firstOrNull { it.host.equals(host, ignoreCase = true) }

    fun isTrackingProtectionEnabledForUrl(url: String, isPrivate: Boolean): Boolean {
        val s = _state.value
        val globalOn = s.settings.effectiveTrackingProtectionLevel() != org.skink.browser.data.TrackingProtectionLevel.OFF
        if (!globalOn) return false
        val host = hostFromUrl(url) ?: return true
        return if (isPrivate) {
            host !in s.privateTrackingExemptHosts
        } else {
            siteSettingFor(host)?.trackingProtection ?: true
        }
    }

    fun isTrackingProtectionEnabledForTab(tab: TabUiState?): Boolean {
        if (tab == null) {
            return _state.value.settings.effectiveTrackingProtectionLevel() != org.skink.browser.data.TrackingProtectionLevel.OFF
        }
        return isTrackingProtectionEnabledForUrl(tab.url, tab.isPrivate)
    }

    fun setTrackingProtectionForTabHost(tab: TabUiState?, enabled: Boolean) {
        if (tab == null) return
        val host = hostFromUrl(tab.url) ?: return
        if (tab.isPrivate) {
            // Private per-host exceptions stay strictly in memory and are cleared when the last private tab closes.
            _state.update { s ->
                val next = if (enabled) s.privateTrackingExemptHosts - host else s.privateTrackingExemptHosts + host
                s.copy(privateTrackingExemptHosts = next)
            }
        } else {
            _state.update { s ->
                val existing = s.siteSettings.firstOrNull { it.host.equals(host, ignoreCase = true) }
                val updatedEntry = (existing ?: SiteSettingEntry(host = host)).copy(trackingProtection = enabled)
                val updatedList = s.siteSettings.filterNot { it.host.equals(host, ignoreCase = true) } + updatedEntry
                storage.saveSiteSettings(updatedList)
                s.copy(siteSettings = updatedList)
            }
        }
        sessions[tab.id]?.let { session ->
            session.settings.useTrackingProtection = enabled
            session.reload()
        }
    }

    fun zoomPercentForTab(tab: TabUiState?): Int {
        val s = _state.value
        val fallback = s.settings.textScalePercent.coerceIn(MIN_ZOOM_PERCENT, MAX_ZOOM_PERCENT)
        if (tab == null) return fallback
        val host = hostFromUrl(tab.url) ?: return fallback
        return if (tab.isPrivate) {
            s.privateHostZoom[host] ?: fallback
        } else {
            siteSettingFor(host)?.zoomPercent ?: fallback
        }
    }

    fun setPageZoomPercent(tab: TabUiState?, percent: Int) {
        val clamped = clampZoomPercent(percent)
        val host = tab?.let { hostFromUrl(it.url) }
        if (tab == null || host == null) {
            updateSettings { it.copy(textScalePercent = clamped) }
            runtime.settings.fontSizeFactor = clamped / 100f
            return
        }
        if (tab.isPrivate) {
            // Private per-host zoom stays strictly in memory and is never persisted to disk.
            _state.update { s ->
                s.copy(privateHostZoom = s.privateHostZoom + (host to clamped))
            }
        } else {
            _state.update { s ->
                val existing = s.siteSettings.firstOrNull { it.host.equals(host, ignoreCase = true) }
                val updatedEntry = (existing ?: SiteSettingEntry(host = host)).copy(zoomPercent = clamped)
                val updatedList = s.siteSettings.filterNot { it.host.equals(host, ignoreCase = true) } + updatedEntry
                storage.saveSiteSettings(updatedList)
                s.copy(siteSettings = updatedList)
            }
        }
        runtime.settings.fontSizeFactor = clamped / 100f
    }

    private fun applyEffectiveZoomForTab(tab: TabUiState?) {
        val zoom = zoomPercentForTab(tab)
        runtime.settings.fontSizeFactor = zoom / 100f
    }

    private fun hostFromUrl(url: String): String? {
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return null
        }
        return runCatching { android.net.Uri.parse(url).host?.lowercase()?.takeIf { it.isNotBlank() } }.getOrNull()
    }

    fun fetchFaviconForUrl(url: String, isPrivate: Boolean, declaredIcons: List<String> = emptyList()) {
        val origin = FaviconCache.normalizeOrigin(url) ?: return
        val hasDeclared = declaredIcons.isNotEmpty()
        if (!FaviconCache.shouldFetch(origin, isPrivate, hasDeclaredIcons = hasDeclared)) return
        val candidates = FaviconCache.resolveCandidates(url, declaredIcons)
        if (candidates.isEmpty()) {
            FaviconCache.markFailed(origin)
            return
        }
        scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                // Normal mode checks on-disk cache first; private mode never touches disk.
                if (!isPrivate) {
                    FaviconCache.loadFromDisk(origin)?.let { return@withContext it }
                }
                val client = buildPolicyHttpClient().newBuilder()
                    .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
                try {
                    for (candidate in candidates) {
                        val decoded = runCatching {
                            val req = Request.Builder()
                                .url(candidate)
                                .header("Accept", "image/webp,image/png,image/x-icon,image/*;q=0.8")
                                .header("User-Agent", "Mozilla/5.0 (Android; Mobile; rv:162.0) Gecko/162.0 Firefox/162.0")
                                .header("Referer", "$origin/")
                                .build()
                            client.newCall(req).execute().use { resp ->
                                if (!resp.isSuccessful) return@use null
                                val body = resp.body
                                val contentLength = body.contentLength()
                                if (contentLength > FaviconCache.MAX_ICON_BYTES) return@use null
                                val stream = body.byteStream()
                                val buffer = java.io.ByteArrayOutputStream()
                                val chunk = ByteArray(4096)
                                var total = 0
                                while (true) {
                                    val read = stream.read(chunk)
                                    if (read == -1) break
                                    total += read
                                    if (total > FaviconCache.MAX_ICON_BYTES) return@use null
                                    buffer.write(chunk, 0, read)
                                }
                                FaviconCache.decodeSafely(buffer.toByteArray())
                            }
                        }.getOrNull()
                        if (decoded != null) return@withContext decoded
                    }
                    null
                } finally {
                    DownloadHttpClients.shutdown(client)
                }
            }
            if (bitmap != null) {
                FaviconCache.put(origin, bitmap, isPrivate)
                _state.update { it.copy(favicons = FaviconCache.snapshot()) }
            } else {
                FaviconCache.markFailed(origin)
            }
        }
    }

    private fun recordHistory(url: String, title: String) {
        _state.update { s ->
            val updated = (listOf(HistoryEntry(url, title)) + s.history.filterNot { it.url == url }).take(500)
            storage.saveHistory(updated)
            s.copy(history = updated)
        }
    }

    private fun updateTab(tabId: String, transform: (TabUiState) -> TabUiState) {
        _state.update { s ->
            s.copy(tabs = s.tabs.map { if (it.id == tabId) transform(it) else it })
        }
    }

    companion object {
        internal fun appendTabIfAbsent(tabs: List<TabUiState>, tab: TabUiState): List<TabUiState> =
            if (tabs.any { it.id == tab.id }) tabs else tabs + tab

        internal fun reorderTabByOffset(tabs: List<TabUiState>, id: String, offset: Int): List<TabUiState> {
            if (offset == 0) return tabs
            val tab = tabs.firstOrNull { it.id == id } ?: return tabs
            val indices = tabs.mapIndexedNotNull { index, item ->
                if (item.id == id || item.isPrivate == tab.isPrivate) index else null
            }
            val position = indices.indexOfFirst { tabs[it].id == id }
            if (position < 0) return tabs
            val targetPosition = (position + offset).coerceIn(0, indices.lastIndex)
            if (targetPosition == position) return tabs
            val fromIndex = indices[position]
            val toIndex = indices[targetPosition]
            val updated = tabs.toMutableList()
            if (targetPosition > position) {
                for (i in position until targetPosition) {
                    updated[indices[i]] = tabs[indices[i + 1]]
                }
            } else {
                for (i in position downTo targetPosition + 1) {
                    updated[indices[i]] = tabs[indices[i - 1]]
                }
            }
            updated[toIndex] = tab
            return updated
        }

        internal const val MAX_TAB_PREVIEWS = 8

        internal fun setTabPreview(
            previews: Map<String, Bitmap>,
            tabId: String,
            bitmap: Bitmap?
        ): Map<String, Bitmap> {
            if (bitmap == null) return previews - tabId
            val updated = previews.toMutableMap()
            updated.remove(tabId)
            updated[tabId] = bitmap
            while (updated.size > MAX_TAB_PREVIEWS) {
                val oldest = updated.keys.firstOrNull() ?: break
                updated.remove(oldest)
            }
            return updated
        }

        internal fun removeTabPreviews(previews: Map<String, Bitmap>, ids: Set<String>): Map<String, Bitmap> =
            previews - ids

        const val MIN_ZOOM_PERCENT = 50
        const val MAX_ZOOM_PERCENT = 200
        const val ZOOM_STEP_PERCENT = 5

        fun clampZoomPercent(percent: Int): Int {
            val coerced = percent.coerceIn(MIN_ZOOM_PERCENT, MAX_ZOOM_PERCENT)
            return ((coerced + (ZOOM_STEP_PERCENT / 2)) / ZOOM_STEP_PERCENT) * ZOOM_STEP_PERCENT
        }

        private val INTERNAL_SCHEMES = setOf(
            "http", "https", "about", "data", "blob", "file", "resource", "moz-extension", "javascript", "view-source", "jar"
        )
        private val ALLOWED_EXTERNAL_SCHEMES = setOf(
            "mailto", "tel", "sms", "smsto", "geo", "market", "intent", "whatsapp", "tg", "signal", "magnet"
        )

        fun isAllowedExternalScheme(scheme: String): Boolean = scheme.lowercase() in ALLOWED_EXTERNAL_SCHEMES

        /** True only for addons.mozilla.org and its subdomains, not lookalike hosts. */
        fun isAddonsMozillaOrg(host: String?): Boolean {
            val h = host?.lowercase() ?: return false
            return h == "addons.mozilla.org" || h.endsWith(".addons.mozilla.org")
        }

        fun resolveInputToUrl(input: String, searchTemplate: String): String {
            val trimmed = input.trim()
            val lower = trimmed.lowercase()
            if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("about:")) {
                return if (lower.startsWith("about:")) "about:" + trimmed.substring(6).trim().lowercase() else trimmed
            }
            if (lower.startsWith("skink://")) {
                return "about:" + trimmed.substring(8).trim().trimEnd('/').lowercase()
            }
            val looksLikeHost = !trimmed.contains(' ') && trimmed.contains('.')
            return if (looksLikeHost) {
                "https://$trimmed"
            } else {
                searchTemplate.replace("%s", URLEncoder.encode(trimmed, "UTF-8"))
            }
        }
    }
}
