# Skink Browser — Project Status

**Last Updated:** 2026-12-31  
**Current Phase:** Device bugfix pass (`onNewSession` crash, download handoff, onboarding/permissions) complete  
**Last Passing Commit:** Updating with `onNewSession`, `onExternalResponse`/`skink-capture`/`MediaStore`, and `OnboardingScreen` fixes  
**Last Passing Build:** `./gradlew --no-daemon testDebugUnitTest` & `lintDebug` & `assembleRelease -PsingleAbi=arm64-v8a` & `assembleRelease -PsingleAbi=armeabi-v7a`

## Done & Verified (Build / Unit Tests / Lint / Screenshots)
- **Phase 0:** Verified versions, APIs, `PARITY.md`, `PHASE0_REPORT.md`, `libtorrent4j` & LGPL-2.1 `ffmpeg-ssl` sizing.
- **Phase 1:** Gradle/AGP 9.5.3 + GeckoView `162.0.20261218144139` + R8 + ABI splits (`arm64-v8a`, `armeabi-v7a`), signed release APKs, GitHub Releases self-updater + 60-day staleness check.
- **Phase 2:** `ExtensionManager` (MV2/MV3, AMO/`.xpi`, prompts, actions, popups, options, compatibility doc) + Firefox/Chrome features (tabs, reader, translation, TTS, PDF/print, HTTPS-Only, DoH, GPC, biometric lock, Keystore vault, data portability, widget).
- **Phase 3:** qtIDM-parity `DownloadEngine` (32 connections, `SegmentPlanner`, `FileNaming`, `BrowserCamouflage`, SSRF DNS pinning, `HlsDownloader` + `skink_remux.c` LGPL FFmpeg, `SwStreamSessionManager`, `DownloadScheduler`, isolated `MediaFire`/`GoogleDrive`/`GoFile` adapters) + `TorrentEngine` (`libtorrent4j:2.1.0-39`).
- **Phase 4 & UI:** Low-memory Gradle config (`-Xmx1536m`, measured peak RSS 1.34–2.71 GiB), `SkinkTokens.kt`, `SkinkComponents.kt`, `DownloadsScreen.kt`, `SettingsScreen.kt`, `BrowserScreen.kt`, Robolectric light/dark/200% font-scale screenshot tests (inspected & clipping fixed), `lintDebug` clean.

## Assumed / Needs Manual Device Testing (No Emulator Used per User Request)
- Live device verification on Android 9 (4 GB) and latest Android:
  - Safe Browsing interstitials (`testsafebrowsing.appspot.com`)
  - 6 target extensions (uBlock Origin, Dark Reader, Violentmonkey, Bitwarden, MV3 background script, MV3 dynamic rules)
  - Cold start < 2.5 s, 10 tabs + uBlock + 3 active downloads, idle memory delta ≤ 10%
  - TalkBack navigation, RTL, predictive back, rotation, hardware PiP, biometric prompt

## Blockers / External Actions Needed by User
- **Passkeys:** Not working until Google approves `org.skink.browser` in the Credential Manager privileged browser allowlist.
- **CI Secrets:** Add `SKINK_KEYSTORE_BASE64`, `SKINK_KEYSTORE_PASSWORD`, `SKINK_KEY_ALIAS`, `SKINK_KEY_PASSWORD` in GitHub repo settings.
- *(Note: No Google Play / Limited Distribution Developer Console registration is needed; Skink distributes exclusively via GitHub Releases.)*

## Next Concrete Step
- Commit and push all working files, then verify on physical Android 9 and latest Android devices.
