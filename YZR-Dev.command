#!/bin/sh
set -eu
cd "$(dirname "$0")"
export COMPOSE_FILE=compose.yaml:compose.dev.yaml
export YZR_DEV=1
exec sh ./YZR.command
