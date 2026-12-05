#!/system/bin/sh
# Records one AirDrop attempt: ADBG hook lines, Mosey/netd errors, and Wi-Fi Aware network snapshots.
# Run as root, detached:  nsenter -t 1 -m -- setsid sh capture.sh [seconds] </dev/null >/dev/null 2>&1 &
S=${1:-120}
OUT=/sdcard/Download/airdrop-debug-$(date +%Y%m%d-%H%M%S).txt
T=/data/local/tmp/adbg-cap; mkdir -p $T; rm -f $T/*
snap() {
  echo "== $(date +%T) aware networks / netd mosey0"
  dumpsys connectivity | grep -E "NetworkAgentInfo\{network\{[0-9]+\}.*WIFI_AWARE" | sed -E 's/  handle.*created=/ created=/; s/ Score.*//'
  dumpsys connectivity | grep -E "REQUEST id=[0-9]+.*WIFI_AWARE.*mosey" | sed -E 's/.*(REQUEST id=[0-9]+).*/  \1/' | sort -u
  dumpsys netd | grep -E "PHYSICAL mosey0|NetId: .*mosey|networkAddInterface\([0-9]+, mosey0\)" | tail -4
}
logcat -c
logcat -v time -s ADBG:V Mosey.A:V mosey_server:V mosey_daemon:V Netd:V > $T/log &
L=$!
end=$(( $(date +%s) + S ))
while [ $(date +%s) -lt $end ]; do snap >> $T/snap; sleep 5; done
kill $L
logcat -d -v time | grep -E "ConnectivityService.*(mosey|WIFI_AWARE)|NetdWrapper.*mosey" >> $T/cs
{
  echo "airdrop-debug capture $(date) ${S}s"
  echo "summary:"
  echo "  ENETUNREACH connects: $(grep -c ENETUNREACH $T/log)"
  echo "  netd 'already assigned': $(grep -c 'already assigned' $T/log)"
  echo "  Mosey requestNetwork: $(grep -c '\[com.google.android.mosey\] requestNetwork' $T/log)  unregister: $(grep -c '\[com.google.android.mosey\] unregisterNetworkCallback' $T/log)"
  echo "  last Mosey open list: $(grep '\[com.google.android.mosey\]   open=' $T/log | tail -1 | sed 's/.*open=/open=/')"
  echo; echo "===== snapshots"; cat $T/snap
  echo; echo "===== ConnectivityService"; cat $T/cs
  echo; echo "===== log"; cat $T/log
} > $OUT
echo "$OUT" > $T/done
