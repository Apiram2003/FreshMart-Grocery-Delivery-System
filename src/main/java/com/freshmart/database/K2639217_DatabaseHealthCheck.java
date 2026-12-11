package com.freshmart.database;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Simple read-only database connectivity check for FreshMart Grocery Delivery System.
 * <p>
 * Implements a try-with-resources pattern to ensure connections and statements
 * are always properly closed, preventing resource leaks.
 * </p>
 * <p>
 * Verification queries:
 * <ul>
 *   <li>{@code SELECT 1;} - basic connectivity test</li>
 *   <li>{@code DATABASE();} - current database name</li>
 *   <li>{@code VERSION();} - MariaDB server version</li>
 * </ul>
 * <p>
 * Additional checks (best-effort, may be skipped if not supported):
 * <ul>
 *   <li>Application connects as freshmart_app (not root)</li>
 *   <li>Strict session SQL mode is active</li>
 * </ul>
 * </p>
 * <p>
 * All resources (Connection, Statement, ResultSet) are closed automatically
 * using try-with-resources syntax.
 * </p>
 *
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_DatabaseHealthCheck {

    /** The connection factory used to obtain a database connection. */
    private final K2639217_DatabaseConnection connectionFactory;

    /**
     * Constructs a health check with the given connection factory.
     *
     * @param connectionFactory the connection factory (must not be null)
     * @throws IllegalArgumentException if connectionFactory is null
     */
    public K2639217_DatabaseHealthCheck(K2639217_DatabaseConnection connectionFactory) {
        if (connectionFactory == null) {
            throw new IllegalArgumentException("Database connection factory must not be null");
        }
        this.connectionFactory = connectionFactory;
    }

    /**
     * Performs a read-only connectivity check against the database.
     * <p>
     * Executes verification queries to confirm:
     * <ul>
     *   <li>Database connection is successful</li>
     *   <li>Database name is freshmart_db</li>
     *   <li>MariaDB server is responsive</li>
     * </ul>
     * </p>
     * <p>
     * All resources (Connection, Statement, ResultSet) are closed automatically
     * using try-with-resources syntax.
     * </p>
     *
     * @return true if all critical checks pass, false otherwise
     */
    public boolean checkHealth() {
        try (Connection connection = connectionFactory.getConnection()) {
            try (Statement stmt = connection.createStatement()) {
                // Query 1: Basic connectivity
                try (ResultSet rs = stmt.executeQuery("SELECT 1")) {
                    if (!rs.next()) {
                        return false;
                    }
                }

                // Query 2: Current database name matches configured database
                try (ResultSet rs = stmt.executeQuery("SELECT DATABASE()")) {
                    if (!rs.next()) {
                        return false;
                    }
                    String databaseName = rs.getString(1);
                    String expectedDatabaseName = connectionFactory.getExpectedDatabaseName();
                    if (databaseName == null || databaseName.isBlank()) {
                        return false;
                    }
                    if (expectedDatabaseName != null && !expectedDatabaseName.equals(databaseName)) {
                        return false;
                    }
                }

                // Query 3: Server version
                try (ResultSet rs = stmt.executeQuery("SELECT VERSION()")) {
                    if (!rs.next()) {
                        return false;
                    }
                    // Version check - just ensure it's not empty
                    if (rs.getString(1) == null || rs.getString(1).isEmpty()) {
                        return false;
                    }
                }

                // Query 4: Current user (best-effort)
                try (ResultSet rs = stmt.executeQuery("SELECT USER()")) {
                    if (rs.next()) {
                        String currentUser = rs.getString(1);
                        // Verify user is freshmart_app, not root
                        if (currentUser != null && currentUser.contains("root")) {
                            return false;
                        }
                    }
                    // If USER() is not supported, that's acceptable - still healthy
                }

                // Query 5: Session SQL mode (best-effort)
                try (ResultSet rs = stmt.executeQuery("SELECT @@SESSION.sql_mode")) {
                    if (rs.next()) {
                        String sqlMode = rs.getString(1);
                        // Verify STRICT_TRANS_TABLES is present
                        if (sqlMode != null && !sqlMode.contains("STRICT_TRANS_TABLES")) {
                            return false;
                        }
                    }
                    // If @@SESSION.sql_mode is not supported, still healthy
                }

                return true;
            }
        } catch (SQLException e) {
            // Connection or critical query failure - health check failed
            return false;
        }
    }

    /**
     * Provides a simple standalone main method for manual execution of the
     * health check from the command line.
     * <p>
     * Usage: <code>java com.freshmart.database.K2639217_DatabaseHealthCheck</code>
     * The system property {@code freshmart.db.config} can be used to specify
     * an alternative configuration file path.
     * </p>
     *
     * @param args command-line arguments (not used)
     */
    public static void main(String[] args) {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();

        K2639217_DatabaseConnection connectionFactory =
            new K2639217_DatabaseConnection(config);

        K2639217_DatabaseHealthCheck healthCheck =
            new K2639217_DatabaseHealthCheck(connectionFactory);

        boolean healthy = healthCheck.checkHealth();

        if (healthy) {
            System.out.println("Database health check PASSED");
            System.out.println("- Database: freshmart_db");
            System.out.println("- Server version: responsive");
            System.out.println("- Connection: successful");
        } else {
            System.out.println("Database health check FAILED");
            System.exit(1);
        }
    }
}