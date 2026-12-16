package it.fitpulse.members.store;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Seed in memoria: collezione "users". Ogni documento contiene sia la password
 * in chiaro (usata dalla login vulnerabile come valore di confronto nel filtro,
 * scelta solo didattica) sia l'hash bcrypt usato dalla remediation.
 */
@Component
public class DataStore {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(10);
    private final MongoLikeCollection users;

    public DataStore() {
        List<Map<String, Object>> seed = new ArrayList<>();
        seed.add(user(1, "mario.atleta", "Member!2024", "Mario Atleta", "CUSTOMER", 1, "BASE", "2023-01-10"));
        seed.add(user(2, "laura.bianchi", "Member!2024", "Laura Bianchi", "CUSTOMER", 2, "PREMIUM", "2022-09-01"));
        seed.add(user(3, "coach.rossi", "Coach!2024", "Marco Rossi", "STAFF", null, "STAFF", "2021-03-15"));
        seed.add(user(4, "admin", "Admin!Staging24", "Giulia Ferri", "ADMIN", null, "STAFF", "2020-01-01"));
        this.users = new MongoLikeCollection(seed);
    }

    private Map<String, Object> user(int id, String username, String password, String fullName,
                                     String role, Integer customerId, String plan, String since) {
        Map<String, Object> u = new LinkedHashMap<>();
        u.put("id", id);
        u.put("username", username);
        u.put("password", password);
        u.put("passwordHash", encoder.encode(password));
        u.put("fullName", fullName);
        u.put("role", role);
        u.put("customerId", customerId);
        u.put("plan", plan);
        u.put("memberSince", since);
        return u;
    }

    public MongoLikeCollection users() {
        return users;
    }
}
