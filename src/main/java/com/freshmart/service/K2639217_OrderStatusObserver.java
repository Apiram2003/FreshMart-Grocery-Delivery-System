package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatusEvent;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Observer interface for reacting to order status changes within
 * the caller's active database transaction.
 */
public interface K2639217_OrderStatusObserver {

    /**
     * Handles an order status event using the active transaction connection.
     * Implementations must not commit, roll back, or close {@code connection}.
     */
    void onOrderStatusChanged(Connection connection, K2639217_OrderStatusEvent event) throws SQLException;
}
