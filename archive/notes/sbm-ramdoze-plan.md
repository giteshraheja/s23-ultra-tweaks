# StatusBar Mods: RAM + Doze, new name/icon, tips cycle — R&D and plan

Date 2026-11-14. Status: WAITING FOR USER APPROVAL. No code changed yet.
Executor: Sonnet in the main thread (no sub-agents; user has not granted them).

## 0. Ground rules for whoever executes this

- Project: `/sdcard/StatusBarMods`. Git needs `git -c safe.directory='*'`.
- Phone runs v3.18.14 (versionCode 44) = branch `feature/back-icon-gap` @ e66c082, which is 5 commits AHEAD of `main` and of `origin/main` (not merged, not pushed).
  Branch from e66c082: `feature/ram-doze`. Every install needs versionCode >= 45. Never `pm install -d`.
- Never commit/merge/push to `main` unless the user says so in that message.
- Build `bash build.sh`; install `cat out/StatusBarMods.apk | su -c "pm install -r -S <size>"`; then restart status bar AND launcher; open the settings app once so the helper updates.
- Before driving the UI: 3-2-1 toast (`am broadcast -a dev.gitesh.sbmods.TOAST -p com.android.systemui --es t "..." --ei count 3`), wait 3.5 s.
- Battery rule (top priority): no new loop, timer, alarm or polling. Everything new runs only on a tap, at panel open, or on the SCREEN_OFF/ON receiver that already exists in `hook/Controller.java` (line ~244). Helper idle must stay ~2 ticks / 30 s (fields 14-17 of `/proc/<pid>/stat`); measure before and after, report the numbers.
- Never stop, freeze, restrict or un-whitelist: `com.sec.imsservice`, `com.sec.epdg`, `com.sec.unifiedwfc`, `com.google.android.gms*`, plus everything `stopok` (assets/sbmods_lib.sh) and `hook/NeverStop.java` already refuse. Reuse those, do not write a fifth list.
- Every setting we persist: save the TRUE original first, add it to `assets/sbmods_restore.sh`, `uninstall.sh`, and make the crash guard / "Undo everything" hand it back.
- Wording: plain English, no jargon ("deep sleep", not "doze"; "compressed memory", not "zram").
- Do not run `sbmods_restore.sh all` on the phone without asking.

## 1. What was measured on this phone (S23 Ultra, One UI 8.5, 2026-11-14, read-only)

RAM
- 11.3 GB RAM, 4.1 GB available, memory pressure (PSI) ~0. RAM is NOT under pressure.
- Compressed memory (zram) 4 GB, 66 % used, swappiness 130, lzo-rle. 2.79 GB of data squeezed into 0.93 GB (3x). `ram_expand_size=0` (RAM Plus off) yet zram is still 4 GB.
- A full swap is normal here: Samsung pushes idle pages into it on purpose. Swap % is a poor "memory is tight" signal.
- `max_cached_processes=1024`, `max_phantom_processes=32`, freezer on (`freezer_cutoff_adj=850`). Samsung's kill tuning lives in `ro.slmk.*` (read-only props; cannot be changed without a Magisk module + reboot).
- Without root: `/proc/meminfo` and `/sys/block/zram0/mm_stat` readable; `/proc/pressure/memory` and `swappiness` are NOT (need the helper job).
- Available as root: `am compact {some|full} <proc>`, `am compact system`, `am freeze/unfreeze [--sticky]`, `am send-trim-memory`, `am kill-all`.

Doze
- Since last charge: 13 h 02 m screen off. Light sleep 6 h 12 m (43x), deep sleep 5 h 29 m (5x, longest 2 h). So ~90 % of screen-off time is already dozing. Doze WORKS.
- Drain rate: light sleep 288 mAh / 6.21 h = ~46 mA; deep sleep 223 mAh / 5.49 h = ~41 mA. Deep is only ~5 mA better (~0.1 %/h). Forcing deep sleep sooner can gain very little here.
- The CPU was still awake 2 h 44 m of the 13 h. Causes: kernel wakeups (`timerfd` 12 643x, `qcom_rx_wakelock` = Wi-Fi packets 1 660x, Wi-Fi chip refusing suspend), app wakelocks total 57 min (Outlook job 6.6 min, Samsung `eris` 6 min, audio 5.8 min, Gmail sync, ImsService 1.1 min). Doze timers do not touch these.
- Doze timers are Android defaults (light after 1 min, deep after 30 min + 4 min sensing + 30 s locating). Both `settings global device_idle_constants` and `device_config device_idle` are empty: which one this build obeys is UNKNOWN (probe P0.1).
- `dumpsys deviceidle` has `force-idle [light|deep]`, `unforce`, `step`, `whitelist +/-pkg`, `sys-whitelist`.
- User-added "never sleeping" apps: sidegesturepad, Termux, rmgnext, gms, a few Samsung/Google system ones. System list holds ims, gms, unifiedwfc, etc.
- Standby buckets: 90 apps already restricted (50), 74 at 45, 312 active.

## 2. What the web research says (and how far to trust it)

Sources: agy report (scratchpad `agy_ramdoze.txt`), WebSearch on XDA, Frosty module README.
WARNING: the agy report's 30 links could not be opened from here (Reddit blocked, XDA 403). Several look generated (very tidy titles, every claim "confirmed by several users") and some claims contradict this phone (it lists `ro.lmk.*` / `ro.config.dha_*`; the phone has `ro.slmk.*`; heap utilisation 0.75 vs 0.6 measured). Treat it as leads only. Nothing below is built on a web claim alone.

Agrees with the phone or with Android's own source/help text:
- RAM Plus only resizes zram; "0" still leaves ~4 GB zram (XDA One UI Optimization Guide; seen on this phone).
- Killing cached apps costs battery on relaunch; "RAM boosters" and sysctl scripts are mostly placebo (general consensus; fits PSI ~0 here).
- Deep doze needs a still phone; whitelisted apps and wakelocks keep draining during doze (easz/doze-tweak; fits the numbers above).
- GMS off the doze whitelist = late notifications and late VoIP calls (universal-gms-doze, Frosty). User cares about VoWiFi on Jio -> NOT building this.
- Force-idle on screen-off is what ForceDoze / Naptime / Frosty "Deep Doze" do; Frosty keeps everything off by default and warns about late notifications.

Source-only / unverified (do not build without a probe): lower swappiness helps; `device_config device_idle` values stick on One UI; Adaptive battery off reduces drain; `set-standby-bucket restricted` equals Samsung's "deep sleeping".

Sources:
- https://xdaforums.com/t/samsung-one-ui-optimization-guide.4376755/
- https://xdaforums.com/t/definitive-oneui-guide-tweaks-optimization-privacy.4685716/ (403 here, title only)
- https://xdaforums.com/t/forcedoze-via-adb-optimized-doze-settings-no-root-required-via-adb-usb-debugging.3803732/
- https://github.com/easz/doze-tweak
- https://github.com/Drsexo/Frosty
- https://github.com/gloeyisk/universal-gms-doze
- agy's list of 30 Reddit/XDA links: in the scratchpad report, unverified.

## 3. Verdict

- Doze: build VISIBILITY first ("how well did the phone sleep, and who kept it awake"), plus one opt-in "Sleep sooner" switch whose gain is honestly small (~0.1 %/h at best, unmeasured).
- RAM: stop judging memory by swap %, show real pressure, and add a gentler alternative to killing apps. No kernel "boost" tweaks.
- Rejected, with reason:
  - Doze state in the status bar: whenever the screen is on, the state is always "awake". Useless.
  - GMS doze, freezing Google services: late notifications/calls, VoWiFi risk.
  - Swappiness / lmk / DHA tweaks: read-only or placebo, no measured need (PSI ~0).
  - Per-app sticky freeze: Samsung's own freezer already does it; a stuck frozen app looks like a hang.
  - Auto RAM clean on screen off: costs battery on relaunch.

## 4. Probes (P0) — small, need root, run before coding the matching feature

Each probe: read state, change ONE thing, read back, undo, write result into this file.
- P0.1 Doze timers store: `device_config put device_idle inactive_to 600000` -> `dumpsys deviceidle | grep inactive_to`; if unchanged, delete it and try `settings put global device_idle_constants inactive_to=600000`; read back; delete. Records which store works and whether it survives 10 min (Play services may reset it). ASK the user before running (it changes a system setting for a few minutes).
- P0.2 Compact vs kill: pick one cached app not on any keep/never list; note MemAvailable + its PSS (`dumpsys meminfo <pkg>` once); `am compact full <proc>`; note MemAvailable, time taken, and that the app reopens warm. No undo needed.
- P0.3 PSI through the job: time `cat /proc/pressure/memory` inside the existing job path; must add no measurable helper ticks.
- P0.4 Force-idle behaviour (only if "Sleep sooner" falls back to force-idle because P0.1 fails): with screen off, `dumpsys deviceidle force-idle deep`, screen on, `dumpsys deviceidle get force` -> is `unforce` needed. ASK first; do it when no call/music is running.

## 5. Work packages

### A. Tips: more tips, full cycle before any repeat (low risk) — `hook/TipTicker.java`
Now: `pickTip()` builds a pool from configured gestures (+1 back-pill tip), picks at random, only avoids the last one, and `lastTip` is lost on every status bar restart.
Change:
1. Add `static final String[] TIPS` (feature tips, ~20), each with a condition so only tips for things that are switched on appear. Draft list (final wording: plain English, check each against the real UI before adding):
   - Overview: tap RAM to close background apps / tap Swap for a deep clean / long-press RAM or Swap to open Device care / tap Temp for cool-down / tap CPU or GPU for the Performance panel / long-press CPU or GPU for your quick limit.
   - Panel: four pages; one-tap modes; Battery page (time left, standby drain); Battery health (cycles, charge limit); Busiest apps + Stop; rest cores; pin up to 3 cards; hide/reorder cards in the app.
   - Layout: drag items in the preview; hide status icons; edge spacing; date as its own item.
   - Back button: capsule vs classic look; what it does while music plays.
   - System: backup/restore settings; Undo everything; tips frequency.
   - New in this release: sleep report, memory health, Sleep sooner (only once those ship).
2. Fix the stale back-pill tip (it says "‹ app pill"; the pill now shows a back arrow).
3. Cycle: persist shown tips in the SystemUI prefs that `maybeShow` already gets. Key `tips_seen` = string set of `Integer.toHexString(tip.hashCode())`.
   `pickTip(ctx, prefs)`: pool = gesture tips + eligible TIPS; candidates = pool minus seen; if candidates is empty -> clear `tips_seen`, candidates = pool minus `lastTip` (if pool > 1); pick random; add its hash to `tips_seen`; also persist `tip_last` so "not twice in a row" survives restarts. Mark as seen only when `show()` returned true.
   `show(clock)` (the test path, Controller ~1013) uses the same picker.
4. Append NEWS entries at the END only (index = seen counter). One per new feature shipped.
5. Check: a JVM-free quick test is fine — temporarily log picks, trigger `tips.show` 2x pool size via the existing test broadcast, confirm every tip appears once before any repeat and that a `killall com.android.systemui` in the middle does not reset the cycle. Remove the logging.

### B. New name + icon (low risk)
Recommendation: **PulseBar** (status bar + the phone's vitals: memory, sleep, heat, speed). Alternatives if the user prefers: "TuneBar", "BarPilot". The name is the user's call.
1. Add `Config.APP_NAME = "PulseBar"` and use it everywhere the name is shown: `AndroidManifest.xml` `android:label`; `xposeddescription` (rewrite: status bar layout + Overview memory/sleep/heat/speed tools); `ui/SettingsActivity.java` ~1682, 1683, 1781; `hook/PerfPanel.java` 124, 525, 530; `hook/PanelCards.java` 586, 695, 928, 1045; `hook/TapActions.java` 155, 172; `hook/TipTicker.java` NEWS lines; `hook/Jobs.java` comment; `README.md` title + one line "formerly StatusBar Mods". Then `grep -rn "StatusBar Mods"` must return only the keystore dname in build.sh.
2. DO NOT change: package `dev.gitesh.sbmods`, permission/action names, `sbmods_*` settings, `out/StatusBarMods.apk`, keystore alias/dname, `/data/adb/sbmods`, GitHub repo name.
3. Icon: replace `app/res/drawable/ic_launcher.xml` (still ONE vector, 108x108 viewport, keep content inside the 66 dp safe circle). Design: dark navy disc (#1E2A38, as now); a white rounded "status bar" pill across the upper third with a small camera-hole dot in its centre; under it a heartbeat/pulse line in the current accent #FF7043. Replaces the thermometer (the app is no longer mainly about temperature).
4. Check: label + icon in the launcher and in Vector/LSPosed module list; screenshot both. Note: the launcher may cache the old icon until it restarts.

### C. Sleep report (Doze visibility) — no new cost
1. `assets/sbmods_lib.sh` `battparse`: from the SAME `dumpsys batterystats` run, also emit: light-sleep seconds, deep-sleep seconds, light/deep discharge mAh, top 3 app wakelocks (uid/package + seconds), top 2 wakeup reasons mapped to plain words (`qcom_rx_wakelock`/`cnss` -> "Wi-Fi traffic", `timerfd`/`alarmtimer`/`rtc_alarm` -> "app timers", `glink-native-modem`/`ipa` -> "mobile network", `ImsService` -> "Wi-Fi calling"; else "system"). Append as new `|`-separated fields AFTER the 6 existing ones so old readers keep working; `PanelMath` (line ~57) parses the extra fields when present.
   Map `u0aNNN` to a package with one `pm list packages -U` read inside the job (only when the report runs).
2. `hook/PanelCards.java` Battery report card: add "Sleep" lines, e.g.
   "Slept 11 h 42 m of 13 h with the screen off (90 %) · deep sleep 5 h 29 m"
   "Kept awake most by: Outlook 7 min · Gmail 4 min · Wi-Fi traffic"
   Verdict colour: >= 85 % good, 60-85 % fair, < 60 % poor. A tap on an app name opens that app's Samsung battery page (`ACTION_APPLICATION_DETAILS_SETTINGS`) so the user can set Sleeping / Deep sleeping there (Samsung's own handling, as the user prefers).
3. `hook/Insights.java`: new item when sleep % < 60 or one app > 15 min awake: "<App> kept the phone awake N min" -> opens its battery page.
4. Known existing cost to report, not hide: the battery report job re-runs every 60 s while the Battery card is showing (heavy dumpsys). Measure it once; if it is noticeable, ask the user whether to make it refresh on open only.

### D. Memory health (RAM visibility + fix the misleading alarm)
1. `hook/Insights.java`: today `SWAP_MIN_PCT = 70` raises "Memory is nearly full -> Deep clean", and Deep clean runs `drop_caches` + `compact_memory`. On this phone swap sits at 66 % with zero pressure, so the alarm is wrong by design. New rule: memory is tight only when MemAvailable < 12 % of total, OR (when the helper answered) PSI `some avg60` >= 5. Swap % alone never triggers it. THIS CHANGES EXISTING BEHAVIOUR -> needs the user's yes (decision 2).
2. Memory card (`hook/PanelCards.java`): add
   - "Pressure: none / some / high" (PSI avg60 via a new read-only job `mem` in `sbmods_job.sh` + `JobReceiver` whitelist line ~40; answer in `sbmods_mem`; asked once when the Memory page opens);
   - "Compressed: 2.8 GB squeezed into 0.9 GB (3x)" from `/sys/block/zram0/mm_stat` fields 1 and 2 (readable without root, read in `RecentsChip.Mem`);
   - "RAM Plus: off / N GB" from global `ram_expand_size`, tap -> Samsung's Memory screen. Read only; we never write it.
3. Overview Swap chip colour (`RecentsChip` ~308): red at 90 % swap is alarmist. Colour it by available RAM instead; keep the number. (Part of decision 2.)
4. "Gentle clean" (only if P0.2 shows it frees memory and the app reopens warm): new job `squeeze` = `am compact full` for the user's kept apps and the 5 biggest cached apps instead of killing them. Offered as the Memory card's second button; the RAM chip tap stays as it is.

### E. Sleep sooner (opt-in doze action) — build only if the user wants it (decision 3)
Honest expectation: ~5 mA while asleep at best (~0.1 %/h). Default OFF.
- Preferred (if P0.1 finds a store that sticks): write shorter timers once and let Android do the rest — no code runs at screen-off, motion still wakes it, nothing to undo on screen-on.
  Levels: Samsung default (30 min) / Sooner (deep sleep after ~10 min: `inactive_to=600000`, `idle_after_inactive_to=600000`, `sensing_to=60000`, `motion_inactive_to=300000`) / Soonest (~3 min, `locating_to=0`). Save originals (empty = delete the key on restore). Add to restore.sh, uninstall.sh, Undo everything.
- Fallback (if no store sticks): on the existing SCREEN_OFF receiver send one job `dozeon` (`dumpsys deviceidle force-idle deep`), on SCREEN_ON `dozeoff` (`unforce`). Skip when charging, in a call, music playing (media session active — Controller already tracks it for the back pill), hotspot on. Two job launches per screen cycle = a real cost: measure it and tell the user before keeping it.
- Settings app (System tab): card "Sleep" with the level picker and the warning "Messages from apps that are not allowed to stay awake can arrive a little later while the phone lies still."
- "Apps allowed to stay awake" list: read `dumpsys deviceidle whitelist` (user entries only) on open; each row has Remove (`dumpsys deviceidle whitelist -pkg`); rows on the never-touch list show a lock; Termux gets a warning (it hosts Claude Code). Removing is reversible (`+pkg`); keep the removed names in `sbmods_wl_removed` for Undo.
- Test: after one night with it on, compare the Sleep report (deep-sleep share, %/h) with tonight's baseline before telling the user it helps.

## 6. Order and versions

| Step | Contents | Version |
|---|---|---|
| 1 | A tips cycle + B name/icon | 3.19.0 (vc 45) |
| 2 | C sleep report + D memory health (D4 only after P0.2) | 3.20.0 (vc 46) |
| 3 | E Sleep sooner + allowed-awake list (after P0.1) | 3.21.0 (vc 47) |

One commit per step on `feature/ram-doze`; install and check on the phone after each; update the Craft tasks in the 2026.11.14 daily note; README features list updated at each step.

## 7. Decisions needed from the user

1. Name: PulseBar (recommended) / TuneBar / BarPilot / keep StatusBar Mods. Cost: none; old name stays in the apk file name and package.
2. Stop treating a full swap as "memory nearly full" (Insights + Swap chip colour)? Recommended yes. Cost: the Deep clean suggestion appears far less often.
3. Build "Sleep sooner" (step 3)? Recommended: yes but default off, and only after the sleep report gives a baseline. Cost: possible late notifications when the phone lies still; expected gain small.
4. Branch from `feature/back-icon-gap` (what the phone runs, not merged to main)? Recommended yes; or merge that branch to main first.

---
## 8. Progress log (2026-11-14, Sonnet)

- Step 0 done: `feature/back-icon-gap` fast-forwarded into `main` (main = e66c082, v3.18.14), branch deleted, NOT pushed. Work is on `feature/ram-doze`.
- Step 1 done: v3.19.0 (vc 45) commit e4a1510, installed. PulseBar name/icon, 22 general tips + conditional ones, round persisted in SystemUI prefs (`tips_seen`, `tip_last`).
  Tested: 40 tips triggered, no repeat inside a round, round wrapped (seen-set back to 1), survived a status bar restart.
- Step 2 done: v3.20.0 (vc 46) commit 23ef49c, installed. Sleep report + memory health on the phone and checked in screenshots.
  - P0.2 RESULT: `am compact full` frees nothing measurable (tried a frozen and a non-frozen cached app: RSS, swap and MemAvailable unchanged) -> "gentle clean" NOT built.
  - P0.3 RESULT: the `mem` job (PSI) answers in ~1 s through the app; no helper change in idle cost (it is a one-off job).
  - Extra: `battreport` was costing 3.6 s CPU per run (existing, every 60 s while the Battery card shows). New version: dump to RAM file + `grep -F` + awk = ~0.5 s even with the new fields. (toybox `grep -E` with alternations took 44 s CPU, never use it here.)
  - Insights no longer treats swap alone as "memory nearly full"; Swap chip/bar colour follows free RAM.
  - Not done on purpose: Insights "app kept the phone awake" item (would need an extra battreport request when the Insights card shows = extra cost).
- Step 3 (Sleep sooner, smart) waits for the P0.1 probe permission.
- Step 3 done: v3.21.0 (vc 47) commit 88d92bf, installed. 
  - P0.1 RESULT: `device_config put device_idle <key>` is honored live, BUT each put applies only that key and resets the others to Samsung's. The legacy single global `device_idle_constants` ("a=1,b=2,...") applies all five at once and deletes cleanly -> used that. The owner's value is saved in /data/adb/sbmods/sbmods_dz.orig first (write it via $(...) then echo; `settings get > file` fails).
  - Levels tested on the phone: 2 (inactive 3 m, sensing 30 s, locating 0), 1 (10 m, 1 m), 0 (restored, orig file removed, owner's own value kept in a second test).
  - Smart: simulated learned stats + a real screen off/on -> level 2 applied; sleep:0 job -> restored; test stats removed from SystemUI prefs.
  - "Intelligent" = Smart mode: per hour of the day, the share of recent screen-offs that lasted an hour or more (>= 70 % over at least 4 observations -> sooner; same for 3 hours -> soonest). Runs only on screen on/off.
  - Helper idle after install: 0 ticks / 30 s.
  - NOT tested: a night of real use (gain unmeasured; expected ~0.1 %/h), Undo everything / uninstall.sh with Sleep sooner on, Apply in the awake-apps dialog (only viewed + cancelled), real reboot.
- Branch state: feature/ram-doze = 88d92bf (3 commits over main e66c082), not merged, not pushed. main itself is also not pushed (5 commits ahead of origin/main).
