package it.fatturagw.intake.store;

import it.fatturagw.intake.model.UserAccount;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Elenco utenti in memoria con password cifrate (bcrypt). Ricreato a ogni avvio.
 */
@Component
public class Accounts {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(10);
    private final Map<String, UserAccount> byUsername = new LinkedHashMap<>();

    public Accounts() {
        add(1L, "n.gallo", "Operator!2024", "Nadia Gallo", "OPERATOR", null);
        add(2L, "fatture.admin", "Admin!Staging24", "Ivan Costa", "ADMIN", null);
    }

    private void add(long id, String username, String password, String fullName, String role, Integer customerId) {
        byUsername.put(username, new UserAccount(id, username, encoder.encode(password), fullName, role, customerId));
    }

    public Optional<UserAccount> find(String username) {
        return Optional.ofNullable(byUsername.get(username));
    }
}
