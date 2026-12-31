# Skink Browser

A lightweight, low-maintenance Android browser (Kotlin + Jetpack Compose + GeckoView) with a built-in qtIDM-parity download manager and `libtorrent4j` BitTorrent client.

**License:** MIT  
**Package ID:** `org.skink.browser`  
**Minimum Android:** 8.0 (API 26) · **Target:** Android 17 (API 37)  
**ABIs:** Separate signed APKs for `arm64-v8a` and `armeabi-v7a`

---

## 1. Key Features

- **Browsing:** Tabs, private tabs (biometric lock optional, excluded from disk), tab groups, tab search, recently closed reopen, swipe-to-switch, reader view, on-device page translation, read aloud (lazy `TextToSpeech`), reading list & offline save, PDF export & print, find in page, desktop mode, fullscreen video, file upload, PiP, home screen shortcuts & search widget, top/bottom toolbar, Chrome/Firefox bookmark HTML & password CSV import/export, and AES-256-GCM encrypted local backup.
- **Privacy:** Enhanced Tracking Protection (Strict), Safe Browsing, HTTPS-Only mode, DNS-over-HTTPS (DoH), Global Privacy Control (GPC), autoplay blocking, clear data on exit, local Keystore-encrypted autofill vault. *(Zero telemetry, zero cloud sync, zero ads.)*
- **Extensions:** Manifest V2 & V3 via GeckoView `WebExtensionController` (AMO & `.xpi` install, permission prompts, toolbar actions & popups, options pages, private-mode toggle, enable/disable/remove, auto-updates). See [EXTENSION_COMPATIBILITY.md](file:///home/ameya/skink-browser/docs/EXTENSION_COMPATIBILITY.md).
- **Download Manager (`PARITY.md`):** Up to 32 connections per download, 4 KiB dynamic segment splitting, stalled-connection preemption, SSRF DNS pinning & IP rotation, browser TLS/header camouflage, MediaFire/Google Drive/GoFile expired-URL recovery, native multi-threaded HLS/AES-128 downloader with LGPL-2.1 FFmpeg JNI remuxer (`ffmpeg-ssl`), ServiceWorker stream pulling, named queues, metered-network rules, and memory-pressure buffer shrinking.
- **BitTorrent (`libtorrent4j`):** Magnet links & `.torrent` files, per-file selection & priorities, sequential download, DHT/PEX/encryption, path-traversal blocking, defaults to ask before adding, upload only on unmetered networks, stop seeding at ratio 1.0, IP-visibility warning, and private-tab confirmation.

---

## 2. Building from a Clean Clone

```bash
# 1. Run unit tests
./gradlew testDebugUnitTest

# 2. Build signed release split APKs (arm64-v8a & armeabi-v7a)
./gradlew assembleRelease
```

APKs are output to `app/build/outputs/apk/release/`:
- `app-arm64-v8a-release.apk`
- `app-armeabi-v7a-release.apk`

---

## 3. Signing Key Backup & Automated Updates (Critical)

See [KEYSTORE_AND_PASSKEYS.md](file:///home/ameya/skink-browser/docs/KEYSTORE_AND_PASSKEYS.md) for:
1. Backing up `/home/ameya/.skink-keys/skink-release.jks` (certificate SHA-256: `FF:9F:98:54:93:6A:D0:54:00:C9:CA:0C:72:9D:79:CB:AD:85:1D:95:E5:5B:89:7F:C8:BC:3E:8B:A9:72:52:48`).
2. Setting the 4 GitHub Actions secrets (`SKINK_KEYSTORE_BASE64`, `SKINK_KEYSTORE_PASSWORD`, `SKINK_KEY_ALIAS`, `SKINK_KEY_PASSWORD`) so weekly automated GeckoView bumps build, test, and publish signed releases automatically.
3. *(Optional, for passkeys only)* Applying for Google's privileged browser allowlist for `org.skink.browser` (no Google Play or Limited Distribution Developer Console account is needed for GitHub Releases distribution).

---

## 4. Known Limitations

- **Passkeys:** **Not working** until Google approves `org.skink.browser` in the Credential Manager privileged browser allowlist.
- **Cookie Banner Handling:** GeckoView removed `cookieBannerMode` in v132+; use uBlock Origin's *EasyList Cookie* filter list.
- **Runtime Verification:** All 19 unit tests, CMake NDK builds (`arm64-v8a` & `armeabi-v7a`), R8 minification, and APK signing passed locally. Live device/emulator testing (Safe Browsing test pages, 6 extensions, cold start < 2.5 s, 10 tabs + uBlock + 3 downloads on 4 GB Android 9 & latest Android) is pending your manual device check.
