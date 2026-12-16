# FIX_NOTES - Modulo 09: Path Traversal (download documenti)

Documento tecnico sulla versione corretta (`remediation/`).

> Semplificazione didattica: all'avvio l'app crea una cartella temporanea con `documents/` (area
> servita) e, accanto, `private/credentials.properties` (segreto di servizio). La path traversal
> mostrata raggiunge proprio quel file fuori dall'area documenti.

## 1. La debolezza

### 1.1 Il nome del file costruisce direttamente il percorso

Nella versione originale [`DocumentController`](../vulnerable/src/main/java/it/docushare/portal/web/DocumentController.java)
il nome fornito dall'utente viene concatenato all'area documenti e letto senza alcun controllo:

```java
File target = new File(store.documentsDir().toFile(), name); // SINK
String content = Files.readString(target.toPath(), StandardCharsets.UTF_8);
```

`new File(base, name)` **non** vincola il risultato a restare dentro `base`: se `name` contiene `../`,
il sistema operativo risale di livello e il file letto si trova **fuori** dall'area documenti.

### 1.2 L'attacco

Con un nome come:

```
../private/credentials.properties
```

il percorso risolto diventa `.../private/credentials.properties`, cioe' il file di servizio riservato
accanto all'area documenti. L'endpoint restituisce il suo contenuto (incluso `storage.master.key`).
Separatori codificati nell'URL (`..%2Fprivate%2F...`) arrivano al controller gia' decodificati, quindi
l'effetto e' identico. Lo stesso meccanismo consente, in generale, di leggere qualunque file
raggiungibile dall'utente con cui gira il processo.

## 2. Contromisure implementate

| # | Contromisura | Dove |
|---|---|---|
| 1 | **Risoluzione + normalizzazione contro una base nota**: il nome viene risolto rispetto all'area documenti canonicalizzata (`toRealPath`) e normalizzato (`normalize`), eliminando i segmenti `..`. | [DocumentController.java#L45](src/main/java/it/docushare/portal/web/DocumentController.java#L45) |
| 2 | **Containment**: il percorso risolto deve restare **dentro** l'area documenti (`startsWith(base)`) ed essere un **file regolare** collocato **direttamente** nell'area (`base.equals(parent)`), senza sottocartelle. | [DocumentController.java#L47](src/main/java/it/docushare/portal/web/DocumentController.java#L47) |
| 3 | **Allowlist dei nomi noti** (difesa in profondita'): solo i documenti presenti nell'elenco dell'area sono scaricabili. | [DocumentController.java#L53](src/main/java/it/docushare/portal/web/DocumentController.java#L53) |

```java
Path base = store.documentsDir().toRealPath();
Path resolved = base.resolve(name).normalize();
if (!resolved.startsWith(base)
        || !Files.isRegularFile(resolved)
        || !base.equals(resolved.getParent())) {
    throw new InvalidRequestException("Documento non valido");
}
String safeName = resolved.getFileName().toString();
if (!store.listNames().contains(safeName)) {
    throw new InvalidRequestException("Documento non valido");
}
String content = Files.readString(resolved, StandardCharsets.UTF_8);
```

## 3. Perche' queste misure (e non altre)

- **Decidere la base e imporre il containment** e' la difesa diretta contro la path traversal:
  qualunque sia il nome in input, il file servito puo' solo trovarsi dentro l'area documenti. La
  verifica si fa **dopo** la normalizzazione, sul percorso canonico, cosi' `..`, percorsi assoluti e
  nomi "misti" sono gia' risolti quando si controlla `startsWith`.
- **Non basta "togliere i ../".** Sostituire ingenuamente `../` con stringa vuota e' aggirabile (es.
  `....//`, doppia codifica, separatori alternativi). La canonicalizzazione + containment non dipende
  dalla forma del payload.
- **`toRealPath` sulla base** risolve anche i symlink, evitando che un collegamento dentro l'area punti
  fuori. Il confronto `base.equals(parent)` impedisce inoltre di scendere in sottocartelle inattese.
- **Allowlist** come seconda barriera: se l'insieme dei file leciti e' noto e limitato, consentire solo
  quei nomi riduce ulteriormente la superficie, utile anche quando il nome arriva da piu' punti.
- **Principio del minimo privilegio**: il processo dovrebbe avere accesso in lettura solo all'area
  documenti; cosi' anche un eventuale bypass non raggiunge file di sistema.

## 4. Verifica

Sulla versione corretta:

- `GET /api/documents/content?name=../private/credentials.properties` viene **respinto** (`400`):
  nessun contenuto riservato, nessun `storage.master.key` nella risposta;
- un nome assoluto (es. `/etc/hostname`) viene **respinto**;
- i documenti legittimi dell'elenco (es. `benvenuto.txt`) restano **serviti** (`200`).

La suite `tests/remediation` deve risultare interamente verde con server remediation su porta `8011`.

## 5. Raccomandazioni generali

- Risolvere l'input contro una base nota, normalizzare e imporre il containment (`startsWith`) sul
  percorso canonico; risolvere i symlink (`toRealPath`).
- Non affidarsi a filtri che "ripuliscono" la stringa; preferire allowlist di nomi o identificatori
  opachi mappati server-side ai file reali.
- Validare che il target sia un file regolare nella posizione attesa (niente sottocartelle o tipi
  speciali).
- Eseguire il servizio con privilegi minimi, con accesso in lettura limitato all'area dei contenuti.
- Registrare e monitorare i tentativi di accesso fuori area come segnale di attacco.
