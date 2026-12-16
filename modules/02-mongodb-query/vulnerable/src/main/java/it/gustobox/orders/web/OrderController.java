package it.gustobox.orders.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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

@RestController
@RequestMapping("/api")
public class OrderController {

    private final DataStore store;
    private final ObjectMapper mapper = new ObjectMapper();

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

    // VULNERABILE: il valore di ricerca "q" viene concatenato direttamente nel
    // testo del query document, poi interpretato come filtro Mongo.
    @GetMapping("/orders")
    public List<Map<String, Object>> orders(
            @RequestParam(required = false, defaultValue = "") String q,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) throws Exception {

        String json;
        if (user.isStaff()) {
            json = "{ \"orderCode\": { \"$regex\": \"" + q + "\", \"$options\": \"i\" } }";
        } else {
            json = "{ \"customerId\": " + user.customerId()
                    + ", \"orderCode\": { \"$regex\": \"" + q + "\", \"$options\": \"i\" } }";
        }
        Map<String, Object> filter = mapper.readValue(json, new TypeReference<LinkedHashMap<String, Object>>() {});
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
