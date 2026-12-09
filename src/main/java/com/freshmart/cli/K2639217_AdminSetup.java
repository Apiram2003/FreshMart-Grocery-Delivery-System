package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.Console;
import java.io.InputStream;
import java.io.PrintStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Standalone one-time CLI utility for initializing the first FreshMart administrator
 * on a fresh database. Never linked from the public application menu.
 */
public class K2639217_AdminSetup {

    private final InputStream in;
    private final PrintStream out;
    private final K2639217_DatabaseConnection dbConn;
    private final K2639217_AuthService authService;
    private final boolean allowVisibleFallback;

    public K2639217_AdminSetup(InputStream in,
                               PrintStream out,
                               K2639217_DatabaseConnection dbConn,
                               K2639217_AuthService authService,
                               boolean allowVisibleFallback) {
        this.in = Objects.requireNonNull(in, "InputStream must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.dbConn = dbConn;
        this.authService = Objects.requireNonNull(authService, "AuthService must not be null.");
        this.allowVisibleFallback = allowVisibleFallback;
    }

    public static void main(String[] args) {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        try {
            config.load();
        } catch (IllegalStateException ex) {
            System.err.println("[ERROR] " + ex.getMessage());
            System.exit(1);
            return;
        }
        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);
        K2639217_AuthService authService = new K2639217_AuthService(
                new K2639217_UserRepository(),
                new K2639217_CustomerRepository(),
                K2639217_SessionManager.getInstance(),
                dbConn);
        int exitCode = new K2639217_AdminSetup(System.in, System.out, dbConn, authService, false).run();
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    /** Executes the one-time first-administrator setup workflow and returns an exit code (0 = success). */
    public int run() {
        K2639217_CliFormatter formatter = new K2639217_CliFormatter(out, false);
        K2639217_CliInput input = new K2639217_CliInput(in, out, false);

        out.println("========================================");
        out.println("   FRESHMART FIRST ADMINISTRATOR SETUP");
        out.println("========================================");

        if (dbConn != null) {
            try (Connection conn = dbConn.getConnection()) {
                if (conn == null || conn.isClosed()) {
                    formatter.printError("Database connection is unavailable.");
                    return 1;
                }
            } catch (SQLException ex) {
                formatter.printError("Database connection failed: " + ex.getMessage());
                return 1;
            }
        }

        try {
            if (authService.hasAdministrator()) {
                formatter.printError("Setup rejected: an administrator account already exists.");
                return 1;
            }
        } catch (SQLException ex) {
            formatter.printError("Unable to verify existing administrator accounts: " + ex.getMessage());
            return 1;
        }

        Console console = System.console();
        if (console == null && !allowVisibleFallback) {
            formatter.printError(
                    "Masked password input (System.console) is unavailable in this terminal/Maven runner.");
            formatter.printInfo(
                    "Run K2639217_AdminSetup from an interactive system terminal with masked input support.");
            return 1;
        }

        try {
            String username = readValidUsername(input, formatter);
            String email = readValidEmail(input, formatter);
            String password = readStrongPassword(input, formatter, console);
            String confirm = readMatchingPassword(input, formatter, console, password);

            formatter.printSectionHeader("ADMINISTRATOR ACCOUNT REVIEW");
            out.println("Username: " + username);
            out.println("Email:    " + email);
            out.println("Role:     ADMIN");
            out.println("----------------------------------------");

            if (!input.readConfirmation("Create this administrator account?")) {
                formatter.printInfo("Administrator setup cancelled.");
                return 1;
            }

            K2639217_Administrator created = authService.initializeFirstAdministrator(
                    username, email, password, confirm);
            formatter.printSuccess(
                    "First administrator initialized successfully (Admin ID: " + created.getId()
                    + ", Username: " + created.getUsername() + ").");
            return 0;
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Administrator setup cancelled.");
            return 1;
        } catch (IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
            return 1;
        } catch (SQLException ex) {
            formatter.printError("Database error during administrator setup: " + ex.getMessage());
            return 1;
        }
    }

    private String readValidUsername(K2639217_CliInput input, K2639217_CliFormatter formatter) {
        while (true) {
            String raw = input.readRequiredText("Administrator Username (3-50 chars, 'b' to cancel): ", 1, 50);
            if ("b".equalsIgnoreCase(raw) || "back".equalsIgnoreCase(raw)) {
                throw new K2639217_CliInput.BackNavigationException();
            }
            if (K2639217_AuthService.isValidAdminUsername(raw)) {
                return raw.trim();
            }
            formatter.printError("Use 3-50 characters starting with a letter/digit (letters, digits, ., _, -).");
        }
    }

    private String readValidEmail(K2639217_CliInput input, K2639217_CliFormatter formatter) {
        while (true) {
            String raw = input.readRequiredText("Administrator Email ('b' to cancel): ", 3, 254);
            if ("b".equalsIgnoreCase(raw) || "back".equalsIgnoreCase(raw)) {
                throw new K2639217_CliInput.BackNavigationException();
            }
            if (K2639217_AuthService.isValidEmail(raw)) {
                return raw.trim().toLowerCase();
            }
            formatter.printError("Please enter a valid email address.");
        }
    }

    private String readStrongPassword(K2639217_CliInput input, K2639217_CliFormatter formatter, Console console) {
        while (true) {
            String pwd = readSecretLine(input, console, "Password (8-72 bytes, upper/lower/digit/special): ");
            if (K2639217_AuthService.isValidPassword(pwd)) {
                return pwd;
            }
            formatter.printError(
                    "Password must be 8-72 UTF-8 bytes and include uppercase, lowercase, digit, and special character.");
        }
    }

    private String readMatchingPassword(K2639217_CliInput input, K2639217_CliFormatter formatter,
                                        Console console, String expected) {
        while (true) {
            String confirm = readSecretLine(input, console, "Confirm Password: ");
            if (expected.equals(confirm)) {
                return confirm;
            }
            formatter.printError("Passwords do not match. Please try again.");
        }
    }

    private String readSecretLine(K2639217_CliInput input, Console console, String prompt) {
        if (console != null) {
            char[] chars = console.readPassword("%s", prompt);
            if (chars == null) {
                throw new K2639217_CliInput.EndOfInputException("Input stream ended unexpectedly.");
            }
            return new String(chars);
        }
        out.println("[WARNING] Terminal masking is unavailable (test fallback active); typed characters will be visible.");
        return input.readRawLine(prompt);
    }
}
