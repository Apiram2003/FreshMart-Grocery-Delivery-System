package com.freshmart.database;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

/**
 * Fail-closed test-only isolation helper for all write-capable integration tests.
 * Never falls back to config/database.properties or permanent freshmart_db.
 */
public final class K2639217_IsolatedTestDatabase {

    public static final String EXPECTED_ISOLATED_DB = "freshmart_installation_test";
    public static final String EXPECTED_RESTRICTED_USER = "freshmart_inst_test";
    public static final int REQUIRED_TABLE_COUNT = 16;

    private static final Set<String> REQUIRED_TABLES = Set.of(
            "users", "customers", "categories", "products", "delivery_time_slots",
            "carts", "cart_items", "orders", "order_items", "order_category_summaries",
            "invoices", "order_cancellations", "order_status_history", "stock_movements",
            "payments", "customer_notifications"
    );

    private static final Set<String> REQUIRED_NOTIFICATION_COLUMNS = Set.of(
            "id", "customer_id", "order_id", "order_code", "previous_status",
            "new_status", "transition_key", "message", "is_read", "read_ts", "create_ts"
    );

    private static final Set<String> REQUIRED_NOTIFICATION_CONSTRAINTS = Set.of(
            "uq_notif_order_transition", "fk_customers_to_notifications", "fk_orders_to_notifications"
    );

    private static volatile boolean schemaVerified;

    private K2639217_IsolatedTestDatabase() {
    }

    public static String resolveExplicitConfigPath() {
        return resolveExplicitConfigPath(
                System.getProperty("freshmart.schema.test.config"),
                System.getProperty("freshmart.db.config")
        );
    }

    static String resolveExplicitConfigPath(String schemaTestConfig, String dbConfig) {
        String candidate = (schemaTestConfig != null && !schemaTestConfig.isBlank())
                ? schemaTestConfig.trim()
                : (dbConfig != null && !dbConfig.isBlank() ? dbConfig.trim() : null);

        if (candidate == null) {
            throw new IllegalStateException(
                    "Fail-closed test isolation: explicit isolated database config is required via "
                            + "-Dfreshmart.schema.test.config or -Dfreshmart.db.config. "
                            + "Fallback to permanent config/database.properties is prohibited.");
        }

        String normalized = candidate.replace('\\', '/').toLowerCase();
        if (normalized.equals("config/database.properties") || normalized.endsWith("/config/database.properties")) {
            throw new IllegalStateException(
                    "Fail-closed test isolation: permanent config/database.properties cannot be used for write-capable tests.");
        }

        Path path = Paths.get(candidate);
        if (!Files.isRegularFile(path) || !Files.isReadable(path)) {
            throw new IllegalStateException(
                    "Fail-closed test isolation: isolated database config file is missing or unreadable: " + candidate);
        }
        return candidate;
    }

    public static K2639217_DatabaseConfig loadVerifiedConfig() {
        String explicitPath = resolveExplicitConfigPath();
        return loadVerifiedConfigFromPath(explicitPath);
    }

    static K2639217_DatabaseConfig loadVerifiedConfigFromPath(String explicitPath) {
        String prevDbConfig = System.getProperty("freshmart.db.config");
        System.setProperty("freshmart.db.config", explicitPath);
        try {
            K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
            config.load();
            validateLoadedConfig(config);
            return config;
        } finally {
            if (prevDbConfig == null) {
                System.clearProperty("freshmart.db.config");
            } else {
                System.setProperty("freshmart.db.config", prevDbConfig);
            }
        }
    }

    static void validateLoadedConfig(K2639217_DatabaseConfig config) {
        if (config == null || !config.isLoaded()) {
            throw new IllegalStateException("Fail-closed test isolation: database configuration failed to load.");
        }
        K2639217_DatabaseConnection probe = new K2639217_DatabaseConnection(config);
        String expectedDb = probe.getExpectedDatabaseName();
        if (!EXPECTED_ISOLATED_DB.equals(expectedDb)) {
            throw new IllegalStateException(
                    "Fail-closed test isolation: expected database '" + EXPECTED_ISOLATED_DB
                            + "' but configuration targeted '" + expectedDb + "'.");
        }
        String username = config.getUsername();
        if (!EXPECTED_RESTRICTED_USER.equals(username)) {
            throw new IllegalStateException(
                    "Fail-closed test isolation: expected restricted test account '" + EXPECTED_RESTRICTED_USER
                            + "' but configuration used '" + username + "'.");
        }
    }

    public static K2639217_DatabaseConnection createVerifiedConnectionManager() {
        K2639217_DatabaseConfig config = loadVerifiedConfig();
        return new K2639217_DatabaseConnection(config) {
            @Override
            public Connection getConnection() throws SQLException {
                Connection conn = super.getConnection();
                try {
                    verifyLiveConnection(conn);
                    return conn;
                } catch (RuntimeException | SQLException ex) {
                    try {
                        conn.close();
                    } catch (SQLException suppressed) {
                        ex.addSuppressed(suppressed);
                    }
                    throw ex;
                }
            }
        };
    }

    public static Connection openVerifiedConnection() throws SQLException {
        return createVerifiedConnectionManager().getConnection();
    }

    static void verifyLiveConnection(Connection conn) throws SQLException {
        if (conn == null) {
            throw new IllegalStateException("Fail-closed test isolation: null JDBC connection.");
        }
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT DATABASE()")) {
            if (!rs.next()) {
                throw new IllegalStateException("Fail-closed test isolation: SELECT DATABASE() returned no row.");
            }
            String actualDb = rs.getString(1);
            if (!EXPECTED_ISOLATED_DB.equals(actualDb)) {
                throw new IllegalStateException(
                        "Fail-closed test isolation: connected to '" + actualDb
                                + "' instead of '" + EXPECTED_ISOLATED_DB + "'.");
            }
        }
        if (!schemaVerified) {
            verifyExactIsolatedSchema(conn);
            schemaVerified = true;
        }
    }

    static void verifyExactIsolatedSchema(Connection conn) throws SQLException {
        Set<String> actualTables = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = ?")) {
            ps.setString(1, EXPECTED_ISOLATED_DB);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    actualTables.add(rs.getString(1).toLowerCase());
                }
            }
        }
        if (!actualTables.containsAll(REQUIRED_TABLES)) {
            Set<String> missing = new HashSet<>(REQUIRED_TABLES);
            missing.removeAll(actualTables);
            throw new IllegalStateException(
                    "Fail-closed test isolation: missing required tables in '" + EXPECTED_ISOLATED_DB + "': " + missing);
        }

        Set<String> actualCols = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT column_name FROM information_schema.columns WHERE table_schema = ? AND table_name = 'customer_notifications'")) {
            ps.setString(1, EXPECTED_ISOLATED_DB);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    actualCols.add(rs.getString(1).toLowerCase());
                }
            }
        }
        if (!actualCols.containsAll(REQUIRED_NOTIFICATION_COLUMNS)) {
            Set<String> missing = new HashSet<>(REQUIRED_NOTIFICATION_COLUMNS);
            missing.removeAll(actualCols);
            throw new IllegalStateException(
                    "Fail-closed test isolation: missing customer_notifications columns: " + missing);
        }

        Set<String> actualConstraints = new HashSet<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT constraint_name FROM information_schema.table_constraints WHERE table_schema = ? AND table_name = 'customer_notifications'")) {
            ps.setString(1, EXPECTED_ISOLATED_DB);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    actualConstraints.add(rs.getString(1).toLowerCase());
                }
            }
        }
        if (!actualConstraints.containsAll(REQUIRED_NOTIFICATION_CONSTRAINTS)) {
            Set<String> missing = new HashSet<>(REQUIRED_NOTIFICATION_CONSTRAINTS);
            missing.removeAll(actualConstraints);
            throw new IllegalStateException(
                    "Fail-closed test isolation: missing customer_notifications constraints: " + missing);
        }
    }
}
