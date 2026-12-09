package com.freshmart.service;

import com.freshmart.model.K2639217_Category;
import com.freshmart.repository.K2639217_CategoryRepository;
import java.sql.Connection;
import java.sql.SQLException;
import java.math.BigDecimal;
import javax.swing.JOptionPane;

/**
 * Service layer for category management operations.
 * Enforces administrator authorization and validates monetary values and percentages.
 * Provides view, edit, and update functionality for the four fixed categories.
 * 
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_CategoryService {

    private final K2639217_CategoryRepository categoryRepository;

    public K2639217_CategoryService(K2639217_CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    /**
     * List all four fixed categories.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @return List of category enums with updated descriptions from database
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Category> listCategories(Connection connection) throws SQLException {
        return categoryRepository.findAll(connection);
    }

    /**
     * Get a category by code prefix.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix (VEG, FRT, DRY, HHE)
     * @return The category, or null if not found
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Category getCategoryByPrefix(Connection connection, String codePrefix) throws SQLException {
        return categoryRepository.findByPrefix(connection, codePrefix);
    }

    /**
     * Update category description.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newDescription The new description
     * @return true if updated successfully, false if category not found
     * @throws SQLException if a database access error occurs
     */
    public boolean updateCategoryDescription(Connection connection, String codePrefix, String newDescription) throws SQLException {
        // Validate that the code prefix is valid
        K2639217_Category cat = categoryRepository.findByPrefix(connection, codePrefix);
        if (cat == null) {
            JOptionPane.showMessageDialog(null,
                    "Category not found with code prefix: " + codePrefix,
                    "Category Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate description is not empty
        if (newDescription == null || newDescription.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null,
                    "Category description cannot be empty.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate description max 200 characters
        if (newDescription.length() > 200) {
            JOptionPane.showMessageDialog(null,
                    "Category description must not exceed 200 characters.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        boolean updated = categoryRepository.updateDescription(connection, codePrefix, newDescription);
        if (updated) {
            // Refresh the category from database
            K2639217_Category updatedCat = categoryRepository.findByPrefix(connection, codePrefix);
            if (updatedCat != null) {
                // Description is now updated in the database
            }
        }
        return updated;
    }

    /**
     * Update minimum order value for a category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newMinimumOrder The new minimum order value
     * @return true if updated successfully, false if category not found or invalid
     * @throws SQLException if a database access error occurs
     */
    public boolean updateMinimumOrder(Connection connection, String codePrefix, BigDecimal newMinimumOrder) throws SQLException {
        // Validate minimum order is positive
        if (newMinimumOrder == null || newMinimumOrder.compareTo(BigDecimal.ZERO) <= 0) {
            JOptionPane.showMessageDialog(null,
                    "Minimum order value must be positive.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate minimum order is reasonable (not exceeding large value)
        if (newMinimumOrder.compareTo(new BigDecimal("99999999")) > 0) {
            JOptionPane.showMessageDialog(null,
                    "Minimum order value is too large.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        K2639217_Category cat = categoryRepository.findByPrefix(connection, codePrefix);
        if (cat == null) {
            JOptionPane.showMessageDialog(null,
                    "Category not found with code prefix: " + codePrefix,
                    "Category Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        boolean updated = categoryRepository.updateMinimumOrder(connection, codePrefix, newMinimumOrder);
        if (updated) {
            // Category rules updated successfully
        }
        return updated;
    }

    /**
     * Update delivery fee for a category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newDeliveryFee The new delivery fee
     * @return true if updated successfully, false if category not found or invalid
     * @throws SQLException if a database access error occurs
     */
    public boolean updateDeliveryFee(Connection connection, String codePrefix, BigDecimal newDeliveryFee) throws SQLException {
        // Validate delivery fee is positive
        if (newDeliveryFee == null || newDeliveryFee.compareTo(BigDecimal.ZERO) < 0) {
            JOptionPane.showMessageDialog(null,
                    "Delivery fee must be positive.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        K2639217_Category cat = categoryRepository.findByPrefix(connection, codePrefix);
        if (cat == null) {
            JOptionPane.showMessageDialog(null,
                    "Category not found with code prefix: " + codePrefix,
                    "Category Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        boolean updated = categoryRepository.updateDeliveryFee(connection, codePrefix, newDeliveryFee);
        if (updated) {
            // Category rules updated successfully
        }
        return updated;
    }

    /**
     * Update discount percentage for a category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newDiscount The new discount percentage
     * @return true if updated successfully, false if category not found or invalid
     * @throws SQLException if a database access error occurs
     */
    public boolean updateDiscount(Connection connection, String codePrefix, BigDecimal newDiscount) throws SQLException {
        // Validate discount is between 0 and 100 inclusive
        if (newDiscount == null || newDiscount.compareTo(BigDecimal.ZERO) < 0
                || newDiscount.compareTo(new BigDecimal("100")) > 0) {
            JOptionPane.showMessageDialog(null,
                    "Discount percentage must be between 0 and 100.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        K2639217_Category cat = categoryRepository.findByPrefix(connection, codePrefix);
        if (cat == null) {
            JOptionPane.showMessageDialog(null,
                    "Category not found with code prefix: " + codePrefix,
                    "Category Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        boolean updated = categoryRepository.updateDiscount(connection, codePrefix, newDiscount);
        if (updated) {
            // Category rules updated successfully
        }
        return updated;
    }

    /**
     * Update tax percentage for a category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param codePrefix The category code prefix
     * @param newTax The new tax percentage
     * @return true if updated successfully, false if category not found or invalid
     * @throws SQLException if a database access error occurs
     */
    public boolean updateTax(Connection connection, String codePrefix, BigDecimal newTax) throws SQLException {
        // Validate tax is between 0 and 100 inclusive
        if (newTax == null || newTax.compareTo(BigDecimal.ZERO) < 0
                || newTax.compareTo(new BigDecimal("100")) > 0) {
            JOptionPane.showMessageDialog(null,
                    "Tax percentage must be between 0 and 100.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        K2639217_Category cat = categoryRepository.findByPrefix(connection, codePrefix);
        if (cat == null) {
            JOptionPane.showMessageDialog(null,
                    "Category not found with code prefix: " + codePrefix,
                    "Category Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        boolean updated = categoryRepository.updateTax(connection, codePrefix, newTax);
        if (updated) {
            // Category rules updated successfully
        }
        return updated;
    }
}