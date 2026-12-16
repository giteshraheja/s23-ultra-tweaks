# New phone setup (Galaxy S23 Ultra, SM-S918B)

Reference phone (2026-12-05): S918BXXUAGZIF, Android 17 / One UI 8.5, KernelSU + Zygisk Next + Vector.

## 1. Root stack (manual, user)
1. Unlock bootloader, root with KernelSU.
2. KernelSU modules: **Zygisk Next**, **Vector** (LSPosed fork, `zygisk_vector`), **Magic Mount-rs**, **bindhosts**,
   **S23 Ultra Tweaks** (latest release of this fork's `main` / upstream), optional CRecord Evolution.
3. Reboot.

## 2. Termux + tools
```sh
pkg install git gh openjdk-17 d8 aapt aapt2 apksigner android-tools python
gh auth login
mkdir -p ~/work && cd ~/work
git clone https://github.com/giteshraheja/s23-ultra-tweaks && cd s23-ultra-tweaks
git remote add upstream https://github.com/dtechterminal/s23-ultra-tweaks
git worktree add ../my-phone my-phone
cd .. && for m in nbnews airdrop-debug mosey-fix qsloc; do ln -s ~/work/my-phone/lsposed/$m ~/work/$m; done
mkdir -p ~/.local/bin && ln -sf ~/work/my-phone/scripts/ph ~/.local/bin/ph   # phone shortcuts: run "ph" for the list
git clone https://github.com/giteshraheja/Goodies-Mod-Lsposed /sdcard/StatusBarMods
```
ADB to itself (for the android-control skill): `su -c "setprop service.adb.tcp.port 5555; stop adbd; start adbd"`,
`adb connect localhost:5555`, accept the prompt once. Turn TCP off again after (battery).

## 3. Build + install own modules
Each module needs `sdk/android.jar` (Android 35 platform jar, gitignored; the same file as StatusBar Mods'
`sdk-dl/android-35/android.jar`, md5 3d3a962caad5b8ee4560183126b10afa). Copy it into `lsposed/<m>/sdk/`.

| Module | Package | State | Scope | What |
|---|---|---|---|---|
| nbnews | dev.gitesh.nbnews | enabled | smartsuggestions, wallpaper.live, system | Now Brief 7.4 News card (no global AI_VERSION 20271: it crashed the phone), weather effect on AOD, PCC allow, AI notification summary off |
| airdrop-debug | dev.gitesh.adbg | **disabled** | gms, mosey, sharelive | log-only AirDrop debug; enable only while debugging |
| mosey-fix | dev.gitesh.moseyfix | **disabled** | mosey | old Mosey workaround |
| qsloc | dev.gitesh.qsloc | enabled | sharelive | Quick Share opens: Location on if off (AirDrop needs it for the Wi-Fi country code); left: back off once no transfer runs |

`bash ~/work/nbnews/build.sh` -> `out/NowBriefNews.apk`, then `su -c pm install -r <apk>`.
Signing keys live in `~/.<module>-keys` (and `~/.sbmods-keys`), never in git. A new key means uninstalling the
old APK first; back the key folders up privately if you want in-place updates across phones.

Third-party Vector modules in use: com.HeheJuice.OneUISettingsHook, com.htetz.monopatch, com.s23.enhancements,
eu.hxreborn.amznkiller, eu.hxreborn.discoveradsfilter, io.github.li_yifei.chromeautofillbridge,
io.github.lsposed.disableflagsecure, org.matrix.chromext, top.ltfan.notdeveloper (ps.reso.instaeclipse disabled).

## 4. S23 Ultra Tweaks picks
Open the module page and pick (or let `restore-defaults.sh` print the apply command):
`airdrop wifi7 wifi7icon hotspot6g logvideo camextras camerahdr hdr2023 tenbit wideflash prowbtint zoomrocker
videosoftening afcontrol aelimit slowmoaf extstorage anamorphic profps uhd60lenses display vulkan weather chargewatts
galaxyai highlights audioeraser settingssearch callscreen bargein battery features wearretry nronly natroam`.
Now Brief: sideload 7.4+ only together with nbnews; give Top news consent.

## 5. Defaults (battery first)
`su -c sh ~/work/my-phone/scripts/restore-defaults.sh` (run `... check` first). It sets:
- Location Wi-Fi scanning off, Now Nudge off, ADB TCP off (multicast lock = ~half of idle wakeups).
- S23 Ultra Tweaks recorder off (`/data/adb/s23tweaks/no-recorder`), autostart on.
- Vector modules on/off + scopes from the table above.
Not automated (ask the user): keep Orient Electric app unrestricted (needs its notifications); Teams background
restriction, Find My Device network, LTE when away were offered, not applied.

## 6. Claude Code
- PokéPet (floating Pokémon that reacts to Claude replies): `bash apps/pokepet/build.sh`, install `apps/pokepet/out/PokePet.apk`,
  open it > Setup > "Grant all (root)", then `ln -s ~/work/my-phone/apps/pokepet/hook/pokepet-hook $PREFIX/bin/ && pokepet-hook install`.
  Details: [apps/pokepet/README.md](apps/pokepet/README.md).
- `~/.claude/CLAUDE.md`: the Craft pointer (Craft doc "Claude" holds all instructions/state) + the phone-control section.
- `cp claude/android-control.SKILL.md ~/.claude/skills/android-control/SKILL.md`.
- StatusBar Mods: build in /sdcard/StatusBarMods (`bash build.sh`), install, restart SystemUI + launcher.
