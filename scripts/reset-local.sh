#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."

show_phase() {
    printf '\n%s\n\n' "$1"
}

show_phase "FASE 1: VERIFICA DEI PREREQUISITI"
command -v docker >/dev/null || { echo "Docker non disponibile." >&2; exit 1; }
docker compose version >/dev/null

show_phase "FASE 2: CONFERMA DELLA CANCELLAZIONE DEI DATI"
echo "ATTENZIONE: verranno cancellati i dati dei database Orders e Kitchen e di Kafka."
read -r -p "Scrivi AZZERA per confermare: " confirmation
if [[ "$confirmation" != "AZZERA" ]]; then
    echo "Operazione annullata. Nessun dato cancellato."
    exit 0
fi

show_phase "FASE 3: ARRESTO E CANCELLAZIONE DEI VOLUMI"
docker compose down --volumes

show_phase "FASE 4: VERIFICA DELLO STATO DEI SERVIZI"
docker compose ps --all
echo "Ambiente locale azzerato. Al prossimo avvio i volumi verranno ricreati."
