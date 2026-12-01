#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
cd "$ROOT"
./gradlew --no-daemon clean testDebugUnitTest lintDebug assembleDebug
printf '\nAPK debug: %s\n' "$ROOT/app/build/outputs/apk/debug/app-debug.apk"
