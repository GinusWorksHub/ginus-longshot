#!/bin/bash
# Compilazione senza Gradle: aapt2 + javac + dx + zipalign + apksigner
# Uso: ./build.sh [keystore.jks alias password]
# La password si puo' dare anche con KS_PASS (variabile d'ambiente o file .env, vedi .env.example)
set -e
cd "$(dirname "$0")"
[ -f .env ] && . ./.env
SDK_JAR=${SDK_JAR:-/opt/asdk/android-34.jar}
KS=${1:-${KS_FILE:-mia_keystore.jks}}; ALIAS=${2:-${KS_ALIAS:-longshot}}; PASS=${3:-${KS_PASS:-}}
if [ -z "$PASS" ]; then
  echo "Manca la password del keystore: imposta KS_PASS (vedi .env.example) oppure passala come terzo argomento." >&2
  exit 1
fi
SRC=app/src/main
B=build
rm -rf $B && mkdir -p $B/gen $B/classes
aapt2 compile --dir $SRC/res -o $B/res.zip
aapt2 link -o $B/base.apk -I "$SDK_JAR" --manifest $SRC/AndroidManifest.xml --java $B/gen \
  --min-sdk-version 30 --target-sdk-version 34 $B/res.zip --auto-add-overlay
javac -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath "$SDK_JAR" -d $B/classes \
  $(find $SRC/java $B/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=$B/classes.dex $B/classes
cp $B/base.apk $B/unsigned.apk
(cd $B && zip -q -j unsigned.apk classes.dex)
zipalign -f -p 4 $B/unsigned.apk $B/aligned.apk
if [ ! -f "$KS" ]; then
  keytool -genkeypair -keystore "$KS" -alias "$ALIAS" -storepass "$PASS" -keypass "$PASS" \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=GinusWorks, O=GinusWorks, C=IT"
fi
apksigner sign --ks "$KS" --ks-key-alias "$ALIAS" --ks-pass pass:"$PASS" --key-pass pass:"$PASS" \
  --out $B/GinusLongShot.apk $B/aligned.apk
apksigner verify --print-certs $B/GinusLongShot.apk | head -3
ls -la $B/GinusLongShot.apk
