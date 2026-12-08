package com.freshmart.session;

import com.freshmart.model.K2639217_Role;

/**
 * Simple in-memory session manager for FreshMart authentication.
 * 
 * Supports three states:
 * - ADMINISTRATOR: Logged-in administrator account
 * - CUSTOMER: Logged-in customer account
 * - GUEST: In-memory session only, no database record
 * - LOGGED_OUT: No active session
 * 
 * Stores only necessary session information. Guest sessions do not create
 * database user records. Session data is cleared during logout.
 * 
 * Permissions are enforced in services and controllers, not through hidden UI buttons.
 */
public class K2639217_SessionManager {

    /** Current logged-in role. */
    private K2639217_Role role;

    /** Logged-in user identifier. */
    private long userId;

    /** Customer ID if applicable. */
    private long customerId;

    /** NIC if applicable. */
    private String nic;

    /** Whether the session is a guest session. */
    private boolean guestSession;

    /** Default constructor - starts in LOGGED_OUT state. */
    public K2639217_SessionManager() {
        this.role = K2639217_Role.GUEST;
        this.userId = 0;
        this.customerId = 0;
        this.nic = null;
        this.guestSession = true;
    }

    /**
     * Log in as an administrator.
     * 
     * @param userId Administrator user ID
     */
    public void loginAsAdministrator(long userId) {
        this.role = K2639217_Role.ADMIN;
        this.userId = userId;
        this.customerId = 0;
        this.nic = null;
        this.guestSession = false;
    }

    /**
     * Log in as a customer.
     * 
     * @param customerId Customer ID
     */
    public void loginAsCustomer(long customerId) {
        this.role = K2639217_Role.CUSTOMER;
        this.userId = customerId;
        this.customerId = customerId;
        this.nic = null;
        this.guestSession = false;
    }

    /**
     * Start a guest session.
     * No database user record is created.
     */
    public void startGuestSession() {
        this.role = K2639217_Role.GUEST;
        this.userId = 0;
        this.customerId = 0;
        this.nic = null;
        this.guestSession = true;
    }

    /**
     * Log out - clear all session data.
     */
    public void logout() {
        this.role = K2639217_Role.GUEST;
        this.userId = 0;
        this.customerId = 0;
        this.nic = null;
        this.guestSession = true;
    }

    /**
     * Check if current session is an administrator.
     * 
     * @return true if administrator, false otherwise
     */
    public boolean isAdministrator() {
        return role == K2639217_Role.ADMIN;
    }

    /**
     * Check if current session is a customer.
     * 
     * @return true if customer, false otherwise
     */
    public boolean isCustomer() {
        return role == K2639217_Role.CUSTOMER;
    }

    /**
     * Check if current session is a guest.
     * 
     * @return true if guest, false otherwise
     */
    public boolean isGuest() {
        return role == K2639217_Role.GUEST;
    }

    /**
     * Get the current user ID.
     * 
     * @return User ID, or 0 if not logged in
     */
    public long getUserId() {
        return userId;
    }

    /**
     * Get the customer ID.
     * 
     * @return Customer ID, or 0 if not applicable
     */
    public long getCustomerId() {
        return customerId;
    }

    /**
     * Get the NIC if applicable.
     * 
     * @return NIC string, or null if not applicable
     */
    public String getNic() {
        return nic;
    }

    /**
     * Check if this is a guest session.
     * 
     * @return true if guest session, false otherwise
     */
    public boolean isGuestSession() {
        return guestSession;
    }

    /**
     * Get a brief description of the current session state.
     * 
     * @return Session description string
     */
    public String getSessionDescription() {
        if (isAdministrator()) {
            return "Administrator logged in (ID: " + userId + ")";
        } else if (isCustomer()) {
            return "Customer logged in (ID: " + customerId + ")";
        } else {
            return "Guest session active";
        }
    }
}