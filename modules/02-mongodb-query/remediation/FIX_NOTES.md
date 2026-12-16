# FIX_NOTES - Modulo 02: MongoDB Query Injection

Documento tecnico sulla versione corretta (`remediation/`). Descrive la debolezza presente nella
versione originale, le cause e le contromisure adottate.

## 1. La debolezza

### 1.1 Query document costruito per concatenazione

Nella versione originale, [`OrderController.orders`](src/main/java/it/gustobox/orders/web/OrderController.java)
costruisce il filtro di ricerca come **stringa JSON**, inserendo direttamente il valore `q` ricevuto
dal client:

```java
json = "{ \"customerId\": " + user.customerId()
        + ", \"orderCode\": { \"$regex\": \"" + q + "\", \"$options\": \"i\" } }";
Map<String, Object> filter = mapper.readValue(json, ...);
```

La stringa viene poi interpretata come *query document* MongoDB. Un valore controllato dall'utente
puo' quindi uscire dal contesto di "dato" (il valore di `$regex`) e introdurre nuove chiavi e
operatori nel filtro.

### 1.2 Sovrascrittura dello scope tramite chiavi duplicate

Il payload inietta una seconda chiave `customerId` con un operatore (`{ "$ne": 0 }`) o un valore
diverso. Nel documento risultante le chiavi duplicate vengono risolte con "l'ultima vince", quindi la
condizione di scope impostata dall'applicazione (`customerId = <mio id>`) viene **rimpiazzata**. Il
profilo `CUSTOMER`, che dovrebbe vedere solo i propri ordini, ottiene gli ordini di tutti i clienti.

A differenza di una SQL injection classica, qui l'attacco non manipola testo SQL ma la **struttura
del filtro NoSQL**: operatori come `$ne`, `$gt`, `$regex`, `$where` cambiano la semantica della query.

### 1.3 Aggravanti

- Nessuna validazione di lunghezza o formato sul parametro di ricerca.
- Lo scope di autorizzazione (`customerId`) e' espresso come dato nel filtro, quindi sovrascrivibile
  dall'input invece di essere applicato come vincolo non negoziabile.

## 2. Contromisure implementate

| # | Contromisura | Dove |
|---|---|---|
| 1 | Nessuna concatenazione: il filtro e' costruito in modo **tipizzato** come `Map` in codice, mai assemblato come stringa JSON a partire dall'input. | [OrderController.java](src/main/java/it/gustobox/orders/web/OrderController.java) |
| 2 | Lo scope `customerId` e' imposto **lato server** come `Integer` e non puo' essere sovrascritto dall'input (non esistono chiavi duplicate perche' non si parsa JSON utente). | [OrderController.java](src/main/java/it/gustobox/orders/web/OrderController.java) |
| 3 | Il valore di ricerca e' trattato come **testo letterale**: passato a `$regex` tramite `Pattern.quote`, perde ogni significato strutturale o di metacarattere regex. | [OrderController.java](src/main/java/it/gustobox/orders/web/OrderController.java) |
| 4 | Validazione dell'input al confine (lunghezza massima 64 caratteri per `q`). | [OrderController.java](src/main/java/it/gustobox/orders/web/OrderController.java) |
| 5 | Gestione errori sicura: errori imprevisti registrati lato server con un `errorId`, al client solo un messaggio generico. | [ApiExceptionHandler.java](src/main/java/it/gustobox/orders/web/ApiExceptionHandler.java) |

## 3. Perche' queste misure (e non altre)

- **Il binding tipizzato e' la difesa primaria**: come per SQL, separare struttura (il filtro) e dati
  (i valori) impedisce all'input di cambiare la query. In MongoDB significa costruire il documento con
  API/oggetti tipizzati e non concatenare stringhe JSON.
- **L'autorizzazione non e' un filtro di ricerca**: lo scope del cliente deve essere un vincolo
  applicato dal server a ogni query, non un valore che convive con l'input dell'utente.
- **Evitare operatori pericolosi**: `$where` (e, in generale, l'esecuzione di espressioni) va
  disabilitato; gli input non devono poter introdurre operatori non previsti.
- **La validazione di lunghezza/formato riduce la superficie** ma non e' una misura anti-injection:
  la difesa strutturale resta obbligatoria.

## 4. Verifica

Sulla versione corretta, lo stesso input usato per sfruttare la versione originale:

- viene trattato come testo da cercare nel codice ordine (nessun risultato corrispondente);
- non estende la ricerca oltre lo scope del profilo (`CUSTOMER` vede solo i propri ordini);
- non provoca errori visibili al client.

La suite `tests/remediation` deve risultare interamente verde con server remediation su porta `8011`.

## 5. Raccomandazioni generali

- Usare sempre filtri/oggetti tipizzati del driver (es. `Filters.eq(...)`), mai query document
  costruiti per concatenazione di input.
- Trattare i valori provenienti dal client come dati: se arrivano come oggetti/mappe, rifiutare gli
  operatori non attesi (`$ne`, `$gt`, `$where`, ...).
- Disabilitare l'esecuzione di JavaScript lato server (`$where`, `mapReduce` con funzioni) quando non
  strettamente necessaria.
- Applicare l'autorizzazione come vincolo server-side indipendente dai parametri di ricerca.
- Non esporre dettagli di errore interni al client; correlare con un identificatore e registrare lato server.
