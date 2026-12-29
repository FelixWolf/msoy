#!/usr/bin/env bash
# Builds our patched Ruffle (projects/ruffle) and puts it into pages/js/ruffle.
#
# The result is committed, so this is only needed after changing or updating Ruffle. Everything is
# built in Docker, on a copy of the source; build caches are kept in msoy-ruffle-* volumes.
#
# CPUS and MEMORY limit what the build may use.
set -euo pipefail
cd "$(dirname "$0")"

SRC="$PWD/projects/ruffle"
DEST="$PWD/pages/js/ruffle"

if [ ! -f "$SRC/core/src/isolation.rs" ]; then
    echo "projects/ruffle is missing, or lacks our patch." >&2
    echo "Run 'git submodule update --init projects/ruffle' first." >&2
    exit 1
fi

docker build -t msoy-ruffle-tools docker/ruffle

OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT

docker run --rm --cpus "${CPUS:-$(nproc)}" --memory "${MEMORY:-16g}" \
    -e CARGO_FEATURES=jpegxr -e OWNER="$(id -u):$(id -g)" \
    -v "$SRC:/src:ro" -v "$OUT:/out" \
    -v msoy-ruffle-work:/work -v msoy-ruffle-cargo:/root/.cargo/registry \
    -v msoy-ruffle-cargo-git:/root/.cargo/git \
    msoy-ruffle-tools bash -euc '
        rsync -a --delete --exclude .git --exclude /target --exclude node_modules --exclude dist \
            /src/ /work/
        cd /work/web
        rm -rf packages/*/dist
        npm ci
        # Two flavours: one for current browsers, and a fallback for old ones
        npm run build:dual-wasm
        cp packages/selfhosted/dist/* /out/
        chown -R "$OWNER" /out'

# File names contain hashes, so remove the old ones
if [ ! -f "$OUT/ruffle.js" ] || [ "$(ls "$OUT"/*.wasm | wc -l)" != 2 ]; then
    echo "The build is incomplete, keeping the current files." >&2
    exit 1
fi
mkdir -p "$DEST"
rm -f "$DEST"/*
cp "$OUT"/* "$DEST"/
echo "Done, see pages/js/ruffle."
