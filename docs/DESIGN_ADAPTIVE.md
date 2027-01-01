# Skink Browser — Tablet-First Adaptive UI

**Status date:** 2027-01-01

## Breakpoints

Skink uses window size classes, not device type:

- **Compact:** width < 600dp. Phone layout.
- **Medium:** width 600-839dp. Compact tablet layout.
- **Expanded:** width >= 840dp. Full desktop-style layout.
- Height classes: compact < 480dp, medium 480-899dp, expanded >= 900dp.

Layouts recalculate from `LocalConfiguration` width/height on rotation, resize, split-screen, and external display changes.

## Desktop-class tablet browser

- Horizontal tab strip with favicon/monogram, truncated title, active indicator, close control, new-tab and all-tabs controls.
- Desktop-style toolbar with back, forward, reload/stop, home, bookmark, downloads, extensions, tabs, and overflow.
- Optional bookmarks bar under the tab strip/toolbar.
- Extension action row remains available.
- Side panels open beside the webpage for downloads, bookmarks, history, extensions, and settings; they do not replace the current page.
- Side panel width starts at 380dp and can be resized between 300dp and 520dp with the divider.

## Keyboard shortcuts

- Ctrl+L: focus address bar (opens address editor).
- Ctrl+T: new tab.
- Ctrl+Shift+T: reopen recently closed tab.
- Ctrl+W: close active tab.
- Ctrl+R: reload.
- Ctrl+D: bookmark current page.
- Ctrl+F: find in page.
- Ctrl+Tab / Ctrl+Shift+Tab: next/previous tab.
- Escape: close side panel, destination screen, tab switcher, menu, address editor, or context menu.

## Phone mode

- Compact toolbar, optional bottom toolbar, phone tab switcher, full-screen destination screens.
- No desktop tab strip or side panels.

## Validation status

Compile and unit/Robolectric tests pass. Device validation for resizing, split-screen, foldables, external keyboard/mouse, hover, and screenshots after these changes is not claimed.