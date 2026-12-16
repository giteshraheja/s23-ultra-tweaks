#!/system/bin/sh
# Re-applies this phone's default settings. Idempotent; run as root AFTER the apps/modules are installed:
#   su -c sh scripts/restore-defaults.sh        (add "check" to only print what differs)
# Battery first: everything here removes wakeups or keeps debug things off.
MODE=${1:-apply}
say() { echo "[$1] $2"; }
want() {  # want <desc> <current> <wanted> <cmd...>
  d=$1; cur=$2; w=$3; shift 3
  if [ "$cur" = "$w" ]; then say ok "$d = $w"
  elif [ "$MODE" = check ]; then say DIFF "$d: $cur -> $w"
  else "$@" && say set "$d: $cur -> $w"; fi
}

# --- Android settings ---
want "Wi-Fi scanning for location (wifi_scan_always_enabled)" "$(settings get global wifi_scan_always_enabled)" 0 \
  settings put global wifi_scan_always_enabled 0
want "Now Nudge (now_nudge_setting)" "$(settings get global now_nudge_setting)" 0 settings put global now_nudge_setting 0
# ADB over TCP holds a Wi-Fi multicast lock 24/7 (~half of idle wakes). android-control turns it on per task.
want "ADB TCP port" "$(getprop service.adb.tcp.port)" "-1" sh -c 'setprop service.adb.tcp.port -1; stop adbd; start adbd'
# Dual-stack Wi-Fi: let the Wi-Fi chip skip up to 9 beacons with the screen off (Android default 2). Read at Wi-Fi start.
want "Wi-Fi DTIM cap, dual-stack" "$(device_config get connectivity ipclient_dual_stack_max_dtim_multiplier)" 9 \
  device_config put connectivity ipclient_dual_stack_max_dtim_multiplier 9
# Developer options > "Live notifications for all apps": lets PokePet (apps/pokepet) show reply text as a status bar chip.
want "Live notifications for all apps (enable_notification_nowbar_test)" "$(settings get secure enable_notification_nowbar_test)" 1 \
  settings put secure enable_notification_nowbar_test 1
# Samsung telemetry: nightly jobs, nothing the owner uses
for p in com.sec.android.diagmonagent com.samsung.android.dqagent com.samsung.android.knox.analytics.uploader; do
  want "$p disabled" "$(pm list packages -d | grep -qx "package:$p" && echo y || echo n)" y pm disable-user --user 0 $p
done
say info "by hand: Galaxy Store in Battery > Background usage limits > Deep sleeping apps; Play Store > Settings > Network > Auto-update apps: Don't"

# --- S23 Ultra Tweaks (Magisk/KSU module s23_ultra_tweaks) ---
V=/data/adb/s23tweaks
if [ -d /data/adb/modules/s23_ultra_tweaks ]; then
  mkdir -p $V
  want "s23tweaks recorder off ($V/no-recorder)" "$([ -e $V/no-recorder ] && echo y || echo n)" y touch $V/no-recorder
  want "s23tweaks autostart" "$([ -e $V/autostart ] && echo y || echo n)" y touch $V/autostart
  PICKS="airdrop wifi7 wifi7icon hotspot6g logvideo camextras camerahdr hdr2023 tenbit wideflash prowbtint zoomrocker videosoftening afcontrol aelimit slowmoaf extstorage anamorphic profps uhd60lenses display vulkan weather chargewatts galaxyai highlights audioeraser settingssearch callscreen bargein battery features wearretry nronly natroam"
  if [ -s $V/choices ]; then say ok "s23tweaks picks exist (not overwritten)"
  else say TODO "no picks yet: open the module page, or: sh /data/adb/modules/s23_ultra_tweaks/tweaks.sh apply \"$PICKS\""; fi
else say TODO "S23 Ultra Tweaks not installed"; fi

# --- Vector (LSPosed) modules: enabled state + scope ---
C=/data/adb/lspd/cli
lsp() {  # lsp <pkg> enable|disable <scope...>
  p=$1; st=$2; shift 2
  pm path $p >/dev/null 2>&1 || { say TODO "$p not installed"; return; }
  [ "$MODE" = check ] && { say info "$p should be $st, scope: $*"; return; }
  $C scope set $p "$@" >/dev/null && $C modules $st $p >/dev/null && say set "$p $st, scope: $*"
}
if [ -x $C ]; then
  lsp dev.gitesh.sbmods enable com.android.systemui/0 com.sec.android.app.launcher/0 system/0
  lsp dev.gitesh.nbnews enable com.samsung.android.smartsuggestions/0 com.samsung.android.wallpaper.live/0 system/0
  lsp io.github.lsposed.disableflagsecure enable com.android.systemui/0 system/0
  lsp dev.gitesh.quietwake enable system/0
  lsp dev.gitesh.qsloc enable com.samsung.android.app.sharelive/0
  # debug-only: keep installed but DISABLED (zero battery). Enable only while chasing AirDrop trouble.
  lsp dev.gitesh.adbg disable com.google.android.gms/0 com.google.android.mosey/0 com.samsung.android.app.sharelive/0
  lsp dev.gitesh.moseyfix disable com.google.android.mosey/0
  say info "modules take effect after a reboot"
else say TODO "Vector (zygisk_vector) not installed"; fi
