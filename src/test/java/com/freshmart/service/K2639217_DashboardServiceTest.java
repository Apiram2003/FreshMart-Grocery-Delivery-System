package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_AdminDashboardData;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_CustomerDashboardData;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_Product;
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

@DisplayName("AG08 Role-Based Dashboards & Cross-Module Integration Tests")
class K2639217_DashboardServiceTest {

    private static final Instant ORDER_INSTANT = Instant.parse("2026-12-09T06:30:00Z");
    private static final Instant DELIVERY_DAY_INSTANT = Instant.parse("2026-12-10T04:30:00Z");
    private static final Instant OVERDUE_INSTANT = Instant.parse("2026-12-11T04:30:00Z");

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_DashboardRepository dashboardRepo;
    private K2639217_CategoryRepository categoryRepo;
    private K2639217_ProductService productService;
    private K2639217_InventoryService inventoryService;
    private K2639217_CartService cartService;
    private K2639217_OrderRepository orderRepo;
    private K2639217_InvoiceRepository invoiceRepo;
    private K2639217_PaymentRepository paymentRepo;
    private K2639217_CartRepository cartRepo;
    private K2639217_ProductRepository productRepo;
    private K2639217_DeliveryTimeSlotRepository slotRepo;
    private K2639217_CustomerRepository customerRepo;
    private K2639217_StockMovementRepository movementRepo;
    private K2639217_BillingService billingService;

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

        adminId = insertUser("ADMIN", "adm_d_" + tag, null);
        customer1 = insertCustomer("c1_d_" + tag + "@freshmart.lk", "995234561V");
        customer2 = insertCustomer("c2_d_" + tag + "@freshmart.lk", "995234562V");

        dashboardRepo = new K2639217_DashboardRepository();
        categoryRepo = new K2639217_CategoryRepository();
        orderRepo = new K2639217_OrderRepository();
        invoiceRepo = new K2639217_InvoiceRepository(orderRepo);
        paymentRepo = new K2639217_PaymentRepository();
        cartRepo = new K2639217_CartRepository();
        productRepo = new K2639217_ProductRepository();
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
    }

    @AfterEach
    void tearDown() throws SQLException {
        if (sessionManager != null) {
            sessionManager.logout();
        }
        if (cartService != null) {
            cartService.clearGuestCart();
        }
        if (connection != null) {
            try {
                connection.rollback();
            } finally {
                connection.close();
            }
        }
    }

    private K2639217_DashboardService dashboardServiceAt(Instant instant) {
        return new K2639217_DashboardService(
                dashboardRepo, categoryRepo, sessionManager,
                Clock.fixed(instant, K2639217_DashboardService.BUSINESS_ZONE), () -> connection);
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
            ps.setString(3, "Dash Customer " + tag);
            ps.setString(4, "0771234567");
            ps.setString(5, "10 Lake Road, Colombo");
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                return new K2639217_Customer(userId, rs.getLong(1), email, null, nic,
                        "Dash Customer " + tag, "0771234567", "10 Lake Road, Colombo");
            }
        }
    }

    private K2639217_Product createProduct(String name, K2639217_Category cat,
                                           String price, int stock) throws SQLException {
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_d_" + tag));
        K2639217_Product p = new K2639217_Product();
        p.setProductName("DS" + tag + " " + name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(stock);
        p.setLowStockThreshold(5);
        p.setUnitOfMeasure("KG");
        return productService.addProduct(connection, p);
    }

    @Test
    @DisplayName("RBAC enforcement across Admin, Customer, and Guest dashboards")
    void testDashboardRbac() {
        K2639217_DashboardService ds = dashboardServiceAt(ORDER_INSTANT);

        sessionManager.startGuestSession();
        assertThrows(SecurityException.class, () -> ds.getAdminDashboardData(connection));
        assertThrows(SecurityException.class, () -> ds.getCustomerDashboardData(connection));

        sessionManager.loginAsCustomer(customer1);
        assertThrows(SecurityException.class, () -> ds.getAdminDashboardData(connection));
        assertThrows(SecurityException.class, () -> ds.getGuestDashboardData(connection, cartService));

        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_d_" + tag));
        assertThrows(SecurityException.class, () -> ds.getCustomerDashboardData(connection));
        assertThrows(SecurityException.class, () -> ds.getGuestDashboardData(connection, cartService));
    }

    @Test
    @DisplayName("Admin dashboard reflects product overrides, order lifecycle, cancellation, COD revenue & overdue")
    void testAdminDashboardCrossModuleIntegration() throws SQLException {
        K2639217_DashboardService dsDay0 = dashboardServiceAt(ORDER_INSTANT);
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_d_" + tag));
        K2639217_AdminDashboardData baseline = dsDay0.getAdminDashboardData(connection);

        K2639217_Product p1 = createProduct("Carrots", K2639217_Category.VEGETABLES, "2000.00", 20);
        K2639217_Product pDeleted = createProduct("Deleted", K2639217_Category.VEGETABLES, "500.00", 10);
        productService.softDeleteProduct(connection, pDeleted.getProductCode());
        inventoryService.setManualStockStatusOverride(connection, p1.getProductCode(), "Low Stock");
        K2639217_AdminDashboardData afterProd = dsDay0.getAdminDashboardData(connection);

        // Only 1 active product added (pDeleted excluded); p1 counts as Low Stock due to override
        assertEquals(baseline.getTotalActiveProducts() + 1, afterProd.getTotalActiveProducts());
        assertEquals(baseline.getLowStockProducts() + 1, afterProd.getLowStockProducts());
        assertEquals(7, afterProd.getWeeklyOrderCounts().size());

        // Reset override so p1 can be ordered
        inventoryService.resetStockStatus(connection, p1.getProductCode());

        // Customer1 places an order (payable 2400.00) -> unpaid, active
        K2639217_OrderService osDay0 = orderServiceAt(ORDER_INSTANT);
        List<K2639217_DeliveryTimeSlot> slots = osDay0.getActiveDeliveryTimeSlots(connection);
        LocalDate tomorrow = LocalDate.now(Clock.fixed(ORDER_INSTANT, K2639217_OrderService.BUSINESS_ZONE)).plusDays(1);
        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, p1.getProductCode(), 1);
        K2639217_Order o1 = osDay0.placeOrder(connection, osDay0.prepareOrderReview(
                connection, "10 Lake Road, Colombo", "0771234567", tomorrow, slots.get(0).getId(), null)).getOrder();

        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_d_" + tag));
        K2639217_AdminDashboardData afterOrder = dsDay0.getAdminDashboardData(connection);
        assertEquals(baseline.getTotalOrders() + 1, afterOrder.getTotalOrders());
        assertEquals(baseline.getConfirmedOrders() + 1, afterOrder.getConfirmedOrders());
        assertEquals(baseline.getTotalOutstandingCod().add(new BigDecimal("2400.00")), afterOrder.getTotalOutstandingCod());
        assertEquals(baseline.getTotalCollectedRevenue(), afterOrder.getTotalCollectedRevenue());

        // On overdue instant (day+2), o1 is counted as overdue
        K2639217_AdminDashboardData overdueCheck = dashboardServiceAt(OVERDUE_INSTANT).getAdminDashboardData(connection);
        assertTrue(overdueCheck.getOverdueDeliveries() >= baseline.getOverdueDeliveries() + 1);

        // Progress o1 -> DELIVERED & PAID on delivery day
        K2639217_OrderService osDeliv = orderServiceAt(DELIVERY_DAY_INSTANT);
        osDeliv.progressOrderStatus(connection, o1.getOrderId(), K2639217_OrderStatus.PROCESSING, null, null);
        osDeliv.progressOrderStatus(connection, o1.getOrderId(), K2639217_OrderStatus.PACKED, null, null);
        osDeliv.progressOrderStatus(connection, o1.getOrderId(), K2639217_OrderStatus.OUT_FOR_DELIVERY, null, null);
        osDeliv.progressOrderStatus(connection, o1.getOrderId(), K2639217_OrderStatus.DELIVERED, "Paid", o1.getFinalPayable());

        K2639217_AdminDashboardData afterPay = dashboardServiceAt(DELIVERY_DAY_INSTANT).getAdminDashboardData(connection);
        assertEquals(baseline.getTotalCollectedRevenue().add(new BigDecimal("2400.00")), afterPay.getTotalCollectedRevenue());
        assertEquals(baseline.getTotalOutstandingCod(), afterPay.getTotalOutstandingCod());

        // Customer2 places an order and cancels it -> neither collected revenue nor outstanding COD increases
        sessionManager.loginAsCustomer(customer2);
        cartService.addItem(connection, p1.getProductCode(), 1);
        K2639217_Order o2 = osDay0.placeOrder(connection, osDay0.prepareOrderReview(
                connection, "10 Lake Road, Colombo", "0771234567", tomorrow, slots.get(0).getId(), null)).getOrder();
        osDay0.cancelOrder(connection, o2.getOrderId(), K2639217_CancellationReason.CHANGED_MIND, null);

        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_d_" + tag));
        K2639217_AdminDashboardData afterCancel = dashboardServiceAt(DELIVERY_DAY_INSTANT).getAdminDashboardData(connection);
        assertEquals(baseline.getCancelledOrders() + 1, afterCancel.getCancelledOrders());
        assertEquals(afterPay.getTotalCollectedRevenue(), afterCancel.getTotalCollectedRevenue());
        assertEquals(afterPay.getTotalOutstandingCod(), afterCancel.getTotalOutstandingCod());
    }

    @Test
    @DisplayName("Customer dashboard isolation, savings, spending, cart count, and Guest dashboard")
    void testCustomerAndGuestDashboards() throws SQLException {
        K2639217_Product veg = createProduct("BulkVeg", K2639217_Category.VEGETABLES, "12000.00", 20);
        K2639217_OrderService osDay0 = orderServiceAt(ORDER_INSTANT);
        List<K2639217_DeliveryTimeSlot> slots = osDay0.getActiveDeliveryTimeSlots(connection);
        LocalDate tomorrow = LocalDate.now(Clock.fixed(ORDER_INSTANT, K2639217_OrderService.BUSINESS_ZONE)).plusDays(1);

        // Customer1 places eligible discounted order (12000 -> 600 discount -> 11400 + 300 + 570 = 12270.00)
        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, veg.getProductCode(), 1);
        K2639217_Order o1 = osDay0.placeOrder(connection, osDay0.prepareOrderReview(
                connection, "10 Lake Road, Colombo", "0771234567", tomorrow, slots.get(0).getId(), null)).getOrder();

        // Customer1 adds another item to cart for cart KPI check
        cartService.addItem(connection, veg.getProductCode(), 2);

        K2639217_CustomerDashboardData c1BeforePay = dashboardServiceAt(ORDER_INSTANT).getCustomerDashboardData(connection);
        assertEquals(1, c1BeforePay.getTotalOrders());
        assertEquals(1, c1BeforePay.getActiveOrders());
        assertEquals(new BigDecimal("12270.00"), c1BeforePay.getOutstandingCodAmount());
        assertEquals(new BigDecimal("0.00"), c1BeforePay.getCompletedSpending());
        assertEquals(1, c1BeforePay.getCartDistinctItems());
        assertEquals(2, c1BeforePay.getCartTotalUnits());
        assertNotNull(c1BeforePay.getUpcomingDelivery());
        assertFalse(c1BeforePay.isUpcomingOverdue());

        // Customer2 sees 0 orders (strict isolation)
        sessionManager.loginAsCustomer(customer2);
        K2639217_CustomerDashboardData c2Data = dashboardServiceAt(ORDER_INSTANT).getCustomerDashboardData(connection);
        assertEquals(0, c2Data.getTotalOrders());
        assertNull(c2Data.getUpcomingDelivery());

        // Deliver & pay Customer1's order -> spending and savings update
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_d_" + tag));
        K2639217_OrderService osDeliv = orderServiceAt(DELIVERY_DAY_INSTANT);
        osDeliv.progressOrderStatus(connection, o1.getOrderId(), K2639217_OrderStatus.PROCESSING, null, null);
        osDeliv.progressOrderStatus(connection, o1.getOrderId(), K2639217_OrderStatus.PACKED, null, null);
        osDeliv.progressOrderStatus(connection, o1.getOrderId(), K2639217_OrderStatus.OUT_FOR_DELIVERY, null, null);
        osDeliv.progressOrderStatus(connection, o1.getOrderId(), K2639217_OrderStatus.DELIVERED, "Paid", o1.getFinalPayable());

        sessionManager.loginAsCustomer(customer1);
        K2639217_CustomerDashboardData c1AfterPay = dashboardServiceAt(DELIVERY_DAY_INSTANT).getCustomerDashboardData(connection);
        assertEquals(new BigDecimal("12270.00"), c1AfterPay.getCompletedSpending());
        assertEquals(new BigDecimal("600.00"), c1AfterPay.getTotalSavings());
        assertEquals(new BigDecimal("0.00"), c1AfterPay.getOutstandingCodAmount());

        // Guest dashboard shows categories, In Stock sample, and guest cart subtotal only
        sessionManager.startGuestSession();
        cartService.addItem(connection, veg.getProductCode(), 1);
        K2639217_DashboardService.GuestDashboardData gd = dashboardServiceAt(ORDER_INSTANT)
                .getGuestDashboardData(connection, cartService);
        assertEquals(4, gd.getCategories().size());
        assertFalse(gd.getFeaturedInStockProducts().isEmpty());
        assertEquals(1, gd.getGuestCartDistinctItems());
        assertEquals(new BigDecimal("12000.00"), gd.getGuestCartEstimatedSubtotal());
    }
}
