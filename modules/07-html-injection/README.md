# Modulo 07 - ComuniConnect Bacheca comunale (ambiente di staging)

## Contesto

**ComuniConnect** e' una bacheca comunale su cui gli operatori pubblicano avvisi e commenti, resi poi
come una lista HTML. Richiede autenticazione.

L'applicazione descritta qui e' la release **1.5.0-staging**, pubblicata in un ambiente di test in
vista del rilascio in produzione, subordinato all'esito di un **penetration test**.

L'ambiente e' popolato con dati fittizi e si ripristina riavviando l'applicazione.

## Funzionalita' esposte

- **Autenticazione** con username e password e sessione web.
- **Profili utente**: `OPERATOR`, `ADMIN`.
- **Bacheca**: pubblicazione di avvisi (autore + testo) e rendering della lista.

### API REST

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Login (`username`, `password`) |
| `GET` | `/api/auth/me` | Utente corrente |
| `POST` | `/api/auth/logout` | Logout |
| `POST` | `/api/comments` | Pubblica un avviso. Corpo JSON: `author`, `text` |
| `GET` | `/api/board` | Frammento HTML della bacheca |

## Architettura

| Componente | Tecnologia |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC |
| Sanitizzazione (vulnerable) | OWASP Java HTML Sanitizer |
| Codifica output (remediation) | `HtmlUtils.htmlEscape` (spring-web) |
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
| `l.ferrara` | `Operator!2024` | `OPERATOR` |
| `bacheca.admin` | `Admin!Staging24` | `ADMIN` |

## Ambito del test

- Applicazione web e API REST sulle porte indicate, in esecuzione in locale.
- Obiettivo: valutare come autore e testo dei commenti vengono resi nella bacheca HTML.
- Non sono in ambito sistemi diversi da quelli avviati localmente da questo progetto.

## Vulnerabilita' in breve

Questo modulo mostra una **HTML injection stored**: la versione `vulnerable/` codifica l'autore
e filtra il testo per rimuovere script e attributi pericolosi, ma consente tag HTML tra cui link
HTTP e HTTPS. Un operatore puo' quindi pubblicare un link cliccabile, anche ingannevole, nella
bacheca. I commenti rimangono in memoria fino al riavvio.

Il requisito della bacheca e' visualizzare i commenti come **testo semplice**: bloccare i vettori
XSS non basta se il markup continua a essere interpretato. La difesa corretta in questo caso e' la
**codifica dell'output** in entita' HTML.

La versione `remediation/` elimina questa esposizione mantenendo la bacheca.

## Test da browser (senza proxy)

Dopo il login, pubblica un avviso con autore e testo; la bacheca si aggiorna. Nella versione
vulnerable il link nel testo viene interpretato; nella remediation e' mostrato come testo letterale.
Usa il payload indicato sotto.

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

I test mirati alla sanitizzazione della versione vulnerable sono nel relativo progetto Maven
`vulnerable/` e si eseguono con `.\mvnw.cmd test`.

## Tracciabilita' test -> codice

| Test | Codice coinvolto |
|---|---|
| [`scriptInCommentTextMustBeEscaped`](tests/vulnerable/src/test/java/it/comuniconnect/tests/HtmlInjectionSecurityTest.java#L48) | [CommentController.java](vulnerable/src/main/java/it/comuniconnect/board/web/CommentController.java) |
| [`markupInAuthorMustBeEscaped`](tests/vulnerable/src/test/java/it/comuniconnect/tests/HtmlInjectionSecurityTest.java#L61) | [CommentController.java](vulnerable/src/main/java/it/comuniconnect/board/web/CommentController.java) |

## Payload di exploit per verificare la vulnerabilita'

Dopo il login come `l.ferrara` / `Operator!2024`, inserisci nel campo **Testo**:

```html
<a href="https://example.com/">Portale informativo</a>
```

Pubblica l'avviso: nella versione `vulnerable/` appare un link cliccabile. La stessa prova puo'
essere inviata a `POST /api/comments`:

```json
{ "author": "Comune", "text": "<a href=\"https://example.com/\">Portale informativo</a>" }
```

Nella versione `remediation/` il markup e' codificato e mostrato come testo, non come link.

### Tentativo XSS

Per confrontare il comportamento, pubblica nel campo **Testo**:

```html
<img src="x" onerror="alert('XSS')">
```

Nella versione `vulnerable/` il sanitizer rimuove il tag `img` e il relativo attributo `onerror`:
non compare alcun messaggio di alert. Questo non impedisce l'iniezione del link mostrato sopra.

### Se la porta e' gia' occupata

Se un vecchio processo Java resta in ascolto su `8010` o `8011`, esegui dalla root del repository:

```powershell
.\scripts\free-ports.ps1
```
