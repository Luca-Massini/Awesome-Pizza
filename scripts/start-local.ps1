$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)

function Show-Phase([string]$message) {
    Write-Host "`n$message`n"
}

Show-Phase "FASE 1: VERIFICA DEI PREREQUISITI"
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "Docker non disponibile nel PATH."
}
docker compose version *> $null
if ($LASTEXITCODE -ne 0) { throw "Docker Compose non disponibile." }

if (Test-Path ".\mvnw.cmd") {
    $maven = ".\mvnw.cmd"
} elseif (Get-Command mvn -ErrorAction SilentlyContinue) {
    $maven = "mvn"
} else {
    throw "Maven non trovato. Installare Maven o aggiungere Maven Wrapper al progetto."
}

Show-Phase "FASE 2: VERIFICA DELLA CONFIGURAZIONE DOCKER COMPOSE"
docker compose config --quiet
if ($LASTEXITCODE -ne 0) { throw "Configurazione Docker Compose non valida." }

Show-Phase "FASE 3: BUILD E TEST DEI MICROSERVIZI"
& $maven clean verify
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

Show-Phase "FASE 4: BUILD DELLE IMMAGINI DEI MICROSERVIZI"
docker compose build orders-service kitchen-service
if ($LASTEXITCODE -ne 0) { throw "Build delle immagini dei microservizi fallita." }

Show-Phase "FASE 5: AVVIO DEI MICROSERVIZI, DATABASE E KAFKA"
docker compose up -d --no-build --wait --wait-timeout 240
if ($LASTEXITCODE -ne 0) {
    docker compose logs --tail 100 orders-service kitchen-service kafka debezium debezium-init debezium-kitchen-init
    throw "Avvio fallito o servizi non pronti."
}

docker compose wait debezium-init debezium-kitchen-init
if ($LASTEXITCODE -ne 0) {
    docker compose logs --tail 100 debezium debezium-init debezium-kitchen-init
    throw "Registrazione dei connettori Debezium fallita."
}

Show-Phase "FASE 6: VERIFICA DELLO STATO DEI SERVIZI"
docker compose ps
if ($LASTEXITCODE -ne 0) { throw "Impossibile verificare lo stato dei servizi." }
Write-Host "Servizi pronti. Porte configurabili in .env (default Orders 8080, Kitchen 8081)."
Write-Host "Log: docker compose logs -f orders-service kitchen-service"
Write-Host "Arresto, senza cancellare dati: .\scripts\stop-local.ps1"
