package org.skink.browser.extensions

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

data class ExtensionItem(
    val id: String,
    val name: String,
    val version: String,
    val enabled: Boolean,
    val allowedInPrivate: Boolean,
    val optionsPageUrl: String?,
    val openOptionsInTab: Boolean,
    val developer: String = "",
    val description: String = "",
    val homepageUrl: String = "",
    val requiredPermissions: List<String> = emptyList(),
    val requiredOrigins: List<String> = emptyList(),
    val optionalPermissions: List<String> = emptyList(),
    val optionalOrigins: List<String> = emptyList(),
    val grantedOptionalPermissions: List<String> = emptyList(),
    val signedState: Int = 0,
    val temporary: Boolean = false,
    val icon: Bitmap? = null,
    val raw: WebExtension? = null
)

data class ExtensionActionItem(
    val extensionId: String,
    val title: String,
    val badgeText: String?,
    val icon: Bitmap? = null,
    val action: WebExtension.Action
)

data class PendingExtensionPrompt(
    val title: String,
    val permissions: List<String>,
    val extensionName: String = "",
    val version: String = "",
    val developer: String = "",
    val description: String = "",
    val requiredPermissions: List<String> = emptyList(),
    val optionalPermissions: List<String> = emptyList(),
    val requiredOrigins: List<String> = emptyList(),
    val optionalOrigins: List<String> = emptyList(),
    val dataCollectionPermissions: List<String> = emptyList(),
    val icon: Bitmap? = null,
    val onDecision: (Boolean) -> Unit
)

data class ExtensionIssue(
    val message: String,
    val extensionId: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class ExtensionUiState(
    val extensions: List<ExtensionItem> = emptyList(),
    val actions: List<ExtensionActionItem> = emptyList(),
    val pinnedIds: Set<String> = emptySet(),
    val pendingPrompt: PendingExtensionPrompt? = null,
    val activePopupSession: GeckoSession? = null,
    val activePopupTitle: String = "",
    val isInstalling: Boolean = false,
    val installStatusMessage: String? = null,
    val statusMessage: String? = null,
    val issues: List<ExtensionIssue> = emptyList()
)

/**
 * Manages GeckoView WebExtensions (MV2 & MV3): AMO/.xpi install, permission prompts,
 * toolbar actions, popups, options pages, private-mode toggles, enable/disable/remove,
 * and automatic updates.
 */
class ExtensionManager(
    private val runtime: GeckoRuntime,
    private val onOpenTab: (String) -> GeckoSession,
    private val onCloseTab: (GeckoSession) -> Unit,
    private val onBindAllSessions: (() -> Unit)? = null
) {
    private val controller: WebExtensionController = runtime.webExtensionController
    private val _state = MutableStateFlow(ExtensionUiState())
    val state: StateFlow<ExtensionUiState> = _state.asStateFlow()

    init {
        attachPromptDelegate()
        refreshExtensions()
    }

    private fun attachPromptDelegate() {
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                val perms = (permissions.toList() + origins.toList() + dataCollectionPermissions.toList()).distinct()
                val meta = extension.metaData
                _state.update {
                    it.copy(
                        isInstalling = false,
                        installStatusMessage = null,
                        pendingPrompt = PendingExtensionPrompt(
                            title = "Add ${meta.name ?: extension.id}?",
                            permissions = perms,
                            extensionName = (meta.name ?: extension.id).toString(),
                            version = (meta.version ?: "").toString(),
                            developer = (meta.creatorName ?: "").toString(),
                            description = (meta.description ?: "").toString(),
                            requiredPermissions = permissions.toList(),
                            optionalPermissions = safeList(meta.optionalPermissions),
                            requiredOrigins = origins.toList().filter { it.contains("://") || it.contains(":") },
                            optionalOrigins = safeList(meta.optionalOrigins),
                            dataCollectionPermissions = dataCollectionPermissions.toList()
                        ) { allow ->
                            _state.update { s ->
                                s.copy(
                                    pendingPrompt = null,
                                    isInstalling = allow,
                                    installStatusMessage = if (allow) "Installing ${meta.name ?: extension.id}…" else null
                                )
                            }
                            result.complete(
                                WebExtension.PermissionPromptResponse(
                                    allow,
                                    /* allowPrivateBrowsing = */ false,
                                    /* isTechnicalAndInteraction = */ true
                                )
                            )
                        }
                    )
                }
                loadPromptIcon(extension)
                return result
            }

            override fun onUpdatePrompt(
                currentlyInstalled: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>
            ): GeckoResult<AllowOrDeny> {
                val result = GeckoResult<AllowOrDeny>()
                val perms = (permissions.toList() + origins.toList() + dataCollectionPermissions.toList()).distinct()
                val meta = currentlyInstalled.metaData
                _state.update {
                    it.copy(
                        isInstalling = false,
                        installStatusMessage = null,
                        pendingPrompt = PendingExtensionPrompt(
                            title = "Update ${meta.name ?: currentlyInstalled.id}?",
                            permissions = perms,
                            extensionName = (meta.name ?: currentlyInstalled.id).toString(),
                            version = (meta.version ?: "").toString(),
                            developer = (meta.creatorName ?: "").toString(),
                            description = (meta.description ?: "").toString(),
                            requiredPermissions = permissions.toList(),
                            optionalPermissions = safeList(meta.optionalPermissions),
                            requiredOrigins = origins.toList(),
                            optionalOrigins = safeList(meta.optionalOrigins),
                            dataCollectionPermissions = dataCollectionPermissions.toList()
                        ) { allow ->
                            _state.update { s -> s.copy(pendingPrompt = null) }
                            result.complete(if (allow) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
                        }
                    )
                }
                loadPromptIcon(currentlyInstalled)
                return result
            }

            override fun onOptionalPrompt(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>,
                dataCollectionPermissions: Array<out String>
            ): GeckoResult<AllowOrDeny> {
                val result = GeckoResult<AllowOrDeny>()
                val perms = (permissions.toList() + origins.toList() + dataCollectionPermissions.toList()).distinct()
                val meta = extension.metaData
                _state.update {
                    it.copy(
                        isInstalling = false,
                        installStatusMessage = null,
                        pendingPrompt = PendingExtensionPrompt(
                            title = "${meta.name ?: extension.id} requests more permissions",
                            permissions = perms,
                            extensionName = (meta.name ?: extension.id).toString(),
                            version = (meta.version ?: "").toString(),
                            developer = (meta.creatorName ?: "").toString(),
                            description = (meta.description ?: "").toString(),
                            requiredPermissions = permissions.toList(),
                            optionalPermissions = safeList(meta.optionalPermissions),
                            requiredOrigins = origins.toList(),
                            optionalOrigins = safeList(meta.optionalOrigins),
                            dataCollectionPermissions = dataCollectionPermissions.toList()
                        ) { allow ->
                            _state.update { s -> s.copy(pendingPrompt = null) }
                            result.complete(if (allow) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
                        }
                    )
                }
                loadPromptIcon(extension)
                return result
            }
        }
    }

    private fun loadPromptIcon(extension: WebExtension) {
        val targetId = extension.id
        runCatching {
            extension.metaData.icon.getBitmap(96).accept({ bmp ->
                if (bmp != null) {
                    _state.update { s ->
                        val prompt = s.pendingPrompt
                        if (prompt != null) s.copy(pendingPrompt = prompt.copy(icon = bmp))
                        else s
                    }
                }
            }, { _ -> })
        }
    }

    fun refreshExtensions() {
        controller.list().accept(
            { list ->
                val items = (list ?: emptyList())
                    .filter { !it.isBuiltIn }
                    .map { ext ->
                        bindExtensionDelegates(ext)
                        val meta = ext.metaData
                        val existingIcon = _state.value.extensions.firstOrNull { it.id == ext.id }?.icon
                        ExtensionItem(
                            id = ext.id,
                            name = (meta.name ?: ext.id).toString(),
                            version = (meta.version ?: "").toString(),
                            enabled = meta.enabled,
                            allowedInPrivate = meta.allowedInPrivateBrowsing,
                            optionsPageUrl = meta.optionsPageUrl,
                            openOptionsInTab = meta.openOptionsPageInTab,
                            developer = (meta.creatorName ?: "").toString(),
                            description = (meta.description ?: "").toString(),
                            homepageUrl = (meta.homepageUrl ?: "").toString(),
                            requiredPermissions = safeList(meta.requiredPermissions),
                            requiredOrigins = safeList(meta.requiredOrigins),
                            optionalPermissions = safeList(meta.optionalPermissions),
                            optionalOrigins = safeList(meta.optionalOrigins),
                            grantedOptionalPermissions = safeList(meta.grantedOptionalPermissions),
                            signedState = meta.signedState,
                            temporary = meta.temporary,
                            icon = existingIcon,
                            raw = ext
                        )
                    }
                _state.update { it.copy(extensions = items) }
                onBindAllSessions?.invoke()
                currentActiveTab?.let { active ->
                    runCatching { controller.setTabActive(active, true) }
                }
                // Asynchronously load extension icons from GeckoView metaData
                items.forEach { item ->
                    val raw = item.raw ?: return@forEach
                    runCatching {
                        raw.metaData.icon.getBitmap(96).accept({ bmp ->
                            if (bmp != null) {
                                _state.update { s ->
                                    s.copy(
                                        extensions = s.extensions.map { e ->
                                            if (e.id == item.id) e.copy(icon = bmp) else e
                                        }
                                    )
                                }
                            }
                        }, { _ -> })
                    }
                }
            },
            { err ->
                recordIssue("Failed to list extensions: ${err?.message ?: "unknown error"}")
                _state.update { it.copy(statusMessage = "Failed to list extensions: ${err?.message}") }
            }
        )
    }

    private val defaultActions = mutableMapOf<String, WebExtension.Action>()

    private fun actionDelegateFor(ext: WebExtension): WebExtension.ActionDelegate =
        object : WebExtension.ActionDelegate {
            override fun onBrowserAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                android.util.Log.d("SkinkExt", "onBrowserAction id=${extension.id} session=${session != null} enabled=${action.enabled} title=${action.title}")
                val merged = if (session == null) {
                    defaultActions[extension.id] = action
                    action
                } else {
                    val base = defaultActions[extension.id]
                    if (base != null) action.withDefault(base) else action
                }
                upsertAction(extension, merged)
            }

            override fun onPageAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                android.util.Log.d("SkinkExt", "onPageAction id=${extension.id} session=${session != null} enabled=${action.enabled} title=${action.title}")
                val merged = if (session == null) {
                    defaultActions[extension.id] = action
                    action
                } else {
                    val base = defaultActions[extension.id]
                    if (base != null) action.withDefault(base) else action
                }
                upsertAction(extension, merged)
            }

            override fun onTogglePopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession> {
                android.util.Log.d("SkinkExt", "onTogglePopup id=${extension.id}")
                return openExtensionPopupSession(extension)
            }

            override fun onOpenPopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession> {
                android.util.Log.d("SkinkExt", "onOpenPopup id=${extension.id}")
                return openExtensionPopupSession(extension)
            }
        }

    private fun openExtensionPopupSession(extension: WebExtension): GeckoResult<GeckoSession> {
        val current = _state.value.activePopupSession
        val popupSession = GeckoSession().apply {
            contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onCloseRequest(session: GeckoSession) {
                    closePopup()
                }
            }
        }
        if (!popupSession.isOpen) {
            popupSession.open(runtime)
        }
        popupSession.setActive(true)
        _state.update {
            it.copy(
                activePopupSession = popupSession,
                activePopupTitle = (extension.metaData.name ?: extension.id).toString()
            )
        }
        if (current != null && current !== popupSession) {
            runCatching { current.close() }
        }
        android.util.Log.d("SkinkExt", "Popup session opened for ${extension.id}")
        return GeckoResult.fromValue(popupSession)
    }

    private fun bindExtensionDelegates(ext: WebExtension) {
        ext.tabDelegate = object : WebExtension.TabDelegate {
            override fun onNewTab(
                source: WebExtension,
                createDetails: WebExtension.CreateTabDetails
            ): GeckoResult<GeckoSession> {
                val session = onOpenTab(createDetails.url ?: "about:blank")
                return GeckoResult.fromValue(session)
            }
        }
        ext.setActionDelegate(actionDelegateFor(ext))
    }

    private var currentActiveTab: GeckoSession? = null

    fun setActiveTab(session: GeckoSession?) {
        if (currentActiveTab === session) return
        currentActiveTab?.let { prev ->
            runCatching { controller.setTabActive(prev, false) }
        }
        currentActiveTab = session
        session?.let { next ->
            runCatching { controller.setTabActive(next, true) }
            bindSessionDelegates(next)
            android.util.Log.d("SkinkExt", "setTabActive(true) bound for session")
        }
    }

    fun bindSessionDelegates(session: GeckoSession) {
        _state.value.extensions.forEach { item ->
            val raw = item.raw ?: return@forEach
            session.webExtensionController.setTabDelegate(raw, object : WebExtension.SessionTabDelegate {
                override fun onCloseTab(extension: WebExtension?, session: GeckoSession): GeckoResult<AllowOrDeny> {
                    onCloseTab(session)
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }
            })
            session.webExtensionController.setActionDelegate(raw, actionDelegateFor(raw))
        }
    }

    private fun upsertAction(ext: WebExtension, action: WebExtension.Action) {
        val existingActionIcon = _state.value.actions.firstOrNull { it.extensionId == ext.id }?.icon
            ?: _state.value.extensions.firstOrNull { it.id == ext.id }?.icon
        val item = ExtensionActionItem(
            extensionId = ext.id,
            title = action.title ?: ext.metaData.name ?: ext.id,
            badgeText = action.badgeText,
            icon = existingActionIcon,
            action = action
        )
        _state.update { s ->
            val index = s.actions.indexOfFirst { it.extensionId == ext.id }
            val updatedActions = if (index >= 0) {
                s.actions.toMutableList().apply { set(index, item) }
            } else {
                s.actions + item
            }
            // Pin newly discovered extensions by default so they show in the toolbar right away.
            val updatedPins = if (ext.id !in s.pinnedIds && s.actions.none { it.extensionId == ext.id }) {
                s.pinnedIds + ext.id
            } else {
                s.pinnedIds
            }
            s.copy(actions = updatedActions, pinnedIds = updatedPins)
        }
        val iconImage = action.icon
        if (iconImage != null) {
            runCatching {
                iconImage.getBitmap(64).accept({ bmp ->
                    if (bmp != null) {
                        _state.update { s ->
                            s.copy(
                                actions = s.actions.map { a ->
                                    if (a.extensionId == ext.id) a.copy(icon = bmp) else a
                                }
                            )
                        }
                    }
                }, { _ -> })
            }
        }
    }

    fun togglePinned(extensionId: String, extensionName: String) {
        _state.update { s ->
            val wasPinned = extensionId in s.pinnedIds
            val nextPins = if (wasPinned) s.pinnedIds - extensionId else s.pinnedIds + extensionId
            s.copy(
                pinnedIds = nextPins,
                statusMessage = if (wasPinned) "Unpinned $extensionName from toolbar" else "Pinned $extensionName to toolbar"
            )
        }
    }

    fun triggerAction(actionItem: ExtensionActionItem) {
        android.util.Log.d("SkinkExt", "triggerAction id=${actionItem.extensionId} title=${actionItem.title} enabled=${actionItem.action.enabled}")
        runCatching {
            val base = defaultActions[actionItem.extensionId]
            val resolved = if (base != null && base !== actionItem.action) {
                actionItem.action.withDefault(base)
            } else {
                actionItem.action
            }
            resolved.click()
        }.onFailure { err ->
            val msg = "Could not open ${actionItem.title} popup: ${err.message ?: "unknown error"}"
            recordIssue(msg, actionItem.extensionId)
            _state.update { it.copy(statusMessage = msg) }
        }
    }

    fun triggerExtensionPopupById(extensionId: String, extensionName: String) {
        val item = _state.value.actions.firstOrNull { it.extensionId == extensionId }
        if (item == null) {
            _state.update {
                it.copy(statusMessage = "$extensionName has no toolbar popup action available on this page.")
            }
            return
        }
        triggerAction(item)
    }

    fun closePopup() {
        val current = _state.value.activePopupSession
        _state.update { it.copy(activePopupSession = null, activePopupTitle = "") }
        runCatching { current?.close() }
    }

    fun installFromUri(uri: Uri) {
        _state.update {
            it.copy(
                isInstalling = true,
                installStatusMessage = "Downloading and preparing extension…"
            )
        }
        controller.install(uri.toString()).accept(
            { ext ->
                _state.update {
                    it.copy(
                        isInstalling = false,
                        installStatusMessage = null,
                        statusMessage = "Installed ${ext?.metaData?.name ?: ext?.id}"
                    )
                }
                refreshExtensions()
            },
            { err ->
                recordIssue("Install failed: ${err?.message ?: "unknown error"}")
                _state.update {
                    it.copy(
                        isInstalling = false,
                        installStatusMessage = null,
                        statusMessage = "Install failed: ${err?.message}"
                    )
                }
            }
        )
    }

    fun setEnabled(item: ExtensionItem, enabled: Boolean) {
        val raw = item.raw ?: return
        val call = if (enabled) {
            controller.enable(raw, WebExtensionController.EnableSource.USER)
        } else {
            controller.disable(raw, WebExtensionController.EnableSource.USER)
        }
        call.accept({ refreshExtensions() }, { refreshExtensions() })
    }

    fun setAllowedInPrivate(item: ExtensionItem, allowed: Boolean) {
        val raw = item.raw ?: return
        controller.setAllowedInPrivateBrowsing(raw, allowed).accept(
            { refreshExtensions() },
            { refreshExtensions() }
        )
    }

    fun remove(item: ExtensionItem) {
        val raw = item.raw ?: return
        controller.uninstall(raw).accept({ refreshExtensions() }, { refreshExtensions() })
    }

    fun openOptions(item: ExtensionItem) {
        val url = item.optionsPageUrl ?: return
        onOpenTab(url)
    }

    fun checkForExtensionUpdates() {
        _state.value.extensions.forEach { item ->
            val raw = item.raw ?: return@forEach
            controller.update(raw).accept(
                { refreshExtensions() },
                { err -> recordIssue("Update failed for ${item.name}: ${err?.message ?: "unknown error"}", item.id) }
            )
        }
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    private fun recordIssue(message: String, extensionId: String = "") {
        _state.update { state ->
            state.copy(issues = (state.issues + ExtensionIssue(message, extensionId)).takeLast(30))
        }
    }

    private inline fun safeList(values: Array<out String?>?): List<String> {
        if (values == null || values.isEmpty()) return emptyList()
        val out = ArrayList<String>(values.size)
        for (value in values) {
            if (!value.isNullOrBlank()) out.add(value)
        }
        return out
    }
}
