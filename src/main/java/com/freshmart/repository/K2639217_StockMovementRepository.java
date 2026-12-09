package com.freshmart.repository;

import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.model.K2639217_StockMovement.MovementType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Single authoritative repository for {@code stock_movements} table persistence.
 * Uses actual schema columns (id, product_id, type, quantity, previous_quantity, new_quantity,
 * reason, related_order_id, responsible_user_id, responsible_user, create_ts).
 * Historical movement records are append-only (no update or delete operations).
 */
public class K2639217_StockMovementRepository {

    private static final String INSERT_MOVEMENT =
            "INSERT INTO stock_movements "
            + "(product_id, type, quantity, previous_quantity, new_quantity, reason, "
            + "related_order_id, responsible_user_id, responsible_user) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String BASE_SELECT =
            "SELECT sm.id, sm.product_id, p.code AS product_code, p.name AS product_name, "
            + "c.prefix AS category_code, sm.type, sm.quantity, sm.previous_quantity, sm.new_quantity, "
            + "sm.reason, sm.related_order_id, sm.responsible_user_id, sm.responsible_user, sm.create_ts "
            + "FROM stock_movements sm "
            + "INNER JOIN products p ON sm.product_id = p.id "
            + "INNER JOIN categories c ON p.category_id = c.id ";

    private static void requireConnection(Connection connection) {
        Objects.requireNonNull(connection, "Database connection must not be null.");
    }

    /** Inserts an immutable stock movement record and sets the generated {@code movementId}. */
    public void insertMovement(Connection connection, K2639217_StockMovement movement) throws SQLException {
        requireConnection(connection);
        Objects.requireNonNull(movement, "StockMovement must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_MOVEMENT, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, movement.getProductId());
            stmt.setString(2, movement.getMovementType().name());
            stmt.setInt(3, movement.getQuantity());
            stmt.setInt(4, movement.getPreviousQuantity());
            stmt.setInt(5, movement.getNewQuantity());
            stmt.setString(6, movement.getReason());
            if (movement.getRelatedOrderId() != null) {
                stmt.setLong(7, movement.getRelatedOrderId());
            } else {
                stmt.setNull(7, Types.BIGINT);
            }
            if (movement.getResponsibleUserId() != null) {
                stmt.setLong(8, movement.getResponsibleUserId());
            } else {
                stmt.setNull(8, Types.BIGINT);
            }
            stmt.setString(9, movement.getAdministrator());
            stmt.executeUpdate();

            try (ResultSet generatedKeys = stmt.getGeneratedKeys()) {
                if (generatedKeys.next()) {
                    movement.setMovementId(generatedKeys.getLong(1));
                }
            }
        }
    }

    /** Queries stock movements using combined AND filters (any filter may be null/0 to omit). */
    public List<K2639217_StockMovement> findMovements(Connection connection, Long productId,
                                                      String categoryCode, String movementType) throws SQLException {
        requireConnection(connection);
        StringBuilder sql = new StringBuilder(BASE_SELECT).append("WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (productId != null && productId > 0) {
            sql.append(" AND sm.product_id = ?");
            params.add(productId);
        }
        if (categoryCode != null && !categoryCode.isBlank()) {
            sql.append(" AND UPPER(c.prefix) = UPPER(?)");
            params.add(categoryCode.trim());
        }
        if (movementType != null && !movementType.isBlank()) {
            sql.append(" AND sm.type = ?");
            params.add(movementType.trim().toUpperCase());
        }
        sql.append(" ORDER BY sm.create_ts DESC, sm.id DESC");

        List<K2639217_StockMovement> movements = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                stmt.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    movements.add(mapResultSet(rs));
                }
            }
        }
        return movements;
    }

    public List<K2639217_StockMovement> findAllMovements(Connection connection) throws SQLException {
        return findMovements(connection, null, null, null);
    }

    public List<K2639217_StockMovement> findMovementsByProduct(Connection connection, long productId) throws SQLException {
        return findMovements(connection, productId, null, null);
    }

    public List<K2639217_StockMovement> findMovementsByCategory(Connection connection, String categoryCode) throws SQLException {
        return findMovements(connection, null, categoryCode, null);
    }

    public List<K2639217_StockMovement> findMovementsByType(Connection connection, String movementType) throws SQLException {
        return findMovements(connection, null, null, movementType);
    }

    private K2639217_StockMovement mapResultSet(ResultSet rs) throws SQLException {
        K2639217_StockMovement movement = new K2639217_StockMovement();
        movement.setMovementId(rs.getLong("id"));
        movement.setProductId(rs.getLong("product_id"));
        movement.setProductCode(rs.getString("product_code"));
        movement.setProductName(rs.getString("product_name"));
        movement.setCategoryCode(rs.getString("category_code"));

        MovementType type = MovementType.valueOf(rs.getString("type"));
        movement.setMovementType(type);

        int prev = rs.getInt("previous_quantity");
        int next = rs.getInt("new_quantity");
        int qty = rs.getInt("quantity");
        movement.setPreviousQuantity(prev);
        movement.setNewQuantity(next);
        movement.setQuantityChange(next - prev);
        movement.setQuantity(qty);
        movement.setReason(rs.getString("reason"));

        long orderId = rs.getLong("related_order_id");
        if (!rs.wasNull()) {
            movement.setRelatedOrderId(orderId);
            movement.setOrderReference(String.valueOf(orderId));
        }

        long userId = rs.getLong("responsible_user_id");
        if (!rs.wasNull()) {
            movement.setResponsibleUserId(userId);
        }

        movement.setAdministrator(rs.getString("responsible_user"));
        Timestamp ts = rs.getTimestamp("create_ts");
        if (ts != null) {
            movement.setTimestamp(ts.toLocalDateTime());
        }
        return movement;
    }
}
