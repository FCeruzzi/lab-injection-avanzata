package it.nordcargo.tracking.model;

import java.time.LocalDateTime;

public record AuditEntry(long id, String username, String action, String detail, LocalDateTime createdAt) {
}
