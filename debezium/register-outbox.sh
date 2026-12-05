#!/bin/sh
set -eu

service="${1:-orders}"
case "$service" in
    orders|kitchen) ;;
    *) echo "Unsupported service: $service" >&2; exit 1 ;;
esac
url="http://debezium:8083/connectors/$service-outbox"
echo "Registering $service outbox connector"
curl --fail-with-body --silent --show-error --connect-timeout 5 --max-time 30 \
    -X PUT -H "Content-Type: application/json" \
    --data-binary "@/config/$service-outbox.json" "$url/config"

echo
echo "Waiting for $service outbox connector and task"
attempt=0
status_file=$(mktemp)
trap 'rm -f "$status_file"' EXIT
while [ "$attempt" -lt 60 ]; do
    http_code=$(curl --silent --show-error --connect-timeout 5 --max-time 10 \
        --output "$status_file" --write-out '%{http_code}' "$url/status")
    status=$(cat "$status_file")
    case "$http_code" in
        200) ;;
        404)
            echo "Status not available yet for $service outbox; retrying"
            attempt=$((attempt + 1))
            sleep 2
            continue
            ;;
        *)
            echo "Status request failed (HTTP $http_code): $status" >&2
            exit 1
            ;;
    esac
    case "$status" in
        *'"state":"FAILED"'*)
            echo "$status" >&2
            exit 1
            ;;
    esac
    running=$(printf '%s' "$status" | grep -o '"state":"RUNNING"' | wc -l)
    if [ "$running" -ge 2 ]; then
        echo "$service outbox connector and task are RUNNING"
        exit 0
    fi
    attempt=$((attempt + 1))
    sleep 2
done
echo "Connector did not become ready: $status" >&2
exit 1
