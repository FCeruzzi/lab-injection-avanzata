package it.gustobox.orders.web;

import it.gustobox.orders.model.UserAccount;
import it.gustobox.orders.security.AuthInterceptor;
import it.gustobox.orders.security.SessionUser;
import it.gustobox.orders.store.DataStore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api")
public class OrderController {

    private static final int MAX_QUERY_LENGTH = 64;

    private final DataStore store;

    public OrderController(DataStore store) {
        this.store = store;
    }

    @GetMapping("/auth/me")
    public SessionUser me(@RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser session) {
        return session;
    }

    @PostMapping("/auth/login")
    public SessionUser login(@RequestBody LoginRequest body, HttpServletRequest request) {
        if (body == null || body.username() == null || body.password() == null) {
            throw new InvalidRequestException("Username e password richiesti");
        }
        UserAccount account = store.findUser(body.username())
                .orElseThrow(() -> new InvalidRequestException("Credenziali non valide"));
        if (!BCrypt.checkpw(body.password(), account.passwordHash())) {
            throw new InvalidRequestException("Credenziali non valide");
        }
        SessionUser sessionUser = new SessionUser(account.id(), account.username(), account.fullName(), account.role(), account.customerId());
        request.getSession(true).setAttribute(SessionUser.SESSION_KEY, sessionUser);
        return sessionUser;
    }

    @PostMapping("/auth/logout")
    public void logout(HttpServletRequest request) {
        if (request.getSession(false) != null) {
            request.getSession(false).invalidate();
        }
    }

    // CORRETTO: il filtro e' costruito in modo tipizzato. Lo scope (customerId)
    // e' imposto lato server e non e' sovrascrivibile; il valore di ricerca e'
    // trattato come testo letterale (regex "quotata"), mai come query document.
    @GetMapping("/orders")
    public List<Map<String, Object>> orders(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {

        if (q.length() > MAX_QUERY_LENGTH) {
            throw new InvalidRequestException("Parametro di ricerca troppo lungo");
        }

        Map<String, Object> filter = new LinkedHashMap<>();
        if (!user.isStaff()) {
            filter.put("customerId", user.customerId());
        }
        Map<String, Object> codeMatch = new LinkedHashMap<>();
        codeMatch.put("$regex", Pattern.quote(q));
        codeMatch.put("$options", "i");
        filter.put("orderCode", codeMatch);

        return store.orders().find(filter);
    }

    @GetMapping("/stats")
    public Map<String, Integer> stats(@RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {
        Map<String, Object> filter = new LinkedHashMap<>();
        if (!user.isStaff()) {
            filter.put("customerId", user.customerId());
        }
        Map<String, Integer> counts = new TreeMap<>();
        for (Map<String, Object> o : store.orders().find(filter)) {
            counts.merge(String.valueOf(o.get("status")), 1, Integer::sum);
        }
        return counts;
    }

    public record LoginRequest(String username, String password) {}
}
