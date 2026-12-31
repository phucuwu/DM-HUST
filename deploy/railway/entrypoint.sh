#!/bin/bash
set -u

# Heap share of the container memory. Default 70 (Heroku, ContainerImageIT). Staging on a 512 MB
# instance sets it lower: measured there, the JVM alone reached about 460 MB at 70 (S3-F23 R4).
heap_percent="${DMS_JAVA_MAX_RAM_PERCENTAGE:-70.0}"
case "$heap_percent" in
  ''|*[!0-9.]*) echo "DMS_JAVA_MAX_RAM_PERCENTAGE must be a number" >&2; exit 64 ;;
esac

# app.jsa holds the classes parsed during the image build (see Dockerfile). If it is missing, damaged
# or from another JVM, java starts without it, only slower. VerifySharedSpaces checks it first:
# without that check a damaged archive can crash the JVM.
java -XX:MaxRAMPercentage="$heap_percent" -Duser.timezone=UTC -XX:+ExitOnOutOfMemoryError \
  -XX:SharedArchiveFile=/app/app.jsa -XX:+VerifySharedSpaces \
  -jar /app/app.jar --server.address=127.0.0.1 --server.port=8090 \
  --server.forward-headers-strategy=framework &
backend_pid=$!

caddy run --config /app/Caddyfile --adapter caddyfile &
proxy_pid=$!

stop() {
  kill "$backend_pid" "$proxy_pid" 2>/dev/null || true
  wait "$backend_pid" "$proxy_pid" 2>/dev/null || true
}

trap 'stop; exit 0' TERM INT
wait -n "$backend_pid" "$proxy_pid"
status=$?
stop
if [ "$status" -eq 0 ]; then
  exit 1
fi
exit "$status"