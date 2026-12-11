package com.freshmart.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * JDBC connection factory for FreshMart Grocery Delivery System.
 * 
 * Responsibilities:
 * - Load validated database configuration.
 * - Open a JDBC connection using DriverManager.
 * - Return a new Connection when requested.
 * - Configure a suitable strict session-level SQL mode.
 * - Preserve existing appropriate SQL modes.
 * - Add STRICT_TRANS_TABLES where necessary.
 * - Close the connection if initialization fails.
 * - Handle SQLException appropriately.
 * - Do not use a globally shared static JDBC Connection.
 * - Future repository methods must use PreparedStatement.
 * - Transaction-based services must be able to pass the same Connection
 * to multiple repository operations.
 * - Repositories must not commit or close a caller-owned transaction
 * connection.
 */
public class K2639217_DatabaseConnection {

    /** The database driver class name for MariaDB Connector/J. */
    private static final String MARIADB_DRIVER = "org.mariadb.jdbc.Driver";

    /** The DatabaseConfig instance used to load credentials. */
    private final K2639217_DatabaseConfig config;

    /**
     * Constructs a DatabaseConnection with the given configuration loader.
     * 
     * @param config the DatabaseConfig instance (must not be null)
     * @throws IllegalArgumentException if config is null
     */
    public K2639217_DatabaseConnection(K2639217_DatabaseConfig config) {
        if (config == null) {
            throw new IllegalArgumentException("Database configuration must not be null");
        }
        this.config = config;
    }

    /**
     * Extracts the configured database name from the JDBC URL.
     */
    public String getExpectedDatabaseName() {
        String url = config.getUrl();
        if (url == null || url.isBlank()) {
            return null;
        }
        int slashIdx = url.lastIndexOf('/');
        if (slashIdx < 0 || slashIdx == url.length() - 1) {
            return null;
        }
        String tail = url.substring(slashIdx + 1);
        int queryIdx = tail.indexOf('?');
        return queryIdx >= 0 ? tail.substring(0, queryIdx) : tail;
    }

    /**
     * Opens and returns a new JDBC connection to the database.
     * <p>
     * The method configures the session SQL mode to include
     * STRICT_TRANS_TABLES in addition to any existing modes, ensuring
     * strict data validation for the application's operations.
     * </p>
     * 
     * @return a new Connection instance
     * @throws SQLException if the connection could not be established
     */
    public Connection getConnection() throws SQLException {
        String url = config.getUrl();
        String username = config.getUsername();
        String password = config.getPassword();
        Connection connection = null;

        try {
            // Load the MariaDB JDBC driver
            try {
                Class.forName(MARIADB_DRIVER);
            } catch (ClassNotFoundException e) {
                throw new SQLException(
                        "MariaDB JDBC driver not found on classpath: " + MARIADB_DRIVER, e);
            }

            // Establish the connection
            connection = DriverManager.getConnection(url, username, password);

            // Configure session-level SQL mode
            try (Statement stmt = connection.createStatement()) {
                // Get current SQL mode
                try (ResultSet rs = stmt.executeQuery("SELECT @@SESSION.sql_mode")) {
                    if (rs.next()) {
                        String currentMode = rs.getString(1);
                        // Add STRICT_TRANS_TABLES if not already present
                        if (!currentMode.contains("STRICT_TRANS_TABLES")) {
                            String newMode = currentMode + ",STRICT_TRANS_TABLES";
                            stmt.execute("SET SESSION sql_mode = '" + newMode + "'");
                        }
                    } else {
                        // No current mode set, set STRICT_TRANS_TABLES
                        stmt.execute("SET SESSION sql_mode = 'STRICT_TRANS_TABLES'");
                    }
                }
            }

            return connection;

        } catch (SQLException e) {
            // Close connection if initialization failed
            try {
                if (connection != null && !connection.isClosed()) {
                    connection.close();
                }
            } catch (SQLException closeEx) {
                // Suppress close exception, rethrow original
            }
            throw e;
        }
    }
}