#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

show_phase() {
    printf '\n%s\n\n' "$1"
}

show_phase "FASE 1: VERIFICA DEI PREREQUISITI"
command -v docker >/dev/null || { echo "Docker non disponibile." >&2; exit 1; }
docker compose version >/dev/null

if [[ -x ./mvnw ]]; then
    MAVEN=./mvnw
elif command -v mvn >/dev/null; then
    MAVEN=mvn
else
    echo "Maven non disponibile." >&2
    exit 1
fi

show_phase "FASE 2: VERIFICA DELLA CONFIGURAZIONE DOCKER COMPOSE"
docker compose config --quiet

show_phase "FASE 3: BUILD E TEST DEI MICROSERVIZI"
"$MAVEN" clean verify

show_phase "FASE 4: BUILD DELLE IMMAGINI DEI MICROSERVIZI"
docker compose build orders-service kitchen-service

show_phase "FASE 5: AVVIO DEI MICROSERVIZI, DATABASE E KAFKA"
if ! docker compose up -d --no-build --wait --wait-timeout 240; then
    docker compose logs --tail 100 orders-service kitchen-service kafka debezium debezium-init debezium-kitchen-init
    exit 1
fi

if ! docker compose wait debezium-init debezium-kitchen-init; then
    docker compose logs --tail 100 debezium debezium-init debezium-kitchen-init
    exit 1
fi

show_phase "FASE 6: VERIFICA DELLO STATO DEI SERVIZI"
docker compose ps
echo "Servizi pronti. Porte configurabili in .env (default Orders 8080, Kitchen 8081)."
echo "Log: docker compose logs -f orders-service kitchen-service"
echo "Arresto, senza cancellare dati: bash ./scripts/stop-local.sh"
