package com.freshmart.repository;

import com.freshmart.model.K2639217_User;
import com.freshmart.model.K2639217_Role;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.sql.SQLException;

/**
 * Repository for user account operations.
 * All SQL queries use PreparedStatement with parameterized queries.
 * Does not commit or close caller-owned transaction connections.
 */
public class K2639217_UserRepository {

    /** SQL to find user by username. */
    private static final String FIND_BY_USERNAME = "SELECT id, username, email, password_hash, role FROM users WHERE username = ?";

    /** SQL to find user by ID. */
    private static final String FIND_BY_ID = "SELECT id, username, email, password_hash, role FROM users WHERE id = ?";

    /** SQL to check if email already exists. */
    private static final String CHECK_EMAIL_EXISTS = "SELECT COUNT(*) FROM users WHERE email = ?";

    /** SQL to check if NIC already exists. */
    private static final String CHECK_NIC_EXISTS = "SELECT COUNT(*) FROM customers WHERE nic = ?";

    /** SQL to update user email. */
    private static final String UPDATE_USER_EMAIL = "UPDATE users SET email = ? WHERE id = ?";

    /** SQL to insert a new user account. */
    private static final String INSERT_USER = "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, ?)";

    /** SQL to insert a new customer profile. */
    private static final String INSERT_CUSTOMER = "INSERT INTO customers (user_id, nic, mobile, default_delivery_address) VALUES (?, ?, ?, ?)";

    /** SQL to retrieve customer profile by user ID. */
    private static final String FIND_CUSTOMER_BY_USER_ID = "SELECT c.id, c.user_id, c.nic, c.mobile, c.default_delivery_address FROM customers c WHERE c.user_id = ?";

    /**
     * Find an administrator by username.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param username Administrator username
     * @return K2639217_User if found, null otherwise
     * @throws SQLException if a database access error occurs
     */
    public K2639217_User findByUsername(Connection connection, String username) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_USERNAME)) {
            stmt.setString(1, username);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    K2639217_User user = new K2639217_User();
                    user.setId(rs.getLong("id"));
                    user.setUsername(rs.getString("username"));
                    user.setEmail(rs.getString("email"));
                    // password_hash not stored in User object - used only for authentication
                    String roleStr = rs.getString("role");
                    user.setRole(K2639217_Role.valueOf(roleStr));
                    user.setActive(true); // loaded from DB; authenticity checked by auth service
                    return user;
                }
            }
        }
        return null;
    }

    /**
     * Find a user by ID.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param userId User ID
     * @return K2639217_User if found, null otherwise
     * @throws SQLException if a database access error occurs
     */
    public K2639217_User findById(Connection connection, long userId) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID)) {
            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    K2639217_User user = new K2639217_User();
                    user.setId(rs.getLong("id"));
                    user.setUsername(rs.getString("username"));
                    user.setEmail(rs.getString("email"));
                    String roleStr = rs.getString("role");
                    user.setRole(K2639217_Role.valueOf(roleStr));
                    user.setActive(true);
                    return user;
                }
            }
        }
        return null;
    }

    /**
     * Check if an email address is already registered.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param email Email to check
     * @return true if email already exists, false otherwise
     * @throws SQLException if a database access error occurs
     */
    public boolean isEmailExists(Connection connection, String email) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(CHECK_EMAIL_EXISTS)) {
            stmt.setString(1, email);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    /**
     * Check if a NIC is already registered.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param nic NIC to check
     * @return true if NIC already exists, false otherwise
     * @throws SQLException if a database access error occurs
     */
    public boolean isNicExists(Connection connection, String nic) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(CHECK_NIC_EXISTS)) {
            stmt.setString(1, nic);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        }
        return false;
    }

    /**
     * Update user email in the users table.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param userId User ID
     * @param newEmail New email address
     * @throws SQLException if a database access error occurs
     */
    public void updateEmail(Connection connection, long userId, String newEmail) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_USER_EMAIL)) {
            stmt.setString(1, newEmail);
            stmt.setLong(2, userId);
            stmt.executeUpdate();
        }
    }

    /**
     * Create a new user account and customer profile in one transaction.
     * If either insert fails, the transaction should be rolled back by the caller.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param user User object with registration data (password is plain text, will be hashed by service)
     * @param customer Customer profile data
     * @throws SQLException if a database access error occurs
     */
    public void createUserAndCustomer(Connection connection, com.freshmart.model.K2639217_Customer customer) throws SQLException {
        // First, insert the user account
        try (PreparedStatement userStmt = connection.prepareStatement(INSERT_USER, Statement.RETURN_GENERATED_KEYS)) {
            userStmt.setString(1, customer.getUsername());
            userStmt.setString(2, customer.getEmail());
            // Password is hashed by the AuthService before calling this method
            userStmt.setString(3, customer.getPasswordHash());
            userStmt.setString(4, customer.getRole().getDbValue());
            userStmt.executeUpdate();

            // Get the generated user ID
            try (ResultSet rs = userStmt.getGeneratedKeys()) {
                if (rs.next()) {
                    customer.setUserId(rs.getLong(1));
                }
            }
        }

        // Then, insert the customer profile
        try (PreparedStatement customerStmt = connection.prepareStatement(INSERT_CUSTOMER)) {
            customerStmt.setLong(1, customer.getUserId());
            customerStmt.setString(2, customer.getNic());
            customerStmt.setString(3, customer.getContactNumber());
            customerStmt.setString(4, customer.getDefaultDeliveryAddress());
            customerStmt.executeUpdate();
        }
    }

    /**
     * Retrieve customer profile by user ID.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param userId User ID linking to users table
     * @return K2639217_Customer object, or null if not found
     * @throws SQLException if a database access error occurs
     */
    public com.freshmart.model.K2639217_Customer findCustomerByUserId(Connection connection, long userId) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(FIND_CUSTOMER_BY_USER_ID)) {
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
}