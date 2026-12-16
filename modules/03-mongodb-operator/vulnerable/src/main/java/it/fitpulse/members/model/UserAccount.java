package it.fitpulse.members.model;

public record UserAccount(long id, String username, String passwordHash, String fullName, String role, Integer customerId) {
}
