package it.spesereport.expenses.security;

public record SessionUser(long id, String username, String fullName, String role, Integer customerId) {
    public static final String SESSION_KEY = "sessionUser";

    public boolean isStaff() {
        return !"CUSTOMER".equals(role);
    }
}
