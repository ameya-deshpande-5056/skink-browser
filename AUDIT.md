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

### DEF-19 — Unused download request options were ignored (P2, fixed)
- **Area:** Downloads / network behavior.
- **Evidence:** `DownloadRequest.proxyUrl`, `dohUrl`, `username`/`password`, `insecureSkipSslVerification`, `maxRetries`, `retryBaseDelayMs`, `maximumRedirects`, `perHostConnectionLimit`, `dynamicSegmentation`, `resumeSegments`, `entityTag`, `lastModified`, and `sessionDataLimitBytes` were declared but not used.
- **Fix:** `buildHttpClient` now applies HTTP/SOCKS proxy (`parseProxy`), DoH via JSON DNS API (`DohResolver`; Cloudflare/Google/Quad9), per-host dispatcher limit, network interceptor that enforces `maximumRedirects` and strips `Authorization`/`Cookie`/`Proxy-Authorization` on cross-origin redirects, and explicit opt-in trust-all TLS. Requests add Basic auth when set. `startTransfer` retries retriable failures with exponential backoff and honors `Retry-After` (also for 429/503). Segmented resumes rebuild `SegmentPlanner` from saved segments; unknown-length resumes use open-ended `Range`; ETag/Last-Modified mismatches reject resume. `dynamicSegmentation=false` disables splitting; `sessionDataLimitBytes` stops transfers over the limit. UI adds queue name, priority, overwrite policy, and session limit fields.
- **Tests:** `DownloadOptionsTest` (retry/backoff/Retry-After, proxy, DoH JSON parsing, same-origin, planner split toggle, external scheme list).

### DEF-20 — Completed downloads were duplicated in MediaStore and app storage (P2, fixed)
- **Evidence:** `publishToMediaStoreIfNeeded` copied the file to `MediaStore Downloads/` and kept the app-private copy; record pointed at the private path.
- **Fix:** On Android 10+, completion moves the file into MediaStore Downloads, deletes the private copy, stores the content URI plus `displayName` in the record; `removeRecord(deleteFile=true)` deletes through the content resolver; `DownloadsScreen` opens content URIs directly. API 26–28 keeps the app file.

### DEF-21 — Non-web links and share/search intents were not routed (P2, fixed)
- **Evidence:** `onLoadRequest` allowed every scheme; manifest only handled http/https; no `ACTION_SEND`/`ACTION_WEB_SEARCH`.
- **Fix:** `TabManager` intercepts non-web schemes, allows a fixed list (`mailto`, `tel`, `sms`, `geo`, `market`, `intent`, chat apps, `magnet`), and prompts "Open external app?" before launching. `intent:` URIs are stripped of explicit component/selector. `magnet:` loads go to the torrent flow. Activity handles `ACTION_SEND` text, `ACTION_WEB_SEARCH`, and `ACTION_VIEW` magnet/external links; manifest declares these filters. Torrent downloads from links use the existing confirm policy.

### DEF-22 — Data export/import UI missing; plaintext password CSV was left in cache (P2, fixed)
- **Evidence:** The passwords sheet wrote `skink_passwords.csv` to `cacheDir` and never shared it; import and encrypted backup had no UI.
- **Fix:** Removed cache-file export. Added Storage Access Framework pickers in the passwords/data sheet: export/import bookmarks HTML, export/import passwords CSV, create encrypted backup (passphrase) and restore encrypted backup. Restore reloads in-memory bookmarks/settings/vault via `TabManager.importAllStateJson`/`reloadStateFromStorage`. No plaintext secret stays in app cache.

### DEF-23 — DASH multi-period and subtitle tracks (P2, fixed)
- **Fix:** `DashManifestParser` merges representations across multiple `Period` elements, recognises text/subtitle adaptation sets, and `DashDownloader` saves up to 3 subtitle sidecar files (`<name>.<id>.vtt`/`.ttml`). `selectTracks` ignores text-only tracks when picking media.
- **Tests:** `DashAndGrabberTest.dashParser_mergesMultiPeriodAndSelectsSubtitles`.

### DEF-24 — Tab groups UI and advanced download options UI (P2, fixed)
- **Fix:** Tabs sheet rows get a "Set group" action with a group-name dialog (save/remove); tab titles show the group label. Add-download advanced panel adds queue name, priority (-100..100), overwrite policy, and session data limit. Torrents and downloads remain filtered by private/public tab context.

### DEF-25 — Compiler warnings cleanup (partially fixed, P3)
- **Fix:** Removed three unnecessary safe-call warnings in `AppUpdater` and one in `TabManager`; switched `Icons.Rounded.Label` to the AutoMirrored variant. Remaining warnings: deprecated `BasicTextField` overloads (2), deprecated `PasswordVisualTransformation()` constructor (2), deprecated `TRIM_MEMORY_RUNNING_LOW` constant, and unused `runCatching` return warnings (4).

### DEF-26 — DASH `SegmentBase` byte-range streams and DRM detection (P2, fixed)
- **Evidence:** `SegmentBase` representations with `indexRange` downloaded only a single `BaseURL` file without reading the `sidx` index; any `ContentProtection` element marked a stream as DRM, including the generic `urn:mpeg:dash:mp4protection` descriptor.
- **Fix:** `SidxParser` parses version 0 and 1 ISO BMFF `sidx` boxes into media byte-range segments. `DashManifestParser` extracts `SegmentBase` init/index ranges and `RepresentationIndex`. `DashDownloader` fetches the index range, builds segments, sends `Range` requests for the init segment and every media segment, and only refuses DRM when a marker for Widevine, PlayReady, FairPlay, SAMPLE-AES, or ClearKey is present.
- **Tests:** `SidxAndDrmTest` (sidx ranges and durations, garbage input, SegmentBase extraction, generic protection accepted, Widevine refused).

### DEF-27 — Torrent file picker, domain rules, alternate speed limit, queue manager, shortcuts editor, post-download action, screenshot block (P2/P3, fixed)
- **Torrent files:** picking a `.torrent` file opens `TorrentFileSelectionDialog` with per-file checkboxes; `TorrentEngine.listTorrentFiles` validates paths and returns entries; `addTorrentFile` receives the selected index set.
- **Domain rules:** `DomainRule` is `@Serializable`; `DownloadStore` saves `engine_settings.json` with domain rules and the alternate speed limit. Settings has a "Download rules" section with add/remove dialogs. The engine loads these values at startup.
- **Alternate speed limit:** Downloads screen has a limit dialog (KiB/s, 0 = off). `DownloadEngine.setAlternateSpeedLimit` persists it.
- **Queues:** Downloads screen has a queue manager dialog to set max active downloads per queue and enable/disable each queue; changes persist through `DownloadScheduler`.
- **Start page shortcuts:** Settings lists shortcuts with Remove and Add dialog (title + URL).
- **Post-download action:** Add-download advanced options accept an optional package name (`completionIntentPackage`). On completion the engine starts an `ACTION_VIEW` intent to that package with the file content URI and read grant.
- **Screenshot block:** New setting "Block screenshots in private tabs" (`blockScreenshotsInPrivate`); `MainActivity` adds `FLAG_SECURE` while a private tab is active and the setting is on.
- **Warnings:** Replaced deprecated `TRIM_MEMORY_RUNNING_LOW` use with a named level constant; removed one `runCatching` warning.

### DEF-29 — Blob URL downloads (P2, fixed)
- **Evidence:** `blob:` URLs exist only in the page process, so the download engine could not fetch them.
- **Fix:** `content_bridge.js` intercepts `blob:` link clicks, fetches the blob in page context, and sends base64 chunks (64 KiB each) through `background.js` native messaging. `TabManager` reassembles chunks with `BlobChunkAssembler` into a staging file, then `DownloadEngine.importLocalFile` moves the file into downloads, publishes it to MediaStore on Android 10+, and adds a completed record (private tabs keep private records).
- **Tests:** `BlobChunkAssemblerTest` (chunk assembly, name/MIME resolution, size/missing-chunk failures, stale chunk isolation, cleanup). Device behavior is unverified.

### DEF-28 — JS-rendered site grabber via built-in capture extension (P2, fixed)
- **Evidence:** `SiteGrabber` only fetched static HTML with OkHttp; pages built by JavaScript saved empty shells. GeckoView 162 has no script-evaluation call on `GeckoSession` and no direct app-to-extension message API.
- **Fix:** Added a `browser_action` to the built-in `skink-capture` extension and an action delegate in `TabManager`. "Save site offline" calls `WebExtension.Action.click()` to trigger the extension. The background script asks the content script for the rendered page (`outerHTML`, title, URL, and rendered asset URLs) and returns it through `sendNativeMessage` with `type=grabPage`. `TabManager.requestRenderedPage` has a 9-second timeout and routes the result to `SiteGrabber.grab`, which saves the rendered HTML and uses the prefetched asset URLs for the start page. Linked pages are still fetched statically. A failure falls back to the static fetch.
- **Follow-up:** Rendered pages are now sent in 200,000-character chunks (`grabPageStart`, `grabPageChunk`, `grabPageEnd`) and reassembled by `GrabChunkAssembler` with a length check. Linked pages in the same grab load one by one in the active tab, wait for `onPageStop`, capture their rendered DOM, and then the original URL is loaded back. History recording is paused during those loads. Non-HTML links use the static fetch. A progress dialog shows saved and waiting page counts. Its Cancel button cancels the grab, clears any pending extension capture, stops the active tab, and loads the start page again. `SiteGrabber` passes cancellation through instead of catching it.
- **Tests:** `RenderedSiteGrabberTest` (rendered HTML and prefetched assets saved for start page; provider supplies rendered linked pages; static fallback flagged; provider cancellation is rethrown) and `GrabChunkAssemblerTest` (out-of-order chunks, missing chunk, size mismatch, stale chunks). JS syntax and manifest JSON were checked. Device behavior is unverified.

---

## Open Defects

| ID | Area | Severity | Evidence | Standard | Proposed fix | Effort |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| O-08 | Privacy | P3 (accepted) | `usesCleartextTraffic="true"` is required for plain-HTTP browsing and HTTP downloads; all app-origin calls (updater, DoH bootstrap) use HTTPS. GeckoView page loads do not use this flag. | OWASP MASVS-NETWORK | Keep as documented exception; app-origin endpoints remain HTTPS. | — |
| O-10 | Performance | P2 | Cold start, 10-tab memory on 4 GB, Baseline Profile verification, and release split APK size are unmeasured. | Project requirement | Measure on the Android 9 4 GB device; verify baseline profile. | M |
| O-11 | Accessibility | P2 | TalkBack focus order, 200 % font scale on a real device, switch access, and reduced motion were not device-tested. Robolectric screenshot tests exist for Downloads/Settings. | WCAG 2.2 | Device accessibility scan with TalkBack. | S |
| O-12 | i18n | P3 | UI strings are still hard-coded English in Kotlin; `strings.xml` only has `app_name`. `supportsRtl` is true. | Localisation | Move strings to resources and add translations. | L |
| O-13 | Device test | P2 | New build cannot be installed on the connected device (`INSTALL_FAILED_USER_RESTRICTED`). All fixes remain UNVERIFIED on device. | QA | Enable "Install via USB" on the device and run the checklist in `docs/STATUS.md`. | S |
| O-14 | Build | Fixed | Address and find bars now use `BasicTextField(state = TextFieldState)` and the backup dialogs use `OutlinedSecureTextField`; unused `runCatching` warning removed. `compileDebugKotlin` reports zero warnings. | Code quality | Verify text input, suggestions, find, and backup dialogs on a device. | — |

## Accepted / Not Done

- **Site grabber limits:** linked pages use the active tab, so the page visibly navigates during a grab and comes back at the end. A linked page that fails to load or times out falls back to static fetch. Login-only pages work only while that tab is logged in.
- **Blob downloads:** clicking a `blob:` link (including `<a download>`) now fetches the blob in the page content script and sends base64 chunks to Skink, which saves it through the download list. `MediaSource` (MSE) blob streams such as YouTube and DRM streams cannot be fetched as a single file; blob media elements are not auto-captured.
- **Localisation (O-12):** UI strings remain English in Kotlin. Extracting them to `strings.xml` and translating is a separate, larger task; this cycle keeps English-only UI for the GitHub release.
- **Device verification (O-10, O-11, O-13):** install on the connected phone still fails with `INSTALL_FAILED_USER_RESTRICTED` because "Install via USB" is off. Cold-start, memory, accessibility, and release-size checks wait for that.
- **D3 native messaging:** the built-in capture extension covers the extension messaging use case; no separate native host app is planned.
- **Torrent per-file priority:** the add dialog selects files; default priority is used for all selected files.

## Optional Ideas

- Per-site settings editor (model exists, no editor UI).
- "Calculate checksum" action for completed downloads.
- Automated UI tests on a real device via `connectedAndroidTest` (only one instrumentation test exists).

## Before / After Metrics

| Metric | Before | After |
| :--- | :--- | :--- |
| Unit tests | 32 passing | 54 passing (22 new) |
| Lint | 0 errors | 0 errors |
| Debug build | PASS | PASS |
| Device install | not tested | BLOCKED (device restriction) |
| Files added | — | `DownloadStore.kt`, `RetryPolicy.kt`, `DohResolver.kt`, `DashManifestParser.kt`, `DashDownloader.kt`, `SiteGrabber.kt` |
| Files removed | — | 1 dead file (`DownloadsSheet.kt`) |
| Fixed defects | — | 3 × P1, 24 × P2/P3 |
