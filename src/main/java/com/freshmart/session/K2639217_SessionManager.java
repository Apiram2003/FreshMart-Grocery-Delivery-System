package com.freshmart.session;

import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Role;

/**
 * Consistent in-memory session manager for FreshMart authentication and RBAC.
 * Supports ADMIN, CUSTOMER, and in-memory GUEST states.
 */
public class K2639217_SessionManager {

    private static final K2639217_SessionManager INSTANCE = new K2639217_SessionManager();

    private K2639217_Role role;
    private long userId;
    private long customerId;
    private String nic;
    private String actorIdentifier;
    private K2639217_Administrator currentAdministrator;
    private K2639217_Customer currentCustomer;
    private boolean guestSession;

    public K2639217_SessionManager() {
        startGuestSession();
    }

    public static K2639217_SessionManager getInstance() {
        return INSTANCE;
    }

    public synchronized void loginAsAdministrator(K2639217_Administrator admin) {
        if (admin == null || !admin.isAdministrator()) {
            throw new IllegalArgumentException("Valid administrator required.");
        }
        this.role = K2639217_Role.ADMIN;
        this.userId = admin.getId();
        this.customerId = 0L;
        this.nic = null;
        this.actorIdentifier = admin.getUsername() != null && !admin.getUsername().isBlank()
                ? admin.getUsername()
                : "ADMIN#" + admin.getId();
        this.currentAdministrator = admin;
        this.currentCustomer = null;
        this.guestSession = false;
    }

    public synchronized void loginAsAdministrator(long userId) {
        if (userId <= 0) {
            throw new IllegalArgumentException("Valid administrator user ID required.");
        }
        this.role = K2639217_Role.ADMIN;
        this.userId = userId;
        this.customerId = 0L;
        this.nic = null;
        this.actorIdentifier = "ADMIN#" + userId;
        this.currentAdministrator = new K2639217_Administrator(userId, null, this.actorIdentifier);
        this.currentCustomer = null;
        this.guestSession = false;
    }

    public synchronized void loginAsCustomer(K2639217_Customer customer) {
        if (customer == null || customer.getRole() != K2639217_Role.CUSTOMER) {
            throw new IllegalArgumentException("Valid customer required.");
        }
        this.role = K2639217_Role.CUSTOMER;
        this.userId = customer.getUserId();
        this.customerId = customer.getCustomerId();
        this.nic = customer.getNic();
        this.actorIdentifier = customer.getEmail() != null ? customer.getEmail() : "CUSTOMER#" + customer.getCustomerId();
        this.currentCustomer = customer;
        this.currentAdministrator = null;
        this.guestSession = false;
    }

    public synchronized void loginAsCustomer(long customerId) {
        if (customerId <= 0) {
            throw new IllegalArgumentException("Valid customer ID required.");
        }
        this.role = K2639217_Role.CUSTOMER;
        this.userId = customerId;
        this.customerId = customerId;
        this.nic = null;
        this.actorIdentifier = "CUSTOMER#" + customerId;
        this.currentCustomer = null;
        this.currentAdministrator = null;
        this.guestSession = false;
    }

    public synchronized void refreshCustomer(K2639217_Customer updated) {
        if (!isCustomer() || updated == null || updated.getCustomerId() != this.customerId) {
            throw new SecurityException("Cannot refresh profile for another customer.");
        }
        this.currentCustomer = updated;
        this.nic = updated.getNic();
        this.actorIdentifier = updated.getEmail() != null ? updated.getEmail() : this.actorIdentifier;
    }

    public synchronized void startGuestSession() {
        this.role = K2639217_Role.GUEST;
        this.userId = 0L;
        this.customerId = 0L;
        this.nic = null;
        this.actorIdentifier = null;
        this.currentAdministrator = null;
        this.currentCustomer = null;
        this.guestSession = true;
    }

    public synchronized void logout() {
        startGuestSession();
    }

    public synchronized void requireAdministrator() {
        if (!isAdministrator() || userId <= 0) {
            throw new SecurityException("Administrator authorization is required.");
        }
    }

    public synchronized void requireCustomer() {
        if (!isCustomer() || userId <= 0) {
            throw new SecurityException("Authenticated customer authorization is required.");
        }
    }

    public synchronized void requireCustomerOwnership(long targetCustomerId) {
        requireCustomer();
        if (this.customerId != targetCustomerId) {
            throw new SecurityException("Access denied: customer does not own this record.");
        }
    }

    public synchronized K2639217_Role getRole() {
        return role;
    }

    public synchronized boolean isAdministrator() {
        return role == K2639217_Role.ADMIN;
    }

    public synchronized boolean isCustomer() {
        return role == K2639217_Role.CUSTOMER;
    }

    public synchronized boolean isGuest() {
        return role == K2639217_Role.GUEST;
    }

    public synchronized long getUserId() {
        return userId;
    }

    public synchronized long getCustomerId() {
        return customerId;
    }

    public synchronized String getNic() {
        return nic;
    }

    public synchronized String getActorIdentifier() {
        return actorIdentifier;
    }

    public synchronized K2639217_Administrator getCurrentAdministrator() {
        return currentAdministrator;
    }

    public synchronized K2639217_Customer getCurrentCustomer() {
        return currentCustomer;
    }

    public synchronized boolean isGuestSession() {
        return guestSession;
    }

    public synchronized String getSessionDescription() {
        if (isAdministrator()) {
            return "Administrator logged in (ID: " + userId + ")";
        } else if (isCustomer()) {
            return "Customer logged in (ID: " + customerId + ")";
        } else {
            return "Guest session active";
        }
    }
}
