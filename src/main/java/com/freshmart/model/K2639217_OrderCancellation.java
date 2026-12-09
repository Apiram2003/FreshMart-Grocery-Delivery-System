package com.freshmart.model;

import java.time.LocalDateTime;

/**
 * Immutable cancellation record mapped to the {@code order_cancellations} table.
 */
public class K2639217_OrderCancellation {

    private long id;
    private long orderId;
    private K2639217_CancellationReason reasonCode;
    private String notes;
    private String responsibleUser;
    private boolean stockRestored;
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

    public K2639217_CancellationReason getReasonCode() {
        return reasonCode;
    }

    public void setReasonCode(K2639217_CancellationReason reasonCode) {
        this.reasonCode = reasonCode;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getResponsibleUser() {
        return responsibleUser;
    }

    public void setResponsibleUser(String responsibleUser) {
        this.responsibleUser = responsibleUser;
    }

    public boolean isStockRestored() {
        return stockRestored;
    }

    public void setStockRestored(boolean stockRestored) {
        this.stockRestored = stockRestored;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
