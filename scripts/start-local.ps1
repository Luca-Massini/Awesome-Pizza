$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $projectRoot

$containerName = "awesome-pizza-kafka"
$topicName = "awesome-pizza.orders"

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    throw "Docker non è installato o non è disponibile nel PATH."
}

docker compose version *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Docker Compose non è disponibile."
}

docker compose up -d kafka
if ($LASTEXITCODE -ne 0) {
    throw "Impossibile avviare Kafka con Docker Compose."
}

Write-Host "Waiting for Kafka..."
$kafkaReady = $false
for ($attempt = 1; $attempt -le 60; $attempt++) {
    Start-Sleep -Seconds 2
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
    & .\mvnw.cmd spring-boot:run
} elseif (Get-Command mvn.cmd -ErrorAction SilentlyContinue) {
    & mvn.cmd spring-boot:run
} elseif (Get-Command mvn -ErrorAction SilentlyContinue) {
    & mvn spring-boot:run
} else {
    throw "Maven non trovato. Installare Maven o aggiungere Maven Wrapper al progetto."
}

exit $LASTEXITCODE
