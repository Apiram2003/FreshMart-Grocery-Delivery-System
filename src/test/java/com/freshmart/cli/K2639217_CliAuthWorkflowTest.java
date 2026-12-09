package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_BillingService;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_CategoryBasedBillingStrategy;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CLI02 automated workflow tests covering terminal Sign In, Registration,
 * Administrator/Customer/Guest menus, Profile management, Change Password,
 * Logout, RBAC restrictions, EOF handling, and rollback-safe DB verification.
 */
class K2639217_CliAuthWorkflowTest {

    /**
     * In-memory AuthService test double for deterministic CLI workflow testing
     * without mutating freshmart_db.
     */
    private static class StubAuthService extends K2639217_AuthService {
        private final Map<String, K2639217_Administrator> admins = new HashMap<>();
        private final Map<String, K2639217_Customer> customers = new HashMap<>();
        private final Map<Long, String> passwords = new HashMap<>();
        private boolean duplicateOnRegister = false;
        private long nextUserId = 100L;
        private long nextCustomerId = 200L;

        StubAuthService(K2639217_SessionManager sessionManager) {
            super(new K2639217_UserRepository(), new K2639217_CustomerRepository(), sessionManager);
            K2639217_Administrator admin = new K2639217_Administrator(10L, "admin@freshmart.lk", "admin_cli");
            admins.put("admin_cli", admin);
            passwords.put(10L, "Admin@1234");

            K2639217_Customer cust = new K2639217_Customer(
                    20L, 30L, "alice@freshmart.lk", "alice@freshmart.lk",
                    "199912345678", "Alice Perera", "+94771234567", "12 Galle Road, Colombo");
            customers.put("alice@freshmart.lk", cust);
            passwords.put(20L, "Alice@1234");
        }

        @Override
        public K2639217_Administrator loginAdministrator(String username, String plainTextPassword) {
            if (username == null || plainTextPassword == null) {
                return null;
            }
            K2639217_Administrator admin = admins.get(username.trim());
            if (admin != null && plainTextPassword.equals(passwords.get(admin.getId()))) {
                getSessionManager().loginAsAdministrator(admin);
                return admin;
            }
            return null;
        }

        @Override
        public K2639217_Customer loginCustomer(String email, String plainTextPassword) {
            if (email == null || plainTextPassword == null) {
                return null;
            }
            K2639217_Customer customer = customers.get(email.trim().toLowerCase());
            if (customer != null && plainTextPassword.equals(passwords.get(customer.getUserId()))) {
                getSessionManager().loginAsCustomer(customer);
                return customer;
            }
            return null;
        }

        @Override
        public K2639217_Customer registerCustomer(String nic, String fullName, String contactNumber,
                                                  String defaultDeliveryAddress, String email,
                                                  String plainTextPassword, String confirmPassword) {
            if (duplicateOnRegister || customers.containsKey(email.toLowerCase())) {
                return null;
            }
            long uid = nextUserId++;
            long cid = nextCustomerId++;
            K2639217_Customer created = new K2639217_Customer(
                    uid, cid, email.toLowerCase(), email.toLowerCase(),
                    nic, fullName, contactNumber, defaultDeliveryAddress);
            customers.put(created.getEmail(), created);
            passwords.put(uid, plainTextPassword);
            return created;
        }

        @Override
        public K2639217_Customer getOwnProfile() {
            getSessionManager().requireCustomer();
            return getSessionManager().getCurrentCustomer();
        }

        @Override
        public K2639217_Customer updateOwnProfile(String fullName, String contactNumber,
                                                  String defaultDeliveryAddress, String nic,
                                                  String email, String currentPassword) {
            getSessionManager().requireCustomer();
            K2639217_Customer existing = getSessionManager().getCurrentCustomer();
            boolean sensitive = !nic.equalsIgnoreCase(existing.getNic())
                    || !email.equalsIgnoreCase(existing.getEmail());
            if (sensitive && !passwords.get(existing.getUserId()).equals(currentPassword)) {
                throw new SecurityException("Current password confirmation is required to change NIC or email.");
            }
            String oldEmail = existing.getEmail();
            K2639217_Customer updated = new K2639217_Customer(
                    existing.getUserId(), existing.getCustomerId(), email.toLowerCase(), email.toLowerCase(),
                    nic, fullName, contactNumber, defaultDeliveryAddress);
            customers.remove(oldEmail);
            customers.put(updated.getEmail(), updated);
            getSessionManager().refreshCustomer(updated);
            return updated;
        }

        @Override
        public boolean changePassword(long userId, String currentPassword,
                                      String newPassword, String confirmNewPassword) {
            if (getSessionManager().isGuest() || getSessionManager().getUserId() != userId) {
                throw new SecurityException("Unauthorized password change attempt.");
            }
            if (!passwords.get(userId).equals(currentPassword)
                    || !newPassword.equals(confirmNewPassword)
                    || !isValidPassword(newPassword)) {
                return false;
            }
            passwords.put(userId, newPassword);
            return true;
        }
    }

    /**
     * Stub CartService tracking guest items and verifying guest-to-customer transfer.
     */
    private static class StubCartService extends K2639217_CartService {
        private boolean hasGuest = false;
        private boolean transferred = false;

        StubCartService(K2639217_SessionManager sessionManager) {
            super(new K2639217_CartRepository(),
                    new K2639217_ProductRepository(),
                    sessionManager,
                    () -> null,
                    new K2639217_BillingService(
                            new K2639217_CategoryBasedBillingStrategy(),
                            new K2639217_CategoryRepository(),
                            () -> null));
        }

        void seedGuestItem() {
            hasGuest = true;
        }

        boolean wasTransferred() {
            return transferred;
        }

        @Override
        public boolean hasGuestItems() {
            return hasGuest;
        }

        @Override
        public K2639217_Cart transferGuestCartToCustomer() {
            transferred = true;
            hasGuest = false;
            return new K2639217_Cart();
        }

        @Override
        public void clearGuestCart() {
            hasGuest = false;
        }
    }

    private String runCli(String script, K2639217_SessionManager session,
                          K2639217_AuthService auth, K2639217_CartService cart) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        K2639217_CliApplication app = new K2639217_CliApplication(
                new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(out, true, StandardCharsets.UTF_8),
                session, auth, cart);
        app.run();
        return out.toString(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("Administrator sign-in, menu routing, invalid menu input, change password, and logout")
    void testAdminLoginMenuPasswordChangeAndLogout() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        StubAuthService auth = new StubAuthService(session);
        StubCartService cart = new StubCartService(session);

        // 1 -> Sign In as admin_cli -> invalid option 99 -> 2 (Product Management pending)
        // -> 7 (Change Password) -> 0 (Logout -> confirm y) -> 0 (Exit)
        String script = String.join("\n",
                "1", "admin_cli", "Admin@1234",
                "99", "2",
                "7", "Admin@1234", "NewAdmin@567", "NewAdmin@567", "y",
                "0", "y",
                "0") + "\n";

        String output = runCli(script, session, auth, cart);
        assertTrue(output.contains("Welcome, Administrator admin_cli!"));
        assertTrue(output.contains("ADMINISTRATOR MENU"));
        assertTrue(output.contains("Signed in as: admin_cli (Admin ID: 10)"));
        assertTrue(output.contains("Please enter a number between 0 and 7."));
        assertTrue(output.contains("Product Management will be connected in CLI03."));
        assertTrue(output.contains("Password changed successfully."));
        assertTrue(output.contains("You have been logged out."));
        assertFalse(output.contains("Admin@1234"));
        assertFalse(output.contains("NewAdmin@567"));
        assertTrue(session.isGuest());
    }

    @Test
    @DisplayName("Customer sign-in, menu routing, profile view/update, sensitive password confirmation, and logout")
    void testCustomerLoginProfileAndLogout() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        StubAuthService auth = new StubAuthService(session);
        StubCartService cart = new StubCartService(session);

        // Sign In as Alice -> My Profile -> View Profile -> Update Profile (change NIC -> wrong pw fails, then valid pw) -> Back -> Logout -> Exit
        String script = String.join("\n",
                "1", "alice@freshmart.lk", "Alice@1234",
                "8", "1",
                "2", "", "", "", "199912345679", "", "WrongPw1!", "y",
                "2", "Alice Silva", "0779998888", "45 Kandy Road", "199912345679", "alice.silva@freshmart.lk", "Alice@1234", "y",
                "0",
                "0", "y",
                "0") + "\n";

        String output = runCli(script, session, auth, cart);
        assertTrue(output.contains("CUSTOMER MENU"));
        assertTrue(output.contains("Signed in as: Alice Perera (Customer ID: 30)"));
        assertTrue(output.contains("Customer ID:      30"));
        assertTrue(output.contains("Current password confirmation is required to change NIC or email."));
        assertTrue(output.contains("Profile updated successfully."));
        assertTrue(output.contains("Alice Silva"));
        assertTrue(output.contains("+94779998888"));
        assertTrue(session.isGuest());
    }

    @Test
    @DisplayName("Invalid login, empty input, and login cancellation do not reveal account existence")
    void testInvalidEmptyAndCancelledLogin() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        StubAuthService auth = new StubAuthService(session);
        StubCartService cart = new StubCartService(session);

        String script = String.join("\n",
                "1", "", "unknown@freshmart.lk", "Wrong@123",
                "1", "alice@freshmart.lk", "",
                "1", "b",
                "0") + "\n";

        String output = runCli(script, session, auth, cart);
        assertTrue(output.contains("Input must be between 1 and 254 characters."));
        assertTrue(output.contains("Invalid credentials. Please check your username/email and password."));
        assertTrue(output.contains("Password is required."));
        assertTrue(output.contains("Sign In cancelled."));
        assertTrue(session.isGuest());
    }

    @Test
    @DisplayName("Customer registration validation, cancellation, duplicate rejection, and success review")
    void testCustomerRegistrationWorkflows() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        StubAuthService auth = new StubAuthService(session);
        StubCartService cart = new StubCartService(session);

        // Case 1: Invalid inputs then cancel at review ('n')
        String cancelScript = String.join("\n",
                "2",
                "badnic1234", "991234567V",
                "1", "Nimal Fernando",
                "0112345678", "0771112222",
                "10 Temple Road",
                "bademail", "nimal@freshmart.lk",
                "weak", "Nimal@1234",
                "Mismatch@1", "Nimal@1234",
                "n",
                "0") + "\n";
        String cancelOut = runCli(cancelScript, session, auth, cart);
        assertTrue(cancelOut.contains("Invalid NIC format"));
        assertTrue(cancelOut.contains("Invalid Sri Lankan mobile number"));
        assertTrue(cancelOut.contains("Invalid email address format"));
        assertTrue(cancelOut.contains("Password must be 8-72 bytes"));
        assertTrue(cancelOut.contains("Passwords do not match"));
        assertTrue(cancelOut.contains("REGISTRATION REVIEW"));
        assertFalse(cancelOut.contains("Nimal@1234"));
        assertTrue(cancelOut.contains("Registration cancelled."));

        // Case 2: Duplicate email/NIC rejection
        auth.duplicateOnRegister = true;
        String dupScript = String.join("\n",
                "2", "991234567V", "Nimal Fernando", "0771112222", "10 Temple Road",
                "alice@freshmart.lk", "Nimal@1234", "Nimal@1234", "y",
                "0") + "\n";
        String dupOut = runCli(dupScript, session, auth, cart);
        assertTrue(dupOut.contains("Registration failed. Email or NIC may already be registered."));

        // Case 3: Successful registration
        auth.duplicateOnRegister = false;
        String okScript = String.join("\n",
                "2", "991234567V", "Nimal Fernando", "0771112222", "10 Temple Road",
                "nimal@freshmart.lk", "Nimal@1234", "Nimal@1234", "y",
                "0") + "\n";
        String okOut = runCli(okScript, session, auth, cart);
        assertTrue(okOut.contains("Account registered successfully!"));
    }

    @Test
    @DisplayName("Guest menu, failed sign-in preserves guest cart, successful sign-in transfers cart, and guest exit clears cart")
    void testGuestWorkflowAndCartTransfer() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        StubAuthService auth = new StubAuthService(session);
        StubCartService cart = new StubCartService(session);
        cart.seedGuestItem();

        // Enter guest -> failed sign-in keeps guest cart -> exit guest mode clears cart
        String exitScript = String.join("\n",
                "3",
                "5", "alice@freshmart.lk", "Wrong@999",
                "0", "y",
                "0") + "\n";
        String exitOut = runCli(exitScript, session, auth, cart);
        assertTrue(exitOut.contains("GUEST MENU"));
        assertTrue(exitOut.contains("Exited guest mode."));
        assertFalse(cart.hasGuestItems());

        // Enter guest with item -> sign in as customer -> transfers cart and routes to Customer Menu
        cart.seedGuestItem();
        String transferScript = String.join("\n",
                "3",
                "5", "alice@freshmart.lk", "Alice@1234",
                "0", "y",
                "0") + "\n";
        String transferOut = runCli(transferScript, session, auth, cart);
        assertTrue(transferOut.contains("Your guest cart items have been transferred to your account."));
        assertTrue(transferOut.contains("CUSTOMER MENU"));
        assertTrue(cart.wasTransferred());
    }

    @Test
    @DisplayName("Role-based access restrictions and graceful EOF handling")
    void testRbacRestrictionsAndEofHandling() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        StubAuthService auth = new StubAuthService(session);
        StubCartService cart = new StubCartService(session);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliInput cliInput = new K2639217_CliInput(
                new ByteArrayInputStream(new byte[0]), ps, false);
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(ps, false);
        K2639217_CliAuthHandler handler = new K2639217_CliAuthHandler(cliInput, fmt, ps, auth, cart, session);

        // Guest cannot access customer profile or change password
        handler.manageCustomerProfile();
        handler.changePassword();
        String restrictedOut = out.toString(StandardCharsets.UTF_8);
        assertTrue(restrictedOut.contains("Customer authentication is required to access profile."));
        assertTrue(restrictedOut.contains("Authentication is required to change password."));

        // Unexpected EOF during menu exits cleanly and clears session
        String eofOut = runCli("3\n", session, auth, cart);
        assertTrue(eofOut.contains("Input stream ended. Exiting FreshMart CLI."));
        assertTrue(session.isGuest());
    }

    @Test
    @DisplayName("Rollback-safe database integration check for AuthService registration, login, profile, and password")
    void testRollbackSafeDatabaseAuthIntegration() throws Exception {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);
        K2639217_SessionManager session = new K2639217_SessionManager();
        K2639217_AuthService auth = new K2639217_AuthService(
                new K2639217_UserRepository(), new K2639217_CustomerRepository(), session, dbConn);

        try (Connection conn = dbConn.getConnection()) {
            conn.setAutoCommit(false);
            try {
                String email = "cli02.rollback." + System.nanoTime() + "@freshmart.lk";
                K2639217_Customer created = auth.registerCustomer(
                        conn, "981234567V", "CLI Rollback Test", "0771234567",
                        "123 Main Street, Colombo", email, "CliTest@123", "CliTest@123");
                assertNotNull(created);

                K2639217_Customer loggedIn = auth.loginCustomer(conn, email, "CliTest@123");
                assertNotNull(loggedIn);
                assertEquals(created.getCustomerId(), loggedIn.getCustomerId());

                K2639217_Customer profile = auth.getOwnProfile(conn);
                assertEquals("CLI Rollback Test", profile.getFullName());

                K2639217_Customer updated = auth.updateOwnProfile(
                        conn, "CLI Rollback Updated", "0777654321", "456 New Street",
                        "981234567V", email, null);
                assertEquals("CLI Rollback Updated", updated.getFullName());

                assertTrue(auth.changePassword(conn, loggedIn.getUserId(), "CliTest@123", "CliNew@456", "CliNew@456"));
                assertNotNull(auth.loginCustomer(conn, email, "CliNew@456"));
                auth.logout();
                assertTrue(session.isGuest());
            } finally {
                conn.rollback();
            }
        }
    }
}
