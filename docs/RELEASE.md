# Skink Browser — Release & Maintenance Guide

## 1. Distribution Channel
Skink is distributed **only via GitHub Releases** ([build.yml](../.github/workflows/build.yml)):
- `app-arm64-v8a-release.apk` & `app-armeabi-v7a-release.apk` (signed)
- `SHA256SUMS.txt`
- Auto-generated release notes
- `LICENSE`, `THIRD_PARTY_LICENSES.md`, and `skink-source.tar.gz`

## 2. Signing Key Backup (Critical)
- **Package ID:** `org.skink.browser`
- **Local Keystore:** `/home/ameya/.skink-keys/skink-release.jks` (alias `skink`, **never commit**)
- **Certificate SHA-256:** `FF:9F:98:54:93:6A:D0:54:00:C9:CA:0C:72:9D:79:CB:AD:85:1D:95:E5:5B:89:7F:C8:BC:3E:8B:A9:72:52:48`
- **Backup:** Copy the `.jks` file to two offline encrypted locations and store passwords + alias in your password manager.
- **GitHub Secrets:** Set `SKINK_KEYSTORE_BASE64`, `SKINK_KEYSTORE_PASSWORD`, `SKINK_KEY_ALIAS`, and `SKINK_KEY_PASSWORD`.

## 3. Automated GeckoView Updates
- Weekly cron (`17 6 * * 1`) in [build.yml](../.github/workflows/build.yml) checks `maven.mozilla.org` for new `geckoview` releases, bumps `gradle/libs.versions.toml`, runs `testDebugUnitTest`, `lintDebug`, and single-ABI `assembleRelease`, and publishes only if all pass. On failure, it opens a GitHub Issue.
- In-app `AppUpdater` checks GitHub Releases, verifies SHA-256 + signing certificate, installs via `PackageInstaller`, and warns if the build is >60 days old.

## 4. Google Registrations (Manual User Steps)
1. **Limited Distribution Developer Account (Free):** Register `org.skink.browser` + release SHA-256 in Google's Android Developer Console (up to 50 devices).
2. **Passkeys Privileged Browser Allowlist:** Submit `org.skink.browser` + release SHA-256 to Google's Credential Manager privileged browser allowlist.
