package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Role;
import com.freshmart.model.K2639217_User;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Authentication and customer account service (M01 & M02).
 * Enforces BCrypt (cost 12, max 72 UTF-8 bytes), session initialization/clearing,
 * customer ownership, and atomic registration/profile transactions.
 */
public class K2639217_AuthService {

    private static final int BCRYPT_WORK_FACTOR = 12;
    private static final int MAX_BCRYPT_BYTES = 72;
    private static final int ADMIN_LOCK_TIMEOUT_SECONDS = 5;

    private final K2639217_UserRepository userRepository;
    private final K2639217_CustomerRepository customerRepository;
    private final K2639217_SessionManager sessionManager;
    private final K2639217_DatabaseConnection connectionFactory;

    public K2639217_AuthService(K2639217_UserRepository userRepository,
                                K2639217_CustomerRepository customerRepository) {
        this(userRepository, customerRepository, K2639217_SessionManager.getInstance(), null);
    }

    public K2639217_AuthService(K2639217_UserRepository userRepository,
                                K2639217_CustomerRepository customerRepository,
                                K2639217_SessionManager sessionManager) {
        this(userRepository, customerRepository, sessionManager, null);
    }

    public K2639217_AuthService(K2639217_UserRepository userRepository,
                                K2639217_CustomerRepository customerRepository,
                                K2639217_SessionManager sessionManager,
                                K2639217_DatabaseConnection connectionFactory) {
        this.userRepository = Objects.requireNonNull(userRepository, "UserRepository must not be null.");
        this.customerRepository = Objects.requireNonNull(customerRepository, "CustomerRepository must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
        this.connectionFactory = connectionFactory;
    }

    public K2639217_SessionManager getSessionManager() {
        return sessionManager;
    }

    /** Authenticates an administrator by username (service-owned connection). */
    public K2639217_Administrator loginAdministrator(String username, String plainTextPassword) throws SQLException {
        try (Connection connection = openConnection()) {
            return loginAdministrator(connection, username, plainTextPassword);
        }
    }

    /** Authenticates an administrator by username and initializes the session. */
    public K2639217_Administrator loginAdministrator(Connection connection, String username,
                                                      String plainTextPassword) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (username == null || username.isBlank() || plainTextPassword == null || plainTextPassword.isEmpty()) {
            return null;
        }
        K2639217_User user = userRepository.findByUsername(connection, username.trim());
        if (!(user instanceof K2639217_Administrator) || user.getRole() != K2639217_Role.ADMIN) {
            return null;
        }
        if (verifyPassword(user, plainTextPassword)) {
            K2639217_Administrator admin = (K2639217_Administrator) user;
            sessionManager.loginAsAdministrator(admin);
            return admin;
        }
        return null;
    }

    /** Authenticates a customer by email (service-owned connection). */
    public K2639217_Customer loginCustomer(String email, String plainTextPassword) throws SQLException {
        try (Connection connection = openConnection()) {
            return loginCustomer(connection, email, plainTextPassword);
        }
    }

    /** Authenticates a customer by email and initializes the session with full customer profile. */
    public K2639217_Customer loginCustomer(Connection connection, String email,
                                            String plainTextPassword) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (email == null || email.isBlank() || plainTextPassword == null || plainTextPassword.isEmpty()) {
            return null;
        }
        K2639217_User user = userRepository.findByEmail(connection, email.trim().toLowerCase());
        if (user == null || user.getRole() != K2639217_Role.CUSTOMER) {
            return null;
        }
        if (verifyPassword(user, plainTextPassword)) {
            K2639217_Customer customer = customerRepository.getFullProfile(connection, user.getId());
            if (customer != null) {
                sessionManager.loginAsCustomer(customer);
                return customer;
            }
        }
        return null;
    }

    public void startGuestSession() {
        sessionManager.startGuestSession();
    }

    public void logout() {
        sessionManager.logout();
    }

    /**
     * Registers a new customer atomically within a caller-owned connection.
     */
    public K2639217_Customer registerCustomer(Connection connection, String nic, String fullName,
                                               String contactNumber, String defaultDeliveryAddress,
                                               String email, String plainTextPassword,
                                               String confirmPassword) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");

        if (!isValidNic(nic) || !isValidFullName(fullName)) {
            return null;
        }
        String normalizedMobile = normalizeSriLankanMobile(contactNumber);
        if (normalizedMobile == null) {
            return null;
        }
        if (defaultDeliveryAddress == null || defaultDeliveryAddress.isBlank()
                || defaultDeliveryAddress.trim().length() > 500) {
            return null;
        }
        if (!isValidEmail(email)) {
            return null;
        }
        if (plainTextPassword == null || !plainTextPassword.equals(confirmPassword)
                || !isValidPassword(plainTextPassword)) {
            return null;
        }

        String normalizedEmail = email.trim().toLowerCase();
        String normalizedNic = normalizeNic(nic);

        if (userRepository.isEmailExists(connection, normalizedEmail)
                || customerRepository.isNicExists(connection, normalizedNic)) {
            return null;
        }

        K2639217_Customer customer = new K2639217_Customer();
        customer.setEmail(normalizedEmail);
        customer.setUsername(normalizedEmail);
        customer.setFullName(fullName.trim());
        customer.setContactNumber(normalizedMobile);
        customer.setDefaultDeliveryAddress(defaultDeliveryAddress.trim());
        customer.setNic(normalizedNic);
        customer.setRole(K2639217_Role.CUSTOMER);
        customer.setPasswordHash(BCrypt.hashpw(plainTextPassword, BCrypt.gensalt(BCRYPT_WORK_FACTOR)));

        userRepository.createUserAndCustomer(connection, customer);
        return customerRepository.getFullProfile(connection, customer.getUserId());
    }

    /**
     * Service-owned atomic registration transaction.
     */
    public K2639217_Customer registerCustomer(String nic, String fullName, String contactNumber,
                                               String defaultDeliveryAddress, String email,
                                               String plainTextPassword, String confirmPassword) throws SQLException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                K2639217_Customer created = registerCustomer(connection, nic, fullName, contactNumber,
                        defaultDeliveryAddress, email, plainTextPassword, confirmPassword);
                if (created == null) {
                    connection.rollback();
                    return null;
                }
                connection.commit();
                return created;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /** Retrieves the authenticated customer's own profile (service-owned connection). */
    public K2639217_Customer getOwnProfile() throws SQLException {
        try (Connection connection = openConnection()) {
            return getOwnProfile(connection);
        }
    }

    /** Retrieves the authenticated customer's own profile (enforces session ownership). */
    public K2639217_Customer getOwnProfile(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        return customerRepository.getFullProfile(connection, sessionManager.getUserId());
    }

    /** Updates the authenticated customer's own profile in a service-owned atomic transaction. */
    public K2639217_Customer updateOwnProfile(String fullName, String contactNumber,
                                              String defaultDeliveryAddress, String nic, String email,
                                              String currentPassword) throws SQLException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                K2639217_Customer updated = updateOwnProfile(connection, fullName, contactNumber,
                        defaultDeliveryAddress, nic, email, currentPassword);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /**
     * Updates the authenticated customer's own profile within a caller-owned connection.
     * Requires currentPassword verification if NIC or email is changed.
     */
    public K2639217_Customer updateOwnProfile(Connection connection, String fullName, String contactNumber,
                                              String defaultDeliveryAddress, String nic, String email,
                                              String currentPassword) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();

        long userId = sessionManager.getUserId();
        K2639217_Customer existing = customerRepository.getFullProfile(connection, userId);
        if (existing == null) {
            throw new IllegalStateException("Authenticated customer profile not found.");
        }
        sessionManager.requireCustomerOwnership(existing.getCustomerId());

        if (!isValidFullName(fullName) || !isValidNic(nic) || !isValidEmail(email)) {
            throw new IllegalArgumentException("Invalid name, NIC, or email format.");
        }
        String normalizedMobile = normalizeSriLankanMobile(contactNumber);
        if (normalizedMobile == null) {
            throw new IllegalArgumentException("Invalid Sri Lankan mobile number.");
        }
        if (defaultDeliveryAddress == null || defaultDeliveryAddress.isBlank()
                || defaultDeliveryAddress.trim().length() > 500) {
            throw new IllegalArgumentException("Invalid delivery address.");
        }

        String normalizedNic = normalizeNic(nic);
        String normalizedEmail = email.trim().toLowerCase();
        boolean sensitiveChange = !normalizedNic.equalsIgnoreCase(existing.getNic())
                || !normalizedEmail.equalsIgnoreCase(existing.getEmail());

        if (sensitiveChange) {
            K2639217_User user = userRepository.findById(connection, userId);
            if (currentPassword == null || !verifyPassword(user, currentPassword)) {
                throw new SecurityException("Current password confirmation is required to change NIC or email.");
            }
        }

        if (customerRepository.isNicExistsExcludingCustomer(connection, normalizedNic, existing.getCustomerId())) {
            throw new IllegalArgumentException("NIC is already registered to another customer.");
        }
        if (isEmailExistsExcluding(connection, normalizedEmail, existing.getEmail())) {
            throw new IllegalArgumentException("Email is already registered to another account.");
        }

        existing.setFullName(fullName.trim());
        existing.setContactNumber(normalizedMobile);
        existing.setDefaultDeliveryAddress(defaultDeliveryAddress.trim());
        existing.setNic(normalizedNic);

        if (!normalizedEmail.equalsIgnoreCase(existing.getEmail())) {
            userRepository.updateEmail(connection, userId, normalizedEmail);
            existing.setEmail(normalizedEmail);
        }
        customerRepository.updateProfile(connection, existing);

        K2639217_Customer refreshed = customerRepository.getFullProfile(connection, userId);
        sessionManager.refreshCustomer(refreshed);
        return refreshed;
    }

    /** Changes the authenticated user's password in a service-owned transaction. */
    public boolean changePassword(long userId, String currentPassword,
                                  String newPassword, String confirmNewPassword) throws SQLException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean changed = changePassword(connection, userId, currentPassword, newPassword, confirmNewPassword);
                if (changed) {
                    connection.commit();
                } else {
                    connection.rollback();
                }
                return changed;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /** Changes the authenticated user's password after verifying current password. */
    public boolean changePassword(Connection connection, long userId, String currentPassword,
                                  String newPassword, String confirmNewPassword) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (sessionManager.isGuest() || sessionManager.getUserId() != userId) {
            throw new SecurityException("Unauthorized password change attempt.");
        }
        if (newPassword == null || !newPassword.equals(confirmNewPassword) || !isValidPassword(newPassword)) {
            return false;
        }
        K2639217_User user = userRepository.findById(connection, userId);
        if (user == null || !verifyPassword(user, currentPassword)) {
            return false;
        }
        String newHash = BCrypt.hashpw(newPassword, BCrypt.gensalt(BCRYPT_WORK_FACTOR));
        customerRepository.updatePasswordHash(connection, userId, newHash);
        return true;
    }

    /** Returns true if at least one administrator account exists in the configured database. */
    public boolean hasAdministrator() throws SQLException {
        try (Connection connection = openConnection()) {
            return userRepository.hasAdministrator(connection);
        }
    }

    /**
     * Initializes the first administrator account in a service-owned transaction protected by
     * a database-scoped MariaDB GET_LOCK named lock.
     */
    public K2639217_Administrator initializeFirstAdministrator(String username, String email,
                                                               String password, String confirmPassword)
            throws SQLException {
        validateAdminInputs(username, email, password, confirmPassword);
        try (Connection connection = openConnection()) {
            String lockName = buildAdminSetupLockName(connection);
            if (!userRepository.acquireAdminSetupLock(connection, lockName, ADMIN_LOCK_TIMEOUT_SECONDS)) {
                throw new IllegalStateException(
                        "Could not acquire administrator setup lock. Please try again.");
            }
            boolean originalAutoCommit = connection.getAutoCommit();
            try {
                connection.setAutoCommit(false);
                K2639217_Administrator created = insertFirstAdminChecked(
                        connection, username, email, password);
                connection.commit();
                return created;
            } catch (SQLException | RuntimeException ex) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    ex.addSuppressed(rollbackEx);
                }
                throw ex;
            } finally {
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // Best-effort restore before releasing lock and closing connection
                }
                try {
                    userRepository.releaseAdminSetupLock(connection, lockName);
                } catch (SQLException ignored) {
                    // Connection close also releases session-scoped GET_LOCK
                }
            }
        }
    }

    /**
     * Initializes the first administrator account using a supplied connection that is not already
     * inside a caller-owned transaction (autoCommit must be {@code true}). The service begins a
     * transaction, acquires the database-scoped MariaDB GET_LOCK, commits or rolls back, and only
     * releases the lock after transaction completion so uncommitted rows are never exposed.
     */
    public K2639217_Administrator initializeFirstAdministrator(Connection connection,
                                                               String username, String email,
                                                               String password, String confirmPassword)
            throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (!connection.getAutoCommit()) {
            throw new IllegalStateException(
                    "Caller-owned uncommitted transactions are not supported for administrator initialization.");
        }
        validateAdminInputs(username, email, password, confirmPassword);
        String lockName = buildAdminSetupLockName(connection);
        if (!userRepository.acquireAdminSetupLock(connection, lockName, ADMIN_LOCK_TIMEOUT_SECONDS)) {
            throw new IllegalStateException(
                    "Could not acquire administrator setup lock. Please try again.");
        }
        try {
            connection.setAutoCommit(false);
            K2639217_Administrator created = insertFirstAdminChecked(
                    connection, username, email, password);
            connection.commit();
            return created;
        } catch (SQLException | RuntimeException ex) {
            try {
                connection.rollback();
            } catch (SQLException rollbackEx) {
                ex.addSuppressed(rollbackEx);
            }
            throw ex;
        } finally {
            try {
                connection.setAutoCommit(true);
            } catch (SQLException ignored) {
                // Best-effort restore before releasing lock
            }
            userRepository.releaseAdminSetupLock(connection, lockName);
        }
    }

    private K2639217_Administrator insertFirstAdminChecked(Connection connection, String username,
                                                             String email, String password)
            throws SQLException {
        if (userRepository.hasAdministrator(connection)) {
            throw new IllegalStateException(
                    "An administrator account already exists. Initialization rejected.");
        }
        String normalizedUsername = username.trim();
        String normalizedEmail = email.trim().toLowerCase();

        if (userRepository.isUsernameExists(connection, normalizedUsername)) {
            throw new IllegalArgumentException("Username is already registered.");
        }
        if (userRepository.isEmailExists(connection, normalizedEmail)) {
            throw new IllegalArgumentException("Email address is already registered.");
        }

        String hash = BCrypt.hashpw(password, BCrypt.gensalt(BCRYPT_WORK_FACTOR));
        K2639217_Administrator admin = new K2639217_Administrator();
        admin.setUsername(normalizedUsername);
        admin.setEmail(normalizedEmail);
        admin.setPasswordHash(hash);
        admin.setRole(K2639217_Role.ADMIN);

        userRepository.insertAdministrator(connection, admin);
        return admin;
    }

    private void validateAdminInputs(String username, String email,
                                     String password, String confirmPassword) {
        if (!isValidAdminUsername(username)) {
            throw new IllegalArgumentException(
                    "Invalid username. Use 3-50 characters starting with a letter/digit (letters, digits, ., _, -).");
        }
        if (!isValidEmail(email)) {
            throw new IllegalArgumentException("Please enter a valid email address.");
        }
        if (!isValidPassword(password)) {
            throw new IllegalArgumentException(
                    "Password must be 8-72 UTF-8 bytes and include uppercase, lowercase, digit, and special character.");
        }
        if (confirmPassword == null || !password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Password confirmation does not match.");
        }
    }

    static String buildAdminSetupLockName(Connection connection) {
        String catalog = "";
        String url = "";
        try {
            String rawCatalog = connection.getCatalog();
            if (rawCatalog != null) {
                catalog = rawCatalog.trim();
            }
        } catch (SQLException ignored) {
            // Fall back to empty catalog if lookup fails
        }
        try {
            if (connection.getMetaData() != null && connection.getMetaData().getURL() != null) {
                url = connection.getMetaData().getURL().trim();
            }
        } catch (SQLException ignored) {
            // Fall back to empty URL if metadata lookup fails
        }
        String scope = catalog.isEmpty()
                ? "default"
                : catalog.toLowerCase().replaceAll("[^a-z0-9_]", "_");
        String serverIdentity = normalizeServerIdentity(url);
        String suffix = shortSha256Hex(serverIdentity + "|" + catalog.toLowerCase());
        String prefix = "freshmart_admin_init_";
        int maxScopeLen = 64 - prefix.length() - 1 - suffix.length();
        if (scope.length() > maxScopeLen) {
            scope = scope.substring(0, maxScopeLen);
        }
        return prefix + scope + "_" + suffix;
    }

    static String normalizeServerIdentity(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            return "";
        }
        String trimmed = jdbcUrl.trim();
        int schemeIdx = trimmed.indexOf("://");
        if (schemeIdx < 0) {
            return trimmed.toLowerCase();
        }
        String afterScheme = trimmed.substring(schemeIdx + 3);
        int slashIdx = afterScheme.indexOf('/');
        int queryIdx = afterScheme.indexOf('?');
        int endIdx = afterScheme.length();
        if (slashIdx >= 0) {
            endIdx = Math.min(endIdx, slashIdx);
        }
        if (queryIdx >= 0) {
            endIdx = Math.min(endIdx, queryIdx);
        }
        String authority = afterScheme.substring(0, endIdx).trim().toLowerCase();
        int atIdx = authority.lastIndexOf('@');
        if (atIdx >= 0) {
            authority = authority.substring(atIdx + 1);
        }
        if (authority.isEmpty()) {
            return "";
        }
        String host = authority;
        String port = "3306";
        if (authority.startsWith("[")) {
            int closeBracket = authority.indexOf(']');
            if (closeBracket > 0) {
                host = authority.substring(1, closeBracket);
                if (closeBracket + 1 < authority.length() && authority.charAt(closeBracket + 1) == ':') {
                    port = authority.substring(closeBracket + 2);
                }
            }
        } else {
            int colonIdx = authority.lastIndexOf(':');
            if (colonIdx > 0) {
                host = authority.substring(0, colonIdx);
                port = authority.substring(colonIdx + 1);
            }
        }
        if ("localhost".equals(host) || "127.0.0.1".equals(host)
                || "::1".equals(host) || "0:0:0:0:0:0:0:1".equals(host)) {
            host = "loopback";
        }
        if (port.isBlank()) {
            port = "3306";
        }
        return host + ":" + port;
    }

    private static String shortSha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 4; i++) {
                sb.append(String.format("%02x", digest[i]));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException ex) {
            return Integer.toHexString(value.hashCode());
        }
    }

    public static boolean isValidAdminUsername(String username) {
        if (username == null) {
            return false;
        }
        String trimmed = username.trim();
        return trimmed.matches("^[a-zA-Z0-9][a-zA-Z0-9._-]{2,49}$");
    }

    public boolean isEmailExistsExcluding(Connection connection, String email, String currentEmail) throws SQLException {
        if (email == null) {
            return false;
        }
        String normalizedEmail = email.toLowerCase().trim();
        if (userRepository.isEmailExists(connection, normalizedEmail)) {
            return currentEmail == null || !normalizedEmail.equals(currentEmail.toLowerCase().trim());
        }
        return false;
    }

    private boolean verifyPassword(K2639217_User user, String plainTextPassword) {
        if (user == null || user.getPasswordHash() == null || plainTextPassword == null) {
            return false;
        }
        if (plainTextPassword.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            return false;
        }
        return BCrypt.checkpw(plainTextPassword, user.getPasswordHash());
    }

    public static boolean isValidNic(String nic) {
        if (nic == null) {
            return false;
        }
        String trimmed = nic.trim();
        return trimmed.matches("\\d{9}[vVxX]") || trimmed.matches("\\d{12}");
    }

    public static String normalizeNic(String nic) {
        return nic == null ? null : nic.trim().toUpperCase();
    }

    public static String normalizeSriLankanMobile(String contactNumber) {
        if (contactNumber == null) {
            return null;
        }
        String cleaned = contactNumber.trim().replaceAll("\\s+", "");
        if (cleaned.matches("\\+947\\d{8}")) {
            return cleaned;
        }
        if (cleaned.matches("07\\d{8}")) {
            return "+94" + cleaned.substring(1);
        }
        return null;
    }

    public static boolean isValidPassword(String password) {
        if (password == null || password.length() < 8) {
            return false;
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BCRYPT_BYTES) {
            return false;
        }
        boolean hasUpper = password.matches(".*[A-Z].*");
        boolean hasLower = password.matches(".*[a-z].*");
        boolean hasDigit = password.matches(".*\\d.*");
        boolean hasSpecial = password.matches(".*[!@#$%^&*()_+\\-=\\[\\]{};':\"\\\\|,.<>/?`~].*");
        return hasUpper && hasLower && hasDigit && hasSpecial;
    }

    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        if (trimmed.length() > 254 || trimmed.isEmpty()) {
            return false;
        }
        int at = trimmed.indexOf('@');
        return at > 0 && at == trimmed.lastIndexOf('@') && at < trimmed.length() - 1
                && trimmed.indexOf('.', at) > at + 1;
    }

    public static boolean isValidFullName(String fullName) {
        if (fullName == null) {
            return false;
        }
        String trimmed = fullName.trim();
        if (trimmed.length() < 2 || trimmed.length() > 100) {
            return false;
        }
        return trimmed.matches("^[a-zA-Z][a-zA-Z'\\s-]{1,99}$");
    }

    private Connection openConnection() throws SQLException {
        if (connectionFactory != null) {
            return connectionFactory.getConnection();
        }
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        return new K2639217_DatabaseConnection(config).getConnection();
    }
}
