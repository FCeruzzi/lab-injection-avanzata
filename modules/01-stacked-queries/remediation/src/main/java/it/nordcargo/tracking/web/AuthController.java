package it.nordcargo.tracking.web;

import it.nordcargo.tracking.model.UserAccount;
import it.nordcargo.tracking.repository.AuditRepository;
import it.nordcargo.tracking.repository.UserRepository;
import it.nordcargo.tracking.security.AuthInterceptor;
import it.nordcargo.tracking.security.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record LoginRequest(String username, String password) {
    }

    private final UserRepository users;
    private final AuditRepository audit;
    private final PasswordEncoder encoder;

    public AuthController(UserRepository users, AuditRepository audit, PasswordEncoder encoder) {
        this.users = users;
        this.audit = audit;
        this.encoder = encoder;
    }

    @PostMapping("/login")
    public SessionUser login(@RequestBody LoginRequest body, HttpServletRequest request) {
        if (body == null || body.username() == null || body.password() == null) {
            throw new InvalidRequestException("Username e password sono obbligatori");
        }
        UserAccount account = users.findByUsername(body.username())
                .filter(UserAccount::active)
                .filter(u -> encoder.matches(body.password(), u.passwordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenziali non valide"));

        request.getSession(true);
        request.changeSessionId();
        SessionUser user = new SessionUser(account.id(), account.username(), account.fullName(),
                account.role(), account.customerId());
        request.getSession().setAttribute(SessionUser.SESSION_KEY, user);
        audit.record(user.id(), "LOGIN", user.username());
        return user;
    }

    @GetMapping("/me")
    public SessionUser me(@RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {
        return user;
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
