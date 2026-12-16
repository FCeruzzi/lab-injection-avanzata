package it.nordcargo.tracking.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Shipment(
        long id,
        String trackingCode,
        String customerName,
        String originCity,
        String destinationCity,
        String status,
        String serviceLevel,
        BigDecimal weightKg,
        LocalDateTime createdAt,
        LocalDate eta,
        String internalNotes) {

    public Shipment withoutInternalNotes() {
        return new Shipment(id, trackingCode, customerName, originCity, destinationCity, status,
                serviceLevel, weightKg, createdAt, eta, null);
    }
}
