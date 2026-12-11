package com.freshmart.database;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

@Tag("database-integration")
@Tag("OC067")
public class K2639217_DatabaseConnectionTest {

    private K2639217_DatabaseConfig config;
    private K2639217_DatabaseConnection connectionFactory;
    private Connection testConnection;

    @BeforeEach
    public void setUp() {
        config = new K2639217_DatabaseConfig();
        config.load();
        connectionFactory = new K2639217_DatabaseConnection(config);
        testConnection = null;
    }

    @Test
    @DisplayName("DB-TC05: Successful JDBC connection")
    public void testSuccessfulConnection() throws SQLException {
        testConnection = connectionFactory.getConnection();
        assertNotNull(testConnection);
        assertFalse(testConnection.isClosed());
        try (Statement stmt = testConnection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT 1 as test_value")) {
            assertTrue(rs.next());
            assertEquals(1, rs.getInt("test_value"));
        }
    }

    @Test
    @DisplayName("DB-TC06: Database health check integration")
    public void testHealthCheckIntegration() throws SQLException {
        testConnection = connectionFactory.getConnection();
        assertFalse(testConnection.isClosed());
        try (Statement stmt = testConnection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT DATABASE()")) {
            assertTrue(rs.next());
            assertEquals(connectionFactory.getExpectedDatabaseName(), rs.getString(1));
        }
    }

    @Test
    @DisplayName("DB-TC07: Connection close behavior")
    public void testConnectionClose() throws SQLException {
        testConnection = connectionFactory.getConnection();
        assertFalse(testConnection.isClosed());
        testConnection.close();
        assertTrue(testConnection.isClosed());
    }

    @Test
    @DisplayName("DB-TC08: Try-with-resources connection management")
    public void testTryWithResources() throws SQLException {
        try (Connection conn = connectionFactory.getConnection()) {
            assertFalse(conn.isClosed());
            try (Statement stmt = conn.createStatement();
                 ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM categories")) {
                assertTrue(rs.next());
                assertEquals(4, rs.getInt(1));
            }
        }
    }

    @AfterEach
    public void tearDown() {
        testConnection = null;
    }
}