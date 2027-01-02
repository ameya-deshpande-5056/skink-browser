package org.skink.browser

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.skink.browser.data.BrowserSettings
import org.skink.browser.data.BrowserStorage
import org.skink.browser.data.DohOption
import org.skink.browser.data.HttpsOnlyOption
import org.skink.browser.data.TrackingProtectionLevel
import org.skink.browser.downloads.DownloadEngine
import org.skink.browser.downloads.DownloadScheduler
import org.skink.browser.downloads.DownloadStore
import org.skink.browser.torrent.TorrentEngine
import java.io.File

/**
 * Application entry point holding the single shared [GeckoRuntime] instance.
 */
class SkinkApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        org.skink.browser.features.DiagnosticsStore.installCrashHandler(this)
        // Remove temporary .torrent picks left by older builds or after a crash.
        TorrentEngine.cleanupStalePickedTorrentFiles(cacheDir)
    }

    /** Application-wide scope so downloads and torrents survive activity destruction. */
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Download folder used when no SAF folder is selected. */
    val downloadDir: File by lazy {
        getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(filesDir, "Downloads")
    }

    private val downloadStore: DownloadStore by lazy { DownloadStore(this) }

    /**
     * Download and torrent engines live in the process, not in an activity. A recreated
     * activity must not start a second engine for the same download records.
     */
    val downloadEngine: DownloadEngine by lazy {
        DownloadEngine(
            defaultDownloadDir = downloadDir,
            scope = applicationScope,
            appContext = this,
            onNotifyLowMemoryBufferShrink = { message ->
                android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
            },
            store = downloadStore
        )
    }

    val downloadScheduler: DownloadScheduler by lazy {
        DownloadScheduler(downloadEngine, downloadStore, this)
    }

    val torrentEngine: TorrentEngine by lazy {
        TorrentEngine(downloadDir, applicationScope, downloadStore).also { it.restoreSavedTorrents() }
    }

    val geckoRuntime: GeckoRuntime by lazy {
        val saved = BrowserStorage(this).loadSettings()
        val tpConfig = mapTrackingProtectionConfig(saved.effectiveTrackingProtectionLevel())
        val contentBlocking = ContentBlocking.Settings.Builder()
            .antiTracking(tpConfig.antiTracking)
            .cookieBehavior(tpConfig.cookieBehavior)
            .safeBrowsing(
                if (saved.safeBrowsingEnabled) {
                    ContentBlocking.SafeBrowsing.MALWARE or
                        ContentBlocking.SafeBrowsing.UNWANTED or
                        ContentBlocking.SafeBrowsing.HARMFUL or
                        ContentBlocking.SafeBrowsing.PHISHING
                } else {
                    ContentBlocking.SafeBrowsing.NONE
                }
            )
            .strictSocialTrackingProtection(tpConfig.strictSocial)
            .build()

        val builder = GeckoRuntimeSettings.Builder()
            .javaScriptEnabled(true)
            .contentBlocking(contentBlocking)
            .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM)
            .globalPrivacyControlEnabled(saved.gpcEnabled)
            .allowInsecureConnections(mapHttpsOnly(saved.httpsOnly))
            .fontSizeFactor(saved.textScalePercent / 100f)
            .consoleOutput(BuildConfig.DEBUG)

        val runtime = GeckoRuntime.create(this, builder.build())
        applyDohSettings(runtime.settings, saved)
        createNotificationChannels()
        runtime
    }

    fun applyRuntimeSettings(settings: BrowserSettings) {
        val rs = geckoRuntime.settings
        val tpConfig = mapTrackingProtectionConfig(settings.effectiveTrackingProtectionLevel())
        rs.contentBlocking
            .setAntiTracking(tpConfig.antiTracking)
            .setCookieBehavior(tpConfig.cookieBehavior)
            .setStrictSocialTrackingProtection(tpConfig.strictSocial)
            .setSafeBrowsing(
                if (settings.safeBrowsingEnabled) {
                    ContentBlocking.SafeBrowsing.MALWARE or
                        ContentBlocking.SafeBrowsing.UNWANTED or
                        ContentBlocking.SafeBrowsing.HARMFUL or
                        ContentBlocking.SafeBrowsing.PHISHING
                } else {
                    ContentBlocking.SafeBrowsing.NONE
                }
            )
        rs.setGlobalPrivacyControl(settings.gpcEnabled)
        rs.allowInsecureConnections = mapHttpsOnly(settings.httpsOnly)
        rs.fontSizeFactor = settings.textScalePercent / 100f
        applyDohSettings(rs, settings)
    }

    companion object {
        const val CHANNEL_DOWNLOADS = "skink_downloads"
        const val CHANNEL_WEB_NOTIFICATIONS = "skink_web_notifications"

        data class TrackingContentBlockingConfig(
            val antiTracking: Int,
            val cookieBehavior: Int,
            val strictSocial: Boolean
        )

        fun mapTrackingProtectionConfig(level: TrackingProtectionLevel): TrackingContentBlockingConfig = when (level) {
            TrackingProtectionLevel.OFF -> TrackingContentBlockingConfig(
                antiTracking = ContentBlocking.AntiTracking.NONE,
                cookieBehavior = ContentBlocking.CookieBehavior.ACCEPT_ALL,
                strictSocial = false
            )
            TrackingProtectionLevel.STANDARD -> TrackingContentBlockingConfig(
                antiTracking = ContentBlocking.AntiTracking.DEFAULT,
                cookieBehavior = ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS,
                strictSocial = false
            )
            TrackingProtectionLevel.STRICT -> TrackingContentBlockingConfig(
                antiTracking = ContentBlocking.AntiTracking.STRICT,
                cookieBehavior = ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS,
                strictSocial = true
            )
        }
    }

    private fun mapHttpsOnly(opt: HttpsOnlyOption): Int = when (opt) {
        HttpsOnlyOption.OFF -> GeckoRuntimeSettings.ALLOW_ALL
        HttpsOnlyOption.PRIVATE_ONLY -> GeckoRuntimeSettings.HTTPS_ONLY_PRIVATE
        HttpsOnlyOption.ALL -> GeckoRuntimeSettings.HTTPS_ONLY
    }

    private fun applyDohSettings(rs: GeckoRuntimeSettings, s: BrowserSettings) {
        when (s.dohOption) {
            DohOption.OFF -> {
                rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_OFF)
            }
            DohOption.CLOUDFLARE -> {
                rs.setTrustedRecursiveResolverUri("https://mozilla.cloudflare-dns.com/dns-query")
                rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_ONLY)
            }
            DohOption.QUAD9 -> {
                rs.setTrustedRecursiveResolverUri("https://dns.quad9.net/dns-query")
                rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_ONLY)
            }
            DohOption.GOOGLE -> {
                rs.setTrustedRecursiveResolverUri("https://dns.google/dns-query")
                rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_ONLY)
            }
            DohOption.CUSTOM -> {
                if (s.dohCustomUrl.startsWith("https://")) {
                    rs.setTrustedRecursiveResolverUri(s.dohCustomUrl)
                    rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_ONLY)
                } else {
                    // An invalid custom endpoint must not leave a previous resolver active.
                    rs.setTrustedRecursiveResolverMode(GeckoRuntimeSettings.TRR_MODE_OFF)
                }
            }
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_WEB_NOTIFICATIONS,
                    "Web Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_DOWNLOADS,
                    "Downloads",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }
}
