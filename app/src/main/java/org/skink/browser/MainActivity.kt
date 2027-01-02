package org.skink.browser

import android.app.PictureInPictureParams
import android.app.SearchManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.os.Bundle
import android.speech.RecognizerIntent
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import org.skink.browser.browser.TabManager
import org.skink.browser.data.BrowserStorage
import org.skink.browser.data.downloadDohUrl
import org.skink.browser.downloads.DownloadEngine
import org.skink.browser.downloads.DownloadFolderAccess
import org.skink.browser.downloads.DownloadFolderPromptReason
import org.skink.browser.downloads.DownloadRequest
import org.skink.browser.downloads.DownloadScheduler
import org.skink.browser.downloads.DownloadService
import org.skink.browser.extensions.ExtensionManager
import org.skink.browser.features.KeystoreVault
import org.skink.browser.features.ReadAloudController
import org.skink.browser.features.SkinkWidgetProvider
import org.skink.browser.torrent.TorrentEngine
import org.skink.browser.torrent.TorrentPolicySettings
import org.skink.browser.ui.BrowserScreen
import org.skink.browser.ui.screens.DownloadFolderPromptDialog
import org.skink.browser.ui.screens.OnboardingScreen
import org.skink.browser.ui.screens.TorrentFileSelectionDialog
import org.skink.browser.ui.theme.SkinkTheme
import org.skink.browser.update.AppUpdater
import java.io.File

private const val TRIM_MEMORY_LOW_LEVEL = 40
private const val MAX_TORRENT_BYTES = 16 * 1024 * 1024

private data class PendingTorrentSelection(
    val name: String,
    val bytes: ByteArray,
    val files: List<org.skink.browser.torrent.TorrentFileEntry>
)

class MainActivity : FragmentActivity() {

    private lateinit var tabManager: TabManager
    private lateinit var extensionManager: ExtensionManager
    private lateinit var readAloud: ReadAloudController
    private lateinit var appUpdater: AppUpdater
    private lateinit var storage: BrowserStorage
    private lateinit var downloadEngine: DownloadEngine
    private lateinit var downloadScheduler: DownloadScheduler
    private lateinit var torrentEngine: TorrentEngine

    private var pendingFileCallback: ((Array<Uri>?) -> Unit)? = null
    private var pendingPermCallback: ((Boolean) -> Unit)? = null
    private var pendingXpiCallback: ((Uri?) -> Unit)? = null
    private var pendingTorrentCallback: ((Uri?) -> Unit)? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var downloadServiceRunning = false
    private var pendingDownloadFolderAction: (() -> Unit)? = null
    private var folderPickerOpenedFromPrompt = false
    private var lastNotifiedLostTreeUri: String? = null
    private var showDownloadFolderPrompt by mutableStateOf(false)
    private var downloadFolderPromptReason by mutableStateOf(DownloadFolderPromptReason.FIRST_DOWNLOAD)
    private var folderAccessVersion by mutableStateOf(0)
    private var pendingMagnetRequest by mutableStateOf<org.skink.browser.ui.screens.PendingMagnetRequest?>(null)

    private val singleFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingFileCallback?.invoke(uri?.let { arrayOf(it) })
        pendingFileCallback = null
    }

    private val multiFileLauncher = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        pendingFileCallback?.invoke(uris.takeIf { it.isNotEmpty() }?.toTypedArray())
        pendingFileCallback = null
    }

    private val xpiPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingXpiCallback?.invoke(uri)
        pendingXpiCallback = null
    }

    private val torrentPickerLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        pendingTorrentCallback?.invoke(uri)
        pendingTorrentCallback = null
    }

    private val voiceSearchLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            tabManager.loadInput(spoken)
        }
    }

    private val permLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        pendingPermCallback?.invoke(results.values.all { it })
        pendingPermCallback = null
    }

    private val downloadFolderPickerLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) {
                if (folderPickerOpenedFromPrompt) showDownloadFolderPrompt = true
                folderPickerOpenedFromPrompt = false
                tabManager.showToast("No folder selected")
                return@registerForActivityResult
            }
            val persisted = DownloadFolderAccess.takePersistablePermission(this, uri)
            if (persisted.isSuccess) {
                val previous = tabManager.state.value.settings.downloadTreeUri
                if (previous.isNotBlank() && previous != uri.toString()) {
                    DownloadFolderAccess.releasePersistablePermission(this, previous)
                }
                val label = DownloadFolderAccess.displayName(this, uri)
                tabManager.updateSettings {
                    it.copy(
                        downloadTreeUri = uri.toString(),
                        downloadFolderLabel = label,
                        downloadFolderPrompted = true
                    )
                }
                downloadEngine.setDownloadTreeUri(uri.toString())
                lastNotifiedLostTreeUri = null
                folderAccessVersion++
                folderPickerOpenedFromPrompt = false
                showDownloadFolderPrompt = false
                val action = pendingDownloadFolderAction
                pendingDownloadFolderAction = null
                action?.invoke()
            } else {
                tabManager.showToast(
                    persisted.exceptionOrNull()?.message ?: DownloadFolderAccess.PICKER_FAILED_MESSAGE
                )
                if (folderPickerOpenedFromPrompt) showDownloadFolderPrompt = true
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val app = application as SkinkApplication
        val runtime = app.geckoRuntime
        storage = BrowserStorage(applicationContext)
        val vault = KeystoreVault(applicationContext)
        readAloud = ReadAloudController(applicationContext)
        appUpdater = AppUpdater(applicationContext)

        // The engines are process singletons: a recreated activity must not start a
        // second engine that re-enqueues the same download records.
        downloadEngine = app.downloadEngine
        downloadScheduler = app.downloadScheduler
        torrentEngine = app.torrentEngine
        val startupSettings = storage.loadSettings()
        downloadEngine.setDownloadTreeUri(startupSettings.downloadTreeUri)
        downloadEngine.setCategorizeDownloadsByType(startupSettings.categorizeDownloadsByType)
        downloadEngine.defaultDohUrl = startupSettings.downloadDohUrl()
        downloadEngine.defaultProxyUrl = startupSettings.proxyUrl
        torrentEngine.updatePolicy(
            TorrentPolicySettings(
                askBeforeAdding = startupSettings.askBeforeAddingTorrent,
                uploadOnlyOnUnmetered = startupSettings.torrentUploadOnlyOnUnmetered,
                stopSeedingAtRatio = startupSettings.torrentStopSeedingRatio,
                maxConnections = startupSettings.torrentMaxConnections,
                cacheSizeBlocks = torrentEngine.policy.cacheSizeBlocks
            )
        )

        val cm = getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                downloadScheduler.updateNetworkMetered(metered)
                torrentEngine.updateNetworkMetered(metered)
            }
        }
        networkCallback = callback
        cm?.registerDefaultNetworkCallback(callback)

        // Keep the foreground service notification in sync with real active work.
        lifecycleScope.launch {
            combine(
                downloadEngine.records,
                downloadEngine.privateRecords,
                torrentEngine.torrents
            ) { records, privateRecords, torrents ->
                val activeDownloads = records.count { it.status.isActive } + privateRecords.count { it.status.isActive }
                val activeTorrents = torrents.count { it.status.isActive }
                activeDownloads + activeTorrents
            }.collect { activeCount ->
                if (activeCount > 0 && !downloadServiceRunning) {
                    downloadServiceRunning = true
                    val svc = Intent(this@MainActivity, DownloadService::class.java).apply {
                        putExtra(DownloadService.EXTRA_ACTIVE_COUNT, activeCount)
                        putExtra(DownloadService.EXTRA_SUMMARY, "$activeCount active download(s)")
                    }
                    runCatching { ContextCompat.startForegroundService(this@MainActivity, svc) }
                        .onFailure { downloadServiceRunning = false }
                } else if (activeCount == 0 && downloadServiceRunning) {
                    downloadServiceRunning = false
                    stopService(Intent(this@MainActivity, DownloadService::class.java))
                }
            }
        }

        var extMgr: ExtensionManager? = null
        tabManager = TabManager(
            appContext = applicationContext,
            runtime = runtime,
            storage = storage,
            vault = vault,
            scope = lifecycleScope,
            onInstallXpiUrl = { uri -> extMgr?.installFromUri(uri) },
            onExternalDownload = { req ->
                scheduleWithDownloadFolder {
                    downloadScheduler.schedule(req)
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, "Download queued", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onExternalBlob = { blob ->
                scheduleWithDownloadFolder {
                    downloadEngine.importLocalFile(
                        sourceFile = blob.file,
                        displayName = blob.fileName,
                        url = blob.url,
                        pageTitle = blob.pageTitle,
                        isPrivateTab = blob.isPrivateTab
                    )
                }
            },
            onExternalMagnet = { magnet, isPrivate ->
                runOnUiThread {
                    pendingMagnetRequest = org.skink.browser.ui.screens.PendingMagnetRequest(
                        magnetUri = magnet,
                        isPrivateTab = isPrivate
                    )
                }
            },
            onRequestFileUpload = { mimeTypes, multiple, cb ->
                pendingFileCallback = cb
                val types = mimeTypes?.takeIf { it.isNotEmpty() } ?: arrayOf("*/*")
                if (multiple) multiFileLauncher.launch(types) else singleFileLauncher.launch(types)
            },
            onRequestAndroidPermissions = { perms, cb ->
                val missing = perms.filter {
                    ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
                }
                if (missing.isEmpty()) cb(true) else {
                    pendingPermCallback = cb
                    permLauncher.launch(missing.toTypedArray())
                }
            },
            onRuntimeSettingsChanged = { settings ->
                app.applyRuntimeSettings(settings)
                downloadEngine.defaultDohUrl = settings.downloadDohUrl()
                downloadEngine.defaultProxyUrl = settings.proxyUrl
            },
            onSessionCreated = { session ->
                extMgr?.bindSessionDelegates(session)
            },
            onOpenExternalLink = { link -> openExternalLink(link) }
        )

        val mgr = ExtensionManager(
            runtime = runtime,
            onOpenTab = { url ->
                tabManager.newTab(url = url)
                tabManager.getActiveSession()!!
            },
            onCloseTab = { session ->
                tabManager.closeSession(session)
            },
            onBindAllSessions = {
                extMgr?.let { em -> tabManager.bindAllSessions { em.bindSessionDelegates(it) } }
            }
        )
        extMgr = mgr
        extensionManager = mgr
        tabManager.bindAllSessions { mgr.bindSessionDelegates(it) }

        handleIncomingIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!tabManager.goBack()) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })

        setContent {
            val uiState by tabManager.state.collectAsState()
            val extState by extensionManager.state.collectAsState()
            val publicDlRecords by downloadEngine.records.collectAsState()
            val privateDlRecords by downloadEngine.privateRecords.collectAsState()
            val allTorrents by torrentEngine.torrents.collectAsState()
            val isSpeaking by readAloud.isSpeaking.collectAsState()
            val activeTab = uiState.tabs.firstOrNull { it.id == uiState.activeTabId }
            val inPrivateTab = activeTab?.isPrivate == true
            val dlRecords = if (inPrivateTab) privateDlRecords else publicDlRecords
            val torrents = allTorrents.filter { it.isPrivateTab == inPrivateTab }
            var pendingTorrent by remember { mutableStateOf<PendingTorrentSelection?>(null)}
            val downloadLocation = remember(
                uiState.settings.downloadTreeUri,
                uiState.settings.downloadFolderLabel,
                folderAccessVersion
            ) {
                DownloadFolderAccess.locationInfo(
                    this@MainActivity,
                    uiState.settings.downloadTreeUri,
                    uiState.settings.downloadFolderLabel,
                    downloadEngine.downloadDirectory()
                )
            }

            LaunchedEffect(uiState.settings.downloadTreeUri, uiState.settings.categorizeDownloadsByType) {
                downloadEngine.setDownloadTreeUri(uiState.settings.downloadTreeUri)
                downloadEngine.setCategorizeDownloadsByType(uiState.settings.categorizeDownloadsByType)
                folderAccessVersion++
            }

            LaunchedEffect(inPrivateTab, uiState.settings.blockScreenshotsInPrivate) {
                if (inPrivateTab && uiState.settings.blockScreenshotsInPrivate) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(uiState.toastMessage) {
                uiState.toastMessage?.let { msg ->
                    Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    tabManager.clearToast()
                }
            }

            SkinkTheme(
                darkModeOption = uiState.settings.darkMode,
                isPrivateTab = activeTab?.isPrivate == true,
                allowDynamicColor = uiState.settings.allowDynamicColor
            ) {
                if (!uiState.settings.onboardingCompleted) {
                    OnboardingScreen(
                        onRequestPermissions = { perms -> permLauncher.launch(perms) },
                        onFinish = { tabManager.updateSettings { it.copy(onboardingCompleted = true) } },
                        initialFolderUri = uiState.settings.downloadTreeUri,
                        initialFolderLabel = uiState.settings.downloadFolderLabel,
                        onDownloadFolderSelected = { uriStr, label ->
                            val previous = tabManager.state.value.settings.downloadTreeUri
                            if (previous.isNotBlank() && previous != uriStr) {
                                DownloadFolderAccess.releasePersistablePermission(this@MainActivity, previous)
                            }
                            tabManager.updateSettings {
                                it.copy(
                                    downloadTreeUri = uriStr,
                                    downloadFolderLabel = label,
                                    downloadFolderPrompted = true
                                )
                            }
                            downloadEngine.setDownloadTreeUri(uriStr)
                            lastNotifiedLostTreeUri = null
                            folderAccessVersion++
                        }
                    )
                } else {
                    BrowserScreen(
                        uiState = uiState,
                        extState = extState,
                        dlRecords = dlRecords,
                        torrents = torrents,
                        isSpeaking = isSpeaking,
                        activeSession = tabManager.getActiveSession(),
                        tabManager = tabManager,
                        extensionManager = extensionManager,
                        downloadEngine = downloadEngine,
                        downloadScheduler = downloadScheduler,
                        torrentEngine = torrentEngine,
                        readAloud = readAloud,
                        appUpdater = appUpdater,
                        storage = storage,
                        onPickXpiFile = {
                            pendingXpiCallback = { uri -> if (uri != null) extensionManager.installFromUri(uri) }
                            xpiPickerLauncher.launch(arrayOf("application/x-xpinstall", "application/zip", "*/*"))
                        },
                        onPickTorrentFile = {
                            pendingTorrentCallback = { uri ->
                                if (uri != null) {
                                    runCatching {
                                        val bytes = readTorrentBytes(uri)
                                        val entries = torrentEngine.listTorrentFiles(bytes).getOrThrow()
                                        pendingTorrent = PendingTorrentSelection(torrentDisplayName(uri), bytes, entries)
                                    }.onFailure {
                                        pendingTorrent = null
                                        tabManager.showToast("Could not read torrent file")
                                    }
                                }
                            }
                            torrentPickerLauncher.launch(arrayOf("application/x-bittorrent", "*/*"))
                        },
                        onVoiceSearch = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            }
                            try {
                                voiceSearchLauncher.launch(intent)
                            } catch (_: android.content.ActivityNotFoundException) {
                                tabManager.showToast("No speech recognition app installed. Install Speech Services or the Google app.")
                            } catch (_: Exception) {
                                tabManager.showToast("Voice search unavailable")
                            }
                        },
                        onRequestPrivateUnlock = { onUnlocked ->
                            promptBiometricUnlock(onUnlocked)
                        },
                        onRequestDownload = { req -> scheduleWithDownloadFolder { downloadScheduler.schedule(req) } },
                        downloadLocation = downloadLocation,
                        onChangeDownloadFolder = { chooseDownloadFolderFromSettings() },
                        onUseAppDownloadFolder = { applyAppDownloadFolder() },
                        pendingMagnetRequest = pendingMagnetRequest,
                        onUpdatePendingMagnet = { pendingMagnetRequest = it }
                    )
                    pendingTorrent?.let { selection ->
                        TorrentFileSelectionDialog(
                            fileName = selection.name,
                            files = selection.files,
                            onDismiss = { pendingTorrent = null },
                            onConfirm = { selectedIndices ->
                                torrentEngine.addTorrentFile(
                                    selection.bytes,
                                    isPrivateTab = activeTab?.isPrivate == true,
                                    selectedIndices = selectedIndices
                                )
                                pendingTorrent = null
                            }
                        )
                    }
                }
                if (showDownloadFolderPrompt) {
                    DownloadFolderPromptDialog(
                        reason = downloadFolderPromptReason,
                        folderLabel = uiState.settings.downloadFolderLabel,
                        onChooseFolder = { chooseDownloadFolderFromPrompt() },
                        onUseAppFolder = { applyAppDownloadFolder() },
                        onDismiss = { cancelDownloadFolderPrompt() }
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (tabManager.state.value.hasActiveMedia && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_LOW_LEVEL) {
            tabManager.unloadInactiveTabs()
            downloadEngine.shrinkBuffersForMemoryPressure()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (!::tabManager.isInitialized) return
        val settings = tabManager.state.value.settings
        val tree = settings.downloadTreeUri
        folderAccessVersion++
        if (tree.isNotBlank() && !DownloadFolderAccess.isTreeUsable(this, tree)) {
            if (lastNotifiedLostTreeUri != tree && !showDownloadFolderPrompt) {
                lastNotifiedLostTreeUri = tree
                downloadFolderPromptReason = DownloadFolderPromptReason.ACCESS_LOST
                showDownloadFolderPrompt = true
            }
        } else {
            lastNotifiedLostTreeUri = null
        }
    }

    override fun onStop() {
        super.onStop()
        if (tabManager.state.value.settings.biometricLockPrivateTabs) {
            org.skink.browser.browser.TabThumbnailCache.clearPrivate()
        }
        tabManager.persistSession()
    }

    private fun readTorrentBytes(uri: Uri): ByteArray {
        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Cannot open torrent file")
        if (bytes.isEmpty() || bytes.size > MAX_TORRENT_BYTES) error("Torrent file is empty or too large")
        return bytes
    }

    private fun torrentDisplayName(uri: Uri): String {
        var name = uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "torrent.torrent"
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
            }
        }
        return name
    }

    private fun scheduleWithDownloadFolder(action: () -> Unit) {
        val settings = tabManager.state.value.settings
        val tree = settings.downloadTreeUri
        val location = DownloadFolderAccess.locationInfo(
            this,
            tree,
            settings.downloadFolderLabel,
            downloadEngine.downloadDirectory()
        )
        when {
            location.status == DownloadFolderAccess.AccessStatus.SAF_READY -> action()
            tree.isNotBlank() -> {
                pendingDownloadFolderAction = action
                downloadFolderPromptReason = DownloadFolderPromptReason.ACCESS_LOST
                showDownloadFolderPrompt = true
            }
            !settings.downloadFolderPrompted -> {
                pendingDownloadFolderAction = action
                downloadFolderPromptReason = DownloadFolderPromptReason.FIRST_DOWNLOAD
                showDownloadFolderPrompt = true
            }
            else -> action()
        }
    }

    private fun chooseDownloadFolderFromPrompt() {
        showDownloadFolderPrompt = false
        folderPickerOpenedFromPrompt = true
        launchDownloadFolderPicker()
    }

    private fun chooseDownloadFolderFromSettings() {
        folderPickerOpenedFromPrompt = false
        launchDownloadFolderPicker()
    }

    private fun launchDownloadFolderPicker() {
        runCatching { downloadFolderPickerLauncher.launch(null) }.onFailure {
            if (folderPickerOpenedFromPrompt) showDownloadFolderPrompt = true
            folderPickerOpenedFromPrompt = false
            tabManager.showToast("Folder picker is not available")
        }
    }

    private fun applyAppDownloadFolder() {
        val previous = tabManager.state.value.settings.downloadTreeUri
        if (previous.isNotBlank()) {
            DownloadFolderAccess.releasePersistablePermission(this, previous)
        }
        tabManager.updateSettings {
            it.copy(
                downloadTreeUri = "",
                downloadFolderLabel = "",
                downloadFolderPrompted = true
            )
        }
        downloadEngine.setDownloadTreeUri("")
        lastNotifiedLostTreeUri = null
        folderAccessVersion++
        showDownloadFolderPrompt = false
        folderPickerOpenedFromPrompt = false
        val action = pendingDownloadFolderAction
        pendingDownloadFolderAction = null
        action?.invoke()
    }

    private fun cancelDownloadFolderPrompt() {
        showDownloadFolderPrompt = false
        folderPickerOpenedFromPrompt = false
        pendingDownloadFolderAction = null
    }

    override fun onDestroy() {
        networkCallback?.let { cb ->
            runCatching { getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        readAloud.stop()
        if (isFinishing && tabManager.state.value.settings.clearDataOnExit) {
            tabManager.clearAllBrowsingData()
        }
        super.onDestroy()
    }

    private fun promptBiometricUnlock(onUnlocked: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    tabManager.unlockPrivateTabs()
                    onUnlocked()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock Private Tabs")
            .setSubtitle("Authenticate to view private browsing tabs")
            .setAllowedAuthenticators(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    internal fun currentUiStateForTest() = tabManager.state.value
    internal fun openUrlForTest(url: String) = tabManager.newTab(url = url, isPrivate = false)

    private fun openExternalLink(raw: String) {
        val intent = runCatching {
            if (raw.startsWith("intent:", ignoreCase = true)) {
                Intent.parseUri(raw, Intent.URI_INTENT_SCHEME).apply {
                    component = null
                    selector = null
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            } else {
                Intent(Intent.ACTION_VIEW, Uri.parse(raw)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
        }.getOrNull()
        if (intent == null) {
            Toast.makeText(this, "No app can open this link", Toast.LENGTH_SHORT).show()
            return
        }
        runCatching { startActivity(intent) }.onFailure {
            Toast.makeText(this, "No app can open this link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                val scheme = uri.scheme?.lowercase()
                val raw = uri.toString()
                when {
                    scheme == "magnet" -> tabManager.handleMagnet(raw, isPrivate = false)
                    (scheme == "http" || scheme == "https") && raw.isNotBlank() -> {
                        tabManager.newTab(url = raw, isPrivate = false)
                    }
                    scheme != null && TabManager.isAllowedExternalScheme(scheme) -> {
                        tabManager.requestExternalLink(raw)
                    }
                }
            }
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (text.isNotBlank()) {
                    val template = tabManager.state.value.settings.searchEngineTemplate
                    tabManager.newTab(url = TabManager.resolveInputToUrl(text.lineSequence().first(), template), isPrivate = false)
                }
            }
            Intent.ACTION_WEB_SEARCH -> {
                val query = intent.getStringExtra(SearchManager.QUERY)?.trim().orEmpty()
                if (query.isNotBlank()) {
                    val template = tabManager.state.value.settings.searchEngineTemplate
                    tabManager.newTab(url = TabManager.resolveInputToUrl(query, template), isPrivate = false)
                }
            }
            SkinkWidgetProvider.ACTION_FOCUS_SEARCH -> {
                if (tabManager.state.value.tabs.none { it.id == tabManager.state.value.activeTabId } ||
                    tabManager.state.value.activeTabId == null
                ) {
                    tabManager.newTab(url = "about:blank", isPrivate = false)
                }
                tabManager.requestAddressBarFocus()
            }
        }
    }
}
