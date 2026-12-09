package com.freshmart.repository;

import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Role;
import com.freshmart.model.K2639217_User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.Objects;

/**
 * Repository for {@code users} table persistence.
 * Maps ADMIN rows to {@link K2639217_Administrator} and CUSTOMER rows to {@link K2639217_Customer}.
 * Uses caller-owned connections and never commits or closes them.
 */
public class K2639217_UserRepository {

    private static final String SELECT_USER_COLUMNS =
            "SELECT id, username, email, password_hash, role, create_ts, update_ts FROM users";

    private static final String FIND_BY_USERNAME =
            SELECT_USER_COLUMNS + " WHERE username = ?";

    private static final String FIND_BY_EMAIL =
            SELECT_USER_COLUMNS + " WHERE LOWER(email) = LOWER(?)";

    private static final String FIND_BY_ID =
            SELECT_USER_COLUMNS + " WHERE id = ?";

    private static final String CHECK_USERNAME_EXISTS =
            "SELECT COUNT(*) FROM users WHERE username = ?";

    private static final String CHECK_EMAIL_EXISTS =
            "SELECT COUNT(*) FROM users WHERE LOWER(email) = LOWER(?)";

    private static final String CHECK_NIC_EXISTS =
            "SELECT COUNT(*) FROM customers WHERE UPPER(nic) = UPPER(?)";

    private static final String CHECK_ADMIN_EXISTS =
            "SELECT 1 FROM users WHERE role = 'ADMIN' LIMIT 1";

    private static final String ACQUIRE_ADMIN_LOCK =
            "SELECT GET_LOCK(?, ?)";

    private static final String RELEASE_ADMIN_LOCK =
            "SELECT RELEASE_LOCK(?)";

    private static final String UPDATE_USER_EMAIL =
            "UPDATE users SET email = ? WHERE id = ?";

    private static final String UPDATE_PASSWORD_HASH =
            "UPDATE users SET password_hash = ? WHERE id = ?";

    private static final String INSERT_USER =
            "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, ?)";

    private static final String INSERT_CUSTOMER =
            "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
            + "VALUES (?, ?, ?, ?, ?)";

    private static final String FIND_CUSTOMER_BY_USER_ID =
            "SELECT c.id, c.user_id, c.nic, c.full_name, c.contact_number, c.default_delivery_address, "
            + "u.email, u.username, c.create_ts, c.update_ts "
            + "FROM customers c INNER JOIN users u ON c.user_id = u.id WHERE c.user_id = ?";

    private static void requireConnection(Connection connection) {
        Objects.requireNonNull(connection, "Database connection must not be null.");
    }

    /** Finds a user (typically administrator) by exact username. */
    public K2639217_User findByUsername(Connection connection, String username) throws SQLException {
        requireConnection(connection);
        if (username == null || username.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_USERNAME)) {
            stmt.setString(1, username.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        }
        return null;
    }

    /** Finds a user (typically customer) by email address (case-insensitive). */
    public K2639217_User findByEmail(Connection connection, String email) throws SQLException {
        requireConnection(connection);
        if (email == null || email.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_EMAIL)) {
            stmt.setString(1, email.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        }
        return null;
    }

    /** Finds a user by internal numeric ID. */
    public K2639217_User findById(Connection connection, long userId) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID)) {
            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapUser(rs);
                }
            }
        }
        return null;
    }

    public boolean isUsernameExists(Connection connection, String username) throws SQLException {
        requireConnection(connection);
        if (username == null || username.isBlank()) {
            return false;
        }
        try (PreparedStatement stmt = connection.prepareStatement(CHECK_USERNAME_EXISTS)) {
            stmt.setString(1, username.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public boolean isEmailExists(Connection connection, String email) throws SQLException {
        requireConnection(connection);
        if (email == null || email.isBlank()) {
            return false;
        }
        try (PreparedStatement stmt = connection.prepareStatement(CHECK_EMAIL_EXISTS)) {
            stmt.setString(1, email.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public boolean isNicExists(Connection connection, String nic) throws SQLException {
        requireConnection(connection);
        if (nic == null || nic.isBlank()) {
            return false;
        }
        try (PreparedStatement stmt = connection.prepareStatement(CHECK_NIC_EXISTS)) {
            stmt.setString(1, nic.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    public void updateEmail(Connection connection, long userId, String newEmail) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_USER_EMAIL)) {
            stmt.setString(1, newEmail);
            stmt.setLong(2, userId);
            stmt.executeUpdate();
        }
    }

    public void updatePasswordHash(Connection connection, long userId, String newPasswordHash) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_PASSWORD_HASH)) {
            stmt.setString(1, newPasswordHash);
            stmt.setLong(2, userId);
            stmt.executeUpdate();
        }
    }

    /** Inserts a customer user account into {@code users} and sets generated {@code id}. */
    public long insertCustomerUser(Connection connection, K2639217_Customer customer) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(customer, "Customer must not be null.");
        try (PreparedStatement userStmt = connection.prepareStatement(INSERT_USER, Statement.RETURN_GENERATED_KEYS)) {
            userStmt.setString(1, customer.getUsername());
            userStmt.setString(2, customer.getEmail());
            userStmt.setString(3, customer.getPasswordHash());
            userStmt.setString(4, K2639217_Role.CUSTOMER.getDbValue());
            userStmt.executeUpdate();

            try (ResultSet rs = userStmt.getGeneratedKeys()) {
                if (rs.next()) {
                    long userId = rs.getLong(1);
                    customer.setUserId(userId);
                    return userId;
                }
            }
        }
        throw new SQLException("Failed to retrieve generated user ID.");
    }

    /** Returns true if at least one ADMIN user exists in {@code users}. */
    public boolean hasAdministrator(Connection connection) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(CHECK_ADMIN_EXISTS);
             ResultSet rs = stmt.executeQuery()) {
            return rs.next();
        }
    }

    /** Acquires a MariaDB session-scoped named lock for first-administrator initialization. */
    public boolean acquireAdminSetupLock(Connection connection, String lockName, int timeoutSeconds)
            throws SQLException {
        requireConnection(connection);
        if (lockName == null || lockName.isBlank()) {
            throw new IllegalArgumentException("Lock name must not be blank.");
        }
        try (PreparedStatement stmt = connection.prepareStatement(ACQUIRE_ADMIN_LOCK)) {
            stmt.setString(1, lockName);
            stmt.setInt(2, Math.max(0, timeoutSeconds));
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return false;
                }
                int result = rs.getInt(1);
                return !rs.wasNull() && result == 1;
            }
        }
    }

    /** Releases a MariaDB session-scoped named lock acquired on the same connection. */
    public void releaseAdminSetupLock(Connection connection, String lockName) throws SQLException {
        requireConnection(connection);
        if (lockName == null || lockName.isBlank()) {
            return;
        }
        try (PreparedStatement stmt = connection.prepareStatement(RELEASE_ADMIN_LOCK)) {
            stmt.setString(1, lockName);
            stmt.executeQuery();
        }
    }

    /** Inserts an administrator account into {@code users} with explicit ADMIN role. */
    public long insertAdministrator(Connection connection, K2639217_Administrator admin) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(admin, "Administrator must not be null.");
        try (PreparedStatement userStmt = connection.prepareStatement(INSERT_USER, Statement.RETURN_GENERATED_KEYS)) {
            userStmt.setString(1, admin.getUsername());
            userStmt.setString(2, admin.getEmail());
            userStmt.setString(3, admin.getPasswordHash());
            userStmt.setString(4, K2639217_Role.ADMIN.getDbValue());
            userStmt.executeUpdate();

            try (ResultSet rs = userStmt.getGeneratedKeys()) {
                if (rs.next()) {
                    long userId = rs.getLong(1);
                    admin.setId(userId);
                    admin.setRole(K2639217_Role.ADMIN);
                    return userId;
                }
            }
        }
        throw new SQLException("Failed to retrieve generated administrator user ID.");
    }

    /** Inserts both {@code users} and {@code customers} rows within the caller's transaction. */
    public void createUserAndCustomer(Connection connection, K2639217_Customer customer) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(customer, "Customer must not be null.");
        long userId = insertCustomerUser(connection, customer);

        try (PreparedStatement customerStmt = connection.prepareStatement(INSERT_CUSTOMER, Statement.RETURN_GENERATED_KEYS)) {
            customerStmt.setLong(1, userId);
            customerStmt.setString(2, customer.getNic());
            customerStmt.setString(3, customer.getFullName());
            customerStmt.setString(4, customer.getContactNumber());
            customerStmt.setString(5, customer.getDefaultDeliveryAddress());
            customerStmt.executeUpdate();

            try (ResultSet rs = customerStmt.getGeneratedKeys()) {
                if (rs.next()) {
                    customer.setCustomerId(rs.getLong(1));
                }
            }
        }
    }

    /** Retrieves customer profile joined with {@code users} email/username. */
    public K2639217_Customer findCustomerByUserId(Connection connection, long userId) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(FIND_CUSTOMER_BY_USER_ID)) {
            stmt.setLong(1, userId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    K2639217_Customer customer = new K2639217_Customer();
                    customer.setCustomerId(rs.getLong("id"));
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
        }
        return null;
    }

    private K2639217_User mapUser(ResultSet rs) throws SQLException {
        String roleStr = rs.getString("role");
        K2639217_Role role = K2639217_Role.fromDbValue(roleStr);
        if (role == null || !role.isPersistable()) {
            throw new SQLException("Unsupported user role in database: " + roleStr);
        }

        K2639217_User user = (role == K2639217_Role.ADMIN)
                ? new K2639217_Administrator()
                : new K2639217_Customer();

        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setEmail(rs.getString("email"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setRole(role);
        Timestamp createTs = rs.getTimestamp("create_ts");
        if (createTs != null) user.setCreateTs(createTs.toLocalDateTime());
        Timestamp updateTs = rs.getTimestamp("update_ts");
        if (updateTs != null) user.setUpdateTs(updateTs.toLocalDateTime());
        return user;
    }
}
