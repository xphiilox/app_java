#!/bin/sh
set -eu
docker compose exec -T yzr sh -c '
set -e
cat >/tmp/Counts.java
cp=/tom/webapps/ROOT/WEB-INF/classes:/tom/lib/*
/jdk/bin/javac -cp "$cp" -d /tmp /tmp/Counts.java
/jdk/bin/java -cp "/tmp:$cp" yzr.Counts
' <tests/Counts.java
