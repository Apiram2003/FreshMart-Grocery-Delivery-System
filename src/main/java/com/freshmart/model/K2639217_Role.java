package com.freshmart.model;

/**
 * Enumeration for user roles in the FreshMart system.
 * Maps to the {@code users.role} ENUM('ADMIN', 'CUSTOMER') database field.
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

    public static K2639217_Role fromDbValue(String dbValue) {
        if (dbValue == null) return null;
        for (K2639217_Role role : values()) {
            if (role.dbValue.equals(dbValue)) return role;
        }
        return null;
    }

    public boolean isAdministrator() {
        return this == ADMIN;
    }

    public boolean isCustomer() {
        return this == CUSTOMER;
    }

    public boolean isGuest() {
        return this == GUEST;
    }
}