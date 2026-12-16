package it.nordcargo.tracking.repository;

import it.nordcargo.tracking.model.AuditEntry;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class AuditRepository {

    private static final int MAX_DETAIL_LENGTH = 255;

    private final JdbcTemplate jdbc;

    public AuditRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void record(long userId, String action, String detail) {
        String safeDetail = detail != null && detail.length() > MAX_DETAIL_LENGTH
                ? detail.substring(0, MAX_DETAIL_LENGTH)
                : detail;
        jdbc.update("INSERT INTO audit_log (user_id, action, detail) VALUES (?, ?, ?)",
                userId, action, safeDetail);
    }

    public List<AuditEntry> latest(int limit) {
        return jdbc.query(
                "SELECT a.id, u.username, a.action, a.detail, a.created_at "
                        + "FROM audit_log a LEFT JOIN app_users u ON u.id = a.user_id "
                        + "ORDER BY a.created_at DESC, a.id DESC LIMIT ?",
                (rs, rowNum) -> new AuditEntry(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("action"),
                        rs.getString("detail"),
                        rs.getTimestamp("created_at").toLocalDateTime()),
                limit);
    }
}
