package it.nordcargo.tracking.model;

import java.time.LocalDateTime;

public record ShipmentEvent(long id, LocalDateTime eventTime, String location, String description) {
}
