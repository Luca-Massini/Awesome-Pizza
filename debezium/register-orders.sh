#!/bin/sh
set -eu

url="http://debezium:8083/connectors/orders-outbox"
echo "Registering Orders outbox connector"
curl --fail-with-body --silent --show-error --connect-timeout 5 --max-time 30 \
    -X PUT -H "Content-Type: application/json" \
    --data-binary @/config/orders-outbox.json "$url/config"

echo
echo "Waiting for Orders outbox connector and task"
attempt=0
while [ "$attempt" -lt 60 ]; do
    status=$(curl --fail-with-body --silent --show-error --connect-timeout 5 --max-time 10 "$url/status")
    case "$status" in
        *'"state":"FAILED"'*)
            echo "$status" >&2
            exit 1
            ;;
    esac
    running=$(printf '%s' "$status" | grep -o '"state":"RUNNING"' | wc -l)
    if [ "$running" -ge 2 ]; then
        echo "Orders outbox connector and task are RUNNING"
        exit 0
    fi
    attempt=$((attempt + 1))
    sleep 2
done
echo "Connector did not become ready: $status" >&2
exit 1
