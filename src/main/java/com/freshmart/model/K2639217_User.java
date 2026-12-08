package com.freshmart.model;

import java.util.Objects;

/**
 * Base class for all user types in FreshMart.
 * Encapsulates common user attributes and enforces role-based invariants.
 * Maps to the {@code users} database table.
 * 
 * @see K2639217_Administrator
 * @see K2639217_Customer
 */
public class K2639217_User {

    /** Unique identifier. */
    long id;

    /** Email address. */
    String email;

    /** Login username. */
    String username;

    /** User role. */
    K2639217_Role role;

    /** Whether the user account is active. */
    boolean active;

    /** Password hash (BCrypt). Set by authentication service during registration. */
    String passwordHash;

    /**
     * Default constructor. Sets role to CUSTOMER.
     */
    public K2639217_User() {
        this.role = K2639217_Role.CUSTOMER;
        this.active = true;
    }

    /**
     * Parameterized constructor.
     * 
     * @param id Unique identifier
     * @param email Email address
     * @param username Login username
     * @param role User role
     * @param active Whether the user is active
     */
    public K2639217_User(long id, String email, String username, K2639217_Role role, boolean active) {
        this.id = id;
        this.email = email;
        this.username = username;
        this.role = role;
        this.active = active;
    }

    // Getters and Setters

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public K2639217_Role getRole() {
        return role;
    }

    public void setRole(K2639217_Role role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        K2639217_User user = (K2639217_User) o;
        return id == user.id && active == user.active && Objects.equals(email, user.email) && Objects.equals(username, user.username) && role == user.role;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, email, username, role, active);
    }

    @Override
    public String toString() {
        return "K2639217_User{" +
                "id=" + id +
                ", email='" + email + '\'' +
                ", username='" + username + '\'' +
                ", role=" + role +
                ", active=" + active +
                '}';
    }
}