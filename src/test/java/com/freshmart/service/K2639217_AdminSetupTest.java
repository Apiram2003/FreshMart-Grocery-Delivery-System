package com.freshmart.service;

import com.freshmart.cli.K2639217_AdminSetup;
import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Role;
import com.freshmart.model.K2639217_User;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Isolated and live-refusal tests for S01.1 secure first-administrator initialization.
 */
@DisplayName("S01.1 Secure Administrator Setup Tests")
class K2639217_AdminSetupTest {

    private FakeUserRepository userRepo;
    private TrackingConnectionFactory connFactory;
    private K2639217_SessionManager sessionManager;
    private K2639217_AuthService authService;

    @BeforeEach
    void setUp() {
        userRepo = new FakeUserRepository();
        connFactory = new TrackingConnectionFactory();
        sessionManager = new K2639217_SessionManager();
        authService = new K2639217_AuthService(
                userRepo, new K2639217_CustomerRepository(), sessionManager, connFactory);
    }

    @Test
    @DisplayName("First administrator initialization succeeds with ADMIN role, BCrypt hash, lock release, and login")
    void testFirstAdminInitializationAndLogin() throws SQLException {
        K2639217_Administrator created = authService.initializeFirstAdministrator(
                "fresh_admin", "Admin.Fresh@example.com", "Admin@2026!", "Admin@2026!");

        assertNotNull(created);
        assertTrue(created.getId() > 0);
        assertEquals("fresh_admin", created.getUsername());
        assertEquals("admin.fresh@example.com", created.getEmail());
        assertEquals(K2639217_Role.ADMIN, created.getRole());
        assertNotNull(created.getPasswordHash());
        assertTrue(created.getPasswordHash().startsWith("$2"));
        assertTrue(BCrypt.checkpw("Admin@2026!", created.getPasswordHash()));

        assertTrue(connFactory.committed);
        assertFalse(connFactory.rolledBack);
        assertTrue(userRepo.lockAcquired);
        assertTrue(userRepo.lockReleased);
        assertNotNull(userRepo.lastLockName);
        assertTrue(userRepo.lastLockName.startsWith("freshmart_admin_init_freshmart_test_"));
        assertTrue(userRepo.lastLockName.length() <= 64);

        K2639217_Administrator loggedIn = authService.loginAdministrator("fresh_admin", "Admin@2026!");
        assertNotNull(loggedIn);
        assertEquals("fresh_admin", loggedIn.getUsername());
        assertTrue(sessionManager.isAdministrator());
    }

    @Test
    @DisplayName("Rejects initialization when an administrator already exists (isolated + live freshmart_db)")
    void testRejectsWhenAdministratorAlreadyExists() throws SQLException {
        authService.initializeFirstAdministrator(
                "first_admin", "first@example.com", "Admin@2026!", "Admin@2026!");
        userRepo.lockReleased = false;

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                authService.initializeFirstAdministrator(
                        "second_admin", "second@example.com", "Admin@2026!", "Admin@2026!"));
        assertTrue(ex.getMessage().contains("already exists"));
        assertTrue(connFactory.rolledBack);
        assertTrue(userRepo.lockReleased);

        // Live freshmart_db check: must refuse without modifying existing administrator
        K2639217_DatabaseConfig cfg = new K2639217_DatabaseConfig();
        cfg.load();
        K2639217_DatabaseConnection liveConn = new K2639217_DatabaseConnection(cfg);
        K2639217_AuthService liveAuth = new K2639217_AuthService(
                new K2639217_UserRepository(), new K2639217_CustomerRepository(),
                new K2639217_SessionManager(), liveConn);
        assertTrue(liveAuth.hasAdministrator());
        assertThrows(IllegalStateException.class, () ->
                liveAuth.initializeFirstAdministrator(
                        "extra_admin", "extra@example.com", "Admin@2026!", "Admin@2026!"));
    }

    @Test
    @DisplayName("Rejects empty/invalid username, invalid email, weak/oversized password, and mismatch")
    void testInputValidationRejections() {
        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator("", "a@example.com", "Admin@2026!", "Admin@2026!"));
        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator("ab", "a@example.com", "Admin@2026!", "Admin@2026!"));
        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator("bad user!", "a@example.com", "Admin@2026!", "Admin@2026!"));
        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator("valid_adm", "invalid-email", "Admin@2026!", "Admin@2026!"));
        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator("valid_adm", "a@example.com", "weak", "weak"));

        String over72 = "A1@" + "a".repeat(72);
        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator("valid_adm", "a@example.com", over72, over72));

        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator("valid_adm", "a@example.com", "Admin@2026!", "Other@2026!"));
    }

    @Test
    @DisplayName("Rejects duplicate username or email when no admin exists yet")
    void testDuplicateUsernameAndEmailRejected() {
        K2639217_User existingCustomer = new com.freshmart.model.K2639217_Customer();
        existingCustomer.setId(99L);
        existingCustomer.setUsername("taken_user");
        existingCustomer.setEmail("taken@example.com");
        existingCustomer.setRole(K2639217_Role.CUSTOMER);
        userRepo.seed(existingCustomer);

        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator(
                        "taken_user", "new@example.com", "Admin@2026!", "Admin@2026!"));
        assertTrue(userRepo.lockReleased);

        userRepo.lockReleased = false;
        assertThrows(IllegalArgumentException.class, () ->
                authService.initializeFirstAdministrator(
                        "new_admin", "taken@example.com", "Admin@2026!", "Admin@2026!"));
        assertTrue(userRepo.lockReleased);
    }

    @Test
    @DisplayName("Handles connection failure, lock failure, and rollback with lock release")
    void testConnectionFailureLockFailureAndRollback() {
        connFactory.failOnConnect = true;
        assertThrows(SQLException.class, () ->
                authService.initializeFirstAdministrator(
                        "adm1", "adm1@example.com", "Admin@2026!", "Admin@2026!"));
        connFactory.failOnConnect = false;

        userRepo.failLock = true;
        assertThrows(IllegalStateException.class, () ->
                authService.initializeFirstAdministrator(
                        "adm1", "adm1@example.com", "Admin@2026!", "Admin@2026!"));
        userRepo.failLock = false;

        userRepo.failInsert = true;
        assertThrows(SQLException.class, () ->
                authService.initializeFirstAdministrator(
                        "adm1", "adm1@example.com", "Admin@2026!", "Admin@2026!"));
        assertTrue(connFactory.rolledBack);
        assertFalse(connFactory.committed);
        assertTrue(userRepo.lockReleased);
        assertFalse(userRepo.hasAnyAdmin());
    }

    @Test
    @DisplayName("Rejects caller-owned uncommitted transaction so lock cannot be released before commit")
    void testRejectsCallerOwnedUncommittedTransaction() throws SQLException {
        try (Connection conn = connFactory.getConnection()) {
            conn.setAutoCommit(false);
            IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                    authService.initializeFirstAdministrator(
                            conn, "adm1", "adm1@example.com", "Admin@2026!", "Admin@2026!"));
            assertTrue(ex.getMessage().contains("Caller-owned uncommitted transactions"));
            assertFalse(userRepo.lockAcquired);
            assertFalse(userRepo.hasAnyAdmin());
        }
    }

    @Test
    @DisplayName("Produces identical lock names for equivalent localhost and 127.0.0.1 JDBC URLs")
    void testNamedLockIdentityConsistencyAcrossEquivalentUrls() throws SQLException {
        Connection cLocal = mockConnectionWithCatalogAndUrl(
                "freshmart_installation_test", "jdbc:mariadb://localhost:3306/freshmart_installation_test");
        Connection cLoopback = mockConnectionWithCatalogAndUrl(
                "freshmart_installation_test", "jdbc:mariadb://127.0.0.1:3306/freshmart_installation_test");
        Connection cDefaultPortQuery = mockConnectionWithCatalogAndUrl(
                "freshmart_installation_test", "jdbc:mariadb://127.0.0.1/freshmart_installation_test?useSSL=false");
        Connection cOtherDb = mockConnectionWithCatalogAndUrl(
                "freshmart_db", "jdbc:mariadb://127.0.0.1:3306/freshmart_db");

        String lockLocal = K2639217_AuthService.buildAdminSetupLockName(cLocal);
        String lockLoopback = K2639217_AuthService.buildAdminSetupLockName(cLoopback);
        String lockQuery = K2639217_AuthService.buildAdminSetupLockName(cDefaultPortQuery);
        String lockOtherDb = K2639217_AuthService.buildAdminSetupLockName(cOtherDb);

        assertEquals(lockLocal, lockLoopback);
        assertEquals(lockLocal, lockQuery);
        assertNotEquals(lockLocal, lockOtherDb);
        assertTrue(lockLocal.length() <= 64);
    }

    @Test
    @DisplayName("CLI AdminSetup rejects invalid inputs, retries cleanly, and creates no admin on cancellation")
    void testCliValidationRetriesAndCancellation() {
        // Invalid username -> valid -> invalid email -> valid -> weak pwd -> valid -> mismatch -> match -> cancel 'n'
        String cancelScript = String.join("\n",
                "ab",
                "valid_adm",
                "not-an-email",
                "valid.adm@example.com",
                "weak",
                "Admin@2026!",
                "Mismatch@2026!",
                "Admin@2026!",
                "n") + "\n";
        ByteArrayOutputStream outCancel = new ByteArrayOutputStream();
        K2639217_AdminSetup setupCancel = new K2639217_AdminSetup(
                new ByteArrayInputStream(cancelScript.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(outCancel, true, StandardCharsets.UTF_8),
                null, authService, true);
        assertEquals(1, setupCancel.run());
        String textCancel = outCancel.toString(StandardCharsets.UTF_8);
        assertTrue(textCancel.contains("Use 3-50 characters"));
        assertTrue(textCancel.contains("Please enter a valid email address."));
        assertTrue(textCancel.contains("Password must be 8-72 UTF-8 bytes"));
        assertTrue(textCancel.contains("Passwords do not match."));
        assertTrue(textCancel.contains("Administrator setup cancelled."));
        assertFalse(userRepo.hasAnyAdmin());

        // Back navigation ('b') during email entry also cancels without creating an admin
        String backScript = String.join("\n", "valid_adm", "b") + "\n";
        ByteArrayOutputStream outBack = new ByteArrayOutputStream();
        K2639217_AdminSetup setupBack = new K2639217_AdminSetup(
                new ByteArrayInputStream(backScript.getBytes(StandardCharsets.UTF_8)),
                new PrintStream(outBack, true, StandardCharsets.UTF_8),
                null, authService, true);
        assertEquals(1, setupBack.run());
        assertTrue(outBack.toString(StandardCharsets.UTF_8).contains("Administrator setup cancelled."));
        assertFalse(userRepo.hasAnyAdmin());
    }

    private static Connection mockConnectionWithCatalogAndUrl(String catalog, String url) {
        DatabaseMetaData meta = (DatabaseMetaData) Proxy.newProxyInstance(
                DatabaseMetaData.class.getClassLoader(),
                new Class<?>[]{DatabaseMetaData.class},
                (p, m, a) -> "getURL".equals(m.getName()) ? url : null);
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (p, m, a) -> {
                    if ("getCatalog".equals(m.getName())) {
                        return catalog;
                    }
                    if ("getMetaData".equals(m.getName())) {
                        return meta;
                    }
                    return null;
                });
    }

    @Test
    @DisplayName("CLI AdminSetup initializes on fresh fixture, rejects unmasked by default, and rejects repeat setup")
    void testCliAdminSetupWorkflow() {
        ByteArrayOutputStream out1 = new ByteArrayOutputStream();
        PrintStream ps1 = new PrintStream(out1, true, StandardCharsets.UTF_8);
        K2639217_AdminSetup unmaskedDenied = new K2639217_AdminSetup(
                new ByteArrayInputStream(new byte[0]), ps1, null, authService, false);
        assertEquals(1, unmaskedDenied.run());
        assertTrue(out1.toString(StandardCharsets.UTF_8).contains("System.console"));

        String script = String.join("\n",
                "cli_admin",
                "cli.admin@example.com",
                "Admin@2026!",
                "Admin@2026!",
                "y") + "\n";
        ByteArrayOutputStream out2 = new ByteArrayOutputStream();
        PrintStream ps2 = new PrintStream(out2, true, StandardCharsets.UTF_8);
        K2639217_AdminSetup setup = new K2639217_AdminSetup(
                new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)),
                ps2, null, authService, true);
        assertEquals(0, setup.run());
        String text2 = out2.toString(StandardCharsets.UTF_8);
        assertTrue(text2.contains("First administrator initialized successfully"));
        assertFalse(text2.contains("Admin@2026!"));

        ByteArrayOutputStream out3 = new ByteArrayOutputStream();
        PrintStream ps3 = new PrintStream(out3, true, StandardCharsets.UTF_8);
        K2639217_AdminSetup repeat = new K2639217_AdminSetup(
                new ByteArrayInputStream(new byte[0]), ps3, null, authService, true);
        assertEquals(1, repeat.run());
        assertTrue(out3.toString(StandardCharsets.UTF_8).contains("administrator account already exists"));
    }

    private static class FakeUserRepository extends K2639217_UserRepository {
        private final Map<Long, K2639217_User> byId = new HashMap<>();
        private long seq = 100L;
        boolean failLock = false;
        boolean failInsert = false;
        boolean lockAcquired = false;
        boolean lockReleased = false;
        String lastLockName;

        void seed(K2639217_User u) {
            byId.put(u.getId(), u);
        }

        boolean hasAnyAdmin() {
            return byId.values().stream().anyMatch(u -> u.getRole() == K2639217_Role.ADMIN);
        }

        @Override
        public boolean hasAdministrator(Connection connection) {
            return hasAnyAdmin();
        }

        @Override
        public boolean acquireAdminSetupLock(Connection connection, String lockName, int timeoutSeconds) {
            lastLockName = lockName;
            if (failLock) {
                return false;
            }
            lockAcquired = true;
            return true;
        }

        @Override
        public void releaseAdminSetupLock(Connection connection, String lockName) {
            lockReleased = true;
        }

        @Override
        public boolean isUsernameExists(Connection connection, String username) {
            return byId.values().stream().anyMatch(u -> username.equals(u.getUsername()));
        }

        @Override
        public boolean isEmailExists(Connection connection, String email) {
            return byId.values().stream().anyMatch(u -> u.getEmail() != null && email.equalsIgnoreCase(u.getEmail()));
        }

        @Override
        public K2639217_User findByUsername(Connection connection, String username) {
            return byId.values().stream()
                    .filter(u -> username.equals(u.getUsername()))
                    .findFirst().orElse(null);
        }

        @Override
        public long insertAdministrator(Connection connection, K2639217_Administrator admin) throws SQLException {
            if (failInsert) {
                throw new SQLException("Simulated insert failure");
            }
            long id = ++seq;
            admin.setId(id);
            admin.setRole(K2639217_Role.ADMIN);
            byId.put(id, admin);
            return id;
        }
    }

    private static class TrackingConnectionFactory extends K2639217_DatabaseConnection {
        boolean failOnConnect = false;
        boolean committed = false;
        boolean rolledBack = false;
        private boolean autoCommit = true;

        TrackingConnectionFactory() {
            super(new K2639217_DatabaseConfig());
        }

        @Override
        public Connection getConnection() throws SQLException {
            if (failOnConnect) {
                throw new SQLException("Simulated connection failure");
            }
            committed = false;
            rolledBack = false;
            autoCommit = true;
            return (Connection) Proxy.newProxyInstance(
                    Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class},
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "getCatalog":
                                return "freshmart_test";
                            case "getAutoCommit":
                                return autoCommit;
                            case "setAutoCommit":
                                autoCommit = (Boolean) args[0];
                                return null;
                            case "commit":
                                committed = true;
                                return null;
                            case "rollback":
                                rolledBack = true;
                                return null;
                            case "close":
                            case "isClosed":
                                return false;
                            default:
                                return null;
                        }
                    });
        }
    }
}
