# Device Verification Checklist

Status: partially run on 2027-01-01 on OPPO CPH1859 (Android 9, device id SW898SDUSOYHCEMV). Debug APK installed and launched successfully; no AndroidRuntime crash observed. Address editor opened during an automated attempt. Automated UI-tree inspection was unavailable, so gesture, SAF, TalkBack, keyboard, and torrent checks below remain unverified.

## Phone
### Gestures
- [ ] Swipe toolbar/tab strip horizontally: 64 px accumulated drag switches one tab; below threshold cancels.
- [ ] Swipe left on download/torrent row: 96 px commit triggers Pause/Resume/Share; below 96 px springs back.
- [ ] Long-press link/image/media opens Skink context menu.
- [ ] Pinch-to-zoom and double-tap zoom work in page content.
- [ ] Text selection handles work and copy/share actions work.

### Context menus
- [ ] Link info dialog shows URL and opens copy/share.
- [ ] Report unsupported action shows toast and does not change state.
- [ ] Media actions (open private, share, inspect, download) behave correctly.
- [ ] Download/torrent context menus expose only supported actions.

### SAF downloads
- [ ] SAF folder picker opens and selected tree is remembered.
- [ ] Permission loss shows access banner and fallback works.
- [ ] Conflict policies AUTO_RENAME/OVERWRITE/SKIP work on a real provider.
- [ ] Open/share/delete via content URIs work on a real provider.
- [ ] App-private fallback downloads work when no SAF tree is set.

### Downloads and reader (second audit pass)
- [ ] Download from a server that ignores Range after a 206 probe: the saved file must be complete.
- [ ] FTP download from a normal server still completes.
- [ ] Download an HLS fMP4 stream with `EXT-X-MAP`: the output plays.
- [ ] DASH stream with subtitles: sidecar files are named `<name>.<id>.vtt` and stay in the download folder.
- [ ] Reader view on a text article page shows headings and paragraphs; a page without text shows the failure toast.
- [ ] Remove a torrent with file deletion: only files inside the torrent folder are removed.
- [ ] Schedule a download, force-stop Skink, wait for the scheduled time: the download starts.
- [ ] Leave and return to Skink while a download runs: exactly one download runs and one record exists.

### Accessibility
- [ ] TalkBack traversal covers toolbar, address bar, tabs, and lists.
- [ ] 200% font scaling keeps controls usable.
- [ ] RTL layout and focus order are correct.
- [ ] Hardware keyboard shortcuts work.

## Tablet
### Gestures
- [ ] Same gesture checks as phone, plus tab card reorder at 64 px and list reorder at 56 px.
- [ ] Side panel divider drag resizes the panel.

### Tablet side panels
- [ ] Downloads, bookmarks, history, extensions, and settings open beside the page.
- [ ] Side panel close control works.
- [ ] Keyboard shortcuts (Ctrl+L/T/W/Shift+T/R/D/F, Ctrl+Tab/Shift+Tab, Escape) work with external keyboard.

### Context menus and downloads
- [ ] Same context menu and SAF download checks as phone.
- [ ] Tablet tab strip hover states and multi-column tab switcher work.

### Accessibility
- [ ] TalkBack traversal covers side panels and tab strip.
- [ ] External mouse/trackpad hover and focus states work.
- [ ] Reduced-motion settings reduce animation where supported.
