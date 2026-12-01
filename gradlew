#!/usr/bin/env sh
# Lightweight Gradle bootstrapper for environments without the Gradle wrapper JAR.
set -eu
GRADLE_VERSION="8.13"
if command -v gradle >/dev/null 2>&1; then
  SYSTEM_GRADLE_VERSION="$(gradle --version 2>/dev/null | sed -n 's/^Gradle //p' | head -n 1 || true)"
  case "$SYSTEM_GRADLE_VERSION" in
    8.13|8.13.*) exec gradle "$@" ;;
  esac
fi
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/wrapper/dists/gradle-${GRADLE_VERSION}-bin/lokerradar"
BIN="$BASE/gradle-${GRADLE_VERSION}/bin/gradle"
if [ ! -x "$BIN" ]; then
  mkdir -p "$BASE"
  ZIP="$BASE/gradle-${GRADLE_VERSION}-bin.zip"
  echo "Gradle $GRADLE_VERSION belum tersedia; mengunduh distribusi resmi..."
  if command -v curl >/dev/null 2>&1; then
    curl -fL --retry 3 "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip" -o "$ZIP"
  elif command -v wget >/dev/null 2>&1; then
    wget -O "$ZIP" "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"
  else
    echo "curl atau wget diperlukan untuk bootstrap Gradle." >&2
    exit 1
  fi
  unzip -q -o "$ZIP" -d "$BASE"
fi
exec "$BIN" "$@"
