package com.freshmart.repository;

import com.freshmart.model.K2639217_AdminDashboardData;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CustomerDashboardData;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Parameterized SQL aggregation repository for Administrator, Customer, and Guest dashboards (M13).
 * Uses COUNT, SUM, CASE, and GROUP BY queries without loading full tables into memory.
 * Preserves caller-owned JDBC connections.
 */
public class K2639217_DashboardRepository {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private static final String EFFECTIVE_STATUS_EXPR =
            "CASE "
            + "WHEN p.manual_stock_status_override = 'OUT_OF_STOCK' OR p.stock_status = 'OUT_OF_STOCK' THEN 'OUT_OF_STOCK' "
            + "WHEN p.manual_stock_status_override = 'LOW_STOCK' OR p.stock_status = 'LOW_STOCK' THEN 'LOW_STOCK' "
            + "ELSE 'IN_STOCK' END";

    private static final String PRODUCT_STATS_SQL =
            "SELECT COUNT(*) AS total_active, "
            + "COALESCE(SUM(CASE WHEN (" + EFFECTIVE_STATUS_EXPR + ") = 'IN_STOCK' THEN 1 ELSE 0 END), 0) AS in_stock, "
            + "COALESCE(SUM(CASE WHEN (" + EFFECTIVE_STATUS_EXPR + ") = 'LOW_STOCK' THEN 1 ELSE 0 END), 0) AS low_stock, "
            + "COALESCE(SUM(CASE WHEN (" + EFFECTIVE_STATUS_EXPR + ") = 'OUT_OF_STOCK' THEN 1 ELSE 0 END), 0) AS out_of_stock "
            + "FROM products p WHERE p.soft_delete = 0";

    private static final String CATEGORY_COUNT_SQL = "SELECT COUNT(*) FROM categories";
    private static final String CUSTOMER_COUNT_SQL = "SELECT COUNT(*) FROM customers";

    private static final String ORDER_STATS_SQL =
            "SELECT COUNT(*) AS total_orders, "
            + "COALESCE(SUM(CASE WHEN o.status = 'CONFIRMED' THEN 1 ELSE 0 END), 0) AS confirmed_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status = 'PROCESSING' THEN 1 ELSE 0 END), 0) AS processing_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status = 'PACKED' THEN 1 ELSE 0 END), 0) AS packed_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status = 'OUT_FOR_DELIVERY' THEN 1 ELSE 0 END), 0) AS out_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status = 'DELIVERED' THEN 1 ELSE 0 END), 0) AS delivered_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status = 'CANCELLED' THEN 1 ELSE 0 END), 0) AS cancelled_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status NOT IN ('DELIVERED', 'CANCELLED') THEN 1 ELSE 0 END), 0) AS active_cnt, "
            + "COALESCE(SUM(CASE WHEN o.order_date = ? THEN 1 ELSE 0 END), 0) AS today_new_cnt, "
            + "COALESCE(SUM(CASE WHEN o.delivery_date = ? AND o.status NOT IN ('DELIVERED', 'CANCELLED') THEN 1 ELSE 0 END), 0) AS today_deliv_cnt, "
            + "COALESCE(SUM(CASE WHEN o.delivery_date >= ? AND o.status NOT IN ('DELIVERED', 'CANCELLED') THEN 1 ELSE 0 END), 0) AS upcoming_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status NOT IN ('DELIVERED', 'CANCELLED') "
            + "AND (o.delivery_date < ? OR (o.delivery_date = ? AND dts.end_time < ?)) THEN 1 ELSE 0 END), 0) AS overdue_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status <> 'CANCELLED' AND o.payment_status = 'UNPAID' THEN o.final_payable ELSE 0.00 END), 0.00) AS outstanding_cod "
            + "FROM orders o LEFT JOIN delivery_time_slots dts ON o.delivery_slot_id = dts.id";

    private static final String COLLECTED_REVENUE_SQL =
            "SELECT "
            + "COALESCE(SUM(p.amount), 0.00) AS total_rev, "
            + "COALESCE(SUM(CASE WHEN DATE(p.paid_at) = ? THEN p.amount ELSE 0.00 END), 0.00) AS today_rev, "
            + "COALESCE(SUM(CASE WHEN p.paid_at >= ? AND p.paid_at < ? THEN p.amount ELSE 0.00 END), 0.00) AS month_rev "
            + "FROM payments p INNER JOIN orders o ON p.order_id = o.id "
            + "WHERE o.status = 'DELIVERED' AND o.payment_status = 'PAID'";

    private static final String WEEKLY_ORDERS_SQL =
            "SELECT o.order_date, COUNT(*) AS cnt FROM orders o "
            + "WHERE o.order_date >= ? AND o.order_date <= ? "
            + "GROUP BY o.order_date ORDER BY o.order_date ASC";

    private static final String WEEKLY_REVENUE_SQL =
            "SELECT DATE(p.paid_at) AS pay_date, COALESCE(SUM(p.amount), 0.00) AS rev "
            + "FROM payments p INNER JOIN orders o ON p.order_id = o.id "
            + "WHERE o.status = 'DELIVERED' AND o.payment_status = 'PAID' "
            + "AND DATE(p.paid_at) >= ? AND DATE(p.paid_at) <= ? "
            + "GROUP BY DATE(p.paid_at) ORDER BY pay_date ASC";

    private static final String CATEGORY_PRODUCT_DIST_SQL =
            "SELECT c.name, COUNT(p.id) AS cnt "
            + "FROM categories c LEFT JOIN products p ON p.category_id = c.id AND p.soft_delete = 0 "
            + "GROUP BY c.id, c.name ORDER BY c.id ASC";

    private static final String INVENTORY_ALERTS_SQL =
            "SELECT p.id, p.code, p.name, p.unit_price, p.stock_quantity, p.stock_status, "
            + "p.low_stock_threshold, p.manual_stock_status_override, p.soft_delete, p.unit_of_measurement, "
            + "c.id AS cat_id, c.prefix AS cat_prefix, c.name AS cat_name "
            + "FROM products p INNER JOIN categories c ON p.category_id = c.id "
            + "WHERE p.soft_delete = 0 AND (" + EFFECTIVE_STATUS_EXPR + ") IN ('OUT_OF_STOCK', 'LOW_STOCK') "
            + "ORDER BY CASE WHEN (" + EFFECTIVE_STATUS_EXPR + ") = 'OUT_OF_STOCK' THEN 0 ELSE 1 END, "
            + "p.stock_quantity ASC, p.name ASC LIMIT 8";

    private static final String RECENT_MOVEMENTS_SQL =
            "SELECT sm.id, sm.product_id, p.code AS product_code, p.name AS product_name, "
            + "sm.type, sm.quantity, sm.previous_quantity, sm.new_quantity, sm.reason, sm.create_ts "
            + "FROM stock_movements sm INNER JOIN products p ON sm.product_id = p.id "
            + "ORDER BY sm.create_ts DESC, sm.id DESC LIMIT 6";

    private static final String DELIVERY_SCHEDULE_SQL =
            "SELECT o.id, o.code, o.customer_id, o.customer_name, o.delivery_date, o.delivery_slot_id, "
            + "dts.slot_name, dts.start_time, dts.end_time, o.status, o.payment_status, o.final_payable, o.order_date "
            + "FROM orders o LEFT JOIN delivery_time_slots dts ON o.delivery_slot_id = dts.id "
            + "WHERE o.status NOT IN ('DELIVERED', 'CANCELLED') "
            + "ORDER BY o.delivery_date ASC, dts.start_time ASC, o.id ASC LIMIT 8";

    private static final String RECENT_ORDERS_SQL =
            "SELECT o.id, o.code, o.customer_id, o.customer_name, o.delivery_date, o.delivery_slot_id, "
            + "dts.slot_name, dts.start_time, dts.end_time, o.status, o.payment_status, o.final_payable, o.order_date "
            + "FROM orders o LEFT JOIN delivery_time_slots dts ON o.delivery_slot_id = dts.id "
            + "ORDER BY o.create_ts DESC, o.id DESC LIMIT 5";

    private static final String CUSTOMER_ORDER_STATS_SQL =
            "SELECT COUNT(*) AS total_orders, "
            + "COALESCE(SUM(CASE WHEN o.status NOT IN ('DELIVERED', 'CANCELLED') THEN 1 ELSE 0 END), 0) AS active_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status = 'DELIVERED' THEN 1 ELSE 0 END), 0) AS delivered_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status = 'CANCELLED' THEN 1 ELSE 0 END), 0) AS cancelled_cnt, "
            + "COALESCE(SUM(CASE WHEN o.status = 'DELIVERED' AND o.payment_status = 'PAID' THEN o.total_discount ELSE 0.00 END), 0.00) AS savings, "
            + "COALESCE(SUM(CASE WHEN o.status <> 'CANCELLED' AND o.payment_status = 'UNPAID' THEN o.final_payable ELSE 0.00 END), 0.00) AS outstanding "
            + "FROM orders o WHERE o.customer_id = ?";

    private static final String CUSTOMER_SPENDING_SQL =
            "SELECT COALESCE(SUM(p.amount), 0.00) FROM payments p "
            + "INNER JOIN orders o ON p.order_id = o.id "
            + "WHERE o.customer_id = ? AND o.status = 'DELIVERED' AND o.payment_status = 'PAID'";

    private static final String CUSTOMER_CART_COUNTS_SQL =
            "SELECT COUNT(ci.id) AS distinct_cnt, COALESCE(SUM(ci.quantity), 0) AS total_units "
            + "FROM carts c INNER JOIN cart_items ci ON ci.cart_id = c.id "
            + "WHERE c.customer_id = ?";

    private static final String CUSTOMER_RECENT_ORDERS_SQL =
            "SELECT o.id, o.code, o.customer_id, o.customer_name, o.delivery_date, o.delivery_slot_id, "
            + "dts.slot_name, dts.start_time, dts.end_time, o.status, o.payment_status, o.final_payable, o.order_date "
            + "FROM orders o LEFT JOIN delivery_time_slots dts ON o.delivery_slot_id = dts.id "
            + "WHERE o.customer_id = ? ORDER BY o.create_ts DESC, o.id DESC LIMIT 5";

    private static final String CUSTOMER_UPCOMING_DELIVERY_SQL =
            "SELECT o.id, o.code, o.customer_id, o.customer_name, o.delivery_address, o.delivery_date, "
            + "o.delivery_slot_id, dts.slot_name, dts.start_time, dts.end_time, o.status, o.payment_status, o.final_payable, o.order_date "
            + "FROM orders o LEFT JOIN delivery_time_slots dts ON o.delivery_slot_id = dts.id "
            + "WHERE o.customer_id = ? AND o.status NOT IN ('DELIVERED', 'CANCELLED') "
            + "ORDER BY o.delivery_date ASC, dts.start_time ASC, o.id ASC LIMIT 1";

    private static final String CUSTOMER_WEEKLY_ORDERS_SQL =
            "SELECT o.order_date, COUNT(*) AS cnt FROM orders o "
            + "WHERE o.customer_id = ? AND o.order_date >= ? AND o.order_date <= ? "
            + "GROUP BY o.order_date ORDER BY o.order_date ASC";

    private static final String PUBLIC_IN_STOCK_SAMPLE_SQL =
            "SELECT p.id, p.code, p.name, p.unit_price, p.stock_quantity, p.stock_status, "
            + "p.low_stock_threshold, p.manual_stock_status_override, p.soft_delete, p.unit_of_measurement, "
            + "c.id AS cat_id, c.prefix AS cat_prefix, c.name AS cat_name "
            + "FROM products p INNER JOIN categories c ON p.category_id = c.id "
            + "WHERE p.soft_delete = 0 AND (" + EFFECTIVE_STATUS_EXPR + ") = 'IN_STOCK' AND p.stock_quantity > 0 "
            + "ORDER BY p.id ASC LIMIT 8";

    public K2639217_AdminDashboardData fetchAdminDashboardData(Connection connection,
                                                               LocalDate today,
                                                               LocalTime now,
                                                               LocalDateTime refreshedAt) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");

        int totalActive = 0, inStock = 0, lowStock = 0, outOfStock = 0;
        try (PreparedStatement ps = connection.prepareStatement(PRODUCT_STATS_SQL);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                totalActive = rs.getInt("total_active");
                inStock = rs.getInt("in_stock");
                lowStock = rs.getInt("low_stock");
                outOfStock = rs.getInt("out_of_stock");
            }
        }

        int totalCategories = querySingleInt(connection, CATEGORY_COUNT_SQL);
        int totalCustomers = querySingleInt(connection, CUSTOMER_COUNT_SQL);

        int totalOrders = 0, confirmed = 0, processing = 0, packed = 0, outForDeliv = 0,
                delivered = 0, cancelled = 0, activePending = 0, todaysNew = 0,
                todaysDeliv = 0, upcoming = 0, overdue = 0;
        BigDecimal outstandingCod = ZERO;

        try (PreparedStatement ps = connection.prepareStatement(ORDER_STATS_SQL)) {
            Date sqlToday = Date.valueOf(today);
            Time sqlNow = Time.valueOf(now);
            ps.setDate(1, sqlToday);
            ps.setDate(2, sqlToday);
            ps.setDate(3, sqlToday);
            ps.setDate(4, sqlToday);
            ps.setDate(5, sqlToday);
            ps.setTime(6, sqlNow);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalOrders = rs.getInt("total_orders");
                    confirmed = rs.getInt("confirmed_cnt");
                    processing = rs.getInt("processing_cnt");
                    packed = rs.getInt("packed_cnt");
                    outForDeliv = rs.getInt("out_cnt");
                    delivered = rs.getInt("delivered_cnt");
                    cancelled = rs.getInt("cancelled_cnt");
                    activePending = rs.getInt("active_cnt");
                    todaysNew = rs.getInt("today_new_cnt");
                    todaysDeliv = rs.getInt("today_deliv_cnt");
                    upcoming = rs.getInt("upcoming_cnt");
                    overdue = rs.getInt("overdue_cnt");
                    outstandingCod = scale2(rs.getBigDecimal("outstanding_cod"));
                }
            }
        }

        BigDecimal totalRev = ZERO, todayRev = ZERO, monthRev = ZERO;
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate nextMonthStart = monthStart.plusMonths(1);
        try (PreparedStatement ps = connection.prepareStatement(COLLECTED_REVENUE_SQL)) {
            ps.setDate(1, Date.valueOf(today));
            ps.setTimestamp(2, Timestamp.valueOf(monthStart.atStartOfDay()));
            ps.setTimestamp(3, Timestamp.valueOf(nextMonthStart.atStartOfDay()));
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalRev = scale2(rs.getBigDecimal("total_rev"));
                    todayRev = scale2(rs.getBigDecimal("today_rev"));
                    monthRev = scale2(rs.getBigDecimal("month_rev"));
                }
            }
        }

        LocalDate weekStart = today.minusDays(6);
        Map<LocalDate, Integer> weeklyOrders = initSevenDayIntMap(weekStart, today);
        try (PreparedStatement ps = connection.prepareStatement(WEEKLY_ORDERS_SQL)) {
            ps.setDate(1, Date.valueOf(weekStart));
            ps.setDate(2, Date.valueOf(today));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate d = rs.getDate("order_date").toLocalDate();
                    if (weeklyOrders.containsKey(d)) {
                        weeklyOrders.put(d, rs.getInt("cnt"));
                    }
                }
            }
        }

        Map<LocalDate, BigDecimal> weeklyRevenue = initSevenDayMoneyMap(weekStart, today);
        try (PreparedStatement ps = connection.prepareStatement(WEEKLY_REVENUE_SQL)) {
            ps.setDate(1, Date.valueOf(weekStart));
            ps.setDate(2, Date.valueOf(today));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate d = rs.getDate("pay_date").toLocalDate();
                    if (weeklyRevenue.containsKey(d)) {
                        weeklyRevenue.put(d, scale2(rs.getBigDecimal("rev")));
                    }
                }
            }
        }

        Map<K2639217_OrderStatus, Integer> statusDist = new EnumMap<>(K2639217_OrderStatus.class);
        statusDist.put(K2639217_OrderStatus.CONFIRMED, confirmed);
        statusDist.put(K2639217_OrderStatus.PROCESSING, processing);
        statusDist.put(K2639217_OrderStatus.PACKED, packed);
        statusDist.put(K2639217_OrderStatus.OUT_FOR_DELIVERY, outForDeliv);
        statusDist.put(K2639217_OrderStatus.DELIVERED, delivered);
        statusDist.put(K2639217_OrderStatus.CANCELLED, cancelled);

        Map<String, Integer> categoryDist = new LinkedHashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(CATEGORY_PRODUCT_DIST_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                categoryDist.put(rs.getString("name"), rs.getInt("cnt"));
            }
        }

        List<K2639217_Order> recentOrders = queryOrderSummaries(connection, RECENT_ORDERS_SQL, null);
        List<K2639217_Order> deliverySchedule = queryOrderSummaries(connection, DELIVERY_SCHEDULE_SQL, null);
        List<K2639217_Product> inventoryAlerts = queryProductSummaries(connection, INVENTORY_ALERTS_SQL);
        List<K2639217_StockMovement> recentMovements = queryRecentMovements(connection);

        return new K2639217_AdminDashboardData(
                totalActive, inStock, lowStock, outOfStock, totalCategories, totalCustomers,
                totalOrders, confirmed, processing, packed, outForDeliv, delivered, cancelled,
                activePending, todaysNew, todaysDeliv, upcoming, overdue,
                totalRev, todayRev, monthRev, outstandingCod,
                recentOrders, inventoryAlerts, recentMovements, deliverySchedule,
                weeklyOrders, weeklyRevenue, statusDist, categoryDist, refreshedAt
        );
    }

    public K2639217_CustomerDashboardData fetchCustomerDashboardData(Connection connection,
                                                                     long customerId,
                                                                     String customerName,
                                                                     LocalDate today,
                                                                     LocalTime now,
                                                                     LocalDateTime refreshedAt) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");

        int totalOrders = 0, activeOrders = 0, deliveredOrders = 0, cancelledOrders = 0;
        BigDecimal totalSavings = ZERO, outstandingCod = ZERO;
        try (PreparedStatement ps = connection.prepareStatement(CUSTOMER_ORDER_STATS_SQL)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalOrders = rs.getInt("total_orders");
                    activeOrders = rs.getInt("active_cnt");
                    deliveredOrders = rs.getInt("delivered_cnt");
                    cancelledOrders = rs.getInt("cancelled_cnt");
                    totalSavings = scale2(rs.getBigDecimal("savings"));
                    outstandingCod = scale2(rs.getBigDecimal("outstanding"));
                }
            }
        }

        BigDecimal completedSpending = ZERO;
        try (PreparedStatement ps = connection.prepareStatement(CUSTOMER_SPENDING_SQL)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    completedSpending = scale2(rs.getBigDecimal(1));
                }
            }
        }

        int cartDistinct = 0, cartUnits = 0;
        try (PreparedStatement ps = connection.prepareStatement(CUSTOMER_CART_COUNTS_SQL)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    cartDistinct = rs.getInt("distinct_cnt");
                    cartUnits = rs.getInt("total_units");
                }
            }
        }

        K2639217_Order upcoming = null;
        try (PreparedStatement ps = connection.prepareStatement(CUSTOMER_UPCOMING_DELIVERY_SQL)) {
            ps.setLong(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    upcoming = mapSummaryOrder(rs);
                    upcoming.setDeliveryAddress(rs.getString("delivery_address"));
                }
            }
        }
        boolean upcomingOverdue = upcoming != null && upcoming.isOverdue(today, now);

        List<K2639217_Order> recentOrders = queryOrderSummaries(connection, CUSTOMER_RECENT_ORDERS_SQL, customerId);
        K2639217_Order progressOrder = upcoming != null ? upcoming : (recentOrders.isEmpty() ? null : recentOrders.get(0));

        LocalDate weekStart = today.minusDays(6);
        Map<LocalDate, Integer> weeklyOrders = initSevenDayIntMap(weekStart, today);
        try (PreparedStatement ps = connection.prepareStatement(CUSTOMER_WEEKLY_ORDERS_SQL)) {
            ps.setLong(1, customerId);
            ps.setDate(2, Date.valueOf(weekStart));
            ps.setDate(3, Date.valueOf(today));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LocalDate d = rs.getDate("order_date").toLocalDate();
                    if (weeklyOrders.containsKey(d)) {
                        weeklyOrders.put(d, rs.getInt("cnt"));
                    }
                }
            }
        }

        return new K2639217_CustomerDashboardData(
                customerId, customerName,
                totalOrders, activeOrders, deliveredOrders, cancelledOrders,
                cartDistinct, cartUnits,
                completedSpending, totalSavings, outstandingCod,
                upcoming, upcomingOverdue, progressOrder,
                recentOrders, weeklyOrders, refreshedAt
        );
    }

    public List<K2639217_Product> fetchPublicInStockSample(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        return queryProductSummaries(connection, PUBLIC_IN_STOCK_SAMPLE_SQL);
    }

    private int querySingleInt(Connection connection, String sql) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private List<K2639217_Order> queryOrderSummaries(Connection connection, String sql, Long customerId) throws SQLException {
        List<K2639217_Order> list = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            if (customerId != null) {
                ps.setLong(1, customerId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapSummaryOrder(rs));
                }
            }
        }
        return list;
    }

    private K2639217_Order mapSummaryOrder(ResultSet rs) throws SQLException {
        K2639217_Order o = new K2639217_Order();
        o.setOrderId(rs.getLong("id"));
        o.setOrderCode(rs.getString("code"));
        o.setCustomerId(rs.getLong("customer_id"));
        o.setCustomerName(rs.getString("customer_name"));
        Date dd = rs.getDate("delivery_date");
        if (dd != null) {
            o.setDeliveryDate(dd.toLocalDate());
        }
        long slotId = rs.getLong("delivery_slot_id");
        o.setDeliverySlotId(rs.wasNull() ? null : slotId);
        o.setDeliverySlotName(rs.getString("slot_name"));
        Time end = rs.getTime("end_time");
        if (end != null) {
            o.setSlotEndTime(end.toLocalTime());
        }
        o.setStatus(K2639217_OrderStatus.fromDbValue(rs.getString("status")));
        o.setPaymentStatus(K2639217_PaymentStatus.fromDbValue(rs.getString("payment_status")));
        o.setFinalPayable(rs.getBigDecimal("final_payable"));
        Date od = rs.getDate("order_date");
        if (od != null) {
            o.setOrderDate(od.toLocalDate());
        }
        return o;
    }

    private List<K2639217_Product> queryProductSummaries(Connection connection, String sql) throws SQLException {
        List<K2639217_Product> list = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                K2639217_Category cat = new K2639217_Category();
                cat.setId(rs.getLong("cat_id"));
                cat.setCategoryName(rs.getString("cat_name"));
                K2639217_Product p = new K2639217_Product();
                p.setProductId(rs.getLong("id"));
                p.setProductCode(rs.getString("code"));
                p.setProductName(rs.getString("name"));
                p.setCategory(cat);
                p.setUnitPrice(rs.getBigDecimal("unit_price"));
                p.setStockQuantity(rs.getInt("stock_quantity"));
                p.setStockStatus(K2639217_Product.fromDbStockStatus(rs.getString("stock_status")));
                p.setLowStockThreshold(rs.getInt("low_stock_threshold"));
                String ov = rs.getString("manual_stock_status_override");
                p.setManualStockStatusOverride(ov == null ? null : K2639217_Product.fromDbStockStatus(ov));
                p.setSoftDelete(rs.getBoolean("soft_delete"));
                p.setUnitOfMeasure(rs.getString("unit_of_measurement"));
                list.add(p);
            }
        }
        return list;
    }

    private List<K2639217_StockMovement> queryRecentMovements(Connection connection) throws SQLException {
        List<K2639217_StockMovement> list = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(RECENT_MOVEMENTS_SQL);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                K2639217_StockMovement m = new K2639217_StockMovement();
                m.setMovementId(rs.getLong("id"));
                m.setProductId(rs.getLong("product_id"));
                m.setProductCode(rs.getString("product_code"));
                m.setProductName(rs.getString("product_name"));
                m.setMovementType(K2639217_StockMovement.MovementType.valueOf(rs.getString("type")));
                int prev = rs.getInt("previous_quantity");
                int nw = rs.getInt("new_quantity");
                m.setPreviousQuantity(prev);
                m.setNewQuantity(nw);
                m.setQuantity(rs.getInt("quantity"));
                m.setQuantityChange(nw - prev);
                m.setReason(rs.getString("reason"));
                Timestamp ts = rs.getTimestamp("create_ts");
                if (ts != null) {
                    m.setTimestamp(ts.toLocalDateTime());
                }
                list.add(m);
            }
        }
        return list;
    }

    private Map<LocalDate, Integer> initSevenDayIntMap(LocalDate start, LocalDate end) {
        Map<LocalDate, Integer> map = new LinkedHashMap<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            map.put(d, 0);
        }
        return map;
    }

    private Map<LocalDate, BigDecimal> initSevenDayMoneyMap(LocalDate start, LocalDate end) {
        Map<LocalDate, BigDecimal> map = new LinkedHashMap<>();
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            map.put(d, ZERO);
        }
        return map;
    }

    private BigDecimal scale2(BigDecimal v) {
        return v == null ? ZERO : v.setScale(2, RoundingMode.HALF_UP);
    }
}
