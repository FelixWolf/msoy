#!/usr/bin/env bash
docker build --no-cache --progress=plain --network=host -t msoy-build . 2>&1 | tee build.log
docker create --name extract msoy-build
rm -r ./packages/*
docker cp extract:/packages/ ./
docker rm extract