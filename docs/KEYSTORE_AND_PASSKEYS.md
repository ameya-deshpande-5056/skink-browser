# Release Signing Key Backup & Passkey Approval Guide

## 1. Fixed Package ID & Release Signing Key

- **Package ID (`applicationId`):** `org.skink.browser`
- **Release Keystore Location (local, outside git):** `/home/ameya/.skink-keys/skink-release.jks`
- **Key Alias:** `skink`
- **Certificate SHA-256 Fingerprint:**  
  `FF:9F:98:54:93:6A:D0:54:00:C9:CA:0C:72:9D:79:CB:AD:85:1D:95:E5:5B:89:7F:C8:BC:3E:8B:A9:72:52:48`
- **Certificate SHA-1 Fingerprint:**  
  `7C:C9:21:05:79:5F:C0:63:34:60:D8:9A:D0:B4:E1:53:07:B7:E5:3E`

### How to Back Up Your Signing Key
Losing `skink-release.jks` or its passwords permanently breaks all future in-app updates and invalidates your Android Developer Console registration.

1. **Copy the keystore file** (`/home/ameya/.skink-keys/skink-release.jks`) to at least **two** offline locations (e.g., an encrypted USB drive and an encrypted password-manager attachment).
2. **Store the passwords and alias** (`storePassword`, `keyPassword`, `keyAlias = skink`) in your password manager alongside the SHA-256 fingerprint above.
3. **For GitHub Actions CI:** Encode the keystore as base64 and add these 4 repository secrets:
   - `SKINK_KEYSTORE_BASE64`: `base64 -w0 /home/ameya/.skink-keys/skink-release.jks`
   - `SKINK_KEYSTORE_PASSWORD`
   - `SKINK_KEY_ALIAS` (`skink`)
   - `SKINK_KEY_PASSWORD`
4. **Never commit** `skink-release.jks` or `keystore.properties` to git (both are in `.gitignore`).

---

## 2. Applying for Google Privileged Browser Approval (Passkeys)

**Current Status:** **Passkeys are NOT working** until Google approves `org.skink.browser` in the privileged browser allowlist.

On Android 14+, GeckoView (`WebAuthnCredentialManager`) calls Android's `CredentialManager` with `setOrigin()` so passkey providers (like Google Password Manager) know which website is requesting the passkey. Credential providers reject `setOrigin()` from unapproved apps.

### How to Apply
1. **Prerequisites:**
   - Your package ID (`org.skink.browser`) and release certificate SHA-256 (`FF:9F:98:54:93:6A:D0:54:00:C9:CA:0C:72:9D:79:CB:AD:85:1D:95:E5:5B:89:7F:C8:BC:3E:8B:A9:72:52:48`) are finalized.
   - No Google Play or Limited Distribution Developer Console account is needed for GitHub Releases distribution.
2. **Submit Allowlist Request to Google:**
   - Follow Google's official Android Credential Manager documentation for privileged browsers (`android.com` → *Privileged apps / Credential Manager `CallingAppInfo` allowlist*).
   - Provide:
     - **Package name:** `org.skink.browser`
     - **SHA-256 signing certificate fingerprint:** `FF:9F:98:54:93:6A:D0:54:00:C9:CA:0C:72:9D:79:CB:AD:85:1D:95:E5:5B:89:7F:C8:BC:3E:8B:A9:72:52:48`
     - **Justification:** Open-source Android web browser using Mozilla GeckoView (`162.x`) needing `setOrigin()` for WebAuthn/passkey mediation.
3. **Note for Android 9:** On Android 9–13, GeckoView routes WebAuthn through Google Play Services FIDO2 APIs (unavailable on de-Googled devices without GMS).

---

## 3. Known Limitations & Measured APK Sizes
- **Passkeys:** Not working until Google privileged browser approval is granted.
- **Safe Browsing & Live Device Tests:** Configured in `SkinkApplication`, wired in `TabManager`, and unit/screenshot-tested locally, but **not yet runtime-tested on a physical device**.
- **Release APK Size (Measured with GeckoView 162 + `ffmpeg-ssl` + `libtorrent4j` + R8):** `app-arm64-v8a-release.apk` = **240 MB**, `app-armeabi-v7a-release.apk` = **194 MB**.
