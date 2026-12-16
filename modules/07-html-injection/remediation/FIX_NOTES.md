# FIX_NOTES - Modulo 07: HTML Injection

Documento tecnico sulla versione corretta (`remediation/`).

## 1. La debolezza

### 1.1 Dati utente concatenati grezzi nell'HTML

Nella versione originale [`CommentController.board`](../vulnerable/src/main/java/it/comuniconnect/board/web/CommentController.java)
autore e testo del commento vengono concatenati grezzi nel frammento HTML:

```java
html.append("<li><b>").append(c.author()).append("</b>: ").append(c.text()).append("</li>");
```

Nessuna codifica: i caratteri `< > & " '` dei dati utente finiscono nel documento come **markup**.

### 1.2 Da HTML injection a XSS

Un valore come `<img src=x onerror="...">` o `<script>...</script>` non viene mostrato come testo ma
interpretato dal browser. Poiche' il frammento e' reso nella pagina dell'applicazione, il codice gira
in same-origin: furto di sessione, azioni per conto dell'utente, defacement della bacheca.

### 1.3 Aggravante

I commenti sono persistiti e serviti a tutti gli operatori che aprono la bacheca: l'injection e'
**stored**, quindi colpisce chiunque la visualizzi.

## 2. Contromisure implementate

| # | Contromisura | Dove |
|---|---|---|
| 1 | **Codifica dell'output in entita' HTML** di ogni valore fornito dall'utente (`HtmlUtils.htmlEscape`): `< > & " '` diventano entita', il markup e' reso come testo letterale e non viene interpretato. E' la difesa primaria. | [CommentController.java](src/main/java/it/comuniconnect/board/web/CommentController.java) |
| 2 | Codifica applicata a **tutti** i campi utente (sia `text` sia `author`): un errore tipico e' codificarne solo uno. | [CommentController.java](src/main/java/it/comuniconnect/board/web/CommentController.java) |
| 3 | Limiti di lunghezza su autore e testo; gestione errori sicura con `errorId` e messaggio generico. | [CommentController.java](src/main/java/it/comuniconnect/board/web/CommentController.java), [ApiExceptionHandler.java](src/main/java/it/comuniconnect/board/web/ApiExceptionHandler.java) |

## 3. Perche' queste misure (e non altre)

- **La codifica dell'output e' la difesa corretta per il testo semplice.** Qui i commenti non devono
  contenere markup: trattarli come dati e codificarli al momento del rendering e' completo e robusto,
  senza inseguire blacklist di tag/attributi.
- **Codifica contestuale.** Il contesto e' "corpo HTML", quindi si codifica in entita' HTML. In altri
  contesti (attributo, URL, JavaScript, CSS) serve la codifica adatta a quel contesto: non esiste un
  singolo escape valido ovunque.
- **Allowlist vs encoding.** Se servisse conservare un minimo di formattazione (grassetto, link), la
  scelta sarebbe la sanitizzazione a allowlist (ad esempio jsoup `Safelist` o OWASP Java HTML
  Sanitizer). Per testo semplice, l'encoding e' la risposta giusta: piu' semplice e senza rischio di
  bypass del sanitizzatore.
- **Difesa in profondita' consigliata.** Una `Content-Security-Policy` restrittiva sulla pagina che
  rende la bacheca limita l'impatto di un eventuale sink residuo (vedi raccomandazioni).

## 4. Verifica

Sulla versione corretta:

- un payload `<script>...</script>` nel testo compare come `&lt;script&gt;...` (testo, non eseguito);
- un payload `<img src=x onerror=...>` nell'autore compare come `&lt;img ...` (testo, non eseguito);
- i commenti benigni restano leggibili e correttamente formattati.

La suite `tests/remediation` deve risultare interamente verde con server remediation su porta `8011`.

## 5. Raccomandazioni generali

- Codificare sempre l'output in base al **contesto** (HTML, attributo, URL, JS, CSS); usare le utility
  del framework (`HtmlUtils`, template engine con auto-escaping) invece di concatenazioni manuali.
- Preferire template con **auto-escaping attivo** (Thymeleaf, ecc.), che codificano per default.
- Applicare una `Content-Security-Policy` restrittiva come difesa in profondita'.
- Validare lunghezza/formato dei campi e non esporre dettagli di errore interni al client.
