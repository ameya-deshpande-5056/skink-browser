# Changelog

All notable changes to Skink Browser are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.0.3] - 2027-01-02

Release tag: [v0.0.3](https://github.com/ameya-deshpande-5056/skink-browser/releases/tag/v0.0.3) · Compare: [v0.0.2...v0.0.3](https://github.com/ameya-deshpande-5056/skink-browser/compare/v0.0.2...v0.0.3)

### Added

#### Desktop Chrome Tablet Shell & Navigation
- Strict `isDesktopTabletLayout(maxWidth)` gate (`smallestScreenWidthDp >= 600 && maxWidth >= 600.dp`) routed across every screen and chrome bar so landscape phones stay strictly on the compact phone layout.
- Full-width desktop Chrome shell on tablets: removed permanent left `NavigationRail` and right-hand split drawer; internal pages (`Downloads`, `Bookmarks`, `History`, `Extensions`, `Files`, `Settings`) now open full-width as browser tabs with centered `960.dp` content containers and canonical `about:*` URLs (`about:settings`, `about:files`, `about:bookmarks`, `about:extensions`, `about:downloads`, `about:history`, `about:newtab`, `about:blank`, plus legacy `skink://` input compatibility).
- Inline tablet omnibox editing (`BasicTextField` directly inside the `34.dp` toolbar pill with one-shot select-all, trailing clear/mic icon, and in-window `surfaceContainerHigh` anchored suggestions dropdown strictly below the toolbar with open-tab and `about:*` quick matches).
- Full 5-section desktop overflow menu (`DesktopOverflowMenuPopup`, `280.dp`, `12.dp` rounded corners, window-coordinate anchored below the toolbar) with `Tabs`, `Library` (enabled extension count), `Page tools` (split `Save as PDF` / `Print`), inline `Zoom` row + `50%`–`200%` (`5%` step) slider + fullscreen toggle (also added to phone overflow menu), and `Settings` footer. Shortcut hints shown only for registered hardware keyboard shortcuts.
- Per-host page zoom (`SiteSettingEntry.zoomPercent` for normal tabs; strictly in-memory `privateHostZoom` cleared when the last private tab closes for private tabs) applied via `GeckoRuntimeSettings.fontSizeFactor`.
- Compact headerless `340.dp` anchored WebExtension popup (`Popup` with `clippingEnabled = false` and `BelowToolbarPopupPositionProvider`) right-aligned beneath the clicked toolbar extension icon on tablet.
- Forward navigation button added directly beside Back on the compact phone toolbar (portrait and landscape).
- Drag-to-reorder tabs (`detectDragGesturesAfterLongPress` + smooth shifting `reorderTabByOffset`) on both phone/tablet `TabGridCard` (plus `Move earlier` / `Move later` menu actions) and tablet `BrowserTabStrip`.
- Centered desktop `NewTabPage` (`36.sp` `Skink` wordmark, `560.dp` pill search bar, `48.dp` circular shortcut tiles).

#### Favicons
- Origin-keyed `FaviconCache` (`scheme://host[:port]`): `128`-entry in-memory LRU (`<= 64px`) + normal-mode disk cache (`cacheDir/favicons/<sha256(origin)>.png`), strict in-memory private isolation, `256 KiB` cap, and `inJustDecodeBounds` + power-of-2 downsampling.
- Declared page icon extraction (`link[rel*="icon" i], link[rel="apple-touch-icon-precomposed" i]`) via `skink-capture` with safe HTTP/HTTPS fetching through `DownloadHttpClients`, browser `Accept`/`User-Agent`/`Referer` headers, and fallback retry after `/favicon.ico` 404s.
- Reactive `SiteFavicon` composable wired into tablet tab strip, phone/tablet tab switcher, New Tab shortcuts, Recently Closed, Bookmarks, History, and Reading List.

#### Privacy
- Upgraded Enhanced Tracking Protection from a binary Strict switch to a 3-level selector (`Off`, `Standard` default, `Strict`) with dynamic `Tracking: Off/Standard/Strict` status chip and GeckoView `ContentBlocking` preset mapping (`AntiTracking`, `CookieBehavior`, `strictSocialTrackingProtection`).
- Per-site Tracking Protection toggle inside `Page information` with immediate tab reload (persisted in `SiteSettingEntry` for normal tabs; strictly in-memory `privateTrackingExemptHosts` for private tabs).

### Fixed
- **Desktop mode (`viewportMode`):** Set both `userAgentMode` and `viewportMode` (`VIEWPORT_MODE_DESKTOP` / `VIEWPORT_MODE_MOBILE`) in `createSessionTab` and `toggleDesktopMode()` so responsive sites (e.g., `nyaa.si`) properly switch to desktop layout.
- **Tablet overflow menu crash:** Removed nested `verticalScroll` inside Material 3 `DropdownMenu` and moved `DesktopOverflowMenuPopup` out of the toolbar `Row` to fix both the collapsed `weight(1f)` omnibox and clipped menu height.
- **Immediate omnibox URL feedback:** Updated `loadInput`, `loadInActiveTab`, and `onPageStart` to display the target URL immediately instead of waiting for GeckoView's `onLocationChange`.
- **Omnibox tap/cursor editing:** Constrained the tablet suggestions scrim strictly below `toolbarBottomInWindow`, gated toolbar swipe-to-switch off while editing, and guarded one-shot `selectAll()`.
- **Double status-bar gaps & back arrows:** Added `embedded` flag on internal screens to skip duplicate `statusBarsPadding()` when embedded beneath the tablet chrome, and hid top-level back arrows on `Files` and `Settings` tabs.
- **Dark-on-dark text & alignment:** Added explicit `contentColor = onBackground/onSurface` on root shells and internal screen `Surface`s, fixed `SkinkStateView` / `Start shortcuts` / `Recently closed` contrast, removed the duplicate `Normal / Private` toggle bar in `TabSwitcherScreen`, removed the stray right-side `⋮` in `BrowserTabStrip`, refined tab title overflow fade (`BlendMode.DstIn`), trailing divider, and bare `+` button, compacted `Search with` engine chips to centered `32.dp` pills, and standardized spacing/dividers in `Settings > About and diagnostics`.

---

## [0.0.2] - 2027-01-02

Release tag: [v0.0.2](https://github.com/ameya-deshpande-5056/skink-browser/releases/tag/v0.0.2) · Compare: [v0.0.1...v0.0.2](https://github.com/ameya-deshpande-5056/skink-browser/compare/v0.0.1...v0.0.2)

### Added

#### Browser, Tabs & Landscape
- In-memory live tab preview thumbnails (`TabThumbnailCache`, `LruCache`, max width `420px`, `RGB_565` for normal tabs, zero disk serialization) captured on page-load completion, tab switch, and tab-switcher open. Private thumbnails clear automatically when the last private tab closes or on `onStop()` when biometric lock is enabled.
- Horizontal swipe-to-close gesture on tab cards (`Animatable` + `VelocityTracker`, `35%` width or fling threshold, alpha fade, haptic feedback, spring-back below threshold) and enhanced toolbar swipe-to-switch (`56.dp` / fling threshold, horizontal slide feedback, haptic feedback).
- Phone landscape ergonomics: `isPhoneLandscape(maxWidth)` helper, slimmer `44.dp` compact toolbar / `34.dp` omnibox, `displayCutoutPadding()`, scroll-to-collapse toolbar offset (`nestedScroll`), adaptive multi-column tab grid (`GridCells.Adaptive(180.dp)`), expanded modal sheets in landscape, and centered `640.dp` Reader Mode width.

#### Downloads & BitTorrent
- Automatic 1DM-style file-type subfolder categorization (`DownloadCategoryResolver`: `Videos`, `Music`, `Images`, `Documents`, `Compressed`, `Programs`, `Torrents`, `General`) with synchronized SAF folder creation, `categorizeDownloadsByType` toggle in Download Settings, and unit tests.
- Onboarding SAF download-folder setup step (`ACTION_OPEN_DOCUMENT_TREE`) with live folder name readout, `Skip for now`, and persistent URI reuse.
- Direct `magnet:` routing from GeckoView `onLoadRequest`, `onExternalResponse`, omnibox submission, cold/warm Android `ACTION_VIEW` intents, and Downloads `+` dialog into a centered **Add Magnet Torrent** `Dialog` (replacing the swipe-dismissable bottom sheet so scrolling/toggling never dismisses it).
- Metadata-only `libtorrent4j` fetch (`fetchMagnetMetadata`) with explicit DHT bootstrap nodes, `listen_interfaces`, collapsible tri-state folder/file tree (`TorrentFileTree`), per-file `Skip`/`Normal`/`High` priorities, Sequential & Streaming toggles, IP-visibility warning, private-tab confirmation, and `Add & retry` fallback.
- Wired previously disconnected backend actions: in-place expired-URL replacement (`DownloadEngine.replaceExpiredUrlAndResume`), `Add saved password` + copy actions (`TabManager.addCredential`), and interactive `Streaming-oriented` switch (`TorrentEngine.setStreaming`).

#### Extensions & Diagnostics
- Loaded real extension icons (`meta.icon` and `action.icon` bitmaps) across the toolbar, extension cards, details pane, and permission prompt dialog.
- Non-blocking floating toast pill with spinner during `.xpi` download/install (`isInstalling` / `installStatusMessage`).
- Multi-icon phone toolbar (up to 3 pinned extensions) and real `Pin to toolbar` toggle (`pinnedIds` / `togglePinned`).
- Local-only **About & diagnostics** upgrade (`DiagnosticsStore`): exact versions and licenses for all 15 external dependencies, uncaught crash handler saving `crash_<ts>.log` to `filesDir/diagnostics/` (max 20 files), on-device `Record log snapshot`, view dialog, SAF `Save`, `Share`, `Delete`, and `Clear all`.
- In-app Markdown **Release notes / Changelog** viewer in `Settings > About and diagnostics` linking directly to tagged GitHub Releases.

#### Multi-ABI Releases
- Added `x86_64` and `universal` signed APK outputs alongside `arm64-v8a` and `armeabi-v7a`, with ABI-safe updater fallback (`AppUpdater`).

### Fixed
- **Extension popups:** Registered per-tab `session.webExtensionController.setActionDelegate(...)`, re-bound delegates on already-open tabs after `refreshExtensions()`, merged `defaultActions` via `withDefault`, and called `WebExtensionController.setTabActive(session, true)` on tab activation.
- **Extension install crash:** Fixed HotSwan's broken `Lkotlin/Array;` dispatch stub for `ExtensionManager.safeList` by marking it `private inline fun`.
- **Extension badge clipping:** Removed outer `CircleShape` clip on `ExtensionToolbarBadgeButton` and upgraded badge text contrast (`primary`/`onPrimary`, `9.sp` bold).
- **Page translation:** Attached `session.translationsSessionDelegate` so `translateCurrentPage()` passes the real detected `docLangTag` instead of `""`.
- **Voice search visibility:** Added `<queries>` for `android.speech.action.RECOGNIZE_SPEECH` in `AndroidManifest.xml` and improved the missing-speech-app message.
- **UI geometry & insets:** Eliminated duplicate address bars while editing, removed bordered extension rows, added `WindowInsets.safeDrawing` `Scaffold` in `DownloadDetails`, fixed `Open with` button contrast, and replaced heavy borders with tonal surface steps across `NewTabPage`, `TabSwitcherScreen`, `DownloadsScreen`, `SettingsScreen`, and `ExtensionsScreen`.

---

## [0.0.1] - 2027-01-02

Release tag: [v0.0.1](https://github.com/ameya-deshpande-5056/skink-browser/releases/tag/v0.0.1)

Initial public release of Skink Browser (`org.skink.browser`).

### Added

#### Browser & Privacy
- Android browser built with Kotlin, Jetpack Compose (Material 3), and Mozilla GeckoView `162.0.20261218144139` (`minSdk = 26`, `compileSdk = 37.2`, `targetSdk = 37`).
- Tabs, private tabs (excluded from disk, optional biometric lock, screenshot blocking), tab groups with color labels, tab search, drag-handle reordering, recently closed reopen, tab pinning/duplication, close-other-tabs, and tab unloading under memory pressure.
- Reader mode (`ReaderExtractor` + `ReaderModeSheet`) with theme/font/scale controls, reading list with offline save (`ReadingListSheet`), on-device page translation, read aloud (lazy `TextToSpeech`), PDF export & print, find in page, desktop mode, fullscreen video, file upload, PiP, home screen shortcuts, and search widget.
- Chrome Refresh Material 3 visual theme (`ChromeTheme`, `ChromeTabShape`) with distinct light, dark, and private palettes, pill omnibox, compact phone & expanded tablet toolbars, navigation rail, resizable side panels, and hardware keyboard shortcuts.
- Adaptive layout detection via `isTabletLayout(maxWidth)` (`smallestScreenWidthDp >= 600 && maxWidth >= 600.dp`) so phones in landscape stay compact while tablets collapse cleanly in narrow split-screen windows.
- Enhanced Tracking Protection (Strict), Safe Browsing, HTTPS-Only mode, DNS-over-HTTPS (presets + custom HTTPS URL validation), Global Privacy Control (GPC), autoplay blocking, clear data on exit, and local AES-256-GCM Keystore vault.
- Global HTTP/SOCKS proxy and DoH settings shared across downloads, Reader mode, offline reading-list save, search suggestions, and site grabbing (`DownloadHttpClients`).
- Chrome/Firefox bookmark HTML & password CSV import/export and encrypted local backup/restore (`DataPortability`).
- External link routing prompts (`mailto:`, `tel:`, custom schemes), share text, and web search intents.
- Built-in GitHub Releases self-updater (`AppUpdater`) with SHA-256 checksum and signing certificate verification, download progress/cancellation, 60-day build staleness warning, and cache cleanup on install success.

#### Extensions
- Manifest V2 & V3 WebExtension support via GeckoView `WebExtensionController`: AMO and local `.xpi` install, permission prompts, toolbar actions & popups, options pages, private-mode toggle, enable/disable/remove, and update checks.
- Chrome Refresh `ExtensionsScreen` with search filtering, two-pane tablet layout, and rounded dialogs/popovers.
- Built-in privileged capture extension for download interception, chunked `blob:` link/media downloads, and rendered DOM capture for the site grabber.

#### Download Manager (qtIDM Parity)
- Multi-connection HTTP/HTTPS engine (up to 32 connections) with 4 KiB dynamic segment splitting, stalled-worker preemption, sparse `.part` staging, disk-space preflight, Range-ignore fallback, checksum verification, and crash-durable persistence (`DownloadEngine`, `DownloadStore`).
- Passive-mode FTP downloader (`FtpDownloader`) with `PASV`/`EPSV`, `SIZE`, `REST` resume, CRLF/NUL injection protection, control-address data socket hardening, and SSRF validation.
- Shared `DownloadHttpClients` network policy with DNS validation, SSRF blocking for both DNS answers and literal private/loopback IPv4/IPv6 addresses, redirect limits, cross-origin header stripping, proxy support, and JSON DoH resolution (A + AAAA).
- Browser TLS/header camouflage (`BrowserCamouflage`), 64-byte magic-byte sniffing, semantic naming (`FileNaming`), and automatic category assignment.
- Named queues, priorities, scheduling windows, exact-time wakeups (`AlarmManager` + `WorkManager` fallback), per-domain rules, aggregate & alternate speed limits, session data quota, and metered-network policies with automatic resume on unmetered.
- Native multi-threaded HLS/M3U8 downloader (`EXT-X-MAP` init segments, `EXT-X-BYTERANGE`, AES-128-CBC decryption) and DASH (`.mpd`) downloader (`SegmentBase` byte ranges, multi-period, subtitles) with LGPL-2.1 FFmpeg JNI remuxing (`ffmpeg-ssl:8.1.3-r1`, `skink_remux.c`).
- Isolated expired-URL recovery adapters for MediaFire, Google Drive, and GoFile (`downloads/sites/`).
- Static & JS-rendered same-origin site grabber with progress dialog and cancel/restore handling.
- Storage Access Framework (SAF) download folder support (`ACTION_OPEN_DOCUMENT_TREE`) with conflict policies (`AUTO_RENAME`, `OVERWRITE`, `SKIP`), access-loss banner, and dedicated `FilesScreen` browser.
- ServiceWorker stream session manager (`SwStreamSessionManager`) with 32 KiB chunking.
- Process-singleton lifecycle for `DownloadEngine`, `DownloadScheduler`, and `TorrentEngine` in `SkinkApplication`.
- Chrome Refresh Download Manager UI with two-pane tablet list-detail, segment map bar, tabular numerals, queue filter chips, swipe actions, and expired-URL recovery banners.

#### BitTorrent (`libtorrent4j`)
- Native `libtorrent4j:2.1.0-39` BitTorrent client (`arm64-v8a` & `armeabi-v7a`) integrated into the download list, queues, speed limits, and metered-network rules.
- Magnet links and `.torrent` file picker read directly in memory (with stale `picked_*.torrent` cache cleanup on startup).
- Per-file selection & priorities (`Skip`/`Normal`/`High`), sequential and streaming modes, move storage while downloading, automatic post-download move, piece/tracker/peer details, DHT/PEX/protocol encryption, and path-traversal blocking.
- Persistence across restarts (`torrents.json` + metadata) with private-tab torrents strictly excluded from disk.
- Privacy-safe defaults: ask before adding, IP-visibility warning, upload only on unmetered networks, stop seeding at ratio `1.0`, and dedicated private-tab confirmation.

### Changed
- Enabled ABI splits (`arm64-v8a`, `armeabi-v7a`) for all build types (not just release) and `packaging.jniLibs.useLegacyPackaging = true` (`extractNativeLibs="true"`) to compress native libraries inside APKs (debug `arm64-v8a` APK reduced from 707 MB → 266 MB → 147 MB).
- Default `versionName` in `app/build.gradle.kts` set to `0.0.1`.
- Fixed `FileProvider` `file_paths.xml` exposure (`Download/` singular) and centralized safe open/share intents in `DownloadFileActions.kt`.
- Hardened R8/ProGuard rules to preserve `org.libtorrent4j.swig` director methods.
- Fixed GeckoView `onRelease` session cleanup and switched tab preview capture to `GeckoView.capturePixels()` with `DisposableEffect` bitmap recycling.
- Fixed duplicate lazy-list keys across tab switcher, session restore, and download/torrent lists.
- Fixed toolbar address bar height expansion (`BrowserToolbar.kt`) and address editor full-screen inflation.

### Known Limitations & Explicit Exclusions
- **Passkeys:** Not working until Google approves `org.skink.browser` in the Credential Manager privileged browser allowlist.
- **Cookie Banner Handling:** GeckoView removed `cookieBannerMode` in v132+; use uBlock Origin's *EasyList Cookie* filter list.
- **Archive Preview/Extraction & `yt-dlp`:** Explicitly excluded by project requirements.
- **In-Page Autofill:** `TabManager.kt` `Autofill.Delegate` is currently a stub; password CSV import/export, `KeystoreVault`, and Android system `AutofillManager` are available.
- **Device Verification:** Automated unit/Robolectric tests, lint, and signed arm64-v8a/armeabi-v7a release builds pass in CI. Some newer flows (SAF vendor providers, live libtorrent restart restore, metered network callbacks, TalkBack, keyboard shortcuts, and Chrome Refresh UI on physical devices) still require manual on-device verification.

[0.0.2]: https://github.com/ameya-deshpande-5056/skink-browser/releases/tag/v0.0.2
[0.0.1]: https://github.com/ameya-deshpande-5056/skink-browser/releases/tag/v0.0.1
