# Modulo 08 - FatturaGW Intake fatture XML (ambiente di staging)

## Contesto

**FatturaGW** riceve fatture in formato XML e le analizza, estraendo l'intestatario. Richiede
autenticazione.

L'applicazione descritta qui e' la release **1.5.0-staging**, pubblicata in un ambiente di test in
vista del rilascio in produzione, subordinato all'esito di un **penetration test**.

L'ambiente e' popolato con dati fittizi e si ripristina riavviando l'applicazione.

## Funzionalita' esposte

- **Autenticazione** con username e password e sessione web.
- **Profili utente**: `OPERATOR`, `ADMIN`.
- **Analisi fattura**: parsing di una fattura XML ed estrazione dell'intestatario.

### API REST

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Login (`username`, `password`) |
| `GET` | `/api/auth/me` | Utente corrente |
| `POST` | `/api/auth/logout` | Logout |
| `POST` | `/api/invoices/parse` | Analizza la fattura. Corpo: XML (`application/xml`) |

## Architettura

| Componente | Tecnologia |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC |
| XML | `javax.xml` (DOM) |
| Parser sicuro (remediation) | `DocumentBuilderFactory` configurato contro XXE |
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
| `n.gallo` | `Operator!2024` | `OPERATOR` |
| `fatture.admin` | `Admin!Staging24` | `ADMIN` |

## Ambito del test

- Applicazione web e API REST sulle porte indicate, in esecuzione in locale.
- Obiettivo: valutare come il parser XML tratta DTD ed entita' esterne nelle fatture caricate.
- Non sono in ambito sistemi diversi da quelli avviati localmente da questo progetto. I payload
  restano locali e dimostrativi (nessuna esfiltrazione verso host esterni).

## Vulnerabilita' in breve

Questo modulo mostra una **XXE (XML External Entity)**. Il parser e' configurato con le impostazioni
di default, che **consentono DTD ed entita' esterne**. Una fattura che dichiara una entita' esterna,
per esempio:

```xml
<!DOCTYPE invoice [ <!ENTITY xxe SYSTEM "file:///percorso/di/un/file"> ]>
```

fa risolvere al parser il contenuto puntato (lettura di file locali; nelle varianti *blind*/out-of-band
anche richieste verso l'esterno). Il contenuto finisce nell'albero XML e puo' essere letto o esfiltrato.

La versione `remediation/` elimina questa esposizione mantenendo l'analisi delle fatture.

## Test da browser (senza proxy)

Dopo il login, incolla una fattura XML benigna e premi "Analizza fattura": viene estratto
l'intestatario. Per provare l'XXE serve una entita' esterna che punti a un file locale (vedi payload).

## Test automatici

I test sono in `tests/vulnerable/` e `tests/remediation/`. Ogni sottocartella e' un progetto Maven
autonomo con la stessa suite black-box via HTTP. Il test crea un file "riservato" locale temporaneo
(sulla stessa macchina del server) e verifica che l'entita' esterna non riesca a leggerlo.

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
| [`externalEntityFileReadMustBeBlocked`](tests/vulnerable/src/test/java/it/fatturagw/tests/BlindXxeSecurityTest.java#L64) | [InvoiceController.java#L37](vulnerable/src/main/java/it/fatturagw/intake/web/InvoiceController.java#L37) |
| [`doctypeMustBeRejected`](tests/vulnerable/src/test/java/it/fatturagw/tests/BlindXxeSecurityTest.java#L79) | [InvoiceController.java#L37](vulnerable/src/main/java/it/fatturagw/intake/web/InvoiceController.java#L37) |

## Payload di exploit per verificare la vulnerabilita'

Dopo il login come `n.gallo` / `Operator!2024`, invia a `POST /api/invoices/parse` (Content-Type
`application/xml`) una fattura che dichiara una entita' esterna verso un file locale del lab:

Crea `dati-demo.txt` nella cartella `08-blind-xxe/`, usando solo dati fittizi, e avvia
l'applicazione con `vulnerable/` come directory di lavoro. Il percorso relativo nel payload viene
risolto rispetto alla directory di lavoro del processo Java, che puo' variare in base a come
viene avviata l'applicazione.

```xml
<?xml version="1.0"?>
<!DOCTYPE invoice [ <!ENTITY xxe SYSTEM "../dati-demo.txt"> ]>
<invoice><customer>&xxe;</customer></invoice>
```

Nella versione vulnerable il parser risolve l'entita' e l'intestatario restituito contiene il
contenuto del file. Nella versione `remediation/` la sola presenza del DOCTYPE fa rifiutare il
documento (`disallow-doctype-decl`): nessuna entita' viene dichiarata o risolta.

### Se la porta e' gia' occupata

Se un vecchio processo Java resta in ascolto su `8010` o `8011`, esegui dalla root del repository:

```powershell
.\scripts\free-ports.ps1
```
