#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK_DIR="${ANDROID_HOME:-/home/spark/android-sdk}"
BUILD_TOOLS="$SDK_DIR/build-tools/android-15"
PLATFORM="$SDK_DIR/platforms/android-35/android.jar"
KOTLINC="${KOTLINC:-/home/spark/kotlinc/bin/kotlinc}"
KOTLIN_STDLIB="$(dirname "$KOTLINC")/../lib/kotlin-stdlib.jar"

OUT_DIR="$SCRIPT_DIR/build"
GEN_DIR="$OUT_DIR/gen"
RES_DIR="$OUT_DIR/res_compiled"
CLASSES_DIR="$OUT_DIR/classes"
DEX_DIR="$OUT_DIR/dex"
APP_DIR="$SCRIPT_DIR/app/src/main"
APK_UNSIGNED="$OUT_DIR/unsigned.apk"
APK_ALIGNED="$OUT_DIR/aligned.apk"
APK_SIGNED="$OUT_DIR/NothingQuickSwipe.apk"
KEYSTORE="$OUT_DIR/quickswipe-debug.keystore"

rm -rf "$OUT_DIR"
mkdir -p "$GEN_DIR" "$RES_DIR" "$CLASSES_DIR" "$DEX_DIR"

echo "[1/6] Compiling resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$APP_DIR/res" -o "$RES_DIR/resources.zip"

echo "[2/6] Linking resources and generating R.java..."
"$BUILD_TOOLS/aapt2" link \
  -o "$APK_UNSIGNED" \
  -I "$PLATFORM" \
  --manifest "$APP_DIR/AndroidManifest.xml" \
  --java "$GEN_DIR" \
  --min-sdk-version 28 \
  --target-sdk-version 35 \
  --version-code 1 \
  --version-name 1.0 \
  "$RES_DIR/resources.zip"

echo "[3/6] Compiling R.java and Kotlin sources..."
javac -source 17 -target 17 -cp "$PLATFORM" -d "$CLASSES_DIR" \
  "$GEN_DIR/com/nothing/quickswipe/R.java"

"$KOTLINC" \
  -jvm-target 17 \
  -cp "$PLATFORM:$CLASSES_DIR" \
  -d "$CLASSES_DIR" \
  "$APP_DIR/java/com/nothing/quickswipe/"*.kt

echo "[4/6] Dexing bytecode with d8..."
"$BUILD_TOOLS/d8" \
  --min-api 28 \
  --lib "$PLATFORM" \
  --output "$DEX_DIR" \
  $(find "$CLASSES_DIR" -name "*.class") \
  "$KOTLIN_STDLIB"

echo "[5/6] Packaging classes.dex and aligning APK..."
python3 - "$APK_UNSIGNED" "$DEX_DIR" << 'PYEOF'
import sys, os, zipfile, glob
apk_path, dex_dir = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(apk_path, 'a', compression=zipfile.ZIP_DEFLATED) as zf:
    for dex in sorted(glob.glob(os.path.join(dex_dir, 'classes*.dex'))):
        zf.write(dex, arcname=os.path.basename(dex))
PYEOF
"$BUILD_TOOLS/zipalign" -f -p 4 "$APK_UNSIGNED" "$APK_ALIGNED"

echo "[6/6] Signing APK..."
keytool -genkeypair -v \
  -keystore "$KEYSTORE" \
  -alias quickswipe \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storepass android \
  -keypass android \
  -dname "CN=QuickSwipe,O=Nothing,C=US" >/dev/null 2>&1

"$BUILD_TOOLS/apksigner" sign \
  --ks "$KEYSTORE" \
  --ks-pass pass:android \
  --ks-key-alias quickswipe \
  --key-pass pass:android \
  --out "$APK_SIGNED" \
  "$APK_ALIGNED"

"$BUILD_TOOLS/apksigner" verify "$APK_SIGNED"
ls -lh "$APK_SIGNED"
echo "=== Permissions in APK ==="
"$BUILD_TOOLS/aapt2" dump permissions "$APK_SIGNED"
