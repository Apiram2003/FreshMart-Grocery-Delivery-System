package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_OrderStatusHistory;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_PaymentRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_BillingService;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_CategoryBasedBillingStrategy;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CLI06 automated tests for M11 Customer Order History & Cancellation
 * and M12 Administrator Order Management, Status Progression & COD Payments.
 */
class K2639217_CliOrderManagementWorkflowTest {

    private static class InMemoryOrderService extends K2639217_OrderService {
        final Map<Long, K2639217_Order> orders = new LinkedHashMap<>();
        final K2639217_SessionManager session;

        InMemoryOrderService(K2639217_SessionManager session) {
            this.session = session;
            K2639217_Order o1 = buildOrder(1L, "ORD-20261209-000001", 20L, "Alice Perera",
                    K2639217_OrderStatus.CONFIRMED, K2639217_PaymentStatus.UNPAID,
                    LocalDate.now(BUSINESS_ZONE).plusDays(1), new BigDecimal("2925.00"));
            K2639217_Order o2 = buildOrder(2L, "ORD-20261209-000002", 20L, "Alice Perera",
                    K2639217_OrderStatus.OUT_FOR_DELIVERY, K2639217_PaymentStatus.UNPAID,
                    LocalDate.now(BUSINESS_ZONE), new BigDecimal("3500.00"));
            o2.setSlotEndTime(LocalTime.of(23, 59));
            orders.put(1L, o1);
            orders.put(2L, o2);
        }

        private K2639217_Order buildOrder(long id, String code, long custId, String custName,
                                          K2639217_OrderStatus status, K2639217_PaymentStatus payStatus,
                                          LocalDate delivDate, BigDecimal payable) {
            K2639217_Order o = new K2639217_Order();
            o.setOrderId(id);
            o.setOrderCode(code);
            o.setCustomerId(custId);
            o.setCustomerName(custName);
            o.setCustomerNic("199912345678");
            o.setCustomerEmail("alice@freshmart.lk");
            o.setCustomerContact("+94771234567");
            o.setDeliveryAddress("12 Galle Road, Colombo");
            o.setOrderDate(LocalDate.now(BUSINESS_ZONE));
            o.setDeliveryDate(delivDate);
            o.setDeliverySlotName("08:00 AM to 11:00 AM");
            o.setSlotStartTime(LocalTime.of(8, 0));
            o.setSlotEndTime(LocalTime.of(11, 0));
            o.setStatus(status);
            o.setPaymentStatus(payStatus);
            o.setTotalProductValue(payable);
            o.setTotalDiscount(BigDecimal.ZERO);
            o.setTotalDeliveryFee(BigDecimal.ZERO);
            o.setTotalTax(BigDecimal.ZERO);
            o.setFinalPayable(payable);

            K2639217_OrderItem item = new K2639217_OrderItem();
            item.setProductCode("VEG-0001");
            item.setProductName("Carrots");
            item.setCategoryName("Vegetables");
            item.setUnitPrice(payable);
            item.setQuantity(1);
            item.setSubtotal(payable);
            o.setItems(List.of(item));

            K2639217_OrderStatusHistory h = new K2639217_OrderStatusHistory();
            h.setToStatus(status);
            h.setChangedBy("system");
            h.setCreatedAt(LocalDateTime.now());
            h.setNotes("Order created");
            o.setStatusHistories(List.of(h));
            return o;
        }

        @Override
        public K2639217_OrderRepository.OrderPage getCustomerOrders(String searchTerm, K2639217_OrderStatus status,
                                                                   LocalDate fromDate, LocalDate toDate, int page) {
            session.requireCustomer();
            List<K2639217_Order> list = filterOrders(session.getCustomerId(), searchTerm, status, null);
            return new K2639217_OrderRepository.OrderPage(list, 1, 20, list.size(), 1);
        }

        @Override
        public K2639217_OrderRepository.OrderPage getAdminOrders(String searchTerm, K2639217_OrderStatus status,
                                                                K2639217_PaymentStatus payStatus, LocalDate delivDate,
                                                                LocalDate fromDate, LocalDate toDate, int page) {
            session.requireAdministrator();
            List<K2639217_Order> list = filterOrders(null, searchTerm, status, payStatus);
            return new K2639217_OrderRepository.OrderPage(list, 1, 20, list.size(), 1);
        }

        private List<K2639217_Order> filterOrders(Long custId, String term,
                                                  K2639217_OrderStatus status, K2639217_PaymentStatus payStatus) {
            List<K2639217_Order> out = new ArrayList<>();
            for (K2639217_Order o : orders.values()) {
                if (custId != null && o.getCustomerId() != custId) continue;
                if (term != null && !o.getOrderCode().equalsIgnoreCase(term)
                        && !o.getCustomerName().toLowerCase().contains(term.toLowerCase())) continue;
                if (status != null && o.getStatus() != status) continue;
                if (payStatus != null && o.getPaymentStatus() != payStatus) continue;
                out.add(o);
            }
            return out;
        }

        @Override
        public K2639217_Order getOrderById(long orderId) {
            K2639217_Order o = orders.get(orderId);
            if (o != null && !session.isAdministrator()) {
                session.requireCustomerOwnership(o.getCustomerId());
            }
            return o;
        }

        @Override
        public K2639217_Order cancelOrder(long orderId, K2639217_CancellationReason reason, String notes) {
            K2639217_Order o = getOrderById(orderId);
            if (!isOrderCancellable(o.getStatus())) {
                throw new IllegalStateException("Order cannot be cancelled in current status.");
            }
            if (reason == K2639217_CancellationReason.OTHER && (notes == null || notes.isBlank())) {
                throw new IllegalArgumentException("Notes are required for Other reason.");
            }
            o.setStatus(K2639217_OrderStatus.CANCELLED);
            o.setPaymentStatus(K2639217_PaymentStatus.CANCELLED);
            return o;
        }

        @Override
        public K2639217_Order progressOrderStatus(long orderId, K2639217_OrderStatus targetStatus,
                                                  String notes, BigDecimal receivedCodAmount) {
            session.requireAdministrator();
            K2639217_Order o = orders.get(orderId);
            if (!getPermittedNextStatuses(o.getStatus()).contains(targetStatus)) {
                throw new IllegalStateException("Invalid status transition.");
            }
            if (targetStatus == K2639217_OrderStatus.DELIVERED) {
                if (receivedCodAmount == null || receivedCodAmount.compareTo(o.getFinalPayable()) != 0) {
                    throw new IllegalArgumentException("COD payment must exactly equal final payable ("
                            + o.getFinalPayable() + ").");
                }
                o.setPaymentStatus(K2639217_PaymentStatus.PAID);
            }
            o.setStatus(targetStatus);
            return o;
        }
    }

    @Test
    @DisplayName("Customer Order History: view, search, filter, details, status history, cancellation & withdrawal")
    void testCustomerOrderHistoryAndCancellation() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsCustomer(new K2639217_Customer(
                10L, 20L, "alice@freshmart.lk", "alice@freshmart.lk",
                "199912345678", "Alice Perera", "+94771234567", "12 Galle Road"));
        InMemoryOrderService orderSvc = new InMemoryOrderService(session);
        K2639217_InvoiceService invSvc = new K2639217_InvoiceService();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);

        // 1 (View All) -> 2 (Search ORD-20261209-000001) -> 4 (View Details ORD-20261209-000001)
        // -> 5 (Cancel ORD-20261209-000002 -> Out for Delivery rejected!)
        // -> 5 (Cancel ORD-20261209-000001 -> Reason 1 -> withdraw 'n')
        // -> 5 (Cancel ORD-20261209-000001 -> Reason 1 -> confirm 'y') -> 0 (Back)
        String script = String.join("\n",
                "1",
                "2", "ORD-20261209-000001",
                "4", "ORD-20261209-000001",
                "5", "ORD-20261209-000002",
                "5", "ORD-20261209-000001", "1", "Need change", "n",
                "5", "ORD-20261209-000001", "1", "Need change", "y",
                "0") + "\n";

        K2639217_CliInput cliInput = new K2639217_CliInput(
                new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false);
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(ps, false);
        K2639217_CliInvoiceHandler invHandler = new K2639217_CliInvoiceHandler(cliInput, fmt, ps, invSvc, session);

        new K2639217_CliCustomerOrderHandler(cliInput, fmt, ps, orderSvc, invSvc, invHandler, session).runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("MY ORDER HISTORY"));
        assertTrue(text.contains("ORDER DETAILS - ORD-20261209-000001"));
        assertTrue(text.contains("ORDER STATUS HISTORY - ORD-20261209-000001"));
        assertTrue(text.contains("cannot be cancelled in status: Out for Delivery"));
        assertTrue(text.contains("Cancellation withdrawn."));
        assertTrue(text.contains("Order ORD-20261209-000001 cancelled (Cancelled)."));
    }

    @Test
    @DisplayName("Administrator Order Management: listing, status transitions, partial COD rejection, exact COD confirmation")
    void testAdminOrderStatusAndCodPaymentCliWorkflows() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsAdministrator(new K2639217_Administrator(1L, "admin@freshmart.lk", "admin_cli"));
        InMemoryOrderService orderSvc = new InMemoryOrderService(session);
        K2639217_InvoiceService invSvc = new K2639217_InvoiceService();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);

        // 1 (View All) -> 5 (Update ORD-20261209-000001 to Processing: option 1, notes "", confirm y)
        // -> 6 (Confirm COD on ORD-20261209-000002: partial 1000.00 -> error!)
        // -> 6 (Confirm COD on ORD-20261209-000002: exact 3500.00 -> Delivered & Paid!)
        // -> 5 (Update ORD-20261209-000002 -> terminal status info!)
        // -> 8 (View Status History ORD-20261209-000002) -> 0 (Back)
        String script = String.join("\n",
                "1",
                "5", "ORD-20261209-000001", "1", "", "y",
                "6", "ORD-20261209-000002", "1000.00", "", "y",
                "6", "ORD-20261209-000002", "3500.00", "", "y",
                "5", "ORD-20261209-000002",
                "8", "ORD-20261209-000002",
                "0") + "\n";

        K2639217_CliInput cliInput = new K2639217_CliInput(
                new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false);
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(ps, false);
        K2639217_CliInvoiceHandler invHandler = new K2639217_CliInvoiceHandler(cliInput, fmt, ps, invSvc, session);

        new K2639217_CliAdminOrderHandler(cliInput, fmt, ps, orderSvc, invSvc, invHandler, session).runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("SYSTEM ORDERS"));
        assertTrue(text.contains("Order ORD-20261209-000001 updated to Processing."));
        assertTrue(text.contains("COD payment must exactly equal final payable"));
        assertTrue(text.contains("Order ORD-20261209-000002 marked Delivered and Paid (LKR 3500.00)."));
        assertTrue(text.contains("Order is in terminal status (Delivered)"));
        assertTrue(text.contains("ORDER STATUS HISTORY - ORD-20261209-000002"));
    }

    @Test
    @DisplayName("RBAC rejects Guest/wrong-role access and handles EOF safely")
    void testOrderHandlersRbacAndEof() {
        K2639217_SessionManager session = new K2639217_SessionManager(); // Guest
        InMemoryOrderService orderSvc = new InMemoryOrderService(session);
        K2639217_InvoiceService invSvc = new K2639217_InvoiceService();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliInput eofInput = new K2639217_CliInput(new ByteArrayInputStream(new byte[0]), ps, false);
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(ps, false);
        K2639217_CliInvoiceHandler invHandler = new K2639217_CliInvoiceHandler(eofInput, fmt, ps, invSvc, session);

        new K2639217_CliCustomerOrderHandler(eofInput, fmt, ps, orderSvc, invSvc, invHandler, session).runMenu();
        new K2639217_CliAdminOrderHandler(eofInput, fmt, ps, orderSvc, invSvc, invHandler, session).runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Authenticated customer access is required"));
        assertTrue(text.contains("Administrator authorization is required."));
    }

    @Test
    @DisplayName("Rollback-safe MariaDB integration: cancellation stock restoration, status progression, and atomic COD payment")
    void testRollbackSafeOrderLifecycleAndCodIntegration() throws Exception {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);
        K2639217_SessionManager session = new K2639217_SessionManager();

        K2639217_ProductRepository prodRepo = new K2639217_ProductRepository();
        K2639217_CategoryRepository catRepo = new K2639217_CategoryRepository();
        K2639217_CartRepository cartRepo = new K2639217_CartRepository();
        K2639217_OrderRepository orderRepo = new K2639217_OrderRepository();
        K2639217_InvoiceRepository invRepo = new K2639217_InvoiceRepository(orderRepo);
        K2639217_PaymentRepository payRepo = new K2639217_PaymentRepository();
        K2639217_DeliveryTimeSlotRepository slotRepo = new K2639217_DeliveryTimeSlotRepository();
        K2639217_CustomerRepository custRepo = new K2639217_CustomerRepository();
        K2639217_StockMovementRepository movRepo = new K2639217_StockMovementRepository();

        K2639217_BillingService billingSvc = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), catRepo, dbConn::getConnection);
        K2639217_AuthService authSvc = new K2639217_AuthService(
                new K2639217_UserRepository(), custRepo, session, dbConn);
        K2639217_ProductService prodSvc = new K2639217_ProductService(prodRepo, movRepo, session, dbConn);

        try (Connection conn = dbConn.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Synthetic admin + customer + product inside rollback transaction
                String email = "cli06.rb." + System.nanoTime() + "@freshmart.lk";
                K2639217_Customer cust = authSvc.registerCustomer(
                        conn, "951234567V", "Cli Six Rollback", "0771234567",
                        "12 Galle Road", email, "Cli06Test@1", "Cli06Test@1");
                assertNotNull(cust);

                long adminId;
                try (java.sql.PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, 'ADMIN')",
                        java.sql.Statement.RETURN_GENERATED_KEYS)) {
                    String uname = "cli06_admin_" + System.nanoTime();
                    ps.setString(1, uname);
                    ps.setString(2, uname + "@freshmart.lk");
                    ps.setString(3, "$2a$12$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234");
                    ps.executeUpdate();
                    try (java.sql.ResultSet rs = ps.getGeneratedKeys()) {
                        assertTrue(rs.next());
                        adminId = rs.getLong(1);
                    }
                }
                K2639217_Administrator admin = new K2639217_Administrator(adminId, "admin@cli06.lk", "cli06_admin");
                session.loginAsAdministrator(admin);

                K2639217_Product prod = prodSvc.addProduct(conn, new K2639217_Product(
                        0L, null, "CLI06 Pumpkin " + System.nanoTime(), K2639217_Category.VEGETABLES,
                        new BigDecimal("2500.00"), 20, "IN_STOCK", 5, "KG", "Test pumpkin", true));

                assertNotNull(authSvc.loginCustomer(conn, email, "Cli06Test@1"));
                K2639217_CartService cartSvc = new K2639217_CartService(
                        cartRepo, prodRepo, session, () -> conn, billingSvc);
                cartSvc.addItem(conn, prod.getProductCode(), 2);

                LocalDate today = LocalDate.now(K2639217_OrderService.BUSINESS_ZONE);
                LocalDate tomorrow = today.plusDays(1);
                K2639217_OrderService orderSvc = new K2639217_OrderService(
                        orderRepo, invRepo, payRepo, cartRepo, prodRepo, catRepo,
                        slotRepo, custRepo, movRepo, billingSvc, session,
                        Clock.system(K2639217_OrderService.BUSINESS_ZONE), () -> conn);

                List<K2639217_DeliveryTimeSlot> slots = orderSvc.getActiveDeliveryTimeSlots(conn);
                K2639217_OrderService.OrderReviewSnapshot rev1 = orderSvc.prepareOrderReview(
                        conn, cust.getDefaultDeliveryAddress(), cust.getContactNumber(),
                        tomorrow, slots.get(0).getId(), "First order");
                K2639217_OrderService.OrderPlacementResult p1 = orderSvc.placeOrder(conn, rev1);
                assertEquals(18, prodRepo.findByCode(conn, prod.getProductCode()).getStockQuantity());

                // Customer cancels order -> stock restored to 20, duplicate cancellation rejected
                K2639217_Order cancelled = orderSvc.cancelOrder(
                        conn, p1.getOrder().getOrderId(), K2639217_CancellationReason.CHANGED_MIND, "Changed mind");
                assertEquals(K2639217_OrderStatus.CANCELLED, cancelled.getStatus());
                assertEquals(20, prodRepo.findByCode(conn, prod.getProductCode()).getStockQuantity());
                assertThrows(IllegalStateException.class, () -> orderSvc.cancelOrder(
                        conn, p1.getOrder().getOrderId(), K2639217_CancellationReason.CHANGED_MIND, "Dup"));

                K2639217_InvoiceService invSvc = new K2639217_InvoiceService(invRepo, session, () -> conn);
                K2639217_Invoice cancelledInv = invSvc.getInvoiceByOrderId(conn, p1.getOrder().getOrderId());
                assertEquals(0, cancelledInv.getOutstandingAmount().compareTo(BigDecimal.ZERO));

                // Second order: Admin progresses Confirmed -> Processing -> Packed -> Out for Delivery -> Delivered + Paid
                cartSvc.addItem(conn, prod.getProductCode(), 1);
                K2639217_OrderService.OrderReviewSnapshot rev2 = orderSvc.prepareOrderReview(
                        conn, cust.getDefaultDeliveryAddress(), cust.getContactNumber(),
                        tomorrow, slots.get(0).getId(), "Second order");
                K2639217_OrderService.OrderPlacementResult p2 = orderSvc.placeOrder(conn, rev2);

                session.loginAsAdministrator(admin);
                orderSvc.progressOrderStatus(conn, p2.getOrder().getOrderId(), K2639217_OrderStatus.PROCESSING, "Prep", null);
                orderSvc.progressOrderStatus(conn, p2.getOrder().getOrderId(), K2639217_OrderStatus.PACKED, "Packed", null);

                // Advance clock to tomorrow (delivery date) for dispatch & delivery
                Instant tomorrowNoon = tomorrow.atTime(12, 0).atZone(K2639217_OrderService.BUSINESS_ZONE).toInstant();
                K2639217_OrderService deliveryDaySvc = new K2639217_OrderService(
                        orderRepo, invRepo, payRepo, cartRepo, prodRepo, catRepo,
                        slotRepo, custRepo, movRepo, billingSvc, session,
                        Clock.fixed(tomorrowNoon, ZoneId.of("Asia/Colombo")), () -> conn);

                deliveryDaySvc.progressOrderStatus(
                        conn, p2.getOrder().getOrderId(), K2639217_OrderStatus.OUT_FOR_DELIVERY, "Dispatched", null);

                // Partial payment rejected
                assertThrows(IllegalArgumentException.class, () -> deliveryDaySvc.progressOrderStatus(
                        conn, p2.getOrder().getOrderId(), K2639217_OrderStatus.DELIVERED, "Partial", new BigDecimal("100.00")));

                // Exact COD payment succeeds atomically
                K2639217_Order delivered = deliveryDaySvc.progressOrderStatus(
                        conn, p2.getOrder().getOrderId(), K2639217_OrderStatus.DELIVERED,
                        "Paid COD", p2.getOrder().getFinalPayable());
                assertEquals(K2639217_OrderStatus.DELIVERED, delivered.getStatus());
                assertEquals(K2639217_PaymentStatus.PAID, delivered.getPaymentStatus());
                assertEquals(0, delivered.getOutstandingAmount().compareTo(BigDecimal.ZERO));
            } finally {
                conn.rollback();
            }
        }
    }
}
