package org.skink.browser.extensions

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
    val raw: WebExtension? = null
)

data class ExtensionActionItem(
    val extensionId: String,
    val title: String,
    val badgeText: String?,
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
    val pendingPrompt: PendingExtensionPrompt? = null,
    val activePopupSession: GeckoSession? = null,
    val activePopupTitle: String = "",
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
    private val onCloseTab: (GeckoSession) -> Unit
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
                            _state.update { s -> s.copy(pendingPrompt = null) }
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
                return result
            }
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
                            raw = ext
                        )
                    }
                _state.update { it.copy(extensions = items) }
            },
            { err ->
                recordIssue("Failed to list extensions: ${err?.message ?: "unknown error"}")
                _state.update { it.copy(statusMessage = "Failed to list extensions: ${err?.message}") }
            }
        )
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

        val actionDelegate = object : WebExtension.ActionDelegate {
            override fun onBrowserAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                upsertAction(extension, action)
            }

            override fun onPageAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                upsertAction(extension, action)
            }

            override fun onTogglePopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession> {
                val popupSession = GeckoSession()
                popupSession.open(runtime)
                _state.update {
                    it.copy(
                        activePopupSession = popupSession,
                        activePopupTitle = (extension.metaData.name ?: extension.id).toString()
                    )
                }
                return GeckoResult.fromValue(popupSession)
            }

            override fun onOpenPopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession> {
                val popupSession = GeckoSession()
                popupSession.open(runtime)
                _state.update {
                    it.copy(
                        activePopupSession = popupSession,
                        activePopupTitle = (extension.metaData.name ?: extension.id).toString()
                    )
                }
                return GeckoResult.fromValue(popupSession)
            }
        }
        ext.setActionDelegate(actionDelegate)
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
        }
    }

    private fun upsertAction(ext: WebExtension, action: WebExtension.Action) {
        val item = ExtensionActionItem(
            extensionId = ext.id,
            title = action.title ?: ext.metaData.name ?: ext.id,
            badgeText = action.badgeText,
            action = action
        )
        _state.update { s ->
            val filtered = s.actions.filterNot { it.extensionId == ext.id }
            s.copy(actions = filtered + item)
        }
    }

    fun triggerAction(actionItem: ExtensionActionItem) {
        actionItem.action.click()
    }

    fun closePopup() {
        _state.value.activePopupSession?.close()
        _state.update { it.copy(activePopupSession = null, activePopupTitle = "") }
    }

    fun installFromUri(uri: Uri) {
        controller.install(uri.toString()).accept(
            { ext ->
                _state.update { it.copy(statusMessage = "Installed ${ext?.metaData?.name ?: ext?.id}") }
                refreshExtensions()
            },
            { err ->
                recordIssue("Install failed: ${err?.message ?: "unknown error"}")
                _state.update { it.copy(statusMessage = "Install failed: ${err?.message}") }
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

    private fun safeList(values: Array<String>?): List<String> = values?.filter { it.isNotBlank() } ?: emptyList()
}
