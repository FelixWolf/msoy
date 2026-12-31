#!/usr/bin/env bash
set -e
docker build --network=host --build-arg DEPLOYMENT=test --build-arg DEV_DEPLOYMENT=true -t msoy-test .
docker create --name extract msoy-test
rm -rf ./packages/*
docker cp extract:/packages/ ./
docker rm extract