# Skink Browser — Responsive Behaviour Specification

Skink adapts to available window size, not device marketing labels. The implementation is in `ui/adaptive/SkinkAdaptive.kt` and the screen layouts listed below.

## 1. Window Size Classes

Based on Android adaptive-apps guidance (`developer.android.com/develop/adaptive-apps` and the canonical layout docs), with two width breakpoints and two height breakpoints relevant to this app:

| Class | Width | Meaning in Skink |
|---|---|---|
| Compact | `< 600 dp` | Phones, folded compact foldables, narrow split-screen windows |
| Medium | `600–839 dp` | Small tablets, foldables unfolded, large phones in landscape, split-screen on tablets |
| Expanded | `>= 840 dp` | Large tablets and desktop-class tablet landscape, multi-window on large displays |

| Height class | Height | Meaning |
|---|---|---|
| Compact | `< 480 dp` | Landscape phones, short split-screen windows; navigation rail becomes scrollable |
| Medium | `480–899 dp` | Standard phone portrait and many tablet split windows |
| Expanded | `>= 900 dp` | Large tablets in portrait, tall desktop windows |

`SkinkWindowInfo` exposes:
- `isCompact` (`< 600 dp`)
- `isTablet` (`>= 600 dp`)
- `supportsTwoPane` / `isExpandedWidth` (`>= 840 dp`)
- `isShort` (`< 480 dp`)
- `isLandscape` (`width > height`)
- `widthDp`, `heightDp`

Width and height are read from `LocalConfiguration.current` at composition time. Rotating the device or resizing a multi-window/foldable window recomposes with new classes.

## 2. Navigation Architecture

### 2.1 Top-level destinations

1. Browser
2. Downloads
3. Bookmarks
4. History
5. Extensions
6. Settings

### 2.2 Compact windows (phones)

- No persistent navigation bar. The browser is the home surface and keeps the full viewport for web content.
- Secondary modules open full-screen from the browser overflow menu (Quick actions: New tab, Private, Downloads, Bookmarks; Library: History, Reading list, Extensions, Passwords; Settings).
- Top-level screens use `SkinkFullScreenScaffold` with a back arrow. Back returns to the browser.
- Downloads, Extensions, Settings, Bookmarks, and History display a back arrow. Within Settings, the overview list is the first screen; a category replaces it with a back arrow to the overview.
- Within Downloads, tapping a row replaces the list with a full-screen details pane with a back arrow (see compact detail flow).
- Extensions: tapping a row replaces the list with a full-screen detail pane with a back arrow.

### 2.3 Medium and Expanded windows (tablets, unfolded foldables, wide windows)

- A persistent 80 dp navigation rail (`SkinkAppRail`) is pinned to the start edge with the six destinations. It stays visible across module changes.
- Label-only? No: each rail item has icon + short label, 64 dp high, with selected pill indicator.
- The rail respects system bar insets and scrolls vertically when `isShort` so every destination is reachable in landscape/split-screen.
- In Medium width (`600–839 dp`), modules fill the area beside the rail using one pane (no split list-detail except Settings).
- In Expanded width (`>= 840 dp`), list-detail screens show two panes simultaneously.

### 2.4 Adaptive layout matrix

| Surface | Compact `<600` | Medium `600–839` | Expanded `>=840` |
|---|---|---|---|
| Navigation | Browser menu + full-screen modules | Persistent rail | Persistent rail |
| Browser chrome | Top or bottom toolbar (setting); no tab strip | Top toolbar + horizontal tab strip | Top toolbar + horizontal tab strip |
| Tab switch | Full-screen grid/list switcher | Tab strip + grid/list overlay | Tab strip + grid/list overlay |
| New Tab Page | Single column, readable width | Single column, max 880 dp | Two columns inside max 880 dp |
| Downloads | Dashboard + full-screen details | Dashboard + full-screen details | Dashboard list pane (360 dp) + details pane |
| Extensions | Manager list + full-screen details | Manager list + full-screen details | Manager list pane (360 dp) + details pane |
| Settings | Category overview → category screen | Two-pane: 212 dp category nav + category content | Two-pane: 248 dp category nav + category content |
| Bookmarks / History | Full-screen list, max readable width | Centered list, max 880 dp | Centered list, max 880 dp |
| Browser menu / page info / context menu | Bottom sheet | Bottom sheet, 640 dp max content | Bottom sheet, 640 dp max content |
| Extension popup | Dialog up to 400 dp wide, 200–560 dp high | Same | Same |

## 3. Browser Interface

### 3.1 Toolbar placement

- Setting `BrowserSettings.bottomToolbar` controls the phone toolbar position:
  - **Bottom (default):** toolbar at the bottom of the browser Scaffold, above the system navigation area. One-handed reach for refresh, tabs, and menu.
  - **Top:** toolbar above web content. The bottom safe area is left to the system and webpage.
- On tablet/medium+ (`!isCompact`), the toolbar is always at the top under the horizontal tab strip, matching a desktop-class browser layout. This is stated in Settings > Appearance ("Keep controls within reach on phones; tablets use a top toolbar").
- In full-screen browsing (`uiState.isFullscreen`), the toolbar and tab strip are hidden and the browser Scaffold drops its system-bar/IME padding so GeckoView can occupy the whole window. Language and content stay visible to the edge.
- Page-load progress line sits at the top edge of the bottom toolbar, or the bottom edge of the top toolbar/tab strip stack, 2 dp high.
- Optional toolbar shortcut (`ToolbarShortcut`: None, Downloads, Bookmarks, Tabs, Extensions) adds one 48 dp icon button between the tab count and menu.

### 3.2 Toolbar controls

- Compact: Back, omnibox, Reload/Stop, tab count, optional shortcut, menu. Forward is omitted to protect the omnibox width on narrow screens; it is available on medium/expanded windows. Page navigation history for phones can be reached by going back to the source page; a long-press back history menu is a recommended future enhancement and is not implemented.
- Medium/Expanded: Back, Forward, wide omnibox, Reload/Stop, tab count, optional shortcut, menu.
- Swipe left/right on the toolbar row switches adjacent tabs (60 px threshold). This is active only on the toolbar, not over GeckoView content, so it does not fight webpage horizontal gestures.
- Extension action chips appear in a horizontally scrollable row under the toolbar when extensions expose browser actions.

### 3.3 Address bar expanded state

- Tapping the omnibox or the NTP search field opens a full-pane address editor that covers the browser pane (not the tablet rail).
- Layout: top row (Back button, pill text field, Go button), divider, then `AddressSuggestionPanel` filling remaining height and scrolling.
- Components:
  - Clipboard suggestion ("Paste and go") when clipboard text is an http(s) URL and query is empty.
  - Search engine chips when query is empty, reflecting `customSearchEngines` and the current template. Selecting an engine updates `BrowserSettings.searchEngineTemplate`.
  - History matches (up to 5) and bookmark matches (up to 5) filtered locally by title/URL.
  - Live suggestions from `TabManager.fetchSearchSuggestions` in normal tabs (respects search suggestion setting and private-mode rules).
- IME action is Go. Software keyboard insets are applied with `imePadding()`; the suggestion list scrolls within remaining space, so the keyboard does not push the suggestions off-screen.
- On tablets, the editor still fills the content pane to the right of the rail.

### 3.4 Tablet tab strip

- `BrowserTabStrip` sits above the toolbar on medium/expanded windows.
- Shows only tabs of the current privacy mode (normal or private).
- Each tab: 18 dp monogram tile, one-line title with ellipsis, 48 dp close area, active tab gets `surfaceContainerHighest` background and a 2 dp primary bottom indicator; content descriptions include title and ", active".
- Pinned tabs show a bookmark/pin icon instead of the close glyph in the strip. Tabs are sorted pinned first then most recent activity.
- The strip scrolls horizontally; width per tab is 128–224 dp. A "+" button creates a tab in the current mode; the overflow/list button opens the full tab switcher overlay for search, groups, multi-select, and recently closed tabs.
- Long-pressing a tab opens the tab switcher overlay.

### 3.5 Phone landscape, foldables, split-screen

- Because breakpoints use window width, a phone rotated to landscape often enters Medium (e.g., ~780 dp wide). It then gets the rail and tab strip. This is the Android adaptive recommendation, but it reduces usable height; the rail becomes scrollable when the window height is `< 480 dp`.
- Foldables unfolding from compact to medium/expanded switch from menu navigation to rail and tab strip without changing state. Selected destination and open sheets are preserved through recomposition.
- In split-screen, width can fall below 600 dp, returning to the compact layout. The browser keeps the active URL and tabs because `TabManager` state lives in the activity, not in the layout.

## 4. Downloads and Torrents

### 4.1 Dashboard layout

- Compact and Medium: top bar ("Downloads" + filter/sort, add, overflow), search field, horizontally scrollable status filter chips, summary stat tile (Download speed, Upload speed, Active, Queued), then list with sections "Files" and "Torrents" when both have items.
- Expanded: the same top bar, search, filters, and summary span the content width above a two-pane row:
  - Left pane 360 dp: list with sections. Selected row uses `surfaceContainerLow` and exposes selected state.
  - 1 dp divider.
  - Right pane: selected download/torrent details, or an empty "Select an item" state.
- On Compact/Medium, tapping a row opens the details pane full-screen with a back arrow. Removing a file/torrent opens confirmation dialogs over the current screen; after confirmation the app returns to the list (or keeps the two-pane selection cleared on tablet).
- On Expanded, details update live in the right pane as libtorrent/DownloadEngine state flows.

### 4.2 Download details layout

- Header row: 48 dp category tile, file name, status badge, 4 dp progress bar with percent and byte counts, primary controls (Pause/Cancel/Resume/Retry/Refresh link) in a wrapping row.
- Sections:
  - Transfer: status, speed, downloaded/remaining bytes, ETA, connections/segments status.
  - File: file name, category, size, destination path, source URL (copy button), start time, elapsed time.
  - Segments: per-segment rows with index, byte range, written bytes, status. When the server does not support ranges/segmented downloads, the segment section explains that a single connection is used; it never claims segmented downloading will speed things up.
  - Options: connection count, speed limit, queue, retry attempts, priority, scheduling window editable through `EditDownloadOptionsDialog` ("Edit download options").
  - Error: if failed, an error container shows the plain-language message and underlying error, plus "Refresh link" when a source page exists.
- Torrent details have a distinct structure: name/status, info hash (truncated/copyable if exposed), progress, selected files, transfer stats (downloaded, uploaded, download/upload speed, ratio), swarm (peers, seeds, leeches), pieces (verified/total with segment map), trackers list with current tracker marker, and controls Pause/Resume/Recheck/Remove. File selection is read-only after start unless the engine applies current priorities; the screen shows the files libtorrent4j reports.

### 4.3 Dialogs and queue management

- `AddDownloadDialog` is a scrollable bounded dialog with URL, advanced sections, scheduling time/day pickers, queue, and auth fields. It validates URL and shows inline errors; starts HTTP or magnet downloads based on input.
- `QueueManagementScreen` is a full-screen scaffold (back to dashboard) on all widths, with queue rows (Main plus named queues) showing enabled switch and concurrency stepper (0–64), metered-network policy choices (Allow, Hold new, Pause active), and alternate speed limit button. On tablet it fills the content area beside the rail.
- `TorrentConfigurationDialog` edits ask-before-adding, upload-only-on-unmetered, stop-seeding ratio, max connections, and cache blocks; persisted through BrowserSettings/Debug policy sync.
- `TorrentFileSelectionDialog` appears before starting a multi-file `.torrent` picked from storage; files are listed with checkboxes, sizes, select all/none, selected/total bytes, and Confirm/Cancel.

## 5. Extensions

- Compact/Medium: manager list (installed count summary, search, issue banner if errors exist, rows with monogram, name/version, developer, permission summary, private-browsing note, enable switch) → full-screen details with back arrow.
- Expanded: 360 dp manager list + detail pane. Initially the detail pane shows "Select an extension".
- Details layout is a scrolling column: header (48 dp monogram, name, developer/version, description, homepage), Controls (enabled switch, private browsing switch, Options, Open popup or action when the extension exposes an action, Check for updates, Remove), Permissions (required permissions with human-readable + raw permission names, site access origins, optional permissions with Granted/Not granted labels), Compatibility note, Errors section.
- Remove extension opens a confirmation dialog with explicit "Remove" label.
- Extension errors banner opens an `AlertDialog` listing recent issues with timestamps; details show only that extension's issues (plus global issues).
- `ExtensionInstallDialog` is a centered, bounded, scrollable dialog showing extension name, developer, version, description, trust warning, required permissions, host permissions, optional permissions, and data collection permissions (when GeckoView provides them), with Cancel and "Add extension".
- `ExtensionPopupDialog` hosts the extension's GeckoView session in a 400 dp-wide, 200–560 dp-high surface with a title bar and close button. Skink does not restyle or wrap the extension page; the extension controls its own layout and theme. The GeckoView handles keyboard, focus, scrolling, and touch inside the popup.

## 6. Settings

- Compact: "Settings" overview lists eight categories as 48 dp+ rows with 40 dp icon tile, title, subtitle, chevron. Selecting a category opens a full-screen category with back arrow.
- Medium and Expanded: two-pane layout with category rail on the start side (212 dp medium, 248 dp expanded) and selected category content on the end side, each with a 56 dp header. Category rail rows show icon + title, selected row uses `surfaceContainerHighest` and primary icon.
- Content max width is not artificially constrained for forms; long helper text wraps and controls remain at least 48 dp high.
- "Bottom address bar" is labelled as phone-only behaviour; tablet layout uses the top toolbar.

## 7. System Insets, Cutouts, and Input

- Edge-to-edge is enabled in `MainActivity` (`enableEdgeToEdge()`).
- Full-screen module scaffolds and browser chrome apply `systemBarsPadding()` and `imePadding()`. The tablet rail applies `systemBarsPadding()` so it clears the status bar, camera cutout area, and gesture navigation bar.
- On expanded two-pane screens, the left pane rail and right content each apply their own insets through their scaffolds; the split divider starts below the status bar as a result of the shared top-bar inset handling in `SkinkFullScreenScaffold`.
- When the keyboard opens for search/filter fields, `imePadding()` shrinks the scroll container. Fields are at the top of screens, so they stay visible.
- In full-screen browsing, web content draws under system bars intentionally; the browser hides chrome for immersive video/reading. System back still exits via `BackHandler` priority.
- Display cutouts: edge-to-edge content relies on `systemBarsPadding`/safe drawing areas from Compose; custom cutout handling is not separately implemented and must be checked on a device with a cutout.

## 8. Known Responsive Gaps / Manual Checks

These are documented honestly as not verified during this design pass because no emulator or device was used:

- Real rotation state preservation for every dialog/sheet.
- Foldable hinge/posture handling: layouts react to window size only; hinge-aware `WindowLayoutInfo` is not wired.
- Predictive back animation is not customised.
- Physical keyboard focus order and shortcuts are not implemented; see recommendations in `DESIGN_SCREENS.md`.
- Very narrow split-screen windows (< 320 dp) may truncate some labels; text wraps/ellipsizes where possible, but manual check is needed.
- Hardware display cutouts, RTL mirroring, and TalkBack traversal need device verification.
