# Lab Injection Advanced

Laboratorio didattico modulare dedicato alle vulnerabilita' di tipo **Injection**. Ogni modulo contiene una **applicazione vulnerabile** e la sua **versione corretta (remediation)**, presentate come ambienti di staging realistici da sottoporre a penetration test.

> **Uso esclusivo didattico.** Le applicazioni di questo repository sono volutamente vulnerabili. Eseguirle solo in locale, mai su reti o server esposti, e non riutilizzare le tecniche contro sistemi senza autorizzazione esplicita.

## Convenzioni

### Struttura di un modulo

```text
modules/XX-<slug>/
├── README.md              Scenario applicativo, avvio e credenziali di test (senza indizi)
├── vulnerable/            Progetto completo e autonomo, con la vulnerabilita'
├── remediation/           Progetto completo e autonomo, corretto
│   └── FIX_NOTES.md       Causa tecnica e contromisure (solo qui)
└── tests/
    ├── vulnerable/        Suite test black-box contro l'istanza vulnerable
    └── remediation/       Suite test black-box contro l'istanza remediation
```

- `vulnerable/` e `remediation/` sono **due progetti indipendenti**: non condividono codice, file o dipendenze e possono essere pubblicati in repository separati. L'unico elemento comune e' il `README.md` del modulo.
- Il `README.md` del modulo descrive scenario, avvio, test e panoramica della vulnerabilita' in linguaggio didattico (senza dettagli di remediation).
- Le spiegazioni tecniche e le contromisure sono solo in `remediation/FIX_NOTES.md`.

### Avvio

Nessun modulo richiede Docker. Tutti i moduli sono in Java: si aprono direttamente dall'IDE e si avviano dalla classe principale, oppure da riga di comando con il wrapper incluso (`./mvnw` su Linux/macOS, `mvnw.cmd` su Windows). Le istruzioni dettagliate, i requisiti e le credenziali sono nel `README.md` di ciascun modulo.

### Porte

Per tutti i moduli del laboratorio usiamo la stessa coppia di porte:

| Istanza | Porta |
|---|---|
| `vulnerable/` | `8010` |
| `remediation/` | `8011` |

Nota operativa: i moduli non vanno avviati in parallelo tra loro. Prima di passare da un modulo al successivo, chiudi l'istanza attiva e libera le porte.

### Ripristino

Quando il modulo usa un database in memoria, lo stato iniziale viene ricreato a ogni avvio: per ripristinarlo basta riavviare l'applicazione.

## Indice dei moduli

| # | Modulo | Stato |
|---|---|---|
| 01 | [Stacked / Piggy-backed Queries](modules/01-stacked-queries/README.md) | Disponibile |
| 02 | [MongoDB Query Injection](modules/02-mongodb-query/README.md) | Disponibile |
| 03 | [MongoDB Operator Injection](modules/03-mongodb-operator/README.md) | Disponibile |
| 04 | [HQL Injection (Hibernate)](modules/04-hql/README.md) | Disponibile |
| 05 | [OS Command Injection](modules/05-os-command/README.md) | Disponibile |
| 06 | [Spring Expression Language Injection (SpEL)](modules/06-spel/README.md) | Disponibile |
| 07 | [HTML Injection](modules/07-html-injection/README.md) | Disponibile |
| 08 | [Blind XXE](modules/08-blind-xxe/README.md) | Disponibile |
| 09 | [Path Traversal / Directory Traversal](modules/09-path-traversal/README.md) | Disponibile |
| 10 | [CSV / Formula Injection](modules/10-csv-formula/README.md) | Disponibile |

### Se la porta e' gia' occupata

Se un vecchio processo resta in ascolto su `8010` o `8011`, libera le porte dalla root del
repository con lo script incluso (unica fonte di verita'):

```powershell
.\scripts\free-ports.ps1
```

### Troubleshooting rapido

Errore: `Port 8010 was already in use`

1. Esegui `.\scripts\free-ports.ps1` dalla root del repository.
2. Verifica che nessun altro modulo sia in esecuzione (un solo modulo attivo per volta).
3. Attendi 2-3 secondi e rilancia il modulo.
