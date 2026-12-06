package com.freshmart.database;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Database configuration loader for FreshMart Grocery Delivery System.
 * 
 * Responsibilities:
 * - Load the external database properties file (config/database.properties).
 * - Validate required configuration values (URL, username, password).
 * - Provide database URL, username and password to the connection class.
 * - Report missing configuration using understandable error messages.
 * - Prevent accidental credential disclosure (no toString() exposure).
 * - Support documented configuration path via system property.
 */
public class K2639217_DatabaseConfig {

    /** Property key for the database URL. */
    private static final String DB_URL = "db.url";

    /** Property key for the database username. */
    private static final String DB_USERNAME = "db.username";

    /** Property key for the database password. */
    private static final String DB_PASSWORD = "db.password";

    /** Default configuration file path (relative to classpath or user.dir). */
    private static final String DEFAULT_CONFIG_PATH = "config/database.properties";

    /** Cached properties instance. */
    private Properties properties;

    /** Indicates whether configuration has been loaded. */
    private boolean loaded;

    /** Database URL. */
    private String url;

    /** Database username. */
    private String username;

    /** Database password. */
    private String password;

    /**
     * Loads configuration from the properties file.
     * <p>
     * The method searches for the configuration file in the following order:
     * <ol>
     *   <li>The system property {@value #PROP_CONFIG_PATH}</li>
     *   <li>The default path {@value #DEFAULT_CONFIG_PATH}</li>
     *   <li>A resource on the classpath</li>
     * </ol>
     * </p>
     * 
     * @throws IllegalStateException if the configuration file is not found
     *                               or required values are missing
     */
    public void load() {
        if (loaded) {
            return;
        }

        String configPath = System.getProperty("freshmart.db.config", DEFAULT_CONFIG_PATH);
        InputStream input = null;

        try {
            // Try as a file (absolute or relative to user.dir)
            java.io.File file = new java.io.File(configPath);
            if (file.exists() && !file.isDirectory()) {
                input = new FileInputStream(file);
            } else {
                // Try as a resource on the classpath
                input = getClass().getResourceAsStream(configPath);
                if (input == null) {
                    throw new IllegalStateException(
                        "Database configuration file not found: " + configPath);
                }
            }

            properties = new Properties();
            properties.load(input);

            // Retrieve and validate required values
            url = properties.getProperty(DB_URL);
            username = properties.getProperty(DB_USERNAME);
            password = properties.getProperty(DB_PASSWORD);

            if (url == null || url.isEmpty()) {
                throw new IllegalStateException("Missing database URL configuration key: " + DB_URL);
            }
            if (username == null || username.isEmpty()) {
                throw new IllegalStateException("Missing database username configuration key: " + DB_USERNAME);
            }
            if (password == null || password.isEmpty()) {
                throw new IllegalStateException("Missing database password configuration key: " + DB_PASSWORD);
            }

            loaded = true;

        } catch (IOException e) {
            throw new IllegalStateException("Failed to load database configuration from: " + configPath, e);
        } finally {
            if (input != null) {
                try {
                    input.close();
                } catch (IOException e) {
                    // Ignore close failure
                }
            }
        }
    }

    /**
     * Returns the database URL.
     * 
     * @return database URL (never null if config loaded successfully)
     */
    public String getUrl() {
        if (!loaded) {
            load();
        }
        return url;
    }

    /**
     * Returns the database username.
     * 
     * @return database username (never null if config loaded successfully)
     */
    public String getUsername() {
        if (!loaded) {
            load();
        }
        return username;
    }

    /**
     * Returns the database password.
     * <p>
     * The password is not exposed through toString(), logging, or exception messages.
     * This method exists solely for the connection class to pass to DriverManager.
     * </p>
     * 
     * @return database password (never null if config loaded successfully)
     */
    public String getPassword() {
        if (!loaded) {
            load();
        }
        return password;
    }

    /**
     * Returns the configuration properties object.
     * <p>
     * This is provided for advanced use cases where additional configuration
     * values might be needed. The returned properties object should not be
     * modified or have its password exposed.
     * </p>
     * 
     * @return Properties object containing all configuration keys and values
     */
    public Properties getProperties() {
        if (!loaded) {
            load();
        }
        return properties;
    }

    /**
     * Returns whether the configuration has been successfully loaded.
     * 
     * @return true if configuration has been loaded, false otherwise
     */
    public boolean isLoaded() {
        return loaded;
    }
}