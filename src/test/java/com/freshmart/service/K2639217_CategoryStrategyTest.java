package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.database.K2639217_IsolatedTestDatabase;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M05.3 Category Strategy Pattern & Financial Boundary Tests")
class K2639217_CategoryStrategyTest {

    private K2639217_CartItem makeItem(long productId, String code, String name,
                                       K2639217_Category cat, String unitPrice, int qty) {
        K2639217_Product p = new K2639217_Product();
        p.setProductId(productId);
        p.setProductCode(code);
        p.setProductName(name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(unitPrice));
        p.setStockQuantity(100);
        p.setLowStockThreshold(10);
        p.setStockStatus(p.computeEffectiveStockStatus());
        p.setSoftDelete(false);
        p.setUnitOfMeasure("UNIT");
        K2639217_CartItem item = new K2639217_CartItem(productId, 1L, p, qty, p.getUnitPrice());
        item.setPriceAcknowledged(true);
        return item;
    }

    @Test
    @DisplayName("Test 01 - Concrete category strategies and default strategy calculate accurately")
    void testIndividualCategoryStrategiesAndDefaultStrategy() {
        List<String> errors = new ArrayList<>();

        K2639217_CategoryBillingSummary veg = new K2639217_VegetableBillingStrategy()
                .calculateCategory(K2639217_Category.VEGETABLES, new BigDecimal("2250.00"), true, errors);
        assertEquals(new BigDecimal("112.50"), veg.getDiscountAmount());
        assertEquals(new BigDecimal("300.00"), veg.getDeliveryFee());
        assertEquals(new BigDecimal("106.88"), veg.getTaxAmount());
        assertEquals(new BigDecimal("2544.38"), veg.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary frt = new K2639217_FruitBillingStrategy()
                .calculateCategory(K2639217_Category.FRUITS, new BigDecimal("3000.00"), true, errors);
        assertEquals(new BigDecimal("150.00"), frt.getDiscountAmount());
        assertEquals(new BigDecimal("350.00"), frt.getDeliveryFee());
        assertEquals(new BigDecimal("142.50"), frt.getTaxAmount());
        assertEquals(new BigDecimal("3342.50"), frt.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary dry = new K2639217_DairyBillingStrategy()
                .calculateCategory(K2639217_Category.DAIRY, new BigDecimal("3300.00"), true, errors);
        assertEquals(new BigDecimal("264.00"), dry.getDiscountAmount());
        assertEquals(new BigDecimal("400.00"), dry.getDeliveryFee());
        assertEquals(new BigDecimal("242.88"), dry.getTaxAmount());
        assertEquals(new BigDecimal("3678.88"), dry.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary hhe = new K2639217_HouseholdBillingStrategy()
                .calculateCategory(K2639217_Category.HOUSEHOLD_ESSENTIALS, new BigDecimal("4250.00"), true, errors);
        assertEquals(new BigDecimal("425.00"), hhe.getDiscountAmount());
        assertEquals(new BigDecimal("500.00"), hhe.getDeliveryFee());
        assertEquals(new BigDecimal("382.50"), hhe.getTaxAmount());
        assertEquals(new BigDecimal("4707.50"), hhe.getCategoryPayableAmount());
        assertTrue(errors.isEmpty());

        // Additional valid category (e.g., BEV) using DefaultCategoryBillingStrategy
        K2639217_Category bev = new K2639217_Category(
                99L, "BEV", "Beverages", "Drinks",
                new BigDecimal("250.00"), new BigDecimal("1500.00"),
                new BigDecimal("6.00"), new BigDecimal("4.00"));
        K2639217_CategoryBillingSummary bevSummary = new K2639217_DefaultCategoryBillingStrategy()
                .calculateCategory(bev, new BigDecimal("2000.00"), true, errors);
        assertEquals(new BigDecimal("120.00"), bevSummary.getDiscountAmount());
        assertEquals(new BigDecimal("250.00"), bevSummary.getDeliveryFee());
        assertEquals(new BigDecimal("75.20"), bevSummary.getTaxAmount());
        assertEquals(new BigDecimal("2205.20"), bevSummary.getCategoryPayableAmount());
        assertTrue(errors.isEmpty());
    }

    @Test
    @DisplayName("Test 02 - Four-category reference calculation produces exact verified totals")
    void testFourCategoryReferenceCalculation() {
        List<K2639217_CartItem> items = List.of(
                makeItem(1L, "VEG1", "Veg Item", K2639217_Category.VEGETABLES, "2250.00", 1),
                makeItem(2L, "FRT1", "Fruit Item", K2639217_Category.FRUITS, "3000.00", 1),
                makeItem(3L, "DRY1", "Dairy Item", K2639217_Category.DAIRY, "3300.00", 1),
                makeItem(4L, "HHE1", "Household Item", K2639217_Category.HOUSEHOLD_ESSENTIALS, "4250.00", 1)
        );
        K2639217_BillingService billingService = new K2639217_BillingService();
        K2639217_BillingResult res = billingService.calculate(items);

        assertTrue(res.isCheckoutEligible());
        assertTrue(res.isDiscountEligible());
        assertEquals(new BigDecimal("12800.00"), res.getTotalProductSubtotal());
        assertEquals(new BigDecimal("951.50"), res.getTotalDiscount());
        assertEquals(new BigDecimal("11848.50"), res.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("1550.00"), res.getTotalDeliveryFee());
        assertEquals(new BigDecimal("874.76"), res.getTotalTax());
        assertEquals(new BigDecimal("14273.26"), res.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 03 - Registry selection, normalization, duplicate rejection, replacement, and independence")
    void testRegistrySelectionAndValidation() {
        K2639217_CategoryStrategyRegistry reg1 = K2639217_CategoryStrategyRegistry.createDefault();
        K2639217_CategoryStrategyRegistry reg2 = K2639217_CategoryStrategyRegistry.createDefault();
        assertNotSame(reg1, reg2);

        // Case-insensitive + whitespace normalization
        K2639217_Category lowercaseVeg = new K2639217_Category(
                1L, " veg ", "Vegetables", "", new BigDecimal("300.00"),
                new BigDecimal("2000.00"), new BigDecimal("5.00"), new BigDecimal("5.00"));
        assertInstanceOf(K2639217_VegetableBillingStrategy.class, reg1.getStrategy(lowercaseVeg));
        assertInstanceOf(K2639217_FruitBillingStrategy.class, reg1.getStrategy(K2639217_Category.FRUITS));
        assertInstanceOf(K2639217_DairyBillingStrategy.class, reg1.getStrategy(K2639217_Category.DAIRY));
        assertInstanceOf(K2639217_HouseholdBillingStrategy.class, reg1.getStrategy(K2639217_Category.HOUSEHOLD_ESSENTIALS));

        // Unknown category prefix resolves to DefaultCategoryBillingStrategy
        K2639217_Category extra = new K2639217_Category(
                50L, "BAK", "Bakery", "", new BigDecimal("200.00"),
                new BigDecimal("1000.00"), new BigDecimal("5.00"), new BigDecimal("5.00"));
        assertInstanceOf(K2639217_DefaultCategoryBillingStrategy.class, reg1.getStrategy(extra));

        // Reject null/blank/incompatible/duplicate registrations
        assertThrows(IllegalArgumentException.class, () -> reg1.getStrategy(null));
        assertThrows(IllegalArgumentException.class, () -> reg1.getStrategy(new K2639217_Category()));
        assertThrows(NullPointerException.class, () -> reg1.registerStrategy("BEV", null));
        assertThrows(IllegalArgumentException.class,
                () -> reg1.registerStrategy(" ", new K2639217_DefaultCategoryBillingStrategy()));
        assertThrows(IllegalArgumentException.class,
                () -> reg1.registerStrategy("*", new K2639217_DefaultCategoryBillingStrategy()));
        assertThrows(IllegalArgumentException.class,
                () -> reg1.registerStrategy("BEV", new K2639217_VegetableBillingStrategy()));
        assertThrows(IllegalStateException.class,
                () -> reg1.registerStrategy("VEG", new K2639217_VegetableBillingStrategy()));

        // Incompatible category passed directly to strategy throws
        assertThrows(IllegalArgumentException.class, () ->
                new K2639217_VegetableBillingStrategy().calculateCategory(
                        K2639217_Category.FRUITS, new BigDecimal("2500.00"), false, new ArrayList<>()));
    }

    @Test
    @DisplayName("Test 04 - Meaningful strategy substitution alters VEG calculation while leaving others unaffected")
    void testMeaningfulStrategySubstitution() {
        K2639217_CategoryStrategyRegistry customRegistry = K2639217_CategoryStrategyRegistry.createDefault();
        // Substitute VEG strategy to waive delivery fee (0.00 instead of 300.00)
        K2639217_CategoryBillingStrategy freeDeliveryVeg = new K2639217_VegetableBillingStrategy() {
            @Override
            protected BigDecimal resolveDeliveryFee(K2639217_Category category) {
                return BigDecimal.ZERO.setScale(2);
            }
        };
        customRegistry.replaceStrategy("VEG", freeDeliveryVeg);

        K2639217_BillingService customBillingService = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(customRegistry));

        List<K2639217_CartItem> items = List.of(
                makeItem(1L, "VEG1", "Veg Item", K2639217_Category.VEGETABLES, "2500.00", 1),
                makeItem(2L, "FRT1", "Fruit Item", K2639217_Category.FRUITS, "2500.00", 1)
        );
        K2639217_BillingResult res = customBillingService.calculate(items);

        assertTrue(res.isCheckoutEligible());
        assertEquals(2, res.getCategorySummaries().size());
        // VEG delivery fee waived (0.00), FRT delivery fee unchanged (350.00)
        assertEquals(new BigDecimal("0.00"), res.getCategorySummaries().get(0).getDeliveryFee());
        assertEquals(new BigDecimal("350.00"), res.getCategorySummaries().get(1).getDeliveryFee());
        assertEquals(new BigDecimal("350.00"), res.getTotalDeliveryFee());
        assertEquals(new BigDecimal("5600.00"), res.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 05 - Minimum order (-0.01, exact, +0.01) boundaries for all four categories and discount boundaries")
    void testAllCategoryMinimumAndDiscountBoundaries() {
        K2639217_BillingService billing = new K2639217_BillingService();

        K2639217_Category[] cats = {
                K2639217_Category.VEGETABLES,
                K2639217_Category.FRUITS,
                K2639217_Category.DAIRY,
                K2639217_Category.HOUSEHOLD_ESSENTIALS
        };
        String[] below = {"1999.99", "2499.99", "2999.99", "3999.99"};
        String[] exact = {"2000.00", "2500.00", "3000.00", "4000.00"};
        String[] above = {"2000.01", "2500.01", "3000.01", "4000.01"};

        for (int i = 0; i < cats.length; i++) {
            K2639217_BillingResult rBelow = billing.calculate(List.of(makeItem(10L + i, "P" + i, "P", cats[i], below[i], 1)));
            assertFalse(rBelow.isCheckoutEligible(), cats[i].getCategoryName() + " below minimum must fail");

            K2639217_BillingResult rExact = billing.calculate(List.of(makeItem(20L + i, "P" + i, "P", cats[i], exact[i], 1)));
            assertTrue(rExact.isCheckoutEligible(), cats[i].getCategoryName() + " exact minimum must pass");

            K2639217_BillingResult rAbove = billing.calculate(List.of(makeItem(30L + i, "P" + i, "P", cats[i], above[i], 1)));
            assertTrue(rAbove.isCheckoutEligible(), cats[i].getCategoryName() + " above minimum must pass");
        }

        // Discount threshold: 9999.99 (no), 10000.00 (no), 10000.01 (yes)
        assertFalse(billing.calculate(List.of(makeItem(1L, "V1", "V", K2639217_Category.VEGETABLES, "9999.99", 1))).isDiscountEligible());
        assertFalse(billing.calculate(List.of(makeItem(2L, "V2", "V", K2639217_Category.VEGETABLES, "10000.00", 1))).isDiscountEligible());
        assertTrue(billing.calculate(List.of(makeItem(3L, "V3", "V", K2639217_Category.VEGETABLES, "10000.01", 1))).isDiscountEligible());
    }

    @Test
    @DisplayName("Test 06 - Isolated DB integration: category rate change affects billing without code changes")
    void testDatabaseDrivenRateChangeInIsolatedDb() throws SQLException {
        K2639217_DatabaseConnection dbConn = K2639217_IsolatedTestDatabase.createVerifiedConnectionManager();
        try (Connection conn = dbConn.getConnection()) {
            conn.setAutoCommit(false);
            try {
                K2639217_BillingService billingService = new K2639217_BillingService(
                        new K2639217_CategoryBasedBillingStrategy(),
                        new K2639217_CategoryRepository(),
                        () -> conn);

                K2639217_Cart cart = new K2639217_Cart();
                cart.setItems(List.of(
                        makeItem(1L, "VEG1", "Carrot", K2639217_Category.VEGETABLES, "12000.00", 1)
                ));

                K2639217_BillingResult before = billingService.calculateWithLatestCategoryRules(conn, cart);
                assertEquals(new BigDecimal("600.00"), before.getTotalDiscount()); // 5% of 12000

                // Temporarily update VEG discount_rate to 12.00% inside rolled-back transaction
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE categories SET discount_rate = 12.00 WHERE prefix = 'VEG'")) {
                    assertEquals(1, ps.executeUpdate());
                }

                K2639217_BillingResult after = billingService.calculateWithLatestCategoryRules(conn, cart);
                assertEquals(new BigDecimal("1440.00"), after.getTotalDiscount()); // 12% of 12000
                assertNotEquals(before.getFinalPayableAmount(), after.getFinalPayableAmount());
            } finally {
                conn.rollback();
            }
        }

        // Verify on a separate connection that rollback restored original 5.00% VEG rate
        try (Connection verifyConn = dbConn.getConnection()) {
            K2639217_Category vegAfterRollback = new K2639217_CategoryRepository().findByPrefix(verifyConn, "VEG");
            assertEquals(new BigDecimal("5.00"), vegAfterRollback.getDiscountPercentage());
        }
    }

    @Test
    @DisplayName("Test 07 - Independent registry replacement, custom contract validation, and checkout fingerprint on rate change")
    void testRegistryIndependenceContractValidationAndCheckoutFingerprint() throws SQLException {
        // 1. Registry replacement in reg1 does not affect reg2; nonexistent replacement registers cleanly; invalid default rejected
        K2639217_CategoryStrategyRegistry reg1 = K2639217_CategoryStrategyRegistry.createDefault();
        K2639217_CategoryStrategyRegistry reg2 = K2639217_CategoryStrategyRegistry.createDefault();
        reg1.replaceStrategy("VEG", new K2639217_VegetableBillingStrategy() {
            @Override
            protected BigDecimal resolveDeliveryFee(K2639217_Category category) {
                return BigDecimal.ZERO.setScale(2);
            }
        });
        reg1.replaceStrategy("BEV", new K2639217_DefaultCategoryBillingStrategy());
        assertEquals(new BigDecimal("0.00"),
                reg1.getStrategy(K2639217_Category.VEGETABLES)
                        .calculateCategory(K2639217_Category.VEGETABLES, new BigDecimal("2500.00"), false, new ArrayList<>())
                        .getDeliveryFee());
        assertEquals(new BigDecimal("300.00"),
                reg2.getStrategy(K2639217_Category.VEGETABLES)
                        .calculateCategory(K2639217_Category.VEGETABLES, new BigDecimal("2500.00"), false, new ArrayList<>())
                        .getDeliveryFee());
        assertThrows(NullPointerException.class, () -> new K2639217_CategoryStrategyRegistry(null));

        // 2. Contract validation rejects buggy custom strategy returning null or mismatched categoryId
        K2639217_CategoryStrategyRegistry badReg = K2639217_CategoryStrategyRegistry.createDefault();
        badReg.replaceStrategy("VEG", new K2639217_CategoryBillingStrategy() {
            @Override
            public String getSupportedCategoryPrefix() {
                return "VEG";
            }

            @Override
            public K2639217_CategoryBillingSummary calculateCategory(K2639217_Category category, BigDecimal productSubtotal,
                                                                     boolean discountEligible, List<String> validationErrors) {
                return null;
            }
        });
        K2639217_BillingService badBilling = new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(badReg));
        assertThrows(IllegalStateException.class, () -> badBilling.calculate(
                List.of(makeItem(1L, "V1", "V", K2639217_Category.VEGETABLES, "2500.00", 1))));

        // 3. Isolated DB: rate change after order review triggers ReviewChangedException and leaves historical snapshot intact
        K2639217_DatabaseConnection dbConn = K2639217_IsolatedTestDatabase.createVerifiedConnectionManager();
        String tag = UUID.randomUUID().toString().substring(0, 8);
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-01T04:30:00Z"), K2639217_OrderService.BUSINESS_ZONE);

        long adminId = 0L;
        long custUserId = 0L;
        long custId = 0L;
        long prodId = 0L;
        long orderId = 0L;

        try {
            try (Connection setupConn = dbConn.getConnection()) {
                assertNotEquals("freshmart_db", setupConn.getCatalog());
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (?, NULL, 'hash', 'ADMIN')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "adm_st_" + tag);
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); adminId = rs.getLong(1); }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (NULL, ?, 'hash', 'CUSTOMER')",
                        Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, "cust_st_" + tag + "@freshmart.lk");
                    ps.executeUpdate();
                    try (ResultSet rs = ps.getGeneratedKeys()) { rs.next(); custUserId = rs.getLong(1); }
                }
                try (PreparedStatement ps = setupConn.prepareStatement(
                        "INSERT INTO customers (user_id, nic, full_name, contact_number, default_delivery_address) "
                                + "VALUES (?, '995555555V', 'Strategy Test Cust', '0771234567', '123 Galle Road, Colombo')",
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
            pInput.setProductName("Strat Veg " + tag);
            pInput.setCategory(K2639217_Category.VEGETABLES);
            pInput.setUnitPrice(new BigDecimal("1200.00"));
            pInput.setStockQuantity(30);
            pInput.setLowStockThreshold(10);
            pInput.setUnitOfMeasure("KG");
            K2639217_Product prod = prodSvc.addProduct(pInput);
            prodId = prod.getProductId();

            K2639217_Customer cust = new K2639217_Customer(
                    custUserId, custId, "cust_st_" + tag + "@freshmart.lk", null,
                    "995555555V", "Strategy Test Cust", "0771234567", "123 Galle Road, Colombo");
            session.loginAsCustomer(cust);

            K2639217_BillingService billingSvc = new K2639217_BillingService(
                    new K2639217_CategoryBasedBillingStrategy(), new K2639217_CategoryRepository(), dbConn::getConnection);
            K2639217_CartService cartSvc = new K2639217_CartService(
                    new K2639217_CartRepository(), new K2639217_ProductRepository(), session, dbConn::getConnection, billingSvc);
            K2639217_OrderRepository orderRepo = new K2639217_OrderRepository();
            K2639217_InvoiceRepository invRepo = new K2639217_InvoiceRepository(orderRepo);
            K2639217_OrderService orderSvc = new K2639217_OrderService(
                    orderRepo, invRepo, new K2639217_PaymentRepository(), new K2639217_CartRepository(),
                    new K2639217_ProductRepository(), new K2639217_CategoryRepository(),
                    new K2639217_DeliveryTimeSlotRepository(), new K2639217_CustomerRepository(),
                    new K2639217_StockMovementRepository(), billingSvc, session, fixedClock, dbConn::getConnection);

            // Place historical order #1 at 5% discount (subtotal 12000 -> discount 600.00)
            cartSvc.addItem(prod.getProductCode(), 10);
            List<K2639217_DeliveryTimeSlot> slots = orderSvc.getActiveDeliveryTimeSlots();
            K2639217_OrderService.OrderReviewSnapshot review1 = orderSvc.prepareOrderReview(
                    "123 Galle Road, Colombo", "0771234567", LocalDate.now(fixedClock).plusDays(1), slots.get(0).getId(), null);
            K2639217_OrderService.OrderPlacementResult placed1 = orderSvc.placeOrder(review1);
            orderId = placed1.getOrder().getOrderId();
            assertEquals(new BigDecimal("600.00"), placed1.getOrder().getTotalDiscount());
            assertEquals(new BigDecimal("600.00"), placed1.getInvoice().getTotalDiscount());

            // Prepare second checkout at 5%, then change DB VEG discount_rate to 12.00% before placeOrder
            cartSvc.addItem(prod.getProductCode(), 10);
            K2639217_OrderService.OrderReviewSnapshot review2 = orderSvc.prepareOrderReview(
                    "123 Galle Road, Colombo", "0771234567", LocalDate.now(fixedClock).plusDays(1), slots.get(0).getId(), null);

            try (Connection rateConn = dbConn.getConnection();
                 PreparedStatement ps = rateConn.prepareStatement("UPDATE categories SET discount_rate = 12.00 WHERE prefix = 'VEG'")) {
                ps.executeUpdate();
            }

            assertThrows(K2639217_OrderService.ReviewChangedException.class, () -> orderSvc.placeOrder(review2));

            // Stock remains 20 (30 - 10), cart still has 10 units, and historical order/invoice #1 stays 600.00
            assertEquals(20, prodSvc.findByCode(prod.getProductCode()).getStockQuantity());
            assertEquals(1, cartSvc.getCart().getItems().size());
            K2639217_Order reloadedOrder = orderSvc.getOrderById(orderId);
            assertEquals(new BigDecimal("600.00"), reloadedOrder.getTotalDiscount());
            try (Connection checkConn = dbConn.getConnection()) {
                K2639217_Invoice reloadedInv = invRepo.findByOrderId(checkConn, orderId);
                assertEquals(new BigDecimal("600.00"), reloadedInv.getTotalDiscount());
                assertEquals(1, new K2639217_NotificationRepository().countUnreadByCustomerId(checkConn, custId));
            }
        } finally {
            try (Connection cleanConn = dbConn.getConnection()) {
                try (PreparedStatement ps = cleanConn.prepareStatement("UPDATE categories SET discount_rate = 5.00 WHERE prefix = 'VEG'")) {
                    ps.executeUpdate();
                }
                if (orderId > 0) {
                    cleanConn.prepareStatement("DELETE FROM customer_notifications WHERE order_id = " + orderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_status_history WHERE order_id = " + orderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM invoices WHERE order_id = " + orderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_category_summaries WHERE order_id = " + orderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM order_items WHERE order_id = " + orderId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM orders WHERE id = " + orderId).executeUpdate();
                }
                if (custId > 0) {
                    cleanConn.prepareStatement("DELETE FROM cart_items WHERE cart_id IN (SELECT id FROM carts WHERE customer_id = " + custId + ")").executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM carts WHERE customer_id = " + custId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM customers WHERE id = " + custId).executeUpdate();
                }
                if (prodId > 0) {
                    cleanConn.prepareStatement("DELETE FROM stock_movements WHERE product_id = " + prodId).executeUpdate();
                    cleanConn.prepareStatement("DELETE FROM products WHERE id = " + prodId).executeUpdate();
                }
                if (custUserId > 0) {
                    cleanConn.prepareStatement("DELETE FROM users WHERE id = " + custUserId).executeUpdate();
                }
                if (adminId > 0) {
                    cleanConn.prepareStatement("DELETE FROM users WHERE id = " + adminId).executeUpdate();
                }
            }
        }
    }

    @Test
    @DisplayName("Test 08 - ST01-ST04: Default wildcard prefix enforcement and custom Strategy contract validation")
    void testRegistryDefaultWildcardAndCustomStrategyContractValidation() {
        // ST01: Non-wildcard default strategy rejected
        assertThrows(IllegalArgumentException.class,
                () -> new K2639217_CategoryStrategyRegistry(new K2639217_VegetableBillingStrategy()));
        assertDoesNotThrow(() -> new K2639217_CategoryStrategyRegistry(new K2639217_DefaultCategoryBillingStrategy()));

        K2639217_CartItem vegItem = makeItem(1L, "VEG1", "Carrot", K2639217_Category.VEGETABLES, "2500.00", 1);

        // ST02: Discount exceeding product subtotal rejected
        K2639217_CategoryStrategyRegistry regOverDiscount = K2639217_CategoryStrategyRegistry.createDefault();
        regOverDiscount.replaceStrategy("VEG", new K2639217_CategoryBillingStrategy() {
            @Override
            public String getSupportedCategoryPrefix() {
                return "VEG";
            }

            @Override
            public K2639217_CategoryBillingSummary calculateCategory(
                    K2639217_Category category, BigDecimal productSubtotal,
                    boolean discountEligible, List<String> validationErrors) {
                return new K2639217_CategoryBillingSummary(
                        category.getId(), "VEG", category.getCategoryName(), productSubtotal,
                        new BigDecimal("2000.00"), true, BigDecimal.ZERO,
                        new BigDecimal("100.00"), new BigDecimal("2600.00"), new BigDecimal("-100.00"),
                        new BigDecimal("300.00"), new BigDecimal("5.00"), BigDecimal.ZERO,
                        BigDecimal.ZERO, new BigDecimal("200.00"));
            }
        });
        assertThrows(IllegalStateException.class,
                () -> new K2639217_CategoryBasedBillingStrategy(regOverDiscount).calculate(List.of(vegItem), null));

        // ST03: Inconsistent discounted subtotal rejected
        K2639217_CategoryStrategyRegistry regBadDiscounted = K2639217_CategoryStrategyRegistry.createDefault();
        regBadDiscounted.replaceStrategy("VEG", new K2639217_CategoryBillingStrategy() {
            @Override
            public String getSupportedCategoryPrefix() {
                return "VEG";
            }

            @Override
            public K2639217_CategoryBillingSummary calculateCategory(
                    K2639217_Category category, BigDecimal productSubtotal,
                    boolean discountEligible, List<String> validationErrors) {
                return new K2639217_CategoryBillingSummary(
                        category.getId(), "VEG", category.getCategoryName(), productSubtotal,
                        new BigDecimal("2000.00"), true, BigDecimal.ZERO,
                        new BigDecimal("5.00"), new BigDecimal("100.00"), new BigDecimal("2450.00"),
                        new BigDecimal("300.00"), new BigDecimal("5.00"), new BigDecimal("2450.00"),
                        new BigDecimal("122.50"), new BigDecimal("2872.50"));
            }
        });
        assertThrows(IllegalStateException.class,
                () -> new K2639217_CategoryBasedBillingStrategy(regBadDiscounted).calculate(List.of(vegItem), null));

        // ST04: Category DECIMAL(12,2) overflow rejected
        K2639217_CategoryStrategyRegistry regOverflow = K2639217_CategoryStrategyRegistry.createDefault();
        regOverflow.replaceStrategy("VEG", new K2639217_CategoryBillingStrategy() {
            @Override
            public String getSupportedCategoryPrefix() {
                return "VEG";
            }

            @Override
            public K2639217_CategoryBillingSummary calculateCategory(
                    K2639217_Category category, BigDecimal productSubtotal,
                    boolean discountEligible, List<String> validationErrors) {
                BigDecimal hugeFee = new BigDecimal("10000000000.00");
                return new K2639217_CategoryBillingSummary(
                        category.getId(), "VEG", category.getCategoryName(), productSubtotal,
                        new BigDecimal("2000.00"), true, BigDecimal.ZERO,
                        BigDecimal.ZERO, BigDecimal.ZERO, productSubtotal,
                        hugeFee, BigDecimal.ZERO, productSubtotal,
                        BigDecimal.ZERO, productSubtotal.add(hugeFee));
            }
        });
        assertThrows(IllegalArgumentException.class,
                () -> new K2639217_CategoryBasedBillingStrategy(regOverflow).calculate(List.of(vegItem), null));
    }
}
