# Modulo 10 - SpeseReport Note spese (ambiente di staging)

## Contesto

**SpeseReport** e' uno strumento interno con cui gli operatori registrano note spese e le esportano in
**CSV** per la contabilita'. Richiede autenticazione.

L'applicazione descritta qui e' la release **1.5.0-staging**, pubblicata in un ambiente di test in
vista del rilascio in produzione, subordinato all'esito di un **penetration test**.

L'ambiente e' popolato con dati fittizi e si ripristina riavviando l'applicazione.

## Funzionalita' esposte

- **Autenticazione** con username e password e sessione web.
- **Profili utente**: `OPERATOR`, `ADMIN`.
- **Note spese**: registrazione di voci (descrizione, importo, categoria) ed esportazione CSV.

### API REST

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Login (`username`, `password`) |
| `GET` | `/api/auth/me` | Utente corrente |
| `POST` | `/api/auth/logout` | Logout |
| `POST` | `/api/expenses` | Registra una voce. Corpo JSON: `description`, `amount`, `category` |
| `GET` | `/api/expenses/export` | Esporta le voci in CSV |

## Architettura

| Componente | Tecnologia |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC |
| Export | CSV generato dal backend |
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

## Credenziali di test

| Username | Password | Profilo |
|---|---|---|
| `f.marino` | `Operator!2024` | `OPERATOR` |
| `spese.admin` | `Admin!Staging24` | `ADMIN` |

## Ambito del test

- Applicazione web e API REST sulle porte indicate, in esecuzione in locale.
- Obiettivo: valutare come i campi delle note spese vengono scritti nel CSV esportato.
- Non sono in ambito sistemi diversi da quelli avviati localmente da questo progetto.

## Vulnerabilita' in breve

Questo modulo mostra una **CSV / Formula injection**. I campi testuali (descrizione, categoria)
vengono scritti **grezzi** nelle celle del CSV. Quando il file viene aperto in un foglio di calcolo
(Excel, LibreOffice, Google Sheets), una cella che inizia con `=`, `+`, `-`, `@` (o tab/ritorno a
capo) viene interpretata come **formula**. Un valore come `=1+1` o `=HYPERLINK(...)` o un payload DDE
viene eseguito nel contesto di chi apre il file: esfiltrazione di dati del foglio, richieste di rete,
o esecuzione di comandi.

La versione `remediation/` elimina questa esposizione mantenendo l'esportazione CSV.

## Test da browser (senza proxy)

Dopo il login, aggiungi una voce con descrizione `=1+1` e premi "Anteprima" (o "Scarica spese.csv").
Nella versione vulnerable la cella resta `=1+1`; aprendola in un foglio di calcolo diventa una formula.
Nella remediation la cella e' neutralizzata.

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
| [`formulaInDescriptionMustBeNeutralized`](tests/vulnerable/src/test/java/it/spesereport/tests/CsvFormulaInjectionSecurityTest.java#L49) | [ExpenseController.java#L51](vulnerable/src/main/java/it/spesereport/expenses/web/ExpenseController.java#L51) |
| [`formulaInCategoryMustBeNeutralized`](tests/vulnerable/src/test/java/it/spesereport/tests/CsvFormulaInjectionSecurityTest.java#L68) | [ExpenseController.java#L51](vulnerable/src/main/java/it/spesereport/expenses/web/ExpenseController.java#L51) |

## Payload di exploit per verificare la vulnerabilita'

Dopo il login come `f.marino` / `Operator!2024`, invia a `POST /api/expenses`:

```json
{ "description": "=SUM(1+1)-SPESEREPORT-FORMULA", "amount": 100.0, "category": "viaggio" }
```

e poi scarica `GET /api/expenses/export`. Nella versione vulnerable la riga esportata inizia con
`=SUM(1+1)-...`: aperta in un foglio di calcolo, la cella diventa una formula attiva.

Nella versione `remediation/` la cella viene neutralizzata (prefisso `'`) e sottoposta a quoting
RFC 4180: il contenuto resta un dato di testo e non viene mai interpretato come formula.

### Se la porta e' gia' occupata

Se un vecchio processo Java resta in ascolto su `8010` o `8011`, esegui dalla root del repository:

```powershell
.\scripts\free-ports.ps1
```
