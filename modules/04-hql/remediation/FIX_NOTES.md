# FIX_NOTES - Modulo 04: HQL Injection

Documento tecnico sulla versione corretta (`remediation/`).

## 1. La debolezza

### 1.1 Query HQL costruita per concatenazione

Nella versione originale [`StudentController.classmates`](src/main/java/it/ateneolazio/portal/web/StudentController.java)
assembla il testo HQL concatenando sia il corso dell'utente sia il valore di ricerca `q`:

```java
hql = "SELECT s FROM Student s WHERE s.course = '" + self.getCourse()
        + "' AND s.fullName LIKE '%" + q + "%' ORDER BY s.id";
em.createQuery(hql, Student.class).getResultList();
```

HQL e' un linguaggio di query a tutti gli effetti: come per SQL, un valore controllato dall'utente puo'
uscire dal contesto di "dato" ed essere interpretato come parte della query. Hibernate traduce poi
l'HQL in SQL, quindi l'injection si propaga fino al database.

### 1.2 Riscrittura della clausola WHERE

Un payload come `%' OR '1'='1' OR s.fullName LIKE '%` trasforma la `WHERE` in una condizione sempre
vera: lo scope del corso (`s.course = '...'`) viene neutralizzato dall'`OR`, e la query restituisce
tutti gli studenti di ogni corso. Un profilo `CUSTOMER`, che dovrebbe vedere solo i compagni del
proprio corso, ottiene nomi, email e matricole dell'intero ateneo.

### 1.3 Aggravante

- Lo scope di autorizzazione (il corso) e' espresso come frammento di testo nella query, quindi
  sovrascrivibile dall'input invece di essere un vincolo applicato come parametro.
- Nessuna validazione di lunghezza sul parametro di ricerca.

## 2. Contromisure implementate

| # | Contromisura | Dove |
|---|---|---|
| 1 | Query HQL **parametrizzata**: il valore di ricerca e' passato con `setParameter`, mai concatenato. Il testo HQL contiene solo placeholder e frammenti fissi. | [StudentController.java](src/main/java/it/ateneolazio/portal/web/StudentController.java) |
| 2 | Lo scope del corso e' passato come **parametro** (`:course`) impostato lato server, non sovrascrivibile dall'input. | [StudentController.java](src/main/java/it/ateneolazio/portal/web/StudentController.java) |
| 3 | Escape dei metacaratteri `LIKE` (`%`, `_`, `\`) con clausola `ESCAPE`: l'input e' trattato come testo letterale anche nel pattern. | [StudentController.java](src/main/java/it/ateneolazio/portal/web/StudentController.java) |
| 4 | Validazione dell'input al confine (lunghezza massima 64 caratteri per `q`). | [StudentController.java](src/main/java/it/ateneolazio/portal/web/StudentController.java) |
| 5 | Gestione errori sicura con `errorId` lato server e messaggio generico al client. | [ApiExceptionHandler.java](src/main/java/it/ateneolazio/portal/web/ApiExceptionHandler.java) |

## 3. Perche' queste misure (e non altre)

- **La parametrizzazione e' la difesa primaria**: vale per HQL/JPQL esattamente come per SQL, perche'
  separa struttura della query e dati. Usare `setParameter` (o i metodi derivati dei repository Spring
  Data) elimina la concatenazione.
- **L'autorizzazione non e' un filtro testuale**: lo scope (il corso) va applicato come parametro o
  come vincolo server-side, non come stringa concatenata nel WHERE.
- **Escape e validazione riducono la superficie**, ma la difesa strutturale (binding) resta obbligatoria.
- Dove la struttura deve variare (ordinamento, nomi di proprieta'), mappare su un insieme chiuso di
  valori ammessi, mai concatenare l'input.

## 4. Verifica

Sulla versione corretta, lo stesso payload usato sull'originale:

- viene trattato come testo da cercare nel nome (nessuna corrispondenza);
- non estende la ricerca oltre il corso del profilo;
- non provoca errori visibili al client.

La suite `tests/remediation` deve risultare interamente verde con server remediation su porta `8011`.

## 5. Raccomandazioni generali

- Usare sempre query parametrizzate (`setParameter`, Criteria API, metodi dei repository) per i valori
  provenienti dal client.
- Non concatenare input in HQL/JPQL; se la struttura deve variare, usare allowlist server-side.
- Applicare l'autorizzazione come vincolo indipendente dai parametri di ricerca.
- Non esporre dettagli di errore interni al client.
