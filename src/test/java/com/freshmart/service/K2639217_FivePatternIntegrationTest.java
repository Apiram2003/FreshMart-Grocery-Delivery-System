package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.database.K2639217_IsolatedTestDatabase;
import com.freshmart.model.K2639217_AdminDashboardData;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_CustomerDashboardData;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Notification;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DashboardRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_NotificationRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_PaymentRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M08.4 Complete Five-Pattern End-to-End Integration Tests")
class K2639217_FivePatternIntegrationTest {

    @Test
    @DisplayName("Test 01 - Five-pattern original 4-category checkout, full delivery lifecycle, notifications, PDF, and dashboard")
    void testFivePatternCheckoutFullDeliveryLifecyclePdfAndDashboard() throws Exception {
        K2639217_DatabaseConnection dbConn = K2639217_IsolatedTestDatabase.createVerifiedConnectionManager();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Clock orderClock = Clock.fixed(Instant.parse("2026-12-01T04:30:00Z"), K2639217_OrderService.BUSINESS_ZONE);
        Clock deliveryClock = Clock.fixed(Instant.parse("2026-12-02T05:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);

        long adminId = 0L;
        long custUserId = 0L;
        long custId = 0L;
        long otherUserId = 0L;
        long otherCustId = 0L;
        long orderId = 0L;
        List<Long> productIds = new ArrayList<>();
        Path tempPdfDir = Files.createTempDirectory("fm_m084_pdf_");

        try {
            try (Connection setupConn = dbConn.getConnection()) {
                adminId = insertAdmin(setupConn, "adm_5p_" + tag);
            }

            K2639217_SessionManager session = new K2639217_SessionManager();
            K2639217_AuthService authSvc = new K2639217_AuthService(
                    new K2639217_UserRepository(), new K2639217_CustomerRepository(), session, dbConn);

            // 1. Register and authenticate primary synthetic customer + secondary customer for cross-access check
            String email = "fivep_" + tag + "@freshmart.lk";
            K2639217_Customer cust = authSvc.registerCustomer(
                    "995551234V", "FivePattern User Alpha", "0771234567",
                    "100 Galle Road, Colombo", email, "Pass@1234", "Pass@1234");
            assertNotNull(cust);
            custId = cust.getCustomerId();
            custUserId = cust.getUserId();

            K2639217_Customer otherCust = authSvc.registerCustomer(
                    "995559876V", "Other User Beta", "0777654321",
                    "200 Kandy Road, Kandy", "other_" + tag + "@freshmart.lk", "Pass@1234", "Pass@1234");
            assertNotNull(otherCust);
            otherCustId = otherCust.getCustomerId();
            otherUserId = otherCust.getUserId();

            // 2. Admin creates 4 products (1 per category matching original 14273.26 fixture)
            session.loginAsAdministrator(adminId);
            K2639217_ProductService prodSvc = new K2639217_ProductService(
                    new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), session, dbConn);
            K2639217_Product pVeg = createProduct(prodSvc, "5P Veg " + tag, K2639217_Category.VEGETABLES, "2250.00", 20);
            K2639217_Product pFrt = createProduct(prodSvc, "5P Frt " + tag, K2639217_Category.FRUITS, "3000.00", 20);
            K2639217_Product pDry = createProduct(prodSvc, "5P Dry " + tag, K2639217_Category.DAIRY, "3300.00", 20);
            K2639217_Product pHhe = createProduct(prodSvc, "5P Hhe " + tag, K2639217_Category.HOUSEHOLD_ESSENTIALS, "4250.00", 20);
            productIds.addAll(List.of(pVeg.getProductId(), pFrt.getProductId(), pDry.getProductId(), pHhe.getProductId()));

            K2639217_DashboardService dashSvc = new K2639217_DashboardService(
                    new K2639217_DashboardRepository(), new K2639217_CategoryRepository(), session, orderClock, dbConn::getConnection);
            K2639217_AdminDashboardData adminBefore = dashSvc.getAdminDashboardData();

            // 3. Customer logs in, browses, adds to cart, and verifies Strategy + Decorator billing
            authSvc.loginCustomer(email, "Pass@1234");
            assertFalse(prodSvc.listProducts("VEG", "In Stock", "5P Veg " + tag, true).isEmpty());

            K2639217_BillingService billingSvc = new K2639217_BillingService(
                    new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection);
            K2639217_CartService cartSvc = new K2639217_CartService(
                    new K2639217_CartRepository(), new K2639217_ProductRepository(), session, dbConn::getConnection, billingSvc);
            cartSvc.addItem(pVeg.getProductCode(), 1);
            cartSvc.addItem(pFrt.getProductCode(), 1);
            cartSvc.addItem(pDry.getProductCode(), 1);
            cartSvc.addItem(pHhe.getProductCode(), 1);

            K2639217_BillingResult cartBilling = cartSvc.calculateBillingPreview(cartSvc.getCart());
            assertOriginalReferenceBilling(cartBilling);

            // 4. Checkout review + Builder + Order + Invoice + Observer placement
            K2639217_OrderService orderSvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, session, orderClock, dbConn::getConnection);
            K2639217_DeliveryTimeSlot slot = orderSvc.getActiveDeliveryTimeSlots().get(0);
            LocalDate deliveryDate = LocalDate.now(orderClock).plusDays(1);
            K2639217_OrderService.OrderReviewSnapshot review = orderSvc.prepareOrderReview(
                    "100 Galle Road, Colombo", "0771234567", deliveryDate, slot.getId(), "Call on arrival");
            assertEquals(new BigDecimal("14273.26"), review.getExpectedFinalPayable());

            K2639217_OrderService.OrderPlacementResult placed = orderSvc.placeOrder(review);
            K2639217_Order placedOrder = placed.getOrder();
            orderId = placedOrder.getOrderId();
            assertEquals(K2639217_OrderStatus.CONFIRMED, placedOrder.getStatus());
            assertEquals(K2639217_PaymentStatus.UNPAID, placedOrder.getPaymentStatus());
            assertEquals(new BigDecimal("14273.26"), placedOrder.getFinalPayable());
            assertEquals(4, placedOrder.getCategorySummaries().size());
            assertPersistedCategorySummaries(placedOrder.getCategorySummaries());
            assertEquals(0, cartSvc.getCart().getDistinctProductCount());

            // 5. Mutate product price afterwards and confirm historical order/invoice snapshot is immutable
            session.loginAsAdministrator(adminId);
            try (Connection updConn = dbConn.getConnection();
                 PreparedStatement ps = updConn.prepareStatement("UPDATE products SET unit_price = 9999.00 WHERE id = ?")) {
                ps.setLong(1, pVeg.getProductId());
                assertEquals(1, ps.executeUpdate());
            }

            K2639217_InvoiceService invSvc = new K2639217_InvoiceService(
                    new K2639217_InvoiceRepository(new K2639217_OrderRepository()), session, dbConn::getConnection);
            K2639217_Invoice initialInv = invSvc.getInvoiceByOrderId(orderId);
            assertEquals(new BigDecimal("14273.26"), initialInv.getFinalAmount());
            assertEquals(new BigDecimal("14273.26"), initialInv.getOutstandingAmount());

            // 6. Full delivery lifecycle (CONFIRMED -> PROCESSING -> PACKED -> OUT_FOR_DELIVERY -> DELIVERED)
            K2639217_OrderService daySvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, session, deliveryClock, dbConn::getConnection);

            daySvc.progressOrderStatus(orderId, K2639217_OrderStatus.PROCESSING, "Preparing", null);
            daySvc.progressOrderStatus(orderId, K2639217_OrderStatus.PACKED, "Packed", null);
            daySvc.progressOrderStatus(orderId, K2639217_OrderStatus.OUT_FOR_DELIVERY, "Dispatched", null);

            // Cancellation rejected after dispatch
            authSvc.loginCustomer(email, "Pass@1234");
            final long targetOrderId = orderId;
            assertThrows(IllegalStateException.class,
                    () -> daySvc.cancelOrder(targetOrderId, K2639217_CancellationReason.CHANGED_MIND, "Late"));

            // Insufficient and excessive COD rejected; exact COD succeeds
            session.loginAsAdministrator(adminId);
            assertThrows(IllegalArgumentException.class,
                    () -> daySvc.progressOrderStatus(targetOrderId, K2639217_OrderStatus.DELIVERED, "Short", new BigDecimal("14273.25")));
            assertThrows(IllegalArgumentException.class,
                    () -> daySvc.progressOrderStatus(targetOrderId, K2639217_OrderStatus.DELIVERED, "Over", new BigDecimal("14273.27")));
            K2639217_Order delivered = daySvc.progressOrderStatus(
                    targetOrderId, K2639217_OrderStatus.DELIVERED, "Delivered COD", new BigDecimal("14273.26"));
            assertEquals(K2639217_OrderStatus.DELIVERED, delivered.getStatus());
            assertEquals(K2639217_PaymentStatus.PAID, delivered.getPaymentStatus());
            assertNotNull(delivered.getPayment());
            assertEquals(5, delivered.getStatusHistories().size());

            // Duplicate delivery completion rejected
            assertThrows(IllegalStateException.class,
                    () -> daySvc.progressOrderStatus(targetOrderId, K2639217_OrderStatus.DELIVERED, "Dup", new BigDecimal("14273.26")));

            // Invoice unchanged, outstanding 0.00, PDF valid
            K2639217_Invoice finalInv = invSvc.getInvoiceByOrderId(orderId);
            assertEquals(new BigDecimal("14273.26"), finalInv.getFinalAmount());
            assertEquals(0, BigDecimal.ZERO.compareTo(finalInv.getOutstandingAmount()));
            Path pdfOut = tempPdfDir.resolve(finalInv.getInvoiceNumber() + ".pdf");
            invSvc.exportInvoiceToPdf(finalInv, pdfOut.toFile());
            assertTrue(Files.exists(pdfOut));
            try (PDDocument doc = Loader.loadPDF(pdfOut.toFile())) {
                assertTrue(doc.getNumberOfPages() >= 1);
            }

            // 7. Observer notifications + ownership + persistence across re-login
            K2639217_NotificationService notifSvc = new K2639217_NotificationService(
                    new K2639217_NotificationRepository(), session, dbConn::getConnection);
            assertThrows(SecurityException.class, notifSvc::getCustomerNotifications);

            authSvc.loginCustomer(email, "Pass@1234");
            List<K2639217_Notification> notifs = notifSvc.getCustomerNotifications();
            assertEquals(5, notifs.size());
            assertEquals(5, notifSvc.getUnreadCount());

            // Cross-customer access rejected
            authSvc.loginCustomer("other_" + tag + "@freshmart.lk", "Pass@1234");
            long firstNotifId = notifs.get(0).getId();
            assertThrows(IllegalArgumentException.class, () -> notifSvc.markNotificationRead(firstNotifId));
            assertThrows(SecurityException.class, () -> invSvc.getInvoiceByOrderId(targetOrderId));

            // Original customer marks 1 read, logs out & back in, then marks all read
            authSvc.loginCustomer(email, "Pass@1234");
            notifSvc.markNotificationRead(firstNotifId);
            assertEquals(4, notifSvc.getUnreadCount());
            session.logout();
            authSvc.loginCustomer(email, "Pass@1234");
            assertEquals(4, notifSvc.getUnreadCount());
            notifSvc.markAllRead();
            assertEquals(0, notifSvc.getUnreadCount());

            // 8. Dashboard deltas
            K2639217_CustomerDashboardData custDash = dashSvc.getCustomerDashboardData();
            assertEquals(1, custDash.getTotalOrders());
            assertEquals(0, new BigDecimal("14273.26").compareTo(custDash.getCompletedSpending()));

            session.loginAsAdministrator(adminId);
            K2639217_AdminDashboardData adminAfter = dashSvc.getAdminDashboardData();
            assertEquals(adminBefore.getTotalOrders() + 1, adminAfter.getTotalOrders());
            assertEquals(adminBefore.getDeliveredOrders() + 1, adminAfter.getDeliveredOrders());
            assertEquals(0, adminBefore.getTotalCollectedRevenue().add(new BigDecimal("14273.26")).compareTo(adminAfter.getTotalCollectedRevenue()));
        } finally {
            deleteTempDir(tempPdfDir);
            cleanupOrderFixtures(dbConn, orderId, productIds, List.of(custId, otherCustId), List.of(custUserId, otherUserId, adminId));
        }
    }

    @Test
    @DisplayName("Test 02 - PACKED cancellation integration scenario: stock restoration, zero payments, invoice preserved, and cleanup")
    void testPackedCancellationIntegrationScenario() throws Exception {
        K2639217_DatabaseConnection dbConn = K2639217_IsolatedTestDatabase.createVerifiedConnectionManager();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Clock orderClock = Clock.fixed(Instant.parse("2026-12-01T04:30:00Z"), K2639217_OrderService.BUSINESS_ZONE);
        Clock cancelClock = Clock.fixed(Instant.parse("2026-12-02T05:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);

        long adminId = 0L, custUserId = 0L, custId = 0L, prodId = 0L, orderId = 0L;
        try {
            try (Connection setupConn = dbConn.getConnection()) {
                adminId = insertAdmin(setupConn, "adm_pc_" + tag);
            }
            K2639217_SessionManager session = new K2639217_SessionManager();
            K2639217_AuthService authSvc = new K2639217_AuthService(
                    new K2639217_UserRepository(), new K2639217_CustomerRepository(), session, dbConn);
            K2639217_Customer cust = authSvc.registerCustomer(
                    "994441234V", "Cancel User Gamma", "0771234567",
                    "55 Lake Road, Colombo", "cancel_" + tag + "@freshmart.lk", "Pass@1234", "Pass@1234");
            assertNotNull(cust);
            custId = cust.getCustomerId();
            custUserId = cust.getUserId();

            session.loginAsAdministrator(adminId);
            K2639217_ProductService prodSvc = new K2639217_ProductService(
                    new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), session, dbConn);
            K2639217_Product prod = createProduct(prodSvc, "Cancel Veg " + tag, K2639217_Category.VEGETABLES, "500.00", 20);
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

            authSvc.loginCustomer("cancel_" + tag + "@freshmart.lk", "Pass@1234");
            cartSvc.addItem(prod.getProductCode(), 5);
            K2639217_DeliveryTimeSlot slot = orderSvc.getActiveDeliveryTimeSlots().get(0);
            K2639217_OrderService.OrderReviewSnapshot review = orderSvc.prepareOrderReview(
                    "55 Lake Road, Colombo", "0771234567", LocalDate.now(orderClock).plusDays(1), slot.getId(), null);
            orderId = orderSvc.placeOrder(review).getOrder().getOrderId();

            K2639217_OrderService daySvc = new K2639217_OrderService(
                    new K2639217_OrderRepository(), new K2639217_InvoiceRepository(new K2639217_OrderRepository()),
                    new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, session, cancelClock, dbConn::getConnection);

            session.loginAsAdministrator(adminId);
            daySvc.progressOrderStatus(orderId, K2639217_OrderStatus.PROCESSING, "Prep", null);
            daySvc.progressOrderStatus(orderId, K2639217_OrderStatus.PACKED, "Packed", null);

            authSvc.loginCustomer("cancel_" + tag + "@freshmart.lk", "Pass@1234");
            K2639217_Order cancelled = daySvc.cancelOrder(orderId, K2639217_CancellationReason.CHANGED_MIND, "No longer needed");
            assertEquals(K2639217_OrderStatus.CANCELLED, cancelled.getStatus());
            assertEquals(K2639217_PaymentStatus.CANCELLED, cancelled.getPaymentStatus());
            assertNotNull(cancelled.getCancellation());
            assertNull(cancelled.getPayment());
            assertEquals(20, prodSvc.findByCode(prod.getProductCode()).getStockQuantity());
            assertEquals(0, cartSvc.getCart().getDistinctProductCount(), "Cancellation must not restore cart");

            // Duplicate cancellation and dispatch after cancellation rejected
            final long targetOrderId = orderId;
            assertThrows(IllegalStateException.class,
                    () -> daySvc.cancelOrder(targetOrderId, K2639217_CancellationReason.CHANGED_MIND, "Dup"));
            session.loginAsAdministrator(adminId);
            assertThrows(IllegalStateException.class,
                    () -> daySvc.progressOrderStatus(targetOrderId, K2639217_OrderStatus.OUT_FOR_DELIVERY, "Late", null));

            K2639217_InvoiceService invSvc = new K2639217_InvoiceService(
                    new K2639217_InvoiceRepository(new K2639217_OrderRepository()), session, dbConn::getConnection);
            K2639217_Invoice inv = invSvc.getInvoiceByOrderId(orderId);
            assertEquals(new BigDecimal("2925.00"), inv.getFinalAmount());
            assertEquals(0, BigDecimal.ZERO.compareTo(inv.getOutstandingAmount()));

            authSvc.loginCustomer("cancel_" + tag + "@freshmart.lk", "Pass@1234");
            List<K2639217_Notification> notifs = new K2639217_NotificationService(
                    new K2639217_NotificationRepository(), session, dbConn::getConnection).getCustomerNotifications();
            assertEquals(4, notifs.size());
            assertTrue(notifs.stream().anyMatch(n -> "PACKED_TO_CANCELLED".equals(n.getTransitionKey())));

            try (Connection checkConn = dbConn.getConnection()) {
                List<K2639217_StockMovement> movs = new K2639217_StockMovementRepository()
                        .findMovements(checkConn, prodId, null, null).stream()
                        .filter(m -> Long.valueOf(targetOrderId).equals(m.getRelatedOrderId()))
                        .toList();
                assertEquals(2, movs.size());
            }
        } finally {
            cleanupOrderFixtures(dbConn, orderId, prodId > 0 ? List.of(prodId) : List.of(),
                    custId > 0 ? List.of(custId) : List.of(), List.of(custUserId, adminId));
        }
    }

    private void assertOriginalReferenceBilling(K2639217_BillingResult r) {
        assertTrue(r.isCheckoutEligible());
        assertTrue(r.isDiscountEligible());
        Map<String, K2639217_CategoryBillingSummary> byPrefix = r.getCategorySummaries().stream()
                .collect(Collectors.toMap(K2639217_CategoryBillingSummary::getCategoryCodePrefix, Function.identity()));
        assertEquals(new BigDecimal("2544.38"), byPrefix.get("VEG").getCategoryPayableAmount());
        assertEquals(new BigDecimal("3342.50"), byPrefix.get("FRT").getCategoryPayableAmount());
        assertEquals(new BigDecimal("3678.88"), byPrefix.get("DRY").getCategoryPayableAmount());
        assertEquals(new BigDecimal("4707.50"), byPrefix.get("HHE").getCategoryPayableAmount());
        assertEquals(new BigDecimal("12800.00"), r.getTotalProductSubtotal());
        assertEquals(new BigDecimal("951.50"), r.getTotalDiscount());
        assertEquals(new BigDecimal("11848.50"), r.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("1550.00"), r.getTotalDeliveryFee());
        assertEquals(new BigDecimal("874.76"), r.getTotalTax());
        assertEquals(new BigDecimal("14273.26"), r.getFinalPayableAmount());
    }

    private void assertPersistedCategorySummaries(List<K2639217_OrderCategorySummary> summaries) {
        Map<String, K2639217_OrderCategorySummary> byName = summaries.stream()
                .collect(Collectors.toMap(K2639217_OrderCategorySummary::getCategoryName, Function.identity()));
        assertEquals(new BigDecimal("2544.38"), byName.get("Vegetables").getPayableAmount());
        assertEquals(new BigDecimal("3342.50"), byName.get("Fruits").getPayableAmount());
        assertEquals(new BigDecimal("3678.88"), byName.get("Dairy").getPayableAmount());
        assertEquals(new BigDecimal("4707.50"), byName.get("Household Essentials").getPayableAmount());
    }

    private long insertAdmin(Connection conn, String username) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO users (username, email, password_hash, role) VALUES (?, NULL, 'hash', 'ADMIN')",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, username);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                return rs.getLong(1);
            }
        }
    }

    private K2639217_Product createProduct(K2639217_ProductService svc, String name,
                                           K2639217_Category cat, String price, int qty) throws SQLException {
        K2639217_Product p = new K2639217_Product();
        p.setProductName(name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(qty);
        p.setLowStockThreshold(5);
        p.setUnitOfMeasure("KG");
        return svc.addProduct(p);
    }

    private void deleteTempDir(Path dir) {
        if (dir == null) {
            return;
        }
        try (var walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception ignored) {
                }
            });
        } catch (Exception ignored) {
        }
    }

    private void cleanupOrderFixtures(K2639217_DatabaseConnection dbConn, long orderId, List<Long> productIds,
                                      List<Long> customerIds, List<Long> userIds) throws SQLException {
        try (Connection cleanConn = dbConn.getConnection()) {
            if (orderId > 0) {
                execDel(cleanConn, "DELETE FROM payments WHERE order_id = ?", orderId);
                execDel(cleanConn, "DELETE FROM order_cancellations WHERE order_id = ?", orderId);
                execDel(cleanConn, "DELETE FROM customer_notifications WHERE order_id = ?", orderId);
                execDel(cleanConn, "DELETE FROM order_status_history WHERE order_id = ?", orderId);
                execDel(cleanConn, "DELETE FROM invoices WHERE order_id = ?", orderId);
                execDel(cleanConn, "DELETE FROM order_category_summaries WHERE order_id = ?", orderId);
                execDel(cleanConn, "DELETE FROM order_items WHERE order_id = ?", orderId);
                execDel(cleanConn, "DELETE FROM orders WHERE id = ?", orderId);
            }
            for (Long cid : customerIds) {
                if (cid != null && cid > 0) {
                    execDel(cleanConn, "DELETE FROM cart_items WHERE cart_id IN (SELECT id FROM carts WHERE customer_id = ?)", cid);
                    execDel(cleanConn, "DELETE FROM carts WHERE customer_id = ?", cid);
                    execDel(cleanConn, "DELETE FROM customers WHERE id = ?", cid);
                }
            }
            for (Long pid : productIds) {
                if (pid != null && pid > 0) {
                    execDel(cleanConn, "DELETE FROM stock_movements WHERE product_id = ?", pid);
                    execDel(cleanConn, "DELETE FROM products WHERE id = ?", pid);
                }
            }
            for (Long uid : userIds) {
                if (uid != null && uid > 0) {
                    execDel(cleanConn, "DELETE FROM users WHERE id = ?", uid);
                }
            }
        }
        try (Connection verifyConn = dbConn.getConnection()) {
            if (orderId > 0) {
                assertEquals(0, countId(verifyConn, "SELECT COUNT(*) FROM orders WHERE id = ?", orderId));
                assertEquals(0, countId(verifyConn, "SELECT COUNT(*) FROM invoices WHERE order_id = ?", orderId));
                assertEquals(0, countId(verifyConn, "SELECT COUNT(*) FROM customer_notifications WHERE order_id = ?", orderId));
            }
            for (Long pid : productIds) {
                if (pid != null && pid > 0) {
                    assertEquals(0, countId(verifyConn, "SELECT COUNT(*) FROM products WHERE id = ?", pid));
                }
            }
            for (Long uid : userIds) {
                if (uid != null && uid > 0) {
                    assertEquals(0, countId(verifyConn, "SELECT COUNT(*) FROM users WHERE id = ?", uid));
                }
            }
        }
    }

    private void execDel(Connection conn, String sql, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }

    private int countId(Connection conn, String sql, long id) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                return rs.getInt(1);
            }
        }
    }
}
