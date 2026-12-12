#!/bin/sh
set -eu

./mvnw -q -DskipTests compile
touch /tmp/last-compile

./mvnw -q -DskipTests spring-boot:run &
app_pid=$!
trap 'kill "$app_pid" 2>/dev/null; wait "$app_pid"' INT TERM

while kill -0 "$app_pid" 2>/dev/null; do
  if find src -type f -newer /tmp/last-compile | grep -q .; then
    touch /tmp/last-compile
    ./mvnw -q -DskipTests compile || true
  fi
  sleep 1
done

wait "$app_pid"
