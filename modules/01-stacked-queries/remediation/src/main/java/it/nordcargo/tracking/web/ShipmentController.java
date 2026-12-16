package it.nordcargo.tracking.web;

import it.nordcargo.tracking.model.SearchResult;
import it.nordcargo.tracking.model.Shipment;
import it.nordcargo.tracking.model.ShipmentEvent;
import it.nordcargo.tracking.model.ShipmentFilter;
import it.nordcargo.tracking.model.ShipmentStatus;
import it.nordcargo.tracking.model.SortField;
import it.nordcargo.tracking.repository.AuditRepository;
import it.nordcargo.tracking.repository.ShipmentRepository;
import it.nordcargo.tracking.security.AuthInterceptor;
import it.nordcargo.tracking.security.SessionUser;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class ShipmentController {

    private static final int MAX_TEXT_LENGTH = 64;

    private final ShipmentRepository shipments;
    private final AuditRepository audit;

    public ShipmentController(ShipmentRepository shipments, AuditRepository audit) {
        this.shipments = shipments;
        this.audit = audit;
    }

    @GetMapping("/shipments")
    public SearchResult search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "created_at") String sort,
            @RequestParam(defaultValue = "desc") String dir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) throws SQLException {

        ShipmentFilter filter = new ShipmentFilter(
                requireMaxLength(q, "q"),
                requireMaxLength(city, "city"),
                parseStatus(status),
                SortField.fromParam(sort)
                        .orElseThrow(() -> new InvalidRequestException("Criterio di ordinamento non valido")),
                parseDirection(dir),
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100));

        audit.record(user.id(), "SHIPMENT_SEARCH",
                "q=" + q + "; city=" + city + "; status=" + status + "; sort=" + sort);

        SearchResult result = shipments.search(filter, user);
        if (user.isStaff()) {
            return result;
        }
        List<Shipment> visible = result.items().stream().map(Shipment::withoutInternalNotes).toList();
        return new SearchResult(visible, result.page(), result.size(), result.hasMore());
    }

    @GetMapping("/shipments/{id}")
    public Shipment detail(@PathVariable long id,
                           @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {
        Shipment shipment = shipments.findById(id, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Spedizione non trovata"));
        return user.isStaff() ? shipment : shipment.withoutInternalNotes();
    }

    @GetMapping("/shipments/{id}/events")
    public List<ShipmentEvent> events(@PathVariable long id,
                                      @RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {
        shipments.findById(id, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Spedizione non trovata"));
        return shipments.findEvents(id);
    }

    @GetMapping("/stats")
    public Map<String, Integer> stats(@RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {
        return shipments.countByStatus(user);
    }

    private static String requireMaxLength(String value, String name) {
        if (value != null && value.length() > MAX_TEXT_LENGTH) {
            throw new InvalidRequestException("Il parametro '" + name + "' supera la lunghezza massima consentita");
        }
        return value;
    }

    private static boolean parseDirection(String dir) {
        if ("asc".equalsIgnoreCase(dir)) {
            return true;
        }
        if ("desc".equalsIgnoreCase(dir)) {
            return false;
        }
        throw new InvalidRequestException("Direzione di ordinamento non valida");
    }

    private static ShipmentStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return ShipmentStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("Stato spedizione non valido");
        }
    }
}
