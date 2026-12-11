package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.database.K2639217_IsolatedTestDatabase;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AG06 Order Placement, Validation & Transaction Safety Tests")
class K2639217_OrderServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-09T06:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_OrderRepository orderRepo;
    private K2639217_InvoiceRepository invoiceRepo;
    private K2639217_CartRepository cartRepo;
    private K2639217_ProductRepository productRepo;
    private K2639217_CategoryRepository categoryRepo;
    private K2639217_DeliveryTimeSlotRepository slotRepo;
    private K2639217_CustomerRepository customerRepo;
    private K2639217_StockMovementRepository movementRepo;
    private K2639217_BillingService billingService;
    private K2639217_ProductService productService;
    private K2639217_CartService cartService;
    private K2639217_OrderService orderService;

    private long adminId;
    private K2639217_Customer customer;
    private String tag;

    @BeforeEach
    void setUp() throws SQLException {
        K2639217_DatabaseConnection dbConn = K2639217_IsolatedTestDatabase.createVerifiedConnectionManager();
        connection = dbConn.getConnection();
        connection.setAutoCommit(false);

        tag = UUID.randomUUID().toString().substring(0, 8);
        sessionManager = new K2639217_SessionManager();

        adminId = insertUser("ADMIN", "adm_o_" + tag, null);
        customer = insertCustomer("cust_o_" + tag + "@freshmart.lk", "992234561V");

        orderRepo = new K2639217_OrderRepository();
        invoiceRepo = new K2639217_InvoiceRepository(orderRepo);
        cartRepo = new K2639217_CartRepository();
        productRepo = new K2639217_ProductRepository();
        categoryRepo = new K2639217_CategoryRepository();
        slotRepo = new K2639217_DeliveryTimeSlotRepository();
        customerRepo = new K2639217_CustomerRepository();
        movementRepo = new K2639217_StockMovementRepository();
        billingService = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), categoryRepo, () -> connection);
        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager, dbConn);
        cartService = new K2639217_CartService(cartRepo, productRepo, sessionManager, () -> connection, billingService);
        orderService = new K2639217_OrderService(
                orderRepo, invoiceRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService,
                sessionManager, FIXED_CLOCK, () -> connection);
    }

    @AfterEach
    void tearDown() throws SQLException {
        if (sessionManager != null) {
            sessionManager.logout();
        }
        if (connection != null) {
            try {
                connection.rollback();
            } finally {
                connection.close();
            }
        }
    }

    private long insertUser(String role, String username, String email) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO users (role, username, email, password_hash) VALUES (?, ?, ?, 'hash')",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, role);
            ps.setString(2, username);
            ps.setString(3, email);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                return rs.getLong(1);
            }
        }
    }

    private K2639217_Customer insertCustomer(String email, String nic) throws SQLException {
        long userId = insertUser("CUSTOMER", null, email);
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) VALUES (?, ?, ?, ?, ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.setString(2, nic);
            ps.setString(3, "Order Customer " + tag);
            ps.setString(4, "0771234567");
            ps.setString(5, "45 Lotus Road, Colombo 01");
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                return new K2639217_Customer(userId, rs.getLong(1), email, null, nic,
                        "Order Customer " + tag, "0771234567", "45 Lotus Road, Colombo 01");
            }
        }
    }

    private K2639217_Product createProduct(String name, K2639217_Category cat,
                                           String price, int stock) throws SQLException {
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_o_" + tag));
        K2639217_Product p = new K2639217_Product();
        p.setProductName("OR" + tag + " " + name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(stock);
        p.setLowStockThreshold(5);
        p.setUnitOfMeasure("KG");
        return productService.addProduct(connection, p);
    }

    @Test
    @DisplayName("Delivery date window: tomorrow..+14 accepted; same-day, past, and +15 rejected")
    void testDeliveryDateValidation() {
        LocalDate today = LocalDate.now(FIXED_CLOCK);
        assertDoesNotThrow(() -> orderService.validateDeliveryDate(today.plusDays(1)));
        assertDoesNotThrow(() -> orderService.validateDeliveryDate(today.plusDays(14)));

        assertThrows(IllegalArgumentException.class, () -> orderService.validateDeliveryDate(null));
        assertThrows(IllegalArgumentException.class, () -> orderService.validateDeliveryDate(today));
        assertThrows(IllegalArgumentException.class, () -> orderService.validateDeliveryDate(today.minusDays(1)));
        assertThrows(IllegalArgumentException.class, () -> orderService.validateDeliveryDate(today.plusDays(15)));
    }

    @Test
    @DisplayName("Inactive or non-existent delivery slot rejected")
    void testInvalidAndInactiveDeliverySlotRejected() throws SQLException {
        K2639217_Product veg = createProduct("Carrots", K2639217_Category.VEGETABLES, "2200.00", 20);
        sessionManager.loginAsCustomer(customer);
        cartService.addItem(connection, veg.getProductCode(), 1);

        LocalDate tomorrow = LocalDate.now(FIXED_CLOCK).plusDays(1);
        assertThrows(IllegalArgumentException.class, () ->
                orderService.prepareOrderReview(connection, "45 Lotus Road, Colombo", "0771234567", tomorrow, 999999L, null));

        long inactiveSlotId;
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO delivery_time_slots (slot_name, start_time, end_time, is_active) VALUES ('20:00-22:00', '20:00:00', '22:00:00', 0)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                inactiveSlotId = rs.getLong(1);
            }
        }
        assertThrows(IllegalArgumentException.class, () ->
                orderService.prepareOrderReview(connection, "45 Lotus Road, Colombo", "0771234567", tomorrow, inactiveSlotId, null));
    }

    @Test
    @DisplayName("Guest and Administrator cannot place customer orders")
    void testRoleBasedCheckoutRestrictions() throws SQLException {
        List<K2639217_DeliveryTimeSlot> slots = orderService.getActiveDeliveryTimeSlots(connection);
        assertFalse(slots.isEmpty());
        LocalDate tomorrow = LocalDate.now(FIXED_CLOCK).plusDays(1);

        sessionManager.startGuestSession();
        assertThrows(SecurityException.class, () ->
                orderService.prepareOrderReview(connection, "45 Lotus Road, Colombo", "0771234567",
                        tomorrow, slots.get(0).getId(), null));

        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_o_" + tag));
        assertThrows(SecurityException.class, () ->
                orderService.prepareOrderReview(connection, "45 Lotus Road, Colombo", "0771234567",
                        tomorrow, slots.get(0).getId(), null));
    }

    @Test
    @DisplayName("Atomic order placement, snapshots, stock deduction, movements, invoice, and idempotency")
    void testAtomicOrderPlacementAndIdempotency() throws SQLException {
        K2639217_Product veg = createProduct("Tomatoes", K2639217_Category.VEGETABLES, "1250.00", 20);
        List<K2639217_DeliveryTimeSlot> slots = orderService.getActiveDeliveryTimeSlots(connection);
        K2639217_DeliveryTimeSlot slot = slots.get(0);
        LocalDate tomorrow = LocalDate.now(FIXED_CLOCK).plusDays(1);

        sessionManager.loginAsCustomer(customer);
        cartService.addItem(connection, veg.getProductCode(), 2); // 2500.00 >= 2000.00

        K2639217_OrderService.OrderReviewSnapshot review = orderService.prepareOrderReview(
                connection, "99 Galle Road, Colombo 03", "0779876543", tomorrow, slot.getId(), "Leave at gate");
        K2639217_OrderService.OrderPlacementResult res = orderService.placeOrder(connection, review);

        K2639217_Order order = res.getOrder();
        assertNotNull(order);
        assertTrue(order.getOrderCode().startsWith("ORD-20261209-"));
        assertEquals(K2639217_OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(K2639217_PaymentStatus.UNPAID, order.getPaymentStatus());
        assertEquals("99 Galle Road, Colombo 03", order.getDeliveryAddress());
        assertEquals("0779876543", order.getCustomerContact());
        assertEquals(new BigDecimal("2500.00"), order.getTotalProductValue());
        assertEquals(new BigDecimal("300.00"), order.getTotalDeliveryFee());
        assertEquals(new BigDecimal("125.00"), order.getTotalTax());
        assertEquals(new BigDecimal("2925.00"), order.getFinalPayable());
        assertEquals(1, order.getItems().size());
        assertEquals(1, order.getCategorySummaries().size());

        assertNotNull(res.getInvoice());
        assertTrue(res.getInvoice().getInvoiceNumber().startsWith("INV-20261209-"));

        // Stock deducted and ORDER_DEDUCTION recorded with customer user ID
        K2639217_Product updatedProd = productRepo.findById(connection, veg.getProductId());
        assertEquals(18, updatedProd.getStockQuantity());
        List<K2639217_StockMovement> movements = movementRepo.findMovements(
                connection, veg.getProductId(), null, "ORDER_DEDUCTION");
        assertEquals(1, movements.size());
        assertEquals(-2, movements.get(0).getQuantityChange());
        assertEquals(order.getOrderId(), movements.get(0).getRelatedOrderId());
        assertEquals(customer.getUserId(), movements.get(0).getResponsibleUserId());

        // Cart cleared
        assertEquals(0, cartService.getCart(connection).getDistinctProductCount());

        // Capture counts before idempotent retry
        long firstOrderId = order.getOrderId();
        long firstInvoiceId = res.getInvoice().getInvoiceId();
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM orders WHERE id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM invoices WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM order_items WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM order_category_summaries WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM order_status_history WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM customer_notifications WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM customer_notifications WHERE order_id = ? AND transition_key = 'INIT_TO_CONFIRMED'", firstOrderId));
        assertEquals(0, countScalar(connection, "SELECT COUNT(*) FROM payments WHERE order_id = ?", firstOrderId));

        // Idempotent retry with same checkoutToken returns same order and creates zero duplicates
        K2639217_OrderService.OrderPlacementResult retry = orderService.placeOrder(connection, review);
        assertEquals(firstOrderId, retry.getOrder().getOrderId());
        assertEquals(order.getOrderCode(), retry.getOrder().getOrderCode());
        assertEquals(firstInvoiceId, retry.getInvoice().getInvoiceId());
        assertEquals(res.getInvoice().getInvoiceNumber(), retry.getInvoice().getInvoiceNumber());

        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM orders WHERE id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM invoices WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM order_items WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM order_category_summaries WHERE order_id = ?", firstOrderId));
        assertEquals(18, productRepo.findById(connection, veg.getProductId()).getStockQuantity());
        assertEquals(1, movementRepo.findMovements(connection, veg.getProductId(), null, "ORDER_DEDUCTION").size());
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM order_status_history WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM customer_notifications WHERE order_id = ?", firstOrderId));
        assertEquals(1, countScalar(connection, "SELECT COUNT(*) FROM customer_notifications WHERE order_id = ? AND transition_key = 'INIT_TO_CONFIRMED'", firstOrderId));
        assertEquals(0, countScalar(connection, "SELECT COUNT(*) FROM payments WHERE order_id = ?", firstOrderId));
        assertEquals(0, cartService.getCart(connection).getDistinctProductCount());
    }

    private int countScalar(Connection conn, String sql, long param) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }

    @Test
    @DisplayName("Changed billing after review throws ReviewChangedException")
    void testChangedBillingAfterReviewRejected() throws SQLException {
        K2639217_Product veg = createProduct("Onions", K2639217_Category.VEGETABLES, "2100.00", 20);
        K2639217_DeliveryTimeSlot slot = orderService.getActiveDeliveryTimeSlots(connection).get(0);
        LocalDate tomorrow = LocalDate.now(FIXED_CLOCK).plusDays(1);

        sessionManager.loginAsCustomer(customer);
        cartService.addItem(connection, veg.getProductCode(), 1);
        K2639217_OrderService.OrderReviewSnapshot review = orderService.prepareOrderReview(
                connection, "45 Lotus Road, Colombo", "0771234567", tomorrow, slot.getId(), null);

        // Admin updates price after review
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE products SET unit_price = 2500.00 WHERE id = ?")) {
            ps.setLong(1, veg.getProductId());
            ps.executeUpdate();
        }

        assertThrows(K2639217_OrderService.ReviewChangedException.class, () ->
                orderService.placeOrder(connection, review));
    }

    @Test
    @DisplayName("Proxy transaction rollback on invoice failure preserves cart and stock")
    void testTransactionRollbackOnFailure() throws SQLException {
        K2639217_Product veg = createProduct("Beans", K2639217_Category.VEGETABLES, "2200.00", 20);
        K2639217_DeliveryTimeSlot slot = orderService.getActiveDeliveryTimeSlots(connection).get(0);
        LocalDate tomorrow = LocalDate.now(FIXED_CLOCK).plusDays(1);

        sessionManager.loginAsCustomer(customer);
        cartService.addItem(connection, veg.getProductCode(), 1);
        K2639217_OrderService.OrderReviewSnapshot review = orderService.prepareOrderReview(
                connection, "45 Lotus Road, Colombo", "0771234567", tomorrow, slot.getId(), null);

        AtomicBoolean rolledBack = new AtomicBoolean(false);
        AtomicBoolean committed = new AtomicBoolean(false);
        Connection proxyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getAutoCommit":
                            return true;
                        case "setAutoCommit":
                            return null;
                        case "commit":
                            committed.set(true);
                            return null;
                        case "rollback":
                            rolledBack.set(true);
                            return null;
                        case "close":
                            return null;
                        default:
                            return method.invoke(connection, args);
                    }
                });

        K2639217_InvoiceRepository failingInvoiceRepo = new K2639217_InvoiceRepository(orderRepo) {
            @Override
            public void insertInvoice(Connection conn, com.freshmart.model.K2639217_Invoice inv,
                                      LocalDate issueDate) throws SQLException {
                throw new SQLException("Simulated invoice insert failure");
            }
        };

        K2639217_OrderService failingOrderService = new K2639217_OrderService(
                orderRepo, failingInvoiceRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService,
                sessionManager, FIXED_CLOCK, () -> proxyConn);

        assertThrows(SQLException.class, () -> failingOrderService.placeOrder(review));
        assertTrue(rolledBack.get());
        assertFalse(committed.get());
    }
}
