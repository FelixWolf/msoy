#!/usr/bin/env bash
# Builds our patched Ruffle (projects/ruffle) and puts it into pages/js/ruffle.
#
# This is done by the "ruffle" stage of the Dockerfile, which build-prod.sh uses too. It's quick if
# the source hasn't changed. 'ant distall' runs this as well.
#
# CPUS limits how many jobs run at once, DEST is where to put the files.
set -euo pipefail
cd "$(dirname "$0")"

DEST="${DEST:-$PWD/pages/js/ruffle}"

OUT="$(mktemp -d)"
trap 'rm -rf "$OUT"' EXIT

DOCKER_BUILDKIT=1 docker build --network=host --build-arg RUFFLE_JOBS="${CPUS:-}" \
    --target ruffle --output "type=local,dest=$OUT" .

# File names contain hashes, so remove the old ones
mkdir -p "$DEST"
rm -f "$DEST"/*
cp "$OUT"/* "$DEST"/
echo "Done, see $DEST."
