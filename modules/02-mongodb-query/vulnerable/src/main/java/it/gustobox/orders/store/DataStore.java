package it.gustobox.orders.store;

import it.gustobox.orders.model.UserAccount;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Seed in memoria: utenti e collezione "orders". Ricreato ad ogni avvio.
 */
@Component
public class DataStore {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(10);
    private final Map<String, UserAccount> users = new LinkedHashMap<>();
    private final MongoLikeCollection orders;

    public DataStore() {
        register(1, "bar.centrale", "Customer!2024", "Bar Centrale S.r.l.", "CUSTOMER", 1);
        register(2, "pizza.napoli", "Customer!2024", "Pizza Napoli S.a.s.", "CUSTOMER", 2);
        register(3, "l.verdi", "Operator!2024", "Laura Verdi", "OPERATOR", null);
        register(4, "admin", "Admin!Staging24", "Giulia Ferri", "ADMIN", null);
        this.orders = new MongoLikeCollection(seedOrders());
    }

    private void register(long id, String username, String password, String fullName, String role, Integer customerId) {
        users.put(username, new UserAccount(id, username, encoder.encode(password), fullName, role, customerId));
    }

    private List<Map<String, Object>> seedOrders() {
        List<Map<String, Object>> list = new ArrayList<>();
        list.add(order(1, "GB-1001", 1, "Bar Centrale S.r.l.", "Forno Aurora", 48.50, "DELIVERED", "Via Roma 1, Milano"));
        list.add(order(2, "GB-1002", 1, "Bar Centrale S.r.l.", "Sushi Koi", 72.00, "IN_TRANSIT", "Via Roma 1, Milano"));
        list.add(order(3, "GB-2001", 2, "Pizza Napoli S.a.s.", "Forno Aurora", 33.90, "DELIVERED", "Corso Umberto 9, Napoli"));
        list.add(order(4, "GB-2002", 2, "Pizza Napoli S.a.s.", "Gelati Bianco", 15.00, "CANCELLED", "Corso Umberto 9, Napoli"));
        list.add(order(5, "GB-2003", 2, "Pizza Napoli S.a.s.", "Sushi Koi", 120.00, "IN_TRANSIT", "Corso Umberto 9, Napoli"));
        return list;
    }

    private Map<String, Object> order(int id, String code, int customerId, String customerName,
                                      String restaurant, double total, String status, String address) {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("id", id);
        o.put("orderCode", code);
        o.put("customerId", customerId);
        o.put("customerName", customerName);
        o.put("restaurant", restaurant);
        o.put("total", total);
        o.put("status", status);
        o.put("address", address);
        return o;
    }

    public Optional<UserAccount> findUser(String username) {
        return Optional.ofNullable(users.get(username));
    }

    public PasswordEncoder encoder() {
        return encoder;
    }

    public MongoLikeCollection orders() {
        return orders;
    }
}
