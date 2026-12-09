package com.freshmart.repository;

import com.freshmart.model.K2639217_Category;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Repository for {@code categories} table operations.
 * Preserves the four fixed categories (id, name, prefix) and only updates permitted rules.
 */
public class K2639217_CategoryRepository {

    private static final String SELECT_COLUMNS =
            "SELECT id, name, prefix, description, minimum_order, delivery_fee, "
            + "discount_rate, tax_rate, create_ts, update_ts FROM categories";

    private static final String FIND_ALL =
            SELECT_COLUMNS + " ORDER BY id";

    private static final String FIND_ALL_LOCKED =
            SELECT_COLUMNS + " ORDER BY id FOR UPDATE";

    private static final String FIND_BY_ID =
            SELECT_COLUMNS + " WHERE id = ?";

    private static final String FIND_BY_PREFIX =
            SELECT_COLUMNS + " WHERE UPPER(prefix) = UPPER(?)";

    private static final String UPDATE_DESCRIPTION =
            "UPDATE categories SET description = ? WHERE UPPER(prefix) = UPPER(?)";

    private static final String UPDATE_MINIMUM_ORDER =
            "UPDATE categories SET minimum_order = ? WHERE UPPER(prefix) = UPPER(?)";

    private static final String UPDATE_DELIVERY_FEE =
            "UPDATE categories SET delivery_fee = ? WHERE UPPER(prefix) = UPPER(?)";

    private static final String UPDATE_DISCOUNT =
            "UPDATE categories SET discount_rate = ? WHERE UPPER(prefix) = UPPER(?)";

    private static final String UPDATE_TAX =
            "UPDATE categories SET tax_rate = ? WHERE UPPER(prefix) = UPPER(?)";

    private static void requireConnection(Connection connection) {
        Objects.requireNonNull(connection, "Database connection must not be null.");
    }

    public List<K2639217_Category> findAll(Connection connection) throws SQLException {
        requireConnection(connection);
        List<K2639217_Category> categories = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ALL);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                categories.add(mapResultSet(rs));
            }
        }
        return categories;
    }

    public List<K2639217_Category> findAllLocked(Connection connection) throws SQLException {
        requireConnection(connection);
        List<K2639217_Category> categories = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ALL_LOCKED);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                categories.add(mapResultSet(rs));
            }
        }
        return categories;
    }

    public K2639217_Category findById(Connection connection, long id) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID)) {
            stmt.setLong(1, id);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    public K2639217_Category findByPrefix(Connection connection, String codePrefix) throws SQLException {
        requireConnection(connection);
        if (codePrefix == null || codePrefix.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_PREFIX)) {
            stmt.setString(1, codePrefix.trim());
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    return mapResultSet(rs);
                }
            }
        }
        return null;
    }

    public boolean updateDescription(Connection connection, String codePrefix, String newDescription) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_DESCRIPTION)) {
            stmt.setString(1, newDescription);
            stmt.setString(2, codePrefix.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateMinimumOrder(Connection connection, String codePrefix, BigDecimal newMinimumOrder) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_MINIMUM_ORDER)) {
            stmt.setBigDecimal(1, newMinimumOrder);
            stmt.setString(2, codePrefix.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateDeliveryFee(Connection connection, String codePrefix, BigDecimal newDeliveryFee) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_DELIVERY_FEE)) {
            stmt.setBigDecimal(1, newDeliveryFee);
            stmt.setString(2, codePrefix.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateDiscount(Connection connection, String codePrefix, BigDecimal newDiscount) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_DISCOUNT)) {
            stmt.setBigDecimal(1, newDiscount);
            stmt.setString(2, codePrefix.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    public boolean updateTax(Connection connection, String codePrefix, BigDecimal newTax) throws SQLException {
        requireConnection(connection);
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_TAX)) {
            stmt.setBigDecimal(1, newTax);
            stmt.setString(2, codePrefix.trim());
            return stmt.executeUpdate() > 0;
        }
    }

    private K2639217_Category mapResultSet(ResultSet rs) throws SQLException {
        K2639217_Category category = new K2639217_Category(
                rs.getLong("id"),
                rs.getString("prefix"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getBigDecimal("delivery_fee"),
                rs.getBigDecimal("minimum_order"),
                rs.getBigDecimal("discount_rate"),
                rs.getBigDecimal("tax_rate")
        );
        Timestamp createTs = rs.getTimestamp("create_ts");
        if (createTs != null) category.setCreateTs(createTs.toLocalDateTime());
        Timestamp updateTs = rs.getTimestamp("update_ts");
        if (updateTs != null) category.setUpdateTs(updateTs.toLocalDateTime());
        return category;
    }
}
