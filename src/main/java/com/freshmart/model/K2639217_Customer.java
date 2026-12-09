package com.freshmart.model;

import java.util.Objects;

/**
 * Customer user extending {@link K2639217_User}.
 * Maps to the {@code customers} table with a 1:1 relationship via {@code user_id}.
 * Enforces the CUSTOMER role at all times.
 */
public class K2639217_Customer extends K2639217_User {

    /** Unique customer profile identifier (maps to customers.id). */
    private long customerId;

    /** National Identity Card number (customers.nic). */
    private String nic;

    /** Customer's full name (customers.full_name, 2-100 characters). */
    private String fullName;

    /** Customer's contact phone number (customers.contact_number). */
    private String contactNumber;

    /** Customer's default delivery address (customers.default_delivery_address). */
    private String defaultDeliveryAddress;

    /** Default constructor. Sets role to CUSTOMER. */
    public K2639217_Customer() {
        super(0L, null, null, K2639217_Role.CUSTOMER, true);
    }

    /** Basic user and contact details constructor. */
    public K2639217_Customer(long userId, String email, String username, String contactNumber) {
        this(userId, 0L, email, username, null, null, contactNumber, null);
    }

    /** Full profile constructor with separate userId (users.id) and customerId (customers.id). */
    public K2639217_Customer(long userId, long customerId, String email, String username,
                             String nic, String fullName, String contactNumber, String defaultDeliveryAddress) {
        super(userId, email, username, K2639217_Role.CUSTOMER, true);
        this.customerId = customerId;
        this.nic = nic;
        this.fullName = fullName;
        this.contactNumber = contactNumber;
        this.defaultDeliveryAddress = defaultDeliveryAddress;
    }

    @Override
    public void setRole(K2639217_Role role) {
        if (role != K2639217_Role.CUSTOMER) {
            throw new IllegalArgumentException("Customer must have CUSTOMER role.");
        }
        super.setRole(role);
    }

    @Override
    public boolean isAdministrator() {
        return false;
    }

    public long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(long customerId) {
        this.customerId = customerId;
    }

    /** Returns the linked user identifier (users.id), kept in sync with {@link #getId()}. */
    public long getUserId() {
        return getId();
    }

    /** Sets the linked user identifier (users.id), kept in sync with {@link #setId(long)}. */
    public void setUserId(long userId) {
        setId(userId);
    }

    public String getNic() {
        return nic;
    }

    public void setNic(String nic) {
        this.nic = nic;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getDefaultDeliveryAddress() {
        return defaultDeliveryAddress;
    }

    public void setDefaultDeliveryAddress(String defaultDeliveryAddress) {
        this.defaultDeliveryAddress = defaultDeliveryAddress;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        if (!super.equals(o)) return false;
        K2639217_Customer customer = (K2639217_Customer) o;
        return customerId == customer.customerId
                && Objects.equals(nic, customer.nic)
                && Objects.equals(fullName, customer.fullName)
                && Objects.equals(contactNumber, customer.contactNumber)
                && Objects.equals(defaultDeliveryAddress, customer.defaultDeliveryAddress);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), customerId, nic, fullName, contactNumber, defaultDeliveryAddress);
    }

    /** Non-sensitive summary string (omits NIC, contact number, email, and delivery address). */
    @Override
    public String toString() {
        return "K2639217_Customer{userId=" + getId() + ", customerId=" + customerId
                + ", fullName='" + fullName + "', role=" + getRole() + "}";
    }
}
