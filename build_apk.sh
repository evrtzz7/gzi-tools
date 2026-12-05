#!/usr/bin/env bash
set -euo pipefail

export PATH="/data/user/0/com.agy/files/usr/bin:/data/user/0/com.agy/files/usr/lib/jvm/java-21-openjdk/bin:$PATH"
export JAVA_HOME="/data/user/0/com.agy/files/usr/lib/jvm/java-21-openjdk"
export HOME="/data/user/0/com.agy/files"

ROOT="$(cd "$(dirname "$0")" && pwd)"
DEPS="${DEPS:-/data/user/0/com.agy/files/.gemini/antigravity-app/brain/0d1b5d84-3c12-43f1-a35f-37d3dc293522/scratch/build_deps}"
KOTLIN_STDLIB="/data/user/0/com.agy/files/usr/opt/kotlin/lib/kotlin-stdlib.jar"
ANDROID_JAR="$DEPS/android.jar"

BUILD="$ROOT/build_cli"
rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$BUILD/out"

echo "[1/6] Compiling resources with aapt2..."
aapt2 compile --dir "$ROOT/app/src/main/res" -o "$BUILD/res.zip"

echo "[2/6] Linking resources and manifest..."
aapt2 link \
  -o "$BUILD/base.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  -A "$ROOT/app/src/main/assets" \
  --java "$BUILD/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 34 \
  --version-code 4 \
  --version-name "2.1.0-oss" \
  "$BUILD/res.zip"

echo "[3/6] Compiling generated R.java..."
javac -source 17 -target 17 -cp "$ANDROID_JAR" -d "$BUILD/classes" "$BUILD/gen/com/gzitools/R.java"

echo "[4/6] Compiling Kotlin sources..."
CP="$ANDROID_JAR:$BUILD/classes:$DEPS/shizuku-api.jar:$DEPS/shizuku-provider.jar:$DEPS/shizuku-shared.jar:$DEPS/shizuku-aidl.jar:$DEPS/annotation.jar"
mapfile -t KT_FILES < <(find "$ROOT/app/src/main/java" -name "*.kt" | sort)
kotlinc -jvm-target 17 -classpath "$CP" -d "$BUILD/classes" "${KT_FILES[@]}"

echo "[5/6] Dexing with d8 (--release)..."
d8 --release --min-api 26 --lib "$ANDROID_JAR" --output "$BUILD/dex" \
  $(find "$BUILD/classes" -name "*.class") \
  "$KOTLIN_STDLIB" \
  "$DEPS/shizuku-api.jar" \
  "$DEPS/shizuku-provider.jar" \
  "$DEPS/shizuku-shared.jar" \
  "$DEPS/shizuku-aidl.jar" \
  "$DEPS/annotation.jar"

echo "[6/6] Packaging and signing APK..."
cp "$BUILD/base.apk" "$BUILD/unsigned.apk"
(cd "$BUILD/dex" && zip -q -j "$BUILD/unsigned.apk" classes*.dex)

KS="$BUILD/oss-debug.jks"
keytool -genkeypair -v -keystore "$KS" -storepass gzitools -keypass gzitools \
  -alias gzitools -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=GZI TOOLS OSS, O=OpenSource, C=BR" >/dev/null 2>&1

OUT_APK="$BUILD/out/GZI-TOOLS-v2.1.0-oss.apk"
apksigner sign --ks "$KS" --ks-pass pass:gzitools --key-pass pass:gzitools \
  --ks-key-alias gzitools --out "$OUT_APK" "$BUILD/unsigned.apk"

apksigner verify --print-certs "$OUT_APK"
ls -lh "$OUT_APK"
