$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

$containerName = "awesome-pizza-kafka"
$topicName = "awesome-pizza.orders"

function Show-Phase($message) {
    Write-Host "`n`n========================================"
    Write-Host $message
    Write-Host "========================================`n`n"
}

Show-Phase "FASE 1: VERIFICA DEI PREREQUISITI DOCKER"
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "Docker non è installato o non è disponibile nel PATH."
}

docker compose version *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Docker Compose non è disponibile."
}

Show-Phase "FASE 2: AVVIO DI POSTGRESQL E KAFKA"
docker compose up -d kafka postgres
if ($LASTEXITCODE -ne 0) {
    throw "Impossibile avviare Kafka e PostgreSQL con Docker Compose."
}

Show-Phase "FASE 3: ATTESA DI POSTGRESQL"
$postgresReady = $false
for ($attempt = 1; $attempt -le 60; $attempt++) {
    & docker compose exec -T postgres sh -c 'pg_isready -h 127.0.0.1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' *> $null
    if ($LASTEXITCODE -eq 0) {
        $postgresReady = $true
        break
    }
    Start-Sleep -Seconds 2
}

if (-not $postgresReady) {
    docker compose logs --tail 100 postgres
    throw "PostgreSQL non è diventato disponibile entro il tempo previsto."
}

Show-Phase "FASE 4: ATTESA DI KAFKA"
$kafkaReady = $false
for ($attempt = 1; $attempt -le 60; $attempt++) {
    Start-Sleep -Seconds 2
    Show-Phase "FASE 5: CREAZIONE DEL TOPIC KAFKA"
    & docker exec $containerName /opt/kafka/bin/kafka-topics.sh `
        --bootstrap-server localhost:9092 `
        --list *> $null
    if ($LASTEXITCODE -eq 0) {
        $kafkaReady = $true
        break
    }
}

if (-not $kafkaReady) {
    docker compose logs --tail 100 kafka
    throw "Kafka non è diventato disponibile entro il tempo previsto."
}

& docker exec $containerName /opt/kafka/bin/kafka-topics.sh `
    --create `
    --if-not-exists `
    --topic $topicName `
    --bootstrap-server localhost:9092 `
    --partitions 1 `
    --replication-factor 1

if ($LASTEXITCODE -ne 0) {
    throw "Impossibile creare il topic '$topicName'."
}

if (Test-Path ".\mvnw.cmd") {
    $maven = ".\mvnw.cmd"
} elseif (Get-Command mvn.cmd -ErrorAction SilentlyContinue) {
    $maven = "mvn.cmd"
} elseif (Get-Command mvn -ErrorAction SilentlyContinue) {
    $maven = "mvn"
} else {
    throw "Maven non trovato. Installare Maven o aggiungere Maven Wrapper al progetto."
}

Show-Phase "FASE 6: BUILD E TEST MAVEN (CLEAN INSTALL)"
& $maven clean install
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Show-Phase "FASE 7: AVVIO DEL MICROSERVIZIO"
& $maven spring-boot:run
exit $LASTEXITCODE
