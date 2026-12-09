package com.freshmart.model;

/**
 * Administrator user extending {@link K2639217_User}.
 * Maps to the {@code users} table with {@code role='ADMIN'}.
 */
public class K2639217_Administrator extends K2639217_User {

    /** Default constructor. Sets role to ADMIN. */
    public K2639217_Administrator() {
        super(0L, null, null, K2639217_Role.ADMIN, true);
    }

    /**
     * Parameterized constructor.
     *
     * @param id       Unique user identifier (users.id)
     * @param email    Email address
     * @param username Login username
     */
    public K2639217_Administrator(long id, String email, String username) {
        super(id, email, username, K2639217_Role.ADMIN, true);
    }

    @Override
    public void setRole(K2639217_Role role) {
        if (role != K2639217_Role.ADMIN) {
            throw new IllegalArgumentException("Administrator must have ADMIN role.");
        }
        super.setRole(role);
    }

    @Override
    public boolean isAdministrator() {
        return getRole() == K2639217_Role.ADMIN;
    }
}
