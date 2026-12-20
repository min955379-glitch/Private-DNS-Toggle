#!/bin/sh
# Manual release build fallback for Private DNS Toggle.
#
# Preferred build: ./gradlew assembleRelease testReleaseUnitTest
# (R8 minify + resource shrinking, signing from app/build.gradle).
#
# This script exists for environments where Gradle cannot run (for
# example the Muse VM, where the Gradle daemon socket fails). It
# reproduces the release pipeline with the Android SDK tools directly:
#   aapt2 compile/link -> javac -> R8 (minify) -> zipalign -> apksigner
# Resource shrinking is the one Gradle-only step it cannot reproduce.
# It signs with the same key as every previous release
# (build-manual/debug.keystore, never uploaded to GitHub).
#
# Version/package are read from app/build.gradle (single place) and
# injected into a temporary manifest; the source manifest stays clean.
set -eu
cd "$(dirname "$0")"

JAVA_HOME="${JAVA_HOME:-$HOME/tools/jdk17}"
ANDROID_SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/tools/android-sdk}}"
BT="$ANDROID_SDK/build-tools/35.0.0"
ANDROID_JAR="$ANDROID_SDK/platforms/android-35/android.jar"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

VERSION_CODE=$(sed -n "s/.*versionCode[[:space:]]*\([0-9][0-9]*\).*/\1/p" app/build.gradle | head -1)
VERSION_NAME=$(sed -n "s/.*versionName[[:space:]]*'\([^']*\)'.*/\1/p" app/build.gradle | head -1)
PACKAGE=$(sed -n "s/.*applicationId[[:space:]]*'\([^']*\)'.*/\1/p" app/build.gradle | head -1)
echo "Building $PACKAGE versionCode=$VERSION_CODE versionName=$VERSION_NAME"

WORK=build-manual/v5
rm -rf "$WORK"
mkdir -p "$WORK/compiled" "$WORK/gen" "$WORK/classes" "$WORK/dex"

# Temporary manifest with package/version/sdk injected for aapt2.
sed "s|<manifest |<manifest package=\"$PACKAGE\" android:versionCode=\"$VERSION_CODE\" android:versionName=\"$VERSION_NAME\" |" \
    app/src/main/AndroidManifest.xml > "$WORK/AndroidManifest.xml"

"$BT/aapt2" compile --dir app/src/main/res -o "$WORK/compiled/res.zip"
"$BT/aapt2" link \
    -I "$ANDROID_JAR" \
    --manifest "$WORK/AndroidManifest.xml" \
    --java "$WORK/gen" \
    --min-sdk-version 26 \
    --target-sdk-version 35 \
    -o "$WORK/unsigned.apk" \
    "$WORK/compiled/res.zip"

find app/src/main/java "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
# No -bootclasspath: lambdas need LambdaMetafactory at compile time;
# D8/R8 desugars them for Android afterwards.
"$JAVA_HOME/bin/javac" -source 8 -target 8 \
    -classpath "$ANDROID_JAR" \
    -encoding UTF-8 -d "$WORK/classes" @"$WORK/sources.txt"

# R8 minification (release). The d8.jar in build-tools contains R8.
(cd "$WORK/classes" && "$JAVA_HOME/bin/jar" cf ../classes.jar .)
"$JAVA_HOME/bin/java" -Xmx768m -cp "$BT/lib/d8.jar" com.android.tools.r8.R8 \
    --release --min-api 26 \
    --lib "$ANDROID_JAR" \
    --pg-conf app/proguard-rules.pro \
    --output "$WORK/dex" \
    "$WORK/classes.jar"

cp "$WORK/unsigned.apk" "$WORK/app.apk"
(cd "$WORK/dex" && zip -q -X ../app.apk classes.dex)
"$BT/zipalign" -f -p 4 "$WORK/app.apk" "$WORK/aligned.apk"
"$BT/apksigner" sign \
    --ks build-manual/debug.keystore \
    --ks-pass "pass:${PDT_KEYSTORE_PASSWORD:-android}" \
    --key-pass "pass:${PDT_KEY_PASSWORD:-android}" \
    --ks-key-alias "${PDT_KEY_ALIAS:-androiddebugkey}" \
    --out PrivateDnsToggle.apk \
    "$WORK/aligned.apk"
"$BT/apksigner" verify --print-certs PrivateDnsToggle.apk
"$BT/aapt2" dump badging PrivateDnsToggle.apk | head -5
sha256sum PrivateDnsToggle.apk
