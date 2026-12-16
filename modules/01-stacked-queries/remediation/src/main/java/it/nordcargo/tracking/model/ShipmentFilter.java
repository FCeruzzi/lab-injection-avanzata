package it.nordcargo.tracking.model;

public record ShipmentFilter(
        String q,
        String city,
        ShipmentStatus status,
        SortField sort,
        boolean ascending,
        int page,
        int size) {
}
