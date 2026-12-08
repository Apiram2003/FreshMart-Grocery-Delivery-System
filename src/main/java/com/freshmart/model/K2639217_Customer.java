package com.freshmart.model;

import java.util.Objects;

/**
 * Customer user extending the base User class.
 * Maps to the {@code customers} table with 1:1 relationship via {@code user_id}.
 * Enforces the CUSTOMER role at all times.
 * Guest accounts are in-memory only and are not persisted as customer records.
 */
public class K2639217_Customer extends K2639217_User {

    /** Unique customer profile identifier (maps to customers.id). */
    private long customerId;

    /** Link to associated user account. */
    private long userId;

    /** National Identity Card number (unique, Sri Lankan old or new format). */
    private String nic;

    /** Customer's full name (2-100 characters). */
    private String fullName;

    /** Customer's contact phone number. */
    private String contactNumber;

    /** Customer's default delivery address. */
    private String defaultDeliveryAddress;

    /**
     * Default constructor. Sets role to CUSTOMER.
     */
    public K2639217_Customer() {
        super();
    }

    /**
     * Basic user and contact details constructor.
     * 
     * @param userId User ID linking to users table
     * @param email Customer email address
     * @param username Login username
     * @param contactNumber Customer's contact phone number
     */
    public K2639217_Customer(long userId, String email, String username, String contactNumber) {
        super(userId, email, username, K2639217_Role.CUSTOMER, true);
        this.contactNumber = contactNumber;
    }

    /**
     * Full profile constructor with all customer details.
     * 
     * @param userId User ID linking to users table
     * @param customerId Unique customer profile ID
     * @param email Customer email address
     * @param username Login username
     * @param nic National Identity Card number
     * @param fullName Customer's full name
     * @param contactNumber Customer's contact phone number
     * @param defaultDeliveryAddress Customer's default delivery address
     */
    public K2639217_Customer(long userId, long customerId, String email, String username, String nic, String fullName, String contactNumber, String defaultDeliveryAddress) {
        super(userId, email, username, K2639217_Role.CUSTOMER, true);
        this.customerId = customerId;
        this.nic = nic;
        this.fullName = fullName;
        this.contactNumber = contactNumber;
        this.defaultDeliveryAddress = defaultDeliveryAddress;
    }

    // Getters and Setters

    public long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(long customerId) {
        this.customerId = customerId;
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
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
        return customerId == customer.customerId && Objects.equals(nic, customer.nic) && Objects.equals(fullName, customer.fullName) && Objects.equals(contactNumber, customer.contactNumber) && Objects.equals(defaultDeliveryAddress, customer.defaultDeliveryAddress);
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), customerId, nic, fullName, contactNumber, defaultDeliveryAddress);
    }

    @Override
    public String toString() {
        return "K2639217_Customer{" +
                "customerId=" + customerId +
                ", nic='" + nic + '\'' +
                ", fullName='" + fullName + '\'' +
                ", contactNumber='" + contactNumber + '\'' +
                ", defaultDeliveryAddress='" + defaultDeliveryAddress + '\'' +
                "} " + super.toString();
    }
}