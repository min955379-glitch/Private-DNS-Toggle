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
if [ "$CI" = "true" ]; then
    set +e
    "$JAVA" $GRADLE_OPTS $JAVA_OPTS -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@" > "$APP_HOME/gradle-ci-diagnostic.log" 2>&1
    result=$?
    python3 - "$APP_HOME/gradle-ci-diagnostic.log" <<'PYCODE'
import sys
lines = open(sys.argv[1], errors='replace').read().splitlines()
tokens = ('error:', 'FAILED', 'What went wrong:', 'Execution failed', 'FAILURE:', 'Lint found', 'tests completed', 'Exception:')
for i, line in enumerate(lines):
    if any(t.lower() in line.lower() for t in tokens) or (i and any(t in lines[i-1] for t in ('What went wrong:', 'Execution failed'))):
        print('::error::' + line.replace('%', '%25').replace('\r', '%0D').replace('\n', '%0A'))
PYCODE
    cat "$APP_HOME/gradle-ci-diagnostic.log"
    exit "$result"
fi
exec "$JAVA" $GRADLE_OPTS $JAVA_OPTS \
    -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" \
    org.gradle.wrapper.GradleWrapperMain "$@"
