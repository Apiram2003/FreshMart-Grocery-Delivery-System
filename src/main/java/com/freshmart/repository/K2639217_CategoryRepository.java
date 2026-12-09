package com.freshmart.repository;

import com.freshmart.model.K2639217_Category;
import java.sql.Connection;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Repository for category operations.
 * Provides view, search, and update functionality for the four fixed categories.
 * Does not commit or close caller-owned transaction connections.
 */
public class K2639217_CategoryRepository {

    /** SQL to find all categories. */
    private static final String FIND_ALL =
        "SELECT category_id, category_name, code_prefix, description, "
        + "minimum_order_value, delivery_fee, discount_percentage, tax_percentage "
        + "FROM categories ORDER BY category_name";

    /** SQL to find a category by code prefix. */
    private static final String FIND_BY_PREFIX =
        "SELECT category_id, category_name, code_prefix, description, "
        + "minimum_order_value, delivery_fee, discount_percentage, tax_percentage "
        + "FROM categories WHERE code_prefix = ?";

    /** SQL to update category description. */
    private static final String UPDATE_DESCRIPTION =
        "UPDATE categories SET description = ? WHERE code_prefix = ?";

    /** SQL to update minimum order value. */
    private static final String UPDATE_MINIMUM_ORDER =
        "UPDATE categories SET minimum_order_value = ? WHERE code_prefix = ?";

    /** SQL to update delivery fee. */
    private static final String UPDATE_DELIVERY_FEE =
        "UPDATE categories SET delivery_fee = ? WHERE code_prefix = ?";

    /** SQL to update discount percentage. */
    private static final String UPDATE_DISCOUNT =
        "UPDATE categories SET discount_percentage = ? WHERE code_prefix = ?";

    /** SQL to update tax percentage. */
    private static final String UPDATE_TAX =
        "UPDATE categories SET tax_percentage = ? WHERE code_prefix = ?";

    /**
     * List all four fixed categories.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @return List of category objects
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Category> findAll(Connection connection) throws SQLException {
        java.util.List<K2639217_Category> categories = new java.util.ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ALL)) {
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_Category cat = mapResultSet(rs);
                    if (cat != null) {
                        categories.add(cat);
                    }
                }
            }
        }
        return categories;
    }

    /**
     * Find a category by its code prefix.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix (VEG, FRT, DRY, HHE)
     * @return The category, or null if not found
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Category findByPrefix(Connection connection, String codePrefix) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_PREFIX)) {
            stmt.setString(1, codePrefix);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    /**
     * Update category description.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newDescription The new description
     * @return true if updated, false if category not found
     * @throws SQLException if a database access error occurs
     */
    public boolean updateDescription(Connection connection, String codePrefix, String newDescription) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_DESCRIPTION)) {
            stmt.setString(1, newDescription);
            stmt.setString(2, codePrefix);
            int rows = stmt.executeUpdate();
            return rows > 0;
        }
    }

    /**
     * Update minimum order value for a category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newMinimumOrder The new minimum order value
     * @return true if updated, false if category not found
     * @throws SQLException if a database access error occurs
     */
    public boolean updateMinimumOrder(Connection connection, String codePrefix, BigDecimal newMinimumOrder) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_MINIMUM_ORDER)) {
            stmt.setBigDecimal(1, newMinimumOrder);
            stmt.setString(2, codePrefix);
            int rows = stmt.executeUpdate();
            return rows > 0;
        }
    }

    /**
     * Update delivery fee for a category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newDeliveryFee The new delivery fee
     * @return true if updated, false if category not found
     * @throws SQLException if a database access error occurs
     */
    public boolean updateDeliveryFee(Connection connection, String codePrefix, BigDecimal newDeliveryFee) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_DELIVERY_FEE)) {
            stmt.setBigDecimal(1, newDeliveryFee);
            stmt.setString(2, codePrefix);
            int rows = stmt.executeUpdate();
            return rows > 0;
        }
    }

    /**
     * Update discount percentage for a category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newDiscount The new discount percentage
     * @return true if updated, false if category not found
     * @throws SQLException if a database access error occurs
     */
    public boolean updateDiscount(Connection connection, String codePrefix, BigDecimal newDiscount) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_DISCOUNT)) {
            stmt.setBigDecimal(1, newDiscount);
            stmt.setString(2, codePrefix);
            int rows = stmt.executeUpdate();
            return rows > 0;
        }
    }

    /**
     * Update tax percentage for a category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newTax The new tax percentage
     * @return true if updated, false if category not found
     * @throws SQLException if a database access error occurs
     */
    public boolean updateTax(Connection connection, String codePrefix, BigDecimal newTax) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_TAX)) {
            stmt.setBigDecimal(1, newTax);
            stmt.setString(2, codePrefix);
            int rows = stmt.executeUpdate();
            return rows > 0;
        }
    }

    /**
     * Map a ResultSet row to a K2639217_Category enum.
     * 
     * @param rs ResultSet containing category data
     * @return Mapped category enum, or null if not found
     * @throws SQLException if a database access error occurs
     */
    private K2639217_Category mapResultSet(ResultSet rs) throws SQLException {
        String codePrefix = rs.getString("code_prefix");
        if (codePrefix == null) return null;

        K2639217_Category cat = K2639217_Category.fromCodePrefix(codePrefix);
        if (cat != null) {
            // Update the enum's description from the database
            String description = rs.getString("description");
            cat.setDescription(description);

            BigDecimal minimumOrder = rs.getBigDecimal("minimum_order_value");
            if (minimumOrder != null) {
                // Use reflection-like approach via valueOf to update values isn't possible with enum
                // The description is updated, but the business rules (fee, min order, etc.) 
                // come from the database and are read via the repository methods
            }

            BigDecimal deliveryFee = rs.getBigDecimal("delivery_fee");
            if (deliveryFee != null) {
                // Similarly, delivery fee etc. are read from repository methods
            }
        }
        return cat;
    }
}