# Skink Browser — Project Status

**Last Updated:** 2026-12-31  
**Current Phase:** Audit + remediation pass on branch `audit/fixes` (see `AUDIT.md`, `PROGRESS.md`)  
**Last Passing Build:** `./gradlew --no-daemon testDebugUnitTest` (62 tests) & `lintDebug` (0 errors) & `assembleDebug`

## Done & Verified (Build / Unit Tests / Lint / Screenshots)
- **Phase 0:** Verified versions, APIs, `PARITY.md`, `PHASE0_REPORT.md`, `libtorrent4j` & LGPL-2.1 `ffmpeg-ssl` sizing.
- **Phase 1:** Gradle/AGP 9.5.3 + GeckoView `162.0.20261218144139` + R8 + ABI splits (`arm64-v8a`, `armeabi-v7a`), signed release APKs, GitHub Releases self-updater + 60-day staleness check.
- **Phase 2:** `ExtensionManager` (MV2/MV3, AMO/`.xpi`, prompts, actions, popups, options, compatibility doc) + Firefox/Chrome features (tabs, reader, translation, TTS, PDF/print, HTTPS-Only, DoH, GPC, biometric lock, Keystore vault, data portability, widget).
- **Phase 3:** qtIDM-parity `DownloadEngine` (32 connections, `SegmentPlanner`, `FileNaming`, `BrowserCamouflage`, SSRF DNS pinning, `HlsDownloader` + `skink_remux.c` LGPL FFmpeg, `SwStreamSessionManager`, `DownloadScheduler`, isolated `MediaFire`/`GoogleDrive`/`GoFile` adapters) + `TorrentEngine` (`libtorrent4j:2.1.0-39`).
- **Phase 4 & UI:** Low-memory Gradle config (`-Xmx1536m`), `SkinkTokens.kt`, `SkinkComponents.kt`, `DownloadsScreen.kt`, `SettingsScreen.kt`, `BrowserScreen.kt`, Robolectric light/dark/200% font-scale screenshot tests, `lintDebug` clean.
- **Audit pass (this branch):** Fixed 3 P1 + 15 P2/P3 defects: download lifetime/foreground service, tab session state restore + lazy restore, HLS container target, Safe Browsing/tracking settings wiring, extension session delegates, address bar focus, biometric lock paths, toast/network-callback leaks, download speed/ETA, semantic naming, magnet tracking, updater permission/versionCode, reading-list/home-screen/custom-DoH UI, chip touch target; plus download/queue persistence with crash recovery, private-tab downloads hidden and never persisted, DASH (`.mpd`) download with FFmpeg remux, and static site grabber with "Save site offline". Follow-up closure pass added proxy/DoH/auth/retry/redirect/resume/quota download options, MediaStore move without duplication, external-scheme prompt and share/search intents, SAF data export/import and encrypted backup UI, DASH multi-period/subtitles, tab-group UI, advanced download fields, and warning cleanup. A later pass added DASH `SegmentBase` byte-range support, torrent file picker, download rule editor, alternate speed limit, queue manager, start-shortcuts editor, post-download open-with action, and private-tab screenshot blocking. Site grabber captures rendered pages through the built-in capture extension action and native messaging. Rendered HTML is sent in 200,000-character chunks. Linked pages load one at a time in the active tab for rendered capture, then the start page is loaded again. A progress dialog shows saved page counts, and its Cancel button cancels the grab, stops tab navigation, and restores the start page. Blob URL link downloads now fetch the blob in the page content script and transfer base64 chunks to Skink for saving. A long press (600 ms) or context-menu action on a video or audio element with a `blob:` source also starts the blob download. Failed blob fetches (empty/streaming/DRM media) report a clear message and retry transient fetch failures; empty blobs fail immediately without retry. Retry is available only via the context menu ("Retry last failed media download"). Download is available only via the context menu ("Download media"). Decision: GeckoView does not expose a usable page-action UI (no pageAction symbol in the 162 jar), so all pageAction code was removed and the context-menu action is the single reliable entry point. The grab button keeps its normal behavior. Dead code (all-media download, page-action UI) was removed. Audio controls are handled like video (composed-path lookup). BlobChunkAssembler finish failures (unknown id, missing chunks, size mismatch) and the blobEnd reply (success/failure/exception) are covered by unit tests. Update downloads can be canceled from the update dialog and now report progress. Media detected on a page shows a download hint toast. See `AUDIT.md` for accepted limits (device tests blocked by phone setting, English-only UI, MSE/DRM blob media not supported). Compose text inputs use the state-based API and `OutlinedSecureTextField`.

- **1DM comparison (`docs/COMPARISON_1DM.md`):** Compared Skink against decompiled 1DM (`v20.0`, `/home/ameya/1dm-decompiled`) across all 9 areas with engine-vs-app attribution, measured APK/installed sizes and background PSS on device `2505DRP06I`, and ranked gaps without adding features.
- **Device testing & release fixes (`2505DRP06I`, Android 16):**
  - Verified uBlock Origin install from AMO `.xpi` (`Extensions (1)` + toolbar chip), `mini.iso` pause/resume (`16.9 MiB` -> resumed), HLS `x36xhzz.m3u8` download + FFmpeg remux (`x36xhzz.ts`, `484.2 MiB`), DASH `bbb_30fps.mpd` segment downloading (`282.5 MiB`), and `Check for updates (0.1.0)`.
  - Fixed `FileProvider` `file_paths.xml` (`Download/` singular + `runCatching` in `DownloadsScreen.kt`) after `"Open with"` crashed on `x36xhzz.ts`; verified chooser opens cleanly.
  - Fixed R8 stripping `org.libtorrent4j.swig` director methods in `app/proguard-rules.pro` (`NoSuchMethodError` on `SwigDirector_alert_notify_callback_on_alert`); rebuilt, installed, and verified `Big Buck Bunny` magnet dialog + `Torrent · Connecting` (`Resolving magnet…`).
  - Noted `TabManager.kt` `Autofill.Delegate` is currently a stub comment (no in-page password save/fill yet; CSV import/export + `KeystoreVault` + Android system `AutofillManager` only).
- **FTP, exact-time scheduling & WebRTC resolution:**
  - Implemented `FtpDownloader.kt` (passive `PASV`/`EPSV`, `USER`/`PASS`, `TYPE I`, `SIZE`, `REST` resume, SSRF public-IP check) wired into `DownloadEngine.kt` for `ftp://` URLs; unit-tested with a local `ServerSocket` FTP fixture in `FtpDownloaderTest.kt`.
  - Implemented exact-time wakeups via `AlarmManager` (`SCHEDULE_EXACT_ALARM` + `setExactAndAllowWhileIdle` / `setAndAllowWhileIdle` + `WorkManager` fallback) in `DownloadScheduler.kt` and `ScheduledDownloadReceiver.kt`; `nextWakeupMs` unit-tested in `SwStreamAndSchedulerTest.kt`.
  - WebRTC leak protection is not in `docs/REQUIREMENTS.md` and GeckoView `162.x` does not expose a live `GeckoRuntimeSettings` toggle for `media.peerconnection.*` (only static `configFilePath` YAML at `GeckoRuntime.create`).
  - Verified `./gradlew --no-daemon testDebugUnitTest lintDebug` passes.

## Assumed / Needs Manual Device Testing (No Emulator Used per User Request)
- Device install of the audit branch build is blocked on the connected Android 16 device (`INSTALL_FAILED_USER_RESTRICTED`); enable "Install via USB" and install `app/build/outputs/apk/debug/app-debug.apk`.
- Live device verification still needed:
  - Session restore after force-stop, unloaded tab restore, undo closed tab
  - Blob URL link download (chunked content-script transfer)
  - Long-press and context-menu blob download on video/audio elements
  - HLS download `.ts` output and remux
  - DASH `.mpd` download with video+audio remux
  - Download list restore after force-stop, private-tab download isolation
  - Site grabber "Save site offline"
  - External link prompt (`mailto:`/`tel:`), share text, web search intent
  - Bookmark/password export-import and encrypted backup/restore
  - Proxy, DoH, retry, and media move to system Downloads
  - Magnet add / pause / resume / remove
  - Extension tab create/close and 6 target extensions
  - Safe Browsing toggle and interstitials (`testsafebrowsing.appspot.com`)
  - Cold start < 2.5 s, 10 tabs + uBlock + 3 active downloads, idle memory delta ≤ 10%
  - TalkBack navigation, RTL, predictive back, rotation, hardware PiP, biometric prompt

## Blockers / External Actions Needed by User
- **Device install:** Allow USB installs on the test device.
- **Passkeys:** Not working until Google approves `org.skink.browser` in the Credential Manager privileged browser allowlist.
- **CI Secrets:** Add `SKINK_KEYSTORE_BASE64`, `SKINK_KEYSTORE_PASSWORD`, `SKINK_KEY_ALIAS`, `SKINK_KEY_PASSWORD` in GitHub repo settings.
- *(Note: No Google Play / Limited Distribution Developer Console registration is needed; Skink distributes exclusively via GitHub Releases.)*

## Next Concrete Step
- Install the `audit/fixes` build on a device, run the device checklist above, then review open P2 items in `AUDIT.md`.
