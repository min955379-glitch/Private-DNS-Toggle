#!/bin/sh
# Manual build fallback for environments without Gradle.
#
# Preferred build: ./gradlew testDebugUnitTest lintDebug assembleRelease
# (or simply push to GitHub, where .github/workflows/ci.yml runs automatically).
#
# Signing requires environment variables — NO passwords or keys live in Git:
#   PDT_KEYSTORE_PATH, PDT_KEYSTORE_PASSWORD, PDT_KEY_ALIAS, PDT_KEY_PASSWORD
set -eu
cd "$(dirname "$0")"

: "${PDT_KEYSTORE_PATH:?Set PDT_KEYSTORE_PATH to your .jks keystore path}"
: "${PDT_KEYSTORE_PASSWORD:?Set PDT_KEYSTORE_PASSWORD}"
: "${PDT_KEY_ALIAS:?Set PDT_KEY_ALIAS}"
: "${PDT_KEY_PASSWORD:?Set PDT_KEY_PASSWORD}"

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

WORK=build-manual/v6
rm -rf "$WORK"
mkdir -p "$WORK/compiled" "$WORK/gen" "$WORK/classes" "$WORK/dex"

sed "s|<manifest |<manifest package=\"$PACKAGE\" android:versionCode=\"$VERSION_CODE\" android:versionName=\"$VERSION_NAME\" |" \
    app/src/main/AndroidManifest.xml > "$WORK/AndroidManifest.xml"

"$BT/aapt2" compile --dir app/src/main/res -o "$WORK/compiled/res.zip"
"$BT/aapt2" link \
    -I "$ANDROID_JAR" \
    --manifest "$WORK/AndroidManifest.xml" \
    --java "$WORK/gen" \
    --min-sdk-version 26 \
    --target-sdk-version 35 \
    -A app/src/main/assets \
    -o "$WORK/unsigned.apk" \
    "$WORK/compiled/res.zip"

find app/src/main/java "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
"$JAVA_HOME/bin/javac" -source 17 -target 17 \
    -classpath "$ANDROID_JAR" \
    -encoding UTF-8 -d "$WORK/classes" @"$WORK/sources.txt"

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
    --ks "$PDT_KEYSTORE_PATH" \
    --ks-pass "env:PDT_KEYSTORE_PASSWORD" \
    --key-pass "env:PDT_KEY_PASSWORD" \
    --ks-key-alias "$PDT_KEY_ALIAS" \
    --out "$WORK/PrivateDnsToggle.apk" \
    "$WORK/aligned.apk"
"$BT/apksigner" verify --print-certs "$WORK/PrivateDnsToggle.apk"
sha256sum "$WORK/PrivateDnsToggle.apk"
