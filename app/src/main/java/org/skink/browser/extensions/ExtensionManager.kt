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
    val raw: WebExtension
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
    val onDecision: (Boolean) -> Unit
)

data class ExtensionUiState(
    val extensions: List<ExtensionItem> = emptyList(),
    val actions: List<ExtensionActionItem> = emptyList(),
    val pendingPrompt: PendingExtensionPrompt? = null,
    val activePopupSession: GeckoSession? = null,
    val statusMessage: String? = null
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
                _state.update {
                    it.copy(
                        pendingPrompt = PendingExtensionPrompt(
                            title = "Install ${extension.metaData.name ?: extension.id}?",
                            permissions = perms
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
                _state.update {
                    it.copy(
                        pendingPrompt = PendingExtensionPrompt(
                            title = "Update ${currentlyInstalled.metaData.name ?: currentlyInstalled.id}?",
                            permissions = perms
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
                _state.update {
                    it.copy(
                        pendingPrompt = PendingExtensionPrompt(
                            title = "${extension.metaData.name ?: extension.id} requests additional permissions",
                            permissions = perms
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
                        ExtensionItem(
                            id = ext.id,
                            name = ext.metaData.name ?: ext.id,
                            version = ext.metaData.version ?: "",
                            enabled = ext.metaData.enabled,
                            allowedInPrivate = ext.metaData.allowedInPrivateBrowsing,
                            optionsPageUrl = ext.metaData.optionsPageUrl,
                            openOptionsInTab = ext.metaData.openOptionsPageInTab,
                            raw = ext
                        )
                    }
                _state.update { it.copy(extensions = items) }
            },
            { err ->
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
                _state.update { it.copy(activePopupSession = popupSession) }
                return GeckoResult.fromValue(popupSession)
            }

            override fun onOpenPopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession> {
                val popupSession = GeckoSession()
                popupSession.open(runtime)
                _state.update { it.copy(activePopupSession = popupSession) }
                return GeckoResult.fromValue(popupSession)
            }
        }
        ext.setActionDelegate(actionDelegate)
    }

    fun bindSessionDelegates(session: GeckoSession) {
        _state.value.extensions.forEach { item ->
            session.webExtensionController.setTabDelegate(item.raw, object : WebExtension.SessionTabDelegate {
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
        _state.update { it.copy(activePopupSession = null) }
    }

    fun installFromUri(uri: Uri) {
        controller.install(uri.toString()).accept(
            { ext ->
                _state.update { it.copy(statusMessage = "Installed ${ext?.metaData?.name ?: ext?.id}") }
                refreshExtensions()
            },
            { err ->
                _state.update { it.copy(statusMessage = "Install failed: ${err?.message}") }
            }
        )
    }

    fun setEnabled(item: ExtensionItem, enabled: Boolean) {
        val call = if (enabled) {
            controller.enable(item.raw, WebExtensionController.EnableSource.USER)
        } else {
            controller.disable(item.raw, WebExtensionController.EnableSource.USER)
        }
        call.accept({ refreshExtensions() }, { refreshExtensions() })
    }

    fun setAllowedInPrivate(item: ExtensionItem, allowed: Boolean) {
        controller.setAllowedInPrivateBrowsing(item.raw, allowed).accept(
            { refreshExtensions() },
            { refreshExtensions() }
        )
    }

    fun remove(item: ExtensionItem) {
        controller.uninstall(item.raw).accept({ refreshExtensions() }, { refreshExtensions() })
    }

    fun openOptions(item: ExtensionItem) {
        val url = item.optionsPageUrl ?: return
        onOpenTab(url)
    }

    fun checkForExtensionUpdates() {
        _state.value.extensions.forEach { item ->
            controller.update(item.raw).accept({ refreshExtensions() }, { })
        }
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }
}
