package it.nordcargo.tracking.model;

import java.util.List;

public record SearchResult(List<Shipment> items, int page, int size, boolean hasMore) {
}
