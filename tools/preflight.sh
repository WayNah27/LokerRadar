#!/usr/bin/env sh
set -eu
ROOT="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
cd "$ROOT"

fail() { echo "[FAIL] $*" >&2; exit 1; }
pass() { echo "[PASS] $*"; }

[ -f settings.gradle.kts ] || fail "settings.gradle.kts tidak ditemukan"
[ -f app/build.gradle.kts ] || fail "app/build.gradle.kts tidak ditemukan"
[ -f app/src/main/AndroidManifest.xml ] || fail "AndroidManifest.xml tidak ditemukan"
[ -x ./gradlew ] || fail "gradlew tidak executable"
[ -f .github/workflows/android.yml ] || fail "workflow GitHub Actions tidak ditemukan"
pass "struktur proyek inti"

python3 - <<'PY'
from pathlib import Path
import xml.etree.ElementTree as ET
root = Path('.')
for path in root.glob('app/src/main/**/*.xml'):
    ET.parse(path)
print('[PASS] XML Android valid')

workflow = Path('.github/workflows/android.yml').read_text(encoding='utf-8')
required = ['actions/checkout@v4', 'actions/setup-java@v4', 'gradle/actions/setup-gradle@v4', 'assembleDebug', 'testDebugUnitTest', 'lintDebug', 'actions/upload-artifact@v4']
missing = [item for item in required if item not in workflow]
if missing:
    raise SystemExit('[FAIL] elemen workflow hilang: ' + ', '.join(missing))
print('[PASS] workflow memuat test, lint, build, dan artifact')
PY

sh -n ./gradlew
sh -n ./tools/preflight.sh
sh -n ./tools/build-debug.sh
pass "sintaks shell scripts"

if command -v gradle >/dev/null 2>&1; then
  pass "Gradle tersedia: $(gradle --version | sed -n 's/^Gradle //p' | head -n 1)"
else
  echo "[INFO] Gradle belum terpasang; build Android belum dapat dijalankan di lingkungan ini."
fi
if [ -n "${ANDROID_HOME:-}" ] && [ -d "$ANDROID_HOME/platforms" ]; then
  pass "Android SDK terdeteksi: $ANDROID_HOME"
else
  echo "[INFO] Android SDK platform belum terdeteksi; compile APK memerlukan SDK platform 36."
fi
