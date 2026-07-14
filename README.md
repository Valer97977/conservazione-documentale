# Conservazione Documentale — Servizio Backend

Servizio backend Java/Spring Boot per la gestione delle **richieste di conservazione documentale**.
Il servizio gestisce esclusivamente i **metadati** delle richieste e dei documenti: **non salva mai il
contenuto dei file**.

> Progetto realizzato come prova tecnica. L'attenzione è posta su qualità del codice, design delle API
> REST, modellazione del dominio e manutenibilità.

---

## Indice

- [Stack tecnologico](#stack-tecnologico)
- [Architettura](#architettura)
- [Modello di dominio e stati](#modello-di-dominio-e-stati)
- [Avvio rapido](#avvio-rapido)
- [Autenticazione](#autenticazione)
- [API REST](#api-rest)
- [Esempi con curl](#esempi-con-curl)
- [Validazioni](#validazioni)
- [Gestione degli errori](#gestione-degli-errori)
- [Testing](#testing)
- [Scelte progettuali](#scelte-progettuali)
- [Analisi tecnica: validazione asincrona esterna](#analisi-tecnica-validazione-asincrona-esterna)
- [Performance su larga scala (1M richieste)](#performance-su-larga-scala-1m-richieste)
- [Requisiti aggiuntivi implementati](#requisiti-aggiuntivi-implementati-plus)
- [Possibili evoluzioni](#possibili-evoluzioni)

---

## Stack tecnologico

| Componente        | Scelta                                   |
|-------------------|------------------------------------------|
| Linguaggio        | Java 21 (requisito 17+)                  |
| Framework         | Spring Boot 3.3                          |
| Web               | Spring Web (REST)                        |
| Persistenza       | Spring Data JPA + Hibernate             |
| Database          | PostgreSQL (H2 in-memory per i test)     |
| Validazione       | Spring / Jakarta Bean Validation         |
| Sicurezza         | Spring Security + JWT (HS256)            |
| Documentazione    | springdoc-openapi (Swagger UI)           |
| Boilerplate       | Lombok                                    |
| Build             | Maven                                     |
| Containerizzazione| Docker + Docker Compose                  |
| Test              | JUnit 5, Mockito, Spring Boot Test, MockMvc |

---

## Architettura

Architettura classica a livelli **Controller → Service → Repository**, con **DTO separati dalle Entity**
e mapping esplicito.

```
com.example.conservazione
├── controller      # Adapter REST: validazione input, status HTTP, nessuna logica di business
├── service         # Logica applicativa: regole di dominio, transizioni di stato, eventi
├── repository      # Accesso dati (Spring Data JPA + Specifications per i filtri dinamici)
├── domain          # Entità JPA e macchina a stati (RequestStatus)
├── dto             # Record di trasporto (request/response) — mai esposte le entity
├── mapper          # Traduzione Entity <-> DTO
├── exception       # Eccezioni di dominio + @RestControllerAdvice centralizzato
├── event           # Evento di completamento (pubblicato dopo il commit)
├── security        # JWT: service, filtro, entry point, login
└── config          # SecurityConfig, OpenApiConfig
```

**Principi seguiti**
- Il **controller** è sottile: si limita a validare l'input e delegare al service.
- Il **service** è l'unico responsabile delle regole di business ed è transazionale.
- Le **entity non escono mai** dal layer applicativo: l'API espone solo DTO stabili.
- Le regole di transizione di stato vivono **nel dominio** (`RequestStatus`), non sparse nel service.

---

## Modello di dominio e stati

### Entità

**ConservationRequest** (aggregate root)
`id`, `externalId`, `producerId`, `documentType`, `status`, `createdAt`, `updatedAt`, `version` (optimistic lock)
- relazione **uno-a-molti** con `Document`;
- vincolo di **unicità `(producerId, externalId)`**;
- timestamp gestiti automaticamente via **JPA Auditing**.

**Document**
`id`, `fileName`, `mimeType`, `fileSize`, `hash`, `documentDate` + FK verso la richiesta.

**StatusHistory** (plus — storico degli stati)
`id`, `fromStatus`, `toStatus`, `changedAt`, `note` — append-only.

### Macchina a stati

```mermaid
stateDiagram-v2
    [*] --> RECEIVED : create
    RECEIVED --> VALIDATED : validate (ok)
    RECEIVED --> REJECTED : validate (fail)
    VALIDATED --> COMPLETED : complete
    REJECTED --> [*]
    COMPLETED --> [*]
```

Le transizioni non consentite (es. `COMPLETED` da `RECEIVED`) sono respinte con **409 Conflict**.
La regola è codificata una sola volta in `RequestStatus.canTransitionTo(...)`.

---

## Avvio rapido

### Opzione A — Docker Compose (consigliata)

Avvia database PostgreSQL + applicazione:

```bash
docker compose up --build
```

- API: <http://localhost:8080>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Health: <http://localhost:8080/actuator/health>

### Opzione B — Locale con Maven

Serve un PostgreSQL in ascolto su `localhost:5432` (db/user/password = `conservazione`).
Si può avviare solo il DB con Docker:

```bash
docker compose up -d db
mvn spring-boot:run
```

Le connessioni sono configurabili via variabili d'ambiente (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`,
`JWT_SECRET`, `API_USER`, `API_PASSWORD`).

### Eseguire i test

```bash
mvn test
```

I test usano **H2 in-memory** (profilo `test`): nessuna infrastruttura richiesta.

---

## Autenticazione

L'API è protetta con **JWT Bearer**. Endpoint pubblici: login, Swagger/OpenAPI, `/actuator/health`.

1. Ottieni un token:

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}'
```

Risposta:

```json
{ "accessToken": "eyJhbGciOiJIUzI1NiJ9...", "tokenType": "Bearer", "expiresInSeconds": 3600 }
```

2. Usa il token in `Authorization: Bearer <token>` per tutte le chiamate a `/api/v1/conservation-requests`.

> Le credenziali demo sono configurabili (`API_USER` / `API_PASSWORD`). In produzione andrebbero
> sostituite con uno user store / identity provider reale: il meccanismo di emissione JWT resta identico.

---

## API REST

Base path: `/api/v1/conservation-requests`

| Metodo | Path                        | Descrizione                                             | Esiti                     |
|--------|-----------------------------|---------------------------------------------------------|---------------------------|
| POST   | `/`                         | Crea una richiesta con i suoi documenti                 | 201, 400, 409             |
| GET    | `/{id}`                     | Dettaglio richiesta (con documenti e storico)          | 200, 404                  |
| GET    | `/?producerId=&status=&page=&size=&sort=` | Lista paginata con filtri opzionali       | 200                       |
| POST   | `/{id}/validate`            | Valida la richiesta (→ VALIDATED oppure REJECTED)      | 200, 404, 409             |
| POST   | `/{id}/complete`            | Completa la richiesta (→ COMPLETED)                    | 200, 404, 409             |
| POST   | `/api/v1/auth/login`        | Login, rilascio JWT                                     | 200, 401                  |

**Paginazione**: parametri standard Spring `page`, `size`, `sort` (default `size=20`, `sort=createdAt,desc`).
La risposta usa un envelope stabile (`PagedResponse`) invece del `PageImpl` di Spring, il cui formato JSON
non fa parte del contratto pubblico.

Documentazione interattiva completa (schemi, esempi, "try it out"): **Swagger UI** su `/swagger-ui.html`.

---

## Esempi con curl

```bash
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"admin123"}' | sed 's/.*"accessToken":"\([^"]*\)".*/\1/')

# Crea
curl -X POST http://localhost:8080/api/v1/conservation-requests \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d '{
    "externalId": "REQ-2024-0001",
    "producerId": "PROD-ACME",
    "documentType": "INVOICE",
    "documents": [{
      "fileName": "fattura_2024_001.pdf",
      "mimeType": "application/pdf",
      "fileSize": 34211,
      "hash": "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08",
      "documentDate": "2024-05-12"
    }]
  }'

# Lista filtrata
curl -H "Authorization: Bearer $TOKEN" \
  "http://localhost:8080/api/v1/conservation-requests?producerId=PROD-ACME&status=RECEIVED&page=0&size=20"

# Valida e completa
curl -X POST -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/conservation-requests/1/validate
curl -X POST -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/v1/conservation-requests/1/complete
```

---

## Validazioni

Applicate a livello di DTO tramite Bean Validation (fail-fast, prima di toccare il dominio):

| Campo             | Regola                                   |
|-------------------|------------------------------------------|
| `externalId`      | obbligatorio                             |
| `producerId`      | obbligatorio                             |
| `documentType`    | obbligatorio                             |
| `documents`       | almeno un documento                      |
| `fileName`        | obbligatorio                             |
| `mimeType`        | obbligatorio                             |
| `fileSize`        | > 0                                      |
| `hash`            | obbligatorio                             |
| `documentDate`    | non futura (`@PastOrPresent`)            |
| duplicati         | `(producerId, externalId)` unico         |

La **prevenzione dei duplicati** è a doppio livello: un controllo applicativo (messaggio d'errore chiaro,
409) più il **vincolo di unicità sul DB** come garanzia definitiva contro le race condition concorrenti.

---

## Gestione degli errori

Tutte le risposte d'errore condividono lo stesso envelope (`ApiError`), gestito centralmente da un
`@RestControllerAdvice`:

```json
{
  "timestamp": "2024-05-12T10:15:30Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "path": "/api/v1/conservation-requests",
  "details": [
    { "field": "fileSize", "message": "fileSize must be greater than zero" }
  ]
}
```

| Situazione                                   | HTTP |
|----------------------------------------------|------|
| Validazione fallita / body malformato        | 400  |
| Autenticazione mancante o token non valido   | 401  |
| Risorsa non trovata                          | 404  |
| Duplicato / transizione di stato illegale    | 409  |
| Errore inatteso                              | 500 (dettagli non esposti) |

**Logging**: errori client a `WARN`, errori inattesi a `ERROR` con stack trace. Le operazioni di
business loggano a `INFO` (creazione, transizioni, completamento).

---

## Testing

- **Test unitari del service** (`ConservationRequestServiceTest`) con Mockito: happy path, duplicati,
  transizioni valide/illegali, rejection in validazione, risorse non trovate.
- **Test di integrazione REST** (`ConservationRequestIntegrationTest`) con `@SpringBootTest` + MockMvc
  sull'intero stack (sicurezza JWT reale, controller, service, JPA su H2): creazione, ciclo di vita
  completo, filtri/paginazione, e **numerosi casi di errore** (401, 400, 404, 409).

```
Tests run: 18, Failures: 0, Errors: 0, Skipped: 0
```

I casi di errore sono coperti esplicitamente, come richiesto.

---

## Scelte progettuali

- **DTO come `record`**: immutabili, concisi, con validazione dichiarativa.
- **Mapping esplicito** (non MapStruct): logica pienamente visibile e testabile; la migrazione a
  MapStruct sarebbe meccanica.
- **Lista con proiezione leggera** (`ConservationRequestSummary`, senza documenti): il dettaglio con i
  documenti si ottiene sull'endpoint `/{id}`. Evita un N+1 su liste da milioni di righe.
- **Un solo `@EntityGraph`** per i documenti nel dettaglio: si evita di proposito il fetch simultaneo di
  due collezioni (`MultipleBagFetchException` di Hibernate); lo storico si carica lazy nella stessa
  transazione read-only.
- **Optimistic locking** (`@Version`) sull'aggregato per rendere sicure transizioni concorrenti.
- **Evento di completamento** pubblicato in fase `AFTER_COMMIT`: i side effect scattano solo se la
  transazione è andata a buon fine.
- **`open-in-view: false`**: nessun lazy loading nascosto fuori dal service.

---

## Analisi tecnica: validazione asincrona esterna

> *Come evolverebbe la soluzione se la validazione fosse eseguita da un sistema esterno in modo
> asincrono?*

### Nuovi stati

Il modello a stati diventa più granulare per distinguere "in attesa di esito" da "concluso":

```
RECEIVED → VALIDATION_PENDING → VALIDATED  → COMPLETED
                              ↘ REJECTED
```

- `VALIDATION_PENDING`: la richiesta è stata inoltrata al validatore esterno, esito non ancora ricevuto.
- (opzionale) `VALIDATION_FAILED` distinto da `REJECTED` per separare **errore tecnico** (timeout, servizio
  giù → *retryable*) da **esito negativo di business** (documenti non conformi → terminale).

### Flusso

1. `POST /validate` non valida più in-process: **pubblica un comando/messaggio** su un broker
   (Kafka/RabbitMQ/SQS) e porta la richiesta in `VALIDATION_PENDING`, restituendo `202 Accepted`.
2. Il sistema esterno elabora e notifica l'esito, tramite:
   - un **callback/webhook** (`POST /internal/validation-callbacks`), oppure
   - un **messaggio su una coda di esiti** consumato dall'applicazione.
3. Il consumer applica la transizione (`→ VALIDATED` o `→ REJECTED`) e aggiorna lo `StatusHistory`.

### Modifiche al modello dati

- **`correlationId`** sulla richiesta: chiave per correlare comando inviato ed esito ricevuto.
- **`validationRequestedAt` / `validationCompletedAt`**: per SLA, timeout e monitoraggio.
- **Outbox table** (Transactional Outbox pattern): il messaggio di validazione viene scritto nella
  stessa transazione del cambio stato e pubblicato da un relay separato → si evita la doppia scrittura
  "DB + broker" non atomica e la perdita di eventi.
- Tabella **`inbox`/`processed_events`** con l'id evento per lo scarto degli esiti già processati.

### Come evitare elaborazioni duplicate (idempotenza)

- **Chiave di idempotenza** = `correlationId` (o `eventId`): l'esito viene applicato una sola volta; un
  secondo messaggio con lo stesso id viene ignorato (deduplica lato `inbox`).
- **Transizioni idempotenti guardate dallo stato**: applicare `→ VALIDATED` a una richiesta già
  `VALIDATED`/`COMPLETED` è un no-op sicuro (la macchina a stati rifiuta o ignora la ri-applicazione).
- **Optimistic locking** (`@Version`, già presente) contro consumer concorrenti sullo stesso record.
- Consegna **at-least-once** del broker → i consumer devono essere idempotenti (i punti sopra lo garantiscono).
- **Timeout + dead-letter queue** per gli esiti mai ricevuti, con possibilità di re-invio controllato.

---

## Performance su larga scala (1M richieste)

### Indici da introdurre

Già presenti nel modello (`@Table(indexes = ...)`):

| Indice                                            | Perché                                                        |
|---------------------------------------------------|--------------------------------------------------------------|
| `UNIQUE (producer_id, external_id)`               | vincolo di unicità **e** lookup di deduplica in O(log n)     |
| `(producer_id, status)`                           | copre il filtro combinato più frequente della lista          |
| `(status)`                                        | filtro per solo stato                                        |
| FK `document(request_id)`                         | join/fetch dei documenti per richiesta                       |

Ulteriori, guidati dai pattern d'accesso reali:
- indice su `created_at` (o composito `(producer_id, created_at)`) se l'ordinamento/paginazione avviene per data;
- indici **parziali** su stati "caldi" (es. `WHERE status = 'RECEIVED'`) se la maggior parte delle query
  riguarda le richieste in lavorazione.

Regola: indicizzare le colonne di **WHERE, JOIN e ORDER BY** ad alta cardinalità; evitare indici inutili
che rallentano le scritture.

### Paginazione

- **Offset/limit** (attuale, `page`/`size`): semplice e adatto alla UI; degrada su offset molto profondi
  perché il DB deve comunque scorrere le righe saltate (`OFFSET 900000`).
- **Keyset / cursor pagination** per scorrere grandi volumi in modo efficiente e stabile:
  `WHERE (created_at, id) < (:lastCreatedAt, :lastId) ORDER BY created_at DESC, id DESC LIMIT :size`.
  Prestazioni costanti indipendenti dalla profondità, nessun "salto" di righe con inserimenti concorrenti.
- Evitare `COUNT(*)` su tabelle enormi ad ogni pagina: usare conteggi approssimati (statistiche del
  planner) o rimuovere il totale in favore di "next cursor".

### Come individuare una query lenta

- **`EXPLAIN (ANALYZE, BUFFERS)`** sulla query sospetta: si legge il piano reale (seq scan vs index scan,
  righe stimate vs effettive, tempi per nodo).
- **`pg_stat_statements`**: individua le query più costose/frequenti in aggregato (tempo totale, medio,
  chiamate).
- **`log_min_duration_statement`** (es. > 500 ms): logga automaticamente le query lente in produzione.
- Lato applicazione: metriche via **Actuator/Micrometer**, log SQL di Hibernate in dev, controllo degli
  **N+1** (statistiche Hibernate, `hibernate.generate_statistics`).

### Come investigare un degrado prestazionale

1. **Isolare**: è DB, applicazione o rete? Dashboard su latenza per endpoint (p95/p99), throughput, error rate.
2. **Database**: query lente da `pg_stat_statements`, lock/contese (`pg_locks`, `pg_stat_activity`),
   *bloat* e `autovacuum`, cache hit ratio, connessioni sature del pool.
3. **Piani cambiati**: statistiche obsolete → `ANALYZE`; verificare se un indice ha smesso di essere usato.
4. **Applicazione**: pool di connessioni (HikariCP) esaurito, GC, N+1 introdotti da modifiche recenti.
5. **Correlazione temporale**: cosa è cambiato? Deploy, crescita dati, picco di traffico, job batch.
6. **Riproduzione e fix mirato**: profilazione, aggiunta indice, riscrittura query, caching, o
   partizionamento/archiviazione dello storico se il volume cresce indefinitamente.

---

## Requisiti aggiuntivi implementati (Plus)

- ✅ **Spring Security + JWT** (login, filtro, endpoint protetti, 401 in formato JSON coerente).
- ✅ **Docker Compose** (PostgreSQL + app) e **Dockerfile** multi-stage con utente non-root.
- ✅ **Evento di completamento** (`RequestCompletedEvent`) pubblicato dopo il commit.
- ✅ **Storico degli stati** (`StatusHistory`, append-only).
- ✅ **Actuator** (health/metrics) per l'osservabilità.

---

## Possibili evoluzioni

- **Migrazioni schema** con Flyway/Liquibase (in produzione `ddl-auto=validate`, schema versionato).
- **Testcontainers** per test di integrazione su PostgreSQL reale invece di H2.
- **Transactional Outbox** + broker per gli eventi verso l'esterno.
- **RBAC/ruoli** più fini e rotazione delle chiavi JWT / refresh token.
- **Rate limiting** e correlazione richieste (trace id) end-to-end.
```
