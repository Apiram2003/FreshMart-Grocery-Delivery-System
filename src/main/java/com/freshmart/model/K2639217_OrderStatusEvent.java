package com.freshmart.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Immutable business event representing an order status creation or transition.
 * Does not hold JDBC resources or internal administrative notes.
 */
public final class K2639217_OrderStatusEvent {

    private final long orderId;
    private final String orderCode;
    private final long customerId;
    private final K2639217_OrderStatus previousStatus;
    private final K2639217_OrderStatus newStatus;
    private final String transitionKey;
    private final String changedBy;
    private final LocalDateTime occurredAt;

    public K2639217_OrderStatusEvent(long orderId,
                                     String orderCode,
                                     long customerId,
                                     K2639217_OrderStatus previousStatus,
                                     K2639217_OrderStatus newStatus,
                                     String changedBy,
                                     LocalDateTime occurredAt) {
        if (orderId <= 0) {
            throw new IllegalArgumentException("Order ID must be positive.");
        }
        if (orderCode == null || orderCode.isBlank()) {
            throw new IllegalArgumentException("Order code is required.");
        }
        if (customerId <= 0) {
            throw new IllegalArgumentException("Customer ID must be positive.");
        }
        this.orderId = orderId;
        this.orderCode = orderCode.trim();
        this.customerId = customerId;
        this.previousStatus = previousStatus;
        this.newStatus = Objects.requireNonNull(newStatus, "New order status is required.");
        this.transitionKey = buildTransitionKey(previousStatus, newStatus);
        this.changedBy = changedBy;
        this.occurredAt = Objects.requireNonNull(occurredAt, "Event timestamp is required.");
    }

    public static String buildTransitionKey(K2639217_OrderStatus previousStatus,
                                            K2639217_OrderStatus newStatus) {
        Objects.requireNonNull(newStatus, "New order status is required.");
        return (previousStatus == null ? "INIT" : previousStatus.name()) + "_TO_" + newStatus.name();
    }

    public long getOrderId() {
        return orderId;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public long getCustomerId() {
        return customerId;
    }

    public K2639217_OrderStatus getPreviousStatus() {
        return previousStatus;
    }

    public K2639217_OrderStatus getNewStatus() {
        return newStatus;
    }

    public String getTransitionKey() {
        return transitionKey;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
}
