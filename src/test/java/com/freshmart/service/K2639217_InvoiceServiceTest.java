package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AG06 Invoice Generation, Authorization, Snapshot & PDFBox Tests")
class K2639217_InvoiceServiceTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-09T06:00:00Z"), K2639217_OrderService.BUSINESS_ZONE);

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_OrderService orderService;
    private K2639217_InvoiceService invoiceService;
    private K2639217_ProductService productService;
    private K2639217_CartService cartService;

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

        adminId = insertUser("ADMIN", "adm_i_" + tag, null);
        customer1 = insertCustomer("cust1_i_" + tag + "@freshmart.lk", "993234561V");
        customer2 = insertCustomer("cust2_i_" + tag + "@freshmart.lk", "993234562V");

        K2639217_OrderRepository orderRepo = new K2639217_OrderRepository();
        K2639217_InvoiceRepository invoiceRepo = new K2639217_InvoiceRepository(orderRepo);
        K2639217_CartRepository cartRepo = new K2639217_CartRepository();
        K2639217_ProductRepository productRepo = new K2639217_ProductRepository();
        K2639217_CategoryRepository categoryRepo = new K2639217_CategoryRepository();
        K2639217_DeliveryTimeSlotRepository slotRepo = new K2639217_DeliveryTimeSlotRepository();
        K2639217_CustomerRepository customerRepo = new K2639217_CustomerRepository();
        K2639217_StockMovementRepository movementRepo = new K2639217_StockMovementRepository();
        K2639217_BillingService billingService = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), categoryRepo, () -> connection);

        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager,
                new K2639217_DatabaseConnection(config));
        cartService = new K2639217_CartService(cartRepo, productRepo, sessionManager, () -> connection, billingService);
        orderService = new K2639217_OrderService(
                orderRepo, invoiceRepo, cartRepo, productRepo, categoryRepo,
                slotRepo, customerRepo, movementRepo, billingService,
                sessionManager, FIXED_CLOCK, () -> connection);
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
            ps.setString(3, "Invoice Customer " + tag);
            ps.setString(4, "0771234567");
            ps.setString(5, "12 Temple Road, Kandy");
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                return new K2639217_Customer(userId, rs.getLong(1), email, null, nic,
                        "Invoice Customer " + tag, "0771234567", "12 Temple Road, Kandy");
            }
        }
    }

    @Test
    @DisplayName("Invoice snapshot immutability and role-based authorization")
    void testSnapshotImmutabilityAndAuthorization() throws SQLException {
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_i_" + tag));
        K2639217_Product veg = new K2639217_Product();
        veg.setProductName("IN" + tag + " Spinach");
        veg.setCategory(K2639217_Category.VEGETABLES);
        veg.setUnitPrice(new BigDecimal("2000.00"));
        veg.setStockQuantity(20);
        veg.setLowStockThreshold(5);
        veg.setUnitOfMeasure("KG");
        veg = productService.addProduct(connection, veg);

        K2639217_DeliveryTimeSlot slot = orderService.getActiveDeliveryTimeSlots(connection).get(0);
        LocalDate tomorrow = LocalDate.now(FIXED_CLOCK).plusDays(1);

        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, veg.getProductCode(), 1);
        K2639217_OrderService.OrderReviewSnapshot review = orderService.prepareOrderReview(
                connection, "12 Temple Road, Kandy", "0771234567", tomorrow, slot.getId(), null);
        K2639217_OrderService.OrderPlacementResult placed = orderService.placeOrder(connection, review);
        long orderId = placed.getOrder().getOrderId();

        // Update product price and category delivery fee after order placement
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE products SET unit_price = 9999.00, name = 'Renamed Spinach' WHERE id = ?")) {
            ps.setLong(1, veg.getProductId());
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE categories SET delivery_fee = 900.00 WHERE prefix = 'VEG'")) {
            ps.executeUpdate();
        }

        // Owning customer sees original historical snapshot
        K2639217_Invoice loaded = invoiceService.getInvoiceByOrderId(connection, orderId);
        assertEquals(new BigDecimal("2400.00"), loaded.getFinalAmount());
        assertEquals("IN" + tag + " Spinach", loaded.getItems().get(0).getProductName());

        // Another customer is rejected
        sessionManager.loginAsCustomer(customer2);
        assertThrows(SecurityException.class, () -> invoiceService.getInvoiceByOrderId(connection, orderId));

        // Guest is rejected
        sessionManager.startGuestSession();
        assertThrows(SecurityException.class, () -> invoiceService.getInvoiceByOrderId(connection, orderId));

        // Administrator is allowed
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_i_" + tag));
        assertNotNull(invoiceService.getInvoiceByOrderId(connection, orderId));
    }

    @Test
    @DisplayName("PDFBox generates valid readable multi-page A4 invoice PDF")
    void testPdfGenerationAndMultiPage() throws IOException {
        sessionManager.loginAsCustomer(customer1);

        K2639217_Invoice invoice = new K2639217_Invoice();
        invoice.setInvoiceNumber("INV-20261209-000001");
        invoice.setOrderCode("ORD-20261209-000001");
        invoice.setCustomerId(customer1.getCustomerId());
        invoice.setCustomerNic(customer1.getNic());
        invoice.setCustomerName(customer1.getFullName());
        invoice.setCustomerEmail(customer1.getEmail());
        invoice.setCustomerContact(customer1.getContactNumber());
        invoice.setDeliveryAddress("123 Long Delivery Road, Colombo 07, Western Province");
        invoice.setDeliveryDate(LocalDate.of(2026, 12, 10));
        invoice.setDeliverySlotName("08:00\u201311:00");
        invoice.setIssueTimestamp(LocalDateTime.of(2026, 12, 9, 12, 0));
        invoice.setPaymentStatus(K2639217_PaymentStatus.UNPAID);
        invoice.setTotalProductValue(new BigDecimal("4500.00"));
        invoice.setTotalDiscount(new BigDecimal("0.00"));
        invoice.setTotalDeliveryFee(new BigDecimal("300.00"));
        invoice.setTotalTax(new BigDecimal("225.00"));
        invoice.setFinalAmount(new BigDecimal("5025.00"));

        List<K2639217_OrderItem> items = new ArrayList<>();
        for (int i = 1; i <= 45; i++) {
            K2639217_OrderItem item = new K2639217_OrderItem();
            item.setProductCode("VEG-" + String.format("%04d", i));
            item.setProductName("Fresh Organic Vegetable Item Number " + i);
            item.setCategoryName("Vegetables");
            item.setUnitPrice(new BigDecimal("100.00"));
            item.setQuantity(1);
            item.setSubtotal(new BigDecimal("100.00"));
            items.add(item);
        }
        invoice.setItems(items);

        byte[] pdfBytes = invoiceService.createInvoicePdfBytes(invoice);
        assertTrue(pdfBytes.length > 500);

        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            assertTrue(doc.getNumberOfPages() >= 2, "Expected multi-page PDF for 45 items");
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("FreshMart Grocery Delivery System"));
            assertTrue(text.contains("Grocery Delivery Invoice (Cash on Delivery)"));
            assertTrue(text.contains("Slot: 08:00 - 11:00"));
            assertTrue(text.contains("INV-20261209-000001"));
            assertTrue(text.contains("ORD-20261209-000001"));
            assertTrue(text.contains("Cash on Delivery"));
            assertTrue(text.contains("Page 1 of " + doc.getNumberOfPages()));
        }
    }

    @Test
    @DisplayName("Delivery slot normalization, monetary formatting, heading, and cancelled PDF invoice")
    void testDeliverySlotNormalizationAndCancelledPdfInvoice() throws IOException {
        assertEquals("08:00 - 11:00", K2639217_DeliveryTimeSlot.formatSlotLabel("08:00\u00D4\u00C7\u00F411:00"));
        assertEquals("11:00 - 14:00", K2639217_DeliveryTimeSlot.formatSlotLabel("11:00\u201314:00"));
        assertEquals("14:00 - 17:00", K2639217_DeliveryTimeSlot.formatSlotLabel("14:00\u201417:00"));
        assertEquals("17:00 - 20:00", K2639217_DeliveryTimeSlot.formatSlotLabel("17:00-20:00"));
        assertEquals("17:00 - 20:00", K2639217_DeliveryTimeSlot.formatSlotLabel("17:00  -  20:00"));

        K2639217_DeliveryTimeSlot slot = new K2639217_DeliveryTimeSlot(
                1L, "08:00\u00D4\u00C7\u00F411:00",
                java.time.LocalTime.of(8, 0), java.time.LocalTime.of(11, 0), true, null);
        assertEquals("08:00 - 11:00", slot.getFormattedSlotName());

        assertEquals("12,800.00", K2639217_InvoiceService.formatMoney(new BigDecimal("12800.00")));
        assertEquals("951.50", K2639217_InvoiceService.formatMoney(new BigDecimal("951.50")));
        assertEquals("1,550.00", K2639217_InvoiceService.formatMoney(new BigDecimal("1550.00")));
        assertEquals("874.76", K2639217_InvoiceService.formatMoney(new BigDecimal("874.76")));
        assertEquals("14,273.26", K2639217_InvoiceService.formatMoney(new BigDecimal("14273.26")));

        sessionManager.loginAsCustomer(customer1);
        K2639217_Invoice cancelled = new K2639217_Invoice();
        cancelled.setInvoiceNumber("INV-20261209-000999");
        cancelled.setOrderCode("ORD-20261209-000999");
        cancelled.setCustomerId(customer1.getCustomerId());
        cancelled.setCustomerNic(customer1.getNic());
        cancelled.setCustomerName(customer1.getFullName());
        cancelled.setCustomerEmail(customer1.getEmail());
        cancelled.setCustomerContact(customer1.getContactNumber());
        cancelled.setDeliveryAddress("88 Kandy Road, Colombo 07");
        cancelled.setDeliveryDate(LocalDate.of(2026, 12, 10));
        cancelled.setDeliverySlotName("08:00\u00D4\u00C7\u00F411:00");
        cancelled.setIssueTimestamp(LocalDateTime.of(2026, 12, 9, 17, 11));
        cancelled.setOrderStatus(com.freshmart.model.K2639217_OrderStatus.CANCELLED);
        cancelled.setPaymentStatus(com.freshmart.model.K2639217_PaymentStatus.CANCELLED);
        cancelled.setTotalProductValue(new BigDecimal("2100.00"));
        cancelled.setTotalDiscount(new BigDecimal("0.00"));
        cancelled.setTotalDeliveryFee(new BigDecimal("300.00"));
        cancelled.setTotalTax(new BigDecimal("105.00"));
        cancelled.setFinalAmount(new BigDecimal("2505.00"));

        byte[] pdfBytes = invoiceService.createInvoicePdfBytes(cancelled);
        try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
            String text = new PDFTextStripper().getText(doc);
            assertTrue(text.contains("Grocery Delivery Invoice (Cash on Delivery)"));
            assertTrue(text.contains("Slot: 08:00 - 11:00"));
            assertFalse(text.contains("\u00D4\u00C7\u00F4"));
            assertTrue(text.contains("Order Status: Cancelled"));
            assertTrue(text.contains("Payment: Cash on Delivery (Cancelled)"));
            assertTrue(text.contains("LKR 2,505.00"));
            assertTrue(text.contains("LKR 0.00"));
        }
    }
}
