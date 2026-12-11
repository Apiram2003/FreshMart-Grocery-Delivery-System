package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Notification;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_NotificationRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_PaymentRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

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

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M04.3 Observer & Notification Isolated Database Integration Tests")
class K2639217_NotificationServiceIntegrationTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-01T04:30:00Z"),
            K2639217_OrderService.BUSINESS_ZONE);

    private Connection connection;
    private K2639217_DatabaseConnection dbConn;
    private K2639217_SessionManager sessionManager;
    private K2639217_OrderService orderService;
    private K2639217_CartService cartService;
    private K2639217_ProductService productService;
    private K2639217_NotificationService notificationService;
    private K2639217_NotificationRepository notificationRepository;

    private long adminId;
    private K2639217_Customer customerA;
    private K2639217_Customer customerB;
    private String tag;

    @BeforeEach
    void setUp() throws SQLException {
        String isolatedPath = System.getProperty("freshmart.schema.test.config");
        String prevConfig = System.getProperty("freshmart.db.config");
        if (isolatedPath != null && !isolatedPath.isBlank()) {
            System.setProperty("freshmart.db.config", isolatedPath);
        }
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        try {
            config.load();
        } finally {
            if (isolatedPath != null && !isolatedPath.isBlank()) {
                if (prevConfig == null) {
                    System.clearProperty("freshmart.db.config");
                } else {
                    System.setProperty("freshmart.db.config", prevConfig);
                }
            }
        }
        dbConn = new K2639217_DatabaseConnection(config);
        connection = dbConn.getConnection();
        assertNotEquals("freshmart_db", connection.getCatalog(),
                "Integration tests must run against an isolated test database, never freshmart_db.");
        connection.setAutoCommit(false);

        tag = UUID.randomUUID().toString().substring(0, 8);
        sessionManager = new K2639217_SessionManager();

        adminId = insertUser("ADMIN", "adm_n_" + tag, null);
        customerA = insertCustomer("cust_na_" + tag + "@freshmart.lk", "991111111V");
        customerB = insertCustomer("cust_nb_" + tag + "@freshmart.lk", "992222222V");

        K2639217_OrderRepository orderRepo = new K2639217_OrderRepository();
        K2639217_InvoiceRepository invoiceRepo = new K2639217_InvoiceRepository(orderRepo);
        K2639217_PaymentRepository paymentRepo = new K2639217_PaymentRepository();
        K2639217_CartRepository cartRepo = new K2639217_CartRepository();
        K2639217_ProductRepository productRepo = new K2639217_ProductRepository();
        K2639217_CategoryRepository categoryRepo = new K2639217_CategoryRepository();
        K2639217_DeliveryTimeSlotRepository slotRepo = new K2639217_DeliveryTimeSlotRepository();
        K2639217_CustomerRepository customerRepo = new K2639217_CustomerRepository();
        K2639217_StockMovementRepository movementRepo = new K2639217_StockMovementRepository();
        notificationRepository = new K2639217_NotificationRepository();

        K2639217_BillingService billingService = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), categoryRepo, () -> connection);
        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager, dbConn);
        cartService = new K2639217_CartService(cartRepo, productRepo, sessionManager, () -> connection, billingService);
        orderService = new K2639217_OrderService(
                orderRepo, invoiceRepo, paymentRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService, sessionManager,
                FIXED_CLOCK, () -> connection);
        notificationService = new K2639217_NotificationService(
                notificationRepository, sessionManager, () -> connection);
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
                "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, 'hash', ?)",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.setString(2, email);
            ps.setString(3, role);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next());
                return keys.getLong(1);
            }
        }
    }

    private K2639217_Customer insertCustomer(String email, String nic) throws SQLException {
        long userId = insertUser("CUSTOMER", null, email);
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
                        + "VALUES (?, ?, 'Observer Test User', '0771234567', '123 Galle Road, Colombo')",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, userId);
            ps.setString(2, nic);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                assertTrue(keys.next());
                long customerId = keys.getLong(1);
                return new K2639217_Customer(userId, customerId, email, null,
                        nic, "Observer Test User", "0771234567", "123 Galle Road, Colombo");
            }
        }
    }

    private K2639217_Product createTestProduct(String name, String price, int stock) throws SQLException {
        sessionManager.loginAsAdministrator(adminId);
        K2639217_Product p = new K2639217_Product();
        p.setProductName(name);
        p.setCategory(K2639217_Category.VEGETABLES);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(stock);
        p.setLowStockThreshold(10);
        p.setUnitOfMeasure("KG");
        return productService.addProduct(connection, p);
    }

    private K2639217_Order placeOrderForCustomer(K2639217_Customer cust, K2639217_Product p, int qty) throws SQLException {
        sessionManager.loginAsCustomer(cust);
        cartService.addItem(connection, p.getProductCode(), qty);
        List<K2639217_DeliveryTimeSlot> slots = orderService.getActiveDeliveryTimeSlots(connection);
        assertFalse(slots.isEmpty());
        K2639217_OrderService.OrderReviewSnapshot review = orderService.prepareOrderReview(
                connection, "123 Galle Road, Colombo", "0771234567",
                LocalDate.now(FIXED_CLOCK).plusDays(1), slots.get(0).getId(), "Leave at gate");
        return orderService.placeOrder(connection, review).getOrder();
    }

    @Test
    @DisplayName("Test 01 - Rollback-safe notifications created for all valid forward statuses and COD delivery")
    void testNotificationsForOrderPlacementAndAllForwardStatuses() throws SQLException {
        K2639217_Product product = createTestProduct("Obs Veg " + tag, "500.00", 40);
        K2639217_Order order = placeOrderForCustomer(customerA, product, 5);

        // Initial CONFIRMED notification
        List<K2639217_Notification> afterPlace = notificationService.getCustomerNotifications(connection);
        assertEquals(1, afterPlace.size());
        assertEquals(K2639217_OrderStatus.CONFIRMED, afterPlace.get(0).getNewStatus());
        assertNull(afterPlace.get(0).getPreviousStatus());
        assertEquals("INIT_TO_CONFIRMED", afterPlace.get(0).getTransitionKey());
        assertEquals(1, notificationService.getUnreadCount(connection));

        // Admin progresses PROCESSING -> PACKED -> OUT_FOR_DELIVERY -> DELIVERED (on delivery date)
        sessionManager.loginAsAdministrator(adminId);
        orderService.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PROCESSING, "Prep", null);
        orderService.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PACKED, "Packed", null);

        // Invalid transition (PACKED -> DELIVERED directly) must not create notification
        assertThrows(IllegalStateException.class, () ->
                orderService.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.DELIVERED, null, order.getFinalPayable()));

        // Advance clock to delivery date for OUT_FOR_DELIVERY & DELIVERED
        Clock deliveryClock = Clock.fixed(Instant.parse("2026-12-02T04:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);
        K2639217_OrderService deliveryDayService = new K2639217_OrderService(
                new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                new K2639217_PaymentRepository(), new K2639217_CartRepository(), new K2639217_ProductRepository(),
                new K2639217_CategoryRepository(), new K2639217_DeliveryTimeSlotRepository(),
                new K2639217_CustomerRepository(), new K2639217_StockMovementRepository(),
                new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), () -> connection),
                sessionManager, deliveryClock, () -> connection);

        deliveryDayService.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.OUT_FOR_DELIVERY, "On route", null);

        // Failed COD payment must not create DELIVERED notification
        assertThrows(IllegalArgumentException.class, () ->
                deliveryDayService.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.DELIVERED, "Short", new BigDecimal("100.00")));

        deliveryDayService.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.DELIVERED, "Paid", order.getFinalPayable());

        sessionManager.loginAsCustomer(customerA);
        List<K2639217_Notification> all = notificationService.getCustomerNotifications(connection);
        assertEquals(5, all.size());
        assertEquals(5, notificationService.getUnreadCount(connection));
    }

    @Test
    @DisplayName("Test 02 - Rollback-safe cancellation notification, duplicate prevention, and customer isolation")
    void testCancellationNotificationDuplicatePreventionAndIsolation() throws SQLException {
        K2639217_Product product = createTestProduct("Obs Cancel " + tag, "500.00", 20);
        K2639217_Order order = placeOrderForCustomer(customerA, product, 5);

        // Duplicate insertIfAbsent must return false and keep 1 row
        K2639217_Notification dup = new K2639217_Notification();
        dup.setCustomerId(customerA.getCustomerId());
        dup.setOrderId(order.getOrderId());
        dup.setOrderCode(order.getOrderCode());
        dup.setPreviousStatus(null);
        dup.setNewStatus(K2639217_OrderStatus.CONFIRMED);
        dup.setTransitionKey("INIT_TO_CONFIRMED");
        dup.setMessage("Duplicate attempt");
        assertFalse(notificationRepository.insertIfAbsent(connection, dup));

        // Cancel order -> CANCELLED notification
        orderService.cancelOrder(connection, order.getOrderId(), K2639217_CancellationReason.CHANGED_MIND, "No longer needed");
        List<K2639217_Notification> custANotifs = notificationService.getCustomerNotifications(connection);
        assertEquals(2, custANotifs.size());

        // Customer B must see 0 notifications and cannot mark Customer A's notification as read
        sessionManager.loginAsCustomer(customerB);
        assertEquals(0, notificationService.getCustomerNotifications(connection).size());
        long custANotifId = custANotifs.get(0).getId();
        assertThrows(IllegalArgumentException.class,
                () -> notificationService.markNotificationRead(connection, custANotifId));

        // Customer A marks one read (repeated mark returns false and preserves original read_ts), then marks all read
        sessionManager.loginAsCustomer(customerA);
        assertTrue(notificationService.markNotificationRead(connection, custANotifId));
        java.time.LocalDateTime firstReadAt = notificationService.getCustomerNotifications(connection).stream()
                .filter(n -> n.getId() == custANotifId)
                .findFirst().orElseThrow().getReadAt();
        assertNotNull(firstReadAt);

        assertFalse(notificationService.markNotificationRead(connection, custANotifId));
        java.time.LocalDateTime secondReadAt = notificationService.getCustomerNotifications(connection).stream()
                .filter(n -> n.getId() == custANotifId)
                .findFirst().orElseThrow().getReadAt();
        assertEquals(firstReadAt, secondReadAt, "Repeated mark-as-read must preserve original read_ts");

        assertEquals(1, notificationService.getUnreadCount(connection));
        assertEquals(1, notificationService.markAllRead(connection));
        assertEquals(0, notificationService.getUnreadCount(connection));
    }

    @Test
    @DisplayName("Test 05 - Cancellation notifications from PROCESSING and PACKED, dispatch rejection, and genuine SQL error propagation")
    void testCancellationFromProcessingAndPackedAndGenuineSqlErrors() throws SQLException {
        K2639217_Product product = createTestProduct("Obs MultiCancel " + tag, "500.00", 50);

        // 1. Cancel from PROCESSING
        K2639217_Order order1 = placeOrderForCustomer(customerA, product, 5);
        sessionManager.loginAsAdministrator(adminId);
        orderService.progressOrderStatus(connection, order1.getOrderId(), K2639217_OrderStatus.PROCESSING, "Prep", null);
        orderService.cancelOrder(connection, order1.getOrderId(), K2639217_CancellationReason.OTHER, "Shortage");

        // 2. Cancel from PACKED
        K2639217_Order order2 = placeOrderForCustomer(customerA, product, 5);
        sessionManager.loginAsAdministrator(adminId);
        orderService.progressOrderStatus(connection, order2.getOrderId(), K2639217_OrderStatus.PROCESSING, "Prep", null);
        orderService.progressOrderStatus(connection, order2.getOrderId(), K2639217_OrderStatus.PACKED, "Packed", null);
        orderService.cancelOrder(connection, order2.getOrderId(), K2639217_CancellationReason.DELIVERY_ISSUE, "Delay");

        sessionManager.loginAsCustomer(customerA);
        List<K2639217_Notification> notifs = notificationService.getCustomerNotifications(connection);
        assertTrue(notifs.stream().anyMatch(n -> n.getOrderId() == order1.getOrderId()
                && "PROCESSING_TO_CANCELLED".equals(n.getTransitionKey())));
        assertTrue(notifs.stream().anyMatch(n -> n.getOrderId() == order2.getOrderId()
                && "PACKED_TO_CANCELLED".equals(n.getTransitionKey())));

        // 3. Genuine SQL error (FK violation for non-existent orderId) must NOT be suppressed by insertIfAbsent
        K2639217_Notification badFk = new K2639217_Notification();
        badFk.setCustomerId(customerA.getCustomerId());
        badFk.setOrderId(999999999L);
        badFk.setOrderCode("ORD-MISSING");
        badFk.setNewStatus(K2639217_OrderStatus.CONFIRMED);
        badFk.setTransitionKey("INIT_TO_CONFIRMED");
        badFk.setMessage("Invalid FK");
        assertThrows(SQLException.class, () -> notificationRepository.insertIfAbsent(connection, badFk));
    }

    @Test
    @DisplayName("Test 06 - Committed rollback verification for progression, COD delivery, and cancellation on observer failure")
    void testObserverFailureRollbackAcrossProgressionCodAndCancellation() throws SQLException {
        long rAdminId = 0L;
        long rCustUserId = 0L;
        long rCustId = 0L;
        long rProdId = 0L;
        long rOrderId = 0L;

        try {
            K2639217_SessionManager liveSession = new K2639217_SessionManager();
            try (Connection setupConn = dbConn.getConnection()) {
                assertNotEquals("freshmart_db", setupConn.getCatalog());
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (?, NULL, 'hash', 'ADMIN')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "adm_rb_" + tag);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        rAdminId = rs.getLong(1);
                    }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (NULL, ?, 'hash', 'CUSTOMER')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "cust_rb_" + tag + "@freshmart.lk");
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        rCustUserId = rs.getLong(1);
                    }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
                                + "VALUES (?, '994444444V', 'Rollback User', '0771234567', '123 Galle Road, Colombo')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, rCustUserId);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        rCustId = rs.getLong(1);
                    }
                }
            }

            liveSession.loginAsAdministrator(rAdminId);
            K2639217_ProductService liveProdSvc = new K2639217_ProductService(
                    new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), liveSession, dbConn);
            K2639217_Product pInput = new K2639217_Product();
            pInput.setProductName("RB Veg " + tag);
            pInput.setCategory(K2639217_Category.VEGETABLES);
            pInput.setUnitPrice(new BigDecimal("500.00"));
            pInput.setStockQuantity(30);
            pInput.setLowStockThreshold(10);
            pInput.setUnitOfMeasure("KG");
            K2639217_Product prod = liveProdSvc.addProduct(pInput);
            rProdId = prod.getProductId();

            K2639217_Customer liveCust = new K2639217_Customer(
                    rCustUserId, rCustId, "cust_rb_" + tag + "@freshmart.lk", null,
                    "994444444V", "Rollback User", "0771234567", "123 Galle Road, Colombo");

            K2639217_OrderService normalSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(), new K2639217_ProductRepository(),
                    new K2639217_CategoryRepository(), new K2639217_DeliveryTimeSlotRepository(),
                    new K2639217_CustomerRepository(), new K2639217_StockMovementRepository(),
                    new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection),
                    liveSession, FIXED_CLOCK, dbConn::getConnection);

            liveSession.loginAsCustomer(liveCust);
            K2639217_CartService liveCartSvc = new K2639217_CartService(
                    new K2639217_CartRepository(), new K2639217_ProductRepository(), liveSession, dbConn::getConnection,
                    new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection));
            liveCartSvc.addItem(prod.getProductCode(), 5);

            List<K2639217_DeliveryTimeSlot> slots = normalSvc.getActiveDeliveryTimeSlots();
            K2639217_OrderService.OrderReviewSnapshot review = normalSvc.prepareOrderReview(
                    "123 Galle Road, Colombo", "0771234567",
                    LocalDate.now(FIXED_CLOCK).plusDays(1), slots.get(0).getId(), null);
            K2639217_Order placed = normalSvc.placeOrder(review).getOrder();
            rOrderId = placed.getOrderId();

            // Service with failing observer
            K2639217_OrderService failingSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(), new K2639217_ProductRepository(),
                    new K2639217_CategoryRepository(), new K2639217_DeliveryTimeSlotRepository(),
                    new K2639217_CustomerRepository(), new K2639217_StockMovementRepository(),
                    new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection),
                    liveSession, FIXED_CLOCK, dbConn::getConnection);
            failingSvc.registerStatusObserver((conn, ev) -> {
                throw new SQLException("Simulated observer failure");
            });

            // A. Progression rollback (CONFIRMED -> PROCESSING fails, remains CONFIRMED)
            liveSession.loginAsAdministrator(rAdminId);
            assertThrows(SQLException.class, () ->
                    failingSvc.progressOrderStatus(placed.getOrderId(), K2639217_OrderStatus.PROCESSING, "Fail", null));
            assertEquals(K2639217_OrderStatus.CONFIRMED, normalSvc.getOrderById(rOrderId).getStatus());

            // B. Cancellation rollback (remains CONFIRMED, stock stays 25)
            assertThrows(SQLException.class, () ->
                    failingSvc.cancelOrder(placed.getOrderId(), K2639217_CancellationReason.CHANGED_MIND, "Fail"));
            assertEquals(K2639217_OrderStatus.CONFIRMED, normalSvc.getOrderById(rOrderId).getStatus());
            assertEquals(25, liveProdSvc.findByCode(prod.getProductCode()).getStockQuantity());

            // C. Progress normally to OUT_FOR_DELIVERY on delivery date, then fail COD delivery observer
            normalSvc.progressOrderStatus(rOrderId, K2639217_OrderStatus.PROCESSING, "OK", null);
            normalSvc.progressOrderStatus(rOrderId, K2639217_OrderStatus.PACKED, "OK", null);
            Clock delClock = Clock.fixed(Instant.parse("2026-12-02T04:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);
            K2639217_OrderService delNormalSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(), new K2639217_ProductRepository(),
                    new K2639217_CategoryRepository(), new K2639217_DeliveryTimeSlotRepository(),
                    new K2639217_CustomerRepository(), new K2639217_StockMovementRepository(),
                    new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection),
                    liveSession, delClock, dbConn::getConnection);
            delNormalSvc.progressOrderStatus(rOrderId, K2639217_OrderStatus.OUT_FOR_DELIVERY, "Out", null);

            K2639217_OrderService delFailingSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(), new K2639217_ProductRepository(),
                    new K2639217_CategoryRepository(), new K2639217_DeliveryTimeSlotRepository(),
                    new K2639217_CustomerRepository(), new K2639217_StockMovementRepository(),
                    new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection),
                    liveSession, delClock, dbConn::getConnection);
            delFailingSvc.registerStatusObserver((conn, ev) -> {
                throw new SQLException("Simulated COD observer failure");
            });

            final long orderIdFinal = rOrderId;
            assertThrows(SQLException.class, () ->
                    delFailingSvc.progressOrderStatus(orderIdFinal, K2639217_OrderStatus.DELIVERED, "Paid", placed.getFinalPayable()));
            K2639217_Order afterCodFail = normalSvc.getOrderById(rOrderId);
            assertEquals(K2639217_OrderStatus.OUT_FOR_DELIVERY, afterCodFail.getStatus());
            assertEquals(com.freshmart.model.K2639217_PaymentStatus.UNPAID, afterCodFail.getPaymentStatus());
            assertNull(afterCodFail.getPayment());
        } finally {
            try (Connection cleanConn = dbConn.getConnection()) {
                if (rOrderId > 0) {
                    cleanConn.prepareStatement("DELETE FROM payments WHERE order_id = " + rOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM customer_notifications WHERE order_id = " + rOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_status_history WHERE order_id = " + rOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM invoices WHERE order_id = " + rOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_category_summaries WHERE order_id = " + rOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_items WHERE order_id = " + rOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM orders WHERE id = " + rOrderId).executeUpdate();
                }
                if (rCustId > 0) {
                    cleanConn.prepareStatement("DELETE FROM carts WHERE customer_id = " + rCustId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM customers WHERE id = " + rCustId).executeUpdate();
                }
                if (rProdId > 0) {
                    cleanConn.prepareStatement("DELETE FROM stock_movements WHERE product_id = " + rProdId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM products WHERE id = " + rProdId).executeUpdate();
                }
                if (rCustUserId > 0) {
                    cleanConn.prepareStatement("DELETE FROM users WHERE id = " + rCustUserId).executeUpdate();
                }
                if (rAdminId > 0) {
                    cleanConn.prepareStatement("DELETE FROM users WHERE id = " + rAdminId).executeUpdate();
                }
            }
        }
    }

    @Test
    @DisplayName("Test 03 - Notification persistence failure rolls back order placement atomically")
    void testNotificationFailureRollsBackOrder() throws SQLException {
        K2639217_Product product = createTestProduct("Obs Fail " + tag, "500.00", 20);
        sessionManager.loginAsCustomer(customerA);
        cartService.addItem(connection, product.getProductCode(), 5);
        List<K2639217_DeliveryTimeSlot> slots = orderService.getActiveDeliveryTimeSlots(connection);
        K2639217_OrderService.OrderReviewSnapshot review = orderService.prepareOrderReview(
                connection, "123 Galle Road, Colombo", "0771234567",
                LocalDate.now(FIXED_CLOCK).plusDays(1), slots.get(0).getId(), null);

        K2639217_OrderService failingOrderService = new K2639217_OrderService(
                new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                new K2639217_PaymentRepository(), new K2639217_CartRepository(), new K2639217_ProductRepository(),
                new K2639217_CategoryRepository(), new K2639217_DeliveryTimeSlotRepository(),
                new K2639217_CustomerRepository(), new K2639217_StockMovementRepository(),
                new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), () -> connection),
                sessionManager, FIXED_CLOCK, () -> connection);
        failingOrderService.registerStatusObserver((conn, event) -> {
            throw new SQLException("Simulated observer DB failure");
        });

        assertThrows(SQLException.class, () -> failingOrderService.placeOrder(connection, review));
    }

    @Test
    @DisplayName("Test 04 - Committed-transaction test in isolated DB: offline customer sees notifications after re-login across separate connections")
    void testCommittedTransactionAcrossSeparateConnections() throws SQLException {
        // Use separate auto-commit/committed connections against isolated DB and clean up synthetic rows in finally
        long committedAdminId = 0L;
        long committedCustUserId = 0L;
        long committedCustId = 0L;
        long committedProdId = 0L;
        long committedOrderId = 0L;

        try {
            K2639217_SessionManager liveSession = new K2639217_SessionManager();
            K2639217_OrderService liveOrderService = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(), new K2639217_ProductRepository(),
                    new K2639217_CategoryRepository(), new K2639217_DeliveryTimeSlotRepository(),
                    new K2639217_CustomerRepository(), new K2639217_StockMovementRepository(),
                    new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection),
                    liveSession, FIXED_CLOCK, dbConn::getConnection);
            K2639217_NotificationService liveNotifService = new K2639217_NotificationService(
                    new K2639217_NotificationRepository(), liveSession, dbConn::getConnection);

            try (Connection setupConn = dbConn.getConnection()) {
                assertNotEquals("freshmart_db", setupConn.getCatalog());
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (?, NULL, 'hash', 'ADMIN')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "adm_live_" + tag);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        committedAdminId = rs.getLong(1);
                    }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (NULL, ?, 'hash', 'CUSTOMER')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "cust_live_" + tag + "@freshmart.lk");
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        committedCustUserId = rs.getLong(1);
                    }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
                                + "VALUES (?, '993333333V', 'Live Test Customer', '0771234567', '123 Galle Road, Colombo')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, committedCustUserId);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        rs.next();
                        committedCustId = rs.getLong(1);
                    }
                }
            }

            liveSession.loginAsAdministrator(committedAdminId);
            K2639217_ProductService liveProductService = new K2639217_ProductService(
                    new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), liveSession, dbConn);
            K2639217_Product liveProductInput = new K2639217_Product();
            liveProductInput.setProductName("Live Obs Veg " + tag);
            liveProductInput.setCategory(K2639217_Category.VEGETABLES);
            liveProductInput.setUnitPrice(new BigDecimal("500.00"));
            liveProductInput.setStockQuantity(30);
            liveProductInput.setLowStockThreshold(10);
            liveProductInput.setUnitOfMeasure("KG");
            K2639217_Product prod = liveProductService.addProduct(liveProductInput);
            committedProdId = prod.getProductId();

            K2639217_Customer liveCust = new K2639217_Customer(
                    committedCustUserId, committedCustId, "cust_live_" + tag + "@freshmart.lk", null,
                    "993333333V", "Live Test Customer", "0771234567", "123 Galle Road, Colombo");
            liveSession.loginAsCustomer(liveCust);
            K2639217_CartService liveCartService = new K2639217_CartService(
                    new K2639217_CartRepository(), new K2639217_ProductRepository(), liveSession, dbConn::getConnection,
                    new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection));
            liveCartService.addItem(prod.getProductCode(), 5);

            List<K2639217_DeliveryTimeSlot> slots = liveOrderService.getActiveDeliveryTimeSlots();
            K2639217_OrderService.OrderReviewSnapshot review = liveOrderService.prepareOrderReview(
                    "123 Galle Road, Colombo", "0771234567",
                    LocalDate.now(FIXED_CLOCK).plusDays(1), slots.get(0).getId(), null);
            K2639217_Order placed = liveOrderService.placeOrder(review).getOrder();
            committedOrderId = placed.getOrderId();

            // Customer logs out; admin updates status on a separate committed connection
            liveSession.logout();
            liveSession.loginAsAdministrator(committedAdminId);
            liveOrderService.progressOrderStatus(committedOrderId, K2639217_OrderStatus.PROCESSING, "Started", null);
            liveSession.logout();

            // Customer logs back in on a separate connection and sees both unread notifications
            liveSession.loginAsCustomer(liveCust);
            assertEquals(2, liveNotifService.getUnreadCount());
            List<K2639217_Notification> fetched = liveNotifService.getCustomerNotifications();
            assertEquals(2, fetched.size());
            assertEquals(2, liveNotifService.markAllRead());
            assertEquals(0, liveNotifService.getUnreadCount());
        } finally {
            try (Connection cleanConn = dbConn.getConnection()) {
                if (committedOrderId > 0) {
                    cleanConn.prepareStatement("DELETE FROM customer_notifications WHERE order_id = " + committedOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_status_history WHERE order_id = " + committedOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM invoices WHERE order_id = " + committedOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_category_summaries WHERE order_id = " + committedOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_items WHERE order_id = " + committedOrderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM orders WHERE id = " + committedOrderId).executeUpdate();
                }
                if (committedCustId > 0) {
                    cleanConn.prepareStatement("DELETE FROM carts WHERE customer_id = " + committedCustId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM customers WHERE id = " + committedCustId).executeUpdate();
                }
                if (committedProdId > 0) {
                    cleanConn.prepareStatement("DELETE FROM stock_movements WHERE product_id = " + committedProdId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM products WHERE id = " + committedProdId).executeUpdate();
                }
                if (committedCustUserId > 0) {
                    cleanConn.prepareStatement("DELETE FROM users WHERE id = " + committedCustUserId).executeUpdate();
                }
                if (committedAdminId > 0) {
                    cleanConn.prepareStatement("DELETE FROM users WHERE id = " + committedAdminId).executeUpdate();
                }
            }
        }
    }
}
