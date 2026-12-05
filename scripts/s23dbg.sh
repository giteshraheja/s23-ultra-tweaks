#!/system/bin/sh
# s23dbg.sh: record one S23 Ultra Tweaks apply, so a crash after its framework restart can be traced
# to the module (upstream code) or to one of our own mounts (sbheight, magic_mount_rs, LSPosed modules).
# Run as root:  su -c 'sh s23dbg.sh run'    (applies the saved picks once, with recording)
#               su -c 'sh s23dbg.sh snap'   (one snapshot only, no apply)
# Output: /data/adb/s23dbg/<time>/ (kept across the reboot a crash causes). Costs nothing when not running:
# no service, no boot hook; the recorder stops by itself 3 minutes after the apply starts.
OUT=/data/adb/s23dbg/$(date +%Y%m%d-%H%M%S); mkdir -p "$OUT"
M=/data/adb/modules/s23_ultra_tweaks; V=/data/adb/s23tweaks

snap() {  # $1 = label. What init, zygote and system_server each see: mounts, overlay dir, apex, key files.
  d="$OUT/$1"; mkdir -p "$d"
  for p in 1 $(pidof zygote64) $(pidof system_server); do
    n=$(cat /proc/$p/comm 2>/dev/null) || continue
    cat /proc/$p/mountinfo > "$d/mountinfo.$n.$p" 2>/dev/null
    nsenter -t $p -m -- sh -c '
      echo "## /product/overlay"; ls -la /product/overlay | grep -iE "ExtServices|SbHeight|total"
      echo "## /apex/com.android.art/lib64/libnativeloader.so"; ls -la /apex/com.android.art/lib64/libnativeloader.so
      echo "## /apex (count)"; ls /apex | wc -l
      echo "## /system/priv-app (count)"; ls /system/priv-app | wc -l
      echo "## /system/etc/permissions (count)"; ls /system/etc/permissions | wc -l' > "$d/view.$n.$p" 2>&1
  done
  cmd overlay list </dev/null 2>&1 | cat > "$d/overlays.txt"  # pipe: system_server may not write to /data/adb files
  getprop > "$d/props.txt"
}

case "$1" in
snap) snap now; echo "$OUT" ;;
run)
  {
    echo "start $(date)"; echo "modules:"; for m in /data/adb/modules/*; do
      printf '  %s %s%s\n' "${m##*/}" "$(sed -n 's/^version=//p' $m/module.prop)" "$([ -f $m/disable ] && echo ' (disabled)')"; done
    echo "picks: $(cat $V/choices)"
  } > "$OUT/info.txt"
  snap 0-before
  mv $V/tweaks.log "$OUT/tweaks.log.prev" 2>/dev/null   # so the watcher only sees this apply's log
  logcat -c 2>/dev/null
  # Full log (all buffers) into files that survive a reboot; 8 x 4 MB max.
  logcat -b all -v threadtime -f "$OUT/logcat.txt" -r 4096 -n 8 &
  LC=$!
  # Snapshot when the framework restart starts, then every 2 s while zygote comes back (up to 40 s).
  (
    n=0; until grep -q "restarting the Android framework" $V/tweaks.log 2>/dev/null; do
      sleep 1; n=$((n+1)); [ $n -gt 170 ] && exit 0; done
    snap 1-restart
    i=0; while [ $i -lt 20 ]; do sleep 2; i=$((i+1)); snap "2-after-$(printf %02d $i)"; done
  ) &
  ( sleep 180; kill $LC 2>/dev/null ) &
  # stdout/stderr to /dev/null, like the module's own service.sh: the apply's `cmd` calls hand their
  # fds to system_server, which SELinux won't let write to a /data/adb file (Failed transaction).
  sh $M/tweaks.sh apply "$(cat $V/choices)" </dev/null >/dev/null 2>&1
  echo "apply rc=$? $(date)" >> "$OUT/info.txt"
  cp $V/tweaks.log "$OUT/tweaks.log" ;;
*) echo "usage: s23dbg.sh run|snap" ;;
esac
