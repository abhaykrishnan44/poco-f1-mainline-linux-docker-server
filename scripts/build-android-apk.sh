#!/bin/bash
# Build and sign the POCO DualBoot Switcher Android APK using Android SDK CLI tools.
# Output: local/poco-dualboot-switcher.apk (or path passed as $1)
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/.." && pwd)
OUT_APK=${1:-"$ROOT/local/poco-dualboot-switcher.apk"}
mkdir -p "$(dirname "$OUT_APK")"

SDK_ROOT=${ANDROID_SDK_ROOT:-/opt/homebrew/share/android-commandlinetools}
BUILD_TOOLS=$(ls -d "$SDK_ROOT/build-tools/"* 2>/dev/null | sort -V | tail -n1)
PLATFORM_JAR=$(ls "$SDK_ROOT/platforms/"*/android.jar 2>/dev/null | sort -V | tail -n1)
D8_BIN=$(command -v d8 || echo "$BUILD_TOOLS/d8")

[ -d "$BUILD_TOOLS" ] || { echo "ERROR: build-tools not found under $SDK_ROOT" >&2; exit 1; }
[ -f "$PLATFORM_JAR" ] || { echo "ERROR: android.jar not found under $SDK_ROOT" >&2; exit 1; }
[ -x "$D8_BIN" ] || { echo "ERROR: d8 not found" >&2; exit 1; }

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

mkdir -p "$TMP/classes" "$TMP/dex" "$TMP/gen"

# 1. Link manifest/resources into a base APK with aapt2
"$BUILD_TOOLS/aapt2" link \
    --manifest "$ROOT/android-app/AndroidManifest.xml" \
    -I "$PLATFORM_JAR" \
    --java "$TMP/gen" \
    -o "$TMP/base.apk"

# 2. Compile Java sources (target 1.8 for broad Android compatibility)
javac --release 8 -cp "$PLATFORM_JAR" -d "$TMP/classes" \
    "$ROOT/android-app/src/com/poco/dualboot/MainActivity.java"

# 3. Convert class files to classes.dex with d8
"$D8_BIN" --min-api 26 --lib "$PLATFORM_JAR" --output "$TMP/dex" \
    $(find "$TMP/classes" -name '*.class')

# 4. Add classes.dex to base.apk, zipalign, and sign with a debug/local keystore
cp "$TMP/base.apk" "$TMP/unaligned.apk"
(cd "$TMP/dex" && zip -q -u "$TMP/unaligned.apk" classes.dex)
"$BUILD_TOOLS/zipalign" -f 4 "$TMP/unaligned.apk" "$TMP/aligned.apk"

KEYSTORE="$TMP/debug.keystore"
keytool -genkeypair -v -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias poco -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=POCO DualBoot,O=POCO,C=US" >/dev/null 2>&1

"$BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android \
    --out "$OUT_APK" "$TMP/aligned.apk"
"$BUILD_TOOLS/apksigner" verify "$OUT_APK"

echo "Built & verified APK: $OUT_APK"
shasum -a 256 "$OUT_APK"
