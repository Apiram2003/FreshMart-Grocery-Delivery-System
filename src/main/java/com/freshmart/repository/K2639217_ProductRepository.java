package com.freshmart.repository;

import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Repository for {@code products} table persistence.
 * Maps to actual schema columns (id, category_id, code, name, unit_price, stock_quantity,
 * stock_status, low_stock_threshold, manual_stock_status_override, soft_delete,
 * description, unit_of_measurement, create_ts, update_ts).
 */
public class K2639217_ProductRepository {

    private static final String BASE_SELECT =
            "SELECT p.id, p.category_id, p.code, p.name, p.unit_price, p.stock_quantity, "
            + "p.stock_status, p.low_stock_threshold, p.manual_stock_status_override, "
            + "p.soft_delete, p.description, p.unit_of_measurement, p.create_ts, p.update_ts, "
            + "c.prefix AS cat_prefix, c.name AS cat_name, c.description AS cat_desc, "
            + "c.delivery_fee AS cat_delivery_fee, c.minimum_order AS cat_min_order, "
            + "c.discount_rate AS cat_discount_rate, c.tax_rate AS cat_tax_rate "
            + "FROM products p INNER JOIN categories c ON p.category_id = c.id ";

    private static final String FIND_BY_ID =
            BASE_SELECT + "WHERE p.id = ?";

    private static final String FIND_BY_ID_LOCKED =
            BASE_SELECT + "WHERE p.id = ? FOR UPDATE";

    private static final String FIND_BY_CODE =
            BASE_SELECT + "WHERE UPPER(p.code) = UPPER(?)";

    private static final String FIND_BY_CODE_LOCKED =
            BASE_SELECT + "WHERE UPPER(p.code) = UPPER(?) FOR UPDATE";

    private static final String FIND_BY_NAME =
            BASE_SELECT + "WHERE LOWER(p.name) LIKE ? ORDER BY p.name";

    private static final String FIND_BY_CATEGORY =
            BASE_SELECT + "WHERE UPPER(c.prefix) = UPPER(?) ORDER BY p.name";

    private static final String FIND_BY_STOCK_STATUS =
            BASE_SELECT + "WHERE p.stock_status = ? ORDER BY p.name";

    private static final String FIND_ALL =
            BASE_SELECT + "ORDER BY p.name";

    private static final String FIND_ALL_ACTIVE =
            BASE_SELECT + "WHERE p.soft_delete = 0 ORDER BY p.name";

    private static final String CHECK_DUPLICATE_NAME_IN_CATEGORY =
            "SELECT COUNT(*) FROM products p INNER JOIN categories c ON p.category_id = c.id "
            + "WHERE LOWER(p.name) = LOWER(?) AND UPPER(c.prefix) = UPPER(?) AND p.id <> ?";

    private static final String FIND_CATEGORY_ID_BY_PREFIX =
            "SELECT id FROM categories WHERE UPPER(prefix) = UPPER(?)";

    private static final String INSERT_PRODUCT =
            "INSERT INTO products (category_id, code, name, unit_price, stock_quantity, stock_status, "
            + "low_stock_threshold, manual_stock_status_override, soft_delete, description, unit_of_measurement) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    /** General product update: never overwrites stock_quantity or immutable code. */
    private static final String UPDATE_PRODUCT_DETAILS =
            "UPDATE products SET category_id = ?, name = ?, unit_price = ?, low_stock_threshold = ?, "
            + "unit_of_measurement = ?, description = ?, soft_delete = ? WHERE UPPER(code) = UPPER(?)";

    /** Inventory-only update: updates stock_quantity, stock_status, low_stock_threshold, and manual override. */
    private static final String UPDATE_STOCK_STATE =
            "UPDATE products SET stock_quantity = ?, stock_status = ?, low_stock_threshold = ?, "
            + "manual_stock_status_override = ? WHERE id = ?";

    private static final String SOFT_DELETE_PRODUCT =
            "UPDATE products SET soft_delete = 1 WHERE UPPER(code) = UPPER(?)";

    private static final String RESTORE_PRODUCT =
            "UPDATE products SET soft_delete = 0 WHERE UPPER(code) = UPPER(?)";

    private static final String ASSIGN_GENERATED_CODE =
            "UPDATE products SET code = ? WHERE id = ?";

    private static void requireConnection(Connection connection) {
        Objects.requireNonNull(connection, "Database connection must not be null.");
    }

    public K2639217_Product findById(Connection connection, long productId) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID)) {
            stmt.setLong(1, productId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    public K2639217_Product findByIdLocked(Connection connection, long productId) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID_LOCKED)) {
            stmt.setLong(1, productId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    public List<K2639217_Product> searchByCode(Connection connection, String productCode) throws SQLException {
        requireConnection(connection);
        List<K2639217_Product> products = new ArrayList<>();
        if (productCode == null || productCode.isBlank()) {
            return products;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CODE)) {
            stmt.setString(1, productCode.trim());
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

    public K2639217_Product findByCode(Connection connection, String productCode) throws SQLException {
        requireConnection(connection);
        if (productCode == null || productCode.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CODE)) {
            stmt.setString(1, productCode.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    public K2639217_Product findProductLocked(Connection connection, String productCode) throws SQLException {
        requireConnection(connection);
        if (productCode == null || productCode.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CODE_LOCKED)) {
            stmt.setString(1, productCode.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    public List<K2639217_Product> searchByName(Connection connection, String searchTerm) throws SQLException {
        requireConnection(connection);
        List<K2639217_Product> products = new ArrayList<>();
        String term = searchTerm == null ? "" : searchTerm.toLowerCase().trim();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_NAME)) {
            stmt.setString(1, "%" + term + "%");
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    products.add(mapResultSet(rs));
                }
            }
        }
        return products;
    }

    public List<K2639217_Product> findByCategory(Connection connection, String categoryCode) throws SQLException {
        requireConnection(connection);
        List<K2639217_Product> products = new ArrayList<>();
        if (categoryCode == null || categoryCode.isBlank()) {
            return products;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CATEGORY)) {
            stmt.setString(1, categoryCode.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    products.add(mapResultSet(rs));
                }
            }
        }
        return products;
    }

    public List<K2639217_Product> findByStockStatus(Connection connection, String stockStatus) throws SQLException {
        requireConnection(connection);
        List<K2639217_Product> products = new ArrayList<>();
        String dbStatus = K2639217_Product.toDbStockStatus(stockStatus);
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_STOCK_STATUS)) {
            stmt.setString(1, dbStatus);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    products.add(mapResultSet(rs));
                }
            }
        }
        return products;
    }

    public List<K2639217_Product> findAll(Connection connection) throws SQLException {
        return findAll(connection, true);
    }

    public List<K2639217_Product> findAll(Connection connection, boolean includeInactive) throws SQLException {
        requireConnection(connection);
        List<K2639217_Product> products = new ArrayList<>();
        String sql = includeInactive ? FIND_ALL : FIND_ALL_ACTIVE;
        try (PreparedStatement stmt = connection.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                products.add(mapResultSet(rs));
            }
        }
        return products;
    }

    public boolean existsDuplicateNameInCategory(Connection connection, String name,
                                                 String categoryPrefix, long excludeProductId) throws SQLException {
        requireConnection(connection);
        if (name == null || categoryPrefix == null) {
            return false;
        }
        try (PreparedStatement stmt = connection.prepareStatement(CHECK_DUPLICATE_NAME_IN_CATEGORY)) {
            stmt.setString(1, name.trim());
            stmt.setString(2, categoryPrefix.trim());
            stmt.setLong(3, excludeProductId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        }
    }

    /** Inserts a new product and populates its database-generated {@code productId}. */
    public void addProduct(Connection connection, K2639217_Product product) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(product, "Product must not be null.");
        long categoryId = resolveCategoryId(connection, product.getCategory());
        String dbStockStatus = K2639217_Product.toDbStockStatus(product.computeEffectiveStockStatus());
        String dbOverride = product.getManualStockStatusOverride() != null
                && !product.getManualStockStatusOverride().isBlank()
                ? K2639217_Product.toDbStockStatus(product.getManualStockStatusOverride())
                : null;

        try (PreparedStatement stmt = connection.prepareStatement(INSERT_PRODUCT, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, categoryId);
            stmt.setString(2, product.getProductCode().toUpperCase().trim());
            stmt.setString(3, product.getProductName().trim());
            stmt.setBigDecimal(4, product.getUnitPrice());
            stmt.setInt(5, product.getStockQuantity());
            stmt.setString(6, dbStockStatus);
            stmt.setInt(7, product.getLowStockThreshold());
            stmt.setString(8, dbOverride);
            stmt.setInt(9, product.isSoftDelete() ? 1 : 0);
            stmt.setString(10, product.getDescription());
            stmt.setString(11, product.getUnitOfMeasure());
            stmt.executeUpdate();

            try (ResultSet rs = stmt.getGeneratedKeys()) {
                if (rs.next()) {
                    product.setProductId(rs.getLong(1));
                }
            }
        }
    }

    /** General product edit: updates metadata and pricing only; never overwrites stock_quantity. */
    public void updateProduct(Connection connection, K2639217_Product product) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(product, "Product must not be null.");
        long categoryId = resolveCategoryId(connection, product.getCategory());
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_PRODUCT_DETAILS)) {
            stmt.setLong(1, categoryId);
            stmt.setString(2, product.getProductName().trim());
            stmt.setBigDecimal(3, product.getUnitPrice());
            stmt.setInt(4, product.getLowStockThreshold());
            stmt.setString(5, product.getUnitOfMeasure());
            stmt.setString(6, product.getDescription());
            stmt.setInt(7, product.isSoftDelete() ? 1 : 0);
            stmt.setString(8, product.getProductCode().trim());
            stmt.executeUpdate();
        }
    }

    /** Inventory-only update: persists stock_quantity, stock_status, low_stock_threshold, and manual override. */
    public void updateStockState(Connection connection, K2639217_Product product) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(product, "Product must not be null.");
        String dbStockStatus = K2639217_Product.toDbStockStatus(product.getStockStatus());
        String dbOverride = product.getManualStockStatusOverride() != null
                && !product.getManualStockStatusOverride().isBlank()
                ? K2639217_Product.toDbStockStatus(product.getManualStockStatusOverride())
                : null;
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_STOCK_STATE)) {
            stmt.setInt(1, product.getStockQuantity());
            stmt.setString(2, dbStockStatus);
            stmt.setInt(3, product.getLowStockThreshold());
            stmt.setString(4, dbOverride);
            stmt.setLong(5, product.getProductId());
            stmt.executeUpdate();
        }
    }

    public void softDeleteProduct(Connection connection, String productCode) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(SOFT_DELETE_PRODUCT)) {
            stmt.setString(1, productCode.trim());
            stmt.executeUpdate();
        }
    }

    public void restoreProduct(Connection connection, String productCode) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(RESTORE_PRODUCT)) {
            stmt.setString(1, productCode.trim());
            stmt.executeUpdate();
        }
    }

    /** Assigns the generated immutable code based on category prefix + generated numeric ID. */
    public void assignGeneratedCode(Connection connection, long productId, String generatedCode) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(ASSIGN_GENERATED_CODE)) {
            stmt.setString(1, generatedCode);
            stmt.setLong(2, productId);
            stmt.executeUpdate();
        }
    }

    private long resolveCategoryId(Connection connection, K2639217_Category category) throws SQLException {
        if (category == null) {
            throw new IllegalArgumentException("Product category must not be null.");
        }
        if (category.getId() > 0) {
            return category.getId();
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_CATEGORY_ID_BY_PREFIX)) {
            stmt.setString(1, category.getCodePrefix());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    long id = rs.getLong(1);
                    category.setId(id);
                    return id;
                }
            }
        }
        throw new SQLException("Category not found in database: " + category.getCodePrefix());
    }

    private K2639217_Product mapResultSet(ResultSet rs) throws SQLException {
        K2639217_Category category = new K2639217_Category(
                rs.getLong("category_id"),
                rs.getString("cat_prefix"),
                rs.getString("cat_name"),
                rs.getString("cat_desc"),
                rs.getBigDecimal("cat_delivery_fee"),
                rs.getBigDecimal("cat_min_order"),
                rs.getBigDecimal("cat_discount_rate"),
                rs.getBigDecimal("cat_tax_rate")
        );

        K2639217_Product product = new K2639217_Product();
        product.setProductId(rs.getLong("id"));
        product.setProductCode(rs.getString("code"));
        product.setProductName(rs.getString("name"));
        product.setCategory(category);
        product.setUnitPrice(rs.getBigDecimal("unit_price"));
        product.setStockQuantity(rs.getInt("stock_quantity"));
        product.setLowStockThreshold(rs.getInt("low_stock_threshold"));
        String rawOverride = rs.getString("manual_stock_status_override");
        product.setManualStockStatusOverride(rawOverride != null ? K2639217_Product.fromDbStockStatus(rawOverride) : null);
        product.setStockStatus(K2639217_Product.fromDbStockStatus(rs.getString("stock_status")));
        product.setSoftDelete(rs.getInt("soft_delete") == 1);
        product.setDescription(rs.getString("description"));
        product.setUnitOfMeasure(rs.getString("unit_of_measurement"));

        Timestamp createTs = rs.getTimestamp("create_ts");
        if (createTs != null) product.setCreatedAt(createTs.toLocalDateTime());
        Timestamp updateTs = rs.getTimestamp("update_ts");
        if (updateTs != null) product.setUpdatedAt(updateTs.toLocalDateTime());
        return product;
    }
}
