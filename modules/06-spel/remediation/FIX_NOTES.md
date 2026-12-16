# FIX_NOTES - Modulo 06: SpEL injection

## Debolezza

Il [controller vulnerabile](../vulnerable/src/main/java/it/rulehub/engine/web/GreetingController.java)
concatena il nome ricevuto dall'utente al codice di un'espressione SpEL e lo valuta con
`StandardEvaluationContext`. Un nome contenente un apice puo' terminare il letterale e inserire
operatori, riferimenti a tipi e chiamate Java.

Per esempio, il nome `Mario' + T(java.lang.String).valueOf('-TEST') + '` produce
`Gentile Mario-TEST`, invece di essere riportato letteralmente.

## Correzione

Il [controller corretto](src/main/java/it/rulehub/engine/web/GreetingController.java) usa
un'espressione fissa e passa il nome come variabile:

```java
Expression greeting = new SpelExpressionParser().parseExpression("'Gentile ' + #name");
EvaluationContext context = SimpleEvaluationContext.forReadOnlyDataBinding().build();
context.setVariable("name", body.name());
String message = greeting.getValue(context, String.class);
```

Il dato non entra mai nel codice dell'espressione: apici e sintassi SpEL rimangono testo. Il contesto
ristretto aggiunge una difesa in profondita', ma non basterebbe da solo se l'input fosse concatenato
all'espressione: gli operatori SpEL potrebbero comunque alterarne il risultato.

Per costruire un semplice saluto, la soluzione piu' semplice sarebbe `"Gentile " + name` senza SpEL;
qui l'espressione fissa serve a illustrare come separare codice e dati quando SpEL e' necessario.

## Verifica

Con l'istanza corretta sulla porta `8011`, eseguire `tests/remediation/mvnw.cmd test` dalla cartella
`tests/remediation` usando `.\mvnw.cmd test`. I test controllano anche che gli apici e i payload
restino nel messaggio letteralmente e che l'accesso richieda autenticazione.
