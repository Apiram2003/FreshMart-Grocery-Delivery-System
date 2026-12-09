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
