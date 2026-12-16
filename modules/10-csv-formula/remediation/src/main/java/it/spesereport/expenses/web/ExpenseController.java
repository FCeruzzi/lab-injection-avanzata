package it.spesereport.expenses.web;

import it.spesereport.expenses.security.AuthInterceptor;
import it.spesereport.expenses.security.SessionUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ExpenseController {

    // Caratteri che, in testa a una cella, Excel/LibreOffice/Sheets interpretano
    // come inizio di formula (inclusi tab e ritorno a capo).
    private static final String FORMULA_TRIGGERS = "=+-@\t\r";

    private final List<Expense> expenses = new ArrayList<>();

    public ExpenseController() {
        expenses.add(new Expense("Taxi aeroporto", 42.50, "trasporti"));
        expenses.add(new Expense("Pranzo cliente", 68.00, "vitto"));
    }

    // Registra una nota spese.
    @PostMapping("/expenses")
    public synchronized Map<String, Object> add(
            @RequestBody ExpenseRequest body,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (body == null || body.description() == null || body.category() == null) {
            throw new InvalidRequestException("description, amount e category richiesti");
        }
        if (body.description().length() > 500 || body.category().length() > 200) {
            throw new InvalidRequestException("Campi troppo lunghi");
        }
        expenses.add(new Expense(body.description(), body.amount(), body.category()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", expenses.size());
        return result;
    }

    // Esporta le note spese in CSV.
    // CORRETTO: ogni cella passa da csvCell(), che (1) neutralizza il prefisso di
    // formula anteponendo un apostrofo quando la cella inizia con = + - @ (o
    // tab/CR), e (2) applica il quoting RFC 4180 (virgolette sempre, " raddoppiate).
    // Cosi' il contenuto resta un dato e non puo' diventare una formula ne' rompere
    // la struttura del CSV.
    @GetMapping("/expenses/export")
    public synchronized ResponseEntity<String> export(
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        StringBuilder csv = new StringBuilder("descrizione,importo,categoria\n");
        for (Expense e : expenses) {
            csv.append(csvCell(e.description())).append(",")
               .append(csvCell(String.valueOf(e.amount()))).append(",")
               .append(csvCell(e.category())).append("\n");
        }

        return ResponseEntity.ok()
                .header("Content-Type", "text/csv; charset=UTF-8")
                .header("Content-Disposition", "attachment; filename=\"spese.csv\"")
                .body(csv.toString());
    }

    static String csvCell(String value) {
        String v = value == null ? "" : value;
        // 1) Neutralizzazione formula: prefisso ' se inizia con un carattere trigger.
        if (!v.isEmpty() && FORMULA_TRIGGERS.indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        // 2) Quoting RFC 4180: raddoppia le " e avvolge sempre la cella tra virgolette.
        v = v.replace("\"", "\"\"");
        return "\"" + v + "\"";
    }

    private record Expense(String description, double amount, String category) {}

    public record ExpenseRequest(String description, double amount, String category) {}
}
