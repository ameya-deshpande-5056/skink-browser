# Skink Browser

A lightweight, low-maintenance Android browser (Kotlin + Jetpack Compose + GeckoView) with a built-in qtIDM-parity download manager and `libtorrent4j` BitTorrent client.

**Latest Release:** `v0.0.3` ([CHANGELOG.md](CHANGELOG.md))  
**License:** MIT  
**Package ID:** `org.skink.browser`  
**Minimum Android:** 8.0 (API 26) · **Target:** Android 17 (API 37)  
**ABIs:** Separate signed APKs for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `universal` (all 4 ABIs incl. `x86`)

---

## 1. Key Features

- **Browsing:** Tabs with drag-to-reorder (phone/tablet grid & tablet tab strip), in-memory preview thumbnails & horizontal swipe-to-close, origin-keyed site favicons (`FaviconCache`, in-memory only for private tabs), private tabs (biometric lock optional, excluded from disk, screenshot blocking), tab groups with color labels, tab search, recently closed reopen, tab pinning/duplication, swipe-to-switch, Back & Forward on both phone and tablet toolbars, desktop-style tablet Chrome shell (`isDesktopTabletLayout`: flared tab strip, inline omnibox with in-window anchored suggestions, full-width `about:*` internal pages, 5-section overflow menu with inline `50%`–`200%` per-host zoom), phone landscape ergonomics, reader mode (`ReaderModeSheet`), on-device page translation, read aloud (lazy `TextToSpeech`), reading list & offline save (`ReadingListSheet`), PDF export & print, find in page, desktop mode (`userAgentMode` + `viewportMode`), fullscreen video, file upload, PiP, home screen shortcuts & search widget, hardware keyboard shortcuts, Chrome/Firefox bookmark HTML & password CSV import/export, and AES-256-GCM encrypted local backup.
- **Privacy:** 3-level Enhanced Tracking Protection (`Off` / `Standard` default / `Strict`) with per-site exceptions in Page Information (persisted for normal tabs, strictly in-memory for private tabs), Safe Browsing, HTTPS-Only mode, DNS-over-HTTPS (DoH + custom HTTPS validation), Global Privacy Control (GPC), autoplay blocking, clear data on exit, global HTTP/SOCKS proxy & SSRF policy (`DownloadHttpClients`), local Keystore-encrypted autofill vault. *(Zero telemetry, zero cloud sync, zero ads.)*
- **Extensions:** Manifest V2 & V3 via GeckoView `WebExtensionController` (AMO & `.xpi` install with real icons, floating install status pill, permission prompts, pinned toolbar icons & compact `340.dp` anchored tablet popovers, options pages, private-mode toggle, enable/disable/remove, update checks). See [EXTENSION_COMPATIBILITY.md](docs/EXTENSION_COMPATIBILITY.md).
- **Download Manager (`PARITY.md`):** Up to 32 connections per download, 4 KiB dynamic segment splitting, stalled-connection preemption, Range-ignore fallback, passive FTP downloader (`FtpDownloader`), SSRF DNS pinning & literal private-IP blocking, browser TLS/header camouflage, MediaFire/Google Drive/GoFile expired-URL recovery, native multi-threaded HLS/AES-128 & DASH (`.mpd`) downloaders with LGPL-2.1 FFmpeg JNI remuxer (`ffmpeg-ssl`), ServiceWorker stream pulling, SAF download folder + `FilesScreen`, named queues, exact-time wakeups, metered-network pause/resume, and memory-pressure buffer shrinking.
- **BitTorrent (`libtorrent4j`):** Magnet links & `.torrent` files (read in memory), per-file selection & priorities, sequential & streaming modes, move storage, persistence (excluding private-tab torrents), DHT/PEX/encryption, path-traversal blocking, defaults to ask before adding, upload only on unmetered networks, stop seeding at ratio 1.0, IP-visibility warning, and private-tab confirmation.

---

## 2. Building from a Clean Clone

```bash
# 1. Run unit tests
./gradlew testDebugUnitTest

# 2. Build signed release APKs (one at a time for low-memory environments)
./gradlew --no-daemon assembleRelease -PsingleAbi=arm64-v8a
./gradlew --no-daemon assembleRelease -PsingleAbi=armeabi-v7a
./gradlew --no-daemon assembleRelease -PsingleAbi=x86_64
./gradlew --no-daemon assembleRelease -PsingleAbi=universal
```

APKs are output to `app/build/outputs/apk/release/` and packaged on GitHub Releases as:
- `skink-browser-<version>-arm64-v8a.apk`
- `skink-browser-<version>-armeabi-v7a.apk`
- `skink-browser-<version>-x86_64.apk`
- `skink-browser-<version>-universal.apk`

---

## 3. Signing Key Backup & Automated Updates (Critical)

See [KEYSTORE_AND_PASSKEYS.md](docs/KEYSTORE_AND_PASSKEYS.md) for:
1. Backing up `/home/ameya/.skink-keys/skink-release.jks` (certificate SHA-256: `FF:9F:98:54:93:6A:D0:54:00:C9:CA:0C:72:9D:79:CB:AD:85:1D:95:E5:5B:89:7F:C8:BC:3E:8B:A9:72:52:48`).
2. Setting the 4 GitHub Actions secrets (`SKINK_KEYSTORE_BASE64`, `SKINK_KEYSTORE_PASSWORD`, `SKINK_KEY_ALIAS`, `SKINK_KEY_PASSWORD`) so weekly automated GeckoView bumps build, test, and publish signed releases automatically.
3. *(Optional, for passkeys only)* Applying for Google's privileged browser allowlist for `org.skink.browser` (no Google Play or Limited Distribution Developer Console account is needed for GitHub Releases distribution).

---

## 4. Known Limitations

- **Passkeys:** **Not working** until Google approves `org.skink.browser` in the Credential Manager privileged browser allowlist.
- **Cookie Banner Handling:** GeckoView removed `cookieBannerMode` in v132+; use uBlock Origin's *EasyList Cookie* filter list.
- **Runtime Verification:** Automated unit/Robolectric tests, `lintDebug`, CMake NDK builds (`arm64-v8a` & `armeabi-v7a`), R8 minification, and signed APK assembly pass in CI. Core flows (uBlock Origin `.xpi`, HTTP pause/resume, HLS remux, DASH segments, `FileProvider` open-with, magnet dialog, address editor overlay) have been tested on device. Newer features (SAF vendor providers, live libtorrent restart restore, metered-network callbacks, TalkBack, keyboard shortcuts, and Chrome Refresh UI on device) still need manual on-device verification.
