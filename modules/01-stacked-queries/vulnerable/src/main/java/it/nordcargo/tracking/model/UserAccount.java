package it.nordcargo.tracking.model;

public record UserAccount(long id, String username, String passwordHash, String fullName, String role,
                          Long customerId, boolean active) {
}
