# Awesome-Pizza

## Outbox Kitchen e Debezium

Kitchen registra ordine `CONFIRMED`, evento ricevuto e `ORDER_CONFIRMED` nella
stessa transazione. Le riconsegne sono riconosciute tramite `eventId`; l'offset
Kafka viene confermato dopo il commit DB.

Lo stesso worker Debezium ospita due connettori indipendenti:
`orders-outbox` e `kitchen-outbox`. Il secondo legge solo `public.outbox` del
database Kitchen e pubblica su `awesome-pizza.kitchen-events`, con chiave
`order_id`, contenuto JSON di `payload` e header `eventId` / `eventType`.
Slot e publication sono dedicati a Kitchen; le password arrivano dall'ambiente.

`debezium/register-outbox.sh orders|kitchen` registra il connettore e attende
che connettore e task siano `RUNNING`. I due servizi init di Compose lo eseguono
dopo le migrazioni dei rispettivi servizi; gli script di avvio ne attendono l'esito.

Al prossimo avvio Compose ricrea Kitchen DB con WAL logico, conservando il volume.
Non occorre cancellare dati. Il primo snapshot include anche gli eventi outbox
esistenti; la consegna resta at-least-once e `published_at` non viene aggiornato.
Il consumer delle conferme nel servizio Orders non e ancora implementato.

## Requisiti

- Java 21 (compatibile con Java 17+).
- Maven 3.9 o Maven Wrapper.
- Docker Desktop su Windows/macOS oppure Docker Engine e Docker Compose su Linux.
- Bash su macOS/Linux; su Windows è possibile usare Git Bash o WSL.
- PowerShell 7 per utilizzare lo script `.ps1` su Windows, macOS o Linux.

## Sviluppo locale

### Avvio

Dalla root del progetto, avvia PostgreSQL e Kafka, crea il topic e avvia
l'applicazione Spring Boot con PowerShell:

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

1. avviano PostgreSQL e Kafka in background;
2. attendono che entrambi siano disponibili;
3. creano il topic `awesome-pizza.orders` se non esiste;
4. eseguono `clean install` con Maven Wrapper o Maven, inclusi i test;
5. avviano l'applicazione solo se la build ha successo.

All'avvio dell'applicazione Flyway crea lo schema, inclusa la tabella `outbox`,
e inserisce il catalogo iniziale. Le migrazioni vengono applicate una sola volta
per database. L'outbox non è ancora collegata alla creazione degli ordini
né a un publisher Kafka.

NB: Se hai già avviato una versione locale precedente con migrazioni diverse,
Flyway segnalerà una differenza nei checksum: queste migrazioni iniziali
richiedono un database nuovo e vuoto. Il volume PostgreSQL esistente conserva
i suoi dati e non viene aggiornato automaticamente modificando gli script.

L'applicazione sarà disponibile su:

```text
http://localhost:8080
```

Per fermare l'applicazione, premi `Ctrl+C` nel terminale in cui è in esecuzione.

Per avviare manualmente PostgreSQL e Kafka:

```bash
docker compose up -d
```

Le impostazioni predefinite, destinate solo allo sviluppo locale, sono:
host `localhost`, porta `5432`, database `awesomepizza`, utente `awesomepizza`
e password `awesomepizza`. Possono essere cambiate tramite le variabili
`POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER` e `POSTGRES_PASSWORD`, impostate
nell'ambiente prima di avviare sia Compose sia l'applicazione.

Per accedere al database, dopo aver avviato anche l'applicazione almeno una
volta per eseguire le migrazioni:

```bash
docker compose exec postgres psql -U awesomepizza -d awesomepizza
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

Ferma i container e cancella anche i volumi, **inclusi tutti i dati PostgreSQL
e Kafka**:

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