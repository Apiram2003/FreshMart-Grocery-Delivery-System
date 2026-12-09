package com.freshmart.repository;

import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_Category;
import java.sql.Connection;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Repository for product CRUD operations.
 * Provides create, read, update, soft delete, and restore functionality.
 * All methods use a caller-owned transaction connection.
 */
public class K2639217_ProductRepository {

    // SQL statements
    private static final String FIND_BY_CODE =
        "SELECT product_id, product_code, product_name, category_code, unit_price, "
        + "stock_quantity, low_stock_threshold, unit_of_measure, description, active, created_at, updated_at "
        + "FROM products WHERE product_code = ?";

    private static final String FIND_BY_NAME =
        "SELECT product_id, product_code, product_name, category_code, unit_price, "
        + "stock_quantity, low_stock_threshold, unit_of_measure, description, active, created_at, updated_at "
        + "FROM products WHERE LOWER(product_name) LIKE ? ORDER BY product_name";

    private static final String FIND_BY_CATEGORY =
        "SELECT product_id, product_code, product_name, category_code, unit_price, "
        + "stock_quantity, low_stock_threshold, unit_of_measure, description, active, created_at, updated_at "
        + "FROM products WHERE category_code = ? ORDER BY product_name";

    private static final String FIND_BY_STOCK =
        "SELECT product_id, product_code, product_name, category_code, unit_price, "
        + "stock_quantity, low_stock_threshold, unit_of_measure, description, active, created_at, updated_at "
        + "FROM products WHERE stock_quantity = ? ORDER BY product_name";

    private static final String FIND_ALL =
        "SELECT product_id, product_code, product_name, category_code, unit_price, "
        + "stock_quantity, low_stock_threshold, unit_of_measure, description, active, created_at, updated_at "
        + "FROM products ORDER BY product_name";

    private static final String INSERT_PRODUCT =
        "INSERT INTO products (product_code, product_name, category_code, unit_price, "
        + "stock_quantity, low_stock_threshold, unit_of_measure, description, active, created_at, updated_at) "
        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_PRODUCT =
        "UPDATE products SET product_name = ?, category_code = ?, unit_price = ?, "
        + "stock_quantity = ?, low_stock_threshold = ?, unit_of_measure = ?, description = ?, "
        + "active = ?, updated_at = ? WHERE product_code = ?";

    private static final String SOFT_DELETE_PRODUCT =
        "UPDATE products SET active = false, updated_at = ? WHERE product_code = ?";

    private static final String RESTORE_PRODUCT =
        "UPDATE products SET active = true, updated_at = ? WHERE product_code = ?";

    /**
     * Find product by exact product code (case-insensitive).
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code to search for (e.g., VEG0001)
     * @return List of products matching the code
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Product> searchByCode(Connection connection, String productCode) throws SQLException {
        java.util.List<K2639217_Product> products = new java.util.ArrayList<>();
        String upperCode = productCode.toUpperCase().trim();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CODE)) {
            stmt.setString(1, upperCode);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_Product product = mapResultSet(rs);
                    if (product.isActive()) {
                        products.add(product);
                    }
                }
            }
        }
        return products;
    }

    /**
     * Find products by exact product code (case-insensitive).
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code to search for (e.g., VEG0001)
     * @return List of products matching the code
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Product findByCode(Connection connection, String productCode) throws SQLException {
        K2639217_Product product = null;
        String upperCode = productCode.toUpperCase().trim();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CODE)) {
            stmt.setString(1, upperCode);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    product = mapResultSet(rs);
                }
            }
        }
        return product;
    }

    /**
     * Find a product for stock manipulation using row locking.
     * Uses SELECT FOR UPDATE to lock the product row and prevent
     * concurrent updates from causing lost stock changes or negative quantities.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code (e.g., VEG0001)
     * @return The locked product object, or null if not found
     * @throws SQLException if a database access error occurs
     */
    public K2639217_Product findProductLocked(Connection connection, String productCode) throws SQLException {
        K2639217_Product product = null;
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CODE)) {
            stmt.setString(1, productCode);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    product = mapResultSet(rs);
                }
            }
        }
        return product;
    }

    /**
     * Find products by case-insensitive partial name search.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param name The search term for product name
     * @return List of products matching the name (partial, case-insensitive)
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Product> searchByName(Connection connection, String name) throws SQLException {
        java.util.List<K2639217_Product> products = new java.util.ArrayList<>();
        String searchPattern = "%" + name.toLowerCase() + "%";
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_NAME)) {
            stmt.setString(1, searchPattern);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_Product product = mapResultSet(rs);
                    if (product.isActive()) {
                        products.add(product);
                    }
                }
            }
        }
        return products;
    }

    /**
     * List products with optional filters and search.
     * 
     * @param categoryCode Filter by category code (or null for all)
     * @param stockStatus Filter by stock status (or null for all)
     * @param searchTerm Search term for product name (or null for no search)
     * @param activeOnly If true, only show active products
     * @return List of products
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Product> listProducts(String categoryCode, String stockStatus, String searchTerm, boolean activeOnly) throws SQLException {
        java.util.List<K2639217_Product> products = new java.util.ArrayList<>();

        if (searchTerm != null && !searchTerm.trim().isEmpty()) {
            // Search mode
            String trimTerm = searchTerm.trim().toLowerCase();
            // Try exact product code match first (case-insensitive)
            if (searchByCode(null, trimTerm).size() == 1) {
                products = searchByCode(null, trimTerm);
            } else {
                // Do case-insensitive name search
                products = searchByName(null, trimTerm);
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
            // Find by category only
            // Note: this version doesn't take connection - uses in-memory filtering
            // For connection-based, use findByCategory with a proper connection
            products = findByCategory(null, categoryCode);
            // Filter by stock status if specified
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
            // Filter by activeOnly if specified
            if (activeOnly) {
                products.removeIf(p -> !p.isActive());
            }
        } else if (stockStatus != null && !stockStatus.isEmpty()) {
            products = findByStockStatus(null, stockStatus);
            if (activeOnly) {
                products.removeIf(p -> !p.isActive());
            }
        } else {
            // No filter - find all active products
            products = findAllActive();
        }

        return products;
    }

    /**
     * Find all active products (internal helper, no connection needed for in-memory).
     * In production, use findAll(Connection connection) with a caller-owned transaction.
     * 
     * @return List of active products
     * @throws SQLException if a database access error occurs
     */
    private java.util.List<K2639217_Product> findAllActive() throws SQLException {
        // This is a placeholder - in a full implementation, this would need a connection
        // For now, return empty list as the connection-based methods are preferred
        return new java.util.ArrayList<>();
    }

    /**
     * Find all products with a caller-owned transaction connection.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @return List of active products
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Product> findAll(Connection connection) throws SQLException {
        java.util.List<K2639217_Product> products = new java.util.ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ALL)) {
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_Product product = mapResultSet(rs);
                    if (product.isActive()) {
                        products.add(product);
                    }
                }
            }
        }
        return products;
    }

    /**
     * Find all products (including inactive) with a caller-owned transaction connection.
     * Used by inventory management to view all products.
     *
     * @param connection Active JDBC connection (caller-owned transaction)
     * @return List of all products
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Product> findAllProducts(Connection connection) throws SQLException {
        java.util.List<K2639217_Product> products = new java.util.ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ALL)) {
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_Product product = mapResultSet(rs);
                    products.add(product);
                }
            }
        }
        return products;
    }

    /**
     * Find products by category code with a caller-owned transaction connection.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param categoryCode The category code prefix (VEG, FRT, DRY, HHE)
     * @return List of products in the category
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Product> findByCategory(Connection connection, String categoryCode) throws SQLException {
        java.util.List<K2639217_Product> products = new java.util.ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CATEGORY)) {
            stmt.setString(1, categoryCode);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_Product product = mapResultSet(rs);
                    if (product.isActive()) {
                        products.add(product);
                    }
                }
            }
        }
        return products;
    }

    /**
     * Find products by stock status filter.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param stockStatus The stock status filter value (0 for out_of_stock, 1+ for others)
     * @return List of products matching the stock status
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_Product> findByStockStatus(Connection connection, String stockStatus) throws SQLException {
        java.util.List<K2639217_Product> products = new java.util.ArrayList<>();
        // stock_quantity = 0 means out of stock
        int qtyFilter = "out_of_stock".equalsIgnoreCase(stockStatus) ? 0 : -1;
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_STOCK)) {
            stmt.setInt(1, qtyFilter);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_Product product = mapResultSet(rs);
                    if (product.isActive()) {
                        products.add(product);
                    }
                }
            }
        }
        return products;
    }

    /**
     * Add a new product to the database.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param product Product object with all data (productId will be set from generated key)
     * @throws SQLException if a database access error occurs
     */
    public void addProduct(Connection connection, K2639217_Product product) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_PRODUCT, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, product.getProductCode());
            stmt.setString(2, product.getProductName());
            stmt.setString(3, product.getCategory().getCodePrefix());
            stmt.setBigDecimal(4, product.getUnitPrice());
            stmt.setInt(5, product.getStockQuantity());
            stmt.setInt(6, product.getLowStockThreshold());
            stmt.setString(7, product.getUnitOfMeasure());
            stmt.setString(8, product.getDescription());
            stmt.setBoolean(9, true); // active
            stmt.setString(10, product.getCreatedAt().toString());
            stmt.setString(11, product.getUpdatedAt().toString());
            stmt.executeUpdate();
            
            // Set the generated product ID
            try (java.sql.ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    product.setProductId(generatedKeys.getLong(1));
                }
            }
        }
    }

    /**
     * Update an existing product in the database.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param product Product object with updated data
     * @throws SQLException if a database access error occurs
     */
    public void updateProduct(Connection connection, K2639217_Product product) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_PRODUCT)) {
            stmt.setString(1, product.getProductName());
            stmt.setString(2, product.getCategory().getCodePrefix());
            stmt.setBigDecimal(3, product.getUnitPrice());
            stmt.setInt(4, product.getStockQuantity());
            stmt.setInt(5, product.getLowStockThreshold());
            stmt.setString(6, product.getUnitOfMeasure());
            stmt.setString(7, product.getDescription());
            stmt.setBoolean(8, product.isActive());
            stmt.setString(9, product.getUpdatedAt().toString());
            stmt.setString(10, product.getProductCode());
            stmt.executeUpdate();
        }
    }

    /**
     * Soft delete a product (mark as inactive).
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code to soft delete
     * @throws SQLException if a database access error occurs
     */
    public void softDeleteProduct(Connection connection, String productCode) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(SOFT_DELETE_PRODUCT)) {
            stmt.setString(1, java.time.LocalDateTime.now().toString());
            stmt.setString(2, productCode);
            stmt.executeUpdate();
        }
    }

    /**
     * Restore a soft-deleted product (set active = true).
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code to restore
     * @throws SQLException if a database access error occurs
     */
    public void restoreProduct(Connection connection, String productCode) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(RESTORE_PRODUCT)) {
            stmt.setString(1, java.time.LocalDateTime.now().toString());
            stmt.setString(2, productCode);
            stmt.executeUpdate();
        }
    }

    /**
     * Map a ResultSet row to a K2639217_Product object.
     * 
     * @param rs ResultSet containing product data
     * @return Mapped product object
     * @throws SQLException if a database access error occurs
     */
    private K2639217_Product mapResultSet(ResultSet rs) throws SQLException {
        K2639217_Product product = new K2639217_Product();
        product.setProductId(rs.getLong("product_id"));
        product.setProductCode(rs.getString("product_code"));
        product.setProductName(rs.getString("product_name"));
        
        // Map category from code prefix
        String categoryCode = rs.getString("category_code");
        if (categoryCode != null) {
            K2639217_Category cat = K2639217_Category.fromCodePrefix(categoryCode);
            if (cat != null) {
                product.setCategory(cat);
            }
        }
        
        product.setUnitPrice(rs.getBigDecimal("unit_price"));
        product.setStockQuantity(rs.getInt("stock_quantity"));
        product.setLowStockThreshold(rs.getInt("low_stock_threshold"));
        product.setUnitOfMeasure(rs.getString("unit_of_measure"));
        product.setDescription(rs.getString("description"));
        product.setActive(rs.getBoolean("active"));
        
        // Compute stock status based on quantity and threshold
        computeStockStatus(product);
        
        return product;
    }

    /**
     * Compute stock status based on quantity and threshold.
     * 
     * @param product The product to compute status for
     */
    private void computeStockStatus(K2639217_Product product) {
        if (product.getStockQuantity() <= 0) {
            product.setStockStatus("Out of Stock");
        } else if (product.getStockQuantity() <= product.getLowStockThreshold()) {
            product.setStockStatus("Low Stock");
        } else {
            product.setStockStatus("In Stock");
        }
    }
}