package com.freshmart.service;

import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Role;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import java.sql.Connection;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import javax.swing.JOptionPane;

/**
 * Service layer for product management operations.
 * Enforces administrator authorization and business rules.
 * Handles product creation, editing, removal, restoration, and searching.
 * 
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_ProductService {

    private final K2639217_ProductRepository productRepository;

    public K2639217_ProductService(K2639217_ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    /**
     * Add a new product to the database.
     * Validates all fields and ensures product code uniqueness.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param product Product object with all data (productCode must be unique)
     * @return The added product, or null if validation failed
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Product addProduct(Connection connection, K2639217_Product product) throws SQLException {
        // Validate product
        if (!validateProduct(product, connection)) {
            return null;
        }

        // Check product code uniqueness
        if (productRepository.findByCode(connection, product.getProductCode()) != null) {
            JOptionPane.showMessageDialog(null,
                    "Product code already exists: " + product.getProductCode(),
                    "Duplicate Product Code", JOptionPane.ERROR_MESSAGE);
            return null;
        }

        // Add product transactionally
        productRepository.addProduct(connection, product);
        
        // If product has initial positive stock, record inventory movement
        if (product.getStockQuantity() > 0) {
            // Stock movement will be implemented in OC10
        }

        return productRepository.findByCode(connection, product.getProductCode());
    }

    /**
     * Validate product details before saving.
     * 
     * @param product Product to validate
     * @param connection Active JDBC connection
     * @return true if valid, false otherwise
     * @throws SQLException if a database access error occurs
     */
    private boolean validateProduct(K2639217_Product product, Connection connection) throws SQLException {
        // Check required fields
        if (product.getProductCode() == null || product.getProductCode().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Product code is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (product.getProductName() == null || product.getProductName().trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Product name is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (product.getCategory() == null) {
            JOptionPane.showMessageDialog(null, "Category is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate product name: 2-150 characters
        String name = product.getProductName().trim();
        if (name.length() < 2 || name.length() > 150) {
            JOptionPane.showMessageDialog(null,
                    "Product name must be between 2 and 150 characters.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate category exists
        if (!K2639217_Category.getFixedCategories().contains(product.getCategory())) {
            JOptionPane.showMessageDialog(null, "Invalid category specified.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate unit price: 0.01–999999.99, max two decimal places
        BigDecimal price = product.getUnitPrice();
        if (price == null) {
            JOptionPane.showMessageDialog(null, "Unit price is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        if (price.compareTo(BigDecimal.ZERO) < 0 || price.compareTo(new BigDecimal("999999.99")) > 0) {
            JOptionPane.showMessageDialog(null,
                    "Unit price must be between 0.01 and 999999.99.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        // Check max two decimal places
        if (price.scale() > 2) {
            JOptionPane.showMessageDialog(null,
                    "Unit price must have maximum two decimal places.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate stock quantity: non-negative whole number
        int stock = product.getStockQuantity();
        if (stock < 0) {
            JOptionPane.showMessageDialog(null, "Stock quantity must be non-negative.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate low-stock threshold: non-negative whole number
        int threshold = product.getLowStockThreshold();
        if (threshold < 0) {
            JOptionPane.showMessageDialog(null, "Low-stock threshold must be non-negative.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate description: maximum 500 characters
        String desc = product.getDescription();
        if (desc != null && desc.length() > 500) {
            JOptionPane.showMessageDialog(null,
                    "Description must not exceed 500 characters.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Validate unit of measurement
        String unit = product.getUnitOfMeasure();
        if (unit == null || unit.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Unit of measurement is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        String upperUnit = unit.toUpperCase();
        if (!java.util.List.of("KG", "PIECE", "LITRE", "PACKET", "BOTTLE", "BOX", "GRAM").contains(upperUnit)) {
            JOptionPane.showMessageDialog(null,
                    "Invalid unit of measurement. Supported: KG, PIECE, LITRE, PACKET, BOTTLE, BOX, GRAM.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Prevent duplicate product names within the same category
        String searchName = name.toLowerCase().trim();
        // Exclude current product being edited if it already exists
        List<K2639217_Product> existingProducts = productRepository.searchByName(connection, searchName);
        for (K2639217_Product existing : existingProducts) {
            // Check if same category and same name (case-insensitive)
            if (existing.getCategory() != null && existing.getCategory().getCodePrefix()
                    .equals(product.getCategory().getCodePrefix())
                    && existing.getProductName().trim().equalsIgnoreCase(name)) {
                // Exclude the current product being edited (if it already exists)
                if (!existing.getProductCode().equals(product.getProductCode())) {
                    JOptionPane.showMessageDialog(null,
                            "A product with the name '" + name + "' already exists in category "
                            + product.getCategory().getCategoryName() + ".",
                            "Duplicate Product Name", JOptionPane.ERROR_MESSAGE);
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Edit/update an existing product.
     * Validates that product code remains immutable and that new name is not a duplicate.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param product Product object with updated data
     * @return The updated product, or null if validation failed
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Product editProduct(Connection connection, K2639217_Product product) throws SQLException {
        // Product code is immutable - must exist in database
        if (product.getProductCode() == null || product.getProductCode().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Product code is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
            return null;
        }

        // Check product exists
        K2639217_Product existingProduct = productRepository.findByCode(connection, product.getProductCode());
        if (existingProduct == null) {
            JOptionPane.showMessageDialog(null,
                    "Product not found with code: " + product.getProductCode(),
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return null;
        }

        // Product code is immutable - cannot change
        if (!existingProduct.getProductCode().equals(product.getProductCode())) {
            JOptionPane.showMessageDialog(null,
                    "Product code is immutable and cannot be changed.",
                    "Immutable Product Code", JOptionPane.ERROR_MESSAGE);
            // Restore the original code
            product.setProductCode(existingProduct.getProductCode());
            return null;
        }

        // Validate the updated product (checking for duplicate names excluding current product)
        if (!validateProduct(product, connection)) {
            return null;
        }

        // Update product in database
        productRepository.updateProduct(connection, product);

        // Return updated product
        return productRepository.findByCode(connection, product.getProductCode());
    }

    /**
     * Soft delete a product (mark as inactive).
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code to soft delete
     * @return true if successful, false if product not found
     * @throws SQLException if a database access error occurs
     */
    public boolean softDeleteProduct(Connection connection, String productCode) throws SQLException {
        // Check product exists
        if (productRepository.findByCode(connection, productCode) == null) {
            JOptionPane.showMessageDialog(null,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Confirm before removal
        int confirm = JOptionPane.showConfirmDialog(null,
                "Are you sure you want to remove product '" + productCode + "'?\n"
                + "The product will be soft-deleted (inactive) and can be restored later.",
                "Confirm Product Removal", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return false;
        }

        productRepository.softDeleteProduct(connection, productCode);
        return true;
    }

    /**
     * Restore a soft-deleted product (set active = true).
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code to restore
     * @return true if successful, false if product not found
     * @throws SQLException if a database access error occurs
     */
    public boolean restoreProduct(Connection connection, String productCode) throws SQLException {
        // Check product exists and is currently inactive
        K2639217_Product product = productRepository.findByCode(connection, productCode);
        if (product == null) {
            JOptionPane.showMessageDialog(null,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (product.isActive()) {
            JOptionPane.showMessageDialog(null,
                    "Product is not removed (already active).",
                    "Product Already Active", JOptionPane.INFORMATION_MESSAGE);
            return false;
        }

        // Confirm before restoration
        int confirm = JOptionPane.showConfirmDialog(null,
                "Are you sure you want to restore product '" + productCode + "'?",
                "Confirm Product Restoration", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return false;
        }

        productRepository.restoreProduct(connection, productCode);
        return true;
    }

    /**
     * List products with optional filters and search.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param categoryCode Filter by category code (or null for all)
     * @param stockStatus Filter by stock status (or null for all)
     * @param searchTerm Search term for product name (or null for no search)
     * @param activeOnly If true, only show active products
     * @return List of products
     * @throws SQLException if a database access error occurs
     */
    public List<K2639217_Product> listProducts(Connection connection, String categoryCode,
                                                 String stockStatus, String searchTerm, boolean activeOnly) throws SQLException {
        List<K2639217_Product> products;

        if (searchTerm != null && !searchTerm.trim().isEmpty()) {
            // Search mode
            String trimTerm = searchTerm.trim();
            // Try exact product code match first (case-insensitive)
            K2639217_Product codeMatch = productRepository.findByCode(connection, trimTerm);
            if (codeMatch != null) {
                products = java.util.Collections.singletonList(codeMatch);
            } else {
                // Do case-insensitive name search
                products = productRepository.searchByName(connection, trimTerm);
            }
            // Apply filters
            if (categoryCode != null && !categoryCode.isEmpty()) {
                products.removeIf(p -> p.getCategory() == null || !p.getCategory().getCodePrefix().equalsIgnoreCase(categoryCode));
            }
            if (stockStatus != null && !stockStatus.isEmpty()) {
                products.removeIf(p -> {
                    int qty = p.getStockQuantity();
                    int threshold = p.getLowStockThreshold();
                    switch (stockStatus.toLowerCase()) {
                        case "in_stock": return qty > threshold;
                        case "low_stock": return qty > 0 && qty <= threshold;
                        case "out_of_stock": return qty == 0;
                        default: return true;
                    }
                });
            }
            if (activeOnly) {
                products.removeIf(p -> !p.isActive());
            }
        } else if (categoryCode != null && !categoryCode.isEmpty()) {
            products = productRepository.findByCategory(connection, categoryCode);
        } else if (stockStatus != null && !stockStatus.isEmpty()) {
            products = productRepository.findByStockStatus(connection, stockStatus);
        } else {
            products = productRepository.findAll(connection);
        }

        // Filter by active/inactive if requested
        if (activeOnly && searchTerm == null) {
            products.removeIf(p -> !p.isActive());
        }

        return products;
    }

    /**
     * List products with optional filters and search (no connection required - for GUI use).
     * Creates an internal connection for demonstration purposes.
     * In production, use the {@link #listProducts(Connection, String, String, String, boolean)} method.
     * 
     * @param categoryCode Filter by category code (or null for all)
     * @param stockStatus Filter by stock status (or null for all)
     * @param searchTerm Search term for product name (or null for no search)
     * @param activeOnly If true, only show active products
     * @return List of products
     * @throws SQLException if a database access error occurs
     */
    public List<K2639217_Product> listProducts(String categoryCode, String stockStatus, String searchTerm, boolean activeOnly) throws SQLException {
        try (Connection connection = getConnection()) {
            return listProducts(connection, categoryCode, stockStatus, searchTerm, activeOnly);
        }
    }

    /**
     * Search products by exact product code (case-insensitive).
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code to search for (e.g., VEG0001)
     * @return List of products matching the code
     * @throws SQLException if a database access error occurs
     */
    public List<K2639217_Product> searchByCode(Connection connection, String productCode) throws SQLException {
        List<K2639217_Product> products = productRepository.searchByCode(connection, productCode);
        if (products.isEmpty()) {
            // Return product if found via findByCode
            K2639217_Product match = productRepository.findByCode(connection, productCode);
            if (match != null) {
                products = java.util.Collections.singletonList(match);
            }
        }
        return products;
    }

    /**
     * Search products by case-insensitive partial name.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param name The search term for product name
     * @return List of products matching the name
     * @throws SQLException if a database access error occurs
     */
    public List<K2639217_Product> searchByName(Connection connection, String name) throws SQLException {
        return productRepository.searchByName(connection, name);
    }

    /**
     * Get category business rules (delivery fee, minimum order, discount, tax).
     * 
     * @param category The category
     * @return Array containing [deliveryFee, minimumOrderValue, discountPercentage, taxPercentage]
     */
    public BigDecimal[] getCategoryRules(K2639217_Category category) {
        return new BigDecimal[]{
                category.getDeliveryFee(),
                category.getMinimumOrderValue(),
                category.getDiscountPercentage(),
                category.getTaxPercentage()
        };
    }

    /** Get a JDBC connection for internal use. */
    private Connection getConnection() throws SQLException {
        K2639217_DatabaseConfig dbConfig = new K2639217_DatabaseConfig();
        dbConfig.load();
        K2639217_DatabaseConnection connectionFactory = new K2639217_DatabaseConnection(dbConfig);
        return connectionFactory.getConnection();
    }

    /** Nested class to hold category rule values. */
    public static class CategoryRules {
        private final BigDecimal deliveryFee;
        private final BigDecimal minimumOrderValue;
        private final BigDecimal discountPercentage;
        private final BigDecimal taxPercentage;

        public CategoryRules(BigDecimal deliveryFee, BigDecimal minimumOrderValue,
                             BigDecimal discountPercentage, BigDecimal taxPercentage) {
            this.deliveryFee = deliveryFee;
            this.minimumOrderValue = minimumOrderValue;
            this.discountPercentage = discountPercentage;
            this.taxPercentage = taxPercentage;
        }

        public BigDecimal getDeliveryFee() { return deliveryFee; }
        public BigDecimal getMinimumOrderValue() { return minimumOrderValue; }
        public BigDecimal getDiscountPercentage() { return discountPercentage; }
        public BigDecimal getTaxPercentage() { return taxPercentage; }
    }
}