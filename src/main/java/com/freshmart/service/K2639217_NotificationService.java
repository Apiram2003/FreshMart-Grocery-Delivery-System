package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Notification;
import com.freshmart.repository.K2639217_NotificationRepository;
import com.freshmart.session.K2639217_SessionManager;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Service layer for customer-only in-app order notification retrieval
 * and read-state management. Enforces customer authentication and ownership.
 */
public class K2639217_NotificationService {

    private final K2639217_NotificationRepository notificationRepository;
    private final K2639217_SessionManager sessionManager;
    private final ConnectionSupplier connectionSupplier;

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection open() throws SQLException;
    }

    public K2639217_NotificationService() {
        this(new K2639217_NotificationRepository(),
                K2639217_SessionManager.getInstance(),
                () -> {
                    K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
                    config.load();
                    return new K2639217_DatabaseConnection(config).getConnection();
                });
    }

    public K2639217_NotificationService(K2639217_NotificationRepository notificationRepository,
                                        K2639217_SessionManager sessionManager,
                                        ConnectionSupplier connectionSupplier) {
        this.notificationRepository = Objects.requireNonNull(
                notificationRepository, "Notification repository must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "Session manager must not be null.");
        this.connectionSupplier = Objects.requireNonNull(connectionSupplier, "Connection supplier must not be null.");
    }

    public List<K2639217_Notification> getCustomerNotifications() throws SQLException {
        sessionManager.requireCustomer();
        try (Connection connection = connectionSupplier.open()) {
            return getCustomerNotifications(connection);
        }
    }

    public List<K2639217_Notification> getCustomerNotifications(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        long customerId = sessionManager.getCustomerId();
        return notificationRepository.findByCustomerId(connection, customerId);
    }

    public int getUnreadCount() throws SQLException {
        sessionManager.requireCustomer();
        try (Connection connection = connectionSupplier.open()) {
            return getUnreadCount(connection);
        }
    }

    public int getUnreadCount(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        long customerId = sessionManager.getCustomerId();
        return notificationRepository.countUnreadByCustomerId(connection, customerId);
    }

    public boolean markNotificationRead(long notificationId) throws SQLException {
        sessionManager.requireCustomer();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                boolean updated = markNotificationRead(connection, notificationId);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public boolean markNotificationRead(Connection connection, long notificationId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        if (notificationId <= 0) {
            throw new IllegalArgumentException("Notification ID must be positive.");
        }
        long customerId = sessionManager.getCustomerId();
        if (!notificationRepository.existsForCustomer(connection, notificationId, customerId)) {
            throw new IllegalArgumentException("Notification not found.");
        }
        return notificationRepository.markAsRead(connection, notificationId, customerId);
    }

    public int markAllRead() throws SQLException {
        sessionManager.requireCustomer();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                int count = markAllRead(connection);
                connection.commit();
                return count;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public int markAllRead(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        long customerId = sessionManager.getCustomerId();
        return notificationRepository.markAllAsRead(connection, customerId);
    }
}
