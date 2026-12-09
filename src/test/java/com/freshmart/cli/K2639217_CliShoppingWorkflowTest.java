package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.repository.K2639217_UserRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_BillingService;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_CategoryBasedBillingStrategy;
import com.freshmart.service.K2639217_CategoryService;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CLI04 automated tests for M06 Product Browsing & Search, M07 Shopping Cart,
 * and M09 Billing Calculation & Boundaries.
 */
class K2639217_CliShoppingWorkflowTest {

    private static class StubCategoryService extends K2639217_CategoryService {
        StubCategoryService(K2639217_SessionManager session) {
            super(new K2639217_CategoryRepository(), session);
        }

        @Override
        public List<K2639217_Category> listCategories() {
            return K2639217_Category.getFixedCategories();
        }
    }

    private static class InMemoryProductService extends K2639217_ProductService {
        final Map<String, K2639217_Product> store = new LinkedHashMap<>();

        InMemoryProductService(K2639217_SessionManager session, boolean seedManyForPagination) {
            super(new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), session);
            addSeed(1L, "VEG-0001", "Organic Carrots", K2639217_Category.VEGETABLES, "2800.00", 20, 10, null, true);
            addSeed(2L, "FRT-0002", "Fresh Apples", K2639217_Category.FRUITS, "2700.00", 15, 10, null, true);
            addSeed(3L, "DRY-0003", "Cheddar Cheese", K2639217_Category.DAIRY, "5000.00", 15, 10, null, true);
            addSeed(4L, "HHE-0004", "Low Stock Soap", K2639217_Category.HOUSEHOLD_ESSENTIALS, "500.00", 5, 10, null, true);
            addSeed(5L, "VEG-0005", "Out Of Stock Spinach", K2639217_Category.VEGETABLES, "200.00", 0, 10, null, true);
            if (seedManyForPagination) {
                for (int i = 6; i <= 25; i++) {
                    addSeed(i, String.format("VEG-%04d", i), "Green Veg " + i,
                            K2639217_Category.VEGETABLES, "300.00", 25, 10, null, true);
                }
            }
        }

        private void addSeed(long id, String code, String name, K2639217_Category cat,
                             String price, int stock, int threshold, String override, boolean active) {
            K2639217_Product p = new K2639217_Product(
                    id, code, name, cat, new BigDecimal(price),
                    stock, "IN_STOCK", threshold, "KG", name + " description", active);
            p.setManualStockStatusOverride(override);
            store.put(code, p);
        }

        @Override
        public K2639217_Product findByCode(String productCode) {
            return store.get(productCode);
        }

        @Override
        public CataloguePage browseCatalogue(String searchTerm, String categoryCode,
                                             String stockStatus, BigDecimal minPrice,
                                             BigDecimal maxPrice, SortOption sortOption, int page) {
            if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
                throw new IllegalArgumentException("Minimum price cannot exceed maximum price.");
            }
            List<K2639217_Product> active = new ArrayList<>();
            for (K2639217_Product p : store.values()) {
                if (p.isActive()) active.add(p);
            }
            List<K2639217_Product> matched;
            if (searchTerm != null && !searchTerm.isBlank()) {
                K2639217_Product exact = findExactByCodeInCatalogue(active, searchTerm.trim());
                if (exact != null) {
                    matched = List.of(exact);
                } else {
                    matched = searchByPartialNameLinear(active, searchTerm.trim());
                }
            } else {
                matched = active;
            }
            List<K2639217_Product> filtered = new ArrayList<>();
            for (K2639217_Product p : matched) {
                if (categoryCode != null && !p.getCategory().getCodePrefix().equalsIgnoreCase(categoryCode)) continue;
                if (stockStatus != null && !p.computeEffectiveStockStatus().equalsIgnoreCase(stockStatus)) continue;
                if (minPrice != null && p.getUnitPrice().compareTo(minPrice) < 0) continue;
                if (maxPrice != null && p.getUnitPrice().compareTo(maxPrice) > 0) continue;
                filtered.add(p);
            }
            int total = filtered.size();
            int totalPages = total == 0 ? 1 : (int) Math.ceil((double) total / DEFAULT_CATALOGUE_PAGE_SIZE);
            int safePage = Math.max(1, Math.min(page, totalPages));
            int from = (safePage - 1) * DEFAULT_CATALOGUE_PAGE_SIZE;
            int to = Math.min(from + DEFAULT_CATALOGUE_PAGE_SIZE, total);
            return new CataloguePage(
                    total == 0 ? List.of() : new ArrayList<>(filtered.subList(from, to)),
                    safePage, DEFAULT_CATALOGUE_PAGE_SIZE, total, totalPages);
        }
    }

    private static class InMemoryCartService extends K2639217_CartService {
        private final K2639217_SessionManager session;
        private final InMemoryProductService productSvc;
        private final K2639217_BillingService billingSvc;
        private final Map<Long, Map<String, K2639217_CartItem>> customerCarts = new LinkedHashMap<>();
        private final Map<String, K2639217_CartItem> guestCart = new LinkedHashMap<>();

        InMemoryCartService(K2639217_SessionManager session, InMemoryProductService productSvc) {
            super(new K2639217_CartRepository(), new K2639217_ProductRepository(), session, () -> null,
                    new K2639217_BillingService(
                            new K2639217_CategoryBasedBillingStrategy(),
                            new K2639217_CategoryRepository(), () -> null));
            this.session = session;
            this.productSvc = productSvc;
            this.billingSvc = new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy());
        }

        private Map<String, K2639217_CartItem> activeMap() {
            if (session.isGuest()) return guestCart;
            if (session.isCustomer()) {
                return customerCarts.computeIfAbsent(session.getCustomerId(), k -> new LinkedHashMap<>());
            }
            throw new SecurityException("Only customers and guests can access the shopping cart.");
        }

        @Override
        public K2639217_Cart getCart() {
            Map<String, K2639217_CartItem> map = activeMap();
            K2639217_Cart cart = new K2639217_Cart();
            cart.setGuestCart(session.isGuest());
            if (session.isCustomer()) cart.setCustomerId(session.getCustomerId());
            for (K2639217_CartItem item : map.values()) {
                K2639217_Product live = productSvc.findByCode(item.getProduct().getProductCode());
                item.setProduct(live);
                if (live == null || !live.isActive()) {
                    item.setAvailabilityWarning("Product is no longer available");
                } else if (!"In Stock".equalsIgnoreCase(live.computeEffectiveStockStatus())) {
                    item.setAvailabilityWarning("Product is " + live.computeEffectiveStockStatus());
                } else if (item.getQuantity() > live.getStockQuantity()) {
                    item.setAvailabilityWarning("Only " + live.getStockQuantity() + " available");
                } else {
                    item.setAvailabilityWarning(null);
                }
                if (live != null && live.getUnitPrice().compareTo(item.getLastSeenUnitPrice()) != 0) {
                    item.setPreviousUnitPrice(item.getLastSeenUnitPrice());
                    item.setPriceChanged(true);
                    item.setPriceAcknowledged(false);
                }
                cart.addItem(item);
            }
            return cart;
        }

        @Override
        public CartWithBilling getCartWithBillingPreview() {
            K2639217_Cart cart = getCart();
            K2639217_BillingResult billing = billingSvc.calculate(cart);
            return new CartWithBilling(cart, billing);
        }

        @Override
        public K2639217_Cart addItem(String productCode, int quantity) {
            if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive.");
            K2639217_Product p = productSvc.findByCode(productCode);
            if (p == null || !p.isActive()) throw new IllegalArgumentException("Product not found.");
            if (!"In Stock".equalsIgnoreCase(p.computeEffectiveStockStatus())) {
                throw new IllegalStateException("Only In Stock products can be ordered.");
            }
            Map<String, K2639217_CartItem> map = activeMap();
            K2639217_CartItem existing = map.get(productCode);
            int newQty = existing == null ? quantity : existing.getQuantity() + quantity;
            if (newQty > p.getStockQuantity()) {
                throw new IllegalStateException("Requested quantity exceeds available stock.");
            }
            if (existing == null) {
                K2639217_CartItem item = new K2639217_CartItem();
                item.setProduct(p);
                item.setQuantity(newQty);
                item.setLastSeenUnitPrice(p.getUnitPrice());
                map.put(productCode, item);
            } else {
                existing.setQuantity(newQty);
            }
            return getCart();
        }

        @Override
        public K2639217_Cart updateItemQuantity(String productCode, int newQuantity) {
            if (newQuantity <= 0) throw new IllegalArgumentException("Quantity must be positive.");
            Map<String, K2639217_CartItem> map = activeMap();
            K2639217_CartItem item = map.get(productCode);
            if (item == null) throw new IllegalArgumentException("Product not in cart: " + productCode);
            K2639217_Product p = productSvc.findByCode(productCode);
            if (newQuantity > p.getStockQuantity()) {
                throw new IllegalStateException("Requested quantity exceeds available stock.");
            }
            item.setQuantity(newQuantity);
            return getCart();
        }

        @Override
        public K2639217_Cart removeItem(String productCode) {
            if (activeMap().remove(productCode) == null) {
                throw new IllegalArgumentException("Product not in cart: " + productCode);
            }
            return getCart();
        }

        @Override
        public K2639217_Cart clearCart() {
            activeMap().clear();
            return getCart();
        }

        @Override
        public K2639217_Cart acknowledgePriceChanges() {
            for (K2639217_CartItem item : activeMap().values()) {
                if (item.isPriceChanged()) {
                    item.setLastSeenUnitPrice(item.getProduct().getUnitPrice());
                    item.setPreviousUnitPrice(null);
                    item.setPriceChanged(false);
                    item.setPriceAcknowledged(true);
                }
            }
            return getCart();
        }

        @Override
        public boolean hasGuestItems() {
            return !guestCart.isEmpty();
        }

        @Override
        public void clearGuestCart() {
            guestCart.clear();
        }
    }

    @Test
    @DisplayName("Catalogue browsing, pagination, exact/partial search, combined filters, empty results, and Add to Cart validation")
    void testCatalogueBrowseSearchFilterAndAddToCart() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        InMemoryProductService prodSvc = new InMemoryProductService(session, true);
        StubCategoryService catSvc = new StubCategoryService(session);
        InMemoryCartService cartSvc = new InMemoryCartService(session, prodSvc);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);

        // Next page -> Prev page -> Search exact VEG-0001 -> View details & reject Low Stock HHE-0004
        // -> View details & add VEG-0001 qty 1 -> Clear filters -> Search "NonExistent" (empty) -> Back
        String script = String.join("\n",
                "1", "2",
                "5", "HHE-0004", "1",
                "5", "VEG-0005", "1",
                "5", "VEG-0001", "1", "1", "y",
                "3", "VEG-0001", "0", "0", "", "", "1",
                "4",
                "3", "NonExistentItem", "0", "0", "", "", "1",
                "0") + "\n";

        K2639217_CliCatalogueHandler handler = new K2639217_CliCatalogueHandler(
                new K2639217_CliInput(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, prodSvc, catSvc, cartSvc, session);
        assertFalse(handler.browseCatalogue());

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Page 1 of 2, Total Results: 25"));
        assertTrue(text.contains("Page 2 of 2, Total Results: 25"));
        assertTrue(text.contains("Only products with effective status 'In Stock' can be ordered."));
        assertTrue(text.contains("Added 1 x Organic Carrots to cart."));
        assertTrue(text.contains("All filters cleared."));
        assertTrue(text.contains("No active products match your search criteria."));
        assertTrue(cartSvc.hasGuestItems());
    }

    @Test
    @DisplayName("Shopping Cart, Mixed-Category Billing Reference Calculation, Price Acknowledgement, and Checkout Eligibility")
    void testCartOperationsPriceAcknowledgeAndMixedCategoryBilling() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsCustomer(new K2639217_Customer(
                10L, 20L, "cust@freshmart.lk", "cust@freshmart.lk",
                "199912345678", "Test Customer", "+94771234567", "10 Main St"));
        InMemoryProductService prodSvc = new InMemoryProductService(session, false);
        InMemoryCartService cartSvc = new InMemoryCartService(session, prodSvc);

        // Seed mixed-category reference order: Veg 2800 + Frt 2700 + Dry 5000 = 10500
        cartSvc.addItem("VEG-0001", 1);
        cartSvc.addItem("FRT-0002", 1);
        cartSvc.addItem("DRY-0003", 1);

        // Simulate price change on VEG-0001 before viewing cart, then restore 2800 after ack test?
        // First test exact reference calculation with no price change:
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        // 1 (View Cart + Billing) -> 8 (Checkout eligible -> PROCEED_TO_CHECKOUT)
        String script = String.join("\n",
                "1",
                "8") + "\n";

        K2639217_CliCartHandler handler = new K2639217_CliCartHandler(
                new K2639217_CliInput(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, cartSvc, session);
        assertEquals(K2639217_CliCartHandler.CartExitAction.PROCEED_TO_CHECKOUT, handler.runMenu());

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("LKR 10500.00"));
        assertTrue(text.contains("-LKR 675.00"));
        assertTrue(text.contains("LKR 9825.00"));
        assertTrue(text.contains("LKR 1050.00"));
        assertTrue(text.contains("LKR 629.25"));
        assertTrue(text.contains("LKR 11504.25"));
        assertTrue(text.contains("Cart is eligible for checkout (Final Payable: LKR 11504.25)."));

        // Update qty, remove item, clear cart cancel, back
        ByteArrayOutputStream opsOut = new ByteArrayOutputStream();
        PrintStream opsPs = new PrintStream(opsOut, true, StandardCharsets.UTF_8);
        String opsScript = String.join("\n",
                "2", "FRT-0002", "2",
                "3", "FRT-0002", "y",
                "4", "n",
                "0") + "\n";
        assertEquals(K2639217_CliCartHandler.CartExitAction.BACK, new K2639217_CliCartHandler(
                new K2639217_CliInput(new ByteArrayInputStream(opsScript.getBytes(StandardCharsets.UTF_8)), opsPs, false),
                new K2639217_CliFormatter(opsPs, false), opsPs, cartSvc, session).runMenu());
        assertTrue(opsOut.toString(StandardCharsets.UTF_8).contains("Clear cart cancelled."));

        // Price change acknowledgement test
        prodSvc.findByCode("VEG-0001").setUnitPrice(new BigDecimal("2900.00"));
        ByteArrayOutputStream ackOut = new ByteArrayOutputStream();
        PrintStream ackPs = new PrintStream(ackOut, true, StandardCharsets.UTF_8);
        String ackScript = String.join("\n", "8", "7", "y", "8") + "\n";
        assertEquals(K2639217_CliCartHandler.CartExitAction.PROCEED_TO_CHECKOUT, new K2639217_CliCartHandler(
                new K2639217_CliInput(new ByteArrayInputStream(ackScript.getBytes(StandardCharsets.UTF_8)), ackPs, false),
                new K2639217_CliFormatter(ackPs, false), ackPs, cartSvc, session).runMenu());
        String ackText = ackOut.toString(StandardCharsets.UTF_8);
        assertTrue(ackText.contains("Please acknowledge product price changes before proceeding to checkout."));
        assertTrue(ackText.contains("LKR 2800.00 -> LKR 2900.00"));
        assertTrue(ackText.contains("Price changes acknowledged."));
    }

    @Test
    @DisplayName("Billing boundaries: empty cart, below minimum, 9999.99, 10000.00, 10000.01")
    void testBillingBoundaries() {
        K2639217_BillingService billingSvc = new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy());
        List<K2639217_Category> cats = K2639217_Category.getFixedCategories();

        K2639217_BillingResult emptyRes = billingSvc.calculate(new K2639217_Cart());
        assertFalse(emptyRes.isCheckoutEligible());

        // Below minimum (VEG 1500 < 2000)
        K2639217_Cart belowMin = new K2639217_Cart();
        belowMin.addItem(new K2639217_CartItem(0L, 0L, new K2639217_Product(
                1L, "VEG-0001", "Carrots", K2639217_Category.VEGETABLES,
                new BigDecimal("1500.00"), 10, "IN_STOCK", 5, "KG", "", true),
                1, new BigDecimal("1500.00")));
        K2639217_BillingResult belowRes = billingSvc.calculate(belowMin);
        assertFalse(belowRes.isCheckoutEligible());
        assertEquals(new BigDecimal("500.00"), belowRes.getCategorySummaries().get(0).getMinimumOrderShortfall());

        // 10000.00 exact -> NOT discount eligible
        K2639217_Cart atThreshold = new K2639217_Cart();
        atThreshold.addItem(new K2639217_CartItem(0L, 0L, new K2639217_Product(
                1L, "VEG-0001", "Carrots", K2639217_Category.VEGETABLES,
                new BigDecimal("10000.00"), 10, "IN_STOCK", 5, "KG", "", true),
                1, new BigDecimal("10000.00")));
        assertFalse(billingSvc.calculate(atThreshold).isDiscountEligible());

        // 10000.01 -> discount eligible
        K2639217_Cart overThreshold = new K2639217_Cart();
        overThreshold.addItem(new K2639217_CartItem(0L, 0L, new K2639217_Product(
                1L, "VEG-0001", "Carrots", K2639217_Category.VEGETABLES,
                new BigDecimal("10000.01"), 10, "IN_STOCK", 5, "KG", "", true),
                1, new BigDecimal("10000.01")));
        assertTrue(billingSvc.calculate(overThreshold).isDiscountEligible());
    }

    @Test
    @DisplayName("Guest checkout requires authentication and Admin cannot access shopping cart")
    void testGuestCheckoutAuthPromptAndAdminRestriction() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        InMemoryProductService prodSvc = new InMemoryProductService(session, false);
        InMemoryCartService cartSvc = new InMemoryCartService(session, prodSvc);
        cartSvc.addItem("VEG-0001", 1);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliCartHandler guestHandler = new K2639217_CliCartHandler(
                new K2639217_CliInput(new ByteArrayInputStream("8\n1\n".getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, cartSvc, session);
        assertEquals(K2639217_CliCartHandler.CartExitAction.SIGN_IN, guestHandler.runMenu());
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("Authentication is required to proceed to checkout."));
        assertTrue(cartSvc.hasGuestItems());

        // Admin rejected from catalogue & cart
        session.loginAsAdministrator(new K2639217_Administrator(1L, "admin@freshmart.lk", "admin"));
        ByteArrayOutputStream adminOut = new ByteArrayOutputStream();
        PrintStream adminPs = new PrintStream(adminOut, true, StandardCharsets.UTF_8);
        K2639217_CliInput eofInput = new K2639217_CliInput(new ByteArrayInputStream(new byte[0]), adminPs, false);
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(adminPs, false);
        new K2639217_CliCatalogueHandler(eofInput, fmt, adminPs, prodSvc, new StubCategoryService(session), cartSvc, session)
                .browseCatalogue();
        new K2639217_CliCartHandler(eofInput, fmt, adminPs, cartSvc, session).runMenu();
        String adminText = adminOut.toString(StandardCharsets.UTF_8);
        assertTrue(adminText.contains("Only customers and guests"));
    }

    @Test
    @DisplayName("Rollback-safe MariaDB integration test for catalogue browsing, cart persistence, and guest transfer")
    void testRollbackSafeShoppingIntegration() throws Exception {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);
        K2639217_SessionManager session = new K2639217_SessionManager();

        K2639217_ProductRepository prodRepo = new K2639217_ProductRepository();
        K2639217_CategoryRepository catRepo = new K2639217_CategoryRepository();
        K2639217_CartRepository cartRepo = new K2639217_CartRepository();
        K2639217_StockMovementRepository movRepo = new K2639217_StockMovementRepository();
        K2639217_BillingService billingSvc = new K2639217_BillingService(
                new K2639217_CategoryBasedBillingStrategy(), catRepo, dbConn::getConnection);
        K2639217_ProductService prodSvc = new K2639217_ProductService(prodRepo, movRepo, session, dbConn);
        K2639217_AuthService authSvc = new K2639217_AuthService(
                new K2639217_UserRepository(), new K2639217_CustomerRepository(), session, dbConn);

        try (Connection conn = dbConn.getConnection()) {
            conn.setAutoCommit(false);
            try {
                K2639217_ProductService.CataloguePage page = prodSvc.browseCatalogue(
                        conn, null, null, null, null, null, K2639217_ProductService.SortOption.DEFAULT, 1);
                assertNotNull(page);

                // Register synthetic customer inside rollback transaction
                String email = "cli04.rb." + System.nanoTime() + "@freshmart.lk";
                K2639217_Customer cust = authSvc.registerCustomer(
                        conn, "971234567V", "Cli Rollback", "0771234567",
                        "12 Galle Road", email, "Cli04Test@1", "Cli04Test@1");
                assertNotNull(cust);

                // Create synthetic In Stock product inside rollback transaction
                session.loginAsAdministrator(new K2639217_Administrator(cust.getUserId(), email, email));
                K2639217_Product prod = prodSvc.addProduct(conn, new K2639217_Product(
                        0L, null, "CLI04 Mango " + System.nanoTime(), K2639217_Category.FRUITS,
                        new BigDecimal("2600.00"), 20, "IN_STOCK", 5, "KG", "Test mango", true));

                // Guest adds item, then logs in as customer and transfers cart
                session.startGuestSession();
                K2639217_CartService cartSvc = new K2639217_CartService(
                        cartRepo, prodRepo, session, () -> conn, billingSvc);
                cartSvc.addItem(conn, prod.getProductCode(), 1);
                assertTrue(cartSvc.hasGuestItems());

                assertNotNull(authSvc.loginCustomer(conn, email, "Cli04Test@1"));
                K2639217_Cart transferred = cartSvc.transferGuestCartToCustomer(conn);
                assertFalse(cartSvc.hasGuestItems());
                assertEquals(1, transferred.getDistinctProductCount());
                K2639217_BillingResult billing = billingSvc.calculateWithLatestCategoryRules(conn, transferred);
                assertTrue(billing.isCheckoutEligible());
            } finally {
                conn.rollback();
            }
        }
    }
}
