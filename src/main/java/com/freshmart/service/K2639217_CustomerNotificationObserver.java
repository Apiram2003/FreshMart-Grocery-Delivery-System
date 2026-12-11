package com.freshmart.service;

import com.freshmart.model.K2639217_Notification;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_OrderStatusEvent;
import com.freshmart.repository.K2639217_NotificationRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Concrete Observer that translates {@link K2639217_OrderStatusEvent} transitions
 * into persistent customer-facing notifications within the active transaction.
 */
public class K2639217_CustomerNotificationObserver implements K2639217_OrderStatusObserver {

    private final K2639217_NotificationRepository notificationRepository;

    public K2639217_CustomerNotificationObserver() {
        this(new K2639217_NotificationRepository());
    }

    public K2639217_CustomerNotificationObserver(K2639217_NotificationRepository notificationRepository) {
        this.notificationRepository = Objects.requireNonNull(
                notificationRepository, "Notification repository must not be null.");
    }

    @Override
    public void onOrderStatusChanged(Connection connection, K2639217_OrderStatusEvent event) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(event, "Order status event must not be null.");

        K2639217_Notification notification = new K2639217_Notification();
        notification.setCustomerId(event.getCustomerId());
        notification.setOrderId(event.getOrderId());
        notification.setOrderCode(event.getOrderCode());
        notification.setPreviousStatus(event.getPreviousStatus());
        notification.setNewStatus(event.getNewStatus());
        notification.setTransitionKey(event.getTransitionKey());
        notification.setMessage(formatCustomerMessage(event.getOrderCode(), event.getNewStatus()));
        notification.setRead(false);
        notification.setCreatedAt(event.getOccurredAt());

        notificationRepository.insertIfAbsent(connection, notification);
    }

    public static String formatCustomerMessage(String orderCode, K2639217_OrderStatus status) {
        Objects.requireNonNull(status, "Order status must not be null.");
        String ref = orderCode == null ? "" : orderCode.trim();
        return switch (status) {
            case CONFIRMED -> "Order " + ref + " has been confirmed and is scheduled for preparation.";
            case PROCESSING -> "Order " + ref + " is now being processed.";
            case PACKED -> "Order " + ref + " has been packed and is ready for dispatch.";
            case OUT_FOR_DELIVERY -> "Order " + ref + " is out for delivery.";
            case DELIVERED -> "Order " + ref + " has been delivered. Thank you for shopping with FreshMart!";
            case CANCELLED -> "Order " + ref + " has been cancelled.";
        };
    }
}
