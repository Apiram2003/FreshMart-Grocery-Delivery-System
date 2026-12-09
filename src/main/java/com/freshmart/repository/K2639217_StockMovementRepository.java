package com.freshmart.repository;

import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.model.K2639217_Category;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Repository for stock movement operations.
 * Provides create, read, and filtering functionality for stock movement history.
 * All methods use a caller-owned transaction connection.
 */
public class K2639217_StockMovementRepository {

    // SQL statements
    private static final String INSERT_MOVEMENT =
        "INSERT INTO stock_movements (product_id, product_code, product_name, category_code, "
        + "movement_type, previous_quantity, quantity_change, new_quantity, reason, "
        + "administrator, timestamp, order_reference) "
        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String FIND_ALL_MOVEMENTS =
        "SELECT movement_id, product_id, product_code, product_name, category_code, "
        + "movement_type, previous_quantity, quantity_change, new_quantity, reason, "
        + "administrator, timestamp, order_reference "
        + "FROM stock_movements ORDER BY timestamp DESC";

    private static final String FIND_MOVEMENTS_BY_PRODUCT =
        "SELECT movement_id, product_id, product_code, product_name, category_code, "
        + "movement_type, previous_quantity, quantity_change, new_quantity, reason, "
        + "administrator, timestamp, order_reference "
        + "FROM stock_movements WHERE product_id = ? ORDER BY timestamp DESC";

    private static final String FIND_MOVEMENTS_BY_CATEGORY =
        "SELECT movement_id, product_id, product_code, product_name, category_code, "
        + "movement_type, previous_quantity, quantity_change, new_quantity, reason, "
        + "administrator, timestamp, order_reference "
        + "FROM stock_movements WHERE category_code = ? ORDER BY timestamp DESC";

    private static final String FIND_MOVEMENTS_BY_TYPE =
        "SELECT movement_id, product_id, product_code, product_name, category_code, "
        + "movement_type, previous_quantity, quantity_change, new_quantity, reason, "
        + "administrator, timestamp, order_reference "
        + "FROM stock_movements WHERE movement_type = ? ORDER BY timestamp DESC";

    /**
     * Insert a new stock movement record.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param movement Stock movement object to insert
     * @throws SQLException if a database access error occurs
     */
    public void insertMovement(Connection connection, K2639217_StockMovement movement) throws SQLException {
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_MOVEMENT, java.sql.Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, movement.getProductId());
            stmt.setString(2, movement.getProductCode());
            stmt.setString(3, movement.getProductName());
            stmt.setString(4, movement.getCategoryCode());
            stmt.setString(5, movement.getMovementType().toString());
            stmt.setInt(6, movement.getPreviousQuantity());
            stmt.setInt(7, movement.getQuantityChange());
            stmt.setInt(8, movement.getNewQuantity());
            stmt.setString(9, movement.getReason());
            stmt.setString(10, movement.getAdministrator());
            stmt.setString(11, movement.getTimestamp().toString());
            stmt.setString(12, movement.getOrderReference());
            stmt.executeUpdate();
            
            // Set the generated movement ID
            try (java.sql.ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    movement.setMovementId(generatedKeys.getLong(1));
                }
            }
        }
    }

    /**
     * Find all stock movements ordered by timestamp descending.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @return List of all stock movements
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_StockMovement> findAllMovements(Connection connection) throws SQLException {
        java.util.List<K2639217_StockMovement> movements = new java.util.ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ALL_MOVEMENTS)) {
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_StockMovement movement = mapResultSet(rs);
                    movements.add(movement);
                }
            }
        }
        return movements;
    }

    /**
     * Find stock movements for a specific product.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productId The product ID
     * @return List of stock movements for the product
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_StockMovement> findMovementsByProduct(Connection connection, long productId) throws SQLException {
        java.util.List<K2639217_StockMovement> movements = new java.util.ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_MOVEMENTS_BY_PRODUCT)) {
            stmt.setLong(1, productId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_StockMovement movement = mapResultSet(rs);
                    movements.add(movement);
                }
            }
        }
        return movements;
    }

    /**
     * Find stock movements for a specific category.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param categoryCode The category code (VEG, FRT, DRY, HHE)
     * @return List of stock movements for the category
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_StockMovement> findMovementsByCategory(Connection connection, String categoryCode) throws SQLException {
        java.util.List<K2639217_StockMovement> movements = new java.util.ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_MOVEMENTS_BY_CATEGORY)) {
            stmt.setString(1, categoryCode);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_StockMovement movement = mapResultSet(rs);
                    movements.add(movement);
                }
            }
        }
        return movements;
    }

    /**
     * Find stock movements by type.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param movementType The movement type (INITIAL_STOCK, STOCK_IN, STOCK_OUT, ADJUSTMENT)
     * @return List of stock movements of the specified type
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_StockMovement> findMovementsByType(Connection connection, String movementType) throws SQLException {
        java.util.List<K2639217_StockMovement> movements = new java.util.ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_MOVEMENTS_BY_TYPE)) {
            stmt.setString(1, movementType);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_StockMovement movement = mapResultSet(rs);
                    movements.add(movement);
                }
            }
        }
        return movements;
    }

    /**
     * Map a ResultSet row to a K2639217_StockMovement object.
     * 
     * @param rs ResultSet containing stock movement data
     * @return Moved stock movement object
     * @throws SQLException if a database access error occurs
     */
    private K2639217_StockMovement mapResultSet(ResultSet rs) throws SQLException {
        K2639217_StockMovement movement = new K2639217_StockMovement();
        movement.setMovementId(rs.getLong("movement_id"));
        movement.setProductId(rs.getLong("product_id"));
        movement.setProductCode(rs.getString("product_code"));
        movement.setProductName(rs.getString("product_name"));
        movement.setCategoryCode(rs.getString("category_code"));
        String type = rs.getString("movement_type");
        try {
            movement.setMovementType(K2639217_StockMovement.MovementType.valueOf(type.toUpperCase()));
        } catch (IllegalArgumentException e) {
            movement.setMovementType(K2639217_StockMovement.MovementType.INITIAL_STOCK);
        }
        movement.setPreviousQuantity(rs.getInt("previous_quantity"));
        movement.setQuantityChange(rs.getInt("quantity_change"));
        movement.setNewQuantity(rs.getInt("new_quantity"));
        movement.setReason(rs.getString("reason"));
        movement.setAdministrator(rs.getString("administrator"));
        movement.setTimestamp(LocalDateTime.parse(rs.getString("timestamp")));
        movement.setOrderReference(rs.getString("order_reference"));
        return movement;
    }
}