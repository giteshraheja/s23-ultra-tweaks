# PulseBar health round 2 (DONE 2026-11-14: built as v3.27.0 vc 60, commit on feature/health-fixes; item 7 needed no change; item 9 on-screen check still open)

Written 2026-11-14. Base: `feature/health-fixes` 5da3e35 = v3.26.6 (vc 59), installed, not merged, not pushed. Next version >= 60.
Rule: battery first; no new timers; one install at the end; no UI flips while the user is in another app.

## A. Same kind as "Power saving with limit" (options / behaviour that disagree)

1. **Power saving fights you during a limit.** Since 3.26.6 a CPU limit always turns power saving on. `sbmods_cpud.sh:410` re-checks every 10 s, so switching power saving off by hand during a limit turns it back on.
   Fix: once we turned it on (`ps.set`), never turn it on a second time in the same limit; a manual "off" is respected until the limit ends.
2. **"Full speed now" differs between the two places.** Panel (`PanelCards.java:546`) clears CPU, GPU, cool-down AND parked cores. Settings app (`SettingsActivity.java:1463`) leaves cores parked.
   Fix: one shared list (Global/Helper constant) used by both, plus Smart.java:376 and SettingsActivity.java:2228.
3. **Three parts switch power saving** (helper limit, "Maximum saving while the screen is off", the panel card). Edge: a limit ends while the screen is off -> power saving goes off although screen-off saving wants it on.
   Fix: when the helper is about to switch it off and the screen is off with `sbmods_off_max=1`, hand ownership over (`sbmods_off_ps=1`) instead of switching off.

## B. Same kind as the stale version / stale undo script

4. **Helper stays old after an update** until the settings app is opened (no `MY_PACKAGE_REPLACED` receiver; I had to refresh it by hand twice today).
   Fix: BootReceiver also listens for `MY_PACKAGE_REPLACED` and calls `Helper.start` if the helper is on and `!isCurrent`. Runs once per update, no battery cost.
5. **Stale help text**: `SettingsActivity.java:1446` says the helper "checks once a second"; it now sleeps until a setting changes.
6. **README version is typed by hand** (was already stale once). Fix: `build.sh` stops with a message if README and manifest versions differ.
7. **Three lists of "never touch" apps for deep sleep** (`SettingsActivity.awakeLocked`, `sbmods_lib.sh wlok`, `SysWhitelist.java`). Compare them; if they differ, make the app list a superset of the script's and note it in both.

## C. Battery (same kind as the slow lookup)

8. **Lookup list carries big values it never needs** (`sbmods_wl_sys` 1.5 KB, `sbmods_keep`, `sbmods_batt`, `sbmods_top`). Fix: the `grep` at `sbmods_cpud.sh:320` drops those lines (read with `settings get` only by the job that needs them). Measure before/after with a limit on (now 24 ticks / 40 s).

## D. Not code: things nobody has seen on screen yet

9. One 5-minute session when the phone is free (user tells me when): Overview "Power saving · x" label, version text in settings, Smoothness card picker, animation slider, setup guide steps 2-5, battery advice card.

## Order and effort
A1, A2, B4, B5, B6 (small, safe) -> C8 (measure) -> A3, B7 (need care) -> one build (v3.27.0, vc 60), one install, D9, then ask about merging.
Main agent only, no sub-agents.
