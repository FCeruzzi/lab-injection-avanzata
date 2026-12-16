package it.nordcargo.tracking.security;

public record SessionUser(long id, String username, String fullName, String role, Long customerId) {

    public static final String SESSION_KEY = "nordcargo.user";

    public boolean isStaff() {
        return "ADMIN".equals(role) || "OPERATOR".equals(role);
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }
}
