# Skink Browser — Engineering Decisions

| Decision | Why | Rejected Alternative |
| :--- | :--- | :--- |
| **Single `:app` module + Compose** | Lower build memory (`-Xmx1536m`), fewer files, no XML/Fragments. | Multi-module Gradle setup (higher RAM/upkeep). |
| **GeckoView `162.0.20261218144139` public API** | Upstream security/web-compat without maintaining an engine fork. | Forking Gecko / Android WebView (no MV2/MV3 extensions). |
| **LGPL-2.1 `ffmpeg-ssl:8.1.3-r1` via Prefab JNI** | Dynamically linked `.so` keeps Skink **MIT**; matches qtIDM `ffconcat` + `-c copy` + MKV/subtitles. | Retired `FFmpegKit`; Media3 `1.11.2` (lacks MKV/subtitle/`ffconcat`); `youtubedl-android` (forces GPL-3.0). |
| **Drop D7 (archives) & `yt-dlp`** | Removed at user's request; reduces APK size and maintenance. | `libarchive` JNI / `junrar` / `youtubedl-android`. |
| **`libtorrent4j:2.1.0-39` (MIT)** | Maintained `libtorrent` bindings for `arm64-v8a` & `armeabi-v7a`; lazy session with 4 GB caps. | Custom BitTorrent protocol implementation. |
| **Isolated `downloads/sites/` adapters** | Each host adapter fails safely in its own file with dedicated tests; `.part` never corrupted. | Monolithic adapter file. |
| **Robolectric JVM screenshot tests** | Captures light, dark, and 200% font-scale PNGs in `./gradlew testDebugUnitTest` without an emulator. | Emulator-based UI tests (user tests on real devices). |
| **Low-memory Gradle (`-Xmx1536m`, `--no-daemon`, `-PsingleAbi`)** | Measured peak RSS 1.34–2.71 GiB; fits constrained runners/machines. | Default multi-ABI parallel daemon builds. |
