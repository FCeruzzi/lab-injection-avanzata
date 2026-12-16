package it.nordcargo.tracking.repository;

import it.nordcargo.tracking.model.UserAccount;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UserAccount> findByUsername(String username) {
        return jdbc.query(
                "SELECT id, username, password_hash, full_name, role, customer_id, active "
                        + "FROM app_users WHERE username = ?",
                (rs, rowNum) -> new UserAccount(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("password_hash"),
                        rs.getString("full_name"),
                        rs.getString("role"),
                        (Long) rs.getObject("customer_id"),
                        rs.getBoolean("active")),
                username).stream().findFirst();
    }
}
