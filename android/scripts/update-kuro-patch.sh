#!/usr/bin/env bash
# Regenerates android/patches/kuro/0009-kuro-app.patch from the Kuro app tree.
#
# The base is the pinned Eden commit with patches 0001-0008 applied. The result
# is the diff between that base and the working tree of EDEN_DIR, including new
# and binary files. A fresh worktree is used, so EDEN_DIR is not modified.
#
# Usage: android/scripts/update-kuro-patch.sh [ruta-de-eden]
#   or:  EDEN_DIR=/otra/ruta android/scripts/update-kuro-patch.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
PATCHES="${ROOT}/android/patches/kuro"
EDEN="${1:-${EDEN_DIR:-${ROOT}/vendor/eden}}"
BASE_COMMIT="bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6"
OUT="${PATCHES}/0009-kuro-app.patch"

to_host_path() {
    if command -v cygpath >/dev/null 2>&1; then
        cygpath -m "$1"
    else
        printf '%s' "$1"
    fi
}

if [ ! -d "${EDEN}" ]; then
    echo "No existe ${EDEN}." >&2
    exit 1
fi
EDEN_HOST="$(to_host_path "$(cd "${EDEN}" && pwd)")"
if ! git -C "${EDEN_HOST}" rev-parse --git-dir >/dev/null 2>&1; then
    echo "${EDEN} no es un repositorio git." >&2
    exit 1
fi
TMP_POSIX="$(mktemp -d)"
TMP_HOST="$(to_host_path "${TMP_POSIX}")"
BASE="${TMP_HOST}/base"
VERIFY="${TMP_HOST}/verify"

cleanup() {
    git -C "${EDEN_HOST}" worktree remove --force "${BASE}" >/dev/null 2>&1 || true
    git -C "${EDEN_HOST}" worktree remove --force "${VERIFY}" >/dev/null 2>&1 || true
    rm -rf "${TMP_POSIX}"
}
trap cleanup EXIT

git -C "${EDEN_HOST}" worktree add --detach "${BASE}" "${BASE_COMMIT}" >/dev/null
for patch in "${PATCHES}"/*.patch; do
    name="$(basename "${patch}")"
    case "${name}" in
        0009-*) continue ;;
    esac
    git -C "${BASE}" apply "$(to_host_path "${patch}")"
done
git -C "${BASE}" add -A
git -C "${BASE}" -c user.name=Kuro -c user.email=kuro@localhost commit -qm base

git -C "${BASE}" --work-tree="${EDEN_HOST}" add -N -A . 2>/dev/null || true
git -C "${BASE}" --work-tree="${EDEN_HOST}" diff --binary > "${OUT}.tmp"
mv "${OUT}.tmp" "${OUT}"

# Check that the new patch applies to a clean base with 0001-0008, like patch-kuro.sh does.
git -C "${EDEN_HOST}" worktree add --detach "${VERIFY}" "${BASE_COMMIT}" >/dev/null
for patch in "${PATCHES}"/*.patch; do
    name="$(basename "${patch}")"
    case "${name}" in
        0009-*) continue ;;
    esac
    git -C "${VERIFY}" apply "$(to_host_path "${patch}")"
done
git -C "${VERIFY}" apply --check "$(to_host_path "${OUT}")"

COUNT="$(grep -c '^diff --git' "${OUT}")"
echo "Parche actualizado: ${OUT}"
echo "Archivos: ${COUNT}"
