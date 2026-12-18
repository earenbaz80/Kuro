#!/usr/bin/env bash
# Builds the UI demo APK (app com.switchos.switchui.demo) without Eden.
#
# The demo uses switchui and switchui-demo with Kotlin 1.9.20 and Compose 1.5.14,
# the same versions Eden's Android build uses. android/settings.gradle.kts only
# includes :app, so the demo has its own settings in android/demo-build.
#
# Env vars, all optional:
#   JAVA_HOME       JDK 17 or 21 (default: vendor/jdk21/jdk-*, then the PATH)
#   ANDROID_HOME    Android SDK (default: common per-OS locations)
#
# The APK is copied to android/demo-build/build/outputs/apk/Kuro-debug.apk.
#
# Usage: android/scripts/build-switchui-demo.sh
set -euo pipefail

ANDROID_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ROOT="$(cd "${ANDROID_DIR}/.." && pwd)"

# JDK: explicit, then the bundled one, then the java on the PATH.
if [ -z "${JAVA_HOME:-}" ]; then
    for candidate in "${ROOT}"/vendor/jdk21/jdk-*; do
        [ -x "${candidate}/bin/java" ] && JAVA_HOME="${candidate}" && break
    done
fi

# Android SDK: explicit, then the usual per-OS places.
if [ -z "${ANDROID_HOME:-}" ]; then
    for candidate in "${LOCALAPPDATA:-}/Android/Sdk" "${HOME}/Android/Sdk" "${HOME}/Library/Android/sdk"; do
        [ -d "${candidate}/platform-tools" ] && ANDROID_HOME="${candidate}" && break
    done
fi

if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "${ANDROID_HOME}/platform-tools" ]; then
    echo "No encuentro el Android SDK. Poné ANDROID_HOME." >&2
    exit 1
fi

if [ -n "${JAVA_HOME:-}" ] && [ -x "${JAVA_HOME}/bin/java" ]; then
    export JAVA_HOME
fi

export ANDROID_HOME

cd "${ANDROID_DIR}"
./gradlew -p demo-build kuroApk --no-daemon

echo
echo "APK:"
find "demo-build/build/outputs/apk" -name "*.apk" -print 2>/dev/null || true
