package it.fitpulse.members.web;

import it.fitpulse.members.security.AuthInterceptor;
import it.fitpulse.members.security.SessionUser;
import it.fitpulse.members.store.DataStore;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCrypt;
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

    // CORRETTO: username e password devono essere stringhe (gli oggetti/operatori
    // sono rifiutati). La ricerca usa solo lo username come filtro tipizzato; la
    // password non entra mai nella query e viene verificata con bcrypt.
    @PostMapping("/auth/login")
    public SessionUser login(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        if (body == null) {
            throw new InvalidRequestException("Username e password richiesti");
        }
        Object rawUser = body.get("username");
        Object rawPass = body.get("password");
        if (!(rawUser instanceof String username) || !(rawPass instanceof String password)) {
            throw new InvalidRequestException("Username e password devono essere stringhe");
        }

        List<Map<String, Object>> matches = store.users().find(Map.of("username", username));
        if (matches.isEmpty()) {
            throw new InvalidRequestException("Credenziali non valide");
        }
        Map<String, Object> doc = matches.get(0);
        if (!BCrypt.checkpw(password, String.valueOf(doc.get("passwordHash")))) {
            throw new InvalidRequestException("Credenziali non valide");
        }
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
