package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_OrderStatus;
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
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CLI05 automated tests for M08 Terminal Checkout & Delivery Order Management
 * and M10 Terminal Invoice Viewing & PDF Export.
 */
class K2639217_CliCheckoutInvoiceWorkflowTest {

    private static K2639217_Customer sampleCustomer() {
        return new K2639217_Customer(
                10L, 20L, "alice@freshmart.lk", "alice@freshmart.lk",
                "199912345678", "Alice Perera", "+94771234567", "12 Galle Road, Colombo");
    }

    private static K2639217_CartService eligibleCartService(K2639217_SessionManager session, boolean empty, boolean unackedPrice) {
        K2639217_BillingService billingSvc = new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy());
        return new K2639217_CartService(
                new K2639217_CartRepository(), new K2639217_ProductRepository(), session, () -> null, billingSvc) {
            @Override
            public CartWithBilling getCartWithBillingPreview() {
                K2639217_Cart cart = new K2639217_Cart();
                cart.setCustomerId(20L);
                if (!empty) {
                    K2639217_Product prod = new K2639217_Product(
                            1L, "VEG-0001", "Organic Carrots", K2639217_Category.VEGETABLES,
                            new BigDecimal("2500.00"), 15, "IN_STOCK", 5, "KG", "Fresh", true);
                    K2639217_CartItem item = new K2639217_CartItem(1L, 1L, prod, 1, new BigDecimal("2500.00"));
                    if (unackedPrice) {
                        item.setPreviousUnitPrice(new BigDecimal("2200.00"));
                        item.setPriceChanged(true);
                        item.setPriceAcknowledged(false);
                    }
                    cart.addItem(item);
                }
                K2639217_BillingResult billing = billingSvc.calculate(cart);
                return new CartWithBilling(cart, billing);
            }
        };
    }

    private static K2639217_Invoice sampleInvoice(long customerId) {
        K2639217_Invoice inv = new K2639217_Invoice();
        inv.setInvoiceId(1L);
        inv.setOrderId(1L);
        inv.setOrderCode("ORD-20261209-000001");
        inv.setInvoiceNumber("INV-20261209-000001");
        inv.setCustomerId(customerId);
        inv.setCustomerName("Alice Perera");
        inv.setCustomerNic("199912345678");
        inv.setCustomerContact("+94771234567");
        inv.setCustomerEmail("alice@freshmart.lk");
        inv.setDeliveryAddress("12 Galle Road, Colombo");
        inv.setDeliveryDate(LocalDate.now(K2639217_OrderService.BUSINESS_ZONE).plusDays(1));
        inv.setDeliverySlotName("08:00 AM to 11:00 AM");
        inv.setTotalProductValue(new BigDecimal("2500.00"));
        inv.setTotalDiscount(new BigDecimal("0.00"));
        inv.setTotalDeliveryFee(new BigDecimal("300.00"));
        inv.setTotalTax(new BigDecimal("125.00"));
        inv.setFinalAmount(new BigDecimal("2925.00"));
        inv.setOrderStatus(K2639217_OrderStatus.CONFIRMED);
        inv.setPaymentStatus(K2639217_PaymentStatus.UNPAID);
        inv.setIssueTimestamp(LocalDateTime.now());
        K2639217_OrderItem item = new K2639217_OrderItem();
        item.setProductId(1L);
        item.setProductCode("VEG-0001");
        item.setProductName("Organic Carrots");
        item.setCategoryId(1L);
        item.setCategoryName("Vegetables");
        item.setUnitPrice(new BigDecimal("2500.00"));
        item.setQuantity(1);
        item.setSubtotal(new BigDecimal("2500.00"));
        inv.setItems(List.of(item));

        K2639217_OrderCategorySummary catSum = new K2639217_OrderCategorySummary();
        catSum.setCategoryId(1L);
        catSum.setCategoryName("Vegetables");
        catSum.setSubtotal(new BigDecimal("2500.00"));
        catSum.setDiscount(new BigDecimal("0.00"));
        catSum.setDiscountedSubtotal(new BigDecimal("2500.00"));
        catSum.setDeliveryFee(new BigDecimal("300.00"));
        catSum.setTaxRate(new BigDecimal("5.00"));
        catSum.setTaxAmount(new BigDecimal("125.00"));
        catSum.setPayableAmount(new BigDecimal("2925.00"));
        inv.setCategorySummaries(List.of(catSum));
        return inv;
    }

    @Test
    @DisplayName("Checkout authorization rejects Guest and Administrator, and blocks empty/unacknowledged carts")
    void testCheckoutAuthorizationAndEligibilityGuards() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        K2639217_OrderService orderSvc = new K2639217_OrderService();
        K2639217_InvoiceService invSvc = new K2639217_InvoiceService();
        K2639217_AuthService authSvc = new K2639217_AuthService(
                new K2639217_UserRepository(), new K2639217_CustomerRepository(), session);

        // 1. Guest blocked
        ByteArrayOutputStream guestOut = new ByteArrayOutputStream();
        PrintStream guestPs = new PrintStream(guestOut, true, StandardCharsets.UTF_8);
        K2639217_CliInvoiceHandler invHandler = new K2639217_CliInvoiceHandler(
                new K2639217_CliInput(new ByteArrayInputStream(new byte[0]), guestPs, false),
                new K2639217_CliFormatter(guestPs, false), guestPs, invSvc, session);
        new K2639217_CliCheckoutHandler(
                new K2639217_CliInput(new ByteArrayInputStream(new byte[0]), guestPs, false),
                new K2639217_CliFormatter(guestPs, false), guestPs,
                orderSvc, eligibleCartService(session, false, false), authSvc, invHandler, session).runCheckout();
        assertTrue(guestOut.toString(StandardCharsets.UTF_8).contains("Please sign in or register as a customer"));

        // 2. Admin blocked
        session.loginAsAdministrator(new K2639217_Administrator(1L, "admin@freshmart.lk", "admin"));
        ByteArrayOutputStream adminOut = new ByteArrayOutputStream();
        PrintStream adminPs = new PrintStream(adminOut, true, StandardCharsets.UTF_8);
        new K2639217_CliCheckoutHandler(
                new K2639217_CliInput(new ByteArrayInputStream(new byte[0]), adminPs, false),
                new K2639217_CliFormatter(adminPs, false), adminPs,
                orderSvc, eligibleCartService(session, false, false), authSvc, invHandler, session).runCheckout();
        assertTrue(adminOut.toString(StandardCharsets.UTF_8).contains("Only authenticated customers can place delivery orders."));

        // 3. Empty cart and unacknowledged price change blocked for customer
        session.loginAsCustomer(sampleCustomer());
        ByteArrayOutputStream emptyOut = new ByteArrayOutputStream();
        PrintStream emptyPs = new PrintStream(emptyOut, true, StandardCharsets.UTF_8);
        new K2639217_CliCheckoutHandler(
                new K2639217_CliInput(new ByteArrayInputStream(new byte[0]), emptyPs, false),
                new K2639217_CliFormatter(emptyPs, false), emptyPs,
                orderSvc, eligibleCartService(session, true, false), authSvc, invHandler, session).runCheckout();
        assertTrue(emptyOut.toString(StandardCharsets.UTF_8).contains("Cannot checkout with an empty cart."));

        ByteArrayOutputStream priceOut = new ByteArrayOutputStream();
        PrintStream pricePs = new PrintStream(priceOut, true, StandardCharsets.UTF_8);
        new K2639217_CliCheckoutHandler(
                new K2639217_CliInput(new ByteArrayInputStream(new byte[0]), pricePs, false),
                new K2639217_CliFormatter(pricePs, false), pricePs,
                orderSvc, eligibleCartService(session, false, true), authSvc, invHandler, session).runCheckout();
        assertTrue(priceOut.toString(StandardCharsets.UTF_8).contains("acknowledge product price changes"));
    }

    @Test
    @DisplayName("Full CLI Checkout: date/detail validation, stale review rejection, order confirmation, invoice view, and PDF export")
    void testCheckoutStaleReviewOrderConfirmationAndPdfExport(@TempDir Path tempDir) throws Exception {
        K2639217_SessionManager session = new K2639217_SessionManager();
        K2639217_Customer customer = sampleCustomer();
        session.loginAsCustomer(customer);

        K2639217_AuthService stubAuth = new K2639217_AuthService(
                new K2639217_UserRepository(), new K2639217_CustomerRepository(), session) {
            @Override
            public K2639217_Customer getOwnProfile() {
                return customer;
            }
        };
        K2639217_CartService stubCart = eligibleCartService(session, false, false);
        K2639217_InvoiceService realPdfInvSvc = new K2639217_InvoiceService(
                new K2639217_InvoiceRepository(), session, () -> null);

        K2639217_DeliveryTimeSlot slot1 = new K2639217_DeliveryTimeSlot(
                1L, "08:00 AM to 11:00 AM", LocalTime.of(8, 0), LocalTime.of(11, 0), true, null);
        K2639217_Invoice inv = sampleInvoice(customer.getCustomerId());
        K2639217_Order placedOrder = new K2639217_Order();
        placedOrder.setOrderId(1L);
        placedOrder.setOrderCode(inv.getOrderCode());
        placedOrder.setCustomerName(customer.getFullName());
        placedOrder.setDeliveryDate(inv.getDeliveryDate());
        placedOrder.setDeliverySlotName(slot1.getSlotName());
        placedOrder.setDeliveryAddress(customer.getDefaultDeliveryAddress());
        placedOrder.setStatus(K2639217_OrderStatus.CONFIRMED);
        placedOrder.setPaymentStatus(K2639217_PaymentStatus.UNPAID);
        placedOrder.setFinalPayable(inv.getFinalAmount());

        K2639217_OrderService stubOrder = new K2639217_OrderService() {
            private int placeCalls = 0;

            @Override
            public List<K2639217_DeliveryTimeSlot> getActiveDeliveryTimeSlots() {
                return List.of(slot1);
            }

            @Override
            public OrderReviewSnapshot prepareOrderReview(String address, String contact,
                                                          LocalDate date, long slotId, String notes) throws SQLException {
                K2639217_CartService.CartWithBilling cw = stubCart.getCartWithBillingPreview();
                return new OrderReviewSnapshot(
                        "tok-1", customer, address, contact, date, slot1, notes,
                        cw.getCart().getItems(), cw.getBillingResult(), "fp-1");
            }

            @Override
            public OrderPlacementResult placeOrder(OrderReviewSnapshot review) {
                placeCalls++;
                if (placeCalls == 1) {
                    throw new ReviewChangedException(
                            "Order details changed since review (even with same total).",
                            review.getBillingResult());
                }
                return new OrderPlacementResult(placedOrder, inv);
            }
        };

        LocalDate today = LocalDate.now(K2639217_OrderService.BUSINESS_ZONE);
        LocalDate past = today.minusDays(1);
        LocalDate day15 = today.plusDays(15);
        LocalDate tomorrow = today.plusDays(1);
        Path pdfOut = tempDir.resolve("ORD-20261209-000001.pdf");

        // Address invalid "abc" -> "" (keep default); Contact invalid "111" -> "" (keep default); Notes "Ring bell";
        // Date past -> same-day -> day15 -> tomorrow; Slot 1;
        // Review: 1 (triggers stale review warning & refresh) -> 1 (succeeds!)
        // Post-confirmation: 1 (View Invoice) -> 1 (Export PDF to dir -> error; then pdfOut -> success; then overwrite cancel 'n') -> 0 -> 0
        String script = String.join("\n",
                "abc", "",
                "111", "",
                "Ring bell",
                past.toString(), today.toString(), day15.toString(), tomorrow.toString(),
                "1",
                "1",
                "1",
                "1",
                "1", tempDir.toString(),
                "1", pdfOut.toString(),
                "1", pdfOut.toString(), "n",
                "0",
                "0") + "\n";

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliInput cliInput = new K2639217_CliInput(
                new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false);
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(ps, false);
        K2639217_CliInvoiceHandler invHandler = new K2639217_CliInvoiceHandler(cliInput, fmt, ps, realPdfInvSvc, session);
        new K2639217_CliCheckoutHandler(cliInput, fmt, ps, stubOrder, stubCart, stubAuth, invHandler, session)
                .runCheckout();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Delivery address must be between 5 and 500 characters."));
        assertTrue(text.contains("Delivery date cannot be in the past"));
        assertTrue(text.contains("Same-day delivery is not allowed"));
        assertTrue(text.contains("Delivery date must be within 14 days"));
        assertTrue(text.contains("Order details changed since review"));
        assertTrue(text.contains("Order placed successfully!"));
        assertTrue(text.contains("ORD-20261209-000001"));
        assertTrue(text.contains("INV-20261209-000001"));
        assertTrue(text.contains("Destination path is a directory"));
        assertTrue(text.contains("PDF export cancelled."));
        assertTrue(Files.exists(pdfOut));

        try (PDDocument doc = Loader.loadPDF(pdfOut.toFile())) {
            assertTrue(doc.getNumberOfPages() >= 1);
        }
    }

    @Test
    @DisplayName("Invoice lookup by ORD/INV and customer ownership enforcement")
    void testInvoiceLookupAndOwnershipRejection() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsCustomer(sampleCustomer()); // customerId = 20

        K2639217_Invoice otherCustomerInvoice = sampleInvoice(999L);
        K2639217_InvoiceService stubInvSvc = new K2639217_InvoiceService(
                new K2639217_InvoiceRepository(), session, () -> null) {
            @Override
            public K2639217_Invoice getInvoiceByOrderCode(String orderCode) {
                if (otherCustomerInvoice.getCustomerId() != session.getCustomerId()) {
                    throw new SecurityException("Access denied: invoice belongs to another customer.");
                }
                return otherCustomerInvoice;
            }
        };

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliInvoiceHandler handler = new K2639217_CliInvoiceHandler(
                new K2639217_CliInput(new ByteArrayInputStream("ORD-20261209-000001\n".getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, stubInvSvc, session);
        handler.lookupAndManageInvoice();
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("Access denied: invoice belongs to another customer."));
    }

    @Test
    @DisplayName("Rollback-safe MariaDB integration: atomic order placement, stock deduction, idempotent token, and invoice lookup")
    void testRollbackSafeCheckoutAndInvoiceIntegration() throws Exception {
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
                String email = "cli05.rb." + System.nanoTime() + "@freshmart.lk";
                K2639217_Customer cust = authSvc.registerCustomer(
                        conn, "961234567V", "Cli Five Rollback", "0771234567",
                        "12 Galle Road", email, "Cli05Test@1", "Cli05Test@1");
                assertNotNull(cust);

                session.loginAsAdministrator(new K2639217_Administrator(cust.getUserId(), email, email));
                K2639217_Product prod = prodSvc.addProduct(conn, new K2639217_Product(
                        0L, null, "CLI05 Beans " + System.nanoTime(), K2639217_Category.VEGETABLES,
                        new BigDecimal("2500.00"), 20, "IN_STOCK", 5, "KG", "Test beans", true));

                assertNotNull(authSvc.loginCustomer(conn, email, "Cli05Test@1"));
                K2639217_CartService cartSvc = new K2639217_CartService(
                        cartRepo, prodRepo, session, () -> conn, billingSvc);
                cartSvc.addItem(conn, prod.getProductCode(), 2);

                K2639217_OrderService orderSvc = new K2639217_OrderService(
                        orderRepo, invRepo, payRepo, cartRepo, prodRepo, catRepo,
                        slotRepo, custRepo, movRepo, billingSvc, session,
                        Clock.system(K2639217_OrderService.BUSINESS_ZONE), () -> conn);
                List<K2639217_DeliveryTimeSlot> slots = orderSvc.getActiveDeliveryTimeSlots(conn);
                assertFalse(slots.isEmpty());

                LocalDate tomorrow = LocalDate.now(K2639217_OrderService.BUSINESS_ZONE).plusDays(1);
                K2639217_OrderService.OrderReviewSnapshot review = orderSvc.prepareOrderReview(
                        conn, cust.getDefaultDeliveryAddress(), cust.getContactNumber(),
                        tomorrow, slots.get(0).getId(), "Leave at gate");

                K2639217_OrderService.OrderPlacementResult placed = orderSvc.placeOrder(conn, review);
                assertTrue(placed.getOrder().getOrderCode().startsWith("ORD-"));
                assertTrue(placed.getInvoice().getInvoiceNumber().startsWith("INV-"));
                assertEquals(18, prodRepo.findByCode(conn, prod.getProductCode()).getStockQuantity());

                // Idempotency: repeating same checkout token returns existing order without second stock deduction
                K2639217_OrderService.OrderPlacementResult idempotent = orderSvc.placeOrder(conn, review);
                assertEquals(placed.getOrder().getOrderId(), idempotent.getOrder().getOrderId());
                assertEquals(18, prodRepo.findByCode(conn, prod.getProductCode()).getStockQuantity());

                // Lookup invoice by ORD code
                K2639217_InvoiceService invSvc = new K2639217_InvoiceService(invRepo, session, () -> conn);
                K2639217_Invoice fetched = invSvc.getInvoiceByOrderCode(conn, placed.getOrder().getOrderCode());
                assertNotNull(fetched);
                assertEquals(placed.getInvoice().getInvoiceNumber(), fetched.getInvoiceNumber());
            } finally {
                conn.rollback();
            }
        }
    }
}
