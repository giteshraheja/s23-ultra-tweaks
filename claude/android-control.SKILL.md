---
name: android-control
description: Operate the Android phone Claude Code is running on (Termux) by looking at the screen and tapping/typing via adb. Use when the user asks to open an app, tap, type, read the screen, change a setting, or otherwise "use the phone". Claude is the brain; no separate model key is needed.
---

# Android control (Claude Code as the operator)

Drive the phone yourself with adb in an observe -> act -> verify loop.

## Prerequisites (verified working on this phone)
- ADB over TCP is off by default (battery: while it is on, Android advertises ADB via mDNS and holds a Wi-Fi multicast lock, so every mDNS packet on the LAN wakes the phone; measured 2026-12-04: ~30% of idle wakes). At the start of a phone task switch it on: `su -c "setprop service.adb.tcp.port 5555; stop adbd; start adbd"` then `adb connect localhost:5555`. `adb devices` must then list `localhost:5555` as `device`. (Termux's adb key is already authorized.)
- Screen is 720x1544. Termux's own keyboard/UI may be in the foreground; to return: `adb shell am start -n com.termux/.app.TermuxActivity`.
- Run `termux-wake-lock` for long tasks, and `termux-wake-unlock` as soon as they end (a held wake lock keeps the phone from sleeping).

## Observe (pick the cheapest that works)
1. UI tree via adb: `adb shell uiautomator dump /sdcard/ui.xml >/dev/null && adb shell cat /sdcard/ui.xml` — find the element's `bounds="[x1,y1][x2,y2]"` and tap its center. Prefer this: it is text, cheap and exact.
2. Screenshot only when the UI tree is not enough (games, canvas, images): `adb exec-out screencap -p > $TMPDIR/s.png`, then Read the PNG.

## Act
- Tap: `adb shell input tap X Y`
- Swipe/scroll: `adb shell input swipe X1 Y1 X2 Y2 300`
- Type: `adb shell input text 'hello%sworld'` (spaces are `%s`; no non-ASCII)
- Keys: `adb shell input keyevent 3` (home), `4` (back), `66` (enter), `187` (recents)
- Launch app: `adb shell monkey -p PACKAGE -c android.intent.category.LAUNCHER 1`; find packages with `adb shell pm list packages | grep NAME`
- Open URL/intent: `adb shell am start -a android.intent.action.VIEW -d URL`

## Rules
- Re-observe after every action (or short sequence); never assume a tap worked. Wait ~1s for animations (`sleep 1`).
- Dynamic first: use UI-tree bounds, fall back to screenshot coordinates only if needed.
- Ask before anything irreversible or outward-facing: sending messages/emails, purchases, deleting data, changing passwords, granting permissions, factory settings.
- Don't read out or retype passwords/OTPs/personal data beyond what the task needs.
- When done, state what you saw on screen as evidence, not just that you tapped.
- When the phone task is finished, switch ADB over TCP off again: `adb disconnect localhost:5555; adb kill-server; su -c "setprop service.adb.tcp.port -1; stop adbd; start adbd"`.
