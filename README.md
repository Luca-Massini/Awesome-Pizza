# Awesome Pizza

Awesome Pizza gestisce gli ordini di una pizzeria senza richiedere la
registrazione dei clienti. Il cliente ordina le pizze, riceve un codice ordine
e potrà seguirne lo stato fino al completamento. Il pizzaiolo potrà consultare
la coda, prendere in carico un ordine alla volta e completarlo prima di passare
al successivo.

- **Microservizio Orders (`orders-service`)**: gestisce la creazione degli ordini
  ed espone le API per consultarne lo stato.
- **Microservizio Kitchen (`kitchen-service`)**: riceve gli ordini ed espone le API
  per la gestione della coda del pizzaiolo.

## Prerequisiti

- **Java 21** e **Maven 3.9+** disponibili nel PATH.
- **Docker con Docker Compose**, con supporto al comando `docker compose wait`.
  Su Windows/macOS, Docker Desktop deve essere avviato.
- **PowerShell** per lo script Windows oppure **Bash** su Linux, macOS o Git Bash.

## Avvio del progetto

Eseguire dalla root del repository.

**Windows — PowerShell:**

```powershell
.\scripts\start-local.ps1
```

**Bash — Linux, macOS o Git Bash su Windows:**

```bash
bash ./scripts/start-local.sh
```

Gli script eseguono build e test, costruiscono le immagini e avviano i due
microservizi, PostgreSQL, Kafka e Debezium, attendendo la registrazione dei
connettori. Le migrazioni dei database vengono applicate automaticamente.

| Microservizio | URL locale predefinito |
|---|---|
| Orders | `http://localhost:8080` |
| Kitchen | `http://localhost:8081` |

Le porte possono essere modificate tramite `ORDERS_PORT` e `KITCHEN_PORT` in `.env`.

Per vedere i log:

```sh
docker compose logs -f orders-service kitchen-service
```

Per fermare il progetto **senza cancellare i dati**:

```sh
docker compose down
```

## API

I body di richiesta e risposta sono JSON, salvo gli stream SSE
(`text/event-stream`). `orderId` identifica l'ordine ed è restituito dalla POST
di creazione.

**Stato attuale:** solo `POST /api/v1/orders` è implementato. Gli altri endpoint
sono stub e restituiscono `501 Not Implemented` con:

```json
{
  "code": "NOT_IMPLEMENTED",
  "message": "Not implemented yet"
}
```

Per gli endpoint stub, gli output descritti sotto rappresentano i contratti
previsti, non risposte già disponibili.

### Orders — ordini cliente

Base URL locale: `http://localhost:8080`.

| Metodo | Endpoint | Descrizione | Input | Output di successo |
|---|---|---|---|---|
| POST | `/api/v1/orders` | Crea un ordine | Body con lista `items`, ciascuno con `pizza` e `quantity` | `202 Accepted`: `orderId` e `status` |
| GET | `/api/v1/orders/{orderId}` | Consulta lo stato dell'ordine | `orderId` nel percorso, nessun body | `200 OK`: `orderId` e `status` |
| GET | `/api/v1/orders/{orderId}/stream` | Segue gli aggiornamenti dello stato | `orderId` nel percorso, nessun body | `200 OK`: connessione SSE; formato degli eventi non ancora definito |

#### Creazione ordine

La lista `items` deve contenere almeno una voce. Ogni voce richiede un nome
`pizza` non vuoto e una `quantity` intera maggiore di zero. Pizze inesistenti
o fuori menu comportano il rifiuto dell'intero ordine con `400 Bad Request`.

Esempio di input:

```json
{
  "items": [
    { "pizza": "Margherita", "quantity": 2 },
    { "pizza": "Marinara", "quantity": 1 }
  ]
}
```

Esempio di output (`202 Accepted`):

```json
{
  "orderId": "64b7af4f-3b3c-4ce1-8088-a447df61c795",
  "status": "PENDING_CONFIRMATION"
}
```

L'accettazione non indica che le pizze siano pronte. Gli stati definiti sono
`PENDING_CONFIRMATION`, `CONFIRMED`, `IN_PREPARATION` e `COMPLETED`.
La consultazione e gli aggiornamenti dello stato via API non sono ancora implementati.

### Kitchen — ordini pizzaiolo

Base URL locale: `http://localhost:8081`.

| Metodo | Endpoint | Descrizione | Input | Output di successo previsto |
|---|---|---|---|---|
| GET | `/api/v1/pizzaiolo/orders` | Consulta la coda degli ordini | Nessun body | `200 OK`: lista di oggetti con `orderId` e `status` |
| GET | `/api/v1/pizzaiolo/orders/stream` | Segue gli aggiornamenti della coda | Nessun body | `200 OK`: connessione SSE; formato degli eventi non ancora definito |
| POST | `/api/v1/pizzaiolo/orders/claim-next` | Prende in carico il prossimo ordine disponibile | Nessun body | `200 OK`: `orderId`, `status` e lista `pizzas` |
| POST | `/api/v1/pizzaiolo/orders/{orderId}/complete` | Segna l'ordine come completato | `orderId` nel percorso, nessun body | `200 OK`: `orderId` e `status` |

Esempio di output previsto per la coda:

```json
[
  {
    "orderId": "64b7af4f-3b3c-4ce1-8088-a447df61c795",
    "status": "CONFIRMED"
  }
]
```

Esempio di output previsto per la presa in carico:

```json
{
  "orderId": "64b7af4f-3b3c-4ce1-8088-a447df61c795",
  "status": "IN_PREPARATION",
  "pizzas": [
    {
      "name": "Margherita",
      "quantity": 2,
      "ingredients": ["pomodoro", "mozzarella", "basilico"]
    }
  ]
}
```

Ogni pizza contiene nome, quantità e ingredienti necessari alla preparazione.
Il completamento prevede una risposta con lo stesso `orderId` e stato `COMPLETED`.
Il comportamento in caso di coda vuota o ordine non completabile sarà definito
con l'implementazione di questi endpoint.
