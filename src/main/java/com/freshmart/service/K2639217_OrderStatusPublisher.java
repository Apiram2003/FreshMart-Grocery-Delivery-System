package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatusEvent;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Concrete Subject managing registered {@link K2639217_OrderStatusObserver} instances
 * and dispatching {@link K2639217_OrderStatusEvent} notifications within the active transaction.
 */
public class K2639217_OrderStatusPublisher implements K2639217_OrderStatusSubject {

    private final List<K2639217_OrderStatusObserver> observers = new CopyOnWriteArrayList<>();

    @Override
    public void registerObserver(K2639217_OrderStatusObserver observer) {
        Objects.requireNonNull(observer, "Observer must not be null.");
        if (!observers.contains(observer)) {
            observers.add(observer);
        }
    }

    @Override
    public void removeObserver(K2639217_OrderStatusObserver observer) {
        if (observer != null) {
            observers.remove(observer);
        }
    }

    @Override
    public void notifyObservers(Connection connection, K2639217_OrderStatusEvent event) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(event, "Order status event must not be null.");
        for (K2639217_OrderStatusObserver observer : observers) {
            observer.onOrderStatusChanged(connection, event);
        }
    }

    public int getObserverCount() {
        return observers.size();
    }
}
