#!/usr/bin/env bash
# Builds NEXUS without Gradle inside a Docker image with JDK 17 and Android SDK 34 (tools/Dockerfile).
# First time: docker build -t nexus-android-build tools/
# Usage: tools/build.sh   ->  out/nexus.apk, signed with $NEXUS_KS_DIR/nexus.keystore (created on first run)
set -euo pipefail
P="$(cd "$(dirname "$0")/.." && pwd)"
KS_DIR="${NEXUS_KS_DIR:-$HOME/.local/share/nexus-tv}"
IMAGE="${NEXUS_BUILD_IMAGE:-nexus-android-build}"
mkdir -p "$KS_DIR" "$P/out"
VC="${VERSION_CODE:-$(date +%y%m%d%H)}"
docker run --rm -u "$(id -u):$(id -g)" -v "$P:/w" -v "$KS_DIR:/ks" -e VC="$VC" "$IMAGE" bash -euo pipefail -c '
BT=/opt/android-sdk/build-tools/34.0.0; JAR=/opt/android-sdk/platforms/android-34/android.jar
cd /w; rm -rf build; mkdir -p build/res build/gen build/classes build/dex
if [ ! -f /ks/nexus.keystore ]; then
  PW=$(head -c 24 /dev/urandom | base64 | tr -dc A-Za-z0-9 | head -c 20); printf "%s" "$PW" > /ks/pass; chmod 600 /ks/pass
  keytool -genkeypair -keystore /ks/nexus.keystore -alias nexus -keyalg RSA -keysize 2048 -validity 10000 -storepass "$PW" -keypass "$PW" -dname "CN=NEXUS TV Home" >/dev/null 2>&1
fi
$BT/aapt2 compile --dir res -o build/res/res.zip
$BT/aapt2 link -I $JAR --manifest AndroidManifest.xml -o build/base.apk --java build/gen \
  --min-sdk-version 26 --target-sdk-version 34 --version-code $VC --version-name 1.0.$VC build/res/res.zip
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath $JAR:$BT/core-lambda-stubs.jar -d build/classes $(find src build/gen -name "*.java")
$BT/d8 --release --min-api 26 --lib $JAR --output build/dex $(find build/classes -name "*.class")
cd build/dex && jar uf ../base.apk classes.dex && cd ../..
export NPW=$(cat /ks/pass)
$BT/zipalign -f -p 4 build/base.apk build/aligned.apk
$BT/apksigner sign --ks /ks/nexus.keystore --ks-key-alias nexus --ks-pass env:NPW --key-pass env:NPW --out out/nexus.apk build/aligned.apk
$BT/apksigner verify out/nexus.apk && echo BUILD_OK
'
ls -la "$P/out/nexus.apk"
