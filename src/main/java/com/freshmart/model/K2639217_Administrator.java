package com.freshmart.model;

import java.util.Objects;

/**
 * Administrator user extending the base User class.
 * Maps to the {@code users} table with role='ADMIN'.
 * Administrator accounts are preconfigured and have full management privileges.
 */
public class K2639217_Administrator extends K2639217_User {

    /**
     * Default constructor. Sets role to ADMIN and active to true.
     */
    public K2639217_Administrator() {
        super();
    }

    /**
     * Parameterized constructor.
     * 
     * @param id Unique identifier
     * @param email Email address
     * @param username Login username
     */
    public K2639217_Administrator(long id, String email, String username) {
        super(id, email, username, K2639217_Role.ADMIN, true);
    }

    /**
     * Checks if this user is an administrator.
     * 
     * @return true if this administrator has the ADMINISTRATOR role
     */
    public boolean isAdministrator() {
        return role == K2639217_Role.ADMIN;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        K2639217_Administrator that = (K2639217_Administrator) o;
        return Objects.equals(getRole(), that.getRole());
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), getRole());
    }
}