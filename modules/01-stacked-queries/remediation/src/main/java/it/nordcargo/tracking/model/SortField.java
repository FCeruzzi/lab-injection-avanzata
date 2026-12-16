package it.nordcargo.tracking.model;

import java.util.Locale;
import java.util.Optional;

public enum SortField {
    CREATED_AT("s.created_at"),
    ETA("s.eta"),
    TRACKING_CODE("s.tracking_code"),
    WEIGHT_KG("s.weight_kg"),
    STATUS("s.status");

    private final String column;

    SortField(String column) {
        this.column = column;
    }

    public String column() {
        return column;
    }

    public static Optional<SortField> fromParam(String value) {
        try {
            return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException | NullPointerException e) {
            return Optional.empty();
        }
    }
}
