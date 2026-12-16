package it.nordcargo.tracking.web;

import it.nordcargo.tracking.model.AuditEntry;
import it.nordcargo.tracking.repository.AuditRepository;
import it.nordcargo.tracking.security.AuthInterceptor;
import it.nordcargo.tracking.security.SessionUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AuditRepository audit;

    public AdminController(AuditRepository audit) {
        this.audit = audit;
    }

    @GetMapping("/audit")
    public List<AuditEntry> auditLog(@RequestAttribute(AuthInterceptor.REQUEST_ATTRIBUTE) SessionUser user) {
        return audit.latest(100);
    }
}
