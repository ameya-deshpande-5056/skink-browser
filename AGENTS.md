# Skink Browser — Agent Entry Point

Skink is a lightweight, low-maintenance Android browser (`org.skink.browser`, MIT) built with Kotlin, Jetpack Compose (Material 3), and Mozilla GeckoView (`162.x`), featuring a qtIDM-parity download manager, LGPL-2.1 FFmpeg JNI remuxer, and `libtorrent4j` BitTorrent client.

## Read Order
1. [docs/STATUS.md](docs/STATUS.md) — Current phase, what is done, tested vs assumed, and next step.
2. [docs/REQUIREMENTS.md](docs/REQUIREMENTS.md) — Original prompt, follow-up changes, and explicit exclusions.
3. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) — Module layout, data flow, key files, and non-obvious traps.
4. [docs/DECISIONS.md](docs/DECISIONS.md) — Architectural choices, rationale, and rejected alternatives.
5. [PARITY.md](PARITY.md) — Download manager & BitTorrent feature parity matrix and test mapping.
6. [docs/RELEASE.md](docs/RELEASE.md) — CI workflow, GitHub Releases, GeckoView bumps, and keystore backup.

## Build & Test Commands (Low-Memory)
- Unit + Robolectric screenshot tests: `./gradlew --no-daemon testDebugUnitTest`
- Lint: `./gradlew --no-daemon lintDebug`
- Signed release APKs (one ABI at a time):
  - `./gradlew --no-daemon assembleRelease -PsingleAbi=arm64-v8a`
  - `./gradlew --no-daemon assembleRelease -PsingleAbi=armeabi-v7a`

## Conventions & Rules
- **Update `docs/STATUS.md` after every meaningful task**, not only at the end of a session.
- **Separate tested vs assumed:** Never claim a feature works on-device unless a test or official source proves it.
- **No hard-coded UI values:** Use tokens in `app/src/main/java/org/skink/browser/ui/theme/SkinkTokens.kt` and components in `SkinkComponents.kt`.
- **Autonomy:** Work autonomously through phases. Stop and ask only if you must spend money, need user identity/login/secrets, would delete/overwrite external work, or would drop a requirement.
- **Security:** Never write passwords, tokens, or signing keys to any tracked file or commit.
