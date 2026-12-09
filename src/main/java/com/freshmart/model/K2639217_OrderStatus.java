package com.freshmart.model;

/**
 * Order lifecycle statuses aligned with orders.status ENUM in freshmart_db.
 */
public enum K2639217_OrderStatus {
    CONFIRMED("Confirmed"),
    PROCESSING("Processing"),
    PACKED("Packed"),
    OUT_FOR_DELIVERY("Out for Delivery"),
    DELIVERED("Delivered"),
    CANCELLED("Cancelled");

    private final String displayName;

    K2639217_OrderStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static K2639217_OrderStatus fromDbValue(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Order status must not be blank.");
        }
        return K2639217_OrderStatus.valueOf(value.trim().toUpperCase());
    }

    @Override
    public String toString() {
        return displayName;
    }
}
