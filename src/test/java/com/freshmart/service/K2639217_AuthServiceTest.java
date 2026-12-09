package com.freshmart.service;

import static org.junit.jupiter.api.Assertions.*;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Role;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.session.K2639217_SessionManager;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

@DisplayName("AG03.2 AuthService & Customer Profile Recovery Tests")
class K2639217_AuthServiceTest {

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_UserRepository userRepo;
    private K2639217_CustomerRepository customerRepo;
    private K2639217_AuthService authService;

    @BeforeEach
    void setUp() throws SQLException {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        connection = new K2639217_DatabaseConnection(config).getConnection();
        connection.setAutoCommit(false);

        sessionManager = new K2639217_SessionManager();
        userRepo = new K2639217_UserRepository();
        customerRepo = new K2639217_CustomerRepository();
        authService = new K2639217_AuthService(userRepo, customerRepo, sessionManager);
    }

    @AfterEach
    void tearDown() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            try {
                connection.rollback();
            } finally {
                connection.close();
            }
        }
    }

    @Test
    @DisplayName("Administrator login succeeds with username and sets ADMIN session")
    void testAdministratorLogin() throws SQLException {
        String adminUser = "ag032_admin_test";
        String hash = BCrypt.hashpw("Admin@1234", BCrypt.gensalt(12));
        try (PreparedStatement stmt = connection.prepareStatement(
                "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, 'ADMIN')",
                Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, adminUser);
            stmt.setString(2, "ag032.admin@example.com");
            stmt.setString(3, hash);
            stmt.executeUpdate();
        }

        K2639217_Administrator admin = authService.loginAdministrator(connection, adminUser, "Admin@1234");
        assertNotNull(admin);
        assertTrue(sessionManager.isAdministrator());
        assertEquals(K2639217_Role.ADMIN, sessionManager.getRole());

        assertNull(authService.loginAdministrator(connection, adminUser, "WrongPass@1"));
        assertNull(authService.loginCustomer(connection, "ag032.admin@example.com", "Admin@1234"));

        authService.logout();
        assertTrue(sessionManager.isGuest());
        assertEquals(0L, sessionManager.getUserId());
    }

    @Test
    @DisplayName("Customer registration validation, duplicate rejection, and email login")
    void testCustomerRegistrationAndLogin() throws SQLException {
        // Weak password / 73-byte password / bad NIC rejected
        assertNull(authService.registerCustomer(connection, "200011223344", "Nimal Perera",
                "0771234567", "Colombo 03", "nimal.ag032@example.com", "weak", "weak"));
        String over72 = "A1!aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
        assertNull(authService.registerCustomer(connection, "200011223344", "Nimal Perera",
                "0771234567", "Colombo 03", "nimal.ag032@example.com", over72, over72));
        assertNull(authService.registerCustomer(connection, "BADNIC", "Nimal Perera",
                "0771234567", "Colombo 03", "nimal.ag032@example.com", "Strong@123", "Strong@123"));

        K2639217_Customer created = authService.registerCustomer(
                connection, "991234567v", "Nimal Perera", "0771234567",
                "45 Galle Road, Colombo", "Nimal.AG032@Example.com", "Strong@123", "Strong@123");
        assertNotNull(created);
        assertEquals("991234567V", created.getNic());
        assertEquals("+94771234567", created.getContactNumber());
        assertEquals("nimal.ag032@example.com", created.getEmail());

        // Duplicate email or NIC rejected
        assertNull(authService.registerCustomer(connection, "200055667788", "Other User",
                "0779876543", "Kandy", "nimal.ag032@example.com", "Strong@123", "Strong@123"));
        assertNull(authService.registerCustomer(connection, "991234567V", "Other User",
                "0779876543", "Kandy", "other.ag032@example.com", "Strong@123", "Strong@123"));

        // Customer login by email
        K2639217_Customer loggedIn = authService.loginCustomer(connection, "nimal.ag032@example.com", "Strong@123");
        assertNotNull(loggedIn);
        assertTrue(sessionManager.isCustomer());
        assertEquals(created.getCustomerId(), sessionManager.getCustomerId());
        assertNull(authService.loginCustomer(connection, "nimal.ag032@example.com", "Wrong@123"));
    }

    @Test
    @DisplayName("Customer profile ownership, password verification for NIC/email changes, and changePassword")
    void testProfileOwnershipAndPasswordChange() throws SQLException {
        // Guest cannot access profile
        assertThrows(SecurityException.class, () -> authService.getOwnProfile(connection));

        K2639217_Customer created = authService.registerCustomer(
                connection, "200012345678", "Kamal Silva", "0772223334",
                "10 Lake Road", "kamal.ag032@example.com", "Kamal@123", "Kamal@123");
        assertNotNull(created);
        assertNotNull(authService.loginCustomer(connection, "kamal.ag032@example.com", "Kamal@123"));

        // Updating non-sensitive fields works without password
        K2639217_Customer updated = authService.updateOwnProfile(
                connection, "Kamal Perera", "0772223335", "20 Lake Road",
                "200012345678", "kamal.ag032@example.com", null);
        assertEquals("Kamal Perera", updated.getFullName());
        assertEquals("+94772223335", updated.getContactNumber());
        assertEquals("Kamal Perera", sessionManager.getCurrentCustomer().getFullName());

        // Changing NIC or email without valid current password throws SecurityException
        assertThrows(SecurityException.class, () -> authService.updateOwnProfile(
                connection, "Kamal Perera", "0772223335", "20 Lake Road",
                "200087654321", "kamal.ag032@example.com", "Wrong@123"));

        // Changing NIC & email with valid current password succeeds and refreshes session
        K2639217_Customer sensitiveUpdated = authService.updateOwnProfile(
                connection, "Kamal Perera", "0772223335", "20 Lake Road",
                "200087654321", "kamal.new@example.com", "Kamal@123");
        assertEquals("200087654321", sensitiveUpdated.getNic());
        assertEquals("kamal.new@example.com", sensitiveUpdated.getEmail());

        // Change password and verify
        assertTrue(authService.changePassword(connection, created.getUserId(),
                "Kamal@123", "NewPass@456", "NewPass@456"));
        assertNull(authService.loginCustomer(connection, "kamal.new@example.com", "Kamal@123"));
        assertNotNull(authService.loginCustomer(connection, "kamal.new@example.com", "NewPass@456"));
    }

    @Test
    @DisplayName("Service-owned registration rolls back on repository failure")
    void testServiceOwnedTransactionRollback() throws SQLException {
        AtomicBoolean rolledBack = new AtomicBoolean(false);
        AtomicBoolean committed = new AtomicBoolean(false);
        AtomicBoolean closed = new AtomicBoolean(false);

        Connection proxyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "setAutoCommit": return null;
                        case "commit": committed.set(true); return null;
                        case "rollback": rolledBack.set(true); return null;
                        case "close": closed.set(true); return null;
                        default: return null;
                    }
                });

        K2639217_DatabaseConfig cfg = new K2639217_DatabaseConfig();
        cfg.load();
        K2639217_DatabaseConnection stubFactory = new K2639217_DatabaseConnection(cfg) {
            @Override
            public Connection getConnection() {
                return proxyConn;
            }
        };

        K2639217_UserRepository failingRepo = new K2639217_UserRepository() {
            @Override
            public boolean isEmailExists(Connection c, String e) { return false; }

            @Override
            public void createUserAndCustomer(Connection c, K2639217_Customer cust) throws SQLException {
                throw new SQLException("Simulated insert failure");
            }
        };
        K2639217_CustomerRepository stubCustomerRepo = new K2639217_CustomerRepository() {
            @Override
            public boolean isNicExists(Connection c, String nic) { return false; }
        };

        K2639217_AuthService svc = new K2639217_AuthService(failingRepo, stubCustomerRepo, sessionManager, stubFactory);
        assertThrows(SQLException.class, () -> svc.registerCustomer(
                "200012345678", "Test User", "0771234567", "Colombo",
                "rollback@example.com", "Strong@123", "Strong@123"));
        assertTrue(rolledBack.get());
        assertFalse(committed.get());
        assertTrue(closed.get());
    }

    @Test
    @DisplayName("Empty credentials, invalid registration fields, and cross-customer ownership rejection")
    void testEdgeValidationsAndCrossCustomerOwnership() throws SQLException {
        assertNull(authService.loginAdministrator(connection, "", "Admin@1234"));
        assertNull(authService.loginCustomer(connection, " ", "Strong@123"));

        // Invalid contact, email, password mismatch
        assertNull(authService.registerCustomer(connection, "200011223344", "Nimal Perera",
                "12345", "Colombo", "nimal@example.com", "Strong@123", "Strong@123"));
        assertNull(authService.registerCustomer(connection, "200011223344", "Nimal Perera",
                "0771234567", "Colombo", "invalid-email", "Strong@123", "Strong@123"));
        assertNull(authService.registerCustomer(connection, "200011223344", "Nimal Perera",
                "0771234567", "Colombo", "nimal@example.com", "Strong@123", "Mismatch@123"));

        K2639217_Customer custA = authService.registerCustomer(
                connection, "200011223344", "Customer One", "0771112223",
                "Address A", "custa.ag034@example.com", "Strong@123", "Strong@123");
        K2639217_Customer custB = authService.registerCustomer(
                connection, "200055667788", "Customer Two", "0774445556",
                "Address B", "custb.ag034@example.com", "Strong@123", "Strong@123");
        assertNotNull(custA);
        assertNotNull(custB);

        assertNotNull(authService.loginCustomer(connection, "custa.ag034@example.com", "Strong@123"));
        assertThrows(SecurityException.class,
                () -> sessionManager.requireCustomerOwnership(custB.getCustomerId()));
        assertThrows(SecurityException.class,
                () -> authService.changePassword(connection, custB.getUserId(),
                        "Strong@123", "NewPass@123", "NewPass@123"));
    }
}
