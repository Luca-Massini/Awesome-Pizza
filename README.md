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

- Java 21 e Maven 3.9+ disponibili nel PATH.
- Docker con Docker Compose e supporto al comando `docker compose wait`.
  Su Windows e macOS, avviare Docker Desktop.
- PowerShell su Windows oppure Bash su Linux, macOS o Git Bash.

## Avvio del progetto

Dalla root del repository:

**Windows — PowerShell**

```powershell
.\scripts\start-local.ps1
```

**Linux, macOS o Git Bash**

```bash
bash ./scripts/start-local.sh
```

Gli script eseguono build e test, costruiscono le immagini e avviano i
microservizi, PostgreSQL, Kafka e Debezium. Le migrazioni dei database e la
registrazione dei connettori vengono eseguite automaticamente.

| Servizio | URL predefinito |
|---|---|
| Orders | `http://localhost:8080` |
| Kitchen | `http://localhost:8081` |

Le porte possono essere modificate tramite `ORDERS_PORT` e `KITCHEN_PORT` in `.env`.
Tutti i comandi seguenti si eseguono dalla root del repository.

### Arresto dell'ambiente

Per fermare i servizi mantenendo i volumi e i dati:

**Windows — PowerShell**

```powershell
.\scripts\stop-local.ps1
```

**Linux, macOS o Git Bash**

```bash
bash ./scripts/stop-local.sh
```

### Azzeramento dell'ambiente

Per fermare i servizi e cancellare i volumi dell'ambiente locale:

**Windows — PowerShell**

```powershell
.\scripts\reset-local.ps1
```

**Linux, macOS o Git Bash**

```bash
bash ./scripts/reset-local.sh
```

**Attenzione:** il reset cancella i dati dei database Orders e Kitchen e di
Kafka. Lo script chiede di digitare `AZZERA` per confermare; qualsiasi altra
risposta annulla l'operazione. Al successivo avvio i volumi vengono ricreati.

### Test con Postman

Importa in Postman la collection
[`Awesome-Pizza.postman_collection.json`](postman/Awesome-Pizza.postman_collection.json)
e l'environment
[`Awesome-Pizza.local.postman_environment.json`](postman/Awesome-Pizza.local.postman_environment.json),
poi seleziona **Awesome Pizza - locale**. Se necessario, aggiorna le variabili
`ordersBaseUrl` e `kitchenBaseUrl` con le porte configurate.

La collection propone **casi d'uso realistici** e **scenari tecnici**.

## API

I body sono JSON, ad eccezione dello stream SSE. `orderId` è il codice
restituito alla creazione dell'ordine. Gli stati possibili sono
`PENDING_CONFIRMATION`, `CONFIRMED`, `IN_PREPARATION` e `COMPLETED`.

### Orders — `http://localhost:8080`

#### `POST /api/v1/orders`

Crea un ordine e restituisce il codice e lo stato iniziale. La risposta
`202 Accepted` indica che l'ordine è stato accettato, non ancora completato.

Header richiesti:

```text
Content-Type: application/json
Idempotency-Key: 750448b5-eefe-4d12-87ed-e4d812ec184b
```

La chiave deve essere un UUID in formato canonico. Per tre ore, ripetere una
richiesta con la stessa chiave e lo stesso body restituisce la risposta
originale; usare la stessa chiave con un body diverso restituisce
`409 Conflict` con codice `IDEMPOTENCY_KEY_CONFLICT`. Dopo la scadenza,
la chiave può essere riutilizzata per un nuovo ordine.

**Body di input**

```json
{
  "items": [
    { "pizza": "Margherita", "quantity": 2 },
    { "pizza": "Marinara", "quantity": 1 }
  ]
}
```

La lista deve contenere almeno una pizza; ogni nome deve essere presente e
disponibile nel menu e ogni quantità deve essere un intero positivo. Una
richiesta non valida restituisce `400 Bad Request`.

**Output — `202 Accepted`**

```json
{
  "orderId": "64b7af4f-3b3c-4ce1-8088-a447df61c795",
  "status": "PENDING_CONFIRMATION"
}
```

#### `GET /api/v1/orders/{orderId}`

Consulta lo stato attuale dell'ordine. Non richiede un body.

**Output — `200 OK`**

```json
{
  "orderId": "64b7af4f-3b3c-4ce1-8088-a447df61c795",
  "status": "CONFIRMED"
}
```

Se l'ordine non esiste, restituisce `404 Not Found` con codice `ORDER_NOT_FOUND`.

#### `GET /api/v1/orders/{orderId}/stream`

Apre uno stream SSE (`text/event-stream`). Non richiede un body. Invia subito
lo stato attuale dell'ordine e successivamente gli aggiornamenti; l'evento si
chiama `order-status`. Lo stream rappresenta lo stato corrente e non garantisce
la consegna di ogni eventuale stato intermedio.

**Output — `200 OK`, esempio di eventi SSE**

```text
event:order-status
data:{"orderId":"64b7af4f-3b3c-4ce1-8088-a447df61c795","status":"CONFIRMED"}

event:order-status
data:{"orderId":"64b7af4f-3b3c-4ce1-8088-a447df61c795","status":"IN_PREPARATION"}
```

Se l'ordine non esiste, restituisce `404 Not Found` con codice `ORDER_NOT_FOUND`.

### Kitchen — `http://localhost:8081`

#### `GET /api/v1/pizzaiolo/orders`

Restituisce la coda degli ordini confermati in attesa di essere presi in
carico. Non richiede un body; se la coda è vuota, restituisce `[]`.

**Output — `200 OK`**

```json
[
  {
    "orderId": "64b7af4f-3b3c-4ce1-8088-a447df61c795",
    "status": "CONFIRMED",
    "pizzas": [
      {
        "name": "Margherita",
        "quantity": 2,
        "ingredients": [
          "Pomodoro San Marzano",
          "Fior di latte",
          "Basilico fresco",
          "Olio extravergine d'oliva"
        ]
      }
    ]
  }
]
```

#### `POST /api/v1/pizzaiolo/orders/claim-next`

Prende in carico il prossimo ordine in coda. Non richiede un body.
Se la coda è vuota restituisce `204 No Content`; se un ordine è già in
preparazione restituisce `409 Conflict` con codice
`ORDER_ALREADY_IN_PREPARATION`.

**Output — `200 OK`**

```json
{
  "orderId": "64b7af4f-3b3c-4ce1-8088-a447df61c795",
  "status": "IN_PREPARATION",
  "pizzas": [
    {
      "name": "Margherita",
      "quantity": 2,
      "ingredients": [
        "Pomodoro San Marzano",
        "Fior di latte",
        "Basilico fresco",
        "Olio extravergine d'oliva"
      ]
    },
    {
      "name": "Marinara",
      "quantity": 1,
      "ingredients": [
        "Pomodoro San Marzano",
        "Aglio",
        "Origano",
        "Olio extravergine d'oliva"
      ]
    }
  ]
}
```

#### `POST /api/v1/pizzaiolo/orders/{orderId}/complete`

Completa un ordine in preparazione. Non richiede un body. Un ordine già
completato restituisce nuovamente la risposta di successo. Se non esiste,
restituisce `404 Not Found`; se non è in preparazione, `409 Conflict`.

**Output — `200 OK`**

```json
{
  "orderId": "64b7af4f-3b3c-4ce1-8088-a447df61c795",
  "status": "COMPLETED"
}
```

#### `GET /api/v1/pizzaiolo/orders/stream`

Apre uno stream SSE (`text/event-stream`). Non richiede un body. Invia subito
un evento `queue` con la coda completa degli ordini confermati in attesa,
incluse pizze e ingredienti; invia un nuovo snapshot quando la coda cambia.
Se la coda è vuota, il dato è `[]`. Lo stream rappresenta lo stato corrente e
non garantisce la consegna di ogni eventuale stato intermedio.

Per provarlo, aprire la richiesta in Postman con l'header
`Accept: text/event-stream`, oppure usare:

```sh
curl -N -H "Accept: text/event-stream" http://localhost:8081/api/v1/pizzaiolo/orders/stream
```

La connessione rimane aperta: interromperla manualmente quando non serve più.
Alla riconnessione viene inviato un nuovo snapshot della coda corrente.

**Output — `200 OK`, esempio di eventi SSE**

```text
event:queue
data:[{"orderId":"64b7af4f-3b3c-4ce1-8088-a447df61c795","status":"CONFIRMED","pizzas":[{"name":"Margherita","quantity":2,"ingredients":["Pomodoro San Marzano","Fior di latte","Basilico fresco","Olio extravergine d'oliva"]}]}]

event:queue
data:[]
```
