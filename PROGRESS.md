# Skink Browser — Session Progress

**Date:** 2026-12-31  
**Branch:** `audit/fixes` (based on `main` @ `a87a284`)

## Done this session
1. Oriented: read docs, build files, manifest, all Kotlin sources, assets, native remuxer, tests, CI.
2. Baseline: `testDebugUnitTest` PASS, `lintDebug` PASS (0 errors), `assembleDebug` PASS.
3. Checked current guidance: Play target API (API 36 required since 2026-08-31; project targets 37), GeckoView latest `162.0.20261218144139` (matches pin), WCAG 2.2, OWASP MASVS, Material 3.
4. Wrote `AUDIT.md` with 14 fixed defects and open lists.
5. Fixed:
   - DEF-01 application-scope download/torrent engines + foreground service start/stop sync.
   - DEF-02 tab session state capture/persist/restore, lazy restore, undo/reopen state.
   - DEF-03 HLS `.ts` container target.
   - DEF-04 Safe Browsing / tracking protection settings wired to GeckoView + settings UI.
   - DEF-05 extension session delegates bound; correct tab close.
   - DEF-06 address bar focus + widget focus.
   - DEF-07 biometric lock enforced in tabs sheet.
   - DEF-08 toast moved to LaunchedEffect; network callback unregistered.
   - DEF-09 download speed/ETA calculation.
   - DEF-10 semantic file naming applied at completion.
   - DEF-11 magnet metadata fetch, handle tracking, root-name validation.
   - DEF-12 versionCode/versionName from env/CI; unknown-sources permission check.
   - DEF-13 reading list UI, add-to-home-screen, custom DoH UI.
   - DEF-14 touch target for extension chips; removed dead `DownloadsSheet.kt`.
6. Added tests: `BrowserStorageTest` (2), `FileNamingAndSecurityTest.hlsTargetFile...` (1). All 35 tests pass; lint clean; `assembleDebug` passes.

## Blocked
- Device install of new debug build failed: `INSTALL_FAILED_USER_RESTRICTED: Install canceled by user` on 854dn7qgkbu4eiby (Android 16). Enable "Install via USB" / confirm on device, then install `app/build/outputs/apk/debug/app-debug.apk` and run the device checklist in `docs/STATUS.md`.

## Next steps
- Review open P2 items in `AUDIT.md` (O-01..O-13). O-02 (download persistence/crash recovery) and O-01 (unused request options) are the largest gaps.
- Add DASH download support if in scope for this cycle.
- Verify fixed items on device: session restore after kill, HLS download, magnet add/pause/resume, extensions tab delegates, biometric lock, Safe Browsing toggle.
- Run `assembleRelease -PsingleAbi=arm64-v8a` and `armeabi-v7a` after device verification.
