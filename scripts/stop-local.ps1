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

Show-Phase "FASE 2: ARRESTO DEI MICROSERVIZI, DATABASE E KAFKA"
docker compose down
if ($LASTEXITCODE -ne 0) { throw "Arresto dell'ambiente locale fallito." }

Show-Phase "FASE 3: VERIFICA DELLO STATO DEI SERVIZI"
docker compose ps --all
if ($LASTEXITCODE -ne 0) { throw "Impossibile verificare lo stato dei servizi." }
Write-Host "Ambiente locale fermato. Volumi e dati conservati."
