package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCancellation;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_Payment;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_PaymentRepository;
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

@DisplayName("AG07 Order History, Status Machine, Cancellation & COD Payment Tests")
class K2639217_OrderManagementTest {

    // 2026-12-09T12:00:00+05:30 (Asia/Colombo)
    private static final Instant ORDER_INSTANT = Instant.parse("2026-12-09T06:30:00Z");
    // Delivery day (2026-12-10T10:00:00+05:30, inside 08:00-11:00 slot)
    private static final Instant DELIVERY_DAY_INSTANT = Instant.parse("2026-12-10T04:30:00Z");
    // Late delivery (2026-12-10T21:00:00+05:30, after 08:00-11:00 slot ends)
    private static final Instant LATE_INSTANT = Instant.parse("2026-12-10T15:30:00Z");

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_OrderRepository orderRepo;
    private K2639217_InvoiceRepository invoiceRepo;
    private K2639217_PaymentRepository paymentRepo;
    private K2639217_CartRepository cartRepo;
    private K2639217_ProductRepository productRepo;
    private K2639217_CategoryRepository categoryRepo;
    private K2639217_DeliveryTimeSlotRepository slotRepo;
    private K2639217_CustomerRepository customerRepo;
    private K2639217_StockMovementRepository movementRepo;
    private K2639217_BillingService billingService;
    private K2639217_ProductService productService;
    private K2639217_InventoryService inventoryService;
    private K2639217_CartService cartService;
    private K2639217_InvoiceService invoiceService;

    private long adminId;
    private K2639217_Customer customer1;
    private K2639217_Customer customer2;
    private String tag;

    @BeforeEach
    void setUp() throws SQLException {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        connection = new K2639217_DatabaseConnection(config).getConnection();
        connection.setAutoCommit(false);

        tag = UUID.randomUUID().toString().substring(0, 8);
        sessionManager = new K2639217_SessionManager();

        adminId = insertUser("ADMIN", "adm_m_" + tag, null);
        customer1 = insertCustomer("c1_m_" + tag + "@freshmart.lk", "994234561V");
        customer2 = insertCustomer("c2_m_" + tag + "@freshmart.lk", "994234562V");

        orderRepo = new K2639217_OrderRepository();
        invoiceRepo = new K2639217_InvoiceRepository(orderRepo);
        paymentRepo = new K2639217_PaymentRepository();
        cartRepo = new K2639217_CartRepository();
        productRepo = new K2639217_ProductRepository();
        categoryRepo = new K2639217_CategoryRepository();
        slotRepo = new K2639217_DeliveryTimeSlotRepository();
        customerRepo = new K2639217_CustomerRepository();
        movementRepo = new K2639217_StockMovementRepository();
        billingService = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), categoryRepo, () -> connection);
        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager,
                new K2639217_DatabaseConnection(config));
        inventoryService = new K2639217_InventoryService(productRepo, movementRepo, sessionManager,
                new K2639217_DatabaseConnection(config));
        cartService = new K2639217_CartService(cartRepo, productRepo, sessionManager, () -> connection, billingService);
        invoiceService = new K2639217_InvoiceService(invoiceRepo, sessionManager, () -> connection);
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

    private K2639217_OrderService orderServiceAt(Instant instant) {
        return new K2639217_OrderService(
                orderRepo, invoiceRepo, paymentRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService, sessionManager,
                Clock.fixed(instant, K2639217_OrderService.BUSINESS_ZONE), () -> connection);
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
            ps.setString(3, "Mgmt Customer " + tag);
            ps.setString(4, "0771234567");
            ps.setString(5, "88 Peradeniya Road, Kandy");
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                return new K2639217_Customer(userId, rs.getLong(1), email, null, nic,
                        "Mgmt Customer " + tag, "0771234567", "88 Peradeniya Road, Kandy");
            }
        }
    }

    private K2639217_Product createProduct(String name, K2639217_Category cat,
                                           String price, int stock) throws SQLException {
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_m_" + tag));
        K2639217_Product p = new K2639217_Product();
        p.setProductName("MG" + tag + " " + name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(stock);
        p.setLowStockThreshold(5);
        p.setUnitOfMeasure("KG");
        return productService.addProduct(connection, p);
    }

    private K2639217_Order placeSampleOrder(K2639217_Customer cust, K2639217_Product prod, int qty) throws SQLException {
        K2639217_OrderService svc = orderServiceAt(ORDER_INSTANT);
        List<K2639217_DeliveryTimeSlot> slots = svc.getActiveDeliveryTimeSlots(connection);
        LocalDate tomorrow = LocalDate.now(Clock.fixed(ORDER_INSTANT, K2639217_OrderService.BUSINESS_ZONE)).plusDays(1);
        sessionManager.loginAsCustomer(cust);
        cartService.addItem(connection, prod.getProductCode(), qty);
        K2639217_OrderService.OrderReviewSnapshot review = svc.prepareOrderReview(
                connection, "88 Peradeniya Road, Kandy", "0771234567", tomorrow, slots.get(0).getId(), null);
        return svc.placeOrder(connection, review).getOrder();
    }

    @Test
    @DisplayName("Order history isolation, admin search/filters, and guest rejection")
    void testOrderHistoryIsolationAndFilters() throws SQLException {
        K2639217_Product p = createProduct("Carrots", K2639217_Category.VEGETABLES, "2200.00", 50);
        K2639217_Order o1 = placeSampleOrder(customer1, p, 1);
        K2639217_Order o2 = placeSampleOrder(customer2, p, 1);

        K2639217_OrderService svc = orderServiceAt(ORDER_INSTANT);

        // Customer1 sees only o1
        sessionManager.loginAsCustomer(customer1);
        K2639217_OrderRepository.OrderPage c1Page = svc.getCustomerOrders(connection, o1.getOrderCode(), null, null, null, 1);
        assertEquals(1, c1Page.getTotalItems());
        assertEquals(o1.getOrderCode(), c1Page.getItems().get(0).getOrderCode());
        assertEquals(0, svc.getCustomerOrders(connection, o2.getOrderCode(), null, null, null, 1).getTotalItems());

        // Guest rejected
        sessionManager.startGuestSession();
        assertThrows(SecurityException.class, () -> svc.getCustomerOrders(connection, null, null, null, null, 1));
        assertThrows(SecurityException.class, () -> svc.getAdminOrders(connection, null, null, null, null, null, null, 1));

        // Admin sees both via search/filters
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_m_" + tag));
        K2639217_OrderRepository.OrderPage adminPage = svc.getAdminOrders(
                connection, o2.getOrderCode(), K2639217_OrderStatus.CONFIRMED,
                K2639217_PaymentStatus.UNPAID, o2.getDeliveryDate(), null, null, 1);
        assertEquals(1, adminPage.getTotalItems());
        assertEquals(o2.getOrderCode(), adminPage.getItems().get(0).getOrderCode());
    }

    @Test
    @DisplayName("Status state machine, early/late dispatch rules, and atomic COD payment on delivery")
    void testStatusMachineAndCodPayment() throws SQLException {
        K2639217_Product p = createProduct("Potatoes", K2639217_Category.VEGETABLES, "2500.00", 30);
        K2639217_Order order = placeSampleOrder(customer1, p, 1);

        K2639217_OrderService day0Svc = orderServiceAt(ORDER_INSTANT);

        // Customer cannot progress status
        assertThrows(SecurityException.class, () ->
                day0Svc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PROCESSING, null, null));

        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_m_" + tag));

        // Skipped transition CONFIRMED -> PACKED rejected
        assertThrows(IllegalStateException.class, () ->
                day0Svc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PACKED, null, null));

        // Processing and Packing allowed before delivery date
        day0Svc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PROCESSING, "Preparing", null);
        day0Svc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PACKED, "Packed", null);

        // Backward transition PACKED -> PROCESSING rejected
        assertThrows(IllegalStateException.class, () ->
                day0Svc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PROCESSING, null, null));

        // Early dispatch before scheduled delivery date rejected
        assertThrows(IllegalStateException.class, () ->
                day0Svc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.OUT_FOR_DELIVERY, null, null));

        // On delivery day (inside slot), dispatch succeeds without late reason
        K2639217_OrderService deliveryDaySvc = orderServiceAt(DELIVERY_DAY_INSTANT);
        deliveryDaySvc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.OUT_FOR_DELIVERY, "On route", null);

        // Late delivery without reason rejected
        K2639217_OrderService lateSvc = orderServiceAt(LATE_INSTANT);
        assertThrows(IllegalArgumentException.class, () ->
                lateSvc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.DELIVERED, "  ", order.getFinalPayable()));

        // Partial/wrong COD payment rejected
        assertThrows(IllegalArgumentException.class, () ->
                lateSvc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.DELIVERED,
                        "Traffic delay", order.getFinalPayable().subtract(new BigDecimal("1.00"))));

        // Valid full COD payment + late reason succeeds atomically
        K2639217_Order delivered = lateSvc.progressOrderStatus(
                connection, order.getOrderId(), K2639217_OrderStatus.DELIVERED,
                "Delivered after traffic delay", order.getFinalPayable());
        assertEquals(K2639217_OrderStatus.DELIVERED, delivered.getStatus());
        assertEquals(K2639217_PaymentStatus.PAID, delivered.getPaymentStatus());
        assertEquals(new BigDecimal("0.00"), delivered.getOutstandingAmount());
        assertNotNull(delivered.getPayment());
        assertEquals(order.getFinalPayable(), delivered.getPayment().getAmount());
        assertEquals(5, delivered.getStatusHistories().size()); // NEW->CONFIRMED + 4 transitions

        // Terminal status cannot be cancelled or progressed; stock not deducted again
        assertThrows(IllegalStateException.class, () ->
                lateSvc.cancelOrder(connection, order.getOrderId(), K2639217_CancellationReason.CHANGED_MIND, null));
        assertEquals(29, productRepo.findById(connection, p.getProductId()).getStockQuantity());
    }

    @Test
    @DisplayName("Atomic cancellation restores stock, preserves soft-delete/manual override, and updates invoice balance")
    void testAtomicCancellationAndStockRestoration() throws SQLException {
        K2639217_Product p = createProduct("Spinach", K2639217_Category.VEGETABLES, "2100.00", 20);
        K2639217_Order order = placeSampleOrder(customer1, p, 2); // stock -> 18

        // Admin soft-deletes product and sets manual override to OUT_OF_STOCK after order placement
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_m_" + tag));
        inventoryService.setManualStockStatusOverride(connection, p.getProductCode(), "Out of Stock");
        productService.softDeleteProduct(connection, p.getProductCode());

        K2639217_OrderService svc = orderServiceAt(ORDER_INSTANT);

        // Cross-customer cancellation rejected
        sessionManager.loginAsCustomer(customer2);
        assertThrows(SecurityException.class, () ->
                svc.cancelOrder(connection, order.getOrderId(), K2639217_CancellationReason.CHANGED_MIND, null));

        // Customer1 cannot use admin-only reason or OTHER without notes
        sessionManager.loginAsCustomer(customer1);
        assertThrows(SecurityException.class, () ->
                svc.cancelOrder(connection, order.getOrderId(), K2639217_CancellationReason.STOCK_ISSUE, null));
        assertThrows(IllegalArgumentException.class, () ->
                svc.cancelOrder(connection, order.getOrderId(), K2639217_CancellationReason.OTHER, "  "));

        // Valid cancellation by customer1
        K2639217_Order cancelled = svc.cancelOrder(
                connection, order.getOrderId(), K2639217_CancellationReason.CHANGED_MIND, "Ordered extra");
        assertEquals(K2639217_OrderStatus.CANCELLED, cancelled.getStatus());
        assertEquals(K2639217_PaymentStatus.CANCELLED, cancelled.getPaymentStatus());
        assertEquals(new BigDecimal("0.00"), cancelled.getOutstandingAmount());
        assertNotNull(cancelled.getCancellation());

        // Stock restored to 20, softDelete remains true, manual override preserved
        K2639217_Product afterCancel = productRepo.findById(connection, p.getProductId());
        assertEquals(20, afterCancel.getStockQuantity());
        assertTrue(afterCancel.isSoftDelete());
        assertEquals("Out of Stock", afterCancel.getManualStockStatusOverride());

        // ORDER_CANCELLATION movement recorded
        List<K2639217_StockMovement> cancelMoves = movementRepo.findMovements(
                connection, p.getProductId(), null, "ORDER_CANCELLATION");
        assertEquals(1, cancelMoves.size());
        assertEquals(2, cancelMoves.get(0).getQuantityChange());

        // Cart remains empty (no automatic restoration)
        assertEquals(0, cartService.getCart(connection).getDistinctProductCount());

        // Invoice preserves original total while showing CANCELLED and zero outstanding
        K2639217_Invoice inv = invoiceService.getInvoiceByOrderId(connection, order.getOrderId());
        assertEquals(K2639217_OrderStatus.CANCELLED, inv.getOrderStatus());
        assertEquals(order.getFinalPayable(), inv.getFinalAmount());
        assertEquals(new BigDecimal("0.00"), inv.getOutstandingAmount());

        // Duplicate cancellation rejected without restoring stock again
        assertThrows(IllegalStateException.class, () ->
                svc.cancelOrder(connection, order.getOrderId(), K2639217_CancellationReason.CHANGED_MIND, null));
        assertEquals(20, productRepo.findById(connection, p.getProductId()).getStockQuantity());
    }

    @Test
    @DisplayName("Checkout regression: stale review with identical final payable is rejected")
    void testStaleReviewWithIdenticalFinalPayableRejected() throws SQLException {
        K2639217_Product p1 = createProduct("ItemA", K2639217_Category.VEGETABLES, "1000.00", 20);
        K2639217_Product p2 = createProduct("ItemB", K2639217_Category.VEGETABLES, "1000.00", 20);
        K2639217_OrderService svc = orderServiceAt(ORDER_INSTANT);
        K2639217_DeliveryTimeSlot slot = svc.getActiveDeliveryTimeSlots(connection).get(0);
        LocalDate tomorrow = LocalDate.now(Clock.fixed(ORDER_INSTANT, K2639217_OrderService.BUSINESS_ZONE)).plusDays(1);

        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, p1.getProductCode(), 2); // 2000.00
        K2639217_OrderService.OrderReviewSnapshot review = svc.prepareOrderReview(
                connection, "88 Peradeniya Road, Kandy", "0771234567", tomorrow, slot.getId(), null);

        // Cart changes to 1x ItemA + 1x ItemB (still 2000.00 subtotal -> identical 2400.00 final payable!)
        cartService.updateItemQuantity(connection, p1.getProductCode(), 1);
        cartService.addItem(connection, p2.getProductCode(), 1);

        assertThrows(K2639217_OrderService.ReviewChangedException.class, () ->
                svc.placeOrder(connection, review));
    }

    @Test
    @DisplayName("Proxy transaction rollback on cancellation and payment persistence failures")
    void testProxyRollbackOnCancellationAndPaymentFailure() throws SQLException {
        K2639217_Product p = createProduct("Tomato", K2639217_Category.VEGETABLES, "2200.00", 20);
        K2639217_Order order = placeSampleOrder(customer1, p, 1);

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

        K2639217_OrderRepository failingCancelRepo = new K2639217_OrderRepository() {
            @Override
            public void insertCancellation(Connection conn, K2639217_OrderCancellation c) throws SQLException {
                throw new SQLException("Simulated cancellation insert failure");
            }
        };
        K2639217_OrderService failingCancelSvc = new K2639217_OrderService(
                failingCancelRepo, invoiceRepo, paymentRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService, sessionManager,
                Clock.fixed(ORDER_INSTANT, K2639217_OrderService.BUSINESS_ZONE), () -> proxyConn);

        sessionManager.loginAsCustomer(customer1);
        assertThrows(SQLException.class, () ->
                failingCancelSvc.cancelOrder(order.getOrderId(), K2639217_CancellationReason.CHANGED_MIND, null));
        assertTrue(rolledBack.get());
        assertFalse(committed.get());

        // Test failed payment insert rollback
        rolledBack.set(false);
        committed.set(false);
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_m_" + tag));
        K2639217_OrderService deliverySvc = orderServiceAt(DELIVERY_DAY_INSTANT);
        deliverySvc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PROCESSING, null, null);
        deliverySvc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.PACKED, null, null);
        deliverySvc.progressOrderStatus(connection, order.getOrderId(), K2639217_OrderStatus.OUT_FOR_DELIVERY, null, null);

        K2639217_PaymentRepository failingPayRepo = new K2639217_PaymentRepository() {
            @Override
            public void insertPayment(Connection conn, K2639217_Payment pay) throws SQLException {
                throw new SQLException("Simulated payment insert failure");
            }
        };
        K2639217_OrderService failingPaySvc = new K2639217_OrderService(
                orderRepo, invoiceRepo, failingPayRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService, sessionManager,
                Clock.fixed(DELIVERY_DAY_INSTANT, K2639217_OrderService.BUSINESS_ZONE), () -> proxyConn);

        assertThrows(SQLException.class, () ->
                failingPaySvc.progressOrderStatus(order.getOrderId(), K2639217_OrderStatus.DELIVERED,
                        "Delivered", order.getFinalPayable()));
        assertTrue(rolledBack.get());
        assertFalse(committed.get());
    }
}
