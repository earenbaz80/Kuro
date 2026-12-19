#!/usr/bin/env bash
# Prepares a Kuro release.
#
# Local mode (default):
#   1. Sets versionName in the Kuro source tree.
#   2. Regenerates android/patches/kuro/0009-kuro-app.patch.
#   3. Builds the APK (fast when the native libraries already exist).
#   4. Copies Kuro.apk, 0009-kuro-app.patch and SHA256SUMS to dist/vX.Y.Z/.
#
# Upload mode (--upload): also commits the updated patch, creates the tag
# vX.Y.Z, pushes main and the tag, and creates or updates the GitHub release
# with the three files. Needs GITHUB_TOKEN or a stored git credential for
# github.com. Nothing is pushed without --upload.
#
# Usage:
#   android/scripts/release-kuro.sh 1.1.0
#   android/scripts/release-kuro.sh 1.1.0 --upload
#
# Needs git, curl, python, sha256sum and a working APK build environment
# (JDK 21, Android SDK; see android/BUILD_KURO_APK.md).
#
# Env vars (all optional):
#   EDEN_DIR        source tree used for the patch (default: vendor/eden)
#   BUILD_EDEN_DIR  tree used for the build (default: EDEN_DIR, i.e.
#                   vendor/eden). If it differs from EDEN_DIR, the script stops
#                   unless it is synced with the app sources of EDEN_DIR.
#   FULL_BUILD=1    force build-kuro-apk.sh instead of the fast build
#   SKIP_BUILD=1    do not build the APK; use the existing one
#   GITHUB_TOKEN    token for --upload; otherwise read from git credential
#   RELEASE_NOTES   file with the release body; otherwise commits since the
#                   previous tag are listed
#   GITHUB_REPO     default earenbaz80/Kuro
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
VERSION="${1:-}"
MODE="${2:-}"

usage() {
    echo "Uso: android/scripts/release-kuro.sh <version X.Y.Z> [--upload]" >&2
    exit 1
}

if ! [[ "${VERSION}" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    usage
fi
if [ -n "${MODE}" ] && [ "${MODE}" != "--upload" ]; then
    usage
fi

EDEN_SRC="${EDEN_DIR:-${ROOT}/vendor/eden}"
BUILD_EDEN="${BUILD_EDEN_DIR:-${EDEN_SRC}}"

to_host_path() {
    if command -v cygpath >/dev/null 2>&1; then
        cygpath -m "$1"
    else
        printf '%s' "$1"
    fi
}
ROOT_HOST="$(to_host_path "${ROOT}")"

GRADLE_FILE="${EDEN_SRC}/src/android/app/build.gradle.kts"
if [ ! -f "${GRADLE_FILE}" ]; then
    echo "No existe ${GRADLE_FILE}. Cloná Eden y aplicá los parches primero." >&2
    exit 1
fi

set_version() {
    local file="$1"
    if [ ! -f "${file}" ]; then
        return 0
    fi
    sed -i -E "s/^(        versionName = )\"[^\"]+\"/\1\"${VERSION}\"/" "${file}"
    grep -q "^        versionName = \"${VERSION}\"" "${file}" || {
        echo "No se pudo fijar versionName en ${file}." >&2
        exit 1
    }
}

echo "1/4 Versión ${VERSION}..."
set_version "${GRADLE_FILE}"
if [ "${BUILD_EDEN}" != "${EDEN_SRC}" ]; then
    set_version "${BUILD_EDEN}/src/android/app/build.gradle.kts"
fi

echo "2/4 Actualizando 0009-kuro-app.patch..."
bash "${ROOT}/android/scripts/update-kuro-patch.sh" "${EDEN_SRC}"

if [ "${BUILD_EDEN}" != "${EDEN_SRC}" ]; then
    echo "Comprobando que ${BUILD_EDEN} esté sincronizado con ${EDEN_SRC}..."
    PATCH_FILE="${ROOT}/android/patches/kuro/0009-kuro-app.patch"
    SYNC_ERRORS=0
    while IFS= read -r REL; do
        if [ -e "${EDEN_SRC}/${REL}" ]; then
            if [ ! -f "${BUILD_EDEN}/${REL}" ] || ! cmp -s "${EDEN_SRC}/${REL}" "${BUILD_EDEN}/${REL}"; then
                echo "  difiere o falta: ${REL}" >&2
                SYNC_ERRORS=$((SYNC_ERRORS + 1))
            fi
        elif [ -e "${BUILD_EDEN}/${REL}" ]; then
            echo "  sobra: ${REL}" >&2
            SYNC_ERRORS=$((SYNC_ERRORS + 1))
        fi
    done < <(sed -n 's|^diff --git a/\([^ ]*\) b/.*|\1|p' "${PATCH_FILE}" | sort -u)
    if [ "${SYNC_ERRORS}" != 0 ]; then
        echo "BUILD_EDEN_DIR (${BUILD_EDEN}) no está sincronizado con ${EDEN_SRC}: ${SYNC_ERRORS} archivos difieren." >&2
        echo "Copiá esos archivos desde ${EDEN_SRC} o no definas BUILD_EDEN_DIR para compilar desde ${EDEN_SRC}." >&2
        exit 1
    fi
fi

echo "3/4 Compilando APK..."
APK_DIR="${BUILD_EDEN}/src/android/app/build/outputs/apk/mainline/release"
if [ "${SKIP_BUILD:-0}" != "1" ]; then
    HAVE_NATIVE="$(find "${BUILD_EDEN}/src/android/app/build/intermediates" \
        -name 'libyuzu-android.so' -print -quit 2>/dev/null || true)"
    if [ "${FULL_BUILD:-0}" = "1" ] || [ -z "${HAVE_NATIVE}" ]; then
        EDEN_DIR="$(to_host_path "${BUILD_EDEN}")" \
            bash "${ROOT}/android/scripts/build-kuro-apk.sh"
    else
        EDEN_DIR="$(to_host_path "${BUILD_EDEN}")" \
            bash "${ROOT}/android/scripts/build-kuro-apk-fast.sh"
    fi
fi
if [ ! -f "${APK_DIR}/Kuro.apk" ]; then
    echo "No encuentro ${APK_DIR}/Kuro.apk." >&2
    exit 1
fi

echo "4/4 Preparando dist/v${VERSION}..."
DIST="${ROOT}/dist/v${VERSION}"
mkdir -p "${DIST}"
cp -f "${APK_DIR}/Kuro.apk" "${DIST}/Kuro.apk"
cp -f "${ROOT}/android/patches/kuro/0009-kuro-app.patch" "${DIST}/0009-kuro-app.patch"
(cd "${DIST}" && sha256sum Kuro.apk 0009-kuro-app.patch > SHA256SUMS)

echo
echo "Archivos listos en ${DIST}:"
cat "${DIST}/SHA256SUMS"

if [ "${MODE}" != "--upload" ]; then
    echo
    echo "No se subió nada. Para publicar: android/scripts/release-kuro.sh ${VERSION} --upload"
    exit 0
fi

echo
echo "Publicando v${VERSION}..."
CURRENT_BRANCH="$(git -C "${ROOT_HOST}" rev-parse --abbrev-ref HEAD)"
if [ "${CURRENT_BRANCH}" != "main" ]; then
    echo "Cambiate a main antes de publicar (rama actual: ${CURRENT_BRANCH})." >&2
    exit 1
fi
DIRTY="$(git -C "${ROOT_HOST}" status --porcelain --untracked-files=no \
    | grep -v 'android/patches/kuro/0009-kuro-app.patch$' || true)"
if [ -n "${DIRTY}" ]; then
    echo "Hay cambios sin commitear. Commitealos antes de publicar:" >&2
    echo "${DIRTY}" >&2
    exit 1
fi
PATCH_FILE="android/patches/kuro/0009-kuro-app.patch"
git -C "${ROOT_HOST}" add "${PATCH_FILE}"
if ! git -C "${ROOT_HOST}" diff --cached --quiet; then
    git -C "${ROOT_HOST}" commit -m "chore(release): Kuro v${VERSION}"
fi

if git -C "${ROOT_HOST}" rev-parse -q --verify "refs/tags/v${VERSION}" >/dev/null; then
    TAG_COMMIT="$(git -C "${ROOT_HOST}" rev-list -n 1 "refs/tags/v${VERSION}")"
    HEAD_COMMIT="$(git -C "${ROOT_HOST}" rev-parse HEAD)"
    if [ "${TAG_COMMIT}" != "${HEAD_COMMIT}" ]; then
        echo "El tag v${VERSION} ya existe y apunta a otro commit." >&2
        exit 1
    fi
else
    git -C "${ROOT_HOST}" tag -a "v${VERSION}" -m "Kuro v${VERSION}"
fi
git -C "${ROOT_HOST}" push origin HEAD:main "refs/tags/v${VERSION}"

TOKEN="${GITHUB_TOKEN:-}"
if [ -z "${TOKEN}" ]; then
    GITHUB_USER="${GITHUB_USER:-earenbaz80}"
    TOKEN="$(printf 'protocol=https\nhost=github.com\nusername=%s\n\n' "${GITHUB_USER}" \
        | git credential fill 2>/dev/null | sed -n 's/^password=//p' | head -1)"
fi
if [ -z "${TOKEN}" ]; then
    echo "No hay token de GitHub. Definí GITHUB_TOKEN o guardá la credencial de git." >&2
    exit 1
fi

REPO="${GITHUB_REPO:-earenbaz80/Kuro}"
API="https://api.github.com/repos/${REPO}"
TAG="v${VERSION}"

PREV_TAG="$(git -C "${ROOT_HOST}" describe --tags --abbrev=0 "${TAG}^" 2>/dev/null || true)"
if [ -n "${RELEASE_NOTES:-}" ] && [ -f "${RELEASE_NOTES}" ]; then
    BODY_FILE="${RELEASE_NOTES}"
else
    BODY_FILE="$(mktemp)"
    {
        echo "Kuro ${VERSION}"
        echo
        echo "Cambios:"
        if [ -n "${PREV_TAG}" ]; then
            git -C "${ROOT_HOST}" log --pretty='- %s' "${PREV_TAG}..${TAG}" | head -40
        else
            echo "- Primer release de esta versión."
        fi
        echo
        echo "Archivos:"
        echo "- Kuro.apk"
        echo "- 0009-kuro-app.patch"
        echo "- SHA256SUMS (hashes de los dos archivos anteriores)"
    } > "${BODY_FILE}"
fi

RELEASE_JSON="$(curl -sS "${API}/releases/tags/${TAG}" \
    -H "Authorization: Bearer ${TOKEN}" \
    -H "Accept: application/vnd.github+json")"
RELEASE_ID="$(printf '%s' "${RELEASE_JSON}" | python -c \
    'import json,sys
try: print(json.load(sys.stdin).get("id",""))
except Exception: print("")')"

if [ -z "${RELEASE_ID}" ]; then
    PAYLOAD="$(python - "${VERSION}" "$(to_host_path "${BODY_FILE}")" <<'PY'
import json, sys
version, body_file = sys.argv[1], sys.argv[2]
with open(body_file, encoding="utf-8") as handle:
    body = handle.read()
print(json.dumps({"tag_name": "v" + version, "name": "Kuro " + version, "body": body}))
PY
)"
    CREATED="$(curl -sS -X POST "${API}/releases" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Accept: application/vnd.github+json" \
        -H "Content-Type: application/json" \
        -d "${PAYLOAD}")"
    RELEASE_ID="$(printf '%s' "${CREATED}" | python -c \
        'import json,sys
try: print(json.load(sys.stdin).get("id",""))
except Exception: print("")')"
    if [ -z "${RELEASE_ID}" ]; then
        echo "No se pudo crear la release: ${CREATED}" >&2
        exit 1
    fi
else
    UPDATE_PAYLOAD="$(python - "${VERSION}" "$(to_host_path "${BODY_FILE}")" <<'PY'
import json, sys
version, body_file = sys.argv[1], sys.argv[2]
with open(body_file, encoding="utf-8") as handle:
    body = handle.read()
print(json.dumps({"name": "Kuro " + version, "body": body}))
PY
)"
    curl -sS -X PATCH "${API}/releases/${RELEASE_ID}" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Accept: application/vnd.github+json" \
        -H "Content-Type: application/json" \
        -d "${UPDATE_PAYLOAD}" >/dev/null
fi

ASSETS_JSON="$(curl -sS "${API}/releases/${RELEASE_ID}/assets" \
    -H "Authorization: Bearer ${TOKEN}" \
    -H "Accept: application/vnd.github+json")"

for name in Kuro.apk 0009-kuro-app.patch SHA256SUMS; do
    file="${DIST}/${name}"
    OLD_ID="$(printf '%s' "${ASSETS_JSON}" | python -c \
        'import json,sys
name = sys.argv[1]
try:
    assets = json.load(sys.stdin)
    print(next((a["id"] for a in assets if a.get("name") == name), ""))
except Exception:
    print("")' "${name}")"
    if [ -n "${OLD_ID}" ]; then
        curl -sS -X DELETE "${API}/releases/assets/${OLD_ID}" \
            -H "Authorization: Bearer ${TOKEN}" \
            -H "Accept: application/vnd.github+json" >/dev/null
    fi
    RESPONSE="$(curl -sS -X POST \
        "https://uploads.github.com/repos/${REPO}/releases/${RELEASE_ID}/assets?name=${name}" \
        -H "Authorization: Bearer ${TOKEN}" \
        -H "Accept: application/vnd.github+json" \
        -H "Content-Type: application/octet-stream" \
        --data-binary "@$(to_host_path "${file}")")"
    printf '%s' "${RESPONSE}" | python -c \
        'import json,sys
d = json.load(sys.stdin)
print("Subido:", d.get("name"), d.get("size", ""), "bytes")' \
        || {
            echo "Falló la subida de ${name}: ${RESPONSE}" >&2
            echo "Reintentá con: android/scripts/release-kuro.sh ${VERSION} --upload" >&2
            exit 1
        }
done

echo
echo "Release publicada: https://github.com/${REPO}/releases/tag/${TAG}"
