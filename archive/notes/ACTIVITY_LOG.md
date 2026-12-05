# CURRENT STATE (2026-11-12 night) - read this first; everything below is older history and partly out of date

- `main` = 364c11b = v3.16 (versionCode 23), installed and pushed. Work in progress: branch `fix/guard-boot-id` (review fixes, not merged, not installed).
- Signing key: ~/.sbmods-keys. Build: `bash build.sh`. Root helper and state: /data/adb/sbmods (moved there by the fix branch; older builds used /data/local/tmp).
- Not yet tested on the phone: "Undo everything" button, uninstall.sh, flashlight first tap, seconds clock, close-apps with an empty keep list.

---

# StatusBar Mods Redesign Activity Log
**Date:** 2026-11-10  
**Session:** Claude Fable 5.2 → Claude Haiku 4.5 handoff  
**Status:** ✅ **MERGED to main** | Ready for testing & Sonnet work

---

## Summary
Complete redesign of the Performance panel (Overview screen UI) and Settings app, plus status bar overlap fixes. All work merged to `main` and built successfully.

---

## Branches & Merges

| Branch | Head | Status | Notes |
|--------|------|--------|-------|
| `main` | `f29b354` ✅ | **MERGED** | Panel redesign + settings + status bar fixes |
| `next` | `f29b354` | Merged to main | Source of 11 commits |
| `panel-glass` | `f29b354` | Same as next | Status bar network-speed overlap fix |
| `panel-compact` | `82dca4b` | Merged into next | Panel + settings redesign combined |
| `app-redesign` | `afd846d` | Merged into panel-compact | Settings app collapsible cards |
| `helper-vulkan` | `38c0007` | In next | Helper idle pass optimization |
| `icon-manager` | `8cbb272` | In next | Status icons hide/show |
| `panel-split` | `c62cc42` | In next | RecentsChip refactor (no behaviour change) |

---

## What Changed

### Performance Panel (PerfPanel.java, PanelCards.java)
**Before:** 3 tabs (Performance/Battery/Memory), tall scrolling cards  
**Now:** 4 tabs (All/Speed/Battery/Memory), compact glass tiles  

✅ **All tab** 
- Empty at first → collects last 5 cards used
- Keeps order while viewing (doesn't reshuffle under finger)
- Quick access to frequently used controls

✅ **Speed page** (CPU, GPU, Cores, Graphics, Options)
- Each card is a glass tile (20 dp corners, 0x14FFFFFF fill, 1px outline)
- One header line (title left, live value right)
- Explanations hidden until title tap
- Estimated height: ~560 dp (vs ~600 dp available)

✅ **Battery page** (Power saving, Screen smoothness, Battery report, Health)
- Power saving & Screen smoothness: tap-to-toggle tiles (CYAN when on, black text)
- Both write phone's own settings (low_power, refresh_rate_mode)
- "Battery usage ›" and "Battery protection ›" open Samsung's screens
- Charge limit set via Samsung's battery protection (not by us)

✅ **Memory page** (Memory, Swap, Close apps, Deep clean, Top apps)
- RAM/Swap shown as two columns in one tile
- Busiest apps with Stop button
- Clean-up action buttons

✅ **Header**
- Mode name with colour dot (Full=green, Balanced=cyan, Cool=soft blue, Saver=amber)
- Temperature, power draw, limit time
- Single-line fit using `·` separator and `tnum` font

✅ **No scrolling**
- ScrollView is safety net for large fonts only
- Sheet sized to stay under 88% screen height

✅ **Recording for All page**
- Every user interaction calls `used(Activity, cardId)`
- Records via `PanelLayout.touch()` and `sbmods_recent` global setting
- Haptic tick on each interaction

### Settings App (SettingsActivity.java)
**Before:** Long scrolling tabs, overlaps status bar  
**Now:** Collapsible cards, explicit window insets, new Overview tab  

✅ **Insets handling**
- OnApplyWindowInsetsListener on root view
- Pads around status bar, camera cut-out, navigation bar, IME
- Returns WindowInsets.CONSUMED
- Bars transparent with contrast enforcement off

✅ **Collapsible cards**
- Cards remember open/closed state in SharedPrefs (`open_<key>`)
- Header: title 16sp, one-line summary while closed, ⌄/⌃ chevron
- First/most-used card per tab open by default, rest closed
- Closed cards build into detached layout (no side effects)
- Help text only shows when card is open

✅ **Tab list** (Layout, Clock, Temperature, Back button, Gestures, Overview, More)
- New "Overview" tab consolidates helper, speed limits, chips
- Preview hidden on Gestures, Overview, More
- Tab index clamped when old version had 5+

✅ **Overview tab content**
- "Panel cards" editor: show/hide switches, ▲▼ buttons to reorder per page (Speed/Battery/Memory)
- Writes global setting `sbmods_cards` via `putGl()`
- "Back to standard cards" button (writes empty string)
- "Empty the All page" button (writes empty `sbmods_recent`)
- About/All page explanations

✅ **Design**
- Cards: 24 dp corners, 12 dp gap, 16 dp side margins
- Captions: sentence case, 13 sp, dim
- Rows: 56 dp minimum, everything tappable ≥48 dp
- One filled accent button per screen (layout: "Put everything back")
- Text buttons flat everywhere
- System accent colour (dark text on light accents)

### Status Bar (Mover.java, Controller.java)
**Before:** Network speed position measured from box, not text  
**Now:** Measured from drawn text, hidden neighbours fill their space  

✅ **Network speed overlap fix**
- Room calculated from where text actually starts
- Hidden items' positions available for takeover
- Position dump debug helper added

### Helper Script (sbmods_cpud.sh)
**Changes:** Per-core load, core parking with auto-wake, battery report, top apps, Vulkan guard  
**Status:** In next; idle pass optimized to avoid starting programs

---

## Files Changed (2030 insertions, 468 deletions)

**New files:**
- `PanelLayout.java` — All/Speed/Battery/Memory pages, card order, recent tracking
- `PanelCards.java` — 12 card classes (Modes, CPU, GPU, Cores, Graphics, Switches, PowerSave, Smooth, Battery, Health, Memory, TopApps)
- `PerfPanel.java` — Sheet layout, page tabs, glass tiles, help toggle
- `PanelCmd.java` — Request queue to root helper
- `PanelMath.java` — Pure math (modes, battery math, limits)
- `Perf.java` — CPU/GPU speed reading, core groups
- `BarView.java` — Animated percentage bar
- `ChipView.java` — Compact chip UI
- `Global.java` — Settings bridge (int/string getters, `sint`/`sput` for Secure)

**Modified:**
- `sbmods_cpud.sh` — Helper protocol (core load, parking, battery, top apps)
- `Controller.java` — Position dump debug, minor fixes
- `Mover.java` — Network speed text anchor, hidden item takeover
- `RecentsChip.java` — Split into discrete chip + panel (much smaller now)
- `SettingsActivity.java` — Collapsible cards, insets, new Overview tab
- `BackChip.java` — Minor updates
- `TipTicker.java` — Minor updates

---

## Build Status
✅ **APK built:** `~/work/sbm-panel/out/StatusBarMods.apk` (168 KB)  
✅ **Signed:** apksigner verified  
⚠️ **Not installed yet** — Ready for testing  

---

## What's NOT Tested (phone testing pending)
1. Power saving / Screen smoothness writes (needs WRITE_SECURE_SETTINGS in launcher)
2. Samsung shortcut buttons (ACTION_BATTERY, ACTION_BATTERY_PROTECTION)
3. Keyboard behaviour in Pattern editor & hex-colour dialog (IME insets)
4. System accent colour in dark mode
5. All page recording + recent list ordering
6. Help text opening/closing (title tap on regular cards, long-press on toggle tiles)
7. Card visibility/order in Overview tab against real setting
8. Actual page heights vs estimated
9. Panel on wide/tall devices, large fonts
10. The graphics card showing last app renderer (async query)

---

## Next Steps for Sonnet

### High Priority (5-hr window)
1. **Install APK & test core flows**
   - Power saving toggle tile
   - Screen smoothness toggle tile
   - Battery report & health shortcut buttons
   - All tab recording & card ordering

2. **Test settings app**
   - Collapsible card states
   - Panel card editor (show/hide, move up/down)
   - Keyboard in Pattern editor
   - System accent colour appearance

3. **Test status bar**
   - Network speed visible (not hidden by icons)
   - Position accuracy with hidden items

### Medium Priority
- Large font rendering (test with 1.3x scale)
- Graphics card async renderer query
- Battery report async helper calls
- Core load async polling

### Known Issues to Watch
- Header might wrap to 2 lines on 384 dp screen
- Mode name shown twice (in header + on Mode card) — intended but confirm
- Haptic tick fires on all recorded presses, including disabled − button press
- Smoothness value 2 ("High") shows as "Smooth · 120" and counts as on

---

## Git State
```
main:        f29b354 (Status bar network speed text anchor fix)
next:        merged into main
panel-glass: merged into next → main
panel-comp:  merged into next → main
app-redesign: merged into panel-compact → next → main

Worktrees:
  /sdcard/StatusBarMods          → f29b354 [panel-glass]
  ~/work/sbm-app                 → afd846d [app-redesign]
  ~/work/sbm-helper2             → 38c0007 [helper-vulkan]
  ~/work/sbm-panel               → f29b354 [main] ← WORKING DIR
```

---

## Quick Reference: What to Test First
1. Open Performance panel from Overview
2. Tap Speed tab → should fit without scroll
3. Tap Mode selector → segments work, colours match mode
4. Tap "Power saving with limit" toggle → tile fills cyan, writes setting
5. Tap "Battery usage ›" → opens Samsung battery screen
6. Tap Temperature card title → help text appears
7. Open Settings app Overview tab → edit panel cards, reorder within Speed/Battery/Memory pages
8. Open Settings app Layout tab → collapse some cards, check they stay closed
9. Close & reopen app → tabs remember scroll position, card collapse state

---

## Files for Reference
- Build: `~/work/sbm-panel/out/StatusBarMods.apk`
- Main source: `/sdcard/StatusBarMods` (now at main/f29b354)
- Activity: This file
- Memory: `/data/data/com.termux/files/home/.claude/projects/-data-.../memory/`

---

**Handoff ready.** All branches merged, APK built, ready for installation & testing.
