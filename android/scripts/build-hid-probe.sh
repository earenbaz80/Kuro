#!/usr/bin/env bash
# Build the isolated Kuro HID probe APK without touching Eden.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
ROOT_DIR="$(cd "$ANDROID_DIR/.." && pwd)"

if [[ -z "${JAVA_HOME:-}" ]]; then
    for candidate in "$ROOT_DIR"/vendor/jdk21/jdk-*; do
        if [[ -d "$candidate" ]]; then
            export JAVA_HOME="$candidate"
            break
        fi
    done
fi

if [[ -z "${ANDROID_HOME:-}" ]]; then
    if command -v cygpath >/dev/null 2>&1; then
        export ANDROID_HOME="$(cygpath -m "${LOCALAPPDATA:-$HOME}")/Android/Sdk"
    else
        export ANDROID_HOME="${HOME}/Android/Sdk"
    fi
fi

if [[ ! -d "$JAVA_HOME" ]]; then
    echo "JAVA_HOME inválido: ${JAVA_HOME:-<vacío>}" >&2
    exit 1
fi
if [[ ! -d "$ANDROID_HOME/platforms/android-36" && ! -d "$ANDROID_HOME/platforms/android-37.0" ]]; then
    echo "No se encontró Android SDK en ANDROID_HOME=$ANDROID_HOME" >&2
    exit 1
fi

cd "$ANDROID_DIR"
./gradlew -p hid-probe assembleDebug --no-daemon

echo
echo "APK: $ANDROID_DIR/hid-probe/app/build/outputs/apk/debug/app-debug.apk"
