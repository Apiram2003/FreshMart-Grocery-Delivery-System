package com.freshmart.service;

import static org.junit.jupiter.api.Assertions.*;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AG03.2 ProductService & CategoryService Recovery Tests")
class K2639217_ProductAndCategoryServiceTest {

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_ProductRepository productRepo;
    private K2639217_StockMovementRepository movementRepo;
    private K2639217_CategoryRepository categoryRepo;
    private K2639217_ProductService productService;
    private K2639217_CategoryService categoryService;

    @BeforeEach
    void setUp() throws SQLException {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        connection = new K2639217_DatabaseConnection(config).getConnection();
        connection.setAutoCommit(false);

        sessionManager = new K2639217_SessionManager();
        long adminId;
        try (java.sql.PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO users (username, email, password_hash, role) VALUES (?, ?, ?, 'ADMIN')",
                java.sql.Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, "ag032_prod_admin");
            ps.setString(2, "ag032.prod.admin@example.com");
            ps.setString(3, "$2a$12$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234");
            ps.executeUpdate();
            try (java.sql.ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                adminId = rs.getLong(1);
            }
        }
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, "ag032.prod.admin@example.com", "ag032_prod_admin"));

        productRepo = new K2639217_ProductRepository();
        movementRepo = new K2639217_StockMovementRepository();
        categoryRepo = new K2639217_CategoryRepository();
        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager);
        categoryService = new K2639217_CategoryService(categoryRepo, sessionManager);
    }

    @AfterEach
    void tearDown() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            try {
                connection.rollback();
            } finally {
                connection.close();
            }
        }
    }

    @Test
    @DisplayName("Product creation records INITIAL_STOCK movement and generates code")
    void testAddProductWithInitialStock() throws SQLException {
        K2639217_Product product = new K2639217_Product();
        product.setProductName("AG032 Test Broccoli");
        product.setCategory(K2639217_Category.VEGETABLES);
        product.setUnitPrice(new BigDecimal("450.50"));
        product.setStockQuantity(20);
        product.setLowStockThreshold(10);
        product.setUnitOfMeasure("KG");

        K2639217_Product created = productService.addProduct(connection, product);
        assertNotNull(created);
        assertTrue(created.getProductId() > 0);
        assertTrue(created.getProductCode().startsWith("VEG"));

        List<K2639217_StockMovement> movements = movementRepo.findMovementsByProduct(connection, created.getProductId());
        assertEquals(1, movements.size());
        assertEquals(K2639217_StockMovement.MovementType.INITIAL_STOCK, movements.get(0).getMovementType());
        assertEquals(0, movements.get(0).getPreviousQuantity());
        assertEquals(20, movements.get(0).getNewQuantity());
    }

    @Test
    @DisplayName("Product rejects invalid price, precision > 2 decimals, and duplicate name")
    void testProductValidationAndDuplicates() throws SQLException {
        K2639217_Product badPrecision = new K2639217_Product();
        badPrecision.setProductName("AG032 Bad Precision");
        badPrecision.setCategory(K2639217_Category.FRUITS);
        badPrecision.setUnitPrice(new BigDecimal("100.123"));
        badPrecision.setUnitOfMeasure("KG");
        assertThrows(IllegalArgumentException.class, () -> productService.addProduct(connection, badPrecision));

        K2639217_Product zeroPrice = new K2639217_Product();
        zeroPrice.setProductName("AG032 Zero Price");
        zeroPrice.setCategory(K2639217_Category.FRUITS);
        zeroPrice.setUnitPrice(new BigDecimal("0.00"));
        zeroPrice.setUnitOfMeasure("KG");
        assertThrows(IllegalArgumentException.class, () -> productService.addProduct(connection, zeroPrice));

        K2639217_Product valid = new K2639217_Product();
        valid.setProductCode("FRT9801");
        valid.setProductName("AG032 Mango");
        valid.setCategory(K2639217_Category.FRUITS);
        valid.setUnitPrice(new BigDecimal("250.00"));
        valid.setStockQuantity(0);
        valid.setUnitOfMeasure("KG");
        assertNotNull(productService.addProduct(connection, valid));

        K2639217_Product dup = new K2639217_Product();
        dup.setProductCode("FRT9802");
        dup.setProductName("ag032 mango");
        dup.setCategory(K2639217_Category.FRUITS);
        dup.setUnitPrice(new BigDecimal("260.00"));
        dup.setUnitOfMeasure("KG");
        assertThrows(IllegalArgumentException.class, () -> productService.addProduct(connection, dup));
    }

    @Test
    @DisplayName("Unauthorized customer/guest cannot modify products or categories")
    void testUnauthorizedProductAndCategoryAccess() {
        sessionManager.loginAsCustomer(new K2639217_Customer(2L, 3L, "c@e.com", "c@e.com",
                "200012345678", "Cust", "+94771234567", "Colombo"));

        K2639217_Product p = new K2639217_Product();
        p.setProductName("Blocked Item");
        p.setCategory(K2639217_Category.DAIRY);
        p.setUnitPrice(new BigDecimal("100.00"));
        p.setUnitOfMeasure("LITRE");

        assertThrows(SecurityException.class, () -> productService.addProduct(connection, p));
        assertThrows(SecurityException.class, () -> productService.softDeleteProduct(connection, "DRY0001"));
        assertThrows(SecurityException.class, () -> categoryService.updateMinimumOrder(
                connection, "DRY", new BigDecimal("3500.00")));
    }

    @Test
    @DisplayName("CategoryService validates rules and updates inside rollback-safe transaction")
    void testCategoryRuleUpdatesAndValidation() throws SQLException {
        assertThrows(IllegalArgumentException.class,
                () -> categoryService.updateMinimumOrder(connection, "VEG", BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> categoryService.updateDiscount(connection, "VEG", new BigDecimal("105.00")));
        assertThrows(IllegalArgumentException.class,
                () -> categoryService.updateTax(connection, "VEG", new BigDecimal("5.123")));

        assertTrue(categoryService.updateMinimumOrder(connection, "VEG", new BigDecimal("2200.00")));
        assertEquals(new BigDecimal("2200.00"),
                categoryService.getCategoryByPrefix(connection, "VEG").getMinimumOrderValue());
    }

    @Test
    @DisplayName("Product edit preserves immutable code and stock, soft-delete/restore, and search filters")
    void testProductEditSoftDeleteRestoreAndFilters() throws SQLException {
        K2639217_Product p = new K2639217_Product();
        p.setProductCode("VEG9805");
        p.setProductName("AG034 Spinach");
        p.setCategory(K2639217_Category.VEGETABLES);
        p.setUnitPrice(new BigDecimal("180.00"));
        p.setStockQuantity(15);
        p.setLowStockThreshold(10);
        p.setUnitOfMeasure("KG");
        K2639217_Product created = productService.addProduct(connection, p);
        assertNotNull(created);

        // Edit metadata & category; stock_quantity must NOT be overwritten
        created.setProductName("AG034 Baby Spinach");
        created.setCategory(K2639217_Category.FRUITS);
        created.setUnitPrice(new BigDecimal("200.00"));
        created.setStockQuantity(999);
        K2639217_Product edited = productService.editProduct(connection, created);
        assertEquals("VEG9805", edited.getProductCode());
        assertEquals("AG034 Baby Spinach", edited.getProductName());
        assertEquals(15, edited.getStockQuantity());

        // Search by exact code and partial name
        assertEquals(1, productService.listProducts(connection, null, null, "VEG9805", true).size());
        assertEquals(1, productService.listProducts(connection, "FRT", "In Stock", "Spinach", true).size());

        // Soft delete and restore
        assertTrue(productService.softDeleteProduct(connection, "VEG9805"));
        assertEquals(0, productService.listProducts(connection, null, null, "VEG9805", true).size());
        assertEquals(1, productService.listProducts(connection, null, null, "VEG9805", false).size());
        assertTrue(productService.restoreProduct(connection, "VEG9805"));
        assertEquals(1, productService.listProducts(connection, null, null, "VEG9805", true).size());
    }

    @Test
    @DisplayName("Category seeded values match assignment rates")
    void testOriginalCategorySeedValues() throws SQLException {
        List<K2639217_Category> all = categoryService.listCategories(connection);
        assertEquals(4, all.size());
        assertEquals(new BigDecimal("2000.00"), categoryService.getCategoryByPrefix(connection, "VEG").getMinimumOrderValue());
        assertEquals(new BigDecimal("350.00"), categoryService.getCategoryByPrefix(connection, "FRT").getDeliveryFee());
        assertEquals(new BigDecimal("8.00"), categoryService.getCategoryByPrefix(connection, "DRY").getDiscountPercentage());
        assertEquals(new BigDecimal("10.00"), categoryService.getCategoryByPrefix(connection, "HHE").getTaxPercentage());
    }
}
