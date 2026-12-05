#!/system/bin/sh
# soft reboot with a fresh Vector daemon, enable NSHOOK, re-apply airdrop. Log: /data/local/tmp/softreboot.log
L=/data/local/tmp/softreboot.log; exec >$L 2>&1; set -x
VM=/data/adb/modules/zygisk_vector; C=/data/adb/lspd/cli
# 1. fresh Vector daemon (the old one lost system_server at 10:06)
kill $(pidof vectord); sleep 2
cd $VM && unshare --propagation slave -m $VM/daemon --system-server-max-retry=3 &
sleep 8
# 2. enable the log-only hook, Play services only
$C modules enable x.nshook; $C scope set x.nshook com.google.android.gms/0; $C scope ls x.nshook
# 3. soft reboot
old=$(pidof system_server); setprop ctl.restart zygote
sleep 20; n=0; while { [ "$(pidof system_server)" = "$old" ] || [ "$(getprop init.svc.bootanim)" != stopped ]; } && [ $n -lt 90 ]; do sleep 2; n=$((n+1)); done; sleep 25
$C status
grep -a "inject\|Failed" /data/adb/lspd/log/verbose_*.log | tail -5
# 4. AirDrop only (restarts Play services, not the framework)
sh /data/adb/modules/s23_ultra_tweaks/tweaks.sh apply airdrop
sleep 15; logcat -d -s NSHOOK
echo DONE
