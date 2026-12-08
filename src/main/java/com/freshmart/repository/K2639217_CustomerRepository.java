package com.freshmart.repository;

import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_User;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Repository for customer profile operations.
 * Uses PreparedStatement for all parameterized queries.
 * Does not commit or close caller-owned transaction connections.
 */
public class K2639217_CustomerRepository {

    /** SQL to update customer profile. */
    private static final String UPDATE_PROFILE = "UPDATE customers SET nic = ?, mobile = ?, default_delivery_address = ? WHERE user_id = ?";

    /** SQL to change password hash for a user. */
    private static final String UPDATE_PASSWORD_HASH = "UPDATE users SET password_hash = ? WHERE id = ?";

    /**
     * Update customer profile (NIC, mobile, delivery address).
     * Requires current password verification in the service layer before calling this method.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param customer Customer object with updated profile data
     * @throws SQLException if a database access error occurs
     */
    public void updateProfile(Connection connection, K2639217_Customer customer) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_PROFILE)) {
            stmt.setString(1, customer.getNic());
            stmt.setString(2, customer.getContactNumber());
            stmt.setString(3, customer.getDefaultDeliveryAddress());
            stmt.setLong(4, customer.getUserId());
            stmt.executeUpdate();
        }
    }

    /**
     * Update the password hash for a user account.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param userId User ID
     * @param newPasswordHash New BCrypt password hash
     * @throws SQLException if a database access error occurs
     */
    public void updatePasswordHash(Connection connection, long userId, String newPasswordHash) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_PASSWORD_HASH)) {
            stmt.setString(1, newPasswordHash);
            stmt.setLong(2, userId);
            stmt.executeUpdate();
        }
    }

    /**
     * Retrieve full customer profile including associated user account.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param userId User ID linking users and customers tables
     * @return K2639217_Customer object, or null if not found
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Customer getFullProfile(Connection connection, long userId) throws SQLException {
        K2639217_UserRepository userRepo = new K2639217_UserRepository();
        K2639217_User user = userRepo.findById(connection, userId);
        if (user == null) {
            return null;
        }
        com.freshmart.model.K2639217_Customer customer = findCustomerByUserId(connection, userId);
        if (customer != null) {
            customer.setUsername(user.getUsername());
            customer.setEmail(user.getEmail());
        }
        return customer;
    }

    /**
     * Retrieve customer profile by user ID.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param userId User ID linking users and customers tables
     * @return K2639217_Customer object, or null if not found
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Customer findCustomerByUserId(Connection connection, long userId) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("SELECT c.id, c.user_id, c.nic, c.mobile, c.default_delivery_address FROM customers c WHERE c.user_id = ?")) {
            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    com.freshmart.model.K2639217_Customer customer = new com.freshmart.model.K2639217_Customer();
                    customer.setUserId(rs.getLong("user_id"));
                    customer.setNic(rs.getString("nic"));
                    customer.setContactNumber(rs.getString("mobile"));
                    customer.setDefaultDeliveryAddress(rs.getString("default_delivery_address"));
                    return customer;
                }
            }
        }
        return null;
    }

    /**
     * Check if a NIC is already registered in the database.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param nic NIC to check
     * @return true if NIC already exists, false otherwise
     * @throws SQLException if a database access error occurs
     */
    public boolean isNicExists(Connection connection, String nic) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement("SELECT COUNT(*) FROM customers WHERE nic = ?")) {
            stmt.setString(1, nic);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }
}