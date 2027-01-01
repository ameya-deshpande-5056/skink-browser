# Skink Browser — Screens, Flows, and Interaction Specification

> Detailed gesture thresholds, context-menu matrices, tab state transitions, download/torrent property availability and accessibility rules are specified in `docs/DESIGN_INTERACTIONS.md`.

This document maps all 35 required screens to the Compose implementation and defines entry points, layout, actions, states, and interaction flows. Shared component definitions live in `DESIGN_SYSTEM.md`; breakpoints live in `DESIGN_RESPONSIVE.md`.

## 1. Navigation Map

```
MainActivity
└── OnboardingScreen (first run only)
└── BrowserScreen (adaptive shell)
    ├── Compact: full-screen modules via BrowserMenuContent
    └── Tablet: SkinkAppRail (Browser | Downloads | Bookmarks | History | Extensions | Settings)
        ├── Browser
        │   ├── NewTabPage (about:blank)
        │   ├── GeckoView page surface
        │   ├── Address editor overlay + AddressSuggestionPanel
        │   ├── TabSwitcherScreen (grid/list, search, groups, multi-select, recent)
        │   ├── BrowserTabStrip (tablet)
        │   ├── BrowserMenuContent bottom sheet
        │   ├── PageInfoContent bottom sheet
        │   ├── PageContextMenuContent bottom sheet (from engine context menu)
        │   ├── FindInPageBar
        │   ├── Reader article overlay
        │   ├── Reading list sheet
        │   ├── Passwords and data tools sheet
        │   ├── ExtensionInstallDialog / ExtensionPopupDialog
        │   └── Permission / external-link / site-grab / backup / update dialogs
        ├── DownloadsScreen
        │   ├── DownloadDetailsPane / TorrentDetailsPane
        │   ├── AddDownloadDialog
        │   ├── EditDownloadOptionsDialog
        │   ├── TorrentConfigurationDialog
        │   ├── TorrentFileSelectionDialog (picked from MainActivity)
        │   └── QueueManagementScreen
        ├── BookmarksScreen
        ├── HistoryScreen
        ├── ExtensionsScreen
        │   ├── ExtensionDetailPane
        │   └── error dialog + remove confirmation
        └── SettingsScreen
            ├── Overview / category navigation
            ├── GENERAL, SEARCH, APPEARANCE, PRIVACY, DOWNLOADS, EXTENSIONS, ADVANCED, ABOUT
            ├── Dialogs: add rule, add shortcut, add search engine, clear browsing data
            └── UpdateStatusDialog
```

Navigation rules:
- Selecting a destination in the tablet rail switches the content pane and closes browser-only overlays.
- On phones, every module has a back arrow returning to Browser; Settings categories return to the Settings overview first.
- Android back (`BackHandler` in `BrowserScreen`) closes overlays in this order: address editor → menu → page info → page context menu → reading list → passwords/data → find bar → reader view → tab switcher → destination back to Browser; otherwise `MainActivity` delegates to `TabManager.goBack()` and then system back.

## 2. Browser Screens (1–10)

### 1. New Tab Page
- **Composable:** `NewTabPage` (`ui/screens/BrowserSurfaces.kt`), hosted by `BrowserScreen` when the active tab URL is `about:blank`.
- **Layout:** centered column at max 880 dp. Header "Skink" + optional "Private browsing" badge; pill search field + voice search button; sections: Favourites (start shortcuts, up to 4 with Edit link), Frequently visited (top hosts from history), Recent downloads (latest 3 with status/progress), Bookmarks (latest 4), Recently closed (latest 3). Expanded width uses two columns (left: favourites, frequent, recently closed; right: recent downloads, bookmarks). Compact/medium use one column.
- **Actions:** Search field opens address editor; voice search launches system recogniser; shortcut tap loads URL; section headers open Bookmarks/Downloads; recent download tap opens Downloads; recently closed tap reopens tab (private tabs go through biometric unlock if needed); "Edit" opens Settings (General, where start shortcuts are managed); New Tab Page section visibility is configured in Settings > General.
- **States:** if all sections are disabled or empty, a centered hint tells the user where to change them. There is no news/content feed (excluded by project requirements).
- **Notes:** Monogram tiles are used because favicon fetching is not wired. The NTP never shows private-tab downloads or history.

### 2. Active browsing screen
- **Composable:** `BrowserScreen` (`ui/BrowserScreen.kt`) with `GeckoView` AndroidView for `activeSession`.
- **Layout:** Scaffold with browser toolbar (bottom by default on compact, top on tablet or when configured), optional tablet tab strip, find bar, extension action chips, and web content. Loading line shown at toolbar edge. Content padded for system bars/IME unless fullscreen browsing is active.
- **Toolbar states:**
  - Address bar shows security indicator: visibility-off for private tab; warning triangle for `http://`; lock for `https://`; search icon for `about:blank`. Content description matches the state ("Private tab", "Not secure", "Secure connection").
  - Back disabled when `canGoBack` is false; Forward shown on medium/expanded; Reload becomes Stop while loading.
  - Tab count button shows total tab count and has description "Tabs, N open".
- **States:** no active tab → loading state "Opening browser"; page error (`lastErrorCode != 0`, not loading) → `SkinkStateView` ERROR "Page did not load" with "Try again" (reload); otherwise GeckoView.
- **Full-screen browsing:** when `uiState.isFullscreen`, toolbar/tab strip hide and content fills the window.
- **Actions:** all toolbar and menu actions are listed in sections 8–9. GeckoView itself handles text selection, copy, zoom, autofill, media, and webpage input.

### 3. Address-bar expanded state
- **Composable:** address editor overlay in `BrowserScreen`; `AddressSuggestionPanel` in `BrowserSurfaces.kt`.
- **Layout:** covers the browser pane (tablet rail stays visible). Top row: back button, 44 dp pill text field with search icon; trailing clear (when text non-empty) or voice search (when empty); "Go" text button. Below: suggestions panel.
- **States:** prefilled with current URL (empty on `about:blank`); focus requested and keyboard opens; IME Go submits. Invalid/blank input does nothing. On close, suggestions are cleared.
- **Interaction:** typing triggers debounced tab search suggestions via `TabManager.fetchSearchSuggestions` (normal tabs only, depending on settings). Back or back gesture closes the editor and clears focus.

### 4. Search suggestions
- **Composable:** `AddressSuggestionPanel`.
- **Sections:**
  - Clipboard: "Paste and go" with clipboard URL when query is blank.
  - Search with: chips for configured engines; current engine highlighted; selection updates the default template.
  - History matches and bookmark matches (up to 5 each) filtered by title/URL.
  - Live engine suggestions from `uiState.suggestions`; query suggestions open a search using the current engine; direct URLs open the page.
- **States:** long suggestion lists scroll; no matches shows the search action still; empty query shows engines and clipboard.
- **Accessibility:** each row is at least 48 dp and clickable; labels include the suggestion text.

### 5. Tab switcher
- **Composable:** `TabSwitcherScreen`.
- **Layout:** full pane. Top bar: back, title ("Tabs"/"Private tabs"), grid/list toggle icon, new tab button, overflow menu (close all, select tabs, recently closed). Search field ("Search tabs"); mode chips Normal (N) / Private (N) with private count; group chips All groups, named groups, Ungrouped; content grid (preview cards) or list.
- **Tab card contents:** monogram favicon tile, title (2 lines), host, group label, pinned marker, close button; active tab has primary outline, `surfaceContainerHighest`, and "Active" label. Pinned tabs sort first.
- **States:** empty mode/groups state; filtered search empty state; multi-select mode with selection bar (Select all, Close selected / Close all confirmation); recently closed section at bottom with Reopen buttons; new tab/private buttons respect biometric lock.
- **Actions:** tap selects and returns to browser; close removes tab; long-press action sheet per tab (pin/unpin, duplicate, group, close); overflow menu offers grid/list, select tabs, close all (with confirmation when >0), and Recently closed list; private tab selection/new tab requires biometric unlock when locked.

### 6. Tab groups
- **Composable:** group chips/filters and tab action dialog in `TabSwitcherScreen`; group assignment dialog in `BrowserScreen`.
- **Flow:** tap group chip in tab switcher to filter; overflow/tab action "Group" opens dialog with text field prefilled with current group; Save assigns `groupName`; Remove clears it. Groups are derived from tab state; a tab belongs to one group (or Ungrouped). Group names appear under tab titles in switcher cards and in tabs strip? Tab strip shows title only; action sheet shows group.
- **States:** no groups → only "All groups" and "Ungrouped" (ungrouped shown when at least one normal tab); empty group filter shows empty state.

### 7. Private browsing
- **Implementation:** `TabManager` private sessions (never persisted), private download lists in `DownloadEngine`, private torrents filtered by `isPrivateTab`, `SkinkTheme(isPrivateTab = true)` purple palette.
- **Surfaces:**
  - New Tab Page shows "Private browsing" badge and private-only recent data.
  - Toolbar security indicator uses visibility-off icon; tab switcher defaults to Private mode when active tab is private; private tabs show purple monogram/favicon and "Private" chip.
  - Browser menu has "New private tab"; private tabs are excluded from normal tab strip and session save.
  - Settings > Privacy has biometric lock, screenshot blocking, HTTPS-Only option for private tabs, and clear-data-on-exit.
  - Torrent confirmation dialog includes an explicit note that adding a torrent from a private tab exposes IP to peers and that uploads only run on unmetered networks.
- **States:** locked private tabs trigger `onRequestPrivateUnlock` before creating/selecting; recent downloads remain in private list only while private mode is active; closing the last private tab clears it.

### 8. Browser overflow menu
- **Composable:** `BrowserMenuContent` inside `ModalBottomSheet`.
- **Sections:**
  - Quick actions (4 tiles): New tab, Private, Downloads (badge count), Bookmarks (badge count).
  - Page: Bookmark/Remove bookmark (undo snackbar), Share, Find in page, Desktop site/Mobile site, Reader view, Translate page, Add to reading list, Save site offline, Save as PDF, Print, Add to home screen, Page information.
  - Library: Downloads (count), Bookmarks (count), History, Reading list, Extensions (count), Passwords.
  - Settings.
- **States:** page actions disabled when there is no page (`about:blank`); counts show only when > 0; menu scrolls.
- **Feedback:** bookmark toggles show snackbar with Undo; save-site shows progress dialog with Cancel; PDF/print call engine; translate calls engine; reader opens reader overlay; find opens find bar.

### 9. Page context menu
- **Composable:** `PageContextMenuContent` inside `ModalBottomSheet`, driven by `BrowserUiState.contextMenu` set from `GeckoSession.ContentDelegate.onContextMenu` (`PageContextElement`).
- **Contents:** header from link text/URI/alt/title; link actions: Open link, Open in new tab, Open in private tab, Download link, Copy link address, Share link; media actions (image/video/audio/file): Open in new tab, Save, Copy address; Copy link text when link text differs; empty hint when no link/media at point.
- **Actions:** navigation/current tab, private unlock for private tab, download scheduling with referer header and page title, copy to clipboard, Android share chooser. Sheet dismisses and clears engine context menu.

### 10. Page information
- **Composable:** `PageInfoContent` inside `ModalBottomSheet`; opened from browser menu.
- **Contents:** security header (Private tab · Not secure/Encrypted, Not secure, Connection is secure, Page information) with icon and explanatory line; Page title; Address; "Copy address" button; Site settings: Desktop site switch (toggles per-tab site mode), Autoplay ("Blocked/Allowed on this site"), Tracking protection ("Enabled/Off for this site"); private-tab privacy note; per-site rule hint when no saved site setting exists.
- **States:** page with no URL (about:blank) disables copy and shows "No page"; private pages use purple private status.

## 3. Download Screens (11–21)

### 11. Download dashboard
- **Composable:** `DownloadsScreen` (root), `DownloadFiltersAndSummary`, `DownloadListContent` (`ui/screens/DownloadsScreen.kt`).
- **Top bar actions:** sort/filter menu (newest/name/size/progress/speed; ascending/descending; file type categories Video/Music/Documents/Images/Compressed/Programs/General), Add download, overflow (Select all, Manage queues, Torrent settings, Alternate speed limit, About/policy actions).
- **Filters:** horizontal chips All (N), Active (N), Queued (N), Completed (N), Failed (N), Paused (N), Torrents (N).
- **Summary:** Download speed, Upload speed (torrent + upload traffic), Active count, Queued count; compact stat strip.
- **List:** sections "Files" and "Torrents" when both present, otherwise flat relevant items; row design in `DESIGN_SYSTEM.md`; failed rows show error snippet + "Refresh link" button; completed files show open/share actions; torrent rows show peers/seeds/ratio and up/download rates.
- **Multi-select:** long-press any row enters selection; top bar title becomes "N selected"; actions Pause, Resume, Delete; back/clear exits selection.
- **States:** empty overall ("No downloads yet" / "Add download"); empty filter/search ("Show all downloads"); private mode uses private records and torrents only; delete confirmation; activity uses snackbar feedback.
- **Sorting:** default newest first; active downloads sort by status then date? The list preserves engine order per sort; status badges make states explicit.

### 12. Active downloads
- **Implementation:** `DownloadFilter.ACTIVE` chip / filtered section in `DownloadsScreen`; rows show percent, downloaded/total, speed, ETA, progress bar, Pause/Cancel; overflow: Open with (if file exists), Share, Copy link, Remove from list, Delete file, Refresh link for failed. Active count includes downloading/verifying/connecting states from `DownloadStatus`.
- **States:** empty "No active downloads. Start a download from a webpage or use Add download."; queued tasks are separated under queued chip.

### 13. Completed downloads
- **Implementation:** `DownloadFilter.COMPLETED`; rows show Completed badge, total size, progress full, quick Open with action? The row offers Open with/Share via overflow, plus quick open/share; overflow also Copy link, Remove from list, Delete file.
- **States:** empty "No completed downloads yet."; private completed files are isolated in private mode; file missing/cannot open shows a snackbar/error from ACTION_VIEW launch failure.

### 14. Download details
- **Composable:** `DownloadDetailsPane` (`ui/screens/DownloadDetails.kt`).
- **Layout & content:** header with tile/name/status/progress/bytes and primary controls; section Transfer (status, speed, downloaded, remaining, ETA, connections/active segments); section File (name, category, size, destination path, source URL with Copy link, start time, elapsed); section Segments (segment count, each row index, status, progress bar, written/total, range); section Options (parallel connections, priority, retry attempts, queue, speed limit, schedule) with "Edit download options" button; error container with human-readable + raw error and Refresh link.
- **States:** live progress; verifying; paused; failed; canceled; completed; zero-byte/unknown-size server (progress uses indeterminate or 0% with bytes); server without range support shows single-segment note. Removing/deleting opens confirmation at parent; back returns to list on compact.
- **Configuration dialog:** `EditDownloadOptionsDialog` edits request fields: connections (1–32), queue, priority, speed limit, retry attempts, and calls `onUpdateRequest` which re-enqueues `request.copy(existingId = record.id)` to resume with new options.

### 15. Add download dialog
- **Composable:** `AddDownloadDialog` (`ui/screens/DownloadDialogs.kt`).
- **Flow:** opened from dashboard "+" or overflow; URL field; auto-detects magnet links and http(s)/ftp; basic section with URL, optional filename?; advanced section (expandable) for queue, connections, retry, speed limit, headers/auth/proxy, scheduling (start now vs scheduled date/time pickers, weekdays), checksum, destination options supported by `DownloadRequest`; validation inline; buttons Cancel and Add/Start HTTP/Add magnet.
- **States:** invalid/empty URL disables start; magnet input routes through confirmation when policy `askBeforeAdding` or private tab; "Choose .torrent file" button triggers system picker via `onPickTorrentFile`.

### 16. Download configuration
- **Implementation:** two connected surfaces: per-task `EditDownloadOptionsDialog` (from details) and global Settings > Downloads (`SettingsScreen.kt` category DOWNLOADS):
  - Storage: app download directory path displayed read-only (no directory picker implemented); open downloads/queues button.
  - Segmented downloading note (explains ranged requests and that more connections do not always mean faster speeds).
  - Download rules: per-domain connection and speed limits (`DomainRule` list; add dialog with domain, max connections 1–32, speed KiB/s, include subdomains; remove).
  - BitTorrent settings: Ask before adding torrents, Upload only on unmetered networks, stop seeding ratio choices 0.5/1.0/1.5/2.0/Never, max peers 30/60/100/200.
  - Queue and speed controls live in Downloads > Queue management.
- **States:** empty rules hint; add rule validation (domain required); settings persist through `BrowserSettings` and sync policy to `TorrentEngine` via `LaunchedEffect`; startup applies persisted torrent policy in `MainActivity`.

### 17. Queue management
- **Composable:** `QueueManagementScreen` (inside `DownloadsScreen.kt`), opened from dashboard overflow "Manage queues".
- **Layout:** scaffold "Queues"; Add queue row with name field and "Add" button; existing queue rows (Main + named) with enabled switch, concurrency stepper (0–64; 0 = unlimited), pending count; Metered networks policy chips Allow all / Hold new / Pause active; Alternate speed limit row showing current limit or Unlimited and button to edit in dialog.
- **States:** persistence via `DownloadScheduler` store (non-private queues/pending); speed limit dialog numeric input in KiB/s, empty/0 clears; metered policy applies immediately to scheduler.
- **Note:** private pending requests are not persisted; changing queue concurrency/enable dispatches due work; no new queue deletion (Main always present) is implemented.

### 18. Torrent dashboard
- **Implementation:** `DownloadFilter.TORRENTS` and the Torrents section of the download list; separate `TorrentRowItem` visual language (swap-vertical tile, `secondaryContainer`, upload/download line, peers/seeds/ratio, sequential marker).
- **Summary:** upload speed and active count include torrents; torrent rows show Connecting/Resolving metadata while metadata loads; failure rows show plain-language error.
- **Add torrent entry points:** Add download dialog magnet field, overflow "Add .torrent file" via system picker (`MainActivity` lists files and opens `TorrentFileSelectionDialog`), magnet link from clipboard/add dialog, context menu Download link? (magnet via intent / `TabManager` handleMagnet; browser link handling), share/open with intent handled in MainActivity (`handleIncomingIntent` → `tabManager.handleMagnet`).
- **States:** magnet invalid/metadata failure → FAILED with error message and More menu (Recheck/Remove); confirm dialog for magnet when policy/private; no peers yet shows zeros; uploaded data and ratio visible.

### 19. Torrent details
- **Composable:** `TorrentDetailsPane` (`ui/screens/DownloadDetails.kt`).
- **Header:** tile, name, status badge, progress bar with percent and downloaded/total, quick Pause/Resume, Recheck, Remove; error container when failed.
- **Sections:** Transfer (downloaded, uploaded, download speed, upload speed, ratio, peers, seeds, leeches, sequential mode, save directory); Files (N) list of files with size and selected/priority status; Pieces (verified/total with segment/piece availability bar); Trackers (list with current tracker marker, tier, verified state when available); details reflect actual libtorrent4j fields (`numPeers`, `numSeeds`, `numIncomplete` as leeches, `verifiedPieces().count()`, `currentTracker`, `trackers()`).
- **States:** metadata loading shows "Resolving magnet…" with no size; missing trackers/empty list shows "No trackers reported"; private-tab torrent shows private note? (filtered to private mode); remove confirmation offers Keep files / Delete files.

### 20. Torrent file selection
- **Composable:** `TorrentFileSelectionDialog` (`ui/screens/DownloadDialogs.kt`), invoked from MainActivity after picking a `.torrent` file.
- **Layout:** bounded dialog with title "Choose files", summary (selected count / total, selected bytes / total bytes), Select all / Clear buttons, scrollable file list with checkbox, file name, size, optional priority label; Cancel/Confirm.
- **States:** all selected by default; zero files error handled before dialog; confirm calls `TorrentEngine.addTorrentFile(file, isPrivateTab, selectedIndices)` and deletes the temp file; cancel deletes temp file. Metadata load errors show toast "Could not read torrent file".

### 21. Torrent configuration
- **Composable:** `TorrentConfigurationDialog` (`ui/screens/DownloadDialogs.kt`), opened from dashboard overflow "Torrent settings"; also Settings > Downloads BitTorrent section.
- **Fields:** Ask before adding torrents, Upload only on unmetered networks, stop seeding ratio chips, maximum peers chips, cache size blocks (advanced; shown as 8 MiB default note / numeric choices where present); Save applies via callback; Cancel leaves unchanged.
- **States:** changes persist to `BrowserSettings` and are pushed to `TorrentEngine.updatePolicy`; engine applies metered-upload pause immediately when needed.

## 4. Extension Screens (22–27)

### 22. Extension manager
- **Composable:** `ExtensionListPane` in `ExtensionsScreen` (compact/medium full screen; expanded left pane 360 dp).
- **Contents:** top bar installed count summary ("N installed · M enabled"), search field, error banner ("N extension issue(s)" + View errors) when issues exist, status message, scrollable rows:
  - 48 dp monogram, name + version, developer line if present, permission summary ("No special permissions", "N permission(s)", "Access to N site rule(s)", both), "Allowed in private browsing" label when true, enabled switch with content description "Enable/Disable name".
- **Top bar actions:** Refresh (refresh + check updates) and Add (install .xpi via system picker).
- **States:** empty ("No extensions installed" + Install .xpi button), no search matches with Clear search, issue dialog (all issues with timestamps), loading updates via status message; install prompt shown globally by `BrowserScreen` using `ExtensionInstallDialog`.

### 23. Extension details
- **Composable:** `ExtensionDetailPane` in `ExtensionsScreen` (expanded right pane, or compact full-screen with back).
- **Contents:** header monogram 48 dp, name, developer/version, description, homepage; Controls (Enabled switch, Allow in private browsing switch, Options button if `optionsPageUrl` exists, "Open popup or action" button if extension exposes an action, Check for updates, Remove extension); Permissions section; Compatibility note; Errors section.
- **States:** no permissions → "This extension requests no special permissions."; no errors → green check "No reported errors."; remove opens confirmation; updates refresh through manager.

### 24. Extension installation confirmation
- **Composable:** `ExtensionInstallDialog` (`ui/screens/BrowserSurfaces.kt`), triggered by `ExtensionUiState.pendingPrompt` from GeckoView install prompt delegate.
- **Contents:** "Add extension" label, monogram, name, developer/version meta, description, warning panel ("Only add extensions you trust…"), required permissions with human-readable labels and raw permission names, site access origins, optional permissions ("can ask for these later"), data collection permissions when provided by GeckoView, Cancel and "Add extension".
- **States:** permissions arrays empty → "This extension requests no special permissions."; decisions call `prompt.onDecision(true/false)`; extension install errors are recorded as issues and appear in manager/detail.

### 25. Extension permissions
- **Implementation:** Permissions section in `ExtensionDetailPane` and prompt dialog. Each permission row shows an icon (warning triangle for sensitive permissions such as tabs, cookies, history, downloads, webRequest, *://*, scripting; check circle for normal; unselected circle for optional not granted), human-readable description from `humanPermission`, and raw permission token when it differs and is not a URL pattern. Required permissions, site access origins, and optional permissions with Granted/Not granted status are grouped separately.
- **Limits:** GeckoView 162 `WebExtension.MetaData` exposes requiredPermissions, requiredOrigins, optionalPermissions/grantedOptionalPermissions, optionalOrigins, data collection permissions; it does not expose manifest version or per-site access grants. Skink shows the exact origin rules and does not invent site-access toggles or manifest-version labels.

### 26. Extension popup
- **Composable:** `ExtensionPopupDialog` (`BrowserSurfaces.kt`).
- **Behaviour:** hosts the GeckoView popup session inside a bounded dialog (max 400 dp wide, 200–560 dp tall) with title bar (extension name resolved from metadata; fallback "Extension") and close button. The extension's own HTML/CSS renders unchanged; scrolling, keyboard, focus, touch, and light/dark theme are controlled by the extension and GeckoView. Dismiss/close calls `extensionManager.closePopup()`.
- **States:** if no action popup exists, action trigger runs the extension action (per GeckoView behaviour); popup load errors recorded by ExtensionManager appear as issues. Skink does not wrap or redesign extension content.

### 27. Extension error details
- **Implementation:** error banner in manager opens `AlertDialog` "Extension errors" listing messages and timestamps (newest first); details pane shows per-extension errors in its Errors section with success state when none. `ExtensionManager` records update failures/install errors/prompt issues in `ExtensionUiState.issues`.
- **States:** no issues → "No extension errors are reported." / "No reported errors."; issue list scrollable for long histories.

## 5. Other Screens (28–35)

### 28. Bookmarks
- **Composable:** `BookmarksScreen` (`ui/screens/LibraryScreens.kt`).
- **Layout:** top bar "Bookmarks" with optional "Bookmark current page" icon when a web page is open (on phone/tablet accessible from this screen); search field ("Search bookmarks"); list rows with monogram, title, URL, overflow menu (Open in new tab, Open in private tab, Copy link, Share, Remove bookmark).
- **Actions:** row tap opens URL in current tab and returns to Browser; private tab respects unlock; copy/share show snackbar/chooser; remove shows snackbar "Bookmark removed" (bookmarking current page has Undo snackbar from browser; no undo here).
- **States:** empty "No bookmarks yet"; filtered empty "No matching bookmarks" with Clear search; running on tablet centered at 880 dp.

### 29. History
- **Composable:** `HistoryScreen` (`ui/screens/LibraryScreens.kt`).
- **Layout:** top bar "History" with "Clear" action when non-empty; search field; grouped list by day (`formatDay`), each row shows history icon tile, title/host, time · host, overflow (Open in new tab, Copy link, Share, Remove from history). History rows sorted newest first as stored.
- **Actions:** tap opens URL in current active tab; Clear opens confirmation "Clear history?" (explains cookies/site data are not changed) and calls `tabManager.clearHistory`; remove calls `removeHistory(url)`.
- **States:** empty "No history yet" (notes private tabs never add history); filtered empty with Clear search; max 500 entries persisted by BrowserStorage.

### 30. Settings overview
- **Composable:** `SettingsScreen` (`ui/screens/SettingsScreen.kt`).
- **Layout:** compact overview lists categories with 40 dp icon tile, title, subtitle, chevron, footer "Skink <version>"; tablet shows two-pane nav + General by default. Categories: General, Search engines, Appearance, Privacy and security, Downloads, Extensions, Advanced, About and diagnostics.
- **States:** category selection state; on compact back from category returns overview, back from overview returns Browser; on tablet back returns Browser.

### 31. Search engine settings
- **Composable:** `SettingsCategory.SEARCH` within `SettingsScreen`.
- **Contents:** default search engine list from `customSearchEngines` (selected shows "Default"; non-default can be Removed); Add search engine dialog (Name + URL template requiring `%s`, helper text); Search suggestions switch; privacy note that suggestions go to the search engine and are disabled in private tabs.
- **States:** removing the selected engine is not offered; blank name or template without `%s` disables Save; no custom engines still shows built-in defaults from settings.

### 32. Privacy settings
- **Composable:** `SettingsCategory.PRIVACY` section in `SettingsScreen`.
- **Contents:** Enhanced tracking protection, Safe Browsing, Global Privacy Control, Block autoplay; Private browsing: biometric lock, block screenshots; HTTPS-Only mode chips (Off / Private tabs / All tabs); site permissions explanation (engine prompts when sites request camera/mic/location/notifications; no fake permission manager); Clear browsing data on exit; "Clear all browsing data" (confirmation dialog) and "Set as default browser" (system settings intent).
- **States:** HTTPS-only and privacy values persist via `BrowserSettings` and are applied by `TabManager` runtime settings; clearing data requires confirmation; no cookie toggles are shown because the app does not expose granular cookie controls.

### 33. Appearance settings
- **Composable:** `SettingsCategory.APPEARANCE` section in `SettingsScreen`.
- **Contents:** Theme chips System/Light/Dark; Dynamic colour switch (Android 12+, note about private theme); Toolbar: Bottom address bar switch (phone note), Toolbar shortcut chips (None/Downloads/Bookmarks/Tabs/Extensions); Tabs: Tab layout chips Grid previews/List (note tablets always use tab strip; setting controls switcher); Font size: Page text scale chips 85/100/115/130% (applies to GeckoView; system font scaling also respected).
- **States:** all changes apply immediately via `onUpdateSettings` and persist; `MainActivity` passes `allowDynamicColor` to `SkinkTheme`; private tabs remain purple regardless.

### 34. Download settings
- **Composable:** `SettingsCategory.DOWNLOADS` section in `SettingsScreen` + `QueueManagementScreen` + `EditDownloadOptionsDialog`.
- **Contents:** Storage path display + "Open downloads and queues"; segmented downloading explanation; Download rules list + Add rule dialog; BitTorrent toggles and ratio/peer choices; link to downloads queue management via button.
- **States:** empty rules text; add rule requires domain; persisted torrent policy synced to engine; no directory picker and no notification toggle exposed because not implemented.

### 35. About and diagnostics
- **Composable:** `SettingsCategory.ABOUT` section in `SettingsScreen`.
- **Contents:** "Skink Browser <version>", package name; Diagnostics: Safe Browsing status + passkey limitation message (Google privileged browser approval pending), web engine (GeckoView MV2/MV3), torrent engine (libtorrent4j), stale build warning when `AppUpdater.isBuildStale()`; Updates: "Check for updates (<version>)" button opening `UpdateStatusDialog` with Available/UpToDate/Error states, download progress, Install/Cancel/Later; install explanation (GitHub Releases verified).
- **States:** update dialog handles installing progress and errors; no analytics/telemetry are collected or shown.

## 6. Supplementary Surfaces (Existing Features Kept)

- **OnboardingScreen:** first-run permissions and finish; unchanged flow, restyled by shared tokens.
- **Reader view:** full-screen scaffold with article title, Read aloud/Stop action, scrollable article paragraphs; back closes reader mode and stops TTS.
- **Reading list sheet:** add page/save offline actions and saved page list with offline marker and remove.
- **Passwords and data tools sheet:** password list, passkey limitation note, export/import bookmarks/passwords via SAF launchers, encrypted backup create/restore dialogs (passphrase >= 8 chars).
- **Site offline grab:** progress dialog with saved/waiting counts, linear progress, Cancel restores start page; uses rendered page capture and linked page navigation.
- **External link prompt:** allow/deny dialog for non-web schemes.
- **Site permission prompt:** Allow/Deny for engine permission requests.
- **Update dialog:** update check result, install progress, cancel.
- **Tab group assignment dialog:** Save/Remove/Cancel.
- **Find in page bar:** query field, match counter "current/total", Previous/Next, close; live search via engine.

## 7. Interaction Flows

### 7.1 Launch and browse
1. First run: Onboarding → permissions → finish; later runs: Browser restores normal tabs (private tabs never restored).
2. New empty tab shows New Tab Page; search field opens address editor; typing shows suggestions; Go/IME opens URL/search in active tab.
3. Toolbar shows loading line, then page; error states show Retry.
4. Long-press/context menu on page elements opens page context sheet; selection from sheet acts on tab/download/clipboard/share.
5. Back navigation closes overlays before leaving page; tab Back/Forward controlled by toolbar or system back.

### 7.2 Tab management
1. Tab count → tab switcher; tablet tab strip stays visible.
2. New tab/private; long-press tab actions (pin/duplicate/group/close); group chips filter; search tabs; select mode for bulk close; close-all confirmation.
3. Closing a tab records it in recently closed (normal tabs persisted); tab switcher recent section or reopen reopens it; private closed tabs are not persisted.

### 7.3 Download from web
1. Link/media download from page context menu, or browser download interception/site adapter in engine, or Add download dialog.
2. Request enters `DownloadScheduler` queue; dashboard shows row with status/progress; notifications/foreground service continue work outside app.
3. Row tap opens details; Pause/Resume/Cancel; failure shows error and Refresh link (opens source page / updates request); edit options re-enqueues with existingId; removal confirms delete/keep choice.
4. Completed file: Open with/Share via overflow; status Completed; file remains in list; optional auto-move/remove handled by request fields.

### 7.4 Torrent from magnet/.torrent
1. Magnet link via Add download dialog, clipboard, page intent, or `.torrent` via overflow file picker.
2. Magnet shows confirmation when policy/private; `.torrent` lists files first for selection.
3. Torrent appears in Torrents section with "Resolving magnet..." then metadata; details show peers/seeds/leeches/pieces/trackers; Pause/Resume/Recheck/Remove; remove confirms keep/delete files.
4. Policy changes in settings/configuration apply live; uploads pause when metered and upload-only-unmetered is on; seeding stops at ratio policy.

### 7.5 Extension install and use
1. Install `.xpi` from Extensions manager Add button or AMO page via `TabManager`/`ExtensionManager`.
2. GeckoView install prompt becomes `ExtensionInstallDialog` with exact permissions/site rules; Add or Cancel.
3. Manager lists extension; details control enable, private browsing, options, action popup, update check, remove (confirm).
4. Toolbar actions row triggers action/popup; popup hosts GeckoView session in `ExtensionPopupDialog`; errors surface as issues banner/detail.

### 7.6 Settings and data tools
1. Browser menu → Settings; compact sees overview, tablet sees rail + General.
2. Category selection edits settings; each change persists immediately; download rules/torrent policy sync to engines.
3. Advanced → Passwords and data tools opens sheet for export/import/backup; About → Check for updates opens update dialog.

## 8. State Matrix (Empty / Loading / Error / Success)

| Area | Empty | Loading | Error | Success |
|---|---|---|---|---|
| Browser page | No tab → "Opening browser" | Page load progress line; Loading state if no session | "Page did not load" + Try again | GeckoView page + secure/not-secure indicator |
| Tabs | Mode empty state in switcher | — | Private lock prompt if locked | Tab grid/list, active indicator |
| Downloads | No downloads + Add download; filter empty + Show all | Queued/waiting badges; indeterminate progress | Error message + Refresh link + Retry | Completed badge, full progress, Open with/Share |
| Torrents | Torrents filter empty + Add magnet note | "Resolving magnet metadata" | Invalid magnet/metadata failure + error text; Recheck/Remove | Completed/seeding badge, ratio/peers/trackers |
| Extensions | No extensions + Install .xpi; no search match | Update status message | Issue banner + error dialog + details errors | Enabled/disabled rows, permission list, update button |
| Bookmarks | No bookmarks | — | Open failure snackbar | Rows with monogram + overflow actions |
| History | No history note | — | — | Grouped day headers, rows |
| Settings | Not applicable | Update checking dialog state | Update error dialog; validation disables Save | Immediate persisted values + snackbars |
| Extension install | No permissions note | — | Issues recorded if install fails | Extension added to manager |
| Browser menu | Library counts hidden when 0 | — | — | Menu closes then action feedback |

## 9. Feedback and Undo

- Snackbar with Undo: bookmark toggle from browser menu/Bookmarks screen? Browser menu bookmark toggle has Undo; Downloads actions show snackbar confirmation ("Link copied", "Download removed", etc.).
- Destructive confirmations: delete downloaded files, remove torrent with files, remove extension, clear history, clear browsing data, close all tabs in tab switcher.
- Loading feedback: progress lines, status badges, snackbars, update download progress, site-grab progress dialog.
- Success feedback: bookmark undo snackbar, copied snackbar, export/import/backup toasts from TabManager, extension status texts, update dialog.

## 10. Hardware Keyboard Shortcuts (Implemented)

These are recommended for a future pass and are documented separately from implemented behaviour because `BrowserScreen` does not currently handle hardware key events:

| Shortcut | Action |
|---|---|
| Ctrl/Cmd + L | Focus/open address editor |
| Ctrl/Cmd + T | New tab |
| Ctrl/Cmd + Shift + N | New private tab |
| Ctrl/Cmd + W | Close active tab |
| Ctrl/Cmd + Shift + T | Reopen last closed tab |
| Ctrl/Cmd + Tab / Shift + Tab | Next/previous tab |
| Ctrl/Cmd + R | Reload |
| Ctrl/Cmd + F | Find in page |
| Ctrl/Cmd + D | Bookmark page |
| Ctrl/Cmd + J | Open Downloads |
| Ctrl/Cmd + H | Open History |
| Ctrl/Cmd + , | Open Settings |
| Escape | Close overlay / stop loading |

## 11. Explicit Non-Goals / Engine Limits

- No QR scanner is implemented (no scanner dependency in the project); the address editor offers clipboard paste, voice input, and typed input only.
- No news/content feed on the New Tab Page (excluded by `docs/REQUIREMENTS.md` and parity notes).
- Extension manifest version, background/service-worker status, and per-site access toggles are not exposed by GeckoView 162 and are therefore not shown as controls; compatibility is explained in the Extensions settings and docs.
- Cookie granular toggles, site permission manager, and notification toggle are not implemented; no fake controls are shown.
- Passkeys remain unsupported until Google approves the application for privileged browser access.
- User-facing strings remain English in this pass (no localisation framework in the project).
