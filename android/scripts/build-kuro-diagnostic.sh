#!/usr/bin/env bash
# Builds a diagnostic APK of Kuro: same app, plus a signal handler that prints
# the native crash trace to logcat (no root needed).
#
# The handler lives in the repository as
#   src/android/app/src/main/jni/crash_handler.cpp
# and is compiled only with KURO_CRASH_HANDLER=ON.
#
# The repository already contains Eden and the Kuro app; EDEN_DIR is optional.
#
# Env vars, all optional: EDEN_DIR, GLSLANG_DIR, JAVA_HOME, ANDROID_HOME.
#
# Usage: android/scripts/build-kuro-diagnostic.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
EDEN="${EDEN_DIR:-${ROOT}}"

to_host_path() {
    if command -v cygpath >/dev/null 2>&1; then
        cygpath -m "$1"
    else
        printf '%s' "$1"
    fi
}

to_posix_path() {
    if command -v cygpath >/dev/null 2>&1; then
        cygpath -u "$1"
    else
        printf '%s' "$1"
    fi
}

if [ -z "${JAVA_HOME:-}" ]; then
    for candidate in "${ROOT}"/vendor/jdk21/jdk-*; do
        [ -x "${candidate}/bin/java" ] && JAVA_HOME="${candidate}" && break
    done
fi

if [ -z "${ANDROID_HOME:-}" ]; then
    for candidate in "${LOCALAPPDATA:-}/Android/Sdk" "${HOME}/Android/Sdk" "${HOME}/Library/Android/sdk"; do
        [ -d "${candidate}/platform-tools" ] && ANDROID_HOME="${candidate}" && break
    done
fi

if [ -n "${GLSLANG_DIR:-}" ]; then
    PATH="${GLSLANG_DIR}:${PATH}"
elif [ -x "${ROOT}/tools/glslang/bin/glslangValidator" ] || [ -x "${ROOT}/tools/glslang/bin/glslangValidator.exe" ]; then
    PATH="${ROOT}/tools/glslang/bin:${PATH}"
fi
if ! command -v glslangValidator >/dev/null 2>&1; then
    echo "No encuentro glslangValidator. Mirá android/BUILD_KURO_APK.md." >&2
    exit 1
fi

JDK_MAJOR="$("${JAVA_HOME}/bin/java" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)"
if [ "${JDK_MAJOR}" != "21" ]; then
    echo "El JDK de ${JAVA_HOME} es Java ${JDK_MAJOR:-desconocido}. Eden necesita Java 21." >&2
    exit 1
fi

if [ ! -d "${ANDROID_HOME}/platform-tools" ]; then
    echo "No encuentro el Android SDK. Poné ANDROID_HOME." >&2
    exit 1
fi

if [ ! -d "${EDEN}/src/android" ]; then
    echo "No existe ${EDEN}/src/android. Si definiste EDEN_DIR, apuntalo a la raíz del fork." >&2
    exit 1
fi

export JAVA_HOME
export ANDROID_HOME
export PATH

cd "${EDEN}/src/android"
printf 'sdk.dir=%s\n' "$(to_host_path "${ANDROID_HOME}")" > local.properties

./gradlew :app:assembleMainlineDebug --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF -DKURO_CRASH_HANDLER=ON"

APK_DIR="${EDEN}/src/android/app/build/outputs/apk/mainline/debug"
cp -f "${APK_DIR}/app-mainline-debug.apk" "${APK_DIR}/Kuro-diagnostico.apk"

echo
echo "APK de diagnóstico:"
echo "  ${APK_DIR}/Kuro-diagnostico.apk"
echo
echo "Uso:"
echo "  adb install -r ${APK_DIR}/Kuro-diagnostico.apk"
echo "  adb logcat -c"
echo "  adb logcat -s KuroCrash"
echo "  android/scripts/symbolize-crash.sh <archivo-con-el-log>"
