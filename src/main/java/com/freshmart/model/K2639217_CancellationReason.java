package com.freshmart.model;

/**
 * Canonical order cancellation reason codes aligned with order_cancellations.reason_code ENUM.
 * STOCK_ISSUE and DELIVERY_ISSUE are administrator-specific reasons.
 */
public enum K2639217_CancellationReason {
    CHANGED_MIND("Changed mind", false),
    WRONG_PRODUCTS("Wrong products selected", false),
    WRONG_ADDRESS("Wrong delivery address", false),
    WRONG_SCHEDULE("Wrong delivery date or time slot", false),
    DUPLICATE_ORDER("Duplicate order", false),
    UNAVAILABLE("Product unavailable", false),
    FINANCIAL_REASON("Financial reason", false),
    STOCK_ISSUE("Stock issue (Administrator)", true),
    DELIVERY_ISSUE("Delivery issue (Administrator)", true),
    OTHER("Other (notes required)", false);

    private final String displayName;
    private final boolean adminOnly;

    K2639217_CancellationReason(String displayName, boolean adminOnly) {
        this.displayName = displayName;
        this.adminOnly = adminOnly;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isAdminOnly() {
        return adminOnly;
    }

    public static K2639217_CancellationReason fromDbValue(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Cancellation reason must not be blank.");
        }
        return K2639217_CancellationReason.valueOf(value.trim().toUpperCase());
    }

    @Override
    public String toString() {
        return displayName;
    }
}
