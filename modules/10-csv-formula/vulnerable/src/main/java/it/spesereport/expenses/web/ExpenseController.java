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
        expenses.add(new Expense(body.description(), body.amount(), body.category()));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", expenses.size());
        return result;
    }

    // Esporta le note spese in CSV.
    // VULNERABILE: i campi testuali (description, category) vengono scritti GREZZI
    // nella cella. Un valore che inizia con = + - @ (o tab/CR) viene interpretato
    // come FORMULA quando il CSV e' aperto in Excel/LibreOffice/Sheets: CSV/Formula
    // injection (esfiltrazione dati, DDE, ecc.).
    @GetMapping("/expenses/export")
    public synchronized ResponseEntity<String> export(
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        StringBuilder csv = new StringBuilder("descrizione,importo,categoria\n");
        for (Expense e : expenses) {
            csv.append(e.description()).append(",")
               .append(e.amount()).append(",")
               .append(e.category()).append("\n");
        }

        return ResponseEntity.ok()
                .header("Content-Type", "text/csv; charset=UTF-8")
                .header("Content-Disposition", "attachment; filename=\"spese.csv\"")
                .body(csv.toString());
    }

    private record Expense(String description, double amount, String category) {}

    public record ExpenseRequest(String description, double amount, String category) {}
}
