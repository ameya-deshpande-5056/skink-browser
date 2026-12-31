# Skink vs 1DM (`idm.internet.download.manager`) — Feature & Resource Comparison

> **Policy Note:** Do **not** add features from this comparison without explicit user approval. Do **not** suggest changing browser engines.

## Sources & Methodology

- **1DM (decompiled):** `/home/ameya/1dm-decompiled/` (`RECON.md`, `resources/AndroidManifest.xml`, `resources/res/values/strings.xml`, `resources/assets/`, `resources/lib/arm64-v8a/`, `sources/` — 1DM v20.0, `versionCode 30257`).
- **Skink (source & tests):** `/home/ameya/skink-browser/` (`app/src/main/java/org/skink/browser/`, `app/src/test/java/org/skink/browser/`, `docs/STATUS.md`, `docs/REQUIREMENTS.md`, `PARITY.md`).
- **Device measurements:** Connected Android 16 device (`2505DRP06I`, `854dn7qgkbu4eiby`, 7,879,748 KB RAM) with both `org.skink.browser` (`0.1.0`) and `idm.internet.download.manager` (`20.0`) installed.
- **Engine baseline:**
  - **Skink** uses **GeckoView** (`162.0.20261218144139`).
  - **1DM** uses **Android System WebView** (`com.google.android.webview` `159.0.8154.107` on this device; `acr/browser/lightning/` fork).
  - Every difference is labeled **`engine`** (attributable to GeckoView vs WebView) or **`app`** (attributable to the app's own code/UI/monetization).

### Status Legend
- **1DM:** `yes` | `no` | `paid` (requires 1DM+ upgrade) | `unknown` (cannot be confirmed from static decompilation alone)
- **Skink:**
  - `working and tested` — implemented in source **and** covered by unit/Robolectric tests (`./gradlew --no-daemon testDebugUnitTest`, 62 tests per `docs/STATUS.md`; live device verification still pending for several flows)
  - `working (untested)` — implemented in source, no unit test observed (requires device/manual verification)
  - `partial` — implemented with known gaps
  - `planned` — not yet implemented (never counted as working)
  - `missing` — not present
  - `excluded` — explicitly out of scope per `docs/REQUIREMENTS.md`

---

## 1. Comparison Table by Area

### Browser

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Full tabbed browser | yes | `acr/browser/lightning/activity/BrowserActivity.java` | working and tested | `ui/BrowserScreen.kt`, `browser/TabManager.kt`, `TabManagerTest.kt` | app |
| Private / Incognito tabs | yes | `IncognitoActivity.java`, `action_incognito` | working and tested | `TabManager.kt`, `BrowserStorageTest.kt` (private tabs never persisted) | app |
| Session restore & recently closed | yes | `x_lazy_tabs_loaded`, tab persistence in `acr/browser/lightning/` | working (untested) | `TabManager.kt` (`recentlyClosed`, lazy restore), `BrowserStorage.kt` | app |
| Tab groups & close old tabs | unknown | Not observed in `strings.xml` | working (untested) | `TabManager.kt` (`closeOldTabsDays`), `BrowserScreen.kt` (tab-group UI) | app |
| Bookmarks & history | yes | `BookmarkManager.java`, `HistoryDatabase.java` | working (untested) | `data/BrowserStorage.kt` | app |
| Find in page | yes | `BrowserActivity.java` | working (untested) | `TabManager.kt:983` (`findInPage`), `BrowserScreen.kt:205` | app |
| Desktop user-agent mode | yes | `agent_desktop`, `title_user_agent` | working (untested) | `TabManager.kt` (GeckoView `USER_AGENT_MODE_DESKTOP`) | engine |
| Reader mode | yes | `acr/browser/lightning/reading/`, `ReadingActivity` | working (untested) | `TabManager.kt:1007` (`openReaderMode`, `skink-reader` built-in ext) | app |
| Page translation | yes | `resources/assets/page_translator.js`, `PageTranslator.java` | working (untested) | `TabManager.kt:1027` (`sessionTranslation.translate()`) | engine (GeckoView WebTranslation) vs app JS (`page_translator.js`) |
| Password manager (save/fill) | yes | `resources/assets/idm_password_manager.js`, `PasswordDatabase.java` | working and tested (CSV); working (fill) | `KeystoreVault.kt`, `TabManager.kt:754` (`Autofill.Delegate`), `DataPortabilityTest.kt` | app |
| Autofill (addresses/cards) | yes | `tt_autofill`, `tt_autofill_payment_info` | working (untested) | `KeystoreVault.kt` (`AutofillVaultData`), `BrowserScreen.kt:1397` | app |
| Passkeys / WebAuthn | unknown | No privileged allowlist needed for System WebView | missing (blocked) | `docs/STATUS.md` (requires Google Credential Manager privileged allowlist) | engine / platform |
| Add to home screen (shortcut) | yes | `action_add_to_homescreen`, `webpage_shortcut` | working (untested) | `TabManager.kt:1105` (`ShortcutManagerCompat.requestPinShortcut`) | app |
| Picture-in-Picture (PiP) | yes | `action_enter_pip`, `unable_to_request_pip` | working (untested) | `MainActivity.kt:360` (`enterPictureInPictureMode`) | app |
| Voice search | unknown | Search suggestions in `acr/browser/lightning/search/` | working (untested) | `MainActivity.kt:92,324` (`voiceSearchLauncher`) | app |
| Bookmarklets | yes | `allow_bookmarklets_search_suggestion`, `bookmarklet` | unknown | Not explicitly handled in `TabManager.resolveInputToUrl` | app |

### Extensions

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| WebExtensions (MV2 / MV3, AMO `.xpi`) | no | No WebExtension host (WebView limitation) | working (untested) | `extensions/ExtensionManager.kt` (`WebExtensionController`, AMO/`.xpi`, popups/options) | **engine** (GeckoView supports WebExtensions; WebView does not) |
| Userscripts (Greasemonkey / Tampermonkey) | yes | `resources/assets/userscript/`, `UserScript.java` | missing | — (users can install Violentmonkey/Tampermonkey via WebExtension) | app |

### Downloading

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Multi-segment HTTP/HTTPS download | yes | `com/aspsine/multithreaddownload/`, `threadCount` | working and tested | `downloads/SegmentPlanner.kt`, `SegmentPlannerTest.kt` (up to 32 connections, 4 KiB aligned) | app |
| Dynamic splitting & stalled preemption | unknown | Static thread count (`threadCountUser`) | working and tested | `downloads/SegmentPlanner.kt`, `SegmentPlannerTest.kt` | app |
| FTP download | unknown | Not verified in `multithreaddownload` | partial | `DownloadsScreen.kt:759` accepts `ftp://`; `PARITY.md` notes FTP client | app |
| Pause / resume (`.part` staging) | yes | `Resume.java`, `.part` files | working and tested | `DownloadEngine.kt`, `DownloadStoreTest.kt` | app |
| Retries & `Retry-After` | yes | `maxRetries`, `always_retry_download`, `unlimited_retries` | working and tested | `downloads/RetryPolicy.kt`, `DownloadOptionsTest.kt` | app |
| Custom DNS / DoH / DoT | **paid** | `upgrade_required_custom_dns`, `CustomDNSInfo.java` (DoH & DoT) | working and tested (DoH) | `downloads/DohResolver.kt`, `DownloadOptionsTest.kt` (free) | app (1DM paywall) |
| Proxy (HTTP / SOCKS5) | **paid** | `upgrade_required_proxy`, `use_proxy` | working and tested | `downloads/DownloadEngine.kt` (`parseProxy`), `DownloadOptionsTest.kt` (free) | app (1DM paywall) |
| Browser TLS & header camouflage | unknown | `BrowserTabGrabberInfo.java` | working (untested) | `downloads/BrowserCamouflage.kt` | app |
| Site-specific recovery adapters | unknown | Generic grabber / refresh | working and tested | `GoFileAdapter.kt`, `GoogleDriveAdapter.kt`, `MediaFireAdapter.kt` + 3 adapter tests | app |
| Site grabber (crawl & offline save) | yes | `grabber`, `grabber_recursion_level`, `note_use_browser_for_grabber` | working and tested | `downloads/SiteGrabber.kt`, `GrabChunkAssembler.kt`, `RenderedSiteGrabberTest.kt` | app |
| Per-domain rules & concurrent limits | yes | `WebsiteLimit.java`, `DomainPartLimit.java`, `website_concurrent_limit` | working and tested | `DownloadEngine.kt`, `FileNamingAndSecurityTest.kt` | app |
| Session data quota | yes | `data_limit_mb`, `data_usage_limit` | working (untested) | `DownloadTypes.kt`, `DownloadsScreen.kt:770` (`sessionDataLimitBytes`) | app |
| Archive preview / extraction | unknown | — | **excluded** | `docs/REQUIREMENTS.md` (removed at user's request) | app |

### BitTorrent

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Magnet URI & `.torrent` files | yes | `libjlibtorrent.so`, `add_torrent`, `copy_magnet_link` | working and tested | `torrent/TorrentEngine.kt` (`libtorrent4j:2.1.0-39`), `HlsAndTorrentTest.kt` | app |
| DHT / PEX / Encryption | yes | `enable_dht` in `R.java`, `jlibtorrent` `settings_pack` | working (untested) | `TorrentEngine.kt:84-87` (DHT on, PE enabled; LSD off) | app |
| LSD (Local Service Discovery) | yes | `enable_lsd` in `R.java` | disabled | `TorrentEngine.kt:85` (`enable_lsd = false`) | app |
| Sequential download | yes | `sequential_download` in `strings.xml` | working (untested) | `TorrentEngine.kt:139`, `DownloadsScreen.kt:678` | app |
| File selection & path-traversal check | yes | `jlibtorrent` file priorities | working and tested | `TorrentEngine.kt:107`, `TorrentPathValidator.kt`, `HlsAndTorrentTest.kt` | app |
| Unmetered-only upload & ratio stop | unknown | `wifi_only` | working and tested | `TorrentEngine.kt:26,267,288` (`uploadOnlyOnUnmetered`, ratio `1.0`), `HlsAndTorrentTest.kt` | app |

### Media Capture

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| HTML5 `<video>`/`<audio>` & iframe sniffing | yes | `idm_video_player.js` (195 KB), `idm_iframe_agent.js` (118 KB) | working (untested) | Built-in capture WebExtension + `BrowserScreen.kt` (long-press / context menu) | app |
| `blob:` URL & ServiceWorker stream capture | yes | `blob_download_*`, `service_worker_download.js` | working and tested | `BlobChunkAssembler.kt`, `BlobEndReply.kt`, `SwStreamSessionManager.kt` + tests | app |
| HLS (`.m3u8`) + AES-128 + FFmpeg remux | yes | `libffmpegkit.so`, `libav*.so`, `m3u8` refs | working and tested | `HlsDownloader.kt`, `HlsPlaylistParser.kt`, `NativeRemuxer.kt`, `HlsAndTorrentTest.kt` | app |
| DASH (`.mpd`) + multi-period + subtitles + remux | yes | `libffmpegkit.so`, `av_merge_audio_video`, `mpd` refs | working and tested | `DashDownloader.kt`, `DashManifestParser.kt`, `SidxParser.kt`, `DashAndGrabberTest.kt`, `SidxAndDrmTest.kt` | app |
| DRM detection & refusal | unknown | — | working and tested | `DashManifestParser.kt`, `HlsPlaylistParser.kt`, `SidxAndDrmTest.kt` | app |
| Read aloud (TTS) | yes | `text_to_speech` in `strings.xml` (no `TextToSpeech` ref in `idm/`/`acr/`) | working (untested) | `features/ReadAloudController.kt` | app |
| PDF viewing / print | yes | PDF guard in `idm_video_player.js` | working (untested) | `features/PdfFilePrintAdapter.kt` | app |
| `yt-dlp` / YouTube extraction | unknown | No `yt-dlp` bundled | **excluded** | `docs/REQUIREMENTS.md` (removed at user's request) | app |

### Queues and Scheduling

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Named queues & concurrency limits | yes | `concurrent_download_limit`, `MainActivity` tabs | working and tested | `DownloadScheduler.kt`, `SwStreamAndSchedulerTest.kt` (`Main` queue + Queue Manager) | app |
| Time-based scheduler & weekday windows | yes | `add_scheduler`, `use_system_alarm_clock_for_scheduling` | working and tested | `DownloadScheduler.kt`, `DownloadStoreTest.kt` | app |
| Metered / Wi-Fi only network policy | yes | `wifi_only`, `wifi_and_mobile_data` | working (untested) | `DownloadScheduler.kt:22,68`, `MainActivity.kt:133` (`Allow`, `HoldNew`, `PauseActive`) | app |
| Global & alternate speed limits | yes | `getDownLimit`, `downLimitScheduler` | working (untested) | `DownloadEngine.kt`, `DownloadsScreen.kt` (alternate speed limit toggle) | app |
| Wake lock / exact alarm for sleep | yes | `acquire_wake_lock_desc`, `SCHEDULE_EXACT_ALARM` in manifest | unknown / partial | `DownloadService.kt` foreground service; no `SCHEDULE_EXACT_ALARM` verified | app |

### Files and Storage

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Choose download location (SAF / MediaStore) | yes | `change_download_location`, `MANAGE_EXTERNAL_STORAGE` | working (untested) | `FileNaming.kt`, `DownloadStore.kt`, `DownloadsScreen.kt` (MediaStore move) | app |
| Magic-byte sniffing & semantic naming | unknown | `automatically_rename_file_start_add_download_if_download_exists_different_size` | working and tested | `FileNaming.kt`, `FileNamingAndSecurityTest.kt` (64-byte magic table) | app |
| Checksum verification (MD5/SHA-256/512) | yes | `validate_file_checksum`, `md5_checksum` | working (untested) | `DownloadTypes.kt:126` (`checksumAlgorithm`), `DownloadsScreen.kt:640` | app |
| Backup & restore / data portability | yes | `backup_and_restore`, `backup_scheduler` | working and tested | `features/DataPortability.kt` (HTML/CSV + encrypted backup), `DataPortabilityTest.kt` | app |
| Post-download "Open with" action | yes | `MainActivity` | working (untested) | `DownloadsScreen.kt` (FileProvider `ACTION_VIEW`) | app |

### Privacy

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Tracking protection | unknown | `validate_https_trackers` | working (untested) | `SkinkApplication.kt:30,64` (GeckoView `ContentBlocking.AntiTracking.STRICT`) | engine |
| Safe Browsing | yes | `enable_safe_browsing` (WebView Safe Browsing) | working (untested) | `SkinkApplication.kt:35,68` (`ContentBlocking.SafeBrowsing`) | engine |
| HTTPS-Only mode | partial | `pm_https_only` (password manager only) | working (untested) | `SkinkApplication.kt:51,79` (`HTTPS_ONLY` / `HTTPS_ONLY_PRIVATE`) | engine |
| Global Privacy Control (GPC) | no | Not found in `strings.xml` or `sources/` | working (untested) | `SkinkApplication.kt:78` (`setGlobalPrivacyControl(true)`) | engine |
| Built-in adblocker + element picker | yes | `resources/assets/adblocker/`, `element_picker.js` | missing (use uBlock Origin) | Relies on GeckoView WebExtension (`uBlock Origin`) | app vs engine |
| Clear browsing data & clear on exit | yes | `clear_cache`, `clear_cookies_exit`, `clear_history_exit` | working (untested) | `BrowserStorage.kt:97`, `MainActivity.kt:392` (`clearDataOnExit`) | app |
| Biometric lock | yes | `biometric_prompt_message`, `androidx.biometric` | working and tested (setting) | `MainActivity.kt:398` (`BiometricPrompt` for private tabs), `BrowserStorageTest.kt` | app |
| Private-tab screenshot blocking (`FLAG_SECURE`) | unknown | — | working (untested) | `MainActivity.kt:261`, `BrowserStorage.kt:99` (`blockScreenshotsInPrivate`) | app |
| SSRF / private-IP redirect blocking | unknown | — | working and tested | `DownloadEngine.kt`, `FileNamingAndSecurityTest.kt` | app |
| WebRTC leak protection | yes | `resources/assets/android_bridge.js` | unknown | No custom WebRTC toggle verified in `TabManager.kt` | engine / app |
| Ads / telemetry | **ads present** | `sources/yads/` (ad mediation), `ad.html` | **none** | No ads, no analytics, no telemetry (`docs/REQUIREMENTS.md`) | app |

### UI and Settings

| Feature | 1DM | 1DM Source | Skink | Skink Source | Cause |
| :--- | :--- | :--- | :--- | :--- | :--- |
| Dark mode | yes | `toggle_dark_mode_browser`, `black_theme`, `webview_dark_mode` | working and tested | `SkinkTokens.kt`, `SettingsScreen.kt`, `UiScreenshotTest.kt` | app |
| Custom theme colors | **paid** | `upgrade_required_theme` | partial | Material 3 tokens in `SkinkTokens.kt` (no user color picker) | app |
| Top / bottom toolbar toggle | yes | `BrowserActivity` | working (untested) | `BrowserStorage.kt:89` (`bottomToolbar = true` default) | app |
| Floating download bubble (`SYSTEM_ALERT_WINDOW`) | yes | `SYSTEM_ALERT_WINDOW` in manifest | missing | Foreground service notification only | app |
| Home-screen widget | yes | `add_home_screen`, `add_to_shortcuts` | working (untested) | `features/SkinkWidgetProvider.kt` | app |
| Start-page shortcuts editor | yes | `homepage.js`, `ShortcutMenuStripAdapter.java` | working (untested) | `BrowserStorage.kt:103`, `BrowserScreen.kt` | app |
| In-app self-updater | unknown | Play Store distribution | working and tested | `update/AppUpdater.kt`, `AppUpdaterTest.kt` (GitHub Releases + SHA-256) | app |
| Keystore-encrypted credential vault | unknown | `Pbkdf2HmacSha256.java` | working (untested) | `features/KeystoreVault.kt` (`AES-256-GCM`) | app |
| Custom launcher icons | yes | `LauncherAlt01`..`LauncherAlt04` in manifest | missing | Single launcher icon | app |

---

## 2. APK Size, Installed Size & Memory (Measured on Device)

Measured on **`2505DRP06I`** (Android 16, 7,879,748 KB total RAM) via `adb shell ls -l`, `adb shell dumpsys diskstats`, and `adb shell dumpsys meminfo`:

| Metric | Skink (`org.skink.browser` `0.1.0`) | 1DM (`idm.internet.download.manager` `20.0`) | Notes |
| :--- | :--- | :--- | :--- |
| **Release APK (`arm64-v8a`)** | **239.13 MiB** (`250,742,413` B) | **86.57 MiB** (`90,772,548` B) | Skink bundles GeckoView + `ffmpeg-ssl` + `libtorrent4j`; 1DM uses System WebView |
| **Release APK (`armeabi-v7a`)** | **193.48 MiB** (`202,881,953` B) | not present | Measured from `app/build/outputs/apk/release/app-armeabi-v7a-release.apk` |
| **Installed App Code (`diskstats`)** | **250.38 MiB** (`262,542,848` B) | **277.08 MiB** (`290,539,008` B) | Includes ART/oat compiled code; 1DM's compiled footprint exceeds Skink's despite smaller APK |
| **Installed Data (`diskstats`)** | **70.91 MiB** (`74,354,688` B) | **248.11 MiB** (`260,161,536` B) | User/app data on this device |
| **Installed Cache (`diskstats`)** | **21.98 MiB** (`23,052,288` B) | **49.21 MiB** (`51,601,408` B) | — |
| **Total Installed (`app + data`)** | **321.29 MiB** | **525.19 MiB** (+ `com.google.android.webview` `252.88 MiB` shared system pkg) | — |
| **Background / Cached PSS (`dumpsys meminfo`)** | **136,084 KB** (~132.9 MiB; Swap PSS: 120,698 KB) | **380,015 KB** main + **41,352 KB** `:DownloadService` + **19,912 KB** `webview:sandboxed_process0` + **4,152 KB** `webview_zygote` = **445,431 KB** (~435.0 MiB; main Swap PSS: 335,229 KB) | Snapshot taken while both apps were backgrounded/cached on device (Skink had 0 active GeckoView tab processes; 1DM had 2 WebViews + `:DownloadService` alive) |
| **Active-tab RAM & live page speed** | **not measured** | **not measured** | Device was locked/launcher-idle; requires interactive foreground run on identical test pages |

---

## 3. Where Skink Is Ahead

1. **Real WebExtensions (MV2 & MV3, AMO / `.xpi`)** *(engine)* — Runs full extensions like uBlock Origin rather than being limited to userscripts and static filter lists.
2. **Zero ads, zero telemetry, no paywalls** *(app)* — 1DM gates Custom DNS (DoH/DoT), Proxy, and custom Themes behind 1DM+ (`upgrade_required_*`) and bundles `yads/` ad mediation. Skink includes DoH, HTTP/SOCKS5 proxy, and Material 3 dark/light themes free and MIT-licensed.
3. **Privacy-by-default engine & app controls** *(engine + app)* — Strict Tracking Protection, HTTPS-Only mode, Global Privacy Control (`GPC`), `FLAG_SECURE` private-tab screenshot blocking, biometric lock on private tabs, and strict RAM-only private-tab / private-download isolation (`DownloadStoreTest`, `BrowserStorageTest`).
4. **Download engine correctness & security** *(app)* — 4 KiB-aligned `SegmentPlanner` with dynamic splitting and stalled-worker preemption, SSRF private/loopback IP pinning, 64-byte magic-byte file sniffing, isolated & unit-tested GoFile/Google Drive/MediaFire recovery adapters, and `TorrentPathValidator` path-traversal blocking.
5. **Smaller compiled app code footprint** *(app)* — Despite bundling GeckoView, `ffmpeg-ssl`, and `libtorrent4j`, Skink's installed `app` size on device (`250.38 MiB`) is smaller than 1DM's compiled `app` size (`277.08 MiB`).
6. **Modern Material 3 Compose UI & accessibility** *(app)* — Verified at 200% font scale and light/dark via Robolectric screenshot tests (`UiScreenshotTest`), with 48 dp touch targets and no legacy Holo/AppCompat clutter.

---

## 4. Gaps Ranked by User Value, Memory Cost & Maintenance Effort

*(Informational only — do **not** implement without explicit user approval.)*

| Rank | Gap (in 1DM, missing/partial in Skink) | User Value | Memory Cost | Maintenance Effort | Notes |
| :---: | :--- | :--- | :--- | :--- | :--- |
| **1** | **Device verification of existing features** | **High** | Zero | Low | Most browser/download features already exist in code (`docs/STATUS.md`), but live device tests are still pending. |
| **2** | **Built-in adblocker + visual element picker** | **Medium** (uBlock Origin via WebExtension already covers this) | Medium (filter lists in RAM if built-in) | High | Better served by recommending uBlock Origin than maintaining a custom filter engine. |
| **3** | **Userscripts (Greasemonkey/Tampermonkey)** | **Medium** | Low–Medium | Medium | Already achievable via Violentmonkey/Tampermonkey WebExtension on GeckoView. |
| **4** | **Exact-alarm / wake-lock scheduled downloads** | **Medium** | Low | Low–Medium | Ensures scheduled queues fire reliably during Doze (`SCHEDULE_EXACT_ALARM`). |
| **5** | **WebRTC leak-protection toggle** | **Low–Medium** | Zero | Low | Expose GeckoView media/ICE preference if needed. |
| **6** | **Floating download bubble (`SYSTEM_ALERT_WINDOW`)** | **Low** | Medium (overlay window) | Medium | Android 14+ restricts overlay UX; ongoing notification is cleaner. |
| **7** | **Custom theme color picker / alt launcher icons** | **Low** | Zero | Low | Cosmetic only. |

---

## 5. Checklist of Unknowns — Try in 1DM Yourself (On Device)

1. **Active-tab RAM (1DM + WebView vs Skink + GeckoView):** Open the same heavy page (e.g., news site or YouTube) in both apps in the foreground and run `adb shell dumpsys meminfo` for `org.skink.browser` (and any `:tab` / `gecko` process) vs `idm.internet.download.manager` + `com.google.android.webview:sandboxed_process*`.
2. **Download speed & segment efficiency:** Download the same large test file (e.g., 500 MB ISO/ZIP) on the same Wi-Fi network in both apps; compare speed and resume behavior after toggling airplane mode.
3. **Media capture on identical HLS/DASH/blob pages:** Open the same `.m3u8` and `.mpd` test streams in both browsers and compare detection reliability, audio/video muxing, and output playability.
4. **1DM+ paid gates:** Verify in 1DM's settings whether Custom DNS, Proxy, and Themes prompt `Upgrade required!` in your installed build.
5. **1DM Read Aloud (TTS):** Check whether 1DM's `text_to_speech` string corresponds to a working page Read Aloud UI (no `TextToSpeech` call was found in `idm/` or `acr/`).
6. **1DM FTP & Site Adapters:** Test an `ftp://` link and a MediaFire/GoFile/Google Drive link in 1DM to see if it handles them or fails.
7. **Skink live device checklist:** Run the pending device verification items in `docs/STATUS.md` (session restore, blob/HLS/DASH downloads, torrent magnet/file, extensions, PiP, biometric lock, TalkBack).
