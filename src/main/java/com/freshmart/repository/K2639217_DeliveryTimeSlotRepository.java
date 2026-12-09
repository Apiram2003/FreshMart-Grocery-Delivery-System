package com.freshmart.repository;

import com.freshmart.model.K2639217_DeliveryTimeSlot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Repository for {@code delivery_time_slots} table lookups and row locking.
 */
public class K2639217_DeliveryTimeSlotRepository {

    private static final String BASE_SELECT =
            "SELECT id, slot_name, start_time, end_time, is_active, create_ts "
            + "FROM delivery_time_slots ";

    private static final String FIND_ACTIVE =
            BASE_SELECT + "WHERE is_active = 1 ORDER BY start_time ASC";

    private static final String FIND_BY_ID =
            BASE_SELECT + "WHERE id = ?";

    private static final String FIND_BY_ID_LOCKED =
            BASE_SELECT + "WHERE id = ? FOR UPDATE";

    public List<K2639217_DeliveryTimeSlot> findActiveSlots(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        List<K2639217_DeliveryTimeSlot> slots = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ACTIVE);
             ResultSet rs = stmt.executeQuery()) {
            while (rs.next()) {
                slots.add(mapRow(rs));
            }
        }
        return slots;
    }

    public K2639217_DeliveryTimeSlot findById(Connection connection, long slotId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID)) {
            stmt.setLong(1, slotId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public K2639217_DeliveryTimeSlot findByIdLocked(Connection connection, long slotId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID_LOCKED)) {
            stmt.setLong(1, slotId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    private K2639217_DeliveryTimeSlot mapRow(ResultSet rs) throws SQLException {
        Time start = rs.getTime("start_time");
        Time end = rs.getTime("end_time");
        Timestamp createTs = rs.getTimestamp("create_ts");
        return new K2639217_DeliveryTimeSlot(
                rs.getLong("id"),
                rs.getString("slot_name"),
                start != null ? start.toLocalTime() : null,
                end != null ? end.toLocalTime() : null,
                rs.getBoolean("is_active"),
                createTs != null ? createTs.toLocalDateTime() : null
        );
    }
}
