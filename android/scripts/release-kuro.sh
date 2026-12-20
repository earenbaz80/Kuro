#!/usr/bin/env bash
# Prepares a Kuro release from this fork.
#
# Local mode (default):
#   1. Sets versionName in src/android/app/build.gradle.kts.
#   2. Builds the APK (fast when the native libraries already exist).
#   3. Copies Kuro.apk and SHA256SUMS to dist/vX.Y.Z/.
#
# Upload mode (--upload): also commits the versionName change, creates the tag
# vX.Y.Z, pushes the current branch and the tag, and creates or updates the
# GitHub release with Kuro.apk and SHA256SUMS. Needs GITHUB_TOKEN or a stored
# git credential for github.com. Nothing is pushed without --upload.
#
# Usage:
#   android/scripts/release-kuro.sh 1.1.3
#   android/scripts/release-kuro.sh 1.1.3 --upload
#
# Needs git, curl, python, sha256sum and a working APK build environment
# (JDK 21, Android SDK; see android/BUILD_KURO_APK.md).
#
# Env vars (all optional):
#   EDEN_DIR        tree to build (default: repository root)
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

# The repository already contains Eden and the Kuro app; EDEN_DIR is optional.
EDEN="${EDEN_DIR:-${ROOT}}"

to_host_path() {
    if command -v cygpath >/dev/null 2>&1; then
        cygpath -m "$1"
    else
        printf '%s' "$1"
    fi
}
ROOT_HOST="$(to_host_path "${ROOT}")"

GRADLE_FILE="${EDEN}/src/android/app/build.gradle.kts"
if [ ! -f "${GRADLE_FILE}" ]; then
    echo "No existe ${GRADLE_FILE}. Si definiste EDEN_DIR, apuntalo a la raíz del fork." >&2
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

echo "1/3 Versión ${VERSION}..."
set_version "${GRADLE_FILE}"

echo "2/3 Compilando APK..."
APK_DIR="${EDEN}/src/android/app/build/outputs/apk/mainline/release"
if [ "${SKIP_BUILD:-0}" != "1" ]; then
    HAVE_NATIVE="$(find "${EDEN}/src/android/app/build/intermediates" \
        -name 'libyuzu-android.so' -print -quit 2>/dev/null || true)"
    if [ "${FULL_BUILD:-0}" = "1" ] || [ -z "${HAVE_NATIVE}" ]; then
        EDEN_DIR="$(to_host_path "${EDEN}")" \
            bash "${ROOT}/android/scripts/build-kuro-apk.sh"
    else
        EDEN_DIR="$(to_host_path "${EDEN}")" \
            bash "${ROOT}/android/scripts/build-kuro-apk-fast.sh"
    fi
fi
if [ ! -f "${APK_DIR}/Kuro.apk" ]; then
    echo "No encuentro ${APK_DIR}/Kuro.apk." >&2
    exit 1
fi

echo "3/3 Preparando dist/v${VERSION}..."
DIST="${ROOT}/dist/v${VERSION}"
mkdir -p "${DIST}"
cp -f "${APK_DIR}/Kuro.apk" "${DIST}/Kuro.apk"
(cd "${DIST}" && sha256sum Kuro.apk > SHA256SUMS)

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
if [ "${CURRENT_BRANCH}" = "HEAD" ]; then
    echo "Estás en un checkout separado (detached HEAD). Cambiate a una rama antes de publicar." >&2
    exit 1
fi
if [ "${CURRENT_BRANCH}" != "main" ]; then
    echo "Aviso: se publica desde la rama ${CURRENT_BRANCH}, no desde main."
fi
DIRTY="$(git -C "${ROOT_HOST}" status --porcelain --untracked-files=no \
    | grep -vE ' src/android/app/build\.gradle\.kts$' || true)"
if [ -n "${DIRTY}" ]; then
    echo "Hay cambios sin commitear. Commitealos antes de publicar:" >&2
    echo "${DIRTY}" >&2
    exit 1
fi
if git -C "${ROOT_HOST}" ls-files --error-unmatch "${GRADLE_FILE}" >/dev/null 2>&1; then
    git -C "${ROOT_HOST}" add "${GRADLE_FILE}"
    if ! git -C "${ROOT_HOST}" diff --cached --quiet; then
        git -C "${ROOT_HOST}" commit -m "chore(release): Kuro v${VERSION}"
    fi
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
git -C "${ROOT_HOST}" push origin "HEAD:${CURRENT_BRANCH}" "refs/tags/v${VERSION}"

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
        echo "- SHA256SUMS (hash del APK)"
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

for name in Kuro.apk SHA256SUMS; do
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
