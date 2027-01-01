# Skink Browser — Design System

This document specifies the visual language, tokens, reusable components, and accessibility rules used by the Skink Browser Compose UI. It is written against the code in `app/src/main/java/org/skink/browser/ui/` and does not describe capabilities the engine does not implement.

**Source of truth**
- Tokens and theme: `ui/theme/SkinkTokens.kt`
- Shared components: `ui/components/SkinkComponents.kt`
- Formatters: `ui/components/SkinkFormat.kt`
- Adaptive classes: `ui/adaptive/SkinkAdaptive.kt`

## 1. Design Principles

1. **Content first.** Web content, download tasks, and extension information get the space. Chrome is quiet: neutral surfaces, one accent colour, thin dividers, and no decorative gradients.
2. **One coherent system.** The browser, downloads, bookmarks, history, extensions, and settings use the same typography, spacing, shapes, status colours, and row rhythm.
3. **Restrained Material 3.** Material 3 supplies semantics, state layers, and accessibility behaviour. Skink uses its own compact type scale, small radii, flat surfaces, and a single teal-green accent instead of default purple Material styling.
4. **Status never relies on colour alone.** Every download status, security state, warning, and permission risk uses an icon, a readable label, and colour.
5. **Adaptive by window width.** Layouts change with window width and height classes; they are not stretched phone screens.
6. **Honest controls.** Settings, extension permissions, and torrent fields show only data exposed by GeckoView, libtorrent4j, and Skink's own engines.
7. **Reachable and readable.** Interactive targets are at least 48 dp, text follows system font scaling, and landscape/split-screen layouts keep primary controls visible.

## 2. Colour System

### 2.1 Brand and neutral palette

The fixed fallback palette is a calm neutral green-grey with one teal-green accent.

| Role | Light | Dark |
|---|---|---|
| Primary / onPrimary | `#0F6B54` / `#FFFFFF` | `#6CD6B7` / `#00382B` |
| Primary container / onPrimaryContainer | `#D2EFE5` / `#062E24` | `#005140` / `#D2EFE5` |
| Secondary / onSecondary | `#4B635B` / `#FFFFFF` | `#B3CCC2` / `#1E352D` |
| Secondary container / onSecondaryContainer | `#CEE8DE` / `#082019` | `#344B43` / `#CEE8DE` |
| Background / onBackground | `#F9FAF9` / `#191C1B` | `#121413` / `#E1E3E1` |
| Surface / onSurface | `#F9FAF9` / `#191C1B` | `#121413` / `#E1E3E1` |
| Surface variant / onSurfaceVariant | `#ECEFEE` / `#434947` | `#202422` / `#C1C7C4` |
| Surface container lowest → highest | `#FFFFFF`, `#F3F5F4`, `#EDF0EF`, `#E7EAE9`, `#E1E4E3` | `#0C0F0E`, `#1A1D1C`, `#1E2220`, `#282C2A`, `#333735` |
| Outline / outline variant | `#737976` / `#C3C9C6` | `#8B928F` / `#3F4543` |
| Error / onError | `#BA1A1A` / `#FFFFFF` | `#FFB4AB` / `#690005` |

Surface roles are used consistently:
- `background`: screen canvas and webpage surround.
- `surfaceContainerLow`: rails, side navigation, selected row backgrounds.
- `surfaceContainer`: app rail background.
- `surfaceContainerHigh`: search fields, chips, icon tiles, cards, bottom sheets.
- `surfaceContainerHighest`: active tab strip item, selected settings category.
- `surfaceVariant`: address bar, inactive tab favicons.

### 2.2 Private browsing palette

Private tabs always use a separate dark purple theme (`PrivateColors`) regardless of system theme, so private mode is unmistakable. Primary `#B9A6F5`, background `#14121B`, surfaces `#0E0C15`–`#353041`. Private tabs also show a purple "Private browsing" badge in the New Tab Page and using the visibility-off icon in the address bar and tabs.

### 2.3 Dynamic colour

- `SkinkTheme(allowDynamicColor = ...)` uses Android 12+ `dynamicLightColorScheme` / `dynamicDarkColorScheme` when enabled and not on a private tab.
- The setting is `BrowserSettings.allowDynamicColor`, wired from Settings > Appearance into `MainActivity`, and is off for private tabs.
- Dynamic colour changes the Material colour scheme. Semantic status colours and the private palette stay fixed so security warnings and task states keep their meaning.

### 2.4 Semantic colours

`SkinkThemeTokens.semantic` provides colours that do not change with dynamic colour:

| Token | Light | Dark |
|---|---|---|
| `secure` | `#0F6B54` | `#6CD6B7` |
| `warning` | `#B25E09` | `#FFB74D` |
| `mutedText` | `#5F6563` | `#9CA3A0` |
| `divider` | `#E0E3E1` | `#2B2F2D` |
| `statusDownloading` | `#0F6B54` | `#6CD6B7` |
| `statusQueued` | `#5F6563` | `#9CA3A0` |
| `statusPaused` | `#8A5A00` | `#FFB74D` |
| `statusCompleted` | `#1F6E43` | `#7DDC9B` |
| `statusFailed` | `#BA1A1A` | `#FFB4AB` |
| `statusCanceled` | `#5F6563` | `#9CA3A0` |

All semantic colours are paired with `SkinkDownloadStatusBadge` (icon + text) or `SkinkStatusBadge`.

## 3. Typography

Platform sans-serif (Roboto on Android) with no bundled font. This keeps the APK small and respects system font metrics.

| Style | Weight | Size / line height | Typical use |
|---|---|---|---|
| `titleLarge` | SemiBold | 20 / 26 sp | Screen titles, extension/detail headings |
| `titleMedium` | SemiBold | 16 / 22 sp | Section titles, sheet headers, primary download name |
| `titleSmall` | Medium | 14 / 20 sp | List row titles, section headers, dialog titles |
| `bodyLarge` | Normal | 16 / 22 sp | Settings row titles, menu items, readable article text |
| `bodyMedium` | Normal | 14 / 20 sp | Standard body text, URLs, key-value values |
| `bodySmall` | Normal | 12 / 16 sp | Metadata, subtitles, helper text, error descriptions |
| `labelLarge` | Medium | 14 / 20 sp | Monograms, buttons |
| `labelMedium` | Medium | 12 / 16 sp | Badges, chips, tab titles |
| `labelSmall` | Medium | 11 / 14 sp | Micro-labels, badges, timestamps |

Rules:
- No display/hero styles. Browser screens never use oversized headings.
- Page text scale is a setting (`textScalePercent`, 85–130%) applied to GeckoView's `fontSizeFactor`, separate from Android system font scaling. Compose screens follow system `fontScale` and were screenshotted at 200%.
- Maximum two lines for titles in list rows; longer names ellipsize and stay readable in details.

## 4. Spacing, Sizing, Radii

### 4.1 Spacing (`SkinkSpacing`)

| Token | Value | Use |
|---|---|---|
| `none` | 0 dp | Explicit zero |
| `xxs` | 2 dp | Hairline gaps between text lines |
| `xs` | 4 dp | Icon-to-label gap, tight padding |
| `sm` | 8 dp | Row icon gap, small separations |
| `md` | 12 dp | Standard inner row padding, icon-to-text gap |
| `lg` | 16 dp | Screen edge padding, section padding |
| `xl` | 24 dp | Dialog/sheet padding, grouped vertical space |
| `xxl` | 32 dp | Large section spacing, bottom list padding |
| `xxxl` | 48 dp | Reserved extra-large spacing |

### 4.2 Component dimensions (`SkinkSizes`)

| Token | Value | Use |
|---|---|---|
| `iconXs` / `iconSm` / `iconMd` / `iconLg` | 16 / 20 / 24 / 32 dp | Inline status / row / toolbar / empty-state icons |
| `iconTile` / `iconTileLarge` | 40 / 48 dp | Category tile, monogram container, extension header |
| `touchTargetMin` (in `SkinkSpacing`) | 48 dp | Minimum interactive target |
| `toolbarHeight` | 56 dp | Browser toolbar and screen top bars |
| `addressBarHeight` | 44 dp | Omnibox surface |
| `progressHeight` | 2 dp / 4 dp | Page-load line / progress bar (`progressBarHeight`) |
| `badgeHeight` | 22 dp | Status badge |
| `chipHeight` | 36 dp | Compact chip baseline (touch target expands to 48 dp) |
| `tabStripHeight` / `tabItemHeight` | 48 dp | Tablet tab strip |
| `tabItemMinWidth` / `tabItemMaxWidth` | 128 / 224 dp | Tablet tab items |
| `tabCloseSize` / `tabFaviconSize` | 36 / 18 dp | Tab strip controls |
| `tabPreviewHeight` | 136 dp | Tab preview thumbnail/card region |
| `navRailWidth` | 80 dp | Tablet navigation rail |
| `navRailItemHeight` | 64 dp | Rail destination |
| `settingsNavWidth` / `settingsNavWidthMedium` | 248 / 212 dp | Settings two-pane navigation |
| `listPaneWidth` | 360 dp | Download and extension list pane |
| `detailPaneMinWidth` | 420 dp | Minimum detail pane at expanded width |
| `readableContentMaxWidth` | 880 dp | Centered NTP/article/library content |
| `dialogMaxWidth` / `dialogMaxHeight` | 560 / 620 dp | Custom dialogs |
| `dialogListMaxHeight` | 340 dp | Scrollable selection list in dialogs |
| `sheetMaxWidth` | 640 dp | Menu and info bottom sheet content |
| `popupWidth` / `popupMinHeight` / `popupMaxHeight` | 400 / 200 / 560 dp | Extension popup host |
| `downloadRowMinHeight` | 76 dp | Download/torrent row baseline |
| `statTileMinWidth` | 132 dp | Summary stat |
| `segmentBarHeight` / `monogramBox` / `stepperButton` | 6 / 36 / 40 dp | Segment map, monogram tile, stepper buttons |
| `emptyStateMinHeight` | 240 dp | Empty sections inside sheets |

### 4.3 Radii (`SkinkRadii` → `SkinkShapes`)

| Token | Value | Shape slot / use |
|---|---|---|
| `xs` | 4 dp | Small badges, tab favicon |
| `sm` | 8 dp | Monogram tile, tab item |
| `md` | 12 dp | Icon tiles, chips/cards, dialogs |
| `lg` | 16 dp | Bottom sheet / dialog containers, extension popup |
| `xl` | 24 dp | Bottom sheets (Material default), rounded surfaces |
| `pill` | 999 dp | Search field, filter chips, progress bars |

Do not round every surface: rows and lists are square with dividers, cards and tiles are 12 dp, only search bars/chips/progress bars are fully rounded.

## 5. Elevation and Motion

- Elevation tokens: `SkinkElevation.none = 0 dp`, `subtle = 1 dp`, `bar = 2 dp`.
- Toolbars, rails, rows, and list panes have no shadow; they use surface container colour changes and 1 dp dividers.
- Bottom sheets and dialogs use tonal elevation (2 dp) with `surfaceContainerHigh`.
- Motion tokens: `SkinkMotion.fastMs = 150`, `standardMs = 220`, `slowMs = 300`, easing `FastOutSlowInEasing`.
- `SkinkMotion.durationMs(context, baseMs)` returns 0 when the system animator duration scale is 0 (reduced motion). Use this helper for custom animations; rely on default Compose transitions for standard components.
- No decorative animation is used for downloads or browser chrome. Loading uses determinate/indeterminate progress indicators only.

## 6. Component Specifications

### 6.1 Buttons and touch targets

- `SkinkTouchIconButton(icon, contentDescription, onClick, enabled)`: 48×48 dp minimum, Material `IconButton` with 24 dp icon. Used for browser toolbar, top bars, and row inline actions. Always has a content description (e.g. "Back", "Reload", "Pause ubuntu.iso").
- Filled buttons: primary action per screen/dialog ("Install", "Add extension", "Save and resume", "Pause").
- `OutlinedButton`: secondary actions and settings links ("Options", "Check for updates", "Add rule", "Clear all browsing data").
- `TextButton`: low-emphasis actions, dialog confirm/dismiss, "Refresh link", sheet actions. Height at least 48 dp via `sizeIn(minHeight = touchTargetMin)`.
- Press states use Material ripple/state layers; destructive actions are labelled explicitly ("Delete file", "Remove extension", "Clear history") and confirmed with `AlertDialog`.

### 6.2 Top bar — `SkinkFullScreenScaffold`

- Layout: 56 dp minimum height; optional back button (48 dp) on the start side; title `titleLarge`, one line, ellipsis, heading semantics; trailing actions (`IconButton`s or `TextButton`); 1 dp divider under the bar.
- Applies `systemBarsPadding()` and `imePadding()` for edge-to-edge windows.
- Used by Downloads (list), Queue management, Bookmarks, History, Extensions list, Settings category screens, extension details pane (own local top bar), reader view.
- Detail panes on tablets use a compact local top bar with the same 56 dp rhythm and no back button when the list remains visible.

### 6.3 App navigation rail — `SkinkAppRail`

- Width 80 dp; destinations: Browser, Downloads, Bookmarks, History, Extensions, Settings.
- Each item is 64 dp high, icon in a pill indicator (48 dp wide minimum × 32 dp high), label 11 sp; selected item uses `primaryContainer` pill + `onSurface` label; unselected uses `onSurfaceVariant` icon + muted label.
- Uses `selectable(role = Role.Tab)` with content description equal to destination name.
- Vertical scroll in compact height classes (`isShort`, height < 480 dp) so all destinations stay reachable in landscape/split-screen.

### 6.4 Lists and rows

- `SkinkListRow`: 48 dp minimum height, optional leading icon (24 dp), title `titleSmall` (2 lines max), subtitle `bodySmall` muted, optional trailing content, optional click.
- `SkinkKeyValueRow`: small muted label over `bodyMedium` value; used in page information, download details, torrent details, about/diagnostics.
- Download/torrent rows (`DownloadsScreen`): 16 dp horizontal padding, 12 dp vertical padding, 40 dp category/type tile, title `titleSmall`, `SkinkDownloadStatusBadge`, metadata `bodySmall`, 4 dp progress bar, quick action + overflow menu. Torrents add peer/seed/ratio line and upload/download rates from libtorrent4j.
- Settings rows (`SkinkSettingSwitchRow`): whole row clickable (minimum 48 dp), title `bodyLarge`, subtitle `bodySmall`, trailing Material `Switch`.
- Library rows: monogram tile 36 dp, title, URL/host, overflow menu with Open in new tab, Open in private tab, Copy, Share, Remove.

### 6.5 Status badge — `SkinkStatusBadge` / `SkinkDownloadStatusBadge`

- Height 22 dp, pill radius, icon (16–20 dp) + `labelMedium`.
- Download statuses and icons:
  - Downloading: play/arrow icon, `statusDownloading` tint.
  - Connecting / Resolving metadata: sync/refresh icon, primary tint.
  - Queued / Waiting: schedule icon, muted tint.
  - Paused: pause icon, warning tint.
  - Verifying: refresh/check icon, primary tint.
  - Completed / Seeding: check circle icon, secure/completed tint.
  - Failed: error icon, error colour.
  - Canceled: cancel icon, muted tint.
- Never use a coloured dot alone.

### 6.6 Progress indicators

- `SkinkProgressBar(progress: Float?, color)`: 4 dp pill track in `surfaceVariant`, filled fraction in the status colour. `null` draws an indeterminate/connecting state.
- `SkinkStatItem`: label with small icon over a `titleMedium` value; used in download summary (download speed, upload speed, active count, queued count).
- Page load: 2 dp `LinearProgressIndicator` at the toolbar edge (top of bottom toolbar or bottom of top toolbar).
- Actionable background work: progress is also stated in text (percent, bytes, ETA) so screen readers and colour-blind users get the same information.

### 6.7 Filter chips and choice chips

- `FilterChip` with `sizeIn(minHeight = 48 dp)`; horizontal scroll for download category filters; `FlowRow` for settings choices (theme, HTTPS-Only, DoH, tab layout, text scale, torrent ratio/connections).
- Selected chip uses `primaryContainer`; unselected uses transparent/outline.
- `SkinkChoiceChips<T>` is available for simple option groups; settings uses `SkinkChoiceRow` built on `FlowRow` with the same visual rules.

### 6.8 Search fields

- Material `OutlinedTextField`, single line, placeholder "Search downloads", "Search extensions", "Search bookmarks", "Search history", "Search tabs".
- Height ~48–56 dp; 16 dp screen margin; no search icon button inside (clear by editing); filtering is immediate and local.
- Address bar is a custom `Surface` (pill, 44 dp) with a security icon and `SkinkDomainText` which emphasises the host in medium weight and shows the path/query in muted colour.
- Expanded address editing is a full-pane surface with a 44 dp pill text field inside a 56 dp row, a back button, trailing clear/voice button, and a "Go" text button. The IME action is Go.

### 6.9 Bottom sheets and dialogs

- `ModalBottomSheet` is used for the browser menu, page information, page context menu, reading list, and passwords/data tools. It is not used for nested flows inside downloads; download dialogs use `AlertDialog` or a bounded `Dialog` surface.
- Sheet content is centered at `sheetMaxWidth` (640 dp) on large windows.
- `ExtensionInstallDialog` and `ExtensionPopupDialog` use a custom `Dialog` with bounded width/height and scrollable content.
- `AddDownloadDialog`, `EditDownloadOptionsDialog`, `TorrentConfigurationDialog`, `TorrentFileSelectionDialog` use bounded dialog surfaces with scrollable content and 48 dp controls.
- Confirmation dialogs use explicit destructive labels ("Delete files", "Remove extension", "Clear history", "Remove torrent") and a Cancel button. Single-item low-risk removal (bookmark) uses a snackbar; destructive file/task removal asks first.

### 6.10 Empty/loading/error state — `SkinkStateView`

- Centered column: icon or `CircularProgressIndicator` (40 dp), `titleMedium` title, `bodyMedium` muted message, optional primary filled button, optional secondary text button.
- Kinds: `EMPTY` (inbox icon), `LOADING` (spinner), `ERROR` (error outline, error tint), `OFFLINE` (cloud-off, warning tint), `PERMISSION_DENIED` (lock, warning tint).
- Used with meaningful empty copy and recovery actions (e.g., "Refresh link", "Show all downloads", "Install .xpi", "Clear search", "Try again").

### 6.11 Monograms and file icons

- `SkinkMonogram(title, url)`: 36 dp rounded square (`surfaceVariant`), first letter of title/host in `labelLarge`. Used for bookmarks, tabs, extensions, search shortcuts, and frequent sites. Extension monograms can be sized to 48 dp in headers.
- Download category icons: image, movie, music, archive, document, Android/program, generic file in a 40 dp tinted tile. Torrent rows use a tinted swap-vertical tile.
- These are intentional fallbacks: GeckoView favicon fetching and file thumbnails are not wired, so the UI does not pretend to show real thumbnails.

### 6.12 Icons

- Material Rounded icon set (Material Symbols Rounded style) from `androidx.compose.material:material-icons-extended`.
- Sizes: 16 dp inline status/favicon, 20 dp row/menu/action, 24 dp toolbar/navigation, 32–40 dp state/hero.
- One purpose per icon. Decorative icons use `contentDescription = null`; interactive icons always have a label.
- Status is always paired with text: lock/warning/visibility-off for security, labelled badges for download states.

## 7. Accessibility and Usability Rules

- **Touch targets:** minimum 48×48 dp; chips and buttons use `sizeIn(minHeight = SkinkSpacing.touchTargetMin)`.
- **Semantics:**
  - Screen titles use `semantics { heading() }`.
  - Toolbar buttons and row actions have descriptive `contentDescription`s, including the item name where useful ("Pause debian.iso", "Actions for Bookmark title").
  - Tabs use `selected` state and content descriptions ("Tabs, 5 open"; selected tab strip item says ", active").
  - The selected row in split panes exposes `selected`.
  - Download status is spoken through the badge text ("Failed", "Downloading", "Completed").
- **Contrast:** neutral palette targets Material 3 contrast pairs; semantic warning/success colours are used with an icon and label, and error text uses `colorScheme.error` on background surfaces. Contrast has not been measured with an automated contrast tool; manual verification on device is required.
- **Font scaling:** Compose screens use sp typography and were screenshotted at 200% (`downloads_200pct.png`, `settings_200pct.png`). Text wraps rather than clipping in rows and chips; very large system fonts may require scrolling inside sheets and dialogs (all long dialogs are scrollable).
- **Reduced motion:** `SkinkMotion.durationMs` honours system animation scale; standard Compose ripples/transitions follow system settings. Custom animations must use this helper.
- **Edge-to-edge:** screens use `systemBarsPadding()` and `imePadding()`; browser full-screen mode intentionally removes system bar padding to let page content use the window.
- **Gestures:** horizontal swipe on the browser toolbar switches adjacent tabs only when a horizontal drag exceeds 60 px. System back is handled first by open overlays/sheets/editors, then tabs, then the browser screen; it does not conflict with webpage horizontal scroll except on the toolbar itself.
- **Keyboard:** Compose fields and buttons support standard Android keyboard focus. Hardware keyboard shortcuts are specified in `DESIGN_SCREENS.md` as recommended behaviour but are not yet bound in `MainActivity`/`BrowserScreen`; do not claim them as implemented.
- **Screen readers:** TalkBack was not run in a live device/emulator during this design pass; semantics are written into the code and must be verified manually.

## 8. Formatting Helpers

`ui/components/SkinkFormat.kt` standardises:
- `formatBytes`, `formatSpeed`, `formatEta`, `formatPercent`
- `formatDateTime`, `formatTime`, `formatDay`
- `downloadStatusLabel`, `hostOf`, `monogramOf`, `diagnosticsCount`

`humanReadableError(raw)` maps common engine errors (DNS/network, 401/403, 404/410, storage, checksum, magnet/metadata) to plain-language recovery messages. Raw error details remain shown in download/torrent details for support.

## 9. Token Discipline

- No screen should hard-code colours, spacing, shapes, or durations; use `SkinkSpacing`, `SkinkSizes`, `SkinkRadii`/`SkinkShapes`, `SkinkElevation`, `SkinkMotion`, and `MaterialTheme.colorScheme`/`SkinkThemeTokens`.
- A grep check for raw `dp` in the redesigned screens shows remaining fixed values only where a Material component defaults or a local token is missing; the goal is to add a token before adding a literal.
- Existing legacy code outside the redesigned UI (engine, services) is unchanged.
