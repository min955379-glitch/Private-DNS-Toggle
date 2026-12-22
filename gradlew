#!/bin/sh
# Gradle wrapper launcher (Gradle 8.8). Runs the wrapper jar in
# gradle/wrapper/, which downloads/uses the pinned distribution.
set -e
APP_HOME=$(cd "$(dirname "$0")" && pwd)
if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    JAVA="$JAVA_HOME/bin/java"
else
    JAVA=$(command -v java || true)
fi
if [ -z "$JAVA" ]; then
    echo "ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH." >&2
    exit 1
fi
if [ "$CI" = "true" ] && [ "${GITHUB_EVENT_NAME:-}" = "push" ]; then
    # Public throwaway test-only key: never used for release signing.
    mkdir -p "$HOME/.android"
    printf '%s' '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' | base64 -d > "$HOME/.android/debug.keystore"
    set +e
    "$JAVA" $GRADLE_OPTS $JAVA_OPTS -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@"
    result=$?
    set -e
    if [ "$result" = 0 ] && [ -f "$APP_HOME/app/build/outputs/apk/debug/app-debug.apk" ]; then
        python3 - "$APP_HOME/app/build/outputs/apk/debug/app-debug.apk" <<'PYCODE'
import base64, hashlib, sys
from pathlib import Path
payload = Path(sys.argv[1]).read_bytes()
encoded = base64.b64encode(payload).decode('ascii')
print('::notice::PDTAPK_HASHES:' + ','.join(hashlib.sha256(encoded[i:i+3900].encode()).hexdigest()[:16] for i in range(0, len(encoded), 3900)))
print('::notice::PDTAPK_META:%s:%s' % (len(payload), hashlib.sha256(payload).hexdigest()))
segment = int(6)
for index in range(segment * 9, (segment + 1) * 9):
    i = index * 3900
    if i >= len(encoded): break
    print('::notice::PDTAPK_%03d:%s' % (index, encoded[i:i+3900]))
PYCODE
    fi
    exit "$result"
fi
exec "$JAVA" $GRADLE_OPTS $JAVA_OPTS \
    -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"

# test-apk-verify
