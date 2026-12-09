package com.freshmart.model;

/**
 * Enumeration for user roles in the FreshMart system.
 * Maps persistent roles to the {@code users.role} ENUM('ADMIN', 'CUSTOMER') database field.
 * {@link #GUEST} is an in-memory browsing role and is never persisted in the {@code users} table.
 */
public enum K2639217_Role {
    ADMIN("ADMIN", true),
    CUSTOMER("CUSTOMER", true),
    GUEST(null, false);

    private final String dbValue;
    private final boolean persistable;

    K2639217_Role(String dbValue, boolean persistable) {
        this.dbValue = dbValue;
        this.persistable = persistable;
    }

    public String getDbValue() {
        return dbValue;
    }

    public boolean isPersistable() {
        return persistable;
    }

    /** Maps a database role string ('ADMIN' or 'CUSTOMER') to its enum value; returns null for GUEST/unknown. */
    public static K2639217_Role fromDbValue(String dbValue) {
        if (dbValue == null || dbValue.isBlank()) {
            return null;
        }
        String normalized = dbValue.trim();
        for (K2639217_Role role : values()) {
            if (role.persistable && role.dbValue != null && role.dbValue.equalsIgnoreCase(normalized)) {
                return role;
            }
        }
        return null;
    }

    public boolean isAdministrator() {
        return this == ADMIN;
    }

    public boolean isCustomer() {
        return this == CUSTOMER;
    }

    public boolean isCustomerOrAbove() {
        return this == CUSTOMER || this == ADMIN;
    }

    public boolean isGuest() {
        return this == GUEST;
    }
}
