#!/usr/bin/env bash
set -eo pipefail
# Build all of msoy afresh; Ruffle is only built again if its source changed
docker build --no-cache-filter builder --progress=plain --network=host -t msoy-build . 2>&1 | tee build.log
docker create --name extract msoy-build
rm -rf ./packages/*
docker cp extract:/packages/ ./
docker rm extract