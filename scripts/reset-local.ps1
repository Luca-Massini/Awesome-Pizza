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

Show-Phase "FASE 2: CONFERMA DELLA CANCELLAZIONE DEI DATI"
Write-Host "ATTENZIONE: verranno cancellati i dati dei database Orders e Kitchen e di Kafka."
$confirmation = Read-Host "Scrivi AZZERA per confermare"
if ($confirmation -cne "AZZERA") {
    Write-Host "Operazione annullata. Nessun dato cancellato."
    exit 0
}

Show-Phase "FASE 3: ARRESTO E CANCELLAZIONE DEI VOLUMI"
docker compose down --volumes
if ($LASTEXITCODE -ne 0) { throw "Azzeramento dell'ambiente locale fallito." }

Show-Phase "FASE 4: VERIFICA DELLO STATO DEI SERVIZI"
docker compose ps --all
if ($LASTEXITCODE -ne 0) { throw "Impossibile verificare lo stato dei servizi." }
Write-Host "Ambiente locale azzerato. Al prossimo avvio i volumi verranno ricreati."
