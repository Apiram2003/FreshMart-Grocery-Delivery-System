package com.freshmart.repository;

import com.freshmart.model.K2639217_Payment;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Repository for {@code payments} table persistence (Cash on Delivery confirmations).
 * Preserves caller-owned JDBC connections.
 */
public class K2639217_PaymentRepository {

    private static final String INSERT_PAYMENT =
            "INSERT INTO payments (order_id, amount, method, paid_at, confirmed_by, notes) "
            + "VALUES (?, ?, ?, ?, ?, ?)";

    private static final String FIND_BY_ORDER_ID =
            "SELECT id, order_id, amount, method, paid_at, confirmed_by, notes, create_ts "
            + "FROM payments WHERE order_id = ?";

    public void insertPayment(Connection connection, K2639217_Payment payment) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(payment, "Payment must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_PAYMENT, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, payment.getOrderId());
            stmt.setBigDecimal(2, payment.getAmount());
            stmt.setString(3, K2639217_Payment.METHOD_COD);
            LocalDateTime paidAt = payment.getPaidAt() != null ? payment.getPaidAt() : LocalDateTime.now();
            stmt.setTimestamp(4, Timestamp.valueOf(paidAt));
            stmt.setString(5, payment.getConfirmedBy());
            if (payment.getNotes() != null && !payment.getNotes().isBlank()) {
                stmt.setString(6, payment.getNotes().trim());
            } else {
                stmt.setNull(6, Types.VARCHAR);
            }
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    payment.setPaymentId(keys.getLong(1));
                    payment.setPaidAt(paidAt);
                }
            }
        }
    }

    public K2639217_Payment findByOrderId(Connection connection, long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ORDER_ID)) {
            stmt.setLong(1, orderId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                K2639217_Payment p = new K2639217_Payment();
                p.setPaymentId(rs.getLong("id"));
                p.setOrderId(rs.getLong("order_id"));
                p.setAmount(rs.getBigDecimal("amount"));
                p.setMethod(rs.getString("method"));
                Timestamp paidAt = rs.getTimestamp("paid_at");
                if (paidAt != null) {
                    p.setPaidAt(paidAt.toLocalDateTime());
                }
                p.setConfirmedBy(rs.getString("confirmed_by"));
                p.setNotes(rs.getString("notes"));
                Timestamp createTs = rs.getTimestamp("create_ts");
                if (createTs != null) {
                    p.setCreatedAt(createTs.toLocalDateTime());
                }
                return p;
            }
        }
    }
}
