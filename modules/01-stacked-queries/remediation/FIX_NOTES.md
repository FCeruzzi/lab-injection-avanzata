# FIX_NOTES - Modulo 01: Stacked / Piggy-backed Queries

Documento tecnico sulla versione corretta (`remediation/`). Descrive la debolezza presente nella versione originale, le cause architetturali e le contromisure adottate.

## 1. La debolezza

### 1.1 Query costruita per concatenazione

Nella versione originale, [`ShipmentRepository.search`](src/main/java/it/nordcargo/tracking/repository/ShipmentRepository.java) assembla la query di ricerca con uno `StringBuilder`, inserendo direttamente nel testo SQL i valori ricevuti dal client:

- `q` e `city`, racchiusi tra apici nelle clausole `ILIKE '%...%'`;
- `sort`, accodato senza alcun controllo dopo `ORDER BY`.

Un valore controllato dall'utente puo' quindi uscire dal contesto di "dato" (letterale stringa o identificatore di colonna) ed essere interpretato come codice SQL. I parametri `status`, `page` e `size` erano gia' vincolati (enum e interi), per questo non erano sfruttabili.

### 1.2 Esecuzione tramite `Statement.execute()`

La query veniva eseguita con `Statement.execute(String)`. Il driver JDBC di H2 accetta piu' istruzioni separate da `;` in una singola chiamata, e le esegue in sequenza. L'aggressore non e' quindi limitato a modificare la `SELECT` esistente: puo' "impilare" (stacked / piggy-backed) istruzioni indipendenti, di qualsiasi tipo (`UPDATE`, `INSERT`, `DELETE`, `DROP`...).

Questo e' cio' che distingue la classe di vulnerabilita': a differenza di una `UNION`, l'istruzione aggiunta non deve restituire dati compatibili con la query originale, e il suo effetto (scrittura, DDL) e' indipendente dal risultato mostrato all'utente.

> Il supporto alle query multiple dipende da driver e database. Non e' una garanzia su cui basare la sicurezza: il codice deve essere sicuro anche quando il driver le consente.

### 1.3 Privilegi eccessivi dell'utente di database

L'utente `NC_APP` usato dall'applicazione era proprietario dello schema e disponeva di `SELECT/INSERT/UPDATE/DELETE` su tutte le tabelle e del diritto `ALTER ANY SCHEMA`. L'applicazione, che per la sua logica ha bisogno quasi solo di letture, poteva quindi:

- modificare dati di business e account (`app_users`, `shipments`);
- leggere tabelle estranee alla funzione esposta (`partner_api_keys`);
- eseguire DDL (`DROP TABLE`).

Una debolezza applicativa si traduceva cosi' in compromissione di riservatezza, integrita' e disponibilita' dell'intero database.

### 1.4 Aggravanti

- Messaggi di errore SQL restituiti al client (`detail` nella risposta 500), che facilitano l'enumerazione dello schema.
- Nessuna validazione di lunghezza o formato sui parametri di ricerca.

## 2. Contromisure implementate

| # | Contromisura | Dove |
|---|---|---|
| 1 | Query parametrizzate: ogni valore e' passato con `PreparedStatement.setObject`, mai concatenato. Il testo SQL contiene solo placeholder `?` e frammenti fissi. | [ShipmentRepository.java](src/main/java/it/nordcargo/tracking/repository/ShipmentRepository.java) |
| 2 | Allowlist per `ORDER BY`: i nomi di colonna non possono essere parametrizzati, quindi il valore ricevuto e' mappato su un `enum` (`SortField`) che contiene le sole colonne ammesse. Qualunque altro valore produce `400`. La direzione e' ridotta a un booleano. | [SortField.java](src/main/java/it/nordcargo/tracking/model/SortField.java), [ShipmentController.java](src/main/java/it/nordcargo/tracking/web/ShipmentController.java) |
| 3 | Escape dei caratteri jolly di `LIKE` (`%`, `_`, `\`) con clausola `ESCAPE`: l'input e' trattato come testo letterale anche nel pattern. | [ShipmentRepository.java](src/main/java/it/nordcargo/tracking/repository/ShipmentRepository.java) |
| 4 | Esecuzione con `executeQuery` su un `PreparedStatement`: viene eseguita una sola istruzione nota a priori e il risultato e' sempre un `ResultSet`. | [ShipmentRepository.java](src/main/java/it/nordcargo/tracking/repository/ShipmentRepository.java) |
| 5 | Validazione dell'input al confine (enum per lo stato, lunghezza massima 64 caratteri per `q` e `city`, limiti su `page`/`size`). | [ShipmentController.java](src/main/java/it/nordcargo/tracking/web/ShipmentController.java) |
| 6 | Principio del minimo privilegio: `NC_APP` non possiede lo schema e ha solo `SELECT` su cinque tabelle e `INSERT` su `audit_log`. Nessun diritto di scrittura sui dati di business, nessun DDL, nessun accesso a `partner_api_keys`. Lo schema e' creato e gestito da un account amministrativo usato solo in fase di inizializzazione. | [privileges.sql](src/main/resources/db/privileges.sql), [schema.sql](src/main/resources/db/schema.sql) |
| 7 | Gestione errori sicura: gli errori di accesso ai dati sono registrati lato server con un `errorId` e al client arriva solo un messaggio generico. | [ApiExceptionHandler.java](src/main/java/it/nordcargo/tracking/web/ApiExceptionHandler.java), [application.properties](src/main/resources/application.properties) |

## 3. Perche' queste misure (e non altre)

- **La parametrizzazione e' la difesa primaria**: separa in modo strutturale codice e dati. Escape manuale, blacklist di parole chiave (`DROP`, `;`, `--`) o filtri sui caratteri sono aggirabili e non vanno usati come difesa principale.
- **L'allowlist e' necessaria dove la parametrizzazione non arriva**: identificatori, nomi di colonna e direzioni di ordinamento non sono valori bindabili.
- **Il minimo privilegio e' difesa in profondita'**: se in futuro comparisse un'altra falla di injection, l'impatto sarebbe limitato dai permessi del database. Non sostituisce la correzione del codice.
- **La validazione di lunghezza e formato riduce la superficie**, ma non e' una misura anti-injection: i payload brevi restano possibili, ed e' per questo che la parametrizzazione e' obbligatoria.

## 4. Verifica

Sulla versione corretta, lo stesso input usato per sfruttare la versione originale:

- viene trattato come testo da cercare (nessun risultato corrispondente) oppure respinto con `400`;
- non modifica alcun dato (`shipments`, `app_users`);
- non provoca errori SQL visibili al client.

Anche ipotizzando di eludere il livello applicativo, l'account `NC_APP` non dispone dei permessi per scrivere o eliminare dati di business.

## 5. Raccomandazioni generali

- Usare sempre `PreparedStatement` / query parametrizzate, oppure un ORM con binding dei parametri, per ogni valore proveniente da fuori dal confine di fiducia.
- Non costruire mai query dinamiche con input utente; se la struttura deve variare (ordinamento, colonne), mappare su valori ammessi lato server.
- Disabilitare, quando possibile, l'esecuzione di istruzioni multiple a livello di driver/connessione.
- Usare utenti di database dedicati per applicazione, con permessi minimi, separati dall'utente di migrazione/amministrazione.
- Non esporre dettagli di errore interni al client; correlare con un identificatore e registrare lato server.
- Integrare analisi statica (SAST) e test dinamici (DAST) nella pipeline per intercettare concatenazioni di query.
