package it.gustobox.orders.security;

public record SessionUser(long id, String username, String fullName, String role, Integer customerId) {
    public static final String SESSION_KEY = "sessionUser";

    public boolean isStaff() {
        return "OPERATOR".equals(role) || "ADMIN".equals(role);
    }
}
