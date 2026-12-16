package it.fitpulse.members.web;

import it.fitpulse.members.security.AuthInterceptor;
import it.fitpulse.members.security.SessionUser;
import it.fitpulse.members.store.DataStore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class MemberController {

    private final DataStore store;

    public MemberController(DataStore store) {
        this.store = store;
    }

    @GetMapping("/auth/me")
    public SessionUser me(@RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser session) {
        return session;
    }

    // VULNERABILE: username e password vengono inseriti nel filtro cosi' come
    // arrivano dal client. Se "password" e' un oggetto (es. {"$ne": null}) viene
    // interpretato come operatore MongoDB e la verifica della password salta.
    @PostMapping("/auth/login")
    public SessionUser login(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        if (body == null || body.get("username") == null || body.get("password") == null) {
            throw new InvalidRequestException("Username e password richiesti");
        }
        Map<String, Object> filter = new LinkedHashMap<>();
        filter.put("username", body.get("username"));
        filter.put("password", body.get("password"));

        List<Map<String, Object>> matches = store.users().find(filter);
        if (matches.isEmpty()) {
            throw new InvalidRequestException("Credenziali non valide");
        }
        Map<String, Object> doc = matches.get(0);
        SessionUser sessionUser = toSession(doc);
        request.getSession(true).setAttribute(SessionUser.SESSION_KEY, sessionUser);
        return sessionUser;
    }

    @PostMapping("/auth/logout")
    public void logout(HttpServletRequest request) {
        if (request.getSession(false) != null) {
            request.getSession(false).invalidate();
        }
    }

    @GetMapping("/profile")
    public Map<String, Object> profile(@RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {
        Map<String, Object> view = new LinkedHashMap<>();
        for (Map<String, Object> doc : store.users().find(Map.of("username", user.username()))) {
            view.put("fullName", doc.get("fullName"));
            view.put("role", doc.get("role"));
            view.put("plan", doc.get("plan"));
            view.put("memberSince", doc.get("memberSince"));
        }
        return view;
    }

    private SessionUser toSession(Map<String, Object> doc) {
        Integer customerId = doc.get("customerId") == null ? null : ((Number) doc.get("customerId")).intValue();
        return new SessionUser(
                ((Number) doc.get("id")).longValue(),
                String.valueOf(doc.get("username")),
                String.valueOf(doc.get("fullName")),
                String.valueOf(doc.get("role")),
                customerId);
    }
}
