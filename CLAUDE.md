# my-phone branch: Claude, read this first

This branch (orphan, in the user's fork giteshraheja/s23-ultra-tweaks) holds the user's own phone setup:
LSPosed modules, scripts and the default settings. `main` of the same fork mirrors upstream
dtechterminal/s23-ultra-tweaks. The repo is PUBLIC: never commit keys, ICCIDs, phone numbers, tokens or Claude memory.

When the user points you at this repo on a new/reset phone, follow [SETUP.md](SETUP.md) top to bottom,
ask before every outward or irreversible step, and finish with `su -c sh scripts/restore-defaults.sh check`.

Layout and rules:
- `lsposed/<module>`: own Vector/LSPosed modules, each built by `bash build.sh` (Termux). `~/work/<module>` is a symlink to here.
- `scripts/restore-defaults.sh`: the one place for default settings. Add a line there whenever a new default is decided.
- `claude/`: the android-control skill (copy to `~/.claude/skills/android-control/SKILL.md`).
- StatusBar Mods lives in its own repo (giteshraheja/Goodies-Mod-Lsposed, clone to /sdcard/StatusBarMods).
- Updating from upstream: `git fetch upstream && git checkout main && git merge --ff-only upstream/main && git push origin main`.
  Own changes to the tweaks go on `feature/*` branches cut from `upstream/main`, never on main.
