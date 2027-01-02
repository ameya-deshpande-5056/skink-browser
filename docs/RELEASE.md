# Skink Browser — Release & Maintenance Guide

## 1. Distribution Channel
Skink is distributed **only via GitHub Releases** ([build.yml](../.github/workflows/build.yml)):
- `skink-browser-<version>-arm64-v8a.apk`, `skink-browser-<version>-armeabi-v7a.apk`, `skink-browser-<version>-x86_64.apk`, & `skink-browser-<version>-universal.apk` (signed; starting after `v0.0.1`)
- `SHA256SUMS.txt`
- Auto-generated release notes
- `LICENSE`, `THIRD_PARTY_LICENSES.md`, and `skink-source.tar.gz`

## 2. Signing Key Backup (Critical)
- **Package ID:** `org.skink.browser`
- **Local Keystore:** `/home/ameya/.skink-keys/skink-release.jks` (alias `skink`, **never commit**)
- **Certificate SHA-256:** `FF:9F:98:54:93:6A:D0:54:00:C9:CA:0C:72:9D:79:CB:AD:85:1D:95:E5:5B:89:7F:C8:BC:3E:8B:A9:72:52:48`
- **Backup:** Copy the `.jks` file to two offline encrypted locations and store passwords + alias in your password manager.
- **GitHub Secrets:** Configured (`SKINK_KEYSTORE_BASE64`, `SKINK_KEYSTORE_PASSWORD`, `SKINK_KEY_ALIAS`, `SKINK_KEY_PASSWORD`).

## 3. Release Process
1. Update `versionName` in [app/build.gradle.kts](../app/build.gradle.kts) and add release notes to [CHANGELOG.md](../CHANGELOG.md).
2. Update [STATUS.md](STATUS.md) and any affected documentation.
3. Commit, push `main`, and push an annotated tag (e.g., `git tag -a v0.0.1 -m "v0.0.1" && git push origin v0.0.1`).
4. [build.yml](../.github/workflows/build.yml) runs tests, lint, builds both signed ABI APKs (`arm64-v8a`, `armeabi-v7a`) with `SKINK_VERSION_NAME` set to the tag, packages `SHA256SUMS.txt` + licenses + source tarball, and publishes the GitHub Release automatically.

## 4. Automated GeckoView Updates
- Weekly cron (`17 6 * * 1`) in [build.yml](../.github/workflows/build.yml) checks `maven.mozilla.org` for new `geckoview` releases, bumps `gradle/libs.versions.toml`, runs `testDebugUnitTest`, `lintDebug`, and single-ABI `assembleRelease`, and publishes only if all pass. On failure, it opens a GitHub Issue.
- In-app `AppUpdater` checks GitHub Releases, verifies SHA-256 + signing certificate, installs via `PackageInstaller`, and warns if the build is >60 days old.

## 5. Google Registrations & Sideloading Notes
- **Distribution:** GitHub Releases only. **No Google Play or Limited Distribution Developer Console account is needed** (if a future Android device enforces Developer Verification for direct APK sideloading, install via `adb install` or Android's unverified-app Developer Options flow).
- **Passkeys Privileged Browser Allowlist (Optional):** Passkeys remain marked **not working** unless `org.skink.browser` + release SHA-256 are submitted to Google's Credential Manager privileged browser allowlist.
