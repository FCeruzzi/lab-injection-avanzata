package it.spesereport.expenses.web;

import it.spesereport.expenses.model.UserAccount;
import it.spesereport.expenses.security.AuthInterceptor;
import it.spesereport.expenses.security.SessionUser;
import it.spesereport.expenses.store.Accounts;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AuthController {

    private final Accounts accounts;

    public AuthController(Accounts accounts) {
        this.accounts = accounts;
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
        UserAccount account = accounts.find(body.username())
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

    public record LoginRequest(String username, String password) {}
}
