# Modulo 02 - GustoBox Orders Portal (ambiente di staging)

## Contesto

**GustoBox S.r.l.** e' una piattaforma di food delivery per clienti business (bar, ristoranti,
mense) che ordinano forniture dai fornitori partner. Il **Orders Portal** permette ai clienti
corporate di consultare i propri ordini e al personale interno (operatori e amministratori) di
vedere gli ordini di tutti i clienti.

L'applicazione descritta qui e' la release **1.2.0-staging**, pubblicata in un ambiente di test in
vista del rilascio in produzione. Il rilascio e' subordinato all'esito di un **penetration test**.

L'ambiente di staging e' popolato con dati fittizi e puo' essere ripristinato in qualsiasi momento
riavviando l'applicazione.

## Funzionalita' esposte

- **Autenticazione** con username e password e sessione web.
- **Profili utente**
  - `CUSTOMER`: vede esclusivamente gli ordini della propria azienda.
  - `OPERATOR`: vede gli ordini di tutti i clienti.
  - `ADMIN`: come l'operatore.
- **Ricerca ordini** per codice ordine.
- **Riepilogo** con il conteggio degli ordini per stato.

### API REST

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Login (`username`, `password`) |
| `GET` | `/api/auth/me` | Utente corrente |
| `POST` | `/api/auth/logout` | Logout |
| `GET` | `/api/orders` | Ricerca ordini. Parametro: `q` (codice ordine) |
| `GET` | `/api/stats` | Conteggio ordini per stato |

## Architettura

| Componente | Tecnologia |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC |
| Persistenza | Collezione documentale **in memoria** (stile MongoDB), ricreata a ogni avvio |
| Frontend | HTML / JavaScript statico servito dal backend |
| Build | Maven (Maven Wrapper incluso) |

> Nota: per restare self-contained e indipendente dalla rete, il modulo non avvia un server MongoDB.
> I documenti sono valutati da un piccolo motore in memoria che riproduce la semantica dei *query
> document* Mongo (uguaglianza e operatori come `$ne`, `$gt`, `$regex`, `$or`). La classe di
> vulnerabilita' e il relativo exploit restano quelli reali di una **MongoDB Query Injection**.

Non e' necessario installare un database ne' altri servizi.

## Avvio

### Requisiti

- **JDK 17 o superiore**.
- Connessione internet al primo avvio, per scaricare le dipendenze Maven.

### Da IDE (consigliato)

1. Aprire la cartella `vulnerable/` (oppure `remediation/`) come progetto Maven.
2. Attendere l'importazione delle dipendenze.
3. Eseguire la classe `it.gustobox.orders.GustoBoxApplication`.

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

| Username | Password | Profilo | Azienda |
|---|---|---|---|
| `bar.centrale` | `Customer!2024` | `CUSTOMER` | Bar Centrale S.r.l. |
| `pizza.napoli` | `Customer!2024` | `CUSTOMER` | Pizza Napoli S.a.s. |
| `l.verdi` | `Operator!2024` | `OPERATOR` | - |
| `admin` | `Admin!Staging24` | `ADMIN` | - |

## Ambito del test

- Applicazione web e API REST sulle porte indicate, in esecuzione in locale.
- Obiettivo: valutare la sicurezza rispetto ai profili utente descritti (riservatezza dei dati tra clienti).
- Non sono in ambito sistemi diversi da quelli avviati localmente da questo progetto.

## Vulnerabilita' in breve

Questo modulo mostra una vulnerabilita' di tipo **MongoDB Query Injection**: un input controllato
dall'utente viene inserito direttamente nel testo di un *query document* NoSQL, permettendo di
alterare il filtro della ricerca.

In pratica:

- l'input arriva dal filtro di ricerca (`q`);
- il backend lo usa per costruire il documento di query;
- una richiesta malevola puo' estendere il filtro oltre lo scope previsto per il profilo utente.

La versione `remediation/` elimina questa esposizione mantenendo le stesse funzionalita'.

## Navigazione e test da browser (senza proxy)

Dopo il login la ricerca legge il parametro `q` dalla query string. Esempi:

- `http://localhost:8010/?q=GB-1001`
- `http://localhost:8010/?q=GB`

Gli stessi percorsi possono essere provati su `http://localhost:8011` per confrontare vulnerable e
remediation.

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

La suite e' progettata per **fallire** contro l'istanza vulnerable (mostra la presenza della falla) e
**passare** contro la remediation.

## Tracciabilita' test -> codice

| Test | Codice coinvolto |
|---|---|
| [`customerSearchMustNotLeakOtherCustomersOrders`](tests/vulnerable/src/test/java/it/gustobox/tests/MongoQueryInjectionSecurityTest.java#L50) | [OrderController.java#L63](vulnerable/src/main/java/it/gustobox/orders/web/OrderController.java#L63), [MongoLikeCollection.java#L27](vulnerable/src/main/java/it/gustobox/orders/store/MongoLikeCollection.java#L27) |
| [`customerMustNotForgeCustomerScope`](tests/vulnerable/src/test/java/it/gustobox/tests/MongoQueryInjectionSecurityTest.java#L62) | [OrderController.java#L63](vulnerable/src/main/java/it/gustobox/orders/web/OrderController.java#L63), [MongoLikeCollection.java#L27](vulnerable/src/main/java/it/gustobox/orders/store/MongoLikeCollection.java#L27) |

## Payload di exploit per verificare la vulnerabilita'

Dopo il login come `bar.centrale` / `Customer!2024` (cliente con `customerId=1`), usa sul parametro
`q` il seguente payload.

- Payload grezzo:
  `x" }, "customerId": { "$ne": 0 }, "orderCode": { "$regex": ".*`

- URL da inviare:
  `http://localhost:8010/api/orders?q=x%22%20%7D%2C%20%22customerId%22%3A%20%7B%20%22%24ne%22%3A%200%20%7D%2C%20%22orderCode%22%3A%20%7B%20%22%24regex%22%3A%20%22.%2A`

Il valore viene concatenato nel query document. Le chiavi duplicate sovrascrivono quelle precedenti:
la condizione `customerId` originale (lo scope del cliente) viene rimpiazzata da `{ "$ne": 0 }`, che
seleziona **tutti** i clienti. In una versione vulnerabile la richiesta restituisce anche gli ordini
di `Pizza Napoli` (es. `GB-2001`), fuori dallo scope del profilo `CUSTOMER`.

Nella versione `remediation/` lo stesso input viene trattato come testo letterale da cercare nel
codice ordine, e lo scope `customerId` e' imposto lato server e non sovrascrivibile.

### Se la porta e' gia' occupata

Se un vecchio processo Java resta in ascolto su `8010` o `8011`, esegui dalla root del repository:

```powershell
.\scripts\free-ports.ps1
```
