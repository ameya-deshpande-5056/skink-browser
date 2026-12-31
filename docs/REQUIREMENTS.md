# Skink Browser — Requirements Ledger

## Core Constraints
- **Platform:** Kotlin + Jetpack Compose (Material 3) hosting `GeckoView` via `AndroidView`. Min Android 8.0 (API 26), target latest stable API (`compileSdk = 37.2`, `targetSdk = 37`). Separate signed APKs for `arm64-v8a` and `armeabi-v7a` with R8 and Baseline Profiles.
- **Maintenance & Autonomy:** Prefer less code, fewer dependencies, and low upkeep without dropping features. Work autonomously; stop only for money, user identity/secrets, overwriting external work, or dropping requirements.
- **Distribution:** GitHub Releases only (signed APK per ABI, `SHA256SUMS.txt`, release notes, `LICENSE`, `THIRD_PARTY_LICENSES.md`, source tarball).
- **Low-Memory Build:** `gradle.properties` uses `-Xmx1536m -XX:MaxMetaspaceSize=512m`, `workers.max=2`, `parallel=false`, `in-process` Kotlin, `--no-daemon` in CI, separate lint/test runs, one ABI at a time.

## Browser & Extensions
- **Basics:** Tabs, private tabs, address bar with toggleable search suggestions, bookmarks, history, session restore, find in page, desktop mode, fullscreen video, file upload, site permissions, tracking protection, dark mode, default-browser support.
- **Firefox/Chrome Features:** Tab groups/search/recently closed/swipe-to-switch/close old tabs; reader view, on-device translation, read aloud, reading list, offline save, PDF, print, text size; HTTPS-only, DoH, GPC, Safe Browsing, per-site settings, autoplay block, clear data on exit, biometric lock for private tabs, safety check; local password/address/card autofill (passkeys **marked not working** until Google privileged browser approval); PiP, background media, home shortcuts, web notifications; top/bottom toolbar (bottom default), custom search, voice search, share, widget, configurable start page; Chrome/Firefox bookmark HTML & password CSV import/export, encrypted local backup.
- **Extensions:** MV2 & MV3 via `WebExtensionController`, AMO & `.xpi` install, prompts, toolbar actions/popups, options pages, tab create/close, private-mode toggle, enable/disable/remove, auto-updates, compatibility table.
- **No cloud sync, telemetry, ads, or news feed.**

## Download Manager (qtIDM Parity) & BitTorrent
- Native Android implementation matching `/home/ameya/qtIDM` (`PARITY.md`), keeping MediaFire, Google Drive, and GoFile adapters **isolated** with per-adapter tests, fail-safe errors, **Refresh link** action, and zero `.part` corruption.
- **FFmpeg (D6):** LGPL-2.1 `io.github.yearsyan:ffmpeg-ssl:8.1.3-r1` via Prefab JNI (`skink_remux.c`).
- **BitTorrent:** `libtorrent4j:2.1.0-39` (`arm64-v8a` & `armeabi-v7a`), sharing download list/queues/speed/categories/notifications/metered rules; magnet + `.torrent`, file selection/priorities, sequential, DHT/PEX/trackers/encryption, resume/recheck, path-traversal blocking, 4 GB limits, defaults: ask before adding, upload only on unmetered, stop seeding at ratio 1.0, IP-visibility warning, private-tab confirmation.

## Explicit Exclusions (Removed at User's Request)
1. **D7 (Archive preview & extraction, ZIP/ZIP64, archive libraries):** Removed. Archives download normally with "Open with".
2. **`yt-dlp` & social-media extraction (YouTube/Bilibili, `yt-dlp` updater/rollback):** Removed.
3. **Emulators:** Do not create/use Android emulators; user tests on real devices manually.
4. **GPL-3.0:** Avoided by not bundling `youtubedl-android` and using LGPL-2.1 `ffmpeg-ssl` dynamically; Skink is **MIT**.

## UI Brief
- Material 3 tokens (`SkinkTokens.kt`) & reusable components (`SkinkComponents.kt`), bottom toolbar default, 48 dp touch targets, `Icons.Rounded` only, Undo for reversible actions, confirm only destructive ones, dense download list with multi-select, sentence-case states (`loading/empty/error/offline/permission-denied`), TalkBack, 200% font scale, RTL.
