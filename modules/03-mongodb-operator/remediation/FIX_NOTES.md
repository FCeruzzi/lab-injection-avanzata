# FIX_NOTES - Modulo 03: MongoDB Operator Injection

Documento tecnico sulla versione corretta (`remediation/`).

## 1. La debolezza

### 1.1 Valori di login usati come filtro senza controllo di tipo

Nella versione originale [`MemberController.login`](src/main/java/it/fitpulse/members/web/MemberController.java)
riceve il corpo come `Map<String, Object>` e inserisce i valori `username` e `password` nel filtro di
ricerca cosi' come sono:

```java
filter.put("username", body.get("username"));
filter.put("password", body.get("password"));
List<Map<String,Object>> matches = store.users().find(filter);
```

In MongoDB (e nel motore che ne riproduce la semantica) un valore puo' essere un **documento di
operatori**. Se il client invia `password` come oggetto `{ "$ne": null }`, il filtro diventa
"password diversa da null": qualsiasi utente con una password impostata soddisfa la condizione.

### 1.2 Autenticazione aggirata

- `{"username":"admin","password":{"$ne":null}}` seleziona `admin` senza verificarne la password.
- `{"username":{"$ne":null},"password":{"$ne":null}}` seleziona il primo utente della collezione.

In entrambi i casi la login restituisce una sessione autenticata senza conoscere alcuna credenziale.
La differenza rispetto alla SQL injection e' che qui l'attacco sfrutta la **struttura JSON/BSON**: non
serve spezzare una stringa, basta sostituire un valore scalare con un oggetto operatore.

### 1.3 Aggravante

Confrontare la password direttamente nel filtro (invece di verificarla fuori dalla query) rende la
password stessa parte della logica di query, dove gli operatori possono agire.

## 2. Contromisure implementate

| # | Contromisura | Dove |
|---|---|---|
| 1 | Controllo di tipo al confine: `username` e `password` devono essere `String`. Qualsiasi oggetto/array e' rifiutato con `400`, quindi nessun operatore puo' entrare nel filtro. | [MemberController.java](src/main/java/it/fitpulse/members/web/MemberController.java) |
| 2 | La query usa **solo** lo username come filtro tipizzato (`{"username": <stringa>}`). La password non entra mai nel query document. | [MemberController.java](src/main/java/it/fitpulse/members/web/MemberController.java) |
| 3 | La password e' verificata fuori dalla query con bcrypt (`BCrypt.checkpw`), confrontando l'hash memorizzato. | [MemberController.java](src/main/java/it/fitpulse/members/web/MemberController.java) |
| 4 | Gestione errori sicura: messaggio generico al client, dettagli e `errorId` lato server. | [ApiExceptionHandler.java](src/main/java/it/fitpulse/members/web/ApiExceptionHandler.java) |

## 3. Perche' queste misure (e non altre)

- **Il controllo di tipo e' la difesa diretta contro l'operator injection**: se l'input deve essere
  una stringa, non puo' diventare un operatore. Vale per qualsiasi campo usato in una query NoSQL.
- **La password non appartiene al filtro**: le credenziali vanno verificate con un confronto
  crittografico dedicato, non come condizione di ricerca.
- **Evitare la deserializzazione in strutture "aperte"** (mappe generiche) per i campi di
  autenticazione: usare DTO tipizzati o validare esplicitamente i tipi prima dell'uso.

## 4. Verifica

Sulla versione corretta:

- i payload con `{ "$ne": null }` su username o password ricevono `400` e nessuna sessione;
- la login legittima con credenziali corrette continua a funzionare.

La suite `tests/remediation` deve risultare interamente verde con server remediation su porta `8011`.

## 5. Raccomandazioni generali

- Validare il **tipo** di ogni campo proveniente dal client prima di usarlo in una query.
- Usare DTO tipizzati (stringhe) per le credenziali; non deserializzare l'autenticazione in mappe generiche.
- Non inserire mai segreti (password) come condizioni di ricerca: verificarli fuori dalla query con hashing.
- Rifiutare operatori non attesi nei valori destinati a filtri NoSQL.
