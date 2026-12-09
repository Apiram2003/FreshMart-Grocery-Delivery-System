package com.freshmart.repository;

import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCancellation;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_OrderStatusHistory;
import com.freshmart.model.K2639217_PaymentStatus;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Repository for {@code orders}, {@code order_items}, {@code order_category_summaries},
 * and {@code order_status_history} tables.
 * Preserves caller-owned JDBC connections and never commits, rolls back, or closes them.
 */
public class K2639217_OrderRepository {

    private static final DateTimeFormatter CODE_DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private static final String LOCK_CUSTOMER_CART =
            "SELECT id FROM carts WHERE customer_id = ? FOR UPDATE";

    private static final String BASE_ORDER_SELECT =
            "SELECT o.id, o.code, o.checkout_token, o.customer_id, o.customer_nic, o.customer_name, "
            + "o.customer_email, o.customer_contact, o.delivery_address, o.delivery_date, "
            + "o.delivery_slot_id, dts.slot_name, dts.start_time, dts.end_time, "
            + "o.instructions, o.status, o.payment_status, o.total_product_value, "
            + "o.total_discount, o.total_delivery_fee, o.total_tax, o.final_payable, "
            + "o.order_date, o.create_ts, o.update_ts "
            + "FROM orders o "
            + "LEFT JOIN delivery_time_slots dts ON o.delivery_slot_id = dts.id ";

    private static final String FIND_BY_ID = BASE_ORDER_SELECT + "WHERE o.id = ?";
    private static final String FIND_BY_ID_LOCKED = BASE_ORDER_SELECT + "WHERE o.id = ? FOR UPDATE";
    private static final String FIND_BY_CODE = BASE_ORDER_SELECT + "WHERE UPPER(o.code) = UPPER(?)";
    private static final String FIND_BY_TOKEN = BASE_ORDER_SELECT + "WHERE o.checkout_token = ?";

    private static final String UPDATE_ORDER_STATUS =
            "UPDATE orders SET status = ? WHERE id = ?";

    private static final String UPDATE_ORDER_STATUS_AND_PAYMENT =
            "UPDATE orders SET status = ?, payment_status = ? WHERE id = ?";

    private static final String FIND_STATUS_HISTORY =
            "SELECT id, order_id, from_status, to_status, changed_by, notes, create_ts "
            + "FROM order_status_history WHERE order_id = ? ORDER BY create_ts ASC, id ASC";

    private static final String INSERT_CANCELLATION =
            "INSERT INTO order_cancellations (order_id, reason_code, notes, responsible_user, stock_restored) "
            + "VALUES (?, ?, ?, ?, ?)";

    private static final String FIND_CANCELLATION_BY_ORDER =
            "SELECT id, order_id, reason_code, notes, responsible_user, stock_restored, create_ts "
            + "FROM order_cancellations WHERE order_id = ?";

    private final K2639217_PaymentRepository paymentRepository = new K2639217_PaymentRepository();

    public static final class OrderPage {
        private final List<K2639217_Order> items;
        private final int currentPage;
        private final int pageSize;
        private final int totalItems;
        private final int totalPages;

        public OrderPage(List<K2639217_Order> items, int currentPage, int pageSize,
                         int totalItems, int totalPages) {
            this.items = new ArrayList<>(items);
            this.currentPage = currentPage;
            this.pageSize = pageSize;
            this.totalItems = totalItems;
            this.totalPages = totalPages;
        }

        public List<K2639217_Order> getItems() {
            return new ArrayList<>(items);
        }

        public int getCurrentPage() {
            return currentPage;
        }

        public int getPageSize() {
            return pageSize;
        }

        public int getTotalItems() {
            return totalItems;
        }

        public int getTotalPages() {
            return totalPages;
        }
    }

    private static final String INSERT_ORDER =
            "INSERT INTO orders (code, checkout_token, customer_id, customer_nic, customer_name, "
            + "customer_email, customer_contact, delivery_address, delivery_date, delivery_slot_id, "
            + "instructions, status, payment_status, total_product_value, total_discount, "
            + "total_delivery_fee, total_tax, final_payable, order_date) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String UPDATE_ORDER_CODE =
            "UPDATE orders SET code = ? WHERE id = ?";

    private static final String INSERT_ORDER_ITEM =
            "INSERT INTO order_items (order_id, product_id, product_code, product_name, category_id, "
            + "unit_price, quantity, unit_of_measurement, discount, subtotal) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String FIND_ORDER_ITEMS =
            "SELECT oi.id, oi.order_id, oi.product_id, oi.product_code, oi.product_name, "
            + "oi.category_id, c.name AS category_name, oi.unit_price, oi.quantity, "
            + "oi.unit_of_measurement, oi.discount, oi.subtotal, oi.create_ts "
            + "FROM order_items oi "
            + "LEFT JOIN categories c ON oi.category_id = c.id "
            + "WHERE oi.order_id = ? ORDER BY oi.id ASC";

    private static final String INSERT_CATEGORY_SUMMARY =
            "INSERT INTO order_category_summaries (order_id, category_id, subtotal, discount, "
            + "discounted_subtotal, delivery_fee, tax_rate, tax_amount, payable_amount) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String FIND_CATEGORY_SUMMARIES =
            "SELECT ocs.id, ocs.order_id, ocs.category_id, c.name AS category_name, "
            + "ocs.subtotal, ocs.discount, ocs.discounted_subtotal, ocs.delivery_fee, "
            + "ocs.tax_rate, ocs.tax_amount, ocs.payable_amount, ocs.create_ts "
            + "FROM order_category_summaries ocs "
            + "INNER JOIN categories c ON ocs.category_id = c.id "
            + "WHERE ocs.order_id = ? ORDER BY ocs.id ASC";

    private static final String INSERT_STATUS_HISTORY =
            "INSERT INTO order_status_history (order_id, from_status, to_status, changed_by, notes) "
            + "VALUES (?, ?, ?, ?, ?)";

    public Long lockCustomerCart(Connection connection, long customerId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(LOCK_CUSTOMER_CART)) {
            stmt.setLong(1, customerId);
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getLong("id") : null;
            }
        }
    }

    public K2639217_Order findById(Connection connection, long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID)) {
            stmt.setLong(1, orderId);
            return executeSingleOrderQuery(connection, stmt);
        }
    }

    public K2639217_Order findByIdLocked(Connection connection, long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_ID_LOCKED)) {
            stmt.setLong(1, orderId);
            return executeSingleOrderQuery(connection, stmt);
        }
    }

    public void updateOrderStatus(Connection connection, long orderId,
                                  K2639217_OrderStatus status) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_ORDER_STATUS)) {
            stmt.setString(1, status.name());
            stmt.setLong(2, orderId);
            stmt.executeUpdate();
        }
    }

    public void updateOrderStatusAndPaymentStatus(Connection connection, long orderId,
                                                  K2639217_OrderStatus status,
                                                  K2639217_PaymentStatus paymentStatus) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(UPDATE_ORDER_STATUS_AND_PAYMENT)) {
            stmt.setString(1, status.name());
            stmt.setString(2, paymentStatus.name());
            stmt.setLong(3, orderId);
            stmt.executeUpdate();
        }
    }

    public void insertCancellation(Connection connection,
                                   K2639217_OrderCancellation cancellation) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(cancellation, "Cancellation must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_CANCELLATION, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setLong(1, cancellation.getOrderId());
            stmt.setString(2, cancellation.getReasonCode().name());
            if (cancellation.getNotes() != null && !cancellation.getNotes().isBlank()) {
                stmt.setString(3, cancellation.getNotes().trim());
            } else {
                stmt.setNull(3, Types.VARCHAR);
            }
            stmt.setString(4, cancellation.getResponsibleUser());
            stmt.setInt(5, cancellation.isStockRestored() ? 1 : 0);
            stmt.executeUpdate();
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (keys.next()) {
                    cancellation.setId(keys.getLong(1));
                }
            }
        }
    }

    public K2639217_OrderCancellation findCancellationByOrderId(Connection connection,
                                                                long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(FIND_CANCELLATION_BY_ORDER)) {
            stmt.setLong(1, orderId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                K2639217_OrderCancellation c = new K2639217_OrderCancellation();
                c.setId(rs.getLong("id"));
                c.setOrderId(rs.getLong("order_id"));
                c.setReasonCode(K2639217_CancellationReason.fromDbValue(rs.getString("reason_code")));
                c.setNotes(rs.getString("notes"));
                c.setResponsibleUser(rs.getString("responsible_user"));
                c.setStockRestored(rs.getInt("stock_restored") == 1);
                Timestamp ts = rs.getTimestamp("create_ts");
                if (ts != null) {
                    c.setCreatedAt(ts.toLocalDateTime());
                }
                return c;
            }
        }
    }

    public List<K2639217_OrderStatusHistory> findStatusHistory(Connection connection,
                                                               long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        List<K2639217_OrderStatusHistory> history = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_STATUS_HISTORY)) {
            stmt.setLong(1, orderId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_OrderStatusHistory h = new K2639217_OrderStatusHistory();
                    h.setId(rs.getLong("id"));
                    h.setOrderId(rs.getLong("order_id"));
                    String from = rs.getString("from_status");
                    h.setFromStatus(from != null ? K2639217_OrderStatus.fromDbValue(from) : null);
                    h.setToStatus(K2639217_OrderStatus.fromDbValue(rs.getString("to_status")));
                    h.setChangedBy(rs.getString("changed_by"));
                    h.setNotes(rs.getString("notes"));
                    Timestamp ts = rs.getTimestamp("create_ts");
                    if (ts != null) {
                        h.setCreatedAt(ts.toLocalDateTime());
                    }
                    history.add(h);
                }
            }
        }
        return history;
    }

    public OrderPage findOrders(Connection connection, Long customerId, String searchTerm,
                                K2639217_OrderStatus status, K2639217_PaymentStatus paymentStatus,
                                LocalDate deliveryDate, LocalDate orderFromDate, LocalDate orderToDate,
                                int page, int pageSize) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();

        if (customerId != null) {
            where.append(" AND o.customer_id = ?");
            params.add(customerId);
        }
        if (searchTerm != null && !searchTerm.isBlank()) {
            String term = searchTerm.trim();
            where.append(" AND (UPPER(o.code) LIKE UPPER(?) OR LOWER(o.customer_name) LIKE LOWER(?) OR CAST(o.customer_id AS CHAR) = ?)");
            params.add("%" + term + "%");
            params.add("%" + term + "%");
            params.add(term);
        }
        if (status != null) {
            where.append(" AND o.status = ?");
            params.add(status.name());
        }
        if (paymentStatus != null) {
            where.append(" AND o.payment_status = ?");
            params.add(paymentStatus.name());
        }
        if (deliveryDate != null) {
            where.append(" AND o.delivery_date = ?");
            params.add(Date.valueOf(deliveryDate));
        }
        if (orderFromDate != null) {
            where.append(" AND o.order_date >= ?");
            params.add(Date.valueOf(orderFromDate));
        }
        if (orderToDate != null) {
            where.append(" AND o.order_date <= ?");
            params.add(Date.valueOf(orderToDate));
        }

        int totalItems = 0;
        String countSql = "SELECT COUNT(*) FROM orders o" + where;
        try (PreparedStatement countStmt = connection.prepareStatement(countSql)) {
            bindParams(countStmt, params);
            try (ResultSet rs = countStmt.executeQuery()) {
                if (rs.next()) {
                    totalItems = rs.getInt(1);
                }
            }
        }

        int effectiveSize = pageSize > 0 ? pageSize : 20;
        int totalPages = totalItems == 0 ? 1 : (int) Math.ceil((double) totalItems / effectiveSize);
        int safePage = Math.max(1, Math.min(page, totalPages));
        int offset = (safePage - 1) * effectiveSize;

        String dataSql = BASE_ORDER_SELECT + where + " ORDER BY o.create_ts DESC, o.id DESC LIMIT ? OFFSET ?";
        List<K2639217_Order> orders = new ArrayList<>();
        try (PreparedStatement dataStmt = connection.prepareStatement(dataSql)) {
            List<Object> dataParams = new ArrayList<>(params);
            dataParams.add(effectiveSize);
            dataParams.add(offset);
            bindParams(dataStmt, dataParams);
            try (ResultSet rs = dataStmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_Order order = mapOrderRow(rs);
                    order.setItems(findOrderItems(connection, order.getOrderId()));
                    orders.add(order);
                }
            }
        }
        return new OrderPage(orders, safePage, effectiveSize, totalItems, totalPages);
    }

    private void bindParams(PreparedStatement stmt, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            Object val = params.get(i);
            if (val instanceof Long) {
                stmt.setLong(i + 1, (Long) val);
            } else if (val instanceof Integer) {
                stmt.setInt(i + 1, (Integer) val);
            } else if (val instanceof Date) {
                stmt.setDate(i + 1, (Date) val);
            } else {
                stmt.setString(i + 1, val.toString());
            }
        }
    }

    public K2639217_Order findByOrderCode(Connection connection, String orderCode) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (orderCode == null || orderCode.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_CODE)) {
            stmt.setString(1, orderCode.trim());
            return executeSingleOrderQuery(connection, stmt);
        }
    }

    public K2639217_Order findByCheckoutToken(Connection connection, String checkoutToken) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (checkoutToken == null || checkoutToken.isBlank()) {
            return null;
        }
        try (PreparedStatement stmt = connection.prepareStatement(FIND_BY_TOKEN)) {
            stmt.setString(1, checkoutToken.trim());
            return executeSingleOrderQuery(connection, stmt);
        }
    }

    public void insertOrderHeader(Connection connection, K2639217_Order order,
                                  LocalDate businessDate) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(order, "Order must not be null.");
        Objects.requireNonNull(businessDate, "Business date must not be null.");

        String tempCode = "TMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 15);
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_ORDER, Statement.RETURN_GENERATED_KEYS)) {
            stmt.setString(1, tempCode);
            stmt.setString(2, order.getCheckoutToken());
            stmt.setLong(3, order.getCustomerId());
            stmt.setString(4, order.getCustomerNic());
            stmt.setString(5, order.getCustomerName());
            stmt.setString(6, order.getCustomerEmail());
            stmt.setString(7, order.getCustomerContact());
            stmt.setString(8, order.getDeliveryAddress());
            stmt.setDate(9, Date.valueOf(order.getDeliveryDate()));
            if (order.getDeliverySlotId() != null) {
                stmt.setLong(10, order.getDeliverySlotId());
            } else {
                stmt.setNull(10, Types.BIGINT);
            }
            if (order.getInstructions() != null && !order.getInstructions().isBlank()) {
                stmt.setString(11, order.getInstructions().trim());
            } else {
                stmt.setNull(11, Types.VARCHAR);
            }
            stmt.setString(12, order.getStatus().name());
            stmt.setString(13, order.getPaymentStatus().name());
            stmt.setBigDecimal(14, order.getTotalProductValue());
            stmt.setBigDecimal(15, order.getTotalDiscount());
            stmt.setBigDecimal(16, order.getTotalDeliveryFee());
            stmt.setBigDecimal(17, order.getTotalTax());
            stmt.setBigDecimal(18, order.getFinalPayable());
            stmt.setDate(19, Date.valueOf(businessDate));
            stmt.executeUpdate();

            long generatedId;
            try (ResultSet keys = stmt.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("Failed to retrieve generated order ID.");
                }
                generatedId = keys.getLong(1);
            }

            String publicCode = String.format("ORD-%s-%06d", businessDate.format(CODE_DATE_FORMAT), generatedId);
            try (PreparedStatement codeStmt = connection.prepareStatement(UPDATE_ORDER_CODE)) {
                codeStmt.setString(1, publicCode);
                codeStmt.setLong(2, generatedId);
                codeStmt.executeUpdate();
            }

            order.setOrderId(generatedId);
            order.setOrderCode(publicCode);
            order.setOrderDate(businessDate);
        }
    }

    public void insertOrderItems(Connection connection, long orderId,
                                 List<K2639217_OrderItem> items) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(items, "Order items must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_ORDER_ITEM, Statement.RETURN_GENERATED_KEYS)) {
            for (K2639217_OrderItem item : items) {
                stmt.setLong(1, orderId);
                stmt.setLong(2, item.getProductId());
                stmt.setString(3, item.getProductCode());
                stmt.setString(4, item.getProductName());
                if (item.getCategoryId() != null) {
                    stmt.setLong(5, item.getCategoryId());
                } else {
                    stmt.setNull(5, Types.BIGINT);
                }
                stmt.setBigDecimal(6, item.getUnitPrice());
                stmt.setInt(7, item.getQuantity());
                stmt.setString(8, item.getUnitOfMeasurement());
                stmt.setBigDecimal(9, item.getDiscount());
                stmt.setBigDecimal(10, item.getSubtotal());
                stmt.executeUpdate();
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        item.setId(keys.getLong(1));
                        item.setOrderId(orderId);
                    }
                }
            }
        }
    }

    public void insertOrderCategorySummaries(Connection connection, long orderId,
                                             List<K2639217_OrderCategorySummary> summaries) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(summaries, "Category summaries must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_CATEGORY_SUMMARY, Statement.RETURN_GENERATED_KEYS)) {
            for (K2639217_OrderCategorySummary s : summaries) {
                stmt.setLong(1, orderId);
                stmt.setLong(2, s.getCategoryId());
                stmt.setBigDecimal(3, s.getSubtotal());
                stmt.setBigDecimal(4, s.getDiscount());
                stmt.setBigDecimal(5, s.getDiscountedSubtotal());
                stmt.setBigDecimal(6, s.getDeliveryFee());
                stmt.setBigDecimal(7, s.getTaxRate());
                stmt.setBigDecimal(8, s.getTaxAmount());
                stmt.setBigDecimal(9, s.getPayableAmount());
                stmt.executeUpdate();
                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        s.setId(keys.getLong(1));
                        s.setOrderId(orderId);
                    }
                }
            }
        }
    }

    public void insertOrderStatusHistory(Connection connection, long orderId,
                                         K2639217_OrderStatus fromStatus,
                                         K2639217_OrderStatus toStatus,
                                         String changedBy, String notes) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(toStatus, "Target status must not be null.");
        try (PreparedStatement stmt = connection.prepareStatement(INSERT_STATUS_HISTORY)) {
            stmt.setLong(1, orderId);
            if (fromStatus != null) {
                stmt.setString(2, fromStatus.name());
            } else {
                stmt.setNull(2, Types.VARCHAR);
            }
            stmt.setString(3, toStatus.name());
            stmt.setString(4, changedBy);
            if (notes != null && !notes.isBlank()) {
                stmt.setString(5, notes.trim());
            } else {
                stmt.setNull(5, Types.VARCHAR);
            }
            stmt.executeUpdate();
        }
    }

    public List<K2639217_OrderItem> findOrderItems(Connection connection, long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        List<K2639217_OrderItem> items = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_ORDER_ITEMS)) {
            stmt.setLong(1, orderId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_OrderItem item = new K2639217_OrderItem();
                    item.setId(rs.getLong("id"));
                    item.setOrderId(rs.getLong("order_id"));
                    item.setProductId(rs.getLong("product_id"));
                    item.setProductCode(rs.getString("product_code"));
                    item.setProductName(rs.getString("product_name"));
                    long catId = rs.getLong("category_id");
                    item.setCategoryId(rs.wasNull() ? null : catId);
                    item.setCategoryName(rs.getString("category_name"));
                    item.setUnitPrice(rs.getBigDecimal("unit_price"));
                    item.setQuantity(rs.getInt("quantity"));
                    item.setUnitOfMeasurement(rs.getString("unit_of_measurement"));
                    item.setDiscount(rs.getBigDecimal("discount"));
                    item.setSubtotal(rs.getBigDecimal("subtotal"));
                    Timestamp ts = rs.getTimestamp("create_ts");
                    if (ts != null) {
                        item.setCreatedAt(ts.toLocalDateTime());
                    }
                    items.add(item);
                }
            }
        }
        return items;
    }

    public List<K2639217_OrderCategorySummary> findOrderCategorySummaries(Connection connection,
                                                                          long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        List<K2639217_OrderCategorySummary> summaries = new ArrayList<>();
        try (PreparedStatement stmt = connection.prepareStatement(FIND_CATEGORY_SUMMARIES)) {
            stmt.setLong(1, orderId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    K2639217_OrderCategorySummary s = new K2639217_OrderCategorySummary();
                    s.setId(rs.getLong("id"));
                    s.setOrderId(rs.getLong("order_id"));
                    s.setCategoryId(rs.getLong("category_id"));
                    s.setCategoryName(rs.getString("category_name"));
                    s.setSubtotal(rs.getBigDecimal("subtotal"));
                    s.setDiscount(rs.getBigDecimal("discount"));
                    s.setDiscountedSubtotal(rs.getBigDecimal("discounted_subtotal"));
                    s.setDeliveryFee(rs.getBigDecimal("delivery_fee"));
                    s.setTaxRate(rs.getBigDecimal("tax_rate"));
                    s.setTaxAmount(rs.getBigDecimal("tax_amount"));
                    s.setPayableAmount(rs.getBigDecimal("payable_amount"));
                    Timestamp ts = rs.getTimestamp("create_ts");
                    if (ts != null) {
                        s.setCreatedAt(ts.toLocalDateTime());
                    }
                    summaries.add(s);
                }
            }
        }
        return summaries;
    }

    private K2639217_Order executeSingleOrderQuery(Connection connection,
                                                 PreparedStatement stmt) throws SQLException {
        try (ResultSet rs = stmt.executeQuery()) {
            if (!rs.next()) {
                return null;
            }
            K2639217_Order order = mapOrderRow(rs);
            order.setItems(findOrderItems(connection, order.getOrderId()));
            order.setCategorySummaries(findOrderCategorySummaries(connection, order.getOrderId()));
            order.setStatusHistories(findStatusHistory(connection, order.getOrderId()));
            order.setCancellation(findCancellationByOrderId(connection, order.getOrderId()));
            order.setPayment(paymentRepository.findByOrderId(connection, order.getOrderId()));
            return order;
        }
    }

    private K2639217_Order mapOrderRow(ResultSet rs) throws SQLException {
        K2639217_Order order = new K2639217_Order();
        order.setOrderId(rs.getLong("id"));
        order.setOrderCode(rs.getString("code"));
        order.setCheckoutToken(rs.getString("checkout_token"));
        order.setCustomerId(rs.getLong("customer_id"));
        order.setCustomerNic(rs.getString("customer_nic"));
        order.setCustomerName(rs.getString("customer_name"));
        order.setCustomerEmail(rs.getString("customer_email"));
        order.setCustomerContact(rs.getString("customer_contact"));
        order.setDeliveryAddress(rs.getString("delivery_address"));
        Date delivDate = rs.getDate("delivery_date");
        if (delivDate != null) {
            order.setDeliveryDate(delivDate.toLocalDate());
        }
        long slotId = rs.getLong("delivery_slot_id");
        order.setDeliverySlotId(rs.wasNull() ? null : slotId);
        order.setDeliverySlotName(rs.getString("slot_name"));
        Time startTime = rs.getTime("start_time");
        Time endTime = rs.getTime("end_time");
        if (startTime != null) {
            order.setSlotStartTime(startTime.toLocalTime());
        }
        if (endTime != null) {
            order.setSlotEndTime(endTime.toLocalTime());
        }
        order.setInstructions(rs.getString("instructions"));
        order.setStatus(K2639217_OrderStatus.fromDbValue(rs.getString("status")));
        order.setPaymentStatus(K2639217_PaymentStatus.fromDbValue(rs.getString("payment_status")));
        order.setTotalProductValue(rs.getBigDecimal("total_product_value"));
        order.setTotalDiscount(rs.getBigDecimal("total_discount"));
        order.setTotalDeliveryFee(rs.getBigDecimal("total_delivery_fee"));
        order.setTotalTax(rs.getBigDecimal("total_tax"));
        order.setFinalPayable(rs.getBigDecimal("final_payable"));
        Date orderDate = rs.getDate("order_date");
        if (orderDate != null) {
            order.setOrderDate(orderDate.toLocalDate());
        }
        Timestamp createTs = rs.getTimestamp("create_ts");
        Timestamp updateTs = rs.getTimestamp("update_ts");
        if (createTs != null) {
            order.setCreatedAt(createTs.toLocalDateTime());
        }
        if (updateTs != null) {
            order.setUpdatedAt(updateTs.toLocalDateTime());
        }
        return order;
    }
}
