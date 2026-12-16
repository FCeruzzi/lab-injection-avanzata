package it.nordcargo.tracking.repository;

import it.nordcargo.tracking.model.SearchResult;
import it.nordcargo.tracking.model.Shipment;
import it.nordcargo.tracking.model.ShipmentEvent;
import it.nordcargo.tracking.model.ShipmentFilter;
import it.nordcargo.tracking.security.SessionUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ShipmentRepository {

    private static final String SELECT_SHIPMENT =
            "SELECT s.id, s.tracking_code, c.name AS customer_name, s.origin_city, s.destination_city, "
                    + "s.status, s.service_level, s.weight_kg, s.created_at, s.eta, s.internal_notes "
                    + "FROM shipments s JOIN customers c ON c.id = s.customer_id";

    private static final RowMapper<Shipment> SHIPMENT_MAPPER = (rs, rowNum) -> mapShipment(rs);

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    public ShipmentRepository(DataSource dataSource, JdbcTemplate jdbc) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    public SearchResult search(ShipmentFilter filter, SessionUser user) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_SHIPMENT).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();

        if (user.customerId() != null) {
            sql.append(" AND s.customer_id = ?");
            params.add(user.customerId());
        }
        if (filter.status() != null) {
            sql.append(" AND s.status = ?");
            params.add(filter.status().name());
        }
        if (filter.q() != null && !filter.q().isBlank()) {
            String pattern = likePattern(filter.q());
            sql.append(" AND (s.tracking_code ILIKE ? ESCAPE '\\' OR c.name ILIKE ? ESCAPE '\\')");
            params.add(pattern);
            params.add(pattern);
        }
        if (filter.city() != null && !filter.city().isBlank()) {
            String pattern = likePattern(filter.city());
            sql.append(" AND (s.origin_city ILIKE ? ESCAPE '\\' OR s.destination_city ILIKE ? ESCAPE '\\')");
            params.add(pattern);
            params.add(pattern);
        }
        sql.append(" ORDER BY ").append(filter.sort().column()).append(filter.ascending() ? " ASC" : " DESC");
        sql.append(" LIMIT ? OFFSET ?");
        params.add(filter.size() + 1);
        params.add(filter.page() * filter.size());

        List<Shipment> rows = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                statement.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    rows.add(mapShipment(rs));
                }
            }
        }

        boolean hasMore = rows.size() > filter.size();
        List<Shipment> items = hasMore ? new ArrayList<>(rows.subList(0, filter.size())) : rows;
        return new SearchResult(items, filter.page(), filter.size(), hasMore);
    }

    public Optional<Shipment> findById(long id, SessionUser user) {
        List<Shipment> result;
        if (user.customerId() != null) {
            result = jdbc.query(SELECT_SHIPMENT + " WHERE s.id = ? AND s.customer_id = ?",
                    SHIPMENT_MAPPER, id, user.customerId());
        } else {
            result = jdbc.query(SELECT_SHIPMENT + " WHERE s.id = ?", SHIPMENT_MAPPER, id);
        }
        return result.stream().findFirst();
    }

    public List<ShipmentEvent> findEvents(long shipmentId) {
        return jdbc.query(
                "SELECT id, event_time, location, description FROM shipment_events "
                        + "WHERE shipment_id = ? ORDER BY event_time DESC",
                (rs, rowNum) -> new ShipmentEvent(rs.getLong("id"),
                        rs.getTimestamp("event_time").toLocalDateTime(),
                        rs.getString("location"), rs.getString("description")),
                shipmentId);
    }

    public Map<String, Integer> countByStatus(SessionUser user) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        org.springframework.jdbc.core.RowCallbackHandler handler =
                rs -> counts.put(rs.getString("status"), rs.getInt("total"));
        if (user.customerId() != null) {
            jdbc.query("SELECT status, COUNT(*) AS total FROM shipments WHERE customer_id = ? "
                    + "GROUP BY status ORDER BY status", handler, user.customerId());
        } else {
            jdbc.query("SELECT status, COUNT(*) AS total FROM shipments GROUP BY status ORDER BY status", handler);
        }
        return counts;
    }

    private static String likePattern(String input) {
        String escaped = input.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    private static Shipment mapShipment(ResultSet rs) throws SQLException {
        return new Shipment(
                rs.getLong("id"),
                rs.getString("tracking_code"),
                rs.getString("customer_name"),
                rs.getString("origin_city"),
                rs.getString("destination_city"),
                rs.getString("status"),
                rs.getString("service_level"),
                rs.getBigDecimal("weight_kg"),
                rs.getTimestamp("created_at").toLocalDateTime(),
                rs.getDate("eta") == null ? null : rs.getDate("eta").toLocalDate(),
                rs.getString("internal_notes"));
    }
}
