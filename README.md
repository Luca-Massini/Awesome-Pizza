# Awesome-Pizza

## Requisiti

- Java 21 (compatibile con Java 17+).
- Maven 3.9 o Maven Wrapper.
- Docker Desktop su Windows/macOS oppure Docker Engine e Docker Compose su Linux.
- Bash su macOS/Linux; su Windows è possibile usare Git Bash o WSL.
- PowerShell 7 per utilizzare lo script `.ps1` su Windows, macOS o Linux.

## Sviluppo locale

### Kafka

Dalla root del progetto, avvia Kafka, crea il topic e avvia l'applicazione
Spring Boot con PowerShell:

```powershell
.\scripts\start-local.ps1
```

Su macOS/Linux, con PowerShell 7:

```bash
pwsh ./scripts/start-local.ps1
```

Lo script PowerShell è compatibile con Windows, macOS e Linux tramite
PowerShell 7 (`pwsh`).

Da Git Bash:

```bash
bash ./scripts/start-local.sh
```

Entrambi gli script:

1. avviano Kafka in background;
2. attendono che il broker sia disponibile;
3. creano il topic `awesome-pizza.orders` se non esiste;
4. avviano l'applicazione con Maven Wrapper o Maven.

L'applicazione sarà disponibile su:

```text
http://localhost:8080
```

Per fermare l'applicazione, premi `Ctrl+C` nel terminale in cui è in esecuzione.

Per avviare manualmente solo Kafka:

```bash
docker compose up -d
```

Controlla i log:

```bash
docker compose logs -f kafka
```

Crea il topic degli ordini:

```bash
docker exec awesome-pizza-kafka /opt/kafka/bin/kafka-topics.sh --create --if-not-exists --topic awesome-pizza.orders --bootstrap-server localhost:9092 --partitions 1 --replication-factor 1
```

Ferma il container mantenendo i dati:

```bash
docker compose down
```

Ferma il container e cancella anche i volumi:

```bash
docker compose down -v
```

## API REST

Base URL:

```text
/api/v1
```

### Ordini cliente

| Metodo | Endpoint | Descrizione |
|---|---|---|
| `POST` | `/orders` | Accetta un nuovo ordine e restituisce `202 Accepted` |
| `GET` | `/orders/{orderId}` | Restituisce lo stato dell'ordine |
| `GET` | `/orders/{orderId}/stream` | Stream SSE degli aggiornamenti dell'ordine |

Payload per la creazione:

```json
{
  "items": [
    {
      "pizza": "Margherita",
      "quantity": 2
    }
  ]
}
```

Risposta di accettazione:

```json
{
  "orderId": "ORD-123",
  "status": "RECEIVED"
}
```

### Ordini pizzaiolo

| Metodo | Endpoint | Descrizione |
|---|---|---|
| `GET` | `/pizzaiolo/orders` | Restituisce la coda degli ordini |
| `GET` | `/pizzaiolo/orders/stream` | Stream SSE degli aggiornamenti della coda |
| `POST` | `/pizzaiolo/orders/claim-next` | Prende in carico il prossimo ordine disponibile |
| `POST` | `/pizzaiolo/orders/{orderId}/complete` | Completa l'ordine indicato |

Risposta di presa in carico:

```json
{
  "orderId": "ORD-123",
  "status": "IN_PREPARATION",
  "pizzas": [
    {
      "name": "Margherita",
      "quantity": 2,
      "ingredients": [
        "pomodoro",
        "mozzarella",
        "basilico"
      ]
    }
  ]
}
```

Gli endpoint sono attualmente collegati a command stub e restituiscono
`NOT_IMPLEMENTED` fino all'implementazione della logica applicativa.