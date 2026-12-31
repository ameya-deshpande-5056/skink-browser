# Skink Browser — Audit and Remediation

**Audit date:** 2026-12-31  
**Branch:** `audit/fixes`  
**Engine:** GeckoView `162.0.20261218144139` (Mozilla Maven; latest stable checked 2026-12-31)  
**Build target:** `compileSdk 37.2`, `targetSdk 37`, `minSdk 26`

## Guidance Checked (2026-12-31)

| Source | What was checked | Result |
| :--- | :--- | :--- |
| [Google Play target API requirement](https://developer.android.com/google/play/requirements/target-sdk) | New apps/updates must target API 36 (Android 16) since 2026-08-31; API 37 from Aug 2027 | Project targets 37 (`app/build.gradle.kts`). Distribution is GitHub Releases only, so Play policy does not gate releases. |
| [GeckoView releases (Mozilla Maven)](https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview/maven-metadata.xml) | Latest stable 162.0.x build | Pinned `162.0.20261218144139` matches latest stable; weekly CI bump workflow is present. |
| Material 3 / Compose | Tokens, dynamic colour, touch targets, 200 % font scale | Tokens and components exist; fixed defects below. |
| [WCAG 2.2](https://www.w3.org/TR/WCAG22/) | 2.5.8 target size 24 px min (48 dp recommended), 1.4.3 contrast, 1.3.1 semantics | One 32 dp chip fixed; other items verified by existing screenshot tests only. |
| [OWASP MASVS](https://mas.owasp.org/MASVS/) | Data storage, network, platform interaction | Storage encrypted for vault; backup disabled; cleartext flag noted below. |

## Baseline (before changes)

- `./gradlew --no-daemon testDebugUnitTest` — PASS (32 tests).
- `./gradlew --no-daemon lintDebug` — PASS, 0 errors.
- `./gradlew --no-daemon assembleDebug` — PASS.
- Device test: connected device `854dn7qgkbu4eiby` (Android 16 / API 36, 1600x2560 @ 360 dpi, 4 GB-class? — device model 2505DRP06I). **Install of the new build was blocked by the device** (`INSTALL_FAILED_USER_RESTRICTED: Install canceled by user`; MIUI "Install via USB" confirmation is disabled). Therefore all on-device behaviour is **UNVERIFIED** in this pass. Emulators were not used, per project requirements.

## Fix Status Summary

- **P0:** none found.
- **P1 fixed:** 3 (download lifetime/service, tab session state loss, HLS output container).
- **P2 fixed:** 11.
- **P2 open:** see "Open defects" and "Missing features".
- **P3 open:** see below.

---

## Fixed Defects

### DEF-01 — Downloads cancelled when the activity is destroyed; foreground service never stopped (P1, fixed)
- **Area:** Downloads / lifecycle.
- **Evidence:** `MainActivity.kt` created `DownloadEngine` and `TorrentEngine` with `lifecycleScope`, and started `DownloadService` per download without ever calling `stopService`/`stopSelf`.
- **Standard:** Android foreground service guidance; a download manager must finish work when the UI closes.
- **Fix:** Engines now use `SkinkApplication.applicationScope` (`SupervisorJob`). `MainActivity` observes active download/torrent counts and starts/stops `DownloadService` only while work is active.
- **Test:** Existing scheduler tests pass; runtime lifecycle is inferred from coroutine scope (on-device verification blocked).

### DEF-02 — Tab session state never saved; unloaded/closed tabs lost history (P1, fixed)
- **Area:** Tabs / session restore / memory.
- **Evidence:** `TabManager.kt` had `savedSessionStates` that was never written; `persistSession()` wrote `SavedTab` without `sessionStateJson`; `selectTab` read `savedSessionStates[tab.id]?.toString()` (always null); `unloadInactiveTabs()` closed sessions with no state.
- **Fix:** Added `GeckoSession.HistoryDelegate.onHistoryStateChange` to capture serialized `SessionState`, persisted it in `SavedTab.sessionStateJson`, restored via `restoreState`, stored state for closed tabs (Undo/reopen), and restore now opens only the active tab and keeps other restored tabs unloaded (`isUnloaded = true`) to cut startup memory on 4 GB devices.
- **Test:** `BrowserStorageTest.saveSession_neverPersistsPrivateTabsOrPrivateActiveTab` verifies state JSON round-trip. GeckoView restore path is UNVERIFIED on device.

### DEF-03 — HLS downloads wrote MPEG-TS into an `.m3u8` path; FFmpeg remux failed (P1, fixed)
- **Area:** Download manager / HLS.
- **Evidence:** `DownloadEngine.startTransfer` passed the URL-derived target (e.g. `index.m3u8`) to `HlsDownloader`; `avformat_alloc_output_context2` cannot pick a muxer for `.m3u8`, so every HLS job fell back to raw TS concat into a `.m3u8` file.
- **Fix:** `DownloadEngine.hlsTargetFile()` maps non-container targets to `.ts`; completion updates `targetPath` and sizes.
- **Test:** `FileNamingAndSecurityTest.hlsTargetFile_usesContainerExtensionForRemuxAndPlayback`.

### DEF-04 — Safe Browsing and tracking-protection settings were ignored (P2, fixed)
- **Area:** Privacy settings.
- **Evidence:** `SkinkApplication` always enabled Safe Browsing and `AntiTracking.STRICT`; `safeBrowsingEnabled` was never read anywhere; `applyRuntimeSettings` never updated content blocking.
- **Fix:** `ContentBlocking.Settings` built from saved settings and updated live via `setAntiTracking()` / `setSafeBrowsing()`. Added "Safe Browsing" switch in `SettingsScreen` and updated the settings note.
- **Test:** `BrowserStorageTest.settings_roundTripPersistsSecurityFlags`; GeckoView application UNVERIFIED on device.

### DEF-05 — Extension session tab delegates were never bound; extension tab close closed the wrong tab (P2, fixed)
- **Area:** Extensions.
- **Evidence:** `ExtensionManager.bindSessionDelegates()` had no caller; `MainActivity` passed an `onCloseTab` that closed the active tab instead of the requesting session.
- **Fix:** `TabManager` takes `onSessionCreated`; `MainActivity` binds delegates to every existing and new session; `onCloseTab` uses `TabManager.closeSession(session)`.
- **Test:** None (GeckoView extension runtime needed). UNVERIFIED on device.

### DEF-06 — Address bar did not take focus when tapped; widget search did not focus the bar (P2, fixed)
- **Evidence:** `BrowserScreen.kt` set `isEditingAddress = true` without `FocusRequester`; only focus clear existed. Widget intent `ACTION_FOCUS_SEARCH` opened `about:blank` without focusing.
- **Fix:** Added `FocusRequester` with `LaunchedEffect`; added `focusAddressBar` UI flag; widget intent requests focus.

### DEF-07 — Biometric lock for private tabs bypassed from the tabs sheet (P2, fixed)
- **Evidence:** "New private tab" menu item checked the lock, but the tabs-sheet "Private" button and private tab rows did not.
- **Fix:** Both paths now call `onRequestPrivateUnlock` when `biometricLockPrivateTabs` is on and private tabs are locked.

### DEF-08 — Toast side effect ran inside composition; connectivity callback leaked (P2, fixed)
- **Evidence:** `MainActivity.setContent` called `Toast.makeText` and `clearToast()` directly in composition; `registerDefaultNetworkCallback` was never unregistered.
- **Fix:** Toast moved to `LaunchedEffect(uiState.toastMessage)`; callback stored and unregistered in `onDestroy`; all Toast context references use `this@MainActivity`.

### DEF-09 — Download speed and ETA always showed zero (P2, fixed)
- **Evidence:** `DownloadEngine` never wrote `speedBytesPerSec`; `DownloadsScreen.formatDownloadMeta` relies on it.
- **Fix:** Progress reporter computes a 500 ms-window speed for both single-stream and segmented transfers.

### DEF-10 — Semantic file naming (magic-byte sniffing, page-title rename) was never applied (P2, fixed)
- **Evidence:** `FileNaming` was implemented and tested, but `DownloadEngine` collected magic bytes and never used them.
- **Fix:** At completion, the first 64 bytes are sniffed and `FileNaming.resolveSemanticFilename()` chooses the final name before conflict policy.
- **Test:** Existing `FileNamingAndSecurityTest` plus completion path is UNVERIFIED on device.

### DEF-11 — Magnet links were never tracked or added with metadata (P2, fixed)
- **Evidence:** `TorrentEngine.addMagnet` called `mgr.download(uri, ...)` and stored no `TorrentHandle`; pause/resume/remove/recheck did nothing and the item stayed "Connecting" forever. `addTorrentFile` did not validate the torrent root name.
- **Fix:** Magnet flow resolves metadata with `fetchMagnet`, validates all paths and the root name, adds the torrent, stores the handle, and reports `FAILED` with a message on error. Root name is validated for `.torrent` adds too.
- **Test:** Path validator tests exist; native libtorrent path UNVERIFIED on device.

### DEF-12 — Self-update installed the same `versionCode`, and "unknown sources" permission was not checked (P2, fixed)
- **Evidence:** `versionCode = 1` hard-coded; `PackageInstaller` path never checked `canRequestPackageInstalls()`.
- **Fix:** `versionCode`/`versionName` read from `SKINK_VERSION_CODE` / `SKINK_VERSION_NAME` env (CI passes `github.run_number` and tag/`0.1.N`); `AppUpdater` opens the "Install unknown apps" screen and returns a clear error when the permission is off.
- **Test:** Existing `AppUpdaterTest` passes.

### DEF-13 — Reading list, "Add to home screen", and offline save were unreachable; custom DoH was unreachable (P2, fixed)
- **Evidence:** `TabManager.addToReadingList()`, `pinCurrentSiteToHomeScreen()`, and `BrowserSettings.dohCustomUrl` had no UI entry; DoH chips omitted `CUSTOM`.
- **Fix:** Added Reading list sheet (add, save offline, remove, open), "Add to reading list" and "Add to home screen" menu items, DoH "Custom" chip with HTTPS URL field.

### DEF-14 — Extension toolbar chips below minimum touch target; dead UI file (P2/P3, fixed)
- **Evidence:** `AssistChip` in `BrowserScreen` has no 48 dp minimum; `ui/DownloadsSheet.kt` was unused duplicate UI.
- **Fix:** Chip uses `sizeIn(minHeight = 48.dp)` token; removed dead `DownloadsSheet.kt`.

### DEF-15 — Download records and queues lived only in RAM; crash recovery was absent (P2, fixed)
- **Area:** Downloads / durability.
- **Evidence:** `DownloadScheduler.pending` and `DownloadEngine._records` were not persisted; app restart lost the list and interrupted transfers. `DownloadStore.kt` did not exist.
- **Fix:** Added `DownloadStore` (atomic JSON for records in `downloads.json` and scheduler state in `download_scheduler.json`), `@Serializable` annotations on `DownloadRequest`/`DownloadRecord`/`DownloadStatus`/`FileConflictPolicy`/`SegmentInfo`/`CookieRecord`. Engine loads records on start and re-enqueues `QUEUED`/`CONNECTING`/`DOWNLOADING` transfers; scheduler restores queues, pending items, and metered policy. Progress updates save periodically (1.5 s debounce), status/error changes save at once.
- **Tests:** `DownloadStoreTest` (3 tests: record round trip, scheduler state round trip, private pending filtered) and `DashAndGrabberTest.downloadRecord_serializesForPersistence`.

### DEF-16 — Downloads from private tabs appeared in the normal list and were persisted (P2, fixed)
- **Area:** Privacy.
- **Evidence:** `DownloadRecord.request.isPrivateTab` existed but the engine kept one list and never filtered on save.
- **Fix:** Engine now keeps a public list and a private list (`records` / `privateRecords`). Normal tabs show public downloads; private tabs show private downloads. `DownloadStore` and scheduler persistence exclude private items. Torrent list is filtered the same way in `MainActivity`.
- **Tests:** `DownloadStoreTest.records_roundTripButNeverPersistPrivateDownloads`, `DownloadStoreTest.scheduler_dropsPrivatePendingOnLoad`.

### DEF-17 — DASH (`.mpd`) downloads were downloaded as a plain file (P2, fixed)
- **Area:** Download manager / adaptive media.
- **Evidence:** `DownloadEngine` only special-cased `.m3u8`; no DASH parser or downloader existed.
- **Fix:** Added `DashManifestParser` (SegmentTemplate `$Number$`/`$Time$`/`$RepresentationID$`/`$Bandwidth$` with format width, SegmentTimeline, constant duration, SegmentList, BaseURL hierarchy, DRM refusal via `ContentProtection`) and `DashDownloader` (best video + best audio, init segments, concurrent segment fetch, FFmpeg lossless mux, `.mp4` target). `DownloadEngine` routes `.mpd` URLs through it.
- **Tests:** `DashAndGrabberTest` (parser/track selection/template URLs/SegmentList/DRM refusal/URL detection). Native remux path UNVERIFIED on device.

### DEF-18 — Site grabber was missing (P2, fixed, static mode only)
- **Area:** Download manager / site capture.
- **Evidence:** `PARITY.md` lists `SiteGrabber.kt`; no file existed.
- **Fix:** Added `SiteGrabber` with same-origin BFS crawl by depth, page cap, path-traversal-safe file mapping, link and asset discovery (`href`, `src`, `srcset`), progress callback, and a "Save site offline" menu entry in `BrowserScreen` that saves up to 30 pages to `Downloads/sites`. **JS-rendered DOM capture is not implemented** because GeckoView 162 exposes no script-evaluation API on `GeckoSession`, and there is no app-to-extension message channel; `jsRendered` reports this flag.
- **Tests:** `DashAndGrabberTest.siteGrabber_extractsSameOriginLinksAndAssets`.

---

## Open Defects

| ID | Area | Severity | Evidence | Standard | Proposed fix | Effort |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| O-01 | Downloads | P2 | `DownloadEngine.kt`: `proxyUrl`, `dohUrl`, `username`/`password`, `insecureSkipSslVerification`, `maxRetries`/`Retry-After`, `maximumRedirects`, `perHostConnectionLimit`, cross-origin header stripping, dynamic segmentation toggle, and resumed segment layout are declared in `DownloadRequest` but not used. Segmented pause/resume restarts from zero. | PARITY.md §1 | Implement each item in `runHttpTransfer` with a local HTTP test. | L |
| O-03 | Downloads | P2 | DASH downloader covers SegmentTemplate, SegmentTimeline, SegmentList and single-file BaseURL, but not `SegmentBase` byte-range representations, multi-Period manifests, or subtitle tracks. | PARITY.md §4 | Extend parser for SegmentBase and multi-Period, map subtitle AdaptationSets. | M |
| O-04 | Downloads | P2 | `publishToMediaStoreIfNeeded` copies completed files into `MediaStore Downloads/` but keeps the app-private copy too, duplicating storage and confusing "Open with". | Storage hygiene | Move (or expose via MediaStore URI only) and handle API 26–28 path. | S |
| O-05 | Browser | P2 | `onLoadRequest` does not intercept non-web schemes (`intent:`, `mailto:`, `tel:`, custom app links), so links open as errors in GeckoView. No default-browser/custom-tab handling. | Intent handling | Route recognized external schemes via `Intent.ACTION_VIEW` after user confirmation. | M |
| O-06 | Browser | P2 | `MainActivity` has no `ACTION_SEND`/`ACTION_WEB_SEARCH` handling; shared text cannot open in Skink. | Sharing | Add intent filters + handler. | S |
| O-07 | Privacy | P2 | "Export bookmarks and passwords" writes a plaintext password CSV to `cacheDir` and never shares or deletes it; import UI does not exist. | OWASP MASVS-STORAGE | Share via `FileProvider` with a share sheet and delete on exit; add import pickers. | M |
| O-08 | Privacy | P3 | `usesCleartextTraffic="true"` in the manifest; needed for plain-HTTP browsing/downloads, but app-origin calls (updater, DoH) are all HTTPS. | MASVS-NETWORK | Replace with a network security config limited to user-facing HTTP or document the exception. | S |
| O-09 | Tabs | P3 | Private tab history and downloads are not isolated in the download list; downloads from private tabs are still persisted in the visible list. | Private browsing | Tag private download records and clear on private session end. | M |
| O-10 | Performance | P2 | Cold start, 10-tab memory on 4 GB, Baseline Profile verification, and APK size of release splits are unmeasured. Debug APK is 735 MB (all ABIs + debug). | Project requirement | Measure on the Android 9 4 GB device; add baseline profile rules. | M |
| O-11 | Accessibility | P2 | TalkBack focus order, 200 % font scale on real device, switch access, and reduced motion were not device-tested. Robolectric screenshots exist for Downloads/Settings. | WCAG 2.2 | Device accessibility scan with TalkBack. | S |
| O-12 | i18n | P3 | All UI strings are hard-coded English in Kotlin; `strings.xml` only has `app_name`. `supportsRtl` is true. | Localisation | Move strings to resources. | L |
| O-13 | Device test | P2 | New build could not be installed on the connected device (`INSTALL_FAILED_USER_RESTRICTED`). All fixes marked UNVERIFIED on device. | QA | Enable "Install via USB" on the device and re-run the device checklist. | S |
| O-14 | Build | P3 | Two Compose `BasicTextField` deprecation warnings and three unnecessary safe-call warnings remain. | Code quality | Migrate to `TextFieldState`; clean warnings. | S |

## Missing Features (not defects; require decision or larger work)

- Site grabber JS-rendered mode (static mode is implemented; GeckoView has no JS evaluation API for this path).
- D2 post-download intent, D3 native messaging beyond capture, per-queue UI, domain-rule UI, speed-limit UI, session quota UI, schedule windows UI — engine scaffolding exists, UI absent.
- Encrypted local backup/restore UI (crypto exists and is tested in `DataPortabilityTest`).
- Bookmark HTML / password CSV import UI.
- Tab groups UI (assignment model and label exist; no grouping action in tabs sheet).
- Custom start-page shortcuts editor.
- Address-bar suggestions provider privacy: queries go to DuckDuckGo when enabled (documented in Settings text).
- Localisation (`strings.xml`).
- Torrent file selection/priority UI (model exists, add flow selects all).

## Optional Ideas

- Per-site settings editor (model exists, no editor UI).
- Download checksum display action ("Calculate checksum").
- Private-tab screenshot blocking (`FLAG_SECURE`) option for recents privacy.
- Automated UI tests on real device via `connectedAndroidTest` (only one instrumentation test exists).

## Before / After Metrics

| Metric | Before | After |
| :--- | :--- | :--- |
| Unit tests | 32 passing | 43 passing (11 new) |
| Lint | 0 errors | 0 errors |
| Debug build | PASS | PASS |
| Device install | not tested | BLOCKED (device restriction) |
| Files removed | — | 1 dead file (`DownloadsSheet.kt`) |
| Fixed defects | — | 3 × P1, 15 × P2/P3 |
