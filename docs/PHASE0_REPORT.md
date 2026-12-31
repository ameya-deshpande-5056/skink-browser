# Skink Browser — Phase 0 Feasibility Report, Architecture & Risks

**Date:** 2026-12-31  
**License:** **MIT** (no GPL-3.0 dependencies remain; FFmpeg is dynamically linked LGPL-2.1)  
**Package ID:** `org.skink.browser`  
**Target Platform:** Android 8.0 (API 26) minimum, **Android 17 (API 37)** target (`compileSdk = 37`, `targetSdk = 37`)  
**ABIs:** `arm64-v8a` and `armeabi-v7a` (separate APKs via ABI splits)

---

## 1. Verified Versions & Official Release Links

| Component | Verified Stable Version | Official Source / Release Link |
| :--- | :--- | :--- |
| **GeckoView** | `162.0.20261218144139` (`geckoview-arm64-v8a`, `geckoview-armeabi-v7a`) | [maven.mozilla.org](https://maven.mozilla.org/maven2/org/mozilla/geckoview/geckoview-arm64-v8a/maven-metadata.xml) · [Firefox 162.0.2](https://product-details.mozilla.org/1.0/firefox_versions.json) |
| **Android Target API** | **API 37 (Android 17)** (`android-37.0` installed locally) | [Android API Levels](https://developer.android.com/tools/releases/platforms) |
| **Android Gradle Plugin (AGP)** | `9.5.3` | [Google Maven AGP](https://dl.google.com/dl/android/maven2/com/android/tools/build/gradle/maven-metadata.xml) |
| **Kotlin** | `2.5.0` | [Maven Central kotlin-stdlib](https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-stdlib/maven-metadata.xml) |
| **Jetpack Compose BOM** | `2026.12.00` | [Google Maven Compose BOM](https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/maven-metadata.xml) |
| **AndroidX Room** | `2.8.5` | [Google Maven Room](https://dl.google.com/dl/android/maven2/androidx/room/room-runtime/maven-metadata.xml) |
| **AndroidX Biometric** | `1.4.0` | [Google Maven Biometric](https://dl.google.com/dl/android/maven2/androidx/biometric/biometric/maven-metadata.xml) |
| **AndroidX WorkManager** | `2.12.0` | [Google Maven WorkManager](https://dl.google.com/dl/android/maven2/androidx/work/work-runtime-ktx/maven-metadata.xml) |
| **OkHttp** | `5.5.1` | [OkHttp Releases](https://github.com/square/okhttp/releases) |
| **FFmpeg (LGPL-2.1)** | `io.github.yearsyan:ffmpeg-ssl:8.1.3-r1` | [yearsyan/ffmpeg-android-build](https://github.com/yearsyan/ffmpeg-android-build) · [Maven Central POM](https://repo1.maven.org/maven2/io/github/yearsyan/ffmpeg-ssl/8.1.3-r1/ffmpeg-ssl-8.1.3-r1.pom) |

---

## 2. Licensing Check (Why Skink Does NOT Need GPL-3.0)

With `youtubedl-android` removed and FFmpeg sourced from `io.github.yearsyan:ffmpeg-ssl:8.1.3-r1` (**LGPL-2.1**, dynamically linked `.so` libraries via AGP Prefab):

| Dependency | License | Compatible with MIT Skink? | Notes |
| :--- | :--- | :--- | :--- |
| `io.github.yearsyan:ffmpeg-ssl:8.1.3-r1` | LGPL-2.1 | Yes | Dynamically linked shared libraries; no GPL flags (`--disable-gpl`). |
| `GeckoView` | MPL-2.0 | Yes | File-level copyleft; compatible with MIT app code. |
| `Kotlin`, `AndroidX`, `OkHttp` | Apache-2.0 | Yes | Permissive. |
| `qtIDM` (specification only) | MIT | Yes | Clean-room Kotlin reimplementation. |

**Result:** Skink can be licensed under **MIT** (or MPL-2.0), not GPL-3.0.

---

## 3. Scope Removals (At User's Request)

The following qtIDM features are **removed** from the plan, code, UI, settings, browser extension, updater, tests, and `PARITY.md`:
- **Archive preview & extraction (D7):** No ZIP/ZIP64 preview, no RAR/7z/tar extraction, no archive libraries. Archives download as normal files with an "Open with" action.
- **`yt-dlp` & Social Media Extraction:** No `youtubedl-android`, no YouTube/Bilibili/social extractors, and no `yt-dlp` in-app updater or rollback.
- **Retained:** Direct media, HLS, and DASH detection/downloading, plus file-host site adapters (`MediaFireAdapter`, `GoogleDriveAdapter`, `GoFileAdapter`).

---

## 4. FFmpeg Source, Size, License & Update Path (D6)

- **Source:** `io.github.yearsyan:ffmpeg-ssl:8.1.3-r1` on Maven Central ([`yearsyan/ffmpeg-android-build`](https://github.com/yearsyan/ffmpeg-android-build)), consumed via AGP `prefab = true`.
- **License:** **LGPL-2.1**.
- **Size:** Total 4-ABI AAR is 63,977,082 bytes (~61 MiB). Per-ABI in split APKs (`arm64-v8a` / `armeabi-v7a`): **~14–16 MB** compressed in APK.
- **Memory:** **0 MB idle** (loaded via `System.loadLibrary()` in a thin JNI remuxer only when an HLS/DASH mux job runs; ~20–40 MB transient during `-c copy` remuxing).
- **Update Path:** Pinned in `gradle/libs.versions.toml` and updated via standard Gradle dependency bumps (shipped in whole signed APK updates).

---

## 5. Safe Browsing, Passkeys & Impossible/Changed APIs

| Feature | Status | Details & Closest Alternative |
| :--- | :--- | :--- |
| **Safe Browsing** | **Supported** | Built into GeckoView (`ContentBlocking.SafeBrowsing`). Tested in Phase 1 against `testsafebrowsing.appspot.com`. |
| **Passkeys (WebAuthn)** | **Not working until Google privileged browser approval** | GeckoView uses Android `CredentialManager` (`setOrigin()`) on Android 14+, which rejects unapproved browsers. **How to apply:** Register `org.skink.browser` + release signing certificate SHA-256 in Google's privileged browser allowlist (Google Password Manager / Credential Manager privileged caller request). Until approved, mark passkeys as not working. |
| **Cookie Banner Handling** | **Removed in GeckoView 132+** | Removed by Mozilla. Mitigated via uBlock Origin *EasyList Cookie* or built-in extension script. |
| **Reader View** | **WebExtension-based** | Lazy-loaded Readability.js built-in WebExtension. |

---

## 6. APK Size & Memory Budget

| Component | APK Size (`arm64-v8a` / `armeabi-v7a`) | Idle Memory | Active Peak Memory |
| :--- | :--- | :--- | :--- |
| **Base App + Compose + Room + OkHttp** | ~4–6 MB | ~35–50 MB | ~60–80 MB |
| **GeckoView (`162.0.x`)** | ~45–55 MB | ~120–160 MB | ~250–450 MB (1 content process + tab unloading) |
| **`ffmpeg-ssl:8.1.3-r1` (LGPL-2.1)** | ~14–16 MB / ~12–14 MB | **0 MB** (lazy-loaded) | ~20–40 MB during remuxing |
| **`libtorrent4j:2.1.0-39` (MIT)** | ~6.7 MB / ~6.0 MB | **0 MB** (session active only when needed) | ~15–40 MB (capped for 4 GB devices) |
| **Total Per-ABI APK** | **~70–84 MB** (`arm64-v8a`) / **~67–81 MB** (`armeabi-v7a`) *(plus GeckoView `162.0.x` baseline measured at 192 MB / 153 MB)* | **~155–210 MB** | Fits 4 GB RAM devices |

---

## 7. Free Limited-Distribution Developer Account

- **Free** (\$0, no government ID) for up to **50 authorized devices** via QR/link handshake in the Android Developer Console.
- Requires: Google Account + 2-Step Verification + Google Payments profile (legal name/address only) + registering `org.skink.browser` and release keystore SHA-256.
