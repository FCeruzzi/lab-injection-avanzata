# FIX_NOTES - Modulo 05: OS Command Injection

Documento tecnico sulla versione corretta (`remediation/`).

## 1. La debolezza

### 1.1 Comando costruito per concatenazione ed eseguito tramite shell

Nella versione originale [`DiagnosticsController.ping`](src/main/java/it/pingdesk/netops/web/DiagnosticsController.java)
costruisce il comando concatenando l'host e lo esegue tramite una shell:

```java
String command = windows ? "ping -n 1 " + host : "ping -c 1 " + host;
ProcessBuilder pb = windows
        ? new ProcessBuilder("cmd.exe", "/c", command)
        : new ProcessBuilder("/bin/sh", "-c", command);
```

La shell interpreta i metacaratteri (`|`, `;`, `&&`, `&`, backtick, `$()`): l'host non e' piu' un
semplice dato, ma parte di una riga di comando.

### 1.2 Esecuzione di comandi arbitrari

Con host `localhost | echo PINGDESK-INJECTED` la shell esegue `ping ... localhost` e poi `echo
PINGDESK-INJECTED`. L'output del comando iniettato compare nella risposta: un attaccante autenticato
puo' eseguire comandi arbitrari con i privilegi del processo server (lettura file, esfiltrazione,
ulteriore movimento laterale).

### 1.3 Aggravante

Nessuna validazione del formato dell'host: qualsiasi stringa, inclusi spazi e metacaratteri, viene
accettata.

## 2. Contromisure implementate

| # | Contromisura | Dove |
|---|---|---|
| 1 | Nessuna shell: il comando e' eseguito passando gli argomenti come **array** a `ProcessBuilder` (`ping`, flag, `host`). L'host e' sempre un singolo argomento, mai interpretato da una shell. | [DiagnosticsController.java](src/main/java/it/pingdesk/netops/web/DiagnosticsController.java) |
| 2 | Allowlist di caratteri sull'host (solo lettere, cifre, punto e trattino): spazi e metacaratteri sono rifiutati con `400`. | [DiagnosticsController.java](src/main/java/it/pingdesk/netops/web/DiagnosticsController.java) |
| 3 | Timeout sull'esecuzione del processo. | [DiagnosticsController.java](src/main/java/it/pingdesk/netops/web/DiagnosticsController.java) |
| 4 | Gestione errori sicura con `errorId` lato server e messaggio generico al client. | [ApiExceptionHandler.java](src/main/java/it/pingdesk/netops/web/ApiExceptionHandler.java) |

## 3. Perche' queste misure (e non altre)

- **Evitare la shell e' la difesa primaria**: passando un array di argomenti non esiste piu' una
  riga di comando che una shell possa interpretare, quindi i metacaratteri perdono significato.
- **La allowlist e' difesa in profondita'**: limita l'input a cio' che ha senso (un host) e scarta
  payload prima ancora dell'esecuzione. Da sola non basterebbe se si usasse ancora una shell, ma
  insieme al punto 1 chiude lo spazio di attacco.
- **Le blacklist di caratteri sono fragili** (encoding, varianti di shell) e non vanno usate come
  difesa principale.

## 4. Verifica

Sulla versione corretta:

- i payload con `|`, `&&` o spazi vengono rifiutati con `400` (allowlist) e comunque non sarebbero
  interpretati, perche' non c'e' shell;
- il ping legittimo verso un host valido continua a funzionare.

La suite `tests/remediation` deve risultare interamente verde con server remediation su porta `8011`.

## 5. Raccomandazioni generali

- Non costruire comandi di sistema concatenando input; passare sempre gli argomenti come array senza shell.
- Preferire API/librerie native al posto di comandi esterni, quando possibile.
- Validare l'input con allowlist di formato e applicare timeout e privilegi minimi al processo.
- Non esporre dettagli di errore interni al client.
