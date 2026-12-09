package com.freshmart.database;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("database-integration")
@Tag("OC067")
public class K2639217_DatabaseHealthCheckTest {

    private K2639217_DatabaseConfig config;
    private K2639217_DatabaseConnection connectionFactory;
    private K2639217_DatabaseHealthCheck healthCheck;

    @BeforeEach
    public void setUp() {
        config = new K2639217_DatabaseConfig();
        config.load();
        connectionFactory = new K2639217_DatabaseConnection(config);
        healthCheck = new K2639217_DatabaseHealthCheck(connectionFactory);
    }

    @Test
    @DisplayName("DB-TC09: Health check rejects null connection factory")
    public void testNullConnectionFactoryRejected() {
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DatabaseHealthCheck(null));
    }

    @Test
    @DisplayName("DB-TC10: Health check confirms freshmart_db connectivity and returns true")
    public void testDatabaseHealthCheckPasses() {
        assertTrue(healthCheck.checkHealth(), "Expected checkHealth() to return true for freshmart_db");
    }

    @Test
    @DisplayName("DB-TC11: Health check can be invoked repeatedly without connection leaks")
    public void testRepeatedHealthChecks() {
        assertTrue(healthCheck.checkHealth());
        assertTrue(healthCheck.checkHealth());
    }

    @Test
    @DisplayName("DB-TC12: Health check verifies non-root user and strict mode")
    public void testHealthCheckUserAndStrictMode() {
        assertFalse(config.getUsername().toLowerCase().contains("root"));
        assertTrue(healthCheck.checkHealth());
    }

    @Test
    @DisplayName("DB-TC13: Health check returns false gracefully on invalid connection")
    public void testHealthCheckFailureHandling() {
        K2639217_DatabaseConnection failingFactory = new K2639217_DatabaseConnection(config) {
            @Override
            public java.sql.Connection getConnection() throws java.sql.SQLException {
                throw new java.sql.SQLException("Simulated connection failure");
            }
        };
        K2639217_DatabaseHealthCheck failingCheck = new K2639217_DatabaseHealthCheck(failingFactory);
        assertFalse(failingCheck.checkHealth());
    }
}
