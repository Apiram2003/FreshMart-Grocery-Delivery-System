package com.freshmart.model;

import java.time.LocalDateTime;

/**
 * Append-only order status transition record mapped to {@code order_status_history}.
 */
public class K2639217_OrderStatusHistory {

    private long id;
    private long orderId;
    private K2639217_OrderStatus fromStatus;
    private K2639217_OrderStatus toStatus;
    private String changedBy;
    private String notes;
    private LocalDateTime createdAt;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    public K2639217_OrderStatus getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(K2639217_OrderStatus fromStatus) {
        this.fromStatus = fromStatus;
    }

    public K2639217_OrderStatus getToStatus() {
        return toStatus;
    }

    public void setToStatus(K2639217_OrderStatus toStatus) {
        this.toStatus = toStatus;
    }

    public String getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(String changedBy) {
        this.changedBy = changedBy;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
