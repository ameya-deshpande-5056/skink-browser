# Skink Browser — Session Progress

**Date:** 2026-12-31  
**Branch:** `audit/fixes` (based on `main` @ `a87a284`)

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
   - **DEF-25 warnings:** removed AppUpdater/TabManager safe-call warnings and deprecated Label icon; remaining deprecations listed in AUDIT O-14.
   - Tests: 50 pass (`DownloadOptionsTest` 6 new, plus DASH multi-period test and existing). `lintDebug` clean. `assembleDebug` passes.

## Blocked
- Device install of new debug build failed: `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user` on 854dn7qgkbu4eiby (Android 16). Enable "Install via USB" / confirm on device, then install `app/build/outputs/apk/debug/app-debug.apk` and run the device checklist in `docs/STATUS.md`.

## Next steps
- Rebuild debug APK and install on device when USB install is enabled.
- Verify on device: session restore after force-stop, HLS + DASH downloads, site grabber, magnet add/pause/resume, download list after restart, private-tab download isolation, extension tab delegates, biometric lock, Safe Browsing toggle.
- Remaining open items in `AUDIT.md`: O-01 (unused request options, segmented resume), O-03 (DASH SegmentBase/subtitles), O-04 (MediaStore duplicate), O-05/O-06 (external schemes, share intents), O-07 (password CSV export/import), O-10/O-11 (performance and accessibility measurements).
