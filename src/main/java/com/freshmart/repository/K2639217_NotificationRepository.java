package com.freshmart.repository;

import com.freshmart.model.K2639217_Notification;
import com.freshmart.model.K2639217_OrderStatus;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC repository for persistent customer order notifications ({@code customer_notifications}).
 * Never commits, rolls back, or closes caller-owned connections.
 */
public class K2639217_NotificationRepository {

    public boolean insertIfAbsent(Connection connection, K2639217_Notification notification) throws SQLException {
        String checkSql = "SELECT id FROM customer_notifications WHERE order_id = ? AND transition_key = ?";
        try (PreparedStatement checkPs = connection.prepareStatement(checkSql)) {
            checkPs.setLong(1, notification.getOrderId());
            checkPs.setString(2, notification.getTransitionKey());
            try (ResultSet rs = checkPs.executeQuery()) {
                if (rs.next()) {
                    notification.setId(rs.getLong("id"));
                    return false;
                }
            }
        }

        String insertSql = "INSERT INTO customer_notifications "
                + "(customer_id, order_id, order_code, previous_status, new_status, transition_key, message, is_read, read_ts) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, notification.getCustomerId());
            ps.setLong(2, notification.getOrderId());
            ps.setString(3, notification.getOrderCode());
            if (notification.getPreviousStatus() == null) {
                ps.setNull(4, Types.VARCHAR);
            } else {
                ps.setString(4, notification.getPreviousStatus().name());
            }
            ps.setString(5, notification.getNewStatus().name());
            ps.setString(6, notification.getTransitionKey());
            ps.setString(7, notification.getMessage());
            ps.setBoolean(8, notification.isRead());
            if (notification.getReadAt() == null) {
                ps.setNull(9, Types.TIMESTAMP);
            } else {
                ps.setTimestamp(9, Timestamp.valueOf(notification.getReadAt()));
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    notification.setId(keys.getLong(1));
                }
            }
            return true;
        } catch (SQLIntegrityConstraintViolationException dupEx) {
            if (dupEx.getErrorCode() == 1062) {
                return false;
            }
            throw dupEx;
        }
    }

    public List<K2639217_Notification> findByCustomerId(Connection connection, long customerId) throws SQLException {
        String sql = "SELECT id, customer_id, order_id, order_code, previous_status, new_status, "
                + "transition_key, message, is_read, read_ts, create_ts "
                + "FROM customer_notifications "
                + "WHERE customer_id = ? "
                + "ORDER BY is_read ASC, create_ts DESC, id DESC";
        List<K2639217_Notification> results = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    results.add(mapRow(rs));
                }
            }
        }
        return results;
    }

    public int countUnreadByCustomerId(Connection connection, long customerId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM customer_notifications WHERE customer_id = ? AND is_read = 0";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public boolean existsForCustomer(Connection connection, long notificationId, long customerId) throws SQLException {
        String sql = "SELECT 1 FROM customer_notifications WHERE id = ? AND customer_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, notificationId);
            ps.setLong(2, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean markAsRead(Connection connection, long notificationId, long customerId) throws SQLException {
        String sql = "UPDATE customer_notifications "
                + "SET is_read = 1, read_ts = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND customer_id = ? AND is_read = 0";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, notificationId);
            ps.setLong(2, customerId);
            return ps.executeUpdate() > 0;
        }
    }

    public int markAllAsRead(Connection connection, long customerId) throws SQLException {
        String sql = "UPDATE customer_notifications "
                + "SET is_read = 1, read_ts = CURRENT_TIMESTAMP "
                + "WHERE customer_id = ? AND is_read = 0";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, customerId);
            return ps.executeUpdate();
        }
    }

    private K2639217_Notification mapRow(ResultSet rs) throws SQLException {
        K2639217_Notification n = new K2639217_Notification();
        n.setId(rs.getLong("id"));
        n.setCustomerId(rs.getLong("customer_id"));
        n.setOrderId(rs.getLong("order_id"));
        n.setOrderCode(rs.getString("order_code"));
        String prev = rs.getString("previous_status");
        if (prev != null) {
            n.setPreviousStatus(K2639217_OrderStatus.fromDbValue(prev));
        }
        n.setNewStatus(K2639217_OrderStatus.fromDbValue(rs.getString("new_status")));
        n.setTransitionKey(rs.getString("transition_key"));
        n.setMessage(rs.getString("message"));
        n.setRead(rs.getBoolean("is_read"));
        Timestamp readTs = rs.getTimestamp("read_ts");
        if (readTs != null) {
            n.setReadAt(readTs.toLocalDateTime());
        }
        Timestamp createTs = rs.getTimestamp("create_ts");
        if (createTs != null) {
            n.setCreatedAt(createTs.toLocalDateTime());
        }
        return n;
    }
}
