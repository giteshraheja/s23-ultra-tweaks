#!/data/data/com.termux/files/usr/bin/bash
# Builds out/AirDropDebug.apk (debug key in ~/.adbg-keys, made on first run).
set -euo pipefail
cd "$(dirname "$0")"
SDK=sdk/android.jar; B=build; rm -rf "$B"; mkdir -p "$B"/{stubs,classes,dex} out
javac -nowarn --release 11 -cp "$SDK" -d "$B/stubs" $(find stubs -name '*.java') 2>&1 | grep -v 'warning: \[options\]' || true
javac -Xlint:-options --release 11 -encoding UTF-8 -cp "$SDK:$B/stubs" -d "$B/classes" $(find app/src -name '*.java')
d8 --release --min-api 34 --lib "$SDK" --classpath "$B/stubs" --output "$B/dex" $(find "$B/classes" -name '*.class')
aapt package -f -M app/AndroidManifest.xml -S app/res -A app/assets -I "$SDK" -F "$B/unsigned.apk"
(cd "$B/dex" && zip -q -j ../unsigned.apk classes.dex)
zipalign -f -p 4 "$B/unsigned.apk" "$B/aligned.apk"
K=$HOME/.adbg-keys; mkdir -p "$K"
[ -f "$K/pass.txt" ] || head -c 18 /dev/urandom | base64 > "$K/pass.txt"
export KS_PASS="$(head -n1 "$K/pass.txt")"
[ -f "$K/adbg.jks" ] || keytool -genkeypair -keystore "$K/adbg.jks" -storepass "$KS_PASS" -keypass "$KS_PASS" \
  -alias adbg -keyalg RSA -keysize 2048 -validity 36500 -dname "CN=AirDrop Debug" >/dev/null 2>&1
apksigner sign --ks "$K/adbg.jks" --ks-pass env:KS_PASS --key-pass env:KS_PASS --out out/AirDropDebug.apk "$B/aligned.apk"
apksigner verify out/AirDropDebug.apk && ls -la out/AirDropDebug.apk
