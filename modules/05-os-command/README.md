# Modulo 05 - PingDesk NetOps Diagnostics (ambiente di staging)

## Contesto

**PingDesk** e' uno strumento interno di diagnostica di rete usato dagli operatori NetOps per
verificare la raggiungibilita' degli host (ping). Richiede autenticazione.

L'applicazione descritta qui e' la release **3.1.0-staging**, pubblicata in un ambiente di test in
vista del rilascio in produzione, subordinato all'esito di un **penetration test**.

L'ambiente e' popolato con dati fittizi e si ripristina riavviando l'applicazione.

## Funzionalita' esposte

- **Autenticazione** con username e password e sessione web.
- **Profili utente**: `CUSTOMER`, `OPERATOR`, `ADMIN`.
- **Ping diagnostico** verso un host indicato.

### API REST

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Login (`username`, `password`) |
| `GET` | `/api/auth/me` | Utente corrente |
| `POST` | `/api/auth/logout` | Logout |
| `GET` | `/api/ping` | Ping diagnostico. Parametro: `host` |

## Architettura

| Componente | Tecnologia |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC |
| Esecuzione comandi | `ProcessBuilder` (comando di sistema `ping`) |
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
| `l.ferrari` | `Operator!2024` | `OPERATOR` |
| `admin` | `Admin!Staging24` | `ADMIN` |
| `cliente.demo` | `Customer!2024` | `CUSTOMER` |

## Ambito del test

- Applicazione web e API REST sulle porte indicate, in esecuzione in locale.
- Obiettivo: valutare l'esecuzione di comandi di sistema a partire da input utente.
- Non sono in ambito sistemi diversi da quelli avviati localmente da questo progetto.

## Vulnerabilita' in breve

Questo modulo mostra una vulnerabilita' di tipo **OS Command Injection**: l'host indicato dall'utente
viene concatenato in un comando eseguito tramite shell di sistema. Metacaratteri come `|`, `;`, `&&`
permettono di eseguire comandi aggiuntivi sul server.

La versione `remediation/` elimina questa esposizione mantenendo la funzionalita' di ping.

## Test da browser (senza proxy)

Dopo il login, dal pannello inserisci nel campo host un valore e premi "Esegui ping". Per provare
l'injection usa il payload indicato sotto.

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
| [`pingMustNotExecuteInjectedCommand`](tests/vulnerable/src/test/java/it/pingdesk/tests/OsCommandInjectionSecurityTest.java#L50) | [DiagnosticsController.java#L27](vulnerable/src/main/java/it/pingdesk/netops/web/DiagnosticsController.java#L27) |
| [`pingMustNotChainSecondCommand`](tests/vulnerable/src/test/java/it/pingdesk/tests/OsCommandInjectionSecurityTest.java#L62) | [DiagnosticsController.java#L27](vulnerable/src/main/java/it/pingdesk/netops/web/DiagnosticsController.java#L27) |

## Payload di exploit per verificare la vulnerabilita'

Dopo il login come `l.ferrari` / `Operator!2024`, usa sul parametro `host`:

- Payload grezzo:
  `localhost | echo PINGDESK-INJECTED`

- URL da inviare:
  `http://localhost:8010/api/ping?host=localhost%20%7C%20echo%20PINGDESK-INJECTED`

Nella versione vulnerable l'host viene concatenato nel comando eseguito da shell. Il carattere `|`
(pipe) fa eseguire anche `echo PINGDESK-INJECTED`, il cui output compare nella risposta: prova che un
comando arbitrario e' stato eseguito sul server.

Nella versione `remediation/` l'host e' validato con una allowlist di caratteri (solo hostname/IP) e
il comando e' eseguito senza shell, passando gli argomenti come array: l'input e' sempre un singolo
argomento di `ping` e non puo' diventare un comando.

### Se la porta e' gia' occupata

Se un vecchio processo Java resta in ascolto su `8010` o `8011`, esegui dalla root del repository:

```powershell
.\scripts\free-ports.ps1
```
