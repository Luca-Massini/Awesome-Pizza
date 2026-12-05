#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

show_phase() {
    printf '\n%s\n\n' "$1"
}

show_phase "FASE 1: VERIFICA DEI PREREQUISITI"
command -v docker >/dev/null || { echo "Docker non disponibile." >&2; exit 1; }
docker compose version >/dev/null

show_phase "FASE 2: ARRESTO DEI MICROSERVIZI, DATABASE E KAFKA"
docker compose down

show_phase "FASE 3: VERIFICA DELLO STATO DEI SERVIZI"
docker compose ps --all
echo "Ambiente locale fermato. Volumi e dati conservati."
