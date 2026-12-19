#!/usr/bin/env bash
# Builds Kuro's release APK with the settings this project needs.
#
# 1. glslangValidator must be on the PATH or in tools/glslang/bin. Use the Vulkan
#    SDK, or the Khronos release with a copy named glslangValidator
#    (see android/BUILD_KURO_APK.md).
# 2. Vulkan validation layers are turned off: the bundled package does not
#    download, and the layers are only a debugging aid.
# 3. The patches in android/patches/kuro are applied first.
#
# Env vars, all optional:
#   EDEN_DIR        checkout of Eden (default: vendor/eden)
#   GLSLANG_DIR     folder with glslangValidator (default: tools/glslang/bin, then PATH)
#   JAVA_HOME       JDK 21 (default: vendor/jdk21/jdk-*, then the current one)
#   ANDROID_HOME    Android SDK (default: common per-OS locations)
#
# Usage: android/scripts/build-kuro-apk.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
EDEN="${EDEN_DIR:-${ROOT}/vendor/eden}"

# Windows needs POSIX paths turned back into C:/... for Gradle.
to_host_path() {
    if command -v cygpath >/dev/null 2>&1; then
        cygpath -m "$1"
    else
        printf '%s' "$1"
    fi
}

# Java reports C:\... on Windows; bash needs it as /c/...
to_posix_path() {
    if command -v cygpath >/dev/null 2>&1; then
        cygpath -u "$1"
    else
        printf '%s' "$1"
    fi
}

# JDK: explicit, then the bundled one, then the java on the PATH.
if [ -z "${JAVA_HOME:-}" ]; then
    for candidate in "${ROOT}"/vendor/jdk21/jdk-*; do
        [ -x "${candidate}/bin/java" ] && JAVA_HOME="${candidate}" && break
    done
fi
if [ -z "${JAVA_HOME:-}" ] && command -v java >/dev/null 2>&1; then
    # java.home is correct on every OS. readlink is not the same on macOS.
    JAVA_HOME="$(to_posix_path "$(java -XshowSettings:properties -version 2>&1 \
        | awk -F' = ' '/java.home =/ {print $2; exit}')")"
fi

# Android SDK: explicit, then the usual per-OS places.
if [ -z "${ANDROID_HOME:-}" ]; then
    for candidate in "${LOCALAPPDATA:-}/Android/Sdk" "${HOME}/Android/Sdk" "${HOME}/Library/Android/sdk"; do
        [ -d "${candidate}/platform-tools" ] && ANDROID_HOME="${candidate}" && break
    done
fi

# glslang: explicit folder, then the copy this guide makes in tools/glslang, then the
# Android SDK emulator copy, then the PATH.
if [ -n "${GLSLANG_DIR:-}" ]; then
    PATH="${GLSLANG_DIR}:${PATH}"
elif [ -x "${ROOT}/tools/glslang/bin/glslangValidator" ] || [ -x "${ROOT}/tools/glslang/bin/glslangValidator.exe" ]; then
    PATH="${ROOT}/tools/glslang/bin:${PATH}"
elif [ -n "${ANDROID_HOME:-}" ] && { [ -x "${ANDROID_HOME}/emulator/lib64/vulkan/glslangValidator" ] || [ -x "${ANDROID_HOME}/emulator/lib64/vulkan/glslangValidator.exe" ]; }; then
    PATH="${ANDROID_HOME}/emulator/lib64/vulkan:${PATH}"
fi
if ! command -v glslangValidator >/dev/null 2>&1; then
    echo "No encuentro glslangValidator. Mirá android/BUILD_KURO_APK.md, paso 4." >&2
    exit 1
fi

if [ -z "${JAVA_HOME:-}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
    echo "No encuentro un JDK. Poné JAVA_HOME apuntando a un JDK 21." >&2
    exit 1
fi

# Eden's Gradle only accepts Java 21. Java 25 and 26 cut the build with an unrelated message.
JDK_MAJOR="$("${JAVA_HOME}/bin/java" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)"
if [ "${JDK_MAJOR}" != "21" ]; then
    echo "El JDK de ${JAVA_HOME} es Java ${JDK_MAJOR:-desconocido}. Eden necesita Java 21." >&2
    exit 1
fi

if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "${ANDROID_HOME}/platform-tools" ]; then
    echo "No encuentro el Android SDK. Poné ANDROID_HOME." >&2
    exit 1
fi

# Pinned Eden base. The patches in android/patches/kuro are built against this commit.
EDEN_COMMIT="bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6"
EDEN_REMOTE="https://git.eden-emu.dev/eden-emu/eden.git"

# Fresh checkout: fetch the pinned Eden commit and apply our patches.
if [ ! -d "${EDEN}/src/android" ]; then
    echo "Clonando Eden en ${EDEN} (${EDEN_COMMIT})..."
    git init -q "${EDEN}"
    git -C "${EDEN}" remote set-url origin "${EDEN_REMOTE}" 2>/dev/null \
        || git -C "${EDEN}" remote add origin "${EDEN_REMOTE}"
    git -C "${EDEN}" fetch --depth 1 origin "${EDEN_COMMIT}"
    git -C "${EDEN}" checkout -q --detach FETCH_HEAD
fi
bash "${ROOT}/android/scripts/patch-kuro.sh" "${EDEN}"

export JAVA_HOME
export ANDROID_HOME
export PATH

cd "${EDEN}/src/android"
printf 'sdk.dir=%s\n' "$(to_host_path "${ANDROID_HOME}")" > local.properties
# Only the mainline flavor: it is the arm64 one. Plain assembleRelease also builds
# chromeOS, which is x86_64, and that target fails here.
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"

# A copy with the app name, next to the APK Gradle makes. Gradle names the file
# app-mainline-release.apk after the module; this copy does not change that.
APK_DIR="${EDEN}/src/android/app/build/outputs/apk/mainline/release"
APK="$(find "${APK_DIR}" -maxdepth 1 -name 'app-mainline-release.apk' -print -quit 2>/dev/null || true)"
APK_ENTRIES=""
if [ -n "${APK}" ]; then
    APK_ENTRIES="$(unzip -Z1 "${APK}")"
fi
if [ -z "${APK}" ] || [[ "${APK_ENTRIES}" != *"lib/arm64-v8a/libyuzu-android.so"* ]]; then
    echo "El APK no contiene lib/arm64-v8a/libyuzu-android.so. No lo instales." >&2
    exit 1
fi
cp -f "${APK}" "${APK_DIR}/Kuro.apk"
(cd "${APK_DIR}" && sha256sum Kuro.apk > SHA256SUMS)

echo
echo "APK:"
find "${EDEN}/src/android/app/build/outputs/apk" -name "*.apk" -print 2>/dev/null || true
