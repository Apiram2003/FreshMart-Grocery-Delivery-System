package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.database.K2639217_IsolatedTestDatabase;
import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Notification;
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
import com.freshmart.repository.K2639217_NotificationRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_PaymentRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;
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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M06.3 Order State Pattern & Concurrency Tests")
class K2639217_OrderStateTest {

    @Test
    @DisplayName("Test 01 - OrderStateFactory resolves all six statuses, rejects null, and returns immutable sets")
    void testStateFactoryResolutionAndImmutability() {
        assertThrows(IllegalArgumentException.class, () -> K2639217_OrderStateFactory.resolve(null));

        for (K2639217_OrderStatus status : K2639217_OrderStatus.values()) {
            K2639217_OrderState s1 = K2639217_OrderStateFactory.resolve(status);
            K2639217_OrderState s2 = K2639217_OrderStateFactory.resolve(status);
            assertNotNull(s1);
            assertSame(s1, s2, "Stateless state instances should be reused");
            assertEquals(status, s1.getStatus());

            Set<K2639217_OrderStatus> allowed = s1.getAllowedTransitions();
            assertThrows(UnsupportedOperationException.class, () -> allowed.add(K2639217_OrderStatus.CONFIRMED));
            List<K2639217_OrderStatus> prog = s1.getAllowedProgressionStatuses();
            assertThrows(UnsupportedOperationException.class, () -> prog.add(K2639217_OrderStatus.CONFIRMED));
        }
    }

    @Test
    @DisplayName("Test 02 - Exhaustive 36-combination state transition matrix (7 permitted, 29 prohibited)")
    void testComplete36CombinationMatrix() {
        int permittedCount = 0;
        int prohibitedCount = 0;

        for (K2639217_OrderStatus current : K2639217_OrderStatus.values()) {
            K2639217_OrderState state = K2639217_OrderStateFactory.resolve(current);
            for (K2639217_OrderStatus target : K2639217_OrderStatus.values()) {
                boolean expectedPermitted =
                        (current == K2639217_OrderStatus.CONFIRMED && (target == K2639217_OrderStatus.PROCESSING || target == K2639217_OrderStatus.CANCELLED))
                        || (current == K2639217_OrderStatus.PROCESSING && (target == K2639217_OrderStatus.PACKED || target == K2639217_OrderStatus.CANCELLED))
                        || (current == K2639217_OrderStatus.PACKED && (target == K2639217_OrderStatus.OUT_FOR_DELIVERY || target == K2639217_OrderStatus.CANCELLED))
                        || (current == K2639217_OrderStatus.OUT_FOR_DELIVERY && target == K2639217_OrderStatus.DELIVERED);

                assertEquals(expectedPermitted, state.canTransitionTo(target),
                        "Mismatch for " + current + " -> " + target);

                if (expectedPermitted) {
                    permittedCount++;
                    if (target == K2639217_OrderStatus.CANCELLED) {
                        assertTrue(state.canCancel());
                        assertDoesNotThrow(state::validateCancellation);
                    } else if (target == K2639217_OrderStatus.OUT_FOR_DELIVERY) {
                        assertDoesNotThrow(state::validateDispatch);
                    } else if (target == K2639217_OrderStatus.DELIVERED) {
                        assertDoesNotThrow(state::validateDeliveryCompletion);
                        // Generic progression must NEVER authorize DELIVERED without COD completion
                        assertThrows(IllegalStateException.class, () -> state.validateProgression(target));
                    } else {
                        assertDoesNotThrow(() -> state.validateProgression(target));
                    }
                } else {
                    prohibitedCount++;
                    if (target == K2639217_OrderStatus.CANCELLED) {
                        assertFalse(state.canCancel());
                        assertThrows(IllegalStateException.class, state::validateCancellation);
                    } else if (target == K2639217_OrderStatus.OUT_FOR_DELIVERY) {
                        assertThrows(IllegalStateException.class, state::validateDispatch);
                    } else if (target == K2639217_OrderStatus.DELIVERED) {
                        assertThrows(IllegalStateException.class, state::validateDeliveryCompletion);
                        assertThrows(IllegalStateException.class, () -> state.validateProgression(target));
                    } else {
                        assertThrows(IllegalStateException.class, () -> state.validateProgression(target));
                    }
                }
            }
        }

        assertEquals(7, permittedCount);
        assertEquals(29, prohibitedCount);
        assertEquals(36, permittedCount + prohibitedCount);
    }

    @Test
    @DisplayName("Test 03 - Terminal state behaviour, null/cancel progression guards, and OrderService query helpers")
    void testTerminalStatesAndServiceQueryHelpers() {
        K2639217_OrderState confirmed = K2639217_OrderStateFactory.resolve(K2639217_OrderStatus.CONFIRMED);
        assertFalse(confirmed.isTerminal());
        assertThrows(IllegalArgumentException.class, () -> confirmed.validateProgression(null));
        assertThrows(IllegalArgumentException.class, () -> confirmed.validateProgression(K2639217_OrderStatus.CANCELLED));
        assertFalse(confirmed.canTransitionTo(null));

        K2639217_OrderState delivered = K2639217_OrderStateFactory.resolve(K2639217_OrderStatus.DELIVERED);
        assertTrue(delivered.isTerminal());
        assertFalse(delivered.canCancel());
        assertTrue(delivered.getAllowedTransitions().isEmpty());
        assertTrue(delivered.getAllowedProgressionStatuses().isEmpty());

        K2639217_OrderState cancelled = K2639217_OrderStateFactory.resolve(K2639217_OrderStatus.CANCELLED);
        assertTrue(cancelled.isTerminal());
        assertFalse(cancelled.canCancel());
        assertTrue(cancelled.getAllowedTransitions().isEmpty());
        assertTrue(cancelled.getAllowedProgressionStatuses().isEmpty());

        K2639217_OrderService orderService = new K2639217_OrderService();
        assertTrue(orderService.getPermittedNextStatuses(null).isEmpty());
        assertTrue(orderService.getPermittedProgressionStatuses(null).isEmpty());
        assertFalse(orderService.isOrderCancellable(null));
        assertTrue(orderService.isOrderCancellable(K2639217_OrderStatus.PACKED));
        assertFalse(orderService.isOrderCancellable(K2639217_OrderStatus.OUT_FOR_DELIVERY));
        assertEquals(List.of(K2639217_OrderStatus.DELIVERED),
                orderService.getPermittedProgressionStatuses(K2639217_OrderStatus.OUT_FOR_DELIVERY));
    }

    @Test
    @DisplayName("Test 04 - Concurrent dispatch vs cancellation on PACKED order uses row lock and allows only one winner")
    void testConcurrentDispatchAndCancellationOnIsolatedDb() throws Exception {
        K2639217_DatabaseConnection dbConn = K2639217_IsolatedTestDatabase.createVerifiedConnectionManager();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Clock orderClock = Clock.fixed(Instant.parse("2026-12-01T04:30:00Z"), K2639217_OrderService.BUSINESS_ZONE);
        Clock dispatchDayClock = Clock.fixed(Instant.parse("2026-12-02T04:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);

        long adminId = 0L;
        long custUserId = 0L;
        long custId = 0L;
        long prodId = 0L;
        long orderId = 0L;

        try {
            try (Connection setupConn = dbConn.getConnection()) {
                try (Statement st = setupConn.createStatement();
                     ResultSet dbRs = st.executeQuery("SELECT DATABASE()")) {
                    assertTrue(dbRs.next());
                    assertEquals("freshmart_installation_test", dbRs.getString(1),
                            "Concurrency test must run exclusively against freshmart_installation_test.");
                }
                assertEquals("freshmart_installation_test", setupConn.getCatalog());
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (?, NULL, 'hash', 'ADMIN')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "adm_cc_" + tag);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); adminId = rs.getLong(1); }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (NULL, ?, 'hash', 'CUSTOMER')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "cust_cc_" + tag + "@freshmart.lk");
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); custUserId = rs.getLong(1); }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
                                + "VALUES (?, '996666666V', 'Concurrent User', '0771234567', '123 Galle Road, Colombo')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, custUserId);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); custId = rs.getLong(1); }
                }
            }

            K2639217_SessionManager setupSession = new K2639217_SessionManager();
            setupSession.loginAsAdministrator(adminId);
            K2639217_ProductService prodSvc = new K2639217_ProductService(
                    new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), setupSession, dbConn);
            K2639217_Product pInput = new K2639217_Product();
            pInput.setProductName("Conc Veg " + tag);
            pInput.setCategory(K2639217_Category.VEGETABLES);
            pInput.setUnitPrice(new BigDecimal("500.00"));
            pInput.setStockQuantity(30);
            pInput.setLowStockThreshold(10);
            pInput.setUnitOfMeasure("KG");
            K2639217_Product prod = prodSvc.addProduct(pInput);
            prodId = prod.getProductId();

            K2639217_Customer cust = new K2639217_Customer(
                    custUserId, custId, "cust_cc_" + tag + "@freshmart.lk", null,
                    "996666666V", "Concurrent User", "0771234567", "123 Galle Road, Colombo");
            setupSession.loginAsCustomer(cust);

            K2639217_BillingService billingSvc = new K2639217_BillingService(
                    new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection);
            K2639217_CartService cartSvc = new K2639217_CartService(
                    new K2639217_CartRepository(), new K2639217_ProductRepository(), setupSession, dbConn::getConnection, billingSvc);
            cartSvc.addItem(prod.getProductCode(), 5);

            K2639217_OrderService setupOrderSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, setupSession, orderClock, dbConn::getConnection);
            List<K2639217_DeliveryTimeSlot> slots = setupOrderSvc.getActiveDeliveryTimeSlots();
            K2639217_OrderService.OrderReviewSnapshot review = setupOrderSvc.prepareOrderReview(
                    "123 Galle Road, Colombo", "0771234567", LocalDate.now(orderClock).plusDays(1), slots.get(0).getId(), null);
            orderId = setupOrderSvc.placeOrder(review).getOrder().getOrderId();

            setupSession.loginAsAdministrator(adminId);
            setupOrderSvc.progressOrderStatus(orderId, K2639217_OrderStatus.PROCESSING, "Prep", null);
            setupOrderSvc.progressOrderStatus(orderId, K2639217_OrderStatus.PACKED, "Packed", null);

            final long targetOrderId = orderId;
            final long finalAdminId = adminId;
            K2639217_InvoiceRepository invRepo = new K2639217_InvoiceRepository(new K2639217_OrderRepository());
            K2639217_Invoice beforeInv;
            try (Connection checkConn = dbConn.getConnection()) {
                beforeInv = invRepo.findByOrderId(checkConn, orderId);
                assertNotNull(beforeInv);
            }

            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger();
            AtomicInteger failureCount = new AtomicInteger();
            java.util.concurrent.atomic.AtomicReference<String> rejectedMessage =
                    new java.util.concurrent.atomic.AtomicReference<>();

            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Future<?> adminDispatch = pool.submit(() -> {
                    K2639217_SessionManager s = new K2639217_SessionManager();
                    s.loginAsAdministrator(finalAdminId);
                    K2639217_OrderService svc = new K2639217_OrderService(
                            new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                            new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                            new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                            new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                            new K2639217_StockMovementRepository(), billingSvc, s, dispatchDayClock, dbConn::getConnection);
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        svc.progressOrderStatus(targetOrderId, K2639217_OrderStatus.OUT_FOR_DELIVERY, "Dispatched", null);
                        successCount.incrementAndGet();
                    } catch (IllegalStateException ex) {
                        rejectedMessage.set(ex.getMessage());
                        failureCount.incrementAndGet();
                    }
                    return null;
                });

                Future<?> customerCancel = pool.submit(() -> {
                    K2639217_SessionManager s = new K2639217_SessionManager();
                    s.loginAsCustomer(cust);
                    K2639217_OrderService svc = new K2639217_OrderService(
                            new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                            new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                            new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                            new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                            new K2639217_StockMovementRepository(), billingSvc, s, dispatchDayClock, dbConn::getConnection);
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        svc.cancelOrder(targetOrderId, K2639217_CancellationReason.CHANGED_MIND, "Cancel");
                        successCount.incrementAndGet();
                    } catch (IllegalStateException ex) {
                        rejectedMessage.set(ex.getMessage());
                        failureCount.incrementAndGet();
                    }
                    return null;
                });

                assertTrue(ready.await(5, TimeUnit.SECONDS));
                start.countDown();
                adminDispatch.get(10, TimeUnit.SECONDS);
                customerCancel.get(10, TimeUnit.SECONDS);
            } finally {
                pool.shutdownNow();
                assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS),
                        "Concurrency worker threads must terminate before fixture cleanup.");
            }

            assertEquals(1, successCount.get(), "Exactly one competing lifecycle operation must succeed");
            assertEquals(1, failureCount.get(), "The losing competing lifecycle operation must be rejected");
            assertNotNull(rejectedMessage.get());

            K2639217_Order finalOrder = setupOrderSvc.getOrderById(orderId);
            assertNull(finalOrder.getPayment());
            assertEquals(4, finalOrder.getStatusHistories().size());
            setupSession.loginAsCustomer(cust);
            List<K2639217_Notification> notifs = new K2639217_NotificationService(
                    new K2639217_NotificationRepository(), setupSession, dbConn::getConnection).getCustomerNotifications();
            assertEquals(4, notifs.size());

            try (Connection checkConn = dbConn.getConnection()) {
                assertInvoiceUnchanged(invRepo, checkConn, orderId, beforeInv);
                if (finalOrder.getStatus() == K2639217_OrderStatus.OUT_FOR_DELIVERY) {
                    assertEquals(K2639217_PaymentStatus.UNPAID, finalOrder.getPaymentStatus());
                    assertNull(finalOrder.getCancellation());
                    assertEquals(25, prodSvc.findByCode(prod.getProductCode()).getStockQuantity());
                    assertTrue(rejectedMessage.get().contains("Order cannot be cancelled from status: Out for Delivery"));
                    assertTrue(notifs.stream().anyMatch(n -> "PACKED_TO_OUT_FOR_DELIVERY".equals(n.getTransitionKey())));
                    assertFalse(notifs.stream().anyMatch(n -> "PACKED_TO_CANCELLED".equals(n.getTransitionKey())));
                    assertOrderMovements(checkConn, prod.getProductId(), orderId, 1, 0);
                } else {
                    assertEquals(K2639217_OrderStatus.CANCELLED, finalOrder.getStatus());
                    assertEquals(K2639217_PaymentStatus.CANCELLED, finalOrder.getPaymentStatus());
                    assertNotNull(finalOrder.getCancellation());
                    assertEquals(30, prodSvc.findByCode(prod.getProductCode()).getStockQuantity());
                    assertTrue(rejectedMessage.get().contains("Invalid status transition from Cancelled to Out for Delivery"));
                    assertTrue(notifs.stream().anyMatch(n -> "PACKED_TO_CANCELLED".equals(n.getTransitionKey())));
                    assertFalse(notifs.stream().anyMatch(n -> "PACKED_TO_OUT_FOR_DELIVERY".equals(n.getTransitionKey())));
                    assertOrderMovements(checkConn, prod.getProductId(), orderId, 1, 1);
                }
            }
        } finally {
            cleanupAndVerifyAbsent(dbConn, orderId, custId, prodId, custUserId, adminId);
        }
    }

    @Test
    @DisplayName("Test 05 - Dispatch-specific rollback on Observer failure leaves PACKED status, history, and notifications intact")
    void testDispatchRollbackOnObserverFailure() throws Exception {
        K2639217_DatabaseConnection dbConn = K2639217_IsolatedTestDatabase.createVerifiedConnectionManager();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Clock orderClock = Clock.fixed(Instant.parse("2026-12-01T04:30:00Z"), K2639217_OrderService.BUSINESS_ZONE);
        Clock dispatchDayClock = Clock.fixed(Instant.parse("2026-12-02T04:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);

        long adminId = 0L;
        long custUserId = 0L;
        long custId = 0L;
        long prodId = 0L;
        long orderId = 0L;

        try {
            try (Connection setupConn = dbConn.getConnection();
                 Statement st = setupConn.createStatement();
                 ResultSet dbRs = st.executeQuery("SELECT DATABASE()")) {
                assertTrue(dbRs.next());
                assertEquals("freshmart_installation_test", dbRs.getString(1));
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (?, NULL, 'hash', 'ADMIN')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "adm_drb_" + tag);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); adminId = rs.getLong(1); }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (NULL, ?, 'hash', 'CUSTOMER')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "cust_drb_" + tag + "@freshmart.lk");
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); custUserId = rs.getLong(1); }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
                                + "VALUES (?, '997777777V', 'Dispatch RB User', '0771234567', '123 Galle Road, Colombo')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, custUserId);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); custId = rs.getLong(1); }
                }
            }

            K2639217_SessionManager session = new K2639217_SessionManager();
            session.loginAsAdministrator(adminId);
            K2639217_ProductService prodSvc = new K2639217_ProductService(
                    new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), session, dbConn);
            K2639217_Product pInput = new K2639217_Product();
            pInput.setProductName("DRB Veg " + tag);
            pInput.setCategory(K2639217_Category.VEGETABLES);
            pInput.setUnitPrice(new BigDecimal("500.00"));
            pInput.setStockQuantity(30);
            pInput.setLowStockThreshold(10);
            pInput.setUnitOfMeasure("KG");
            K2639217_Product prod = prodSvc.addProduct(pInput);
            prodId = prod.getProductId();

            K2639217_Customer cust = new K2639217_Customer(
                    custUserId, custId, "cust_drb_" + tag + "@freshmart.lk", null,
                    "997777777V", "Dispatch RB User", "0771234567", "123 Galle Road, Colombo");
            session.loginAsCustomer(cust);

            K2639217_BillingService billingSvc = new K2639217_BillingService(
                    new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection);
            K2639217_CartService cartSvc = new K2639217_CartService(
                    new K2639217_CartRepository(), new K2639217_ProductRepository(), session, dbConn::getConnection, billingSvc);
            cartSvc.addItem(prod.getProductCode(), 5);

            K2639217_OrderService normalSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, session, orderClock, dbConn::getConnection);
            List<K2639217_DeliveryTimeSlot> slots = normalSvc.getActiveDeliveryTimeSlots();
            K2639217_OrderService.OrderReviewSnapshot review = normalSvc.prepareOrderReview(
                    "123 Galle Road, Colombo", "0771234567", LocalDate.now(orderClock).plusDays(1), slots.get(0).getId(), null);
            orderId = normalSvc.placeOrder(review).getOrder().getOrderId();

            session.loginAsAdministrator(adminId);
            normalSvc.progressOrderStatus(orderId, K2639217_OrderStatus.PROCESSING, "Prep", null);
            normalSvc.progressOrderStatus(orderId, K2639217_OrderStatus.PACKED, "Packed", null);

            K2639217_InvoiceRepository invRepo = new K2639217_InvoiceRepository(new K2639217_OrderRepository());
            K2639217_Invoice beforeInv;
            try (Connection checkConn = dbConn.getConnection()) {
                beforeInv = invRepo.findByOrderId(checkConn, orderId);
                assertNotNull(beforeInv);
            }

            K2639217_OrderService failingDispatchSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, session, dispatchDayClock, dbConn::getConnection);
            failingDispatchSvc.registerStatusObserver((conn, ev) -> {
                throw new SQLException("Simulated dispatch notification failure");
            });

            final long targetOrderId = orderId;
            assertThrows(SQLException.class, () ->
                    failingDispatchSvc.progressOrderStatus(targetOrderId, K2639217_OrderStatus.OUT_FOR_DELIVERY, "Dispatched", null));

            K2639217_Order afterFail = normalSvc.getOrderById(orderId);
            assertEquals(K2639217_OrderStatus.PACKED, afterFail.getStatus());
            assertEquals(K2639217_PaymentStatus.UNPAID, afterFail.getPaymentStatus());
            assertNull(afterFail.getPayment());
            assertNull(afterFail.getCancellation());
            assertEquals(25, prodSvc.findByCode(prod.getProductCode()).getStockQuantity());
            assertEquals(3, afterFail.getStatusHistories().size());

            try (Connection checkConn = dbConn.getConnection()) {
                assertOrderMovements(checkConn, prod.getProductId(), orderId, 1, 0);
                assertInvoiceUnchanged(invRepo, checkConn, orderId, beforeInv);
            }

            session.loginAsCustomer(cust);
            List<K2639217_Notification> notifs = new K2639217_NotificationService(
                    new K2639217_NotificationRepository(), session, dbConn::getConnection).getCustomerNotifications();
            assertEquals(3, notifs.size());
            assertFalse(notifs.stream().anyMatch(n -> "PACKED_TO_OUT_FOR_DELIVERY".equals(n.getTransitionKey())));
        } finally {
            cleanupAndVerifyAbsent(dbConn, orderId, custId, prodId, custUserId, adminId);
        }
    }

    @Test
    @DisplayName("Test 06 - S01-S03: Deterministic Outcome A (Dispatch wins, Cancellation rejected)")
    void testDeterministicDispatchWinsOutcome() throws Exception {
        runDeterministicPackedOutcome(true);
    }

    @Test
    @DisplayName("Test 07 - S01-S03: Deterministic Outcome B (Cancellation wins, Dispatch rejected)")
    void testDeterministicCancellationWinsOutcome() throws Exception {
        runDeterministicPackedOutcome(false);
    }

    private void runDeterministicPackedOutcome(boolean dispatchFirst) throws Exception {
        K2639217_DatabaseConnection dbConn = K2639217_IsolatedTestDatabase.createVerifiedConnectionManager();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Clock orderClock = Clock.fixed(Instant.parse("2026-12-01T04:30:00Z"), K2639217_OrderService.BUSINESS_ZONE);
        Clock dispatchDayClock = Clock.fixed(Instant.parse("2026-12-02T04:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);

        long adminId = 0L, custUserId = 0L, custId = 0L, prodId = 0L, orderId = 0L;
        try {
            K2639217_Customer cust;
            try (Connection setupConn = dbConn.getConnection()) {
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (?, NULL, 'hash', 'ADMIN')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "adm_d_" + tag);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); adminId = rs.getLong(1); }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (NULL, ?, 'hash', 'CUSTOMER')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "cust_d_" + tag + "@freshmart.lk");
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); custUserId = rs.getLong(1); }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
                                + "VALUES (?, ?, ?, '0771234567', '123 Galle Road, Colombo')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, custUserId);
                    ps.setString(2, "99823456" + (dispatchFirst ? "3V" : "4V"));
                    ps.setString(3, "Det User " + tag);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); custId = rs.getLong(1); }
                }
                cust = new K2639217_CustomerRepository().getFullProfile(setupConn, custUserId);
            }

            K2639217_SessionManager session = new K2639217_SessionManager();
            session.loginAsAdministrator(adminId);
            K2639217_ProductService prodSvc = new K2639217_ProductService(
                    new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), session, dbConn);
            K2639217_Product pInput = new K2639217_Product();
            pInput.setProductName("Det Carrot " + tag);
            pInput.setCategory(K2639217_Category.VEGETABLES);
            pInput.setUnitPrice(new BigDecimal("500.00"));
            pInput.setStockQuantity(30);
            pInput.setLowStockThreshold(5);
            pInput.setUnitOfMeasure("KG");
            K2639217_Product prod = prodSvc.addProduct(pInput);
            prodId = prod.getProductId();

            K2639217_BillingService billingSvc = new K2639217_BillingService(
                    new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection);
            K2639217_CartService cartSvc = new K2639217_CartService(
                    new K2639217_CartRepository(), new K2639217_ProductRepository(), session, dbConn::getConnection, billingSvc);
            K2639217_OrderService orderSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, session, orderClock, dbConn::getConnection);

            session.loginAsCustomer(cust);
            cartSvc.addItem(prod.getProductCode(), 5);
            K2639217_DeliveryTimeSlot slot = orderSvc.getActiveDeliveryTimeSlots().get(0);
            K2639217_OrderService.OrderReviewSnapshot review = orderSvc.prepareOrderReview(
                    "45 Lotus Road, Colombo", "0771234567", LocalDate.now(orderClock).plusDays(1), slot.getId(), null);
            orderId = orderSvc.placeOrder(review).getOrder().getOrderId();

            K2639217_OrderService daySvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, session, dispatchDayClock, dbConn::getConnection);

            session.loginAsAdministrator(adminId);
            daySvc.progressOrderStatus(orderId, K2639217_OrderStatus.PROCESSING, "Prep", null);
            daySvc.progressOrderStatus(orderId, K2639217_OrderStatus.PACKED, "Packed", null);

            K2639217_InvoiceRepository invRepo = new K2639217_InvoiceRepository(new K2639217_OrderRepository());
            K2639217_Invoice beforeInv;
            try (Connection checkConn = dbConn.getConnection()) {
                beforeInv = invRepo.findByOrderId(checkConn, orderId);
                assertNotNull(beforeInv);
            }

            final long targetOrderId = orderId;
            if (dispatchFirst) {
                daySvc.progressOrderStatus(targetOrderId, K2639217_OrderStatus.OUT_FOR_DELIVERY, "Dispatched", null);
                session.loginAsCustomer(cust);
                assertThrows(IllegalStateException.class,
                        () -> daySvc.cancelOrder(targetOrderId, K2639217_CancellationReason.CHANGED_MIND, "Late cancel"));

                K2639217_Order after = daySvc.getOrderById(targetOrderId);
                assertEquals(K2639217_OrderStatus.OUT_FOR_DELIVERY, after.getStatus());
                assertEquals(K2639217_PaymentStatus.UNPAID, after.getPaymentStatus());
                assertEquals(25, prodSvc.findByCode(prod.getProductCode()).getStockQuantity());
                try (Connection checkConn = dbConn.getConnection()) {
                    assertOrderMovements(checkConn, prodId, targetOrderId, 1, 0);
                    assertInvoiceUnchanged(invRepo, checkConn, targetOrderId, beforeInv);
                }
            } else {
                session.loginAsCustomer(cust);
                daySvc.cancelOrder(targetOrderId, K2639217_CancellationReason.CHANGED_MIND, "Cancel first");
                session.loginAsAdministrator(adminId);
                assertThrows(IllegalStateException.class,
                        () -> daySvc.progressOrderStatus(targetOrderId, K2639217_OrderStatus.OUT_FOR_DELIVERY, "Late dispatch", null));

                K2639217_Order after = daySvc.getOrderById(targetOrderId);
                assertEquals(K2639217_OrderStatus.CANCELLED, after.getStatus());
                assertEquals(K2639217_PaymentStatus.CANCELLED, after.getPaymentStatus());
                assertEquals(30, prodSvc.findByCode(prod.getProductCode()).getStockQuantity());
                try (Connection checkConn = dbConn.getConnection()) {
                    assertOrderMovements(checkConn, prodId, targetOrderId, 1, 1);
                    assertInvoiceUnchanged(invRepo, checkConn, targetOrderId, beforeInv);
                }
            }
        } finally {
            cleanupAndVerifyAbsent(dbConn, orderId, custId, prodId, custUserId, adminId);
        }
    }

    private void assertInvoiceUnchanged(K2639217_InvoiceRepository invRepo, Connection conn,
                                        long orderId, K2639217_Invoice beforeInv) throws SQLException {
        K2639217_Invoice afterInv = invRepo.findByOrderId(conn, orderId);
        assertNotNull(afterInv);
        assertEquals(beforeInv.getInvoiceId(), afterInv.getInvoiceId());
        assertEquals(beforeInv.getInvoiceNumber(), afterInv.getInvoiceNumber());
        assertEquals(beforeInv.getTotalProductValue(), afterInv.getTotalProductValue());
        assertEquals(beforeInv.getTotalDiscount(), afterInv.getTotalDiscount());
        assertEquals(beforeInv.getTotalDeliveryFee(), afterInv.getTotalDeliveryFee());
        assertEquals(beforeInv.getTotalTax(), afterInv.getTotalTax());
        assertEquals(beforeInv.getFinalAmount(), afterInv.getFinalAmount());
        assertEquals(beforeInv.getItems().size(), afterInv.getItems().size());
    }

    private void assertOrderMovements(Connection conn, long productId, long orderId,
                                      int expectedDeductions, int expectedCancellations) throws SQLException {
        List<K2639217_StockMovement> all = new K2639217_StockMovementRepository()
                .findMovements(conn, productId, null, null);
        List<K2639217_StockMovement> forOrder = all.stream()
                .filter(m -> Long.valueOf(orderId).equals(m.getRelatedOrderId()))
                .toList();
        long deductions = forOrder.stream()
                .filter(m -> m.getMovementType() == K2639217_StockMovement.MovementType.ORDER_DEDUCTION)
                .count();
        long cancellations = forOrder.stream()
                .filter(m -> m.getMovementType() == K2639217_StockMovement.MovementType.ORDER_CANCELLATION)
                .count();
        assertEquals(expectedDeductions, deductions, "Unexpected ORDER_DEDUCTION movement count");
        assertEquals(expectedCancellations, cancellations, "Unexpected ORDER_CANCELLATION movement count");
    }

    private void cleanupAndVerifyAbsent(K2639217_DatabaseConnection dbConn, long orderId,
                                        long custId, long prodId, long custUserId, long adminId) throws SQLException {
        try (Connection cleanConn = dbConn.getConnection()) {
            if (orderId > 0) {
                executeDelete(cleanConn, "DELETE FROM order_cancellations WHERE order_id = ?", orderId);
                executeDelete(cleanConn, "DELETE FROM customer_notifications WHERE order_id = ?", orderId);
                executeDelete(cleanConn, "DELETE FROM order_status_history WHERE order_id = ?", orderId);
                executeDelete(cleanConn, "DELETE FROM invoices WHERE order_id = ?", orderId);
                executeDelete(cleanConn, "DELETE FROM order_category_summaries WHERE order_id = ?", orderId);
                executeDelete(cleanConn, "DELETE FROM order_items WHERE order_id = ?", orderId);
                executeDelete(cleanConn, "DELETE FROM orders WHERE id = ?", orderId);
            }
            if (custId > 0) {
                executeDelete(cleanConn, "DELETE FROM cart_items WHERE cart_id IN (SELECT id FROM carts WHERE customer_id = ?)", custId);
                executeDelete(cleanConn, "DELETE FROM carts WHERE customer_id = ?", custId);
                executeDelete(cleanConn, "DELETE FROM customers WHERE id = ?", custId);
            }
            if (prodId > 0) {
                executeDelete(cleanConn, "DELETE FROM stock_movements WHERE product_id = ?", prodId);
                executeDelete(cleanConn, "DELETE FROM products WHERE id = ?", prodId);
            }
            if (custUserId > 0) {
                executeDelete(cleanConn, "DELETE FROM users WHERE id = ?", custUserId);
            }
            if (adminId > 0) {
                executeDelete(cleanConn, "DELETE FROM users WHERE id = ?", adminId);
            }
        }
        try (Connection verifyConn = dbConn.getConnection()) {
            if (orderId > 0) {
                assertEquals(0, countById(verifyConn, "SELECT COUNT(*) FROM orders WHERE id = ?", orderId));
                assertEquals(0, countById(verifyConn, "SELECT COUNT(*) FROM invoices WHERE order_id = ?", orderId));
                assertEquals(0, countById(verifyConn, "SELECT COUNT(*) FROM customer_notifications WHERE order_id = ?", orderId));
            }
            if (custId > 0) {
                assertEquals(0, countById(verifyConn, "SELECT COUNT(*) FROM customers WHERE id = ?", custId));
            }
            if (prodId > 0) {
                assertEquals(0, countById(verifyConn, "SELECT COUNT(*) FROM products WHERE id = ?", prodId));
                assertEquals(0, countById(verifyConn, "SELECT COUNT(*) FROM stock_movements WHERE product_id = ?", prodId));
            }
            if (custUserId > 0) {
                assertEquals(0, countById(verifyConn, "SELECT COUNT(*) FROM users WHERE id = ?", custUserId));
            }
            if (adminId > 0) {
                assertEquals(0, countById(verifyConn, "SELECT COUNT(*) FROM users WHERE id = ?", adminId));
            }
        }
    }

    private void executeDelete(Connection conn, String sql, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private int countById(Connection conn, String sql, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }
}
