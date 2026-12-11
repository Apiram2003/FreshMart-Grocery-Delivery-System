package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatusEvent;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Subject interface for registering, removing, and notifying
 * {@link K2639217_OrderStatusObserver} instances.
 */
public interface K2639217_OrderStatusSubject {

    void registerObserver(K2639217_OrderStatusObserver observer);

    void removeObserver(K2639217_OrderStatusObserver observer);

    void notifyObservers(Connection connection, K2639217_OrderStatusEvent event) throws SQLException;
}
