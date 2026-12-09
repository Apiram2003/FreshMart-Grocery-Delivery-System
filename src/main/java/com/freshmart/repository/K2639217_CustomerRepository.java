package com.freshmart.repository;

import com.freshmart.model.K2639217_Customer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Objects;

/**
 * Repository for {@code customers} table persistence.
 * Uses actual schema columns (id, user_id, nic, full_name, contact_number, default_delivery_address).
 * Preserves caller-owned transaction connections.
 */
public class K2639217_CustomerRepository {

    private static final String INSERT_CUSTOMER =
            "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
            + "VALUES (?, ?, ?, ?, ?)";

    private static final String UPDATE_PROFILE =
            "UPDATE customers SET nic = ?, full_name = ?, contact_number = ?, default_delivery_address = ? "
            + "WHERE user_id = ?";

    private static final String UPDATE_PASSWORD_HASH =
            "UPDATE users SET password_hash = ? WHERE id = ?";

    private static final String FIND_FULL_PROFILE_BY_USER_ID =
            "SELECT c.id AS customer_id, c.user_id, c.nic, c.full_name, c.contact_number, "
            + "c.default_delivery_address, c.create_ts, c.update_ts, u.email, u.username "
            + "FROM customers c INNER JOIN users u ON c.user_id = u.id WHERE c.user_id = ?";

    private static final String FIND_FULL_PROFILE_BY_CUSTOMER_ID =
            "SELECT c.id AS customer_id, c.user_id, c.nic, c.full_name, c.contact_number, "
            + "c.default_delivery_address, c.create_ts, c.update_ts, u.email, u.username "
            + "FROM customers c INNER JOIN users u ON c.user_id = u.id WHERE c.id = ?";

    private static final String CHECK_NIC_EXISTS_EXCLUDING =
            "SELECT COUNT(*) FROM customers WHERE UPPER(nic) = UPPER(?) AND id <> ?";

    private static void requireConnection(Connection connection) {
        Objects.requireNonNull(connection, "Database connection must not be null.");
    }

    /** Inserts a customer profile row and sets the generated {@code customerId}. */
    public long insertCustomer(Connection connection, K2639217_Customer customer) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(customer, "Customer must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_CUSTOMER, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, customer.getUserId());
            stmt.setString(2, customer.getNic());
            stmt.setString(3, customer.getFullName());
            stmt.setString(4, customer.getContactNumber());
            stmt.setString(5, customer.getDefaultDeliveryAddress());
            stmt.executeUpdate();

            try (ResultSet rs = stmt.getGeneratedKeys()) {
                if (rs.next()) {
                    long customerId = rs.getLong(1);
                    customer.setCustomerId(customerId);
                    return customerId;
                }
            }
        }
        throw new SQLException("Failed to retrieve generated customer ID.");
    }

    /** Updates customer profile fields (NIC, full name, contact number, default delivery address). */
    public void updateProfile(Connection connection, K2639217_Customer customer) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(customer, "Customer must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_PROFILE)) {
            stmt.setString(1, customer.getNic());
            stmt.setString(2, customer.getFullName());
            stmt.setString(3, customer.getContactNumber());
            stmt.setString(4, customer.getDefaultDeliveryAddress());
            stmt.setLong(5, customer.getUserId());
            stmt.executeUpdate();
        }
    }

    /** Updates the BCrypt password hash for a user account. */
    public void updatePasswordHash(Connection connection, long userId, String newPasswordHash) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_PASSWORD_HASH)) {
            stmt.setString(1, newPasswordHash);
            stmt.setLong(2, userId);
            stmt.executeUpdate();
        }
    }

    /** Retrieves full customer profile (including associated {@code users.email}) by {@code user_id}. */
    public K2639217_Customer getFullProfile(Connection connection, long userId) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(FIND_FULL_PROFILE_BY_USER_ID)) {
            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapCustomer(rs);
                }
            }
        }
        return null;
    }

    /** Retrieves full customer profile by {@code customers.id}. */
    public K2639217_Customer findByCustomerId(Connection connection, long customerId) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(FIND_FULL_PROFILE_BY_CUSTOMER_ID)) {
            stmt.setLong(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapCustomer(rs);
                }
            }
        }
        return null;
    }

    /** Checks if NIC already exists in {@code customers}. */
    public boolean isNicExists(Connection connection, String nic) throws SQLException {
        return isNicExistsExcludingCustomer(connection, nic, -1L);
    }

    /** Checks if NIC already exists for another customer (excluding {@code excludeCustomerId}). */
    public boolean isNicExistsExcludingCustomer(Connection connection, String nic, long excludeCustomerId) throws SQLException {
        requireConnection(connection);
        if (nic == null || nic.isBlank()) {
            return false;
        }
        try (PreparedStatement stmt = connection.prepareStatement(CHECK_NIC_EXISTS_EXCLUDING)) {
            stmt.setString(1, nic.trim());
            stmt.setLong(2, excludeCustomerId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    private K2639217_Customer mapCustomer(ResultSet rs) throws SQLException {
        K2639217_Customer customer = new K2639217_Customer();
        customer.setCustomerId(rs.getLong("customer_id"));
        customer.setUserId(rs.getLong("user_id"));
        customer.setNic(rs.getString("nic"));
        customer.setFullName(rs.getString("full_name"));
        customer.setContactNumber(rs.getString("contact_number"));
        customer.setDefaultDeliveryAddress(rs.getString("default_delivery_address"));
        customer.setEmail(rs.getString("email"));
        customer.setUsername(rs.getString("username"));
        Timestamp createTs = rs.getTimestamp("create_ts");
        if (createTs != null) customer.setCreateTs(createTs.toLocalDateTime());
        Timestamp updateTs = rs.getTimestamp("update_ts");
        if (updateTs != null) customer.setUpdateTs(updateTs.toLocalDateTime());
        return customer;
    }
}
