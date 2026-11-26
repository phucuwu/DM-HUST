#!/bin/bash
set -u

java -XX:MaxRAMPercentage=70.0 -Duser.timezone=UTC -XX:+ExitOnOutOfMemoryError \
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