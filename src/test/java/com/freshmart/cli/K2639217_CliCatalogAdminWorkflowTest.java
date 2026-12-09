package com.freshmart.cli;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.service.K2639217_CategoryService;
import com.freshmart.service.K2639217_InventoryService;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.session.K2639217_SessionManager;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CLI03 automated tests for Product Management, Category Management,
 * Inventory Management, Stock Movement History, CSV Export, RBAC,
 * back navigation, EOF handling, and rollback-safe DB integration.
 */
class K2639217_CliCatalogAdminWorkflowTest {

    private static class StubProductService extends K2639217_ProductService {
        private final Map<String, K2639217_Product> store = new LinkedHashMap<>();
        private final K2639217_SessionManager session;
        private int seq = 1;

        StubProductService(K2639217_SessionManager session) {
            super(new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), session);
            this.session = session;
            K2639217_Product p = new K2639217_Product(
                    1L, "VEG-0001", "Organic Carrots", K2639217_Category.VEGETABLES,
                    new BigDecimal("250.00"), 20, "IN_STOCK", 10, "KG", "Fresh carrots", true);
            store.put(p.getProductCode(), p);
        }

        Map<String, K2639217_Product> getStore() {
            return store;
        }

        @Override
        public List<K2639217_Product> listProducts(String categoryCode, String stockStatus,
                                                   String searchTerm, boolean activeOnly) {
            List<K2639217_Product> list = new ArrayList<>();
            for (K2639217_Product p : store.values()) {
                if (activeOnly && !p.isActive()) continue;
                if (categoryCode != null && !p.getCategory().getCodePrefix().equalsIgnoreCase(categoryCode)) continue;
                if (searchTerm != null && !searchTerm.isBlank()) {
                    String q = searchTerm.toLowerCase();
                    if (!p.getProductCode().toLowerCase().equals(q)
                            && !p.getProductName().toLowerCase().contains(q)) continue;
                }
                if (stockStatus != null && !p.computeEffectiveStockStatus().equalsIgnoreCase(stockStatus)) continue;
                list.add(p);
            }
            return list;
        }

        @Override
        public K2639217_Product findByCode(String productCode) {
            return store.get(productCode);
        }

        @Override
        public K2639217_Product addProduct(K2639217_Product product) {
            session.requireAdministrator();
            String code = product.getCategory().getCodePrefix() + "-" + String.format("%04d", ++seq);
            product.setProductId(seq);
            product.setProductCode(code);
            store.put(code, product);
            return product;
        }

        @Override
        public K2639217_Product editProduct(K2639217_Product product) {
            session.requireAdministrator();
            store.put(product.getProductCode(), product);
            return product;
        }

        @Override
        public boolean softDeleteProduct(String productCode) {
            session.requireAdministrator();
            K2639217_Product p = store.get(productCode);
            if (p == null || !p.isActive()) return false;
            p.setActive(false);
            return true;
        }

        @Override
        public boolean restoreProduct(String productCode) {
            session.requireAdministrator();
            K2639217_Product p = store.get(productCode);
            if (p == null || p.isActive()) return false;
            p.setActive(true);
            return true;
        }
    }

    private static class StubCategoryService extends K2639217_CategoryService {
        private final List<K2639217_Category> categories = new ArrayList<>();
        private final K2639217_SessionManager session;

        StubCategoryService(K2639217_SessionManager session) {
            super(new K2639217_CategoryRepository(), session);
            this.session = session;
            categories.add(new K2639217_Category(1L, "VEG", "Vegetables", "Fresh vegetables",
                    new BigDecimal("300.00"), new BigDecimal("2000.00"), new BigDecimal("5.00"), new BigDecimal("5.00")));
            categories.add(new K2639217_Category(2L, "FRT", "Fruits", "Fresh fruits",
                    new BigDecimal("350.00"), new BigDecimal("2500.00"), new BigDecimal("5.00"), new BigDecimal("5.00")));
            categories.add(new K2639217_Category(3L, "DRY", "Dairy", "Dairy products",
                    new BigDecimal("400.00"), new BigDecimal("3000.00"), new BigDecimal("8.00"), new BigDecimal("8.00")));
            categories.add(new K2639217_Category(4L, "HHE", "Household Essentials", "Household items",
                    new BigDecimal("500.00"), new BigDecimal("4000.00"), new BigDecimal("10.00"), new BigDecimal("10.00")));
        }

        @Override
        public List<K2639217_Category> listCategories() {
            return new ArrayList<>(categories);
        }

        @Override
        public boolean updateCategoryRules(String codePrefix, String newDescription,
                                           BigDecimal newMinimumOrder, BigDecimal newDeliveryFee,
                                           BigDecimal newDiscount, BigDecimal newTax) {
            session.requireAdministrator();
            for (K2639217_Category c : categories) {
                if (c.getCodePrefix().equalsIgnoreCase(codePrefix)) {
                    c.setDescription(newDescription);
                    c.setMinimumOrderValue(newMinimumOrder);
                    c.setDeliveryFee(newDeliveryFee);
                    c.setDiscountPercentage(newDiscount);
                    c.setTaxPercentage(newTax);
                    return true;
                }
            }
            return false;
        }
    }

    private static class StubInventoryService extends K2639217_InventoryService {
        private final Map<String, K2639217_Product> store;
        private final List<K2639217_StockMovement> movements = new ArrayList<>();
        private final K2639217_SessionManager session;
        private long movSeq = 1L;

        StubInventoryService(Map<String, K2639217_Product> store, K2639217_SessionManager session) {
            super(new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), session);
            this.store = store;
            this.session = session;
            movements.add(new K2639217_StockMovement(
                    movSeq++, 1L, "VEG-0001", "Organic Carrots", "VEG",
                    K2639217_StockMovement.MovementType.INITIAL_STOCK,
                    0, 20, 20, "=SUM(A1:A2) Initial", "admin_cli",
                    LocalDateTime.of(2026, 12, 9, 10, 0), null));
        }

        @Override
        public K2639217_Product findProductByCode(String productCode) {
            session.requireAdministrator();
            return store.get(productCode);
        }

        @Override
        public boolean stockIn(String productCode, int quantity, String reason) {
            session.requireAdministrator();
            K2639217_Product p = store.get(productCode);
            if (p == null) return false;
            if ((long) p.getStockQuantity() + quantity > Integer.MAX_VALUE) {
                throw new IllegalArgumentException("Stock quantity exceeds maximum integer limit.");
            }
            int prev = p.getStockQuantity();
            p.setStockQuantity(prev + quantity);
            movements.add(new K2639217_StockMovement(
                    movSeq++, p.getProductId(), productCode, p.getProductName(),
                    p.getCategory().getCodePrefix(), K2639217_StockMovement.MovementType.STOCK_IN,
                    prev, quantity, p.getStockQuantity(), reason, session.getActorIdentifier(),
                    LocalDateTime.now(), null));
            return true;
        }

        @Override
        public boolean stockOut(String productCode, int quantity, String reason) {
            session.requireAdministrator();
            K2639217_Product p = store.get(productCode);
            if (p == null) return false;
            if (quantity > p.getStockQuantity()) {
                throw new IllegalStateException("Insufficient stock available for Stock Out.");
            }
            int prev = p.getStockQuantity();
            p.setStockQuantity(prev - quantity);
            movements.add(new K2639217_StockMovement(
                    movSeq++, p.getProductId(), productCode, p.getProductName(),
                    p.getCategory().getCodePrefix(), K2639217_StockMovement.MovementType.STOCK_OUT,
                    prev, -quantity, p.getStockQuantity(), reason, session.getActorIdentifier(),
                    LocalDateTime.now(), null));
            return true;
        }

        @Override
        public boolean adjustStock(String productCode, int newQuantity, String reason) {
            session.requireAdministrator();
            K2639217_Product p = store.get(productCode);
            if (p == null) return false;
            int prev = p.getStockQuantity();
            if (newQuantity == prev) {
                throw new IllegalArgumentException("New quantity matches existing stock quantity.");
            }
            p.setStockQuantity(newQuantity);
            movements.add(new K2639217_StockMovement(
                    movSeq++, p.getProductId(), productCode, p.getProductName(),
                    p.getCategory().getCodePrefix(), K2639217_StockMovement.MovementType.ADJUSTMENT,
                    prev, newQuantity - prev, newQuantity, reason, session.getActorIdentifier(),
                    LocalDateTime.now(), null));
            return true;
        }

        @Override
        public boolean updateThreshold(String productCode, int newThreshold) {
            session.requireAdministrator();
            K2639217_Product p = store.get(productCode);
            if (p == null) return false;
            p.setLowStockThreshold(newThreshold);
            return true;
        }

        @Override
        public boolean setManualStockStatusOverride(String productCode, String overrideStatus) {
            session.requireAdministrator();
            K2639217_Product p = store.get(productCode);
            if (p == null) return false;
            p.setManualStockStatusOverride(overrideStatus);
            return true;
        }

        @Override
        public boolean resetStockStatus(String productCode) {
            session.requireAdministrator();
            K2639217_Product p = store.get(productCode);
            if (p == null) return false;
            p.setManualStockStatusOverride(null);
            return true;
        }

        @Override
        public List<K2639217_StockMovement> getMovementHistory(long productId, String categoryCode,
                                                               String movementType, LocalDateTime fromDate,
                                                               LocalDateTime toDate) {
            session.requireAdministrator();
            List<K2639217_StockMovement> out = new ArrayList<>();
            for (K2639217_StockMovement m : movements) {
                if (productId > 0 && m.getProductId() != productId) continue;
                if (movementType != null && !m.getMovementType().name().equalsIgnoreCase(movementType)) continue;
                out.add(m);
            }
            return out;
        }
    }

    private K2639217_SessionManager adminSession() {
        K2639217_SessionManager session = new K2639217_SessionManager();
        session.loginAsAdministrator(new K2639217_Administrator(1L, "admin@freshmart.lk", "admin_cli"));
        return session;
    }

    @Test
    @DisplayName("Product Management: list, search, add validation/cancel/create, update immutable code, remove & restore")
    void testProductManagementCliWorkflows() {
        K2639217_SessionManager session = adminSession();
        StubProductService prodSvc = new StubProductService(session);
        StubCategoryService catSvc = new StubCategoryService(session);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);

        // 1 -> active only (y)
        // 2 -> search "Carrots", all cat (0), all status (0), active only (y)
        // 3 -> Add: "Fresh Apples", Fruit (2), bad price 0.00 -> 450.00, stock 15, threshold 5, PIECE (2), desc, cancel 'n'
        // 3 -> Add: "Fresh Apples", Fruit (2), 450.00, stock 15, threshold 5, PIECE (2), "Crisp apples", confirm 'y'
        // 4 -> Update FRT-0002: new name "Red Apples", keep cat 'n', keep price '', keep thresh '', keep unit 'n', desc '', confirm 'y'
        // 5 -> Remove FRT-0002 -> confirm 'y'
        // 6 -> Restore FRT-0002 -> confirm 'y'
        // 0 -> Back
        String script = String.join("\n",
                "1", "y",
                "2", "Carrots", "0", "0", "y",
                "3", "Fresh Apples", "2", "0.00", "450.00", "15", "5", "2", "Crisp", "n",
                "3", "Fresh Apples", "2", "450.00", "15", "5", "2", "Crisp apples", "y",
                "4", "FRT-0002", "Red Apples", "n", "", "", "n", "", "y",
                "5", "FRT-0002", "y",
                "6", "FRT-0002", "y",
                "0") + "\n";

        K2639217_CliProductHandler handler = new K2639217_CliProductHandler(
                new K2639217_CliInput(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, prodSvc, catSvc, session);
        handler.runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("VEG-0001"));
        assertTrue(text.contains("Amount must be greater than 0.00."));
        assertTrue(text.contains("Product creation cancelled."));
        assertTrue(text.contains("Product created with generated code: FRT-0002"));
        assertTrue(text.contains("Immutable Code:      FRT-0002"));
        assertTrue(text.contains("Product FRT-0002 updated successfully."));
        assertTrue(text.contains("Product FRT-0002 has been removed (soft-deleted)."));
        assertTrue(text.contains("Product FRT-0002 has been restored."));
    }

    @Test
    @DisplayName("Category Management (Read-Only): view all, view details, rejects editing, preserves Table 1 rates")
    void testCategoryManagementCliWorkflows() {
        K2639217_SessionManager session = adminSession();
        StubCategoryService catSvc = new StubCategoryService(session);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);

        // 1 -> View All
        // 2 -> View Details (1 = VEG)
        // 3 -> Invalid option (read-only menu [0-2])
        // 0 -> Back
        String script = String.join("\n",
                "1",
                "2", "1",
                "3",
                "0") + "\n";

        K2639217_CliCategoryHandler handler = new K2639217_CliCategoryHandler(
                new K2639217_CliInput(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, catSvc, session);
        handler.runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Vegetables"));
        assertTrue(text.contains("Fruits"));
        assertTrue(text.contains("Dairy"));
        assertTrue(text.contains("Household Essentials"));
        assertTrue(text.contains("Category rates are fixed per FreshMart policy and cannot be modified."));
        assertFalse(text.contains("[3] Update Category Rules"));
        assertTrue(text.contains("Select an option [0-2]:"));
        assertEquals(new BigDecimal("2000.00"), catSvc.listCategories().get(0).getMinimumOrderValue());
        assertEquals(new BigDecimal("300.00"), catSvc.listCategories().get(0).getDeliveryFee());
        assertEquals(new BigDecimal("5.00"), catSvc.listCategories().get(0).getDiscountPercentage());
        assertEquals(new BigDecimal("5.00"), catSvc.listCategories().get(0).getTaxPercentage());
    }

    @Test
    @DisplayName("Inventory Management: stock in/out/adjustment, overflow & insufficient stock, threshold, override & reset, history & CSV export")
    void testInventoryAndCsvCliWorkflows(@TempDir Path tempDir) throws Exception {
        K2639217_SessionManager session = adminSession();
        StubProductService prodSvc = new StubProductService(session);
        StubCategoryService catSvc = new StubCategoryService(session);
        StubInventoryService invSvc = new StubInventoryService(prodSvc.getStore(), session);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);

        Path csvFile = tempDir.resolve("movements.csv");
        String script = String.join("\n",
                "1", "1",
                "2", "VEG-0001", "2147483647", "Overflow test", "y",
                "2", "VEG-0001", "5", "Restock", "y",
                "3", "VEG-0001", "100", "Too much", "y",
                "3", "VEG-0001", "3", "Damaged", "y",
                "4", "VEG-0001", "12", "Cycle count", "y",
                "5", "VEG-0001", "15", "y",
                "6", "VEG-0001", "2", "y",
                "7", "VEG-0001", "y",
                "8", "VEG-0001", "0", "", "",
                "9", "", "0", "", "", csvFile.toString(),
                "0") + "\n";

        K2639217_CliInventoryHandler handler = new K2639217_CliInventoryHandler(
                new K2639217_CliInput(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, invSvc, prodSvc, catSvc, session);
        handler.runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Stock quantity exceeds maximum integer limit."));
        assertTrue(text.contains("Stock In completed."));
        assertTrue(text.contains("Insufficient stock available for Stock Out."));
        assertTrue(text.contains("Stock Out completed."));
        assertTrue(text.contains("Stock Adjustment completed."));
        assertTrue(text.contains("Low stock threshold updated."));
        assertTrue(text.contains("Manual stock status override applied."));
        assertTrue(text.contains("Manual stock status override reset."));
        assertTrue(text.contains("STOCK MOVEMENT HISTORY"));
        assertTrue(text.contains("Exported 4 movements to:"));

        assertTrue(Files.exists(csvFile));
        String csvContent = Files.readString(csvFile, StandardCharsets.UTF_8);
        assertTrue(csvContent.contains("\"'=SUM(A1:A2) Initial\""));
        assertTrue(csvContent.contains("\"-3\""));
    }

    @Test
    @DisplayName("Inventory by Category: all categories, 4 category filters, empty category, invalid choice, back, pagination")
    void testInventoryByCategoryFilteringAndPagination() {
        K2639217_SessionManager session = adminSession();
        StubProductService prodSvc = new StubProductService(session);
        // Add 22 Vegetables products to verify pagination (20 per page) and keep Dairy empty
        for (int i = 10; i <= 31; i++) {
            K2639217_Product extra = new K2639217_Product(
                    (long) i, "VEG00" + i, "Vegetable Item " + i, K2639217_Category.VEGETABLES,
                    new BigDecimal("120.00"), 25, "IN_STOCK", 10, "KG", "Batch", true);
            prodSvc.getStore().put(extra.getProductCode(), extra);
        }
        K2639217_Product frt = new K2639217_Product(
                41L, "FRT0041", "Fresh Mango", K2639217_Category.FRUITS,
                new BigDecimal("350.00"), 12, "IN_STOCK", 5, "KG", "Fruits", true);
        prodSvc.getStore().put(frt.getProductCode(), frt);
        K2639217_Product hhe = new K2639217_Product(
                40L, "HHE0040", "Dish Soap", K2639217_Category.HOUSEHOLD_ESSENTIALS,
                new BigDecimal("450.00"), 15, "IN_STOCK", 5, "BOTTLE", "Household", true);
        prodSvc.getStore().put(hhe.getProductCode(), hhe);

        StubCategoryService catSvc = new StubCategoryService(session);
        StubInventoryService invSvc = new StubInventoryService(prodSvc.getStore(), session);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);

        String script = String.join("\n",
                "1", "1", "0",          // All Categories -> Done Viewing
                "1", "2", "1", "2", "0", // Vegetables -> Next Page -> Prev Page -> Done Viewing
                "1", "3",                // Fruits
                "1", "4",                // Dairy (empty)
                "1", "5",                // Household Essentials
                "1", "99", "0",          // Invalid choice -> Back
                "0") + "\n";

        K2639217_CliInventoryHandler handler = new K2639217_CliInventoryHandler(
                new K2639217_CliInput(new ByteArrayInputStream(script.getBytes(StandardCharsets.UTF_8)), ps, false),
                new K2639217_CliFormatter(ps, false), ps, invSvc, prodSvc, catSvc, session);
        handler.runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("VIEW INVENTORY BY CATEGORY"));
        assertTrue(text.contains("CURRENT INVENTORY STATUS - ALL CATEGORIES"));
        assertTrue(text.contains("CURRENT INVENTORY STATUS - VEGETABLES (Page 1 of 2, Total: 23)"));
        assertTrue(text.contains("CURRENT INVENTORY STATUS - VEGETABLES (Page 2 of 2, Total: 23)"));
        assertTrue(text.contains("CURRENT INVENTORY STATUS - FRUITS"));
        assertTrue(text.contains("No active inventory products found for the selected category."));
        assertTrue(text.contains("Dish Soap"));
        assertTrue(text.contains("Household Essentials"));
        assertTrue(text.contains("| Code"));
        assertTrue(text.contains("| Category"));
        assertTrue(text.contains("Please enter a number between 0 and 5."));
    }

    @Test
    @DisplayName("RBAC rejects non-administrator access and handles back navigation and EOF safely")
    void testUnauthorizedAccessBackAndEof() {
        K2639217_SessionManager guestSession = new K2639217_SessionManager();
        StubProductService prodSvc = new StubProductService(guestSession);
        StubCategoryService catSvc = new StubCategoryService(guestSession);
        StubInventoryService invSvc = new StubInventoryService(prodSvc.getStore(), guestSession);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
        K2639217_CliInput eofInput = new K2639217_CliInput(new ByteArrayInputStream(new byte[0]), ps, false);
        K2639217_CliFormatter fmt = new K2639217_CliFormatter(ps, false);

        new K2639217_CliProductHandler(eofInput, fmt, ps, prodSvc, catSvc, guestSession).runMenu();
        new K2639217_CliCategoryHandler(eofInput, fmt, ps, catSvc, guestSession).runMenu();
        new K2639217_CliInventoryHandler(eofInput, fmt, ps, invSvc, prodSvc, catSvc, guestSession).runMenu();

        String text = out.toString(StandardCharsets.UTF_8);
        assertTrue(text.contains("Administrator authorization is required."));
    }

    @Test
    @DisplayName("CSV export escaping neutralizes spreadsheet formula injection and escapes quotes")
    void testCsvEscapingAndFormulaProtection() {
        assertEquals("\"'=SUM(A1:A2)\"", K2639217_CliInventoryHandler.escapeCsvText("=SUM(A1:A2)"));
        assertEquals("\"'+1+1\"", K2639217_CliInventoryHandler.escapeCsvText("+1+1"));
        assertEquals("\"'-cmd\"", K2639217_CliInventoryHandler.escapeCsvText("-cmd"));
        assertEquals("\"'@SUM\"", K2639217_CliInventoryHandler.escapeCsvText("@SUM"));
        assertEquals("\"Fresh \"\"Organic\"\" Carrot\"",
                K2639217_CliInventoryHandler.escapeCsvText("Fresh \"Organic\" Carrot"));
        assertEquals("\"\"", K2639217_CliInventoryHandler.escapeCsvText(null));
    }

    @Test
    @DisplayName("Rollback-safe MariaDB integration check for Product, Category, and Inventory services")
    void testRollbackSafeCatalogAndInventoryIntegration() throws Exception {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);
        K2639217_SessionManager session = adminSession();

        K2639217_ProductRepository prodRepo = new K2639217_ProductRepository();
        K2639217_StockMovementRepository movRepo = new K2639217_StockMovementRepository();
        K2639217_ProductService prodSvc = new K2639217_ProductService(prodRepo, movRepo, session, dbConn);
        K2639217_CategoryService catSvc = new K2639217_CategoryService(new K2639217_CategoryRepository(), session);
        K2639217_InventoryService invSvc = new K2639217_InventoryService(prodRepo, movRepo, session, dbConn);

        try (Connection conn = dbConn.getConnection()) {
            conn.setAutoCommit(false);
            try {
                long adminId;
                try (java.sql.PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, 'ADMIN')",
                        java.sql.Statement.RETURN_GENERATED_KEYS)) {
                    String uname = "cli03_rb_admin_" + System.nanoTime();
                    ps.setString(1, uname);
                    ps.setString(2, uname + "@freshmart.lk");
                    ps.setString(3, "$2a$12$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234");
                    ps.executeUpdate();
                    try (java.sql.ResultSet rs = ps.getGeneratedKeys()) {
                        assertTrue(rs.next());
                        adminId = rs.getLong(1);
                    }
                    session.loginAsAdministrator(new K2639217_Administrator(adminId, uname + "@freshmart.lk", uname));
                }
                List<K2639217_Category> categories = catSvc.listCategories(conn);
                assertEquals(4, categories.size());

                K2639217_Product draft = new K2639217_Product(
                        0L, null, "CLI03 Rollback Tomato " + System.nanoTime(), K2639217_Category.VEGETABLES,
                        new BigDecimal("180.00"), 15, "IN_STOCK", 10, "KG", "Synthetic rollback test", true);
                K2639217_Product created = prodSvc.addProduct(conn, draft);
                assertNotNull(created.getProductCode());

                assertTrue(invSvc.stockIn(conn, created.getProductCode(), 5, "Rollback stock in"));
                assertTrue(invSvc.setManualStockStatusOverride(conn, created.getProductCode(), "Low Stock"));
                assertTrue(invSvc.resetStockStatus(conn, created.getProductCode()));
            } finally {
                conn.rollback();
            }
        }
    }
}
