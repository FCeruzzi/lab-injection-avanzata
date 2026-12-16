# Modulo 03 - FitPulse Members Portal (ambiente di staging)

## Contesto

**FitPulse S.r.l.** gestisce una catena di palestre con un portale soci. Il **Members Portal**
permette ai soci di accedere e consultare il proprio profilo e abbonamento; lo staff e gli
amministratori gestiscono il sistema.

L'applicazione descritta qui e' la release **1.1.0-staging**, pubblicata in un ambiente di test in
vista del rilascio in produzione, subordinato all'esito di un **penetration test**.

L'ambiente e' popolato con dati fittizi e si ripristina riavviando l'applicazione.

## Funzionalita' esposte

- **Autenticazione** con username e password e sessione web.
- **Profili utente**: `CUSTOMER` (socio), `STAFF`, `ADMIN`.
- **Profilo socio**: nome, profilo, abbonamento, data di iscrizione.

### API REST

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Login (`username`, `password`) |
| `GET` | `/api/auth/me` | Utente corrente |
| `POST` | `/api/auth/logout` | Logout |
| `GET` | `/api/profile` | Profilo del socio corrente |

## Architettura

| Componente | Tecnologia |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC |
| Persistenza | Collezione documentale **in memoria** (stile MongoDB), ricreata a ogni avvio |
| Frontend | HTML / JavaScript statico servito dal backend |
| Build | Maven (Maven Wrapper incluso) |

> Nota: il modulo non avvia un server MongoDB. I documenti sono valutati da un piccolo motore in
> memoria che riproduce la semantica dei *query document* Mongo (uguaglianza e operatori come `$ne`,
> `$gt`, `$in`, `$regex`). La classe di vulnerabilita' e l'exploit restano quelli reali di una
> **MongoDB Operator Injection**.

## Avvio

### Requisiti

- **JDK 17 o superiore**.
- Connessione internet al primo avvio, per scaricare le dipendenze Maven.

### Da riga di comando

```bash
# Linux / macOS
./mvnw spring-boot:run

# Windows
.\mvnw.cmd spring-boot:run
```

### Istanze e porte

| Cartella | URL |
|---|---|
| `vulnerable/` | http://localhost:8010 |
| `remediation/` | http://localhost:8011 |

Nota operativa: la coppia `8010/8011` e' condivisa tra tutti i moduli del laboratorio. Tieni attivo
un solo modulo per volta.

### Ripristino dello stato iniziale

Fermare e riavviare l'applicazione: i dati di esempio vengono ricreati a ogni avvio.

## Credenziali di test

| Username | Password | Profilo |
|---|---|---|
| `mario.atleta` | `Member!2024` | `CUSTOMER` |
| `laura.bianchi` | `Member!2024` | `CUSTOMER` |
| `coach.rossi` | `Coach!2024` | `STAFF` |
| `admin` | `Admin!Staging24` | `ADMIN` |

## Ambito del test

- Applicazione web e API REST sulle porte indicate, in esecuzione in locale.
- Obiettivo: valutare la robustezza dell'autenticazione.
- Non sono in ambito sistemi diversi da quelli avviati localmente da questo progetto.

## Vulnerabilita' in breve

Questo modulo mostra una vulnerabilita' di tipo **MongoDB Operator Injection**: i valori di login
vengono inseriti nel *query document* cosi' come arrivano dal client. Se un campo come `password` non
e' una stringa ma un **oggetto** (es. `{ "$ne": null }`), viene interpretato come operatore MongoDB e
la verifica delle credenziali viene aggirata.

La versione `remediation/` elimina questa esposizione mantenendo le stesse funzionalita'.

## Test da client (senza proxy)

Il form web invia username e password come stringhe. Per provare l'operator injection serve inviare
un body JSON "a mano" (es. con `curl` o un client REST), perche' il browser dalla UI invia solo
stringhe. Vedi la sezione payload.

## Test automatici

I test sono in `tests/vulnerable/` e `tests/remediation/`. Ogni sottocartella e' un progetto Maven
autonomo con la stessa suite black-box via HTTP.

```powershell
cd tests\vulnerable
.\mvnw.cmd test

cd ..\remediation
.\mvnw.cmd test
```

Per usare una URL diversa:

```powershell
.\mvnw.cmd test -Dbase.url=http://localhost:8010
```

La suite e' progettata per **fallire** contro l'istanza vulnerable e **passare** contro la remediation.

## Tracciabilita' test -> codice

| Test | Codice coinvolto |
|---|---|
| [`loginMustRejectOperatorAsPassword`](tests/vulnerable/src/test/java/it/fitpulse/tests/MongoOperatorInjectionSecurityTest.java#L46) | [MemberController.java#L32](vulnerable/src/main/java/it/fitpulse/members/web/MemberController.java#L32), [MongoLikeCollection.java#L27](vulnerable/src/main/java/it/fitpulse/members/store/MongoLikeCollection.java#L27) |
| [`loginMustRejectOperatorAsUsername`](tests/vulnerable/src/test/java/it/fitpulse/tests/MongoOperatorInjectionSecurityTest.java#L56) | [MemberController.java#L32](vulnerable/src/main/java/it/fitpulse/members/web/MemberController.java#L32), [MongoLikeCollection.java#L27](vulnerable/src/main/java/it/fitpulse/members/store/MongoLikeCollection.java#L27) |

## Payload di exploit per verificare la vulnerabilita'

Invia una richiesta di login con la password come operatore MongoDB.

- Corpo JSON:
  ```json
  { "username": "admin", "password": { "$ne": null } }
  ```

- Con curl:
  ```bash
  curl -i -X POST http://localhost:8010/api/auth/login \
    -H "Content-Type: application/json" \
    --data '{"username":"admin","password":{"$ne":null}}'
  ```

Sulla versione vulnerable l'oggetto `{ "$ne": null }` viene usato come operatore: il filtro seleziona
l'utente `admin` senza verificare la password, e la risposta e' una sessione autenticata come `ADMIN`.
Un secondo payload (`"username": { "$ne": null }`) autentica il primo utente trovato.

Nella versione `remediation/` username e password devono essere stringhe (gli oggetti sono respinti
con `400`); la password non entra mai nella query ed e' verificata con bcrypt.

### Se la porta e' gia' occupata

Se un vecchio processo Java resta in ascolto su `8010` o `8011`, esegui dalla root del repository:

```powershell
.\scripts\free-ports.ps1
```
