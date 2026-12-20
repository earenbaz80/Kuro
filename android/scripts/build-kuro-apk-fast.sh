#!/usr/bin/env bash
# Builds Kuro's release APK quickly, reusing the native libraries from the last C++ build.
#
# This script does NOT skip the native libraries. It copies them into the APK and
# checks that libyuzu-android.so is present before it finishes. If no native
# build exists, it stops and tells you to run android/scripts/build-kuro-apk.sh.
#
# Use this after changing Kotlin/Compose/resources only. If you change C++ code,
# run android/scripts/build-kuro-apk.sh to rebuild the native libraries.
#
# The repository already contains Eden and the Kuro app; EDEN_DIR is optional.
#
# Env vars, all optional: EDEN_DIR, JAVA_HOME, ANDROID_HOME, GRADLE_USER_HOME.
#
# Usage: android/scripts/build-kuro-apk-fast.sh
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

if [ -z "${JAVA_HOME:-}" ] || [ ! -x "${JAVA_HOME}/bin/java" ]; then
    echo "No encuentro un JDK. Poné JAVA_HOME apuntando a un JDK 21." >&2
    exit 1
fi
JDK_MAJOR="$("${JAVA_HOME}/bin/java" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)"
if [ "${JDK_MAJOR}" != "21" ]; then
    echo "El JDK de ${JAVA_HOME} es Java ${JDK_MAJOR:-desconocido}. Eden necesita Java 21." >&2
    exit 1
fi
if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "${ANDROID_HOME}/platform-tools" ]; then
    echo "No encuentro el Android SDK. Poné ANDROID_HOME." >&2
    exit 1
fi
if [ ! -d "${EDEN}/src/android" ]; then
    echo "No existe ${EDEN}/src/android. Si definiste EDEN_DIR, apuntalo a la raíz del fork." >&2
    exit 1
fi

APP_DIR="${EDEN}/src/android/app"
BUILD_DIR="${APP_DIR}/build"
NATIVE_DIR=""
latest=""
for so in \
    "${BUILD_DIR}"/intermediates/cmake/mainlineRelease/obj/arm64-v8a/libyuzu-android.so \
    "${BUILD_DIR}"/intermediates/cxx/Release/*/obj/arm64-v8a/libyuzu-android.so \
    "${BUILD_DIR}"/intermediates/cxx/RelWithDebInfo/*/obj/arm64-v8a/libyuzu-android.so; do
    [ -f "${so}" ] || continue
    if [ -z "${latest}" ] || [ "${so}" -nt "${latest}" ]; then
        latest="${so}"
    fi
done
if [ -n "${latest}" ]; then
    NATIVE_DIR="$(dirname "${latest}")"
fi

if [ -z "${NATIVE_DIR}" ] || [ ! -f "${NATIVE_DIR}/libyuzu-android.so" ]; then
    echo "No encuentro libyuzu-android.so release en ${BUILD_DIR}/intermediates." >&2
    echo "Corré android/scripts/build-kuro-apk.sh para compilar las librerías nativas." >&2
    exit 1
fi

NATIVE_LIB="${NATIVE_DIR}/libyuzu-android.so"
NEWER_SOURCE="$(find "${EDEN}/src" "${EDEN}/CMakeModules" "${EDEN}/CMakeLists.txt" \
    \( -path '*/build' -o -path '*/.cxx' -o -path '*/.git' \) -prune -o \
    -type f \( -name '*.cpp' -o -name '*.cc' -o -name '*.c' -o -name '*.h' -o -name '*.hpp' \
        -o -name '*.ixx' -o -name 'CMakeLists.txt' -o -name '*.cmake' \) \
    -newer "${NATIVE_LIB}" -print -quit 2>/dev/null || true)"
if [ -n "${NEWER_SOURCE}" ]; then
    echo "Las librerías nativas son más viejas que ${NEWER_SOURCE}." >&2
    echo "Corré android/scripts/build-kuro-apk.sh para recompilar C++." >&2
    exit 1
fi

export JAVA_HOME
export ANDROID_HOME

cd "${EDEN}/src/android"
printf 'sdk.dir=%s\n' "$(to_host_path "${ANDROID_HOME}")" > local.properties

GRADLE_ARGS=(--no-daemon "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF")
SKIP_CMAKE=(-x 'configureCMakeRelWithDebInfo[arm64-v8a]' -x 'buildCMakeRelWithDebInfo[arm64-v8a]')

echo "1/3 Compilando Kotlin y recursos (sin CMake)..."
./gradlew :app:compileMainlineReleaseKotlin :app:processMainlineReleaseResources \
    "${GRADLE_ARGS[@]}" "${SKIP_CMAKE[@]}"

echo "2/3 Copiando librerías nativas de ${NATIVE_DIR}..."
MERGED_DIR="${BUILD_DIR}/intermediates/merged_native_libs/mainlineRelease/mergeMainlineReleaseNativeLibs/out/lib/arm64-v8a"
mkdir -p "${MERGED_DIR}"
cp -f "${NATIVE_DIR}"/*.so "${MERGED_DIR}/"
if [ ! -f "${MERGED_DIR}/libyuzu-android.so" ]; then
    echo "No se copió libyuzu-android.so a ${MERGED_DIR}." >&2
    exit 1
fi

echo "3/3 Empaquetando y firmando el APK con las librerías nativas..."
./gradlew :app:stripMainlineReleaseDebugSymbols :app:packageMainlineRelease \
    "${GRADLE_ARGS[@]}" "${SKIP_CMAKE[@]}" -x mergeMainlineReleaseNativeLibs

APK_DIR="${BUILD_DIR}/outputs/apk/mainline/release"
APK="${APK_DIR}/app-mainline-release.apk"
if [ ! -f "${APK}" ]; then
    echo "No encuentro el APK en ${APK}." >&2
    exit 1
fi
APK_ENTRIES="$(unzip -Z1 "${APK}")"
if [[ "${APK_ENTRIES}" != *"lib/arm64-v8a/libyuzu-android.so"* ]]; then
    echo "El APK no contiene lib/arm64-v8a/libyuzu-android.so. No lo instales." >&2
    exit 1
fi
cp -f "${APK}" "${APK_DIR}/Kuro.apk"
(cd "${APK_DIR}" && sha256sum Kuro.apk > SHA256SUMS)

echo
echo "APK listo:"
echo "  ${APK}"
echo "  ${APK_DIR}/Kuro.apk"
echo "  ${APK_DIR}/SHA256SUMS"
echo "Librerías nativas incluidas:"
unzip -l "${APK}" | awk '$4 ~ /^lib\/arm64-v8a\/.*\.so$/ {printf "  %s (%d bytes)\n", $4, $1}'
