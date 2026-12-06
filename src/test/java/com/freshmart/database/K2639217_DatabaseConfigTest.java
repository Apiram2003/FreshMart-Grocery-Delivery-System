package com.freshmart.database;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

import java.lang.System;

/** Integration test for Database configuration loading. */
@Tag("database-integration")
@Tag("OC067")
public class K2639217_DatabaseConfigTest {

    private K2639217_DatabaseConfig config;

    @BeforeEach
    public void setUp() {
        config = new K2639217_DatabaseConfig();
    }

    @Test
    @DisplayName("DB-TC01: Configuration loading")
    public void testConfigurationLoading() {
        config.load();
        assertTrue(config.isLoaded());
        assertNotNull(config.getUrl());
        assertNotNull(config.getUsername());
        assertNotNull(config.getPassword());
        assertTrue(config.getUrl().contains("freshmart_db"));
    }

    @Test
    @DisplayName("DB-TC02: Missing configuration handling")
    public void testMissingConfiguration() {
        java.lang.System.setProperty("freshmart.db.config", "config/nonexistent_file.properties");
        K2639217_DatabaseConfig missingConfig = new K2639217_DatabaseConfig();
        boolean exceptionThrown = false;
        try {
            missingConfig.load();
        } catch (java.lang.IllegalStateException e) {
            exceptionThrown = true;
        }
        java.lang.System.clearProperty("freshmart.db.config");
        assertTrue(exceptionThrown);
    }

    @Test
    @DisplayName("DB-TC03: Configuration path override")
    public void testConfigurationPathOverride() {
        java.lang.System.setProperty("freshmart.db.config", "config/database.properties");
        config.load();
        assertTrue(config.isLoaded());
        java.lang.System.clearProperty("freshmart.db.config");
    }

    @Test
    @DisplayName("DB-TC04: Configuration validation")
    public void testConfigurationValidation() {
        config.load();
        String url = config.getUrl();
        assertNotNull(url);
        assertFalse(url.isEmpty());
        assertTrue(url.contains("freshmart_db"));
        String username = config.getUsername();
        assertNotNull(username);
        assertFalse(username.isEmpty());
        String password = config.getPassword();
        assertNotNull(password);
        assertFalse(password.isEmpty());
    }
}