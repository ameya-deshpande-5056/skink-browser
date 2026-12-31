# Skink WebExtension Compatibility Table (Android / GeckoView 162)

This table documents WebExtension APIs (Manifest V2 & V3) that do not work or are restricted on Android when running inside GeckoView `162.0.20261218144139`.

| WebExtension API | Status on Android | Reason / Notes |
| :--- | :--- | :--- |
| `browser.windows` | **Not Supported** | Mobile Android browsers use single-window tab stacks; `windows.*` APIs are unavailable. |
| `browser.sidebarAction` | **Not Supported** | No desktop sidebar surface on mobile. |
| `browser.omnibox` | **Not Supported** | Mobile URL bar does not expose keyword omnibox hooks. |
| `browser.commands` | **Not Supported** | Desktop keyboard shortcut binding API is unavailable on mobile. |
| `browser.debugger` | **Not Supported** | Chrome DevTools protocol debugger attachment is not exposed on GeckoView Android. |
| `browser.devtools.*` | **Not Supported** | No in-browser DevTools panels on Android. |
| `browser.downloads` | **Restricted / Intercepted** | Desktop download manager UI does not exist; Skink routes downloads to its own download engine. |
| `browser.runtime.connectNative` | **Built-in / Privileged Only** | Requires `geckoViewAddons` permission; third-party AMO/.xpi extensions cannot spawn native Android processes. |
| `browser.userScripts` (MV3) | **AMO-Restricted** | Supported for user-script managers (e.g., Violentmonkey) when granted permission; restricted by AMO review policy for general extensions. |
| `browser.pageAction` / `browser.browserAction` / `browser.action` | **Supported (Toolbar + Popup)** | Rendered via Skink's extension toolbar & popup `GeckoView` sheet. |
| `browser.declarativeNetRequest` (MV3 dynamic rules) | **Supported** | Supported natively in GeckoView 162. |
| `browser.webRequest` / `webRequestBlocking` (MV2) | **Supported** | Supported natively in GeckoView 162 (used by uBlock Origin, etc.). |

## Target Test Matrix (To Be Device-Verified)
1. **uBlock Origin** (MV2, `webRequestBlocking`, cosmetic filtering, EasyList Cookie)
2. **Dark Reader** (MV2/MV3 content scripts & dynamic CSS)
3. **Violentmonkey** (MV2/MV3 `userScripts` & GM_* APIs)
4. **Bitwarden** (MV2/MV3 popup, background worker, storage, autofill)
5. **MV3 Background Script / Service Worker Extension** (non-persistent event page / SW)
6. **MV3 Dynamic Rules Extension** (`declarativeNetRequest.updateDynamicRules`)
