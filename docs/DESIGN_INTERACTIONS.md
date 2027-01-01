# Skink Browser — Interaction, Gesture, and Detail Specifications

**Status date:** 2027-01-01  
**Scope:** implementation reference for browser gestures, context menus, multi-tab management, download properties, torrent details, download-list actions, and accessibility.  
**Tokens:** all spacing, shape, motion, colour, and touch targets use `SkinkSpacing`, `SkinkShapes`, `SkinkSizes`, `SkinkMotion`, `SkinkGroupColors`, and semantic theme tokens from `ui/theme/SkinkTokens.kt`. Raw pixel values in this document describe thresholds in dp or gesture displacement in raw local pixels; UI rendering uses the existing token scale.

---

## 1. Gesture system

Every essential gesture has a visible, focusable, non-gesture alternative in a toolbar, overflow menu, context menu, or details action row. Gestures never own a destructive action without confirmation or undo.

| Gesture | Where | Direction / travel | Activation threshold | Result | Visual feedback | Cancellation / errors | Accessibility and non-gesture alternative |
|---|---|---|---|---|---|---|---|
| Browser back / forward edge navigation | Browser content edges | Swipe inward from left/right edge where the system and GeckoView expose it; Android system back gesture remains authoritative | Delegated to GeckoView/system gesture handling; no custom competing edge detector | Back / forward navigation where supported | Native/content navigation transition | Cancel when gesture ends below system threshold or when page claims the pointer | Toolbar back/forward buttons; overflow history actions |
| Toolbar tab switch | Browser toolbar / tablet tab strip (empty or gesture region) | Horizontal swipe across toolbar/tab strip | Accumulated horizontal drag of **64 px**; one switch per gesture; reset state on new gesture | Next/previous tab among tabs of the current public/private mode | Toast naming the selected tab; active tab strip marker moves immediately | Drag below threshold cancels with no switch; gesture lock prevents repeated switches until pointer up | Tabs button opens tab switcher; **Next tab** / **Previous tab** in overflow menu; tab strip items are clickable |
| Pull down page to reveal browser controls | Browser content | Pull downward near top of page | GeckoView owns page touch; Skink does not steal vertical page scroll. Controls reveal via tapping the page/chrome toggle or system/Gecko chrome visibility where supported | Reveal/hide browser chrome | Chrome slides/fades using `SkinkMotion.quick` | Page scroll owns cancellation; no custom pull detector | Toolbar/chrome toggle button and back/overflow controls remain reachable |
| Long-press link / image / media / page element | Browser content | Press and hold | GeckoView long-press timeout | Opens Skink context menu for the hit target (or native selection handles for text) | Context menu/dialog opens with standard Compose motion | Releasing early cancels; unsupported actions show a toast/disabled state | Context menu is also reachable from keyboard/mouse right click where Gecko delivers it; page info/overflow actions remain available |
| Text selection and native handles | Browser content | Long-press/drag handles | GeckoView native selection | Copy / share / select all via GeckoView selection and Skink menu integration | Native selection highlight and handles | Touching outside clears selection | Keyboard selection and copy shortcuts; reader/article flows keep GeckoView semantics |
| Pinch-to-zoom / double-tap zoom | Browser content | Pinch or double tap | GeckoView native viewport gesture thresholds | Viewport zoom / reset | Native page zoom | Gesture cancellation handled by GeckoView; Skink custom touch handlers do not intercept content | Page zoom controls in overflow menu where available; accessibility font scaling affects Skink chrome only |
| Tab card reorder | Tab switcher grid card | Horizontal drag on card drag handle | **64 px** accumulated horizontal drag; one position step per threshold; drag handle consumes the gesture | Move tab one position earlier/later in reading order within the same public/private mode | Card order updates immediately; handle uses `Icons.Rounded.DragHandle` with content description | Drag under threshold or cancel resets accumulator; no move at list boundaries | Tab action menu has explicit move-earlier/move-later behavior via reorder controls in tab switcher (drag handle is not the only path; tab action dialog exposes grouping, pinning, duplicate, close); keyboard/screen-reader can use tab list actions |
| Tab list reorder | Tab switcher list row | Vertical drag on row drag handle | **56 px** accumulated vertical drag; one row per threshold | Move tab one position earlier/later within the same public/private mode | Row order updates immediately; drag handle semantics | Cancel/below threshold resets; boundary move is a no-op | Same tab action dialog alternatives |
| Download entry swipe action | Downloads / Torrents list row (non-selection mode) | Swipe left on row | Row follows finger up to **140 px**; release at or beyond **96 px** triggers the action; releasing earlier springs back to 0 | Active: **Pause**. Paused/failed: **Resume**. Completed download: **Share**. Torrent: **Pause** or **Resume** | Trailing action background shows icon and label once the row has moved more than 4 px; row translates with finger | Below threshold cancels; action failure is reported by the existing callback/toast/error path; selection mode disables swipe so bulk selection is not accidental | Context menu on each entry and visible row/detail buttons provide every action; bulk selection toolbar has Pause/Resume/Retry/Delete |

### Gesture conflict rules
- Skink does not add custom edge-swipe detectors over GeckoView content; Android system navigation and GeckoView page gestures keep priority.
- Toolbar swipe only applies to the Skink chrome/tab strip, not the webpage surface.
- Horizontal row/drag handlers use Compose pointer input with touch-slop detection (`detectHorizontalDragGestures` / `detectDragGestures`) and consume only after activation.
- The toolbar threshold is **64 px** accumulated, triggers once, and resets on gesture end/cancel.
- Download row swipe consumes only leftward drag and is disabled in multi-selection mode.
- Tab reorder drag handles are explicit controls; dragging elsewhere on a tab card still scrolls/selects normally.
- No action requires a gesture: pause/resume/share/close/reorder/group/pin are present in menus or buttons.

---

## 2. Context menus

Page context menus are delivered by `browser/BrowserSurfaces.kt` and `ui/BrowserScreen.kt`; library, tab, download, and torrent menus are in their screen files. Phone uses compact modal menus/dialogs; tablet uses the same actions anchored near the invoked row/card or in detail panes.

| Target | Implemented actions | Notes / limitations |
|---|---|---|
| Link | Open, open in new tab, open in private tab, copy link, share link, download link, **Link information** (scheme/host/path/query display + copy), report unsupported action | Link information dialog shows the inspected URI and target type; it does not fabricate page metadata |
| Image | Open image, open in new tab, open in private tab, save image, copy image link, share image link, **Inspect media link**, share/download via engine where supported, report unsupported action | Image saving/download flows use the same download-folder gate as other downloads |
| Audio / video media | Open, open in new tab/private tab, download media, copy/share media link, inspect media link, report unsupported | Blob/media downloads follow the SAF download-folder gate in `MainActivity`/`BrowserScreen` |
| Selected text | Copy, share, select all, web search where Gecko provides the selection action | Native GeckoView selection handles are preserved; Skink does not intercept text selection |
| Generic / empty page area | Reload, page information, share page, add bookmark, desktop site, find in page, reader/print where available, report unsupported action when no link/media target exists | Empty-area report action reports the page URI without claiming an element-specific failure |
| Tab | Select, pin/unpin, duplicate, assign/change group (name + colour), close, **Close other tabs**, multi-select bulk actions (close/group/pin) | Bulk destructive closes are recoverable via Recently closed; selection toolbar requires explicit action |
| Download entry | Open, share, pause/resume, retry, rename, copy link, copy file path/URI, view details, delete, multi-select bulk pause/resume/retry/delete | Completed entries expose rename and SAF-aware delete; unavailable actions are hidden/disabled rather than fabricated |
| Torrent entry | Open details, pause/resume, copy magnet/info hash, reannounce, speed limits, force recheck, file priorities, remove keeping files, remove deleting files | Each action maps to a `TorrentEngine` operation; unsupported engine capability is not shown as working |
| Bookmark | Open, open in new tab/private tab, edit, copy URL, share, delete | From `LibraryScreens.kt` |
| History | Open, open in new tab/private tab, copy URL, share, remove entry, clear history with confirmation | From `LibraryScreens.kt` |

Context menu behaviour: menus close on outside tap/back; destructive actions (delete download/torrent files, clear history, close tabs) use confirmation and/or undo affordance (Recently closed tabs); errors surface through existing toast/banner paths and leave state unchanged.

---

## 3. Multi-tab interface

### Phone
- **Grid:** responsive 2–4 columns based on width class; each card shows monogram/favicon placeholder, title, host, active marker, pinned/private indicators, group name with **colour dot**, horizontal drag handle, close control.
- **List:** compact rows with monogram, title, host/group/private detail, active indicator, pin badge, vertical drag handle, close control.
- **Search/filter:** search by title/URL, filter by tab group, group chips with colour dots.
- **Selection:** long-press enters multi-selection; select all, close selected, assign group to selected.
- **Recent previews:** tab cards show the most recent captured GeckoView bitmap for active tabs; capture runs only while the tab switcher is visible, releases the acquired display on success/failure, and previews are removed when tabs close. Tabs that have never been active still show their monogram.
- **Overflow:** tab count in tab switcher header; unloaded/recently restored tabs are recreated lazily; memory-saving behaviour is the existing unload/restore policy.

### Tablet
- Persistent tab strip remains available in the browser shell; tab switcher uses multi-column grid (up to 4 columns in expanded width) or list; two-pane browser detail views keep tab controls visible.
- Same actions (drag handles, group colour, pin, duplicate, close others, selection) are available in both layouts.

### Tab lifecycle and destructive bulk actions
```
New tab ──select──> Active tab ──close──> Recently closed (max history) ──reopen──> Active/new tab
Active tab ──swipe toolbar / click tab──> Another tab (same public/private mode)
Multi-select ──close selected / close others──> Recently closed; selection cleared
Group dialog ──name + colour (BLUE/GREEN/ORANGE/PURPLE/RED/TEAL)──> SavedTab.groupColor persisted
Drag handle ──threshold reached──> reorder within same private/public mode, persisted session
```
- Pin/unpin places pinned tabs first; reordering preserves stored order within pinned and unpinned groups.
- Private tabs stay separated in tab switcher and never enter normal session persistence.
- Close-all / close-others are explicit menu actions; closed tabs are restorable from Recently closed. No silent irreversible bulk close.

---

## 4. Download properties

`DownloadDetailsPane` shows only fields present in `DownloadRecord`/runtime state. Missing values render as **Not available / Not provided / Unknown**, never `0` or an invented value.

| Property | Source | Display / availability rule |
|---|---|---|
| File name, extension | `DownloadRecord.fileName`, `FileNaming` | Always shown when record exists |
| File type / MIME | `mimeType`, extension fallback | “Not provided” when server gave no MIME |
| File size / downloaded bytes | `totalBytes`, `downloadedBytes` | Unknown size is “Unknown”, not zero |
| URL / source domain | `url` parsed host | Always shown; copy link action |
| Destination folder | `targetPath` / SAF display name | SAF content URI or path shown with copy path/URI |
| Status | `DownloadStatus` | Active/queued/paused/completed/failed/cancelled |
| Progress / percentage | bytes ratio | Indeterminate when total is unknown; never shows fake percentage |
| Current speed / average speed | engine speed + `startedAtMs` elapsed calculation | Unknown/zero when not active; average shown only with valid elapsed time |
| Estimated remaining time | remaining bytes / current speed | “Unknown” when speed/size unavailable |
| Start / completion / last update | `startedAtMs`, `completedAtMs`, `updatedAtMs` | Format timestamps; “Not completed” when absent |
| HTTP status | `httpStatusCode` | Hidden/not provided when unavailable |
| Server file name | `serverFileName` parsed from Content-Disposition | “Not provided” if none |
| Content length | `totalBytes` from headers | “Unknown” if absent |
| ETag / Last-Modified | captured request/response metadata where available | “Not provided” if absent; not fabricated |
| Segments/connections | engine segment state where available | “Not available” for flows without segments (e.g. SAF/stream import) |
| Retry count / error | `retryCount`, `errorMessage` | Shown when non-zero/present; error details section |
| Checksum | `expectedChecksum` / `actualChecksum`, verification state | “Not provided” when none; verified/mismatch state when computed |

Actions in details/context menus: open, share, rename, move (where destination flow supports it), copy link, copy file path/URI, retry, pause, resume, cancel, delete. Completed SAF files open/share through `DownloadFileActions`; rename/delete use the SAF tree permission path.

State transition:
```
QUEUED ──start──> ACTIVE ──pause──> PAUSED ──resume──> ACTIVE
ACTIVE ──complete──> COMPLETED ──delete──> removed
ACTIVE/PAUSED ──fail──> FAILED ──retry──> QUEUED/ACTIVE
ACTIVE/QUEUED/PAUSED ──cancel──> CANCELLED (optional part/cleanup)
```

---

## 5. BitTorrent properties

Details are read from `TorrentItemState`/`TorrentEngine` (libtorrent4j status, file, peer, tracker and piece-availability data). Anything the engine/session does not expose is shown as unavailable or omitted.

| Section | Displayed data and source | Unavailable handling |
|---|---|---|
| General | Name, info hash, total/downloaded/uploaded size, ratios, down/up speed, progress, state, save location, added/completed times, limits, DHT/PeX/LSD/UPnP/NAT-PMP/uTP/encryption/connection counts where available from session/status | Fields not supplied by current libtorrent session status read as “Not available” |
| Pieces | Piece count, piece size, completed/missing pieces, piece availability, checking/hash-check state/progress from status | Missing fields show unavailable, not zero-filled claims |
| Files | Name, size, per-file progress, priority (`TorrentFilePriority`: DO_NOT_DOWNLOAD/LOW/NORMAL/HIGH/MAX), folder hierarchy, per-file menu to change priority, selective download by excluding files | File paths/progress only from engine file storage/progress; no invented hierarchy |
| Trackers | Tracker URLs, status/message, last announce, next announce, seed/leech counts where provided by tracker entries | Unsupported per-tracker counts show “Not reported”; error text shown when present |
| Peers | Connected count, optional address list (hidden by default behind privacy toggle), client, per-peer rates/totals, connection status from `TorrentPeer` when engine supplies it | Peer address display is opt-in; unavailable fields omitted/“Not available” |
| Actions | Pause/resume, force recheck, reannounce, download/upload speed limits, torrent priority where supported, file priorities, remove keeping files, remove and delete files, copy magnet/info hash | Every visible control is wired to `TorrentEngine`; controls for unsupported engine operations are not shown |

Privacy: peer addresses are **off by default** and require an explicit “Show peer addresses” toggle in the Peers section.

Add-torrent workflow: magnet/file input → destination selection → metadata retrieval / file selection with priorities → start. Files can be deselected before start; `setFilePriority` persists through the engine. Sequential/streaming-oriented downloads and post-download move are exposed only where backed by current engine policy; otherwise they remain documented limitations rather than fake toggles.

Identifier: **Skink uses a functional reference model**, not LibreTorrent visual styling.

---

## 6. Download list interactions

- **Search:** filters download and torrent entries by file name, URL/host, and error text.
- **Filter:** status filters (All, Active, Queued, Paused, Completed, Failed, Torrents) and file-type filters (documents, images, video, audio, archives, apps, other) derived from MIME/extension; torrents have their own tab/section.
- **Sort:** name, size, date, progress, speed (ascending/descending), stable within equal values.
- **Swipe:** left swipe pause/resume/share as specified above, with label feedback and 96 px commit threshold.
- **Multi-select:** long-press enters selection; toolbar shows count and bulk Pause, Resume, Retry, Delete; delete confirmation protects destructive bulk action. Selection disables per-row swipe.
- **Entry density:** each row shows name/status/progress bar/bytes or torrent state/speeds/ratios without opening details.
- **Detail navigation:** tapping an entry opens details; phone uses full-screen/pane detail, tablet uses split-pane list + details.

---

## 7. Accessibility, motion, and error handling

- **Touch targets:** icon buttons use `SkinkSizes.touchTargetMin`/`SkinkTouchIconButton`; menu rows use minimum touch height.
- **Semantics:** close, selection, pin, drag handles, active state and progress expose content descriptions/labels; selection controls announce selected state.
- **Keyboard/mouse:** menus and dialogs use standard Compose focus traversal; rows/buttons activate via Enter/Space; drag handles are supplemental to menu actions.
- **Reduced motion:** decorative/reveal animations use `SkinkMotion` durations and respect system animation scale; no essential status depends on animation. Gesture actions remain usable with animations disabled.
- **Screen readers:** every gesture action has a visible button/menu equivalent listed above; dynamic feedback (tab switch toast, error banner, selection count) is text-based.
- **Destructive protection:** delete files/torrents/history and bulk close use confirmation or recently-closed recovery; open/retry/pause are non-destructive.
- **Errors:** failed open/share/download/torrent actions leave records intact and surface an error message; revoked SAF permission shows a banner with Change folder action.
- **Gesture cancellation:** all custom pointer detectors reset accumulated displacement on cancel/end and do not fire an action below threshold.

---

## 8. LibreTorrent reference adaptation

Reference studied at the product/interaction level from LibreTorrent's Android torrent manager (dashboard with status filters/search/bulk actions; add torrent with destination and selective files; details tabs for general/files/trackers/peers/pieces; per-file priorities; speed limits; force recheck/reannounce; network/storage/scheduling settings). Skink adapts those patterns into its own Material 3 design system and `SkinkThemeTokens`, grouping basic controls in rows/details and advanced controls in detail sections/dialogs. Skink does not copy LibreTorrent's visual design, and does not expose controls that `TorrentEngine`/libtorrent4j cannot perform.

---

## 9. Verification status

**Verified by build/tests in this pass:** Kotlin compile, unit/Robolectric tests covering SAF permissions/policies/content URIs, filename parsing, storage round-trip including tab group colour, tab reorder helper, and existing download/torrent/session tests; `lintDebug` result reported in `docs/STATUS.md`.

**Device verification attempted (2027-01-01):** `adb devices` returned no attached device or emulator, so 0 device-only checks were run. All items below remain unverified.

**Not device-verified:** live GeckoView gestures/context-menu callbacks, native selection handles, pinch/double-tap zoom, live SAF picker/provider flows, native libtorrent peer/tracker/piece values, TalkBack, keyboard navigation, phone/tablet screenshots after these interaction edits, reduced-motion animations on device.
