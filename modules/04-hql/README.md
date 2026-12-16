# Modulo 04 - Ateneo Lazio Portale Studenti (ambiente di staging)

## Contesto

**Ateneo Lazio** e' un ateneo con un portale per gli studenti. Il **Portale Studenti** permette a
ogni studente di autenticarsi e cercare i propri compagni di corso; la segreteria e gli
amministratori hanno visibilita' su tutti gli studenti.

L'applicazione descritta qui e' la release **2.0.0-staging**, pubblicata in un ambiente di test in
vista del rilascio in produzione, subordinato all'esito di un **penetration test**.

L'ambiente e' popolato con dati fittizi e si ripristina riavviando l'applicazione.

## Funzionalita' esposte

- **Autenticazione** con username e password e sessione web.
- **Profili utente**: `CUSTOMER` (studente), `STAFF` (segreteria), `ADMIN`.
- **Ricerca compagni di corso**: uno studente cerca per nome gli iscritti al **proprio** corso.

### API REST

| Metodo | Percorso | Descrizione |
|---|---|---|
| `POST` | `/api/auth/login` | Login (`username`, `password`) |
| `GET` | `/api/auth/me` | Utente corrente |
| `POST` | `/api/auth/logout` | Logout |
| `GET` | `/api/classmates` | Ricerca studenti. Parametro: `q` (nome) |

## Architettura

| Componente | Tecnologia |
|---|---|
| Backend | Java 17+, Spring Boot 3.5, Spring MVC, Spring Data JPA (Hibernate) |
| Database | H2 (in memoria, ricreato a ogni avvio) |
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

Fermare e riavviare l'applicazione: schema e dati di esempio vengono ricreati a ogni avvio.

## Credenziali di test

| Username | Password | Profilo | Corso |
|---|---|---|---|
| `g.rossi` | `Student!2024` | `CUSTOMER` | INF-2024 |
| `m.bianchi` | `Student!2024` | `CUSTOMER` | INF-2024 |
| `s.conti` | `Student!2024` | `CUSTOMER` | MED-2024 |
| `l.ferrari` | `Student!2024` | `CUSTOMER` | MED-2024 |
| `segreteria` | `Staff!2024` | `STAFF` | - |
| `admin` | `Admin!Staging24` | `ADMIN` | - |

## Ambito del test

- Applicazione web e API REST sulle porte indicate, in esecuzione in locale.
- Obiettivo: valutare la riservatezza dei dati tra studenti di corsi diversi.
- Non sono in ambito sistemi diversi da quelli avviati localmente da questo progetto.

## Vulnerabilita' in breve

Questo modulo mostra una vulnerabilita' di tipo **HQL Injection** (Hibernate Query Language): il
valore di ricerca viene concatenato direttamente nel testo della query HQL. Un payload puo' riscrivere
la clausola `WHERE` ed estendere la ricerca oltre lo scope del proprio corso.

La versione `remediation/` elimina questa esposizione mantenendo le stesse funzionalita'.

## Navigazione e test da browser (senza proxy)

Dopo il login la ricerca legge il parametro `q` dalla query string. Esempi:

- `http://localhost:8010/?q=Rossi`
- `http://localhost:8010/?q=Bianchi`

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
| [`classmatesSearchMustNotLeakOtherCourses`](tests/vulnerable/src/test/java/it/ateneolazio/tests/HqlInjectionSecurityTest.java#L50) | [StudentController.java#L71](vulnerable/src/main/java/it/ateneolazio/portal/web/StudentController.java#L71) |
| [`classmatesSearchMustStayInOwnCourse`](tests/vulnerable/src/test/java/it/ateneolazio/tests/HqlInjectionSecurityTest.java#L62) | [StudentController.java#L71](vulnerable/src/main/java/it/ateneolazio/portal/web/StudentController.java#L71) |

## Payload di exploit per verificare la vulnerabilita'

Dopo il login come `g.rossi` / `Student!2024` (corso `INF-2024`), usa sul parametro `q`:

- Payload grezzo:
  `%' OR '1'='1' OR s.fullName LIKE '%`

- URL da inviare:
  `http://localhost:8010/api/classmates?q=%25%27%20OR%20%271%27%3D%271%27%20OR%20s.fullName%20LIKE%20%27%25`

Il valore viene concatenato nel testo HQL. La condizione `'1'='1'` rende la `WHERE` sempre vera, quindi
la query restituisce **tutti** gli studenti, inclusi quelli del corso `MED-2024` (es. matricola
`MED200`), fuori dallo scope del profilo `CUSTOMER`.

Nella versione `remediation/` il valore e' passato come parametro della query (mai concatenato) e lo
scope del corso e' imposto lato server: l'input viene cercato come testo e non modifica la query.

### Se la porta e' gia' occupata

Se un vecchio processo Java resta in ascolto su `8010` o `8011`, esegui dalla root del repository:

```powershell
.\scripts\free-ports.ps1
```
