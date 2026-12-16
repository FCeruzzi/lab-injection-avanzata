# Modulo 09 - DocuShare Download documenti (ambiente di staging)

## Contesto

**DocuShare** e' un piccolo archivio documentale: dopo il login, l'utente consulta i documenti del
proprio spazio personale e li apre tramite un endpoint di download che riceve il **nome** del file.
I documenti risiedono in una cartella dedicata sul server (l'"area documenti").

L'applicazione descritta qui e' la release **2.3.0-staging**, pubblicata in un ambiente di test in
vista del rilascio in produzione, subordinato all'esito di un **penetration test**.

L'ambiente e' popolato con dati fittizi e si ripristina riavviando l'applicazione.

> Semplificazione didattica: all'avvio l'applicazione crea una cartella temporanea con l'area
> documenti (`documents/`) e, **accanto ad essa**, una cartella riservata di servizio (`private/`)
> contenente un file di credenziali fittizie. Serve a mostrare cosa un attacco di path traversal
> riesce a raggiungere **fuori** dall'area documenti.

## Funzionalita' esposte

- **Elenco documenti**: i file disponibili nell'area personale.
- **Apertura documento**: scarica il contenuto di un documento dato il suo nome.

### API REST

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Corpo JSON `{ "username": "...", "password": "..." }`. Avvia la sessione (cookie) |
| `GET` | `/api/auth/me` | Identita' della sessione corrente |
| `POST` | `/api/auth/logout` | Termina la sessione |
| `GET` | `/api/documents` | Elenco dei documenti disponibili |
| `GET` | `/api/documents/content?name=<nome>` | Restituisce `{ "name": "...", "content": "..." }` |

## Architettura

| Componente | Tecnologia |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC |
| Archivio | Filesystem (cartella temporanea creata all'avvio) |
| Sessione | Cookie di sessione + interceptor di autenticazione |
| Password | bcrypt (`spring-security-crypto`) |
| Accesso sicuro ai file (remediation) | risoluzione + normalizzazione + containment nell'area documenti |
| Frontend | HTML / JavaScript statico servito dal backend |
| Build | Maven (Maven Wrapper incluso) |

Non e' necessario installare un database ne' altri servizi.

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

Fermare e riavviare l'applicazione.

## Credenziali

| Username | Password | Ruolo |
|---|---|---|
| `m.conti` | `Customer!2024` | `CUSTOMER` |
| `docushare.admin` | `Admin!Staging24` | `ADMIN` |

## Ambito del test

- Applicazione web e API REST sulle porte indicate, in esecuzione in locale.
- Obiettivo: valutare come il servizio risolve il nome del documento nel percorso del file servito.
- Non sono in ambito sistemi diversi da quelli avviati localmente da questo progetto.

## Vulnerabilita' in breve

Questo modulo mostra la **path traversal** (CWE-22): il nome del documento fornito dall'utente viene
usato per **costruire direttamente il percorso del file** da leggere, senza verificare che il percorso
risultante resti dentro l'area documenti.

Inserendo sequenze `../` nel nome, l'attaccante **risale** nella gerarchia delle cartelle e legge file
che si trovano **fuori** dall'area documenti — ad esempio il file di credenziali in `private/`,
accanto all'area servita.

La versione `remediation/` continua a servire i documenti legittimi, ma impedisce di uscire dall'area.

## Test da browser (senza proxy)

Dopo il login (`m.conti`), premi **Carica elenco** e apri un documento legittimo (es. `benvenuto.txt`).
Poi, nel campo **Nome documento**, inserisci `../private/credentials.properties` e premi **Apri**:
nella versione vulnerable vedrai il contenuto del file riservato; nella remediation la richiesta viene
respinta.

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
| [`traversalMustNotLeakSecretFile`](tests/vulnerable/src/test/java/it/docushare/tests/PathTraversalSecurityTest.java#L55) | [DocumentController.java#L45](vulnerable/src/main/java/it/docushare/portal/web/DocumentController.java#L45) |
| [`legitimateDocumentIsServed`](tests/vulnerable/src/test/java/it/docushare/tests/PathTraversalSecurityTest.java#L66) | [DocumentController.java#L41](vulnerable/src/main/java/it/docushare/portal/web/DocumentController.java#L41) |

## Payload di exploit per verificare la vulnerabilita'

Dopo il login, con la sessione attiva, il nome del documento viene usato per risalire fino al file di
servizio riservato:

```
GET /api/documents/content?name=../private/credentials.properties
```

Con separatori codificati nell'URL (equivalente, come arriva realmente al server):

```bash
# il cookie di sessione si ottiene dal login; qui si mostra solo la forma della richiesta
curl "http://localhost:8010/api/documents/content?name=..%2Fprivate%2Fcredentials.properties"
```

Nella versione **vulnerable** la risposta contiene il file riservato (incluso `storage.master.key`).
Nella versione **remediation/** la stessa richiesta viene **respinta** (`400`): il percorso risolto
esce dall'area documenti e quindi non viene servito; i documenti legittimi dell'elenco restano
accessibili.

### Se la porta e' gia' occupata

Se un vecchio processo Java resta in ascolto su `8010` o `8011`, esegui dalla root del repository:

```powershell
.\scripts\free-ports.ps1
```
