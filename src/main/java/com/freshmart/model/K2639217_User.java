package com.freshmart.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Abstract base class for persistent user entities in FreshMart.
 * Maps to the {@code users} table (id, username, email, password_hash, role, create_ts, update_ts).
 */
public abstract class K2639217_User {

    /** Unique identifier (users.id). */
    long id;

    /** Email address (users.email). */
    String email;

    /** Login username (users.username). */
    String username;

    /** User role (users.role). */
    K2639217_Role role;

    /** Transient active flag (users table has no active column; persistent users are active). */
    boolean active = true;

    /** Password hash (BCrypt) - used during registration/authentication only. */
    String passwordHash;

    /** Creation timestamp (users.create_ts). */
    LocalDateTime createTs;

    /** Last update timestamp (users.update_ts). */
    LocalDateTime updateTs;

    protected K2639217_User() {
        this.active = true;
    }

    protected K2639217_User(long id, String email, String username, K2639217_Role role, boolean active) {
        if (role == null) {
            throw new IllegalArgumentException("User role must not be null.");
        }
        this.id = id;
        this.email = email;
        this.username = username;
        this.role = role;
        this.active = active;
    }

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
        if (role == null) {
            throw new IllegalArgumentException("User role must not be null.");
        }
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

    public LocalDateTime getCreateTs() {
        return createTs;
    }

    public void setCreateTs(LocalDateTime createTs) {
        this.createTs = createTs;
    }

    public LocalDateTime getUpdateTs() {
        return updateTs;
    }

    public void setUpdateTs(LocalDateTime updateTs) {
        this.updateTs = updateTs;
    }

    public abstract boolean isAdministrator();

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        K2639217_User user = (K2639217_User) o;
        return id == user.id
                && active == user.active
                && Objects.equals(email, user.email)
                && Objects.equals(username, user.username)
                && role == user.role;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, email, username, role, active);
    }

    /** Non-sensitive summary string (omits passwordHash, email, and username). */
    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", role=" + role + "}";
    }
}
