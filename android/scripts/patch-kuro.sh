#!/usr/bin/env bash
# Applies the local patches to the Eden checkout. Safe to run many times: a patch
# that is already in place is skipped.
#
# The patches touch build files, the crash handler, a one-line fix in arm_nce.cpp
# and a faster tiled-upload path in engine_upload.cpp.
#   - CMakeLists.txt: guard the boost_* compile options with if (TARGET ...).
#   - CMakeModules/CPMUtil.cmake: copy instead of renaming the extracted package
#     folder, because Windows answers "Access is denied" to that rename and the
#     package stays empty.
#   - crash_handler.cpp + arm_nce.cpp: diagnostic APK handler and alignment fix.
#   - engine_upload.cpp: read/write only the touched tiled blocks on uploads.
#   - native.cpp, acc.cpp, profile_manager.cpp: default profile name "Kuro".
#   - native.cpp, native_input.cpp, AndroidManifest.xml, res/xml: native layer robustness,
#     ANativeWindow/JNI cleanup, cached Vulkan queries and disabled sensitive backups.
#   - sdl3_sink.cpp, vk_pipeline_cache.cpp, vulkan_device.cpp, android_settings.h, texture cache
#     files: AAudio output, Vulkan pipeline cache memory/loading, Android texture memory limits.
#   - build.gradle.kts: native Debug builds use -O2 instead of -O0.
#   - 0009-kuro-app.patch: full Kuro Android app changes on top of Eden bdfc5a1,
#     including Home Menu, Compose settings, profiles, gallery, onboarding,
#     controllers, translations, overlays and app performance fixes.
#
# The patches are built for Eden commit bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6.
#
# Usage: android/scripts/patch-kuro.sh [ruta-de-eden]
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
EDEN="${1:-${EDEN_DIR:-${ROOT}/vendor/eden}}"
PATCHES="${ROOT}/android/patches/kuro"

if [ ! -d "${EDEN}" ]; then
    echo "No existe ${EDEN}. Cloná Eden primero." >&2
    exit 1
fi

if ! git -C "${EDEN}" rev-parse --is-inside-work-tree >/dev/null 2>&1; then
    echo "Aviso: ${EDEN} no es un repositorio git; se aplica igual." >&2
fi

for patch in "${PATCHES}"/*.patch; do
    name="$(basename "${patch}")"
    if git -C "${EDEN}" apply --reverse --check "${patch}" >/dev/null 2>&1; then
        echo "Ya aplicado: ${name}"
    elif git -C "${EDEN}" apply --check "${patch}" >/dev/null 2>&1; then
        git -C "${EDEN}" apply "${patch}"
        echo "Aplicado: ${name}"
    else
        echo "No se pudo aplicar ${name}. Eden cambió y el parche ya no entra." >&2
        exit 1
    fi
done
