package com.freshmart.model;

/**
 * Payment statuses aligned with orders.payment_status ENUM in freshmart_db.
 */
public enum K2639217_PaymentStatus {
    UNPAID("Unpaid"),
    PAID("Paid"),
    CANCELLED("Cancelled");

    private final String displayName;

    K2639217_PaymentStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static K2639217_PaymentStatus fromDbValue(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Payment status must not be blank.");
        }
        return K2639217_PaymentStatus.valueOf(value.trim().toUpperCase());
    }

    @Override
    public String toString() {
        return displayName;
    }
}
