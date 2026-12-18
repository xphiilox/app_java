#!/bin/sh
set -eu
for i in $(seq 1 90); do
  if curl -fs http://127.0.0.1:8080/yzr >/dev/null; then break; fi
  sleep 2
done
sh tests/counts.sh
python3 tests/test.py
