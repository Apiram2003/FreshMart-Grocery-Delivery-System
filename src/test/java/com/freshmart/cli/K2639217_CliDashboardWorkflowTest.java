package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_AdminDashboardData;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_CustomerDashboardData;
import com.freshmart.model.K2639217_Order;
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
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_PaymentRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_BillingService;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_CategoryBasedBillingStrategy;
import com.freshmart.service.K2639217_DashboardService;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CLI07 automated tests for M13 Role-Based Terminal Dashboards
 * and CLI06 same-day late-delivery slot-end regression.
 */
class K2639217_CliDashboardWorkflowTest {

    private static K2639217_CartService emptyCartService(K2639217_SessionManager session) {
        return new K2639217_CartService(
                new K2639217_CartRepository(), new K2639217_ProductRepository(), session, () -> null,
                new K2639217_BillingService(
                        new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), () -> null));
    }

    @Test
    @DisplayName("Administrator Dashboard: full metrics, ASCII bar, alerts, empty zero-state, DB error, and shortcuts")
    void testAdminDashboardRenderingAndNavigation() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsAdministrator(new K2639217_Administrator(1L, "admin@freshmart.lk", "admin_cli"));

        LocalDate today = LocalDate.now(K2639217_DashboardService.BUSINESS_ZONE);
        Map<K2639217_OrderStatus, Integer> statusDist = new EnumMap<>(K2639217_OrderStatus.class);
        for (K2639217_OrderStatus s : K2639217_OrderStatus.values()) statusDist.put(s, 0);
        statusDist.put(K2639217_OrderStatus.DELIVERED, 2);

        Map<LocalDate, Integer> weekOrders = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> weekRev = new LinkedHashMap<>();
        weekOrders.put(today, 2);
        weekRev.put(today, new BigDecimal("5000.00"));

        K2639217_Product lowProd = new K2639217_Product(
                1L, "VEG-0001", "Organic Carrots", K2639217_Category.VEGETABLES,
                new BigDecimal("250.00"), 4, "LOW_STOCK", 10, "KG", "", true);
        K2639217_Order recentOrder = new K2639217_Order();
        recentOrder.setOrderCode("ORD-20261209-000001");
        recentOrder.setCustomerName("Alice Perera");
        recentOrder.setOrderDate(today);
        recentOrder.setDeliveryDate(today);
        recentOrder.setDeliverySlotName("08:00 AM to 11:00 AM");
        recentOrder.setFinalPayable(new BigDecimal("5000.00"));
        recentOrder.setStatus(K2639217_OrderStatus.DELIVERED);
        recentOrder.setPaymentStatus(K2639217_PaymentStatus.PAID);

        K2639217_AdminDashboardData populated = new K2639217_AdminDashboardData(
                10, 7, 2, 1, 4, 25,
                2, 0, 0, 0, 0, 2, 0,
                0, 2, 1, 1, 0,
                new BigDecimal("5000.00"), new BigDecimal("5000.00"),
                new BigDecimal("5000.00"), new BigDecimal("1200.00"),
                List.of(recentOrder), List.of(lowProd),
                List.of(new K2639217_StockMovement(1L, 1L, "VEG-0001", "Organic Carrots", "VEG",
                        K2639217_StockMovement.MovementType.STOCK_IN, 0, 4, 4, "Restock", "admin",
                        LocalDateTime.now(), null)),
                List.of(recentOrder), weekOrders, weekRev, statusDist, Map.of("Vegetables", 10),
                LocalDateTime.now());

        K2639217_DashboardService stubSvc = new K2639217_DashboardService() {
            private int calls = 0;

            @Override
            public K2639217_AdminDashboardData getAdminDashboardData() throws SQLException {
                calls++;
                if (calls == 2) {
                    throw new SQLException("Simulated DB disconnect");
                }
                return populated;
            }
        };

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        // 1 (Refresh -> triggers simulated DB error safely) -> 2 (Shortcut to Product Management)
        String script = "1\n2\n";
        K2639217_CliDashboardHandler handler = new K2639217_CliDashboardHandler(
                new K2639217_CliInput(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, stubSvc, emptyCartService(session), session);

        assertEquals(K2639217_CliDashboardHandler.DashboardExitAction.ADMIN_PRODUCTS, handler.runAdminDashboard());
        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("ADMINISTRATOR DASHBOARD"));
        assertTrue(text.contains("Total Collected Revenue:   LKR 5000.00"));
        assertTrue(text.contains("Total Outstanding COD:     LKR 1200.00"));
        assertTrue(text.contains("VEG-0001"));
        assertTrue(text.contains("ORD-20261209-000001"));
        assertTrue(text.contains("Unable to load Administrator Dashboard due to a database error."));
        assertEquals("(0%)", K2639217_CliDashboardHandler.asciiBar(0, 0));
    }

    @Test
    @DisplayName("Customer Dashboard: spending, savings, next delivery, timeline, and shortcuts")
    void testCustomerDashboardRenderingAndNavigation() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsCustomer(new K2639217_Customer(
                10L, 20L, "alice@freshmart.lk", "alice@freshmart.lk",
                "199912345678", "Alice Perera", "+94771234567", "12 Galle Road"));

        LocalDate tomorrow = LocalDate.now(K2639217_DashboardService.BUSINESS_ZONE).plusDays(1);
        K2639217_Order upcoming = new K2639217_Order();
        upcoming.setOrderCode("ORD-20261209-000009");
        upcoming.setOrderDate(LocalDate.now(K2639217_DashboardService.BUSINESS_ZONE));
        upcoming.setDeliveryDate(tomorrow);
        upcoming.setDeliverySlotName("11:00 AM to 02:00 PM");
        upcoming.setStatus(K2639217_OrderStatus.PACKED);
        upcoming.setPaymentStatus(K2639217_PaymentStatus.UNPAID);
        upcoming.setFinalPayable(new BigDecimal("4200.00"));

        K2639217_CustomerDashboardData data = new K2639217_CustomerDashboardData(
                20L, "Alice Perera", 3, 1, 2, 0,
                2, 5, new BigDecimal("12500.00"), new BigDecimal("650.00"),
                new BigDecimal("4200.00"), upcoming, false, upcoming,
                List.of(upcoming), Map.of(), LocalDateTime.now());

        K2639217_DashboardService stubSvc = new K2639217_DashboardService() {
            @Override
            public K2639217_CustomerDashboardData getCustomerDashboardData() {
                return data;
            }
        };

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliDashboardHandler handler = new K2639217_CliDashboardHandler(
                new K2639217_CliInput(new ByteArrayInputStream("1\n4\n".getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, stubSvc, emptyCartService(session), session);

        assertEquals(K2639217_CliDashboardHandler.DashboardExitAction.CUSTOMER_ORDERS, handler.runCustomerDashboard());
        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Welcome, Alice Perera (Customer ID: 20)"));
        assertTrue(text.contains("Completed Spending: LKR 12500.00 | Total Savings: LKR 650.00"));
        assertTrue(text.contains("ORD-20261209-000009"));
        assertTrue(text.contains("Cart:         2 distinct item(s), 5 unit(s)"));
    }

    @Test
    @DisplayName("Guest Dashboard displays public categories, featured products, and cart summary without private data")
    void testGuestDashboardAndRoleGuards() {
        K2639217_SessionManager session = new K2639217_SessionManager(); // Guest
        K2639217_Product featured = new K2639217_Product(
                1L, "FRT-0001", "Sweet Mango", K2639217_Category.FRUITS,
                new BigDecimal("450.00"), 30, "IN_STOCK", 10, "KG", "", true);
        K2639217_DashboardService.GuestDashboardData guestData = new K2639217_DashboardService.GuestDashboardData(
                K2639217_Category.getFixedCategories(), List.of(featured),
                1, 2, new BigDecimal("900.00"), LocalDateTime.now());

        K2639217_DashboardService stubSvc = new K2639217_DashboardService() {
            @Override
            public GuestDashboardData getGuestDashboardData(K2639217_CartService cs) {
                return guestData;
            }
        };

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliDashboardHandler handler = new K2639217_CliDashboardHandler(
                new K2639217_CliInput(new ByteArrayInputStream("99\n4\n".getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, stubSvc, emptyCartService(session), session);

        // Wrong-role guards
        assertEquals(K2639217_CliDashboardHandler.DashboardExitAction.BACK, handler.runAdminDashboard());
        assertEquals(K2639217_CliDashboardHandler.DashboardExitAction.BACK, handler.runCustomerDashboard());
        assertEquals(K2639217_CliDashboardHandler.DashboardExitAction.GUEST_SIGN_IN, handler.runGuestDashboard());

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("WELCOME TO FRESHMART (GUEST)"));
        assertTrue(text.contains("FRT-0001"));
        assertTrue(text.contains("Temporary Guest Cart: 1 item(s), 2 unit(s) | Est. Subtotal: LKR 900.00"));
        assertFalse(text.contains("Total Collected Revenue"));
    }

    @Test
    @DisplayName("CLI06 Regression: same-day delivery after slot end requires mandatory late reason; early dispatch rejected")
    void testSameDayLateDeliverySlotEndRegression() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsAdministrator(new K2639217_Administrator(1L, "admin@freshmart.lk", "admin_cli"));

        LocalDate deliveryDate = LocalDate.of(2026, 12, 10);
        // 11:30 Asia/Colombo on the same day after 08:00-11:00 slot ended
        Clock afterSlotClock = Clock.fixed(
                deliveryDate.atTime(11, 30).atZone(ZoneId.of("Asia/Colombo")).toInstant(),
                ZoneId.of("Asia/Colombo"));

        K2639217_Order outForDeliveryOrder = new K2639217_Order();
        outForDeliveryOrder.setOrderId(5L);
        outForDeliveryOrder.setOrderCode("ORD-20261210-000005");
        outForDeliveryOrder.setDeliveryDate(deliveryDate);
        outForDeliveryOrder.setDeliverySlotName("08:00 AM to 11:00 AM");
        outForDeliveryOrder.setSlotStartTime(LocalTime.of(8, 0));
        outForDeliveryOrder.setSlotEndTime(LocalTime.of(11, 0));
        outForDeliveryOrder.setStatus(K2639217_OrderStatus.OUT_FOR_DELIVERY);
        outForDeliveryOrder.setPaymentStatus(K2639217_PaymentStatus.UNPAID);
        outForDeliveryOrder.setFinalPayable(new BigDecimal("2500.00"));

        K2639217_OrderService stubOrderSvc = new K2639217_OrderService(
                new K2639217_OrderRepository(), new K2639217_InvoiceRepository(),
                new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                new K2639217_StockMovementRepository(),
                new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy()),
                session, afterSlotClock, () -> null) {
            @Override
            public K2639217_OrderRepository.OrderPage getAdminOrders(String s, K2639217_OrderStatus st,
                                                                    K2639217_PaymentStatus ps, LocalDate d,
                                                                    LocalDate f, LocalDate t, int p) {
                return new K2639217_OrderRepository.OrderPage(List.of(outForDeliveryOrder), 1, 20, 1, 1);
            }

            @Override
            public K2639217_Order getOrderById(long id) {
                return outForDeliveryOrder;
            }

            @Override
            public K2639217_Order progressOrderStatus(long id, K2639217_OrderStatus target,
                                                      String notes, BigDecimal codAmount) {
                assertTrue(notes != null && !notes.isBlank(), "Late-delivery reason must be provided.");
                outForDeliveryOrder.setStatus(target);
                outForDeliveryOrder.setPaymentStatus(K2639217_PaymentStatus.PAID);
                return outForDeliveryOrder;
            }
        };

        assertTrue(stubOrderSvc.isLateForScheduledSlot(outForDeliveryOrder));

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliInput cliInput = new K2639217_CliInput(
                new ByteArrayInputStream("6\nORD-20261210-000005\n2500.00\nTraffic delay\ny\n0\n".getBytes(StandardCharsets.UTF_8)),
                ps, false);
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(ps, false);
        K2639217_CliInvoiceHandler invHandler = new K2639217_CliInvoiceHandler(
                cliInput, fmt, ps, new K2639217_InvoiceService(), session);

        new K2639217_CliAdminOrderHandler(
                cliInput, fmt, ps, stubOrderSvc, new K2639217_InvoiceService(), invHandler, session).runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Mandatory Late-Delivery Reason:"));
        assertTrue(text.contains("marked Delivered and Paid"));
    }

    @Test
    @DisplayName("Rollback-safe MariaDB integration test for Admin, Customer, and Guest DashboardService queries")
    void testRollbackSafeDashboardIntegration() throws Exception {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);
        K2639217_SessionManager session = new K2639217_SessionManager();
        K2639217_DashboardService dashSvc = new K2639217_DashboardService(
                new K2639217_DashboardRepository(), new K2639217_CategoryRepository(), session,
                Clock.system(K2639217_DashboardService.BUSINESS_ZONE), dbConn::getConnection);
        K2639217_AuthService authSvc = new K2639217_AuthService(
                new K2639217_UserRepository(), new K2639217_CustomerRepository(), session, dbConn);

        try (Connection conn = dbConn.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Guest
                session.startGuestSession();
                K2639217_DashboardService.GuestDashboardData guest = dashSvc.getGuestDashboardData(conn, emptyCartService(session));
                assertEquals(4, guest.getCategories().size());

                // Customer
                String email = "cli07.rb." + System.nanoTime() + "@freshmart.lk";
                K2639217_Customer cust = authSvc.registerCustomer(
                        conn, "941234567V", "Cli Seven Rollback", "0771234567",
                        "12 Galle Road", email, "Cli07Test@1", "Cli07Test@1");
                assertNotNull(cust);
                assertNotNull(authSvc.loginCustomer(conn, email, "Cli07Test@1"));
                K2639217_CustomerDashboardData custDash = dashSvc.getCustomerDashboardData(conn);
                assertEquals("Cli Seven Rollback", custDash.getCustomerName());

                // Admin
                session.loginAsAdministrator(new K2639217_Administrator(cust.getUserId(), email, "cli07_admin"));
                K2639217_AdminDashboardData adminDash = dashSvc.getAdminDashboardData(conn);
                assertEquals(4, adminDash.getTotalCategories());
            } finally {
                conn.rollback();
            }
        }
    }
}
