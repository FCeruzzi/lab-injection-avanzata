# Modulo 06 - RuleHub: messaggio di benvenuto

## Contesto

RuleHub permette a un operatore autenticato di inserire un nome e ottenere un messaggio di benvenuto.
Per esempio, il nome `Mario` produce `Gentile Mario`. Il modulo mostra come un semplice campo di
testo possa diventare una vulnerabilita' **SpEL injection** se viene inserito nel codice di
un'espressione prima di valutarla.

L'applicazione e' un ambiente di staging con dati fittizi, destinato esclusivamente a test locali.

## API

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Login (`username`, `password`) |
| `GET` | `/api/auth/me` | Utente corrente |
| `POST` | `/api/auth/logout` | Logout |
| `POST` | `/api/greetings` | Crea il messaggio. Corpo JSON: `{"name":"Mario"}` |

La risposta per `Mario` e' `{"message":"Gentile Mario"}`. Il nome e' obbligatorio e non puo'
essere vuoto o composto solo da spazi.

## Avvio

Servono JDK 17 o superiore e, al primo avvio, una connessione internet per Maven. Da una delle
cartelle indicate avviare:

```powershell
.\mvnw.cmd spring-boot:run
```

Su Linux/macOS usare `./mvnw spring-boot:run`.

| Cartella | URL |
|---|---|
| `vulnerable/` | http://localhost:8010 |
| `remediation/` | http://localhost:8011 |

Le porte sono condivise con gli altri moduli: non avviare altri moduli sulle stesse porte.

## Credenziali di test

| Username | Password | Profilo |
|---|---|---|
| `r.mauri` | `Operator!2024` | `OPERATOR` |
| `rules.admin` | `Admin!Staging24` | `ADMIN` |

## La vulnerabilita'

Nel [controller vulnerabile](vulnerable/src/main/java/it/rulehub/engine/web/GreetingController.java)
il nome e' concatenato direttamente al testo di un'espressione e poi valutato:

```java
String expression = "'Gentile " + body.name() + "'";
String message = parser.parseExpression(expression).getValue(new StandardEvaluationContext(), String.class);
```

Con `Mario` l'espressione e' `'Gentile Mario'`. Ma un nome che contiene apici puo' uscire dalla
stringa e aggiungere istruzioni SpEL. Il contesto completo consente inoltre l'accesso a classi e
metodi Java: un utente autenticato potrebbe arrivare a eseguire codice con i permessi del server.

## Dimostrazione dal browser

1. Avviare `vulnerable/`, accedere a http://localhost:8010 con `r.mauri` / `Operator!2024`.
2. Inserire `Mario` nel campo **Nome** e premere **Crea messaggio**: il risultato e' `Gentile Mario`.
3. Sostituire il nome con questo payload innocuo:

   ```text
   Mario' + T(java.lang.String).valueOf('-TEST') + '
   ```

4. Il server costruisce e valuta:

   ```text
   'Gentile Mario' + T(java.lang.String).valueOf('-TEST') + ''
   ```

   Il risultato e' `Gentile Mario-TEST`: la chiamata alla classe Java e' stata eseguita, invece di
   essere trattata come testo.

### Altri payload: lettura delle proprieta' di sistema

Nel campo **Nome** si possono provare anche questi payload, uno alla volta:

| Payload | Informazione mostrata nel messaggio |
|---|---|
| `Mario ' + T(java.lang.System).getProperty('java.version') + '` | Versione di Java in uso sul server |
| `Mario ' + T(java.lang.System).getProperty('os.name') + '` | Nome del sistema operativo del server |
| `Mario ' + T(java.lang.System).getProperty('user.dir') + '` | Directory di lavoro del processo Java |

Nella versione vulnerabile il risultato e' `Gentile Mario ` seguito dal valore della proprieta'.
Questi esempi non modificano il sistema, ma dimostrano l'impatto di **divulgazione di informazioni**:
un input destinato a un semplice nome permette di leggere dettagli dell'ambiente del server.
Usarli esclusivamente nel laboratorio locale.

Ripetendo la prova su `remediation/` (porta `8011`), il messaggio contiene il payload **per intero**:
il nome rimane un dato. La versione corretta usa un'espressione fissa e passa il nome come variabile
in un contesto ristretto; per un saluto cosi' semplice si potrebbe anche evitare SpEL.

Per ulteriori dettagli vedere [FIX_NOTES.md](remediation/FIX_NOTES.md).

## Test automatici

I test black-box richiedono che l'istanza corrispondente sia gia' avviata. Da ciascuna cartella:

```powershell
cd tests\vulnerable
.\mvnw.cmd test

cd ..\remediation
.\mvnw.cmd test
```

La suite verifica il nome normale, l'apostrofo, due payload, il nome vuoto e l'autenticazione. I
test di sicurezza sono progettati per **fallire** sulla versione vulnerable e passare sulla
remediation. Il riepilogo `OVERALL` e i report Surefire mostrano il risultato: la configurazione
Maven del laboratorio non interrompe la build in caso di test falliti.
