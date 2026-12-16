# FIX_NOTES - Modulo 08: Blind XXE (XML External Entity)

Documento tecnico sulla versione corretta (`remediation/`).

## 1. La debolezza

### 1.1 Parser XML con impostazioni di default

Nella versione originale [`InvoiceController.parse`](../vulnerable/src/main/java/it/fatturagw/intake/web/InvoiceController.java)
il `DocumentBuilderFactory` e' usato senza alcun hardening:

```java
DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
DocumentBuilder builder = factory.newDocumentBuilder();
Document doc = builder.parse(new InputSource(new StringReader(xml)));
```

Il default consente **DTD** ed **entita' esterne**.

### 1.2 Risoluzione di entita' esterne

Una fattura che dichiara una entita' esterna:

```xml
<!DOCTYPE invoice [ <!ENTITY xxe SYSTEM "file:///.../file-riservato.txt"> ]>
<invoice><customer>&xxe;</customer></invoice>
```

fa leggere al parser il file puntato: il contenuto entra nell'albero XML ed e' restituito come
intestatario. Le varianti **blind/out-of-band** usano un DTD esterno e un canale di rete per
esfiltrare dati quando il risultato non e' riflesso. L'impatto include lettura di file locali, SSRF e
(in casi estremi) denial of service (billion laughs).

### 1.3 Aggravante

Il formato "fattura XML" e' un punto di ingresso tipico per documenti di terzi: superfici di questo
tipo sono esposte a input non fidato per definizione.

## 2. Contromisure implementate

| # | Contromisura | Dove |
|---|---|---|
| 1 | **`disallow-doctype-decl = true`**: qualsiasi dichiarazione DOCTYPE/DTD fa fallire il parsing. E' la difesa primaria e la piu' robusta: senza DTD non si possono dichiarare entita'. | [InvoiceController.java](src/main/java/it/fatturagw/intake/web/InvoiceController.java) |
| 2 | **Disabilitazione di entita' esterne** (general e parameter), **DTD esterni** (`load-external-dtd=false`), **XInclude** e `expandEntityReferences=false`. Difese ridondanti in profondita'. | [InvoiceController.java](src/main/java/it/fatturagw/intake/web/InvoiceController.java) |
| 3 | **`ACCESS_EXTERNAL_DTD` / `ACCESS_EXTERNAL_SCHEMA` = ""**: nessun accesso a risorse esterne (file/http) durante il parsing. | [InvoiceController.java](src/main/java/it/fatturagw/intake/web/InvoiceController.java) |
| 4 | Limite di dimensione sul documento; gestione errori sicura con `errorId` e messaggio generico (il documento con DTD e' rifiutato con errore client). | [InvoiceController.java](src/main/java/it/fatturagw/intake/web/InvoiceController.java), [ApiExceptionHandler.java](src/main/java/it/fatturagw/intake/web/ApiExceptionHandler.java) |

## 3. Perche' queste misure (e non altre)

- **Vietare il DOCTYPE e' la difesa canonica (OWASP).** Se l'applicazione non ha bisogno di DTD (quasi
  sempre), `disallow-doctype-decl=true` elimina alla radice entita', espansioni e DTD esterni, con una
  sola impostazione. E' preferibile a disabilitare le singole feature.
- **Le altre feature sono ridondanza in profondita'.** Coprono i casi in cui, per compatibilita', il
  DOCTYPE dovesse essere ammesso: anche in quello scenario entita' e risorse esterne restano bloccate.
- **Non ci si affida al controllo del contenuto.** Filtrare la stringa XML alla ricerca di `<!DOCTYPE`
  e' fragile (encoding, spazi, varianti): la configurazione del parser e' l'unico punto affidabile.
- **Stesso principio per ogni parser XML** del progetto: `SAXParserFactory`, `XMLInputFactory` (StAX),
  `TransformerFactory`, `SchemaFactory`, `Unmarshaller` vanno configurati allo stesso modo.

## 4. Verifica

Sulla versione corretta:

- una fattura con entita' esterna non viene risolta: nessun contenuto di file compare nel risultato;
- un documento che contiene un DOCTYPE viene rifiutato con errore client;
- le fatture benigne (senza DTD) vengono analizzate correttamente.

La suite `tests/remediation` deve risultare interamente verde con server remediation su porta `8011`.

## 5. Raccomandazioni generali

- Disabilitare DTD ed entita' esterne su **tutte** le factory XML (DOM, SAX, StAX, Transformer,
  Schema, JAXB). Dove possibile, `disallow-doctype-decl=true`.
- Attivare `FEATURE_SECURE_PROCESSING` e limitare l'accesso a risorse esterne
  (`ACCESS_EXTERNAL_DTD`/`ACCESS_EXTERNAL_SCHEMA`).
- Validare dimensione dei documenti e non esporre dettagli di errore interni al client.
- Dove serve un DTD, usare una allowlist locale e mai risorse remote.
