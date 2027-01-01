# Skink Browser — Design References and Decision Log

This document records the research basis for the Skink design system and screen architecture. It follows the rule that every major design decision should name the problem, the reference, what was observed, what was decided, and whether the pattern was adopted or rejected.

## 1. Evidence Levels and Honesty Statement

| Level | Meaning in this document |
|---|---|
| **Official guideline** | Android Developers / Material Design / MDN / vendor documentation pages linked below |
| **Product documentation / help** | Official help pages or store listings for Chrome, Firefox, 1DM, qBittorrent, Internet Download Manager |
| **Engine API verification** | Direct inspection of the GeckoView 162 and libtorrent4j 2.1.0-39 class signatures with `javap` in the local Gradle cache, plus project source |
| **Personal design recommendation** | Skink-specific decisions that are not a direct guideline or product pattern |

**What was actually inspected in this design pass**
- Official Android adaptive-apps guidance, adaptive layout and common-layout guidance, Material 3 foundations, and Android large-screen quality guidance (web documentation).
- Official Chrome, Firefox Android, 1DM, qBittorrent, Internet Download Manager, MDN WebExtensions, Chrome Extensions, Material Symbols and Google Fonts pages listed in the user's reference library, plus related help/doc pages found during research (manage tabs/tab groups/tab search, toolbar top/bottom placement, tablet tab strips, private browsing, extension permissions and popups, 1DM download/torrent/queue features).
- Engine capabilities: `javap` on the resolved GeckoView 162 and libtorrent4j jars, and existing Skink source (`TabManager`, `DownloadEngine`, `DownloadScheduler`, `TorrentEngine`, `ExtensionManager`, `BrowserStorage`) to confirm what the app can actually do.
- Generated Skink screenshots from Robolectric Compose tests (phone light/dark/200%, phone New Tab Page, tab switcher, tablet New Tab Page, tablet two-pane Downloads and Settings, tablet Extensions list/details) were viewed and used for visual checks.

**What was NOT inspected**
- No Chrome, Firefox, 1DM, qBittorrent, or Internet Download Manager APK/desktop binary or live interface was opened in an emulator or on a device during this pass. Patterns attributed to those products come from their official documentation/help pages and are labelled "product documentation", not "observed screenshot".
- No live device or emulator was used for Skink (per project constraint). The browser chrome and engine-driven surfaces (GeckoView page, popup rendering, extension install prompt at runtime, torrent metadata loading) are verified by compilation, unit tests, and source/API inspection, not by running the full app on a device.
- Community inspiration sites (Behance, Dribbble, Mobbin, Pageflows) were not used as evidence and are not treated as official Android guidance.

## 2. Source Register

| # | Source name | URL | Relevant screen/component | Observed pattern (from source) | Design decision | Adopt / reject / adapt |
|---|---|---|---|---|---|---|
| 1 | Android Developers — Adaptive apps | https://developer.android.com/develop/adaptive-apps | Whole app navigation and layouts | Use window size classes and breakpoints; adapt navigation to width; support foldables, tablets, multi-window | Width classes compact `<600`, medium `600–839`, expanded `>=840`; height `<480 / 480–899 / >=900`; menu on compact, rail on tablet, list-detail at expanded | Adopt |
| 2 | Android Developers — Adapt layout | https://developer.android.com/design/ui/mobile/guides/layout-and-content/adapt-layout | Responsive reflow | Content reflows by available width; avoid stretched phone UI | Single column/centered max 880 dp on phones; NTP two-column at expanded; list-detail panes for Downloads/Extensions; two-pane Settings from medium | Adopt |
| 3 | Android Developers — Common layouts | https://developer.android.com/design/ui/mobile/guides/layout-and-content/common-layouts | Downloads, Extensions, Settings | List-detail is the canonical large-screen pattern; supporting panes keep context | Downloads and Extensions use 360 dp list + flexible detail at `>=840 dp`; Settings uses nav list + detail at `>=600 dp` | Adopt |
| 4 | Material Design 3 | https://m3.material.io/ | Tokens, typography, colour roles, components | Dynamic colour, tonal surface roles, state layers, navigation rail, bottom sheets, filter chips, dialogs, accessibility touch targets | Compose Material 3 base with Skink tokens; surface container roles; 48 dp targets; dynamic colour optional; private palette override | Adopt foundations, reject default oversized styling/purple |
| 5 | Android Developers — Adaptive app quality guidelines | https://developer.android.com/docs/quality-guidelines/adaptive-app-quality | Tablet/foldable validation | Large screens should use space well, support input devices, avoid stretched layouts, preserve state on resize | Rail + tab strip + two-pane layouts; scrollable rail on short windows; state in TabManager; IME/insets handled | Adopt (validation items still need manual device checks) |
| 6 | Google Chrome product/help docs (Android) | https://www.google.com/chrome/ and https://support.google.com/chrome/ | Omnibox, tab switcher, tab groups, tab search, overflow menu, downloads, bookmarks | Single omnibox for URL and search; tab count button; grid tab switcher; tab groups; search tabs; close-all confirmation; menu groups page actions and library | Address/search omnibox with security indicator; tab switcher with grid/list, search, groups, multi-select, close-all confirm; browser menu grouped into quick actions/page/library/settings | Adopt patterns; reject Chrome's visual branding and its hidden advanced download UI (Skink makes downloads first-class) |
| 7 | Mozilla Firefox for Android and Firefox Android Help | https://www.mozilla.org/firefox/browsers/mobile/android/ and https://support.mozilla.org/en-US/products/mobile/firefox-android | Toolbar placement, tabs, private browsing, extensions, menus | Configurable top/bottom toolbar; tab management; private browsing distinct; extension management with permissions and private-tab allowance; toolbar/menu customization | `bottomToolbar` setting on phones, top toolbar on tablets; private purple theme + lock + screenshot blocking; extension manager with enable/private toggles and exact permissions; menu and toolbar shortcut configuration | Adapt; reject copying Firefox's exact iconography or add-on store UI |
| 8 | 1DM | https://www.apps2sd.info/ (and Google Play listing for 1DM) | Download dashboard, queues, segmented downloads, torrents, scheduling | Dashboard with active/queued/completed, speed and storage summary; pause/resume; queues and scheduled downloads; torrent support; clipboard detection; browser download interception | Dashboard with filter chips, summary speed/count stats, search/sort/file-type filter, multi-select; Add download with schedule and advanced options; queue manager with concurrency; torrent category; clipboard URL detection in address editor | Adopt functional patterns; reject claim that segmented downloads always speed up (show honest server/segment note) and reject ad-heavy/dense dashboard styling |
| 9 | Internet Download Manager (qtIDM reference) | https://www.internetdownloadmanager.com/ | Download list organisation, progress presentation, queue/task controls | Categorised download list, progress with speed/ETA, queue ordering, details | File-type categories and sections; status badge + linear progress + speed/ETA; queue priority and per-domain rules; details screen with transfer/file/segments/options | Adopt information architecture; reject desktop-window layout on Android |
| 10 | qBittorrent | https://www.qbittorrent.org/ | Torrent information architecture, peers/trackers, file selection | Separate torrent view; detailed peers/seeds/ratio; tracker list; selective file download; piece progress | Dedicated Torrents filter/section and `TorrentDetailsPane` with swarm, pieces, trackers, files; file selection before starting; magnet/.torrent add flow; remove with keep/delete choice | Adopt data model; reject desktop table density and desktop menu bars; use libtorrent4j fields only |
| 11 | MDN WebExtensions documentation | https://developer.mozilla.org/en-US/docs/Mozilla/Add-ons/WebExtensions | Extension manager, install prompt, permissions, popups/options | Manifest permissions (`permissions`, `host_permissions` in MV3, `optional_permissions`), browser/action popups, options UI, MV2 background pages vs MV3 service workers | Installation dialog lists required permissions, host origins, optional permissions and data collection; details show raw + human-readable permissions, optional granted labels, options button, popup host; do not show manifest version because GeckoView metadata does not expose it | Adopt permission literacy; reject manifest-version/site-access controls not enforceable in GeckoView |
| 12 | MDN WebExtensions browser compatibility | https://developer.mozilla.org/en-US/docs/Mozilla/Add-ons/WebExtensions/Browser_compatibility | Extension API differences | MV2/MV3 differences across browsers; some APIs browser-specific | Write copy saying GeckoView supports MV2 background pages and MV3 service workers; avoid promising Chrome-only APIs; show only manifest data available from GeckoView | Adopt with caution |
| 13 | Chrome Extensions documentation | https://developer.chrome.com/docs/extensions/ | Permissions, host permissions, installation flows, popups/options | Host permission warnings, optional permissions, popup/action, site access | Understandable permission summaries with sensitive warnings; exact host rule list; optional permission "Not granted"; popup hosted unchanged | Adopt concepts; do not claim Chrome-only controls exist in Skink |
| 14 | Material Symbols | https://fonts.google.com/icons and https://developers.google.com/fonts/docs/material_symbols | All icons | Rounded icon family; consistent optical sizes and weights; accessibility labels | `material-icons-extended` Rounded icons at 16/20/24/32–40 dp; decorative icons null description; interactive icons labelled; no emoji or text glyphs as primary icons | Adopt |
| 15 | Google Fonts | https://fonts.google.com/ | Typography | Readable, restrained interface typefaces | Use platform sans-serif (Roboto) with compact 20/16/14/12/11 sp type scale; no bundled font | Adopt platform default; no extra font asset |
| 16 | GeckoView 162 API (verified locally with `javap`) | Local Gradle cache / https://mozilla.github.io/geckoview/ | Browser chrome, context menu, extensions | `ContentDelegate.onContextMenu` + `ContextElement` fields; `WebExtension.MetaData` fields; action/popup/options delegates | Page context sheet from real `onContextMenu`; extension metadata only from exposed fields; popup via `GeckoSession.open` AndroidView; no unimplemented controls | Verified implementation basis |
| 17 | libtorrent4j 2.1.0-39 API (verified locally with `javap`) | Local Gradle cache / https://github.com/aldenml/libtorrent4j | Torrent list/details | `numPeers`, `numSeeds`, `numIncomplete`, `numPieces`, `verifiedPieces().count()`, `currentTracker`, `trackers()` with tier/verified | Torrent rows/details show these real fields; leeches labelled from `numIncomplete`; no fake peer/tracker data; metadata loading state before values exist | Verified implementation basis |

## 3. Research Findings and Design Decisions by Problem

### 3.1 Problem: Navigation differs between phones and tablets without duplicating UI logic
- **Reference:** Android adaptive apps & common layouts; Material 3 navigation rail.
- **Comparison:** Bottom navigation bars with six destinations exceed Material's 3–5 item recommendation and would compete with browser controls on phones. Chrome/Firefox phones keep browser chrome primary and reach secondary modules via menus. Tablets have room for a persistent rail and desktop-style tab strip.
- **Decision:** Compact windows use the browser menu and full-screen modules; medium/expanded use a 6-item navigation rail (`SkinkAppRail`). All modules share the same content composables, with `showBack` and pane layout changing by window width.
- **Result:** Cross-module rhythm stays consistent; phone chrome stays minimal; tablets feel like a desktop-class browser.
- **Rejected:** permanent bottom navigation on phones; stretching a phone list into a tablet-width row; drawer-only navigation on tablets.

### 3.2 Problem: Omnibox search/URL ambiguity and reachability
- **Reference:** Chrome omnibox; Firefox toolbar top/bottom setting; MDN/engine search suggestion APIs.
- **Decision:** A 44 dp pill omnibox with host-emphasised domain text and security icon opens a full-pane editor with clipboard detection, engine chips, history/bookmark matches and live suggestions. Toolbar sits at the bottom by default on phones (one-handed reach) and top on tablets under the tab strip. Toolbar shortcuts are configurable.
- **Honest limit:** Forward is only shown on medium/expanded because compact width cannot fit it without shrinking the omnibox below readability; QR scanning is not implemented; voice input uses the system recognizer and reports unavailable when no activity exists.
- **Rejected:** a dashboard-style home screen inside the browser; oversized NTP headings; putting the search engine selector in browser settings only (it is available in the address editor as well).

### 3.3 Problem: Tab management stays usable with many tabs
- **Reference:** Chrome Android tab switcher/groups/tab search; Firefox Android tabs and private browsing; Android tab strip guidance.
- **Decision:**
  - Phone: full-screen grid/list switcher with search, Normal/Private mode chips, group filter chips, active outline, pinned ordering, per-tab action sheet, multi-select, close-all confirmation, recently closed restore.
  - Tablet: horizontal tab strip with monogram, title, close control, active underline; overflow opens the same switcher overlay for search/groups/bulk actions.
  - Tab previews are lightweight monogram cards with title/host instead of bitmap captures, avoiding memory cost and engine capture complexity.
  - Private tabs are isolated in the switcher and strip, never persisted, and protected by optional biometric lock.
- **Rejected:** animated 3D card stacks; heavy WebView screenshot previews; per-tab long-press toasts without actions.

### 3.4 Problem: Download manager must compete with 1DM/qBittorrent without clutter
- **Reference:** 1DM dashboard/queue/torrent/scheduling; IDM/qtIDM list organisation; qBittorrent torrent detail model; Material 3 chips/progress.
- **Decision:**
  - Dashboard: search, horizontal status chips, compact 4-metric summary, sort/filter menu, file-type categories, multi-select, section headers Files/Torrents.
  - Rows: type tile, title, icon+text status badge, bytes/percent/speed/ETA, 4 dp progress, quick action + overflow; failed rows show plain-language error and Refresh link.
  - Details: transfer, file, segments, options, errors; per-task options dialog; torrent details structured differently with swarm/pieces/trackers/files.
  - Queue manager: named queues, enable switches, concurrency steppers, metered policy, alternate speed limit.
  - Scheduling/auth/checksum/etc. live in Add download advanced options and Edit options rather than cluttering the list.
- **Honesty decisions:** copy explicitly states that segmented downloads depend on server ranged-request support and do not always increase speed. Storage directory is displayed read-only because no directory picker exists. Network/battery/notification/retry settings are exposed only where the engine actually supports them; no fake toggles were added.
- **Rejected:** data-dense desktop table; graph animations; a generic HTTP-style row for torrents; floating action button over the list (toolbar "+" and overflow are enough).

### 3.5 Problem: BitTorrent information is understandable
- **Reference:** qBittorrent peers/seeds/trackers; libtorrent4j fields.
- **Decision:** Separate torrent visual language; explicit peers, seeds, leeches (from `numIncomplete`), ratio, up/down speed, pieces verified/total, sequential mode label, current tracker marker, tracker tiers/verified flags from libtorrent4j. Magnet metadata loading is labelled "Resolving magnet…" or "Waiting for metadata". File selection precedes multi-file torrent start. Remove asks Keep files / Delete files. Private-tab torrent confirmation warns that peers can see the IP address.
- **Rejected:** inventing availability percentages or peer country flags; showing manifest/file details libtorrent4j does not supply; auto-starting torrents without confirmation when policy asks.

### 3.6 Problem: Extension management feels like a desktop browser manager but GeckoView limits controls
- **Reference:** Firefox/Chrome extension manager and install/permission flows; MDN WebExtensions; GeckoView metadata inspection.
- **Decision:**
  - Manager list with search, issue banner, enable switches, private-browsing indication, permission summary; details with controls, human-readable + raw permissions, host rules, optional permissions, compatibility note and errors.
  - Install dialog shows name/developer/version/description, trust warning, exact required permissions, host rules, optional permissions, data collection when provided.
  - Popup hosts the extension's GeckoView session bounded to 200–560 dp high and 400 dp wide, with a simple title bar and close button; Skink does not restyle extension content.
- **Rejected:** manifest-version badges, service-worker/background status toggle, per-site access switches, developer mode toggles, and "inspect" buttons — GeckoView 162 does not expose these controls. The UI and docs state this explicitly instead of creating non-functional settings.
- **Weakness improved vs some desktop managers:** permissions are described in plain language beside the raw token, and optional permissions are not visually conflated with required ones.

### 3.7 Problem: Settings become a long unrelated list
- **Reference:** Material 3 settings patterns; Android common layouts; the user's suggested categories.
- **Decision:** Eight categories (General, Search engines, Appearance, Privacy and security, Downloads, Extensions, Advanced, About and diagnostics) with a searchable overview on phones and two-pane navigation on tablets. Long technical explanations are short helper text under the relevant control. Actions that open another module (Manage extensions, Open downloads and queues, Passwords and data tools) are explicit navigation rows/buttons.
- **Grouping decision:** Search engines is its own category so the required "Search engine settings" screen is directly addressable and default engine management is not buried among unrelated toggles. Start shortcuts live in General because they configure the New Tab Page.
- **Rejected:** a single long scroll; putting privacy, downloads, and DNS controls into one list; hiding destructive clear-data without confirmation.

### 3.8 Problem: Dark theme and private mode must not be simple colour inversions
- **Reference:** Material 3 colour roles; Firefox private browsing distinct identity.
- **Decision:** Hand-tuned dark neutral roles and surface containers; private mode uses a dedicated dark purple scheme with fixed semantic colours; both themes use the same elevation/dividers and status colours so hierarchy remains clear. Dynamic colour is opt-in and never overrides private/semantic palettes. Dark screenshots (`downloads_dark.png`, `settings_dark.png`) were generated and viewed.
- **Rejected:** pure black/white inversion; using accent colour for every status; making private mode merely a badge on the normal theme.

### 3.9 Problem: Accessibility at large font scales and for screen readers
- **Reference:** Material 3 accessibility; Android touch target and font scaling guidance.
- **Decision:** sp typography with wrapping titles, 48 dp touch targets, icon+text status, semantic headings/content descriptions, selectable states, reduced-motion helper, scrollable dialogs and sheets. 200% font-scale screenshots were generated (`downloads_200pct.png`, `settings_200pct.png`) and inspected: content remains readable and scrolls instead of clipping, though some helper text extends below the fold as expected.
- **Not verified:** TalkBack traversal, hardware keyboard focus, RTL, contrast measurements, and device cutout behaviour need manual testing.

### 3.10 Problem: Visual identity avoiding generic Material/Flutter look
- **Reference:** Material 3 foundations; Material Symbols; Google Fonts; comparison of browser/download-manager docs.
- **Decision:**
  - Neutral green-grey surfaces + one teal accent + purple private theme.
  - Compact 56 dp bars, 16 dp gutters, small 8–12 dp radii, pill only for search/chips/progress, 1 dp dividers, no card shadows, no gradients.
  - Monogram/icon tiles rather than colourful brand badges; restrained use of colour for status only.
  - Typography 11–20 sp, no oversized headers; icons 16–24 dp in dense UI.
- **Rejected:** purple Material default, rainbow gradients, heavy rounded cards, floating action buttons, decorative illustrations, nested bottom sheets, dashboard-style widgets inside browser content.

## 4. Usability Problems Identified in Reference Categories and How Skink Improves Them

| Common problem | Observed in reference category | Skink improvement |
|---|---|---|
| Browser settings feel like a long undifferentiated list | Common mobile browser settings | Eight categories, two-pane on tablets, helper text, direct links |
| Download progress lacks text for accessibility | Dense download managers often rely on bars/colour | Every status badge has icon + text; bytes, percent, speed, ETA always shown alongside progress |
| Segmented downloading oversold | Consumer download managers imply more connections = faster | Settings/details copy explains server range support and that more connections do not always speed things up |
| Torrent UI looks like HTTP downloads | Generic download apps | Distinct torrent tile/rows/details with peers, seeds, leeches, pieces, trackers, files, ratio |
| Extension permissions are vague walls of text | Browser install prompts | Human-readable plain language + raw permission token, sensitive warning icons, separate host/optional/data sections |
| Phone interfaces simply stretched on tablets | Many Android apps | Rail, tab strip, two-pane list-detail, two-pane settings, two-column NTP only at expanded width |
| Important actions hidden deep in menus | Some browser menus | Quick action tiles in browser menu, configurable toolbar shortcut, contextual row overflow actions, multi-select bulk actions |
| Too many nested sheets/dialogs | Modern mobile apps | One modal bottom sheet at a time; downloads use bounded dialogs; no nested bottom sheets; confirmation only for destructive actions |

## 5. Design Decision Summary (Adopted vs Rejected)

**Adopted**
- Android window size class breakpoints and adaptive navigation.
- List-detail for Downloads/Extensions at expanded width; two-pane Settings from medium width.
- Browser menu + configurable toolbar shortcut on phones; rail + tab strip on tablets.
- Omnibox with clipboard, engine chips, history/bookmark matches, live suggestions.
- Tab switcher with grid/list, search, groups, pinning, duplication, bulk actions, close-all confirmation, recently closed.
- Download dashboard with filters, summary, search/sort, categories, multi-select; separate details/options/queue/torrent surfaces.
- Torrent-specific visual language backed only by libtorrent4j fields.
- Extension manager/details/install/popup/error surfaces backed only by GeckoView metadata.
- Material 3 component semantics with Skink's restrained tokens, neutral palette, dynamic colour option, dark/private themes.
- 48 dp targets, font scaling, icon+text status, heading/selection semantics.

**Rejected or limited**
- Permanent bottom navigation with six destinations on phones.
- Stretching phone layouts; desktop table density; floating action buttons.
- Invented manifest-version/site-access/background-status extension controls.
- Fake cookie/permission-manager/notification/directory-picker/download-speed guarantees.
- QR scanning, news feed, passkeys, hardware shortcuts (documented as not implemented/future).
- Using Behance/Dribbble/Mobbin/Pageflows as evidence of official Android guidance.

## 6. Open Validation Items

- Run the app on a real Android phone and tablet (portrait/landscape, foldable/split-screen if available) to confirm rail/tab strip transitions, IME behaviour, cutouts and back navigation.
- Verify extension install prompt and popup rendering with real MV2/MV3 extensions in the live browser; confirm no layout assumptions break with extension-authored light/dark themes.
- Verify torrent details against a live swarm (peers/seeds/leeches/trackers/pieces update).
- Run TalkBack, switch access, RTL, hardware keyboard focus and contrast checks.
- Re-run this review if GeckoView/libtorrent4j exposes additional extension or torrent data in a future dependency upgrade.
