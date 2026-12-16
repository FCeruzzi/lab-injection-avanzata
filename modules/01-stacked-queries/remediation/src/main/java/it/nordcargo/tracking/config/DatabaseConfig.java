package it.nordcargo.tracking.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;

@Configuration
public class DatabaseConfig {

    private static final String APP_SCHEMA = "NORDCARGO";

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(10);
    }

    @Bean(destroyMethod = "close")
    public DataSource dataSource(
            @Value("${nordcargo.db.url}") String url,
            @Value("${nordcargo.db.admin-user}") String adminUser,
            @Value("${nordcargo.db.admin-password}") String adminPassword,
            @Value("${nordcargo.db.app-user}") String appUser,
            @Value("${nordcargo.db.app-password}") String appPassword,
            PasswordEncoder encoder) throws SQLException {

        try (Connection admin = DriverManager.getConnection(url + ";DB_CLOSE_DELAY=-1", adminUser, adminPassword)) {
            ScriptUtils.executeSqlScript(admin, new ClassPathResource("db/schema.sql"));
            ScriptUtils.executeSqlScript(admin, new ClassPathResource("db/data.sql"));
            seedUsers(admin, encoder);
            ScriptUtils.executeSqlScript(admin, new ClassPathResource("db/privileges.sql"));
        }

        HikariDataSource ds = new HikariDataSource();
        ds.setJdbcUrl(url + ";SCHEMA=" + APP_SCHEMA);
        ds.setUsername(appUser);
        ds.setPassword(appPassword);
        ds.setMaximumPoolSize(5);
        return ds;
    }

    private void seedUsers(Connection admin, PasswordEncoder encoder) throws SQLException {
        String sql = "INSERT INTO app_users (username, password_hash, full_name, role, customer_id) VALUES (?, ?, ?, ?, ?)";
        Object[][] users = {
                {"admin",          "Admin!Staging24", "Giulia Ferri",             "ADMIN",    null},
                {"l.bianchi",      "Operator!2024",   "Luca Bianchi",             "OPERATOR", null},
                {"acme.logistica", "Customer!2024",   "Marta Colombo (Acme)",     "CUSTOMER", 1L},
                {"techno.sud",     "Customer!2024",   "Paolo Esposito (TechnoSud)", "CUSTOMER", 2L}
        };
        try (PreparedStatement ps = admin.prepareStatement(sql)) {
            for (Object[] u : users) {
                ps.setString(1, (String) u[0]);
                ps.setString(2, encoder.encode((String) u[1]));
                ps.setString(3, (String) u[2]);
                ps.setString(4, (String) u[3]);
                if (u[4] == null) {
                    ps.setNull(5, java.sql.Types.BIGINT);
                } else {
                    ps.setLong(5, (Long) u[4]);
                }
                ps.executeUpdate();
            }
        }
    }
}
