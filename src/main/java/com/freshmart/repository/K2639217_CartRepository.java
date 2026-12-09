package com.freshmart.repository;

import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;

import java.math.BigDecimal;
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
 * Repository for persistent customer shopping carts ({@code carts} and {@code cart_items} tables).
 * Preserves caller-owned JDBC connections and never commits, rolls back, or closes them.
 */
public class K2639217_CartRepository {

    private static final String FIND_CART_BY_CUSTOMER =
            "SELECT id, customer_id, create_ts, update_ts FROM carts WHERE customer_id = ?";

    private static final String INSERT_CART =
            "INSERT INTO carts (customer_id) VALUES (?)";

    private static final String TOUCH_CART =
            "UPDATE carts SET update_ts = CURRENT_TIMESTAMP WHERE id = ?";

    private static final String FIND_CART_ITEMS =
            "SELECT ci.id AS ci_id, ci.cart_id, ci.product_id, ci.quantity, ci.unit_price AS ci_unit_price, "
            + "p.id AS p_id, p.category_id, p.code, p.name, p.unit_price AS p_unit_price, p.stock_quantity, "
            + "p.stock_status, p.low_stock_threshold, p.manual_stock_status_override, "
            + "p.soft_delete, p.description, p.unit_of_measurement, p.create_ts AS p_create_ts, p.update_ts AS p_update_ts, "
            + "c.prefix AS cat_prefix, c.name AS cat_name, c.description AS cat_desc, "
            + "c.delivery_fee AS cat_delivery_fee, c.minimum_order AS cat_min_order, "
            + "c.discount_rate AS cat_discount_rate, c.tax_rate AS cat_tax_rate "
            + "FROM cart_items ci "
            + "INNER JOIN products p ON ci.product_id = p.id "
            + "INNER JOIN categories c ON p.category_id = c.id "
            + "WHERE ci.cart_id = ? "
            + "ORDER BY ci.id ASC";

    private static final String FIND_ITEM_ID =
            "SELECT id, quantity, unit_price FROM cart_items WHERE cart_id = ? AND product_id = ?";

    private static final String INSERT_ITEM =
            "INSERT INTO cart_items (cart_id, product_id, quantity, unit_price) VALUES (?, ?, ?, ?)";

    private static final String UPDATE_ITEM_QTY_AND_PRICE =
            "UPDATE cart_items SET quantity = ?, unit_price = ? WHERE cart_id = ? AND product_id = ?";

    private static final String UPDATE_ITEM_PRICE =
            "UPDATE cart_items SET unit_price = ? WHERE cart_id = ? AND product_id = ?";

    private static final String DELETE_ITEM =
            "DELETE FROM cart_items WHERE cart_id = ? AND product_id = ?";

    private static final String DELETE_ALL_ITEMS =
            "DELETE FROM cart_items WHERE cart_id = ?";

    public K2639217_Cart findCartByCustomerId(Connection connection, long customerId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_CART_BY_CUSTOMER)) {
            stmt.setLong(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                K2639217_Cart cart = new K2639217_Cart();
                cart.setCartId(rs.getLong("id"));
                cart.setCustomerId(rs.getLong("customer_id"));
                cart.setGuestCart(false);
                Timestamp createTs = rs.getTimestamp("create_ts");
                Timestamp updateTs = rs.getTimestamp("update_ts");
                if (createTs != null) {
                    cart.setCreatedAt(createTs.toLocalDateTime());
                }
                if (updateTs != null) {
                    cart.setUpdatedAt(updateTs.toLocalDateTime());
                }
                return cart;
            }
        }
    }

    public K2639217_Cart createCart(Connection connection, long customerId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_CART, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, customerId);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    K2639217_Cart cart = new K2639217_Cart();
                    cart.setCartId(keys.getLong(1));
                    cart.setCustomerId(customerId);
                    cart.setGuestCart(false);
                    return cart;
                }
            }
        }
        throw new SQLException("Failed to retrieve generated cart ID.");
    }

    public K2639217_Cart findOrCreateCart(Connection connection, long customerId) throws SQLException {
        K2639217_Cart existing = findCartByCustomerId(connection, customerId);
        return existing != null ? existing : createCart(connection, customerId);
    }

    public List<K2639217_CartItem> findCartItems(Connection connection, long cartId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        List<K2639217_CartItem> items = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_CART_ITEMS)) {
            stmt.setLong(1, cartId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    items.add(mapCartItemRow(rs));
                }
            }
        }
        return items;
    }

    public boolean itemExists(Connection connection, long cartId, long productId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ITEM_ID)) {
            stmt.setLong(1, cartId);
            stmt.setLong(2, productId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next();
            }
        }
    }

    public int findItemQuantity(Connection connection, long cartId, long productId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ITEM_ID)) {
            stmt.setLong(1, cartId);
            stmt.setLong(2, productId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getInt("quantity") : 0;
            }
        }
    }

    public long insertCartItem(Connection connection, long cartId, long productId,
                               int quantity, BigDecimal unitPrice) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_ITEM, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, cartId);
            stmt.setLong(2, productId);
            stmt.setInt(3, quantity);
            stmt.setBigDecimal(4, unitPrice);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("Failed to retrieve generated cart item ID.");
    }

    public void updateCartItemQuantityAndPrice(Connection connection, long cartId, long productId,
                                               int quantity, BigDecimal unitPrice) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_ITEM_QTY_AND_PRICE)) {
            stmt.setInt(1, quantity);
            stmt.setBigDecimal(2, unitPrice);
            stmt.setLong(3, cartId);
            stmt.setLong(4, productId);
            stmt.executeUpdate();
        }
    }

    public void updateCartItemUnitPrice(Connection connection, long cartId, long productId,
                                        BigDecimal unitPrice) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_ITEM_PRICE)) {
            stmt.setBigDecimal(1, unitPrice);
            stmt.setLong(2, cartId);
            stmt.setLong(3, productId);
            stmt.executeUpdate();
        }
    }

    public boolean removeCartItem(Connection connection, long cartId, long productId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(DELETE_ITEM)) {
            stmt.setLong(1, cartId);
            stmt.setLong(2, productId);
            return stmt.executeUpdate() > 0;
        }
    }

    public void clearCartItems(Connection connection, long cartId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(DELETE_ALL_ITEMS)) {
            stmt.setLong(1, cartId);
            stmt.executeUpdate();
        }
    }

    public void touchCartTimestamp(Connection connection, long cartId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(TOUCH_CART)) {
            stmt.setLong(1, cartId);
            stmt.executeUpdate();
        }
    }

    private K2639217_CartItem mapCartItemRow(ResultSet rs) throws SQLException {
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
        product.setProductId(rs.getLong("p_id"));
        product.setCategory(category);
        product.setProductCode(rs.getString("code"));
        product.setProductName(rs.getString("name"));
        product.setUnitPrice(rs.getBigDecimal("p_unit_price"));
        product.setStockQuantity(rs.getInt("stock_quantity"));
        product.setStockStatus(K2639217_Product.fromDbStockStatus(rs.getString("stock_status")));
        product.setLowStockThreshold(rs.getInt("low_stock_threshold"));
        String manualOverride = rs.getString("manual_stock_status_override");
        product.setManualStockStatusOverride(
                manualOverride == null ? null : K2639217_Product.fromDbStockStatus(manualOverride)
        );
        product.setSoftDelete(rs.getBoolean("soft_delete"));
        product.setDescription(rs.getString("description"));
        product.setUnitOfMeasure(rs.getString("unit_of_measurement"));

        Timestamp createTs = rs.getTimestamp("p_create_ts");
        Timestamp updateTs = rs.getTimestamp("p_update_ts");
        if (createTs != null) {
            product.setCreatedAt(createTs.toLocalDateTime());
        }
        if (updateTs != null) {
            product.setUpdatedAt(updateTs.toLocalDateTime());
        }

        return new K2639217_CartItem(
                rs.getLong("ci_id"),
                rs.getLong("cart_id"),
                product,
                rs.getInt("quantity"),
                rs.getBigDecimal("ci_unit_price")
        );
    }
}
