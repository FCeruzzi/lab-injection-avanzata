package it.nordcargo.tracking.model;

public record ShipmentFilter(
        String q,
        String city,
        ShipmentStatus status,
        String sort,
        String dir,
        int page,
        int size) {
}
