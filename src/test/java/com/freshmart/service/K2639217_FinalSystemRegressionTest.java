package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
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
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AG10 Final System Regression, Boundary & Coverage Tests")
class K2639217_FinalSystemRegressionTest {

    private static final Instant ORDER_INSTANT = Instant.parse("2026-12-09T06:30:00Z");

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_ProductRepository productRepo;
    private K2639217_StockMovementRepository movementRepo;
    private K2639217_CategoryRepository categoryRepo;
    private K2639217_CartRepository cartRepo;
    private K2639217_OrderRepository orderRepo;
    private K2639217_InvoiceRepository invoiceRepo;
    private K2639217_PaymentRepository paymentRepo;
    private K2639217_DeliveryTimeSlotRepository slotRepo;
    private K2639217_CustomerRepository customerRepo;

    private K2639217_ProductService productService;
    private K2639217_CategoryService categoryService;
    private K2639217_InventoryService inventoryService;
    private K2639217_BillingService billingService;
    private K2639217_CartService cartService;
    private K2639217_OrderService orderService;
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

        adminId = insertUser("ADMIN", "adm_r_" + tag, null);
        customer1 = insertCustomer("c1_r_" + tag + "@freshmart.lk", "996234561V");
        customer2 = insertCustomer("c2_r_" + tag + "@freshmart.lk", "996234562V");

        productRepo = new K2639217_ProductRepository();
        movementRepo = new K2639217_StockMovementRepository();
        categoryRepo = new K2639217_CategoryRepository();
        cartRepo = new K2639217_CartRepository();
        orderRepo = new K2639217_OrderRepository();
        invoiceRepo = new K2639217_InvoiceRepository(orderRepo);
        paymentRepo = new K2639217_PaymentRepository();
        slotRepo = new K2639217_DeliveryTimeSlotRepository();
        customerRepo = new K2639217_CustomerRepository();

        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager,
                new K2639217_DatabaseConnection(config));
        categoryService = new K2639217_CategoryService(categoryRepo, sessionManager);
        inventoryService = new K2639217_InventoryService(productRepo, movementRepo, sessionManager,
                new K2639217_DatabaseConnection(config));
        billingService = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), categoryRepo, () -> connection);
        cartService = new K2639217_CartService(cartRepo, productRepo, sessionManager, () -> connection, billingService);
        orderService = new K2639217_OrderService(
                orderRepo, invoiceRepo, paymentRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService, sessionManager,
                Clock.fixed(ORDER_INSTANT, K2639217_OrderService.BUSINESS_ZONE), () -> connection);
        invoiceService = new K2639217_InvoiceService(invoiceRepo, sessionManager, () -> connection);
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
            ps.setString(3, "Reg Customer " + tag);
            ps.setString(4, "0771234567");
            ps.setString(5, "55 Reid Avenue, Colombo 07");
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                return new K2639217_Customer(userId, rs.getLong(1), email, null, nic,
                        "Reg Customer " + tag, "0771234567", "55 Reid Avenue, Colombo 07");
            }
        }
    }

    private K2639217_Product createProduct(String name, K2639217_Category cat,
                                           String price, int stock) throws SQLException {
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_r_" + tag));
        K2639217_Product p = new K2639217_Product();
        p.setProductName("RG" + tag + " " + name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(stock);
        p.setLowStockThreshold(10);
        p.setUnitOfMeasure("KG");
        return productService.addProduct(connection, p);
    }

    @Test
    @DisplayName("Guest cart operations, price acknowledgement, revalidation, and overflow")
    void testGuestCartLifecycleAndEdgeCases() throws SQLException {
        K2639217_Product p = createProduct("Beans", K2639217_Category.VEGETABLES, "2500.00", 20);

        sessionManager.startGuestSession();
        cartService.addItem(connection, p.getProductCode(), 2);
        assertEquals(2, cartService.getGuestCartUnitCount());

        K2639217_CartService.CartWithBilling preview = cartService.getCartWithBillingPreview(connection);
        assertTrue(preview.getBillingResult().isCheckoutEligible());
        assertEquals(new BigDecimal("5000.00"), preview.getBillingResult().getTotalProductSubtotal());

        // Update guest quantity
        K2639217_Cart updated = cartService.updateItemQuantity(connection, p.getProductCode(), 3);
        assertEquals(3, updated.getTotalUnits());

        // Overflow rejection
        assertThrows(IllegalArgumentException.class, () ->
                cartService.addItem(connection, p.getProductCode(), Integer.MAX_VALUE));

        // Update invalid quantity
        assertThrows(IllegalArgumentException.class, () ->
                cartService.updateItemQuantity(connection, p.getProductCode(), 0));
        assertThrows(IllegalArgumentException.class, () ->
                cartService.updateItemQuantity(connection, p.getProductCode(), 99));

        // Simulate price change in DB -> guest detects and acknowledges
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE products SET unit_price = 2600.00 WHERE id = ?")) {
            ps.setLong(1, p.getProductId());
            ps.executeUpdate();
        }
        K2639217_Cart reval = cartService.getCart(connection);
        assertTrue(reval.hasUnacknowledgedPriceChanges());
        K2639217_Cart acked = cartService.acknowledgePriceChanges(connection);
        assertFalse(acked.hasUnacknowledgedPriceChanges());

        // Remove & clear
        cartService.removeItem(connection, p.getProductCode());
        assertEquals(0, cartService.getGuestCartUnitCount());
        cartService.addItem(connection, p.getProductCode(), 1);
        cartService.clearCart(connection);
        assertEquals(0, cartService.getGuestCartUnitCount());
    }

    @Test
    @DisplayName("CategoryService full rule updates, validation, and RBAC")
    void testCategoryServiceUpdatesAndValidation() throws SQLException {
        sessionManager.loginAsCustomer(customer1);
        assertThrows(SecurityException.class, () ->
                categoryService.updateDeliveryFee(connection, "VEG", new BigDecimal("350.00")));

        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_r_" + tag));
        assertTrue(categoryService.updateCategoryDescription(connection, "VEG", "Updated vegetables"));
        assertTrue(categoryService.updateMinimumOrder(connection, "VEG", new BigDecimal("2100.00")));
        assertTrue(categoryService.updateDeliveryFee(connection, "VEG", new BigDecimal("320.00")));
        assertTrue(categoryService.updateDiscount(connection, "VEG", new BigDecimal("6.00")));
        assertTrue(categoryService.updateTax(connection, "VEG", new BigDecimal("5.50")));

        K2639217_Category veg = categoryService.getCategoryByPrefix(connection, "VEG");
        assertEquals(new BigDecimal("2100.00"), veg.getMinimumOrderValue());
        assertEquals(new BigDecimal("320.00"), veg.getDeliveryFee());

        assertThrows(IllegalArgumentException.class, () ->
                categoryService.updateMinimumOrder(connection, "VEG", new BigDecimal("0.00")));
        assertThrows(IllegalArgumentException.class, () ->
                categoryService.updateDeliveryFee(connection, "VEG", new BigDecimal("-1.00")));
        assertThrows(IllegalArgumentException.class, () ->
                categoryService.updateDiscount(connection, "VEG", new BigDecimal("105.00")));
        assertThrows(IllegalArgumentException.class, () ->
                categoryService.updateTax(connection, "VEG", new BigDecimal("-0.50")));
    }

    @Test
    @DisplayName("InventoryService boundary quantities (0, 1, threshold, threshold+1) and date-filtered history")
    void testInventoryBoundariesAndHistoryFilters() throws SQLException {
        K2639217_Product p = createProduct("Cabbage", K2639217_Category.VEGETABLES, "200.00", 11);
        assertEquals("In Stock", p.computeEffectiveStockStatus()); // threshold + 1 = 11

        inventoryService.stockOut(connection, p.getProductCode(), 1, "Boundary to threshold");
        assertEquals("Low Stock", productRepo.findByCode(connection, p.getProductCode()).computeEffectiveStockStatus());

        inventoryService.stockOut(connection, p.getProductCode(), 9, "Boundary to 1");
        assertEquals("Low Stock", productRepo.findByCode(connection, p.getProductCode()).computeEffectiveStockStatus());
        assertThrows(IllegalArgumentException.class, () ->
                inventoryService.stockIn(connection, p.getProductCode(), Integer.MAX_VALUE, "Overflow"));

        inventoryService.stockOut(connection, p.getProductCode(), 1, "Boundary to 0");
        assertEquals("Out of Stock", productRepo.findByCode(connection, p.getProductCode()).computeEffectiveStockStatus());

        assertThrows(IllegalArgumentException.class, () ->
                inventoryService.adjustStock(connection, p.getProductCode(), 0, "Unchanged"));

        List<K2639217_StockMovement> hist = inventoryService.getMovementHistory(
                connection, p.getProductId(), "VEG", "STOCK_OUT",
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
        assertEquals(3, hist.size());
    }

    @Test
    @DisplayName("OrderService helpers, delivery validation, and InvoiceService PDF export to file")
    void testOrderHelpersAndInvoiceFileExport(@TempDir Path tempDir) throws SQLException, IOException {
        assertThrows(IllegalArgumentException.class, () ->
                orderService.validateDeliveryDetails("abc", "0771234567", null));
        assertThrows(IllegalArgumentException.class, () ->
                orderService.validateDeliveryDetails("55 Reid Avenue, Colombo", "12345", null));
        assertThrows(IllegalArgumentException.class, () ->
                orderService.validateDeliveryDetails("55 Reid Avenue, Colombo", "0771234567", "x".repeat(501)));

        assertFalse(orderService.getPermittedNextStatuses(K2639217_OrderStatus.CONFIRMED).isEmpty());
        assertEquals(1, orderService.getPermittedProgressionStatuses(K2639217_OrderStatus.CONFIRMED).size());
        assertTrue(orderService.isOrderCancellable(K2639217_OrderStatus.PACKED));
        assertFalse(orderService.isOrderCancellable(K2639217_OrderStatus.OUT_FOR_DELIVERY));

        K2639217_Product p = createProduct("Papaya", K2639217_Category.FRUITS, "2600.00", 20);
        K2639217_DeliveryTimeSlot slot = orderService.getActiveDeliveryTimeSlots(connection).get(0);
        LocalDate tomorrow = LocalDate.now(Clock.fixed(ORDER_INSTANT, K2639217_OrderService.BUSINESS_ZONE)).plusDays(1);

        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, p.getProductCode(), 1);
        K2639217_OrderService.OrderPlacementResult placed = orderService.placeOrder(connection,
                orderService.prepareOrderReview(connection, "55 Reid Avenue, Colombo", "0771234567",
                        tomorrow, slot.getId(), "Ring bell"));
        K2639217_Order order = placed.getOrder();

        // Lookup by invoice number & ownership check
        K2639217_Invoice byNum = invoiceService.getInvoiceByNumber(connection, placed.getInvoice().getInvoiceNumber());
        assertNotNull(byNum);
        assertEquals(order.getOrderCode(), byNum.getOrderCode());

        sessionManager.loginAsCustomer(customer2);
        assertThrows(SecurityException.class, () ->
                orderService.getOrderById(connection, order.getOrderId()));
        assertThrows(SecurityException.class, () ->
                invoiceService.getInvoiceByNumber(connection, placed.getInvoice().getInvoiceNumber()));

        // Export PDF to temporary file and verify readability
        sessionManager.loginAsCustomer(customer1);
        File pdfFile = tempDir.resolve("test-invoice.pdf").toFile();
        invoiceService.exportInvoiceToPdf(byNum, pdfFile);
        assertTrue(pdfFile.exists() && pdfFile.length() > 500);
        try (PDDocument loaded = Loader.loadPDF(pdfFile)) {
            assertEquals(1, loaded.getNumberOfPages());
        }

        // Cancel order -> verify OUT_FOR_DELIVERY rejection branch not triggered when still CONFIRMED,
        // and verify duplicate/terminal rejection after cancellation
        orderService.cancelOrder(connection, order.getOrderId(), K2639217_CancellationReason.WRONG_ADDRESS, null);
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_r_" + tag));
        assertThrows(IllegalStateException.class, () ->
                orderService.progressOrderStatus(connection, order.getOrderId(),
                        K2639217_OrderStatus.PROCESSING, null, null));
    }
}
