package com.freshmart.cli;

import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Handles terminal authentication, customer registration, profile management,
 * and password change workflows for CLI02 by reusing backend services.
 */
public class K2639217_CliAuthHandler {

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_AuthService authService;
    private final K2639217_CartService cartService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliAuthHandler(K2639217_CliInput input,
                                   K2639217_CliFormatter formatter,
                                   PrintStream out,
                                   K2639217_AuthService authService,
                                   K2639217_CartService cartService,
                                   K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.authService = Objects.requireNonNull(authService, "AuthService must not be null.");
        this.cartService = Objects.requireNonNull(cartService, "CartService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /**
     * Executes the terminal Sign-In workflow for Administrators (username)
     * and Customers (email). Returns true if authentication succeeded.
     */
    public boolean signIn() {
        out.println();
        out.println("========================================");
        out.println("                 SIGN IN");
        out.println("========================================");
        try {
            String identifier = input.readRequiredText("Username or Email (or 'b' to back): ", 1, 254);
            String password = input.readPassword("Password: ");
            out.println("========================================");

            if (password == null || password.isEmpty()) {
                formatter.printError("Password is required.");
                return false;
            }

            if (identifier.contains("@")) {
                K2639217_Customer customer = authService.loginCustomer(identifier, password);
                if (customer != null) {
                    formatter.printSuccess("Welcome back, " + customer.getFullName() + "!");
                    transferGuestCartIfPresent();
                    return true;
                }
            } else {
                K2639217_Administrator admin = authService.loginAdministrator(identifier, password);
                if (admin != null) {
                    formatter.printSuccess("Welcome, Administrator " + admin.getUsername() + "!");
                    return true;
                }
            }

            formatter.printError("Invalid credentials. Please check your username/email and password.");
            return false;
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Sign In cancelled.");
            return false;
        } catch (SQLException ex) {
            formatter.printError("Unable to sign in due to a database error. Please try again.");
            return false;
        }
    }

    private void transferGuestCartIfPresent() {
        if (!cartService.hasGuestItems()) {
            return;
        }
        try {
            cartService.transferGuestCartToCustomer();
            formatter.printInfo("Your guest cart items have been transferred to your account.");
        } catch (SQLException | RuntimeException ex) {
            formatter.printWarning("Signed in, but guest cart transfer failed; your guest items were preserved.");
        }
    }

    /**
     * Executes the terminal Customer Registration workflow.
     * Returns true if a new customer account was created.
     */
    public boolean registerCustomer() {
        formatter.printSectionHeader("CUSTOMER REGISTRATION (enter 'b' to cancel)");
        try {
            String nic = readValidNic();
            String fullName = readValidFullName();
            String contactNumber = readValidContactNumber();
            String deliveryAddress = input.readRequiredText("Delivery Address: ", 1, 500);
            String email = readValidEmail();
            String password = readValidNewPassword("Password: ");
            String confirmPassword = readMatchingPassword("Confirm Password: ", password);

            String normalizedNic = K2639217_AuthService.normalizeNic(nic);
            String normalizedMobile = K2639217_AuthService.normalizeSriLankanMobile(contactNumber);
            String normalizedEmail = email.trim().toLowerCase();

            formatter.printSectionHeader("REGISTRATION REVIEW");
            out.println("NIC:              " + normalizedNic);
            out.println("Full Name:        " + fullName.trim());
            out.println("Contact Number:   " + normalizedMobile);
            out.println("Delivery Address: " + deliveryAddress.trim());
            out.println("Email Address:    " + normalizedEmail);
            out.println("----------------------------------------");

            if (!input.readConfirmation("Create account with these details?")) {
                formatter.printInfo("Registration cancelled.");
                return false;
            }

            K2639217_Customer created = authService.registerCustomer(
                    normalizedNic,
                    fullName.trim(),
                    normalizedMobile,
                    deliveryAddress.trim(),
                    normalizedEmail,
                    password,
                    confirmPassword
            );
            if (created == null) {
                formatter.printError("Registration failed. Email or NIC may already be registered.");
                return false;
            }

            formatter.printSuccess("Account registered successfully! Please sign in with your email.");
            return true;
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Registration cancelled.");
            return false;
        } catch (SQLException ex) {
            formatter.printError("Unable to complete registration due to a database error.");
            return false;
        }
    }

    /**
     * Iterative Customer Profile menu (View / Update).
     */
    public void manageCustomerProfile() {
        if (!sessionManager.isCustomer()) {
            formatter.printError("Customer authentication is required to access profile.");
            return;
        }
        boolean inProfileMenu = true;
        while (inProfileMenu && sessionManager.isCustomer()) {
            formatter.printNumberedMenu("MY PROFILE", "Back", "View Profile", "Update Profile");
            int choice = input.readMenuChoice("Select an option [0-2]: ", 0, 2);
            switch (choice) {
                case 1:
                    viewOwnProfile();
                    break;
                case 2:
                    updateOwnProfile();
                    break;
                case 0:
                    inProfileMenu = false;
                    break;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
    }

    private void viewOwnProfile() {
        try {
            K2639217_Customer profile = authService.getOwnProfile();
            if (profile == null) {
                formatter.printError("Customer profile could not be found.");
                return;
            }
            printProfileDetails("CUSTOMER PROFILE", profile);
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load profile due to a database error.");
        }
    }

    private void updateOwnProfile() {
        try {
            K2639217_Customer current = authService.getOwnProfile();
            if (current == null) {
                formatter.printError("Customer profile could not be found.");
                return;
            }

            formatter.printSectionHeader("UPDATE PROFILE (leave blank to keep current, 'b' to cancel)");
            String fullName = readUpdatedFullName(current.getFullName());
            String contactNumber = readUpdatedContactNumber(current.getContactNumber());
            String deliveryAddress = readUpdatedAddress(current.getDefaultDeliveryAddress());
            String nic = readUpdatedNic(current.getNic());
            String email = readUpdatedEmail(current.getEmail());

            String normalizedNic = K2639217_AuthService.normalizeNic(nic);
            String normalizedMobile = K2639217_AuthService.normalizeSriLankanMobile(contactNumber);
            String normalizedEmail = email.trim().toLowerCase();

            boolean sensitiveChange = !normalizedNic.equalsIgnoreCase(current.getNic())
                    || !normalizedEmail.equalsIgnoreCase(current.getEmail());
            String currentPassword = null;
            if (sensitiveChange) {
                formatter.printInfo("Changing NIC or Email requires your current password.");
                currentPassword = input.readPassword("Current Password: ");
                if (currentPassword == null || currentPassword.isEmpty()) {
                    formatter.printError("Current password is required to change NIC or Email.");
                    return;
                }
            }

            formatter.printSectionHeader("PROFILE UPDATE REVIEW");
            out.println("Customer ID:      " + current.getCustomerId());
            out.println("Full Name:        " + fullName);
            out.println("Contact Number:   " + normalizedMobile);
            out.println("Delivery Address: " + deliveryAddress);
            out.println("NIC:              " + normalizedNic);
            out.println("Email Address:    " + normalizedEmail);
            out.println("----------------------------------------");

            if (!input.readConfirmation("Save profile changes?")) {
                formatter.printInfo("Profile update cancelled.");
                return;
            }

            K2639217_Customer updated = authService.updateOwnProfile(
                    fullName, normalizedMobile, deliveryAddress, normalizedNic, normalizedEmail, currentPassword);
            formatter.printSuccess("Profile updated successfully.");
            printProfileDetails("UPDATED PROFILE", updated);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Profile update cancelled.");
        } catch (SecurityException | IllegalArgumentException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to update profile due to a database error.");
        }
    }

    private void printProfileDetails(String heading, K2639217_Customer profile) {
        formatter.printSectionHeader(heading);
        out.println("Customer ID:      " + profile.getCustomerId());
        out.println("NIC:              " + profile.getNic());
        out.println("Full Name:        " + profile.getFullName());
        out.println("Contact Number:   " + profile.getContactNumber());
        out.println("Delivery Address: " + profile.getDefaultDeliveryAddress());
        out.println("Email Address:    " + profile.getEmail());
        out.println("----------------------------------------");
    }

    /**
     * Executes Change Password for authenticated Administrators and Customers.
     */
    public void changePassword() {
        if (sessionManager.isGuest() || sessionManager.getUserId() <= 0) {
            formatter.printError("Authentication is required to change password.");
            return;
        }
        formatter.printSectionHeader("CHANGE PASSWORD (enter 'b' to cancel)");
        try {
            String currentPassword = input.readPassword("Current Password: ");
            if ("b".equalsIgnoreCase(currentPassword) || "back".equalsIgnoreCase(currentPassword)) {
                throw new K2639217_CliInput.BackNavigationException();
            }
            if (currentPassword == null || currentPassword.isEmpty()) {
                formatter.printError("Current password is required.");
                return;
            }
            String newPassword = readValidNewPassword("New Password: ");
            String confirmPassword = readMatchingPassword("Confirm New Password: ", newPassword);

            if (!input.readConfirmation("Confirm password change?")) {
                formatter.printInfo("Password change cancelled.");
                return;
            }

            boolean changed = authService.changePassword(
                    sessionManager.getUserId(), currentPassword, newPassword, confirmPassword);
            if (changed) {
                formatter.printSuccess("Password changed successfully.");
            } else {
                formatter.printError("Password change failed. Please verify your current password.");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Password change cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to change password due to a database error.");
        }
    }

    private String readValidNic() {
        while (true) {
            String raw = input.readRequiredText("NIC (9 digits + V/X or 12 digits): ", 10, 12);
            if (K2639217_AuthService.isValidNic(raw)) {
                return raw;
            }
            formatter.printError("Invalid NIC format. Use 9 digits + V/X (e.g. 991234567V) or 12 digits.");
        }
    }

    private String readValidFullName() {
        while (true) {
            String raw = input.readRequiredText("Full Name: ", 2, 100);
            if (K2639217_AuthService.isValidFullName(raw)) {
                return raw;
            }
            formatter.printError("Invalid name. Use 2-100 letters, spaces, apostrophes, or hyphens.");
        }
    }

    private String readValidContactNumber() {
        while (true) {
            String raw = input.readRequiredText("Contact Number (07XXXXXXXX or +947XXXXXXXX): ", 10, 15);
            if (K2639217_AuthService.normalizeSriLankanMobile(raw) != null) {
                return raw;
            }
            formatter.printError("Invalid Sri Lankan mobile number. Use 07XXXXXXXX or +947XXXXXXXX.");
        }
    }

    private String readValidEmail() {
        while (true) {
            String raw = input.readRequiredText("Email Address: ", 5, 254);
            if (K2639217_AuthService.isValidEmail(raw)) {
                return raw;
            }
            formatter.printError("Invalid email address format.");
        }
    }

    private String readValidNewPassword(String prompt) {
        while (true) {
            String raw = input.readPassword(prompt);
            if ("b".equalsIgnoreCase(raw) || "back".equalsIgnoreCase(raw)) {
                throw new K2639217_CliInput.BackNavigationException();
            }
            if (K2639217_AuthService.isValidPassword(raw)) {
                return raw;
            }
            formatter.printError("Password must be 8-72 bytes and include uppercase, lowercase, digit, and special character.");
        }
    }

    private String readMatchingPassword(String prompt, String expected) {
        while (true) {
            String raw = input.readPassword(prompt);
            if ("b".equalsIgnoreCase(raw) || "back".equalsIgnoreCase(raw)) {
                throw new K2639217_CliInput.BackNavigationException();
            }
            if (expected.equals(raw)) {
                return raw;
            }
            formatter.printError("Passwords do not match. Please try again.");
        }
    }

    private String readUpdatedFullName(String current) {
        while (true) {
            String raw = input.readOptionalText("Full Name [" + current + "]: ", 100);
            String candidate = raw.isEmpty() ? current : raw;
            if (K2639217_AuthService.isValidFullName(candidate)) {
                return candidate;
            }
            formatter.printError("Invalid name. Use 2-100 letters, spaces, apostrophes, or hyphens.");
        }
    }

    private String readUpdatedContactNumber(String current) {
        while (true) {
            String raw = input.readOptionalText("Contact Number [" + current + "]: ", 15);
            String candidate = raw.isEmpty() ? current : raw;
            if (K2639217_AuthService.normalizeSriLankanMobile(candidate) != null) {
                return candidate;
            }
            formatter.printError("Invalid Sri Lankan mobile number. Use 07XXXXXXXX or +947XXXXXXXX.");
        }
    }

    private String readUpdatedAddress(String current) {
        String raw = input.readOptionalText("Delivery Address [" + current + "]: ", 500);
        return raw.isEmpty() ? current : raw;
    }

    private String readUpdatedNic(String current) {
        while (true) {
            String raw = input.readOptionalText("NIC [" + current + "]: ", 12);
            String candidate = raw.isEmpty() ? current : raw;
            if (K2639217_AuthService.isValidNic(candidate)) {
                return candidate;
            }
            formatter.printError("Invalid NIC format. Use 9 digits + V/X or 12 digits.");
        }
    }

    private String readUpdatedEmail(String current) {
        while (true) {
            String raw = input.readOptionalText("Email Address [" + current + "]: ", 254);
            String candidate = raw.isEmpty() ? current : raw;
            if (K2639217_AuthService.isValidEmail(candidate)) {
                return candidate;
            }
            formatter.printError("Invalid email address format.");
        }
    }
}
