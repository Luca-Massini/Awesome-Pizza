#!/usr/bin/env bash

set -euo pipefail

PROJECT_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$PROJECT_ROOT"

CONTAINER_NAME="${KAFKA_CONTAINER:-awesome-pizza-kafka}"
TOPIC_NAME="${KAFKA_TOPIC:-awesome-pizza.orders}"

show_phase() {
    printf '\n\n========================================\n%s\n========================================\n\n\n' "$1"
}

show_phase "FASE 1: VERIFICA DEI PREREQUISITI DOCKER"
if ! command -v docker >/dev/null 2>&1; then
    echo "Docker non è installato o non è disponibile nel PATH." >&2
    exit 1
fi

if ! docker compose version >/dev/null 2>&1; then
    echo "Docker Compose non è disponibile." >&2
    exit 1
fi

show_phase "FASE 2: AVVIO DI POSTGRESQL E KAFKA"
docker compose up -d kafka postgres

show_phase "FASE 3: ATTESA DI POSTGRESQL"
POSTGRES_READY=false
for _ in $(seq 1 60); do
    if docker compose exec -T postgres sh -c 'pg_isready -h 127.0.0.1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' \
        >/dev/null 2>&1; then
        POSTGRES_READY=true
        break
    fi
    sleep 2
done

if [[ "$POSTGRES_READY" != true ]]; then
    docker compose logs --tail 100 postgres
    echo "PostgreSQL did not become ready within the expected time." >&2
    exit 1
fi

show_phase "FASE 4: ATTESA DI KAFKA"
KAFKA_READY=false
for _ in $(seq 1 60); do
    if MSYS_NO_PATHCONV=1 docker exec "$CONTAINER_NAME" /opt/kafka/bin/kafka-topics.sh \
        --bootstrap-server localhost:9092 \
        --list >/dev/null 2>&1; then
        KAFKA_READY=true
        break
    fi
    sleep 2
done

if [[ "$KAFKA_READY" != true ]]; then
    docker compose logs --tail 100 kafka
    echo "Kafka did not become ready within the expected time." >&2
    exit 1
fi

show_phase "FASE 5: CREAZIONE DEL TOPIC KAFKA"
MSYS_NO_PATHCONV=1 docker exec "$CONTAINER_NAME" /opt/kafka/bin/kafka-topics.sh \
    --create \
    --if-not-exists \
    --topic "$TOPIC_NAME" \
    --bootstrap-server localhost:9092 \
    --partitions 1 \
    --replication-factor 1

if [[ -x "./mvnw" ]]; then
    MAVEN="./mvnw"
elif command -v mvn >/dev/null 2>&1; then
    MAVEN="mvn"
else
    echo "Maven was not found. Install Maven or add Maven Wrapper to the project." >&2
    exit 1
fi

show_phase "FASE 6: BUILD E TEST MAVEN (CLEAN INSTALL)"
"$MAVEN" clean install
show_phase "FASE 7: AVVIO DEL MICROSERVIZIO"
"$MAVEN" spring-boot:run
