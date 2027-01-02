# Skink Browser — Architecture

## Module Structure
Single `:app` module (`app/build.gradle.kts`) to keep build memory low and maintenance minimal:
- `org.skink.browser.SkinkApplication` — Initializes shared `GeckoRuntime` (Strict Tracking Protection, Safe Browsing, HTTPS-Only, DoH, GPC, notification channels).
- `org.skink.browser.MainActivity` — Single `FragmentActivity` hosting Compose UI, file/permission/`.xpi`/`.torrent`/voice launchers, PiP on leave, `onTrimMemory` tab/buffer throttling.
- `browser/TabManager.kt` — `GeckoSession` lifecycle, tab groups, search, recently closed, tab unloading, reader extension lazy-install, translations, PDF/print, WebNotifications, search suggestions.
- `extensions/ExtensionManager.kt` — `WebExtensionController` wrapper for MV2/MV3 install, prompts, actions, popups, options, private toggle, updates.
- `downloads/` — `DownloadEngine.kt` (32-conn multipart HTTP/HTTPS/FTP + `.part` atomic staging), `DownloadHttpClients.kt` (shared proxy/DoH/SSRF DNS & literal-IP policy), `FtpDownloader.kt` (passive FTP), `SegmentPlanner.kt`, `FileNaming.kt`, `BrowserCamouflage.kt`, `HlsPlaylistParser.kt`, `HlsDownloader.kt`, `DashDownloader.kt`, `NativeRemuxer.kt` (`cpp/skink_remux.c` -> LGPL-2.1 `ffmpeg-ssl`), `SwStreamSessionManager.kt`, `DownloadScheduler.kt`, `DownloadService.kt`, `DownloadFolderAccess.kt` (SAF), `DownloadFileActions.kt` (FileProvider/intents).
- `downloads/sites/` — Isolated `MediaFireAdapter`, `GoogleDriveAdapter`, `GoFileAdapter`, and `SiteAdapterRegistry.recoverSafely(...)`.
- `torrent/` — `TorrentEngine.kt` (`libtorrent4j` `SessionManager`, lazy start/stop, persistence excluding private tabs, 4 GB caps) and `TorrentPathValidator.kt`.
- `features/` — `KeystoreVault.kt`, `DataPortability.kt`, `ReadAloudController.kt`, `PdfFilePrintAdapter.kt`, `SkinkWidgetProvider.kt`.
- `ui/` — `theme/SkinkTokens.kt`, `theme/ChromeTheme.kt` (Chrome Refresh palettes + `isTabletLayout`), `adaptive/SkinkAdaptive.kt`, `components/SkinkComponents.kt`, `components/ChromeTabShape.kt`, `screens/` (`BrowserScreen.kt`, `BrowserToolbar.kt`, `AddressEditor.kt`, `TabSwitcherScreen.kt`, `DownloadsScreen.kt`, `DownloadDetails.kt`, `DownloadDialogs.kt`, `DownloadChromeComponents.kt`, `FilesScreen.kt`, `ExtensionsScreen.kt`, `SettingsScreen.kt`, `SettingsChromeComponents.kt`, `LibraryScreens.kt`, `ReaderModeSheet.kt`, `ReadingListSheet.kt`, `BrowserSurfaces.kt`).
- `update/` — `AppUpdater.kt` (GitHub Releases + SHA-256 + signing cert check + `PackageInstaller`) and `InstallResultReceiver.kt`.

## Non-Obvious Traps
1. **`compileSdk = 37.2`:** GeckoView `162.x` and Compose `1.13.1` require minor SDK `37.2` (not `37.0`).
2. **GeckoView 162 API quirks:** `setGlobalPrivacyControl`, `setTrustedRecursiveResolverMode`, `setTrustedRecursiveResolverUri` are Java methods (not Kotlin property setters). `session.webExtensionController.setTabDelegate(...)` lives on the session, not `WebExtension`.
3. **Prefab FFmpeg target:** `io.github.yearsyan:ffmpeg-ssl` exports CMake target `ffmpeg::ffmpeg` (not `ffmpeg::avformat`).
4. **Local JVM unit tests:** Use `java.util.Base64` (not `android.util.Base64`) so crypto/portability code runs in JVM tests without mocking.
5. **Partial file safety:** `DownloadEngine` must validate HTTP status and `Content-Type` *before* opening/truncating `.part` so HTML interstitials never corrupt partial downloads.
