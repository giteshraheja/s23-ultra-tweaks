#!/data/data/com.termux/files/usr/bin/bash
# Builds out/PokePet.apk. Sprites are downloaded from PokeAPI/sprites on the first build (not committed).
set -euo pipefail
cd "$(dirname "$0")"
SDK=${POKEPET_SDK:-$HOME/work/nbnews/sdk/android.jar}; B=build; rm -rf "$B"; mkdir -p "$B"/{classes,dex} out app/assets/sprites app/res/drawable-nodpi
DEX=$(grep -oE '^ +[0-9, ]+,?$' app/src/dev/gitesh/pokepet/Pets.java | tr -c '0-9\n' ' ' | tr ' ' '\n' | grep -E '^[0-9]+$' | sort -un)
BASE=https://raw.githubusercontent.com/PokeAPI/sprites/master/sprites/pokemon
for n in $DEX; do
  f=app/assets/sprites/$n.gif
  [ -s "$f" ] || curl -sfL --retry 2 -o "$f" "$BASE/other/showdown/$n.gif" || curl -sfL --retry 2 -o "$f" "$BASE/other/home/$n.png" || { rm -f "$f"; echo "no sprite $n"; }
done
mkdir -p app/assets/cries
for n in $DEX; do
  f=app/assets/cries/$n.ogg
  [ -s "$f" ] || curl -sfL --retry 2 -o "$f" "https://raw.githubusercontent.com/PokeAPI/cries/main/cries/pokemon/latest/$n.ogg" || { rm -f "$f"; echo "no cry $n"; }
done
[ -s app/res/drawable-nodpi/ic_launcher.png ] || curl -sfL -o app/res/drawable-nodpi/ic_launcher.png "$BASE/25.png"
mkdir -p "$B/gen"; aapt package -f -m -J "$B/gen" -M app/AndroidManifest.xml -S app/res -I "$SDK"
javac -Xlint:-options --release 11 -encoding UTF-8 -cp "$SDK" -d "$B/classes" $(find app/src "$B/gen" -name '*.java') > "$B/javac.log" 2>&1 \
  || { grep -v 'deprecated\|Recompile' "$B/javac.log"; exit 1; }
d8 --release --min-api 34 --lib "$SDK" --output "$B/dex" $(find "$B/classes" -name '*.class')
aapt package -f -M app/AndroidManifest.xml -S app/res -A app/assets -0 gif -0 ogg -I "$SDK" -F "$B/unsigned.apk"
(cd "$B/dex" && zip -q -j ../unsigned.apk classes.dex)
zipalign -f -p 4 "$B/unsigned.apk" "$B/aligned.apk"
K=$HOME/.pokepet-keys; mkdir -p "$K"
[ -f "$K/pass.txt" ] || head -c 18 /dev/urandom | base64 > "$K/pass.txt"
export KS_PASS="$(head -n1 "$K/pass.txt")"
[ -f "$K/pokepet.jks" ] || keytool -genkeypair -keystore "$K/pokepet.jks" -storepass "$KS_PASS" -keypass "$KS_PASS" \
  -alias pokepet -keyalg RSA -keysize 2048 -validity 36500 -dname "CN=PokePet" >/dev/null 2>&1
apksigner sign --ks "$K/pokepet.jks" --ks-pass env:KS_PASS --key-pass env:KS_PASS --out out/PokePet.apk "$B/aligned.apk"
apksigner verify out/PokePet.apk && ls -la out/PokePet.apk
