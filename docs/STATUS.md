# Skink Browser — Project Status

**Last Updated:** 2026-12-31  
**Current Phase:** Audit + remediation pass on branch `audit/fixes` (see `AUDIT.md`, `PROGRESS.md`)  
**Last Passing Build:** `./gradlew --no-daemon testDebugUnitTest` (61 tests) & `lintDebug` (0 errors) & `assembleDebug`

## Done & Verified (Build / Unit Tests / Lint / Screenshots)
- **Phase 0:** Verified versions, APIs, `PARITY.md`, `PHASE0_REPORT.md`, `libtorrent4j` & LGPL-2.1 `ffmpeg-ssl` sizing.
- **Phase 1:** Gradle/AGP 9.5.3 + GeckoView `162.0.20261218144139` + R8 + ABI splits (`arm64-v8a`, `armeabi-v7a`), signed release APKs, GitHub Releases self-updater + 60-day staleness check.
- **Phase 2:** `ExtensionManager` (MV2/MV3, AMO/`.xpi`, prompts, actions, popups, options, compatibility doc) + Firefox/Chrome features (tabs, reader, translation, TTS, PDF/print, HTTPS-Only, DoH, GPC, biometric lock, Keystore vault, data portability, widget).
- **Phase 3:** qtIDM-parity `DownloadEngine` (32 connections, `SegmentPlanner`, `FileNaming`, `BrowserCamouflage`, SSRF DNS pinning, `HlsDownloader` + `skink_remux.c` LGPL FFmpeg, `SwStreamSessionManager`, `DownloadScheduler`, isolated `MediaFire`/`GoogleDrive`/`GoFile` adapters) + `TorrentEngine` (`libtorrent4j:2.1.0-39`).
- **Phase 4 & UI:** Low-memory Gradle config (`-Xmx1536m`), `SkinkTokens.kt`, `SkinkComponents.kt`, `DownloadsScreen.kt`, `SettingsScreen.kt`, `BrowserScreen.kt`, Robolectric light/dark/200% font-scale screenshot tests, `lintDebug` clean.
- **Audit pass (this branch):** Fixed 3 P1 + 15 P2/P3 defects: download lifetime/foreground service, tab session state restore + lazy restore, HLS container target, Safe Browsing/tracking settings wiring, extension session delegates, address bar focus, biometric lock paths, toast/network-callback leaks, download speed/ETA, semantic naming, magnet tracking, updater permission/versionCode, reading-list/home-screen/custom-DoH UI, chip touch target; plus download/queue persistence with crash recovery, private-tab downloads hidden and never persisted, DASH (`.mpd`) download with FFmpeg remux, and static site grabber with "Save site offline". Follow-up closure pass added proxy/DoH/auth/retry/redirect/resume/quota download options, MediaStore move without duplication, external-scheme prompt and share/search intents, SAF data export/import and encrypted backup UI, DASH multi-period/subtitles, tab-group UI, advanced download fields, and warning cleanup. A later pass added DASH `SegmentBase` byte-range support, torrent file picker, download rule editor, alternate speed limit, queue manager, start-shortcuts editor, post-download open-with action, and private-tab screenshot blocking. Site grabber captures rendered pages through the built-in capture extension action and native messaging. Rendered HTML is sent in 200,000-character chunks. Linked pages load one at a time in the active tab for rendered capture, then the start page is loaded again. See `AUDIT.md` for accepted limits (device tests blocked by phone setting, English-only UI, two Compose text API deprecation warnings).

## Assumed / Needs Manual Device Testing (No Emulator Used per User Request)
- Device install of the audit branch build is blocked on the connected Android 16 device (`INSTALL_FAILED_USER_RESTRICTED`); enable "Install via USB" and install `app/build/outputs/apk/debug/app-debug.apk`.
- Live device verification still needed:
  - Session restore after force-stop, unloaded tab restore, undo closed tab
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
