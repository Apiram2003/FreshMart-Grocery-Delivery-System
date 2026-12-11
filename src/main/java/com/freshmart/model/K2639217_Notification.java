package com.freshmart.model;

import java.time.LocalDateTime;

/**
 * Domain model representing a persistent in-app customer notification
 * stored in {@code customer_notifications}.
 */
public class K2639217_Notification {

    private long id;
    private long customerId;
    private long orderId;
    private String orderCode;
    private K2639217_OrderStatus previousStatus;
    private K2639217_OrderStatus newStatus;
    private String transitionKey;
    private String message;
    private boolean read;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(long customerId) {
        this.customerId = customerId;
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public void setOrderCode(String orderCode) {
        this.orderCode = orderCode;
    }

    public K2639217_OrderStatus getPreviousStatus() {
        return previousStatus;
    }

    public void setPreviousStatus(K2639217_OrderStatus previousStatus) {
        this.previousStatus = previousStatus;
    }

    public K2639217_OrderStatus getNewStatus() {
        return newStatus;
    }

    public void setNewStatus(K2639217_OrderStatus newStatus) {
        this.newStatus = newStatus;
    }

    public String getTransitionKey() {
        return transitionKey;
    }

    public void setTransitionKey(String transitionKey) {
        this.transitionKey = transitionKey;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
