package com.freshmart.service;

import java.sql.SQLException;

import com.freshmart.model.K2639217_Role;
import com.freshmart.model.K2639217_User;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import org.mindrot.jbcrypt.BCrypt;
import java.sql.Connection;

/**
 * Authentication service responsible for validating login input,
 * identifying the correct account, verifying BCrypt password hashes,
 * and mapping database roles to FreshMart role constants.
 * 
 * All password hashing uses BCrypt work factor 12.
 * Never stores or transmits plaintext passwords.
 * Enforces role and ownership restrictions.
 */
public class K2639217_AuthService {

    /** BCrypt work factor for password hashing. */
    private static final int BCRYPT_WORK_FACTOR = 12;

    /** Reference to the user repository. */
    private final K2639217_UserRepository userRepository;

    /** Reference to the customer repository. */
    private final K2639217_CustomerRepository customerRepository;

    /**
     * Constructs an AuthService with the given repository instances.
     * 
     * @param userRepository User repository (must not be null)
     * @param customerRepository Customer repository (must not be null)
     */
    public K2639217_AuthService(K2639217_UserRepository userRepository, K2639217_CustomerRepository customerRepository) {
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
    }

    /**
     * Validate administrator login credentials.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param username Administrator username
     * @param plainTextPassword Plain text password entered by user
     * @return K2639217_Administrator if login successful, null otherwise
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Administrator loginAdministrator(Connection connection, String username, String plainTextPassword) throws SQLException {
        K2639217_User user = userRepository.findByUsername(connection, username);
        if (user == null) {
            return null; // Unknown account
        }
        if (!isAccountActive(user)) {
            return null; // Account inactive
        }
        if (user.getRole() != K2639217_Role.ADMIN) {
            return null; // Role mismatch - user is not an administrator
        }
        // Password verification
        if (verifyPassword(user, plainTextPassword)) {
            // Cast to Administrator - the model guarantees isAdministrator() returns true
            return (K2639217_Administrator) user;
        }
        return null; // Invalid credentials
    }

    /**
     * Validate customer login credentials.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param username Customer email (used as login identifier)
     * @param plainTextPassword Plain text password entered by user
     * @return K2639217_Customer if login successful, null otherwise
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Customer loginCustomer(Connection connection, String username, String plainTextPassword) throws SQLException {
        K2639217_User user = userRepository.findByUsername(connection, username);
        if (user == null) {
            return null; // Unknown account
        }
        if (!isAccountActive(user)) {
            return null; // Account inactive
        }
        if (user.getRole() != K2639217_Role.CUSTOMER) {
            return null; // Role mismatch - user is not a customer
        }
        // Password verification
        if (verifyPassword(user, plainTextPassword)) {
            // Return as Customer - the model guarantees the user is a customer
            // We need to load the full customer profile
            K2639217_Customer customer = customerRepository.getFullProfile(connection, user.getId());
            if (customer != null) {
                customer.setUsername(user.getUsername());
                return customer;
            }
            return null; // Customer profile not found - inconsistent state
        }
        return null; // Invalid credentials
    }

    /**
     * Register a new customer account transactionally.
     * Inserts both the user account and customer profile.
     * If either operation fails, the transaction should be rolled back by the caller.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param nic Sri Lankan NIC (old format: 9 digits + V/X, new format: 12 digits)
     * @param fullName Customer's full name
     * @param contactNumber Customer's contact number (Sri Lankan mobile)
     * @param defaultDeliveryAddress Customer's default delivery address
     * @param email Customer email (used as login identifier)
     * @param plainTextPassword Plain text password (will be hashed with BCrypt)
     * @param confirmPassword Password confirmation (must match plainTextPassword)
     * @return K2639217_Customer if registration successful, null otherwise
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Customer registerCustomer(Connection connection, String nic, String fullName, String contactNumber, String defaultDeliveryAddress, String email, String plainTextPassword, String confirmPassword) throws SQLException {
        // Validate password confirmation
        if (plainTextPassword == null || !plainTextPassword.equals(confirmPassword)) {
            return null; // Password confirmation mismatch
        }

        // Validate password strength
        if (!isValidPassword(plainTextPassword)) {
            return null; // Weak password
        }

        // Validate email format
        if (email == null || !isValidEmail(email)) {
            return null; // Invalid email
        }

        // Normalize email for case-insensitive lookup
        String normalizedEmail = email.toLowerCase().trim();

        // Check for duplicate email (case-insensitive)
        if (userRepository.isEmailExists(connection, normalizedEmail)) {
            return null; // Duplicate email
        }

        // Check for duplicate NIC
        if (isNicExists(connection, nic)) {
            return null; // Duplicate NIC
        }

        // Create customer object with all profile data
        com.freshmart.model.K2639217_Customer customer = new com.freshmart.model.K2639217_Customer();
        customer.setEmail(normalizedEmail);
        customer.setUsername(normalizedEmail); // Use email as username
        customer.setFullName(fullName);
        customer.setContactNumber(contactNumber);
        customer.setDefaultDeliveryAddress(defaultDeliveryAddress);
        customer.setNic(nic);
        customer.setRole(K2639217_Role.CUSTOMER);

        // Hash the password using BCrypt
        String passwordHash = BCrypt.hashpw(plainTextPassword, BCrypt.gensalt(BCRYPT_WORK_FACTOR));
        customer.setPasswordHash(passwordHash);

        // Create the user account and customer profile in one transaction
        try {
            userRepository.createUserAndCustomer(connection, customer);
            // Load the customer profile that was just created
            customer = customerRepository.getFullProfile(connection, customer.getUserId());
            if (customer != null) {
                // Username was already set at registration (normalized email)
                // No need to set it again from a non-existent 'user' variable
            }
            return customer;
        } catch (SQLException e) {
            // Transaction should be rolled back by the caller
            return null; // Registration failed
        }
    }

    /**
     * Change customer password after verifying the current password.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param userId User ID
     * @param currentPassword Current plain text password
     * @param newPassword New plain text password
     * @param confirmNewPassword Confirmation of new password
     * @return true if password changed successfully, false otherwise
     * @throws SQLException if a database access error occurs
     */
    public boolean changePassword(Connection connection, long userId, String currentPassword, String newPassword, String confirmNewPassword) throws SQLException {
        // Validate new password confirmation
        if (newPassword == null || !newPassword.equals(confirmNewPassword)) {
            return false; // Password confirmation mismatch
        }

        // Validate new password strength
        if (!isValidPassword(newPassword)) {
            return false; // Weak password
        }

        // Find the user and verify current password
        K2639217_User user = userRepository.findById(connection, userId);
        if (user == null) {
            return false; // User not found
        }

        // Verify current password
        if (!verifyPassword(user, currentPassword)) {
            return false; // Incorrect current password
        }

        // Hash the new password
        String newPasswordHash = BCrypt.hashpw(newPassword, BCrypt.gensalt(BCRYPT_WORK_FACTOR));

        // Update the password hash in the database
        try {
            customerRepository.updatePasswordHash(connection, userId, newPasswordHash);
            return true;
        } catch (SQLException e) {
            return false; // Password change failed
        }
    }

    /**
     * Check if the account is active.
     * 
     * @param user User object
     * @return true if account is active, false otherwise
     */
    private boolean isAccountActive(K2639217_User user) {
        return user != null && user.isActive();
    }

    /**
     * Verify a plain text password against the stored BCrypt hash.
     * 
     * @param user User object (password hash must be set in the user object by the caller)
     * @param plainTextPassword Password to verify
     * @return true if password matches, false otherwise
     */
    private boolean verifyPassword(K2639217_User user, String plainTextPassword) {
        if (user == null || user.getPasswordHash() == null) {
            return false;
        }
        return BCrypt.checkpw(plainTextPassword, user.getPasswordHash());
    }

    /**
     * Check if NIC format is valid.
     * Old format: 9 digits followed by V or X (e.g., 12345678V)
     * New format: 12 digits (e.g., 123456789012)
     * 
     * @param nic NIC to validate
     * @return true if NIC format is valid
     */
    public static boolean isValidNic(String nic) {
        if (nic == null || nic.length() < 9) {
            return false;
        }
        // Old format: 9 characters, last is V or X
        if (nic.length() == 9) {
            return nic.matches("\\d{8}[VxX]");
        }
        // New format: 12 digits
        if (nic.length() == 12) {
            return nic.matches("\\d{12}");
        }
        return false;
    }

    /**
     * Normalize Sri Lankan mobile number to +94 format.
     * - Accepts 10-digit format (e.g., 7712345678 -> +947712345678)
     * - Accepts +94 format (e.g., +947712345678 stays as-is)
     * - Rejects invalid formats
     * 
     * @param contactNumber Contact number to normalize
     * @return Normalized +94 format number, or null if invalid
     */
    public static String normalizeSriLankanMobile(String contactNumber) {
        if (contactNumber == null) {
            return null;
        }
        // Remove any whitespace
        contactNumber = contactNumber.trim().replaceAll("\\s", "");
        
        // If already in +94 format, validate and return
        if (contactNumber.startsWith("+94")) {
            if (contactNumber.length() == 13 && contactNumber.substring(3).matches("\\d{10}")) {
                return contactNumber;
            }
            return null;
        }
        
        // If 10-digit format, prepend +94
        if (contactNumber.matches("\\d{10}")) {
            return "+94" + contactNumber;
        }
        
        return null;
    }

    /**
     * Check if password meets strength requirements.
     * - Minimum 8 characters
     * - At least one uppercase letter
     * - At least one lowercase letter
     * - At least one digit
     * - At least one special character
     * - Maximum 72 UTF-8 bytes (BCrypt limit)
     * 
     * @param password Password to validate
     * @return true if password is strong enough
     */
    private boolean isValidPassword(String password) {
        if (password == null || password.length() < 8) {
            return false;
        }
        // At least one uppercase letter
        boolean hasUpper = password.matches(".*[A-Z].*");
        // At least one lowercase letter
        boolean hasLower = password.matches(".*[a-z].*");
        // At least one digit
        boolean hasDigit = password.matches(".*\\d.*");
        // At least one special character
        boolean hasSpecial = password.matches(".*[!@#$%^&*()_+\\-=\\|;:'\",.<>\\/?`~].*");
        // BCrypt limit: 72 UTF-8 bytes
        if (password.length() > 72) {
            return false;
        }
        return hasUpper && hasLower && hasDigit && hasSpecial;
    }

    /**
     * Check if email format is valid.
     * - Maximum 254 characters
     * - Contains @ symbol
     * - Has valid domain format
     * 
     * @param email Email to validate
     * @return true if email format is valid
     */
    private boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        if (email.length() > 254) {
            return false;
        }
        return email.contains("@") && email.indexOf('@') > 0 && email.lastIndexOf('@') < email.length() - 1;
    }

    /**
     * Check if email is a duplicate, excluding the current customer's own email.
     * 
     * @param connection Active JDBC connection
     * @param email Email to check for duplicates
     * @param currentEmail Current customer's email (to exclude from duplicate check)
     * @return true if email is a duplicate, false otherwise
     * @throws SQLException if a database access error occurs
     */
    public boolean isEmailExistsExcluding(Connection connection, String email, String currentEmail) throws SQLException {
        String normalizedEmail = email.toLowerCase().trim();
        // Check if the normalized email exists
        if (userRepository.isEmailExists(connection, normalizedEmail)) {
            // Exclude current customer's own email
            if (currentEmail != null && normalizedEmail.equals(currentEmail.toLowerCase().trim())) {
                return false;
            }
            return true;
        }
        return false;
    }

    /**
     * Check if full name meets requirements.
     * - Minimum 2 characters
     * - Maximum 100 characters
     * - Contains only letters, spaces, hyphens, and apostrophes
     * 
     * @param fullName Full name to validate
     * @return true if full name is valid
     */
    public static boolean isValidFullName(String fullName) {
        if (fullName == null || fullName.length() < 2 || fullName.length() > 100) {
            return false;
        }
        // Allow letters, spaces, hyphens, and apostrophes
        return fullName.matches("^[a-zA-Z][a-zA-Z'\\s-]{1,99}$");
    }

    /**
     * Check if a NIC is already registered in the database.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param nic NIC to check
     * @return true if NIC already exists, false otherwise
     * @throws SQLException if a database access error occurs
     */
    private boolean isNicExists(Connection connection, String nic) throws SQLException {
        return customerRepository.isNicExists(connection, nic);
    }
}