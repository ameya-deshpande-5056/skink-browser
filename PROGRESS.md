# Skink Browser — Session Progress

**Date:** 2027-01-01
**Branch:** `main` (started at `8c34429`)

## Latest pass — second remediation batch (2027-01-01)
- Fixed DEF-30: a segmented transfer that received HTTP 200 for a `Range` request wrote the body at the wrong offset. The engine now restarts as one connection. Covered by `SegmentedTransferSafetyTest`.
- Fixed DEF-31: FTP command injection through CR/LF in path or credentials, and PASV data connections that could point to a third-party host. Covered by new `FtpDownloaderTest` cases.
- Fixed DEF-32: DASH subtitle sidecar names used the manifest representation id as a path. Covered by `DashSidecarIdTest`.
- Fixed DEF-33: HLS `EXT-X-MAP` init segments were parsed but never fetched. Covered by `HlsInitSegmentTest`.
- Fixed DEF-34: engines were recreated per activity; they are now process singletons in `SkinkApplication`.
- Fixed DEF-35: scheduled-download alarms and WorkManager wakes resolve the scheduler from the application after process death.
- Fixed DEF-36/DEF-37/DEF-43: one OkHttp client per transfer, shared DoH bootstrap client, cancellable HLS pause loop, removed dead sniffing buffer, `pause()` saves the planner before cancelling.
- Fixed DEF-38: torrent file deletion validates the path inside the save folder. Covered by `TorrentPathValidatorTest`.
- Fixed DEF-39: reader view extracts real article text (`ReaderExtractor`) instead of a placeholder paragraph. Covered by `ReaderExtractorTest`.
- Fixed DEF-40/DEF-41/DEF-42: strict `addons.mozilla.org` host check (`HostAllowlistTest`), same-origin helper reuse, invalid custom DoH URL switches the resolver off.
- Verification: full unit/Robolectric suite, `lintDebug`, `assembleDebug`, and both arm64-v8a and armeabi-v7a release assemblies were rerun after the last source change. See `docs/STATUS.md` for the numbers.
- Device behaviour of the new code paths (segmented fallback, FTP, HLS init segments, reader view, scheduled wakeups after process death) is still not verified on a phone.

## Previous pass — DoH DNS parsing and verification (2027-01-01)
- Fixed unsafe parsing of DoH JSON answers that could resolve non-literal answer text via system DNS. A records are now validated as four numeric octets; AAAA records must be numeric IPv6 literals.
- DoH requests now explicitly query both A and AAAA. Invalid configured endpoints fail closed instead of silently falling back to system DNS.
- Added three regression checks: strict malformed/hostname answer filtering, local-fixture A+AAAA request/response behavior, and invalid endpoint rejection.
- Verification: 137 unit/Robolectric tests pass; `lintDebug` passes (0 errors, 43 warnings, 13 hints); `assembleDebug` passes with CMake debug targets for all four configured ABIs. Both arm64 and armeabi-v7a release assemblies passed with R8 and lint vital.
- Device install attempt on `SW898SDUSOYHCEMV` waited for device-side confirmation and was stopped; device behavior remains unverified.

## Done this session
1. Oriented: read docs, build files, manifest, all Kotlin sources, assets, native remuxer, tests, CI.
2. Baseline: `testDebugUnitTest` PASS, `lintDebug` PASS (0 errors), `assembleDebug` PASS.
3. Checked current guidance: Play target API (API 36 required since 2026-08-31; project targets 37), GeckoView latest `162.0.20261218144139` (matches pin), WCAG 2.2, OWASP MASVS, Material 3.
4. Wrote `AUDIT.md` with fixed defects and open lists.
5. First remediation batch (DEF-01..14): app-scope engines + foreground service sync; tab session state capture/persist/restore with lazy restore; HLS `.ts` target; Safe Browsing/tracking settings wired; extension session delegates; address bar/widget focus; biometric lock in tabs sheet; toast effect + network callback cleanup; speed/ETA; semantic naming; magnet metadata + handle tracking + root-name check; env/CI version codes + unknown-sources check; reading list/home screen/custom DoH UI; chip touch target + dead file removal.
6. Second remediation batch (user choices):
   - **DEF-15 download persistence:** `DownloadStore` JSON for records and scheduler queues; serializable download types; auto re-enqueue interrupted transfers; debounced saves.
   - **DEF-16 private downloads hidden:** separate public/private record flows; normal tabs hide private downloads; private tabs show only private; both records and queues exclude private items from disk; torrent list filtered by tab privacy.
   - **DEF-17 DASH downloads:** `DashManifestParser` + `DashDownloader` (video+audio, init, concurrent segments, FFmpeg remux, DRM refusal) wired into `DownloadEngine`.
   - **DEF-18 site grabber:** `SiteGrabber` static same-origin crawler (depth, cap, safe paths, links/assets) + \"Save site offline\" menu item. JS-rendered mode is not available (no GeckoView JS-eval API) and is flagged.
7. Tests: 43 pass (`BrowserStorageTest` 2, `DownloadStoreTest` 3, `DashAndGrabberTest` 5, plus HLS target test and existing tests). `lintDebug` clean. `assembleDebug` passes.
8. Third remediation batch ("close what's still open"):
   - **DEF-19 download options:** proxy (HTTP/SOCKS), DoH JSON resolver, Basic auth, opt-in insecure TLS, retries with exponential backoff + `Retry-After`, max redirects + cross-origin header stripping interceptor, per-host connection limit, dynamic segmentation toggle, segment resume + ETag/Last-Modified validation, open-ended resume for unknown length, session data quota.
   - **DEF-20 MediaStore move:** completed files move to `MediaStore Downloads/` on Android 10+ (no duplicate copy), record stores content URI + display name, UI opens content URIs, delete via resolver.
   - **DEF-21 external links/intents:** `onLoadRequest` intercepts non-web schemes with a fixed allowlist and confirm dialog; `magnet:` routed to torrents; manifest + activity handle `ACTION_SEND` text, `ACTION_WEB_SEARCH`, magnet view.
   - **DEF-22 data portability UI:** SAF export/import for bookmarks HTML and passwords CSV, encrypted backup create/restore with passphrase; removed plaintext cache export; restore reloads in-memory state.
   - **DEF-23 DASH:** multi-period merge, subtitle track selection + sidecar files.
   - **DEF-24 UI:** tab group dialog in tabs sheet; add-download queue name, priority, overwrite policy, session limit fields.
   - **DEF-25 warnings:** removed AppUpdater/TabManager safe-call warnings and deprecated Label icon. Later pass migrated address/find bars to `BasicTextField(state = TextFieldState)`, backup passphrase dialogs to `OutlinedSecureTextField`, and removed the unused `runCatching` warning; `compileDebugKotlin` reports zero warnings.
   - Tests: 50 pass (`DownloadOptionsTest` 6 new, plus DASH multi-period test and existing). `lintDebug` clean. `assembleDebug` passes.

## Blocked
- Device install of new debug build failed: `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user` on 854dn7qgkbu4eiby (Android 16). Enable "Install via USB" / confirm on device, then install `app/build/outputs/apk/debug/app-debug.apk` and run the device checklist in `docs/STATUS.md`.

9. Fourth remediation batch ("close what's still open"):
   - **DASH SegmentBase:** `SidxParser` builds byte-range segments from `sidx` boxes; parser extracts init/index ranges and `RepresentationIndex`; downloader sends range requests for init and media segments. DRM refusal now matches only Widevine, PlayReady, FairPlay, SAMPLE-AES, ClearKey markers (generic `mp4protection` accepted).
   - **Torrent picker:** `.torrent` selection opens a per-file checkbox dialog; `TorrentEngine.listTorrentFiles` validates entries; selected indices are passed to `addTorrentFile`.
   - **Domain rules / speed / queues:** `DomainRule` serializable; `engine_settings.json` persists rules and alternate speed limit; Settings has add/remove download rules; Downloads has alternate speed-limit dialog and queue manager (max active + enabled).
   - **Start shortcuts editor:** Settings lists shortcuts with remove and add dialog.
   - **Post-download action:** add-download field for package name; engine launches `ACTION_VIEW` to that package with the file URI on completion.
   - **Screenshot block:** Settings switch adds `FLAG_SECURE` while a private tab is active.
   - **Warnings:** removed the `TRIM_MEMORY_RUNNING_LOW` deprecation warning and one `runCatching` warning.
   - Tests: 54 pass (`SidxAndDrmTest` 4 new). `lintDebug` clean. `assembleDebug` passes. Device install still blocked (`INSTALL_FAILED_USER_RESTRICTED`).

10. JS-rendered site grabber (workaround): added a `browser_action` to the built-in `skink-capture` WebExtension and an app trigger through `WebExtension.Action.click()`. The background script asks the content script to serialize the active page DOM (`outerHTML`, title, URL, rendered asset URLs) and sends it to the app through native messaging (`type=grabPage`). `TabManager.requestRenderedPage` manages a 9-second timeout; `SiteGrabber.grab` accepts rendered HTML and prefetched assets for the start page, then crawls linked pages statically. Tests: 56 pass (`RenderedSiteGrabberTest` 2 new). `lintDebug` clean; `assembleDebug` passes; JS syntax and manifest JSON checked. Device test not possible (install blocked).

11. Rendered site grabber follow-up:
   - **Chunked transfer:** background script splits rendered HTML into 200,000-character chunks (not splitting UTF-16 surrogate pairs) and sends `grabPageStart`, `grabPageChunk`, `grabPageEnd` native messages sequentially. `GrabChunkAssembler` reassembles out-of-order chunks and checks total length.
   - **Rendered linked pages:** `SiteGrabber.grab` accepts a suspend `renderedPageProvider`. For linked pages, `TabManager.loadAndCaptureRenderedPage` loads the URL in the active tab, waits for `onPageStop` via `loadActiveTabAndWait`, settles 350 ms, and captures the rendered DOM. History recording is paused during these loads. After the crawl, the original page is loaded again in the tab. Non-HTML links skip the active-tab load.
   - **Tests:** 61 pass (`GrabChunkAssemblerTest` 3 new; rendered-provider and non-HTML tests extended). `lintDebug` clean; `assembleDebug` passes.

12. Site grabber cancel and progress:
   - **Progress dialog:** "Save site offline" shows a dialog with saved page count, waiting count, progress bar, and current step (start capture or linked page load).
   - **Cancel:** Cancel cancels the grab job, clears pending extension capture (`TabManager.cancelRenderedGrab`), stops the active tab, and loads the start page again. `captureRenderedPage` clears its own pending capture on cancellation. `SiteGrabber` checks cancellation in the loop and rethrows `CancellationException` from the linked-page provider.
   - **Tests:** `RenderedSiteGrabberTest` adds provider cancellation check. Total 62 tests pass. `lintDebug` clean; `assembleDebug` passes.

## Next steps
- Rebuild the debug APK and install on the phone when "Install via USB" is enabled.
- Verify on device: session restore after force-stop, HLS + DASH downloads (including `SegmentBase`), site grabber, magnet add/pause/resume, torrent file picker, download list after restart, private-tab download isolation, external link prompt, share/search intents, encrypted backup/restore, tab groups, domain rules, queue manager, screenshot block, extension tab delegates, biometric lock, Safe Browsing toggle.
- Blob URL downloads: `content_bridge.js` fetches clicked `blob:` links and sends base64 chunks (64 KiB) via native messaging; `BlobChunkAssembler` writes them to a staging file and `DownloadEngine.importLocalFile` saves through the download list. Long press (600 ms, with movement cancellation) or the `contextmenu` event on `video`/`audio` elements with a `blob:` source starts the same download. MSE/DRM blob media is still not supported.
- Accepted limits in `AUDIT.md`: device measurements blocked by phone setting, English-only UI, D3 native messaging not planned. Site grabs visibly navigate the active tab through linked pages and restore the start page.
