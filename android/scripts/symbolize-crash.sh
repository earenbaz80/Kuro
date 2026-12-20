#!/usr/bin/env bash
# Turns the KuroCrash lines of logcat into function names.
#
# The handler prints lines like:
#   #07 libyuzu-android.so+0x1a2b3c pc=0x... base=0x...
# This script takes that offset and asks llvm-symbolizer for the function name,
# using the unstripped library from the CMake build folder.
#
# The repository already contains Eden and the Kuro app; EDEN_DIR is optional.
#
# Usage: android/scripts/symbolize-crash.sh <archivo-de-log>
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
EDEN="${EDEN_DIR:-${ROOT}}"
LOG="${1:-}"

if [ -z "${LOG}" ] || [ ! -f "${LOG}" ]; then
    echo "Uso: android/scripts/symbolize-crash.sh <archivo-de-log>" >&2
    echo "Sin archivo: creá el log con  adb logcat -d -s KuroCrash > crash.txt" >&2
    exit 1
fi

# llvm-symbolizer ships with the NDK. Use the newest one that exists.
SYMBOLIZER=""
for candidate in "${LOCALAPPDATA:-}/Android/Sdk/ndk/"*"/toolchains/llvm/prebuilt/windows-x86_64/bin/llvm-symbolizer.exe" \
                 "${LOCALAPPDATA:-}/Android/Sdk/ndk/"*"/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-symbolizer" \
                 "${HOME}/Android/Sdk/ndk/"*"/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-symbolizer"; do
    [ -x "${candidate}" ] && SYMBOLIZER="${candidate}"
done
if [ -z "${SYMBOLIZER}" ]; then
    echo "No encuentro llvm-symbolizer en el NDK." >&2
    exit 1
fi

# The library keeps its symbols in the CMake build folder, not in the APK.
# Prefer the newest one under build/intermediates/cxx; fall back to app/.cxx.
LIB=""
for dir in "${EDEN}/src/android/app/build/intermediates/cxx" "${EDEN}/src/android/app/.cxx"; do
    if [ -d "${dir}" ]; then
        LIB="$(find "${dir}" -path "*arm64-v8a/libyuzu-android.so" -printf '%T@ %p\n' 2>/dev/null \
            | sort -nr | head -1 | cut -d' ' -f2-)"
        [ -n "${LIB}" ] && break
    fi
done
if [ -z "${LIB}" ]; then
    echo "No encuentro libyuzu-android.so sin strip. Compilá el APK primero." >&2
    exit 1
fi

echo "Librería: ${LIB}"
echo

grep -E 'KuroCrash|#[0-9]+ .*\+0x' "${LOG}" | while IFS= read -r line; do
    case "${line}" in
    *"libyuzu-android.so+0x"*)
        offset="$(printf '%s' "${line}" | sed -n 's/.*libyuzu-android\.so+0x\([0-9a-f]*\).*/0x\1/p')"
        frame="$(printf '%s' "${line}" | sed -n 's/.*\(#[0-9][0-9]\).*/\1/p')"
        name="$("${SYMBOLIZER}" --obj="${LIB}" --functions=short --inlines "${offset}" 2>/dev/null \
            | tr '\n' ' ' | sed 's/  */ /g')"
        printf '%s %s\n' "${frame}" "${name}"
        ;;
    *"KuroCrash"*)
        printf '%s\n' "${line}"
        ;;
    esac
done
