package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AG04 Product Browsing, Search, Filter, Sort & Pagination Tests")
class K2639217_ProductBrowsingTest {

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_ProductService productService;
    private String runTag;

    @BeforeEach
    void setUp() throws SQLException {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        connection = new K2639217_DatabaseConnection(config).getConnection();
        connection.setAutoCommit(false);

        sessionManager = new K2639217_SessionManager();
        long adminId;
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO users (role, username, password_hash) VALUES ('ADMIN', ?, 'hash')",
                Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, "adm_b_" + UUID.randomUUID().toString().substring(0, 8));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                adminId = rs.getLong(1);
            }
        }
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_browse"));

        K2639217_ProductRepository productRepo = new K2639217_ProductRepository();
        K2639217_StockMovementRepository movementRepo = new K2639217_StockMovementRepository();
        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager,
                new K2639217_DatabaseConnection(config));
        runTag = "BRW" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    @AfterEach
    void tearDown() throws SQLException {
        sessionManager.logout();
        if (connection != null) {
            try {
                connection.rollback();
            } finally {
                connection.close();
            }
        }
    }

    private K2639217_Product createProduct(String name, K2639217_Category cat,
                                           String price, int stock, int threshold) throws SQLException {
        K2639217_Product p = new K2639217_Product();
        p.setProductName(runTag + " " + name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(stock);
        p.setLowStockThreshold(threshold);
        p.setUnitOfMeasure("KG");
        p.setDescription("Synthetic browsing test item");
        return productService.addProduct(connection, p);
    }

    @Test
    @DisplayName("Active products visible and soft-deleted products excluded")
    void testActiveVisibleSoftDeletedExcluded() throws SQLException {
        K2639217_Product active = createProduct("Active Carrot", K2639217_Category.VEGETABLES, "250.00", 25, 10);
        K2639217_Product deleted = createProduct("Deleted Spinach", K2639217_Category.VEGETABLES, "180.00", 20, 10);
        productService.softDeleteProduct(connection, deleted.getProductCode());

        sessionManager.startGuestSession();
        K2639217_ProductService.CataloguePage page = productService.browseCatalogue(
                connection, runTag, null, null, null, null,
                K2639217_ProductService.SortOption.DEFAULT, 1);

        List<String> codes = new ArrayList<>();
        for (K2639217_Product item : page.getItems()) {
            codes.add(item.getProductCode());
        }
        assertTrue(codes.contains(active.getProductCode()));
        assertFalse(codes.contains(deleted.getProductCode()));
    }

    @Test
    @DisplayName("Partial name search and exact product code HashMap lookup")
    void testPartialNameAndExactCodeSearch() throws SQLException {
        K2639217_Product p1 = createProduct("Organic Tomato", K2639217_Category.VEGETABLES, "320.00", 30, 10);
        createProduct("Sweet Mango", K2639217_Category.FRUITS, "450.00", 30, 10);

        sessionManager.startGuestSession();
        K2639217_ProductService.CataloguePage namePage = productService.browseCatalogue(
                connection, runTag + " organic", null, null, null, null,
                K2639217_ProductService.SortOption.NAME_ASC, 1);
        assertEquals(1, namePage.getTotalItems());
        assertEquals(p1.getProductCode(), namePage.getItems().get(0).getProductCode());

        K2639217_ProductService.CataloguePage codePage = productService.browseCatalogue(
                connection, p1.getProductCode().toLowerCase(), null, null, null, null,
                K2639217_ProductService.SortOption.DEFAULT, 1);
        assertEquals(1, codePage.getTotalItems());
        assertEquals(p1.getProductCode(), codePage.getItems().get(0).getProductCode());
    }

    @Test
    @DisplayName("Combined category, stock status, and price range filtering")
    void testCombinedFiltersAndPriceRange() throws SQLException {
        K2639217_Product match = createProduct("Cheddar Cheese", K2639217_Category.DAIRY, "850.00", 25, 10);
        createProduct("Low Stock Milk", K2639217_Category.DAIRY, "750.00", 5, 10);
        createProduct("Expensive Butter", K2639217_Category.DAIRY, "1500.00", 25, 10);
        createProduct("Green Beans", K2639217_Category.VEGETABLES, "750.00", 25, 10);

        sessionManager.startGuestSession();
        K2639217_ProductService.CataloguePage page = productService.browseCatalogue(
                connection, runTag, "DRY", "In Stock",
                new BigDecimal("500.00"), new BigDecimal("1000.00"),
                K2639217_ProductService.SortOption.DEFAULT, 1);

        assertEquals(1, page.getTotalItems());
        assertEquals(match.getProductCode(), page.getItems().get(0).getProductCode());
    }

    @Test
    @DisplayName("Sorting by name, price, and stock quantity")
    void testSortingOptions() throws SQLException {
        createProduct("Alpha Apple", K2639217_Category.FRUITS, "300.00", 15, 5);
        createProduct("Zebra Zucchini", K2639217_Category.VEGETABLES, "100.00", 50, 5);
        createProduct("Mango", K2639217_Category.FRUITS, "500.00", 30, 5);

        sessionManager.startGuestSession();
        List<K2639217_Product> priceAsc = productService.browseCatalogue(
                connection, runTag, null, null, null, null,
                K2639217_ProductService.SortOption.PRICE_ASC, 1).getItems();
        assertEquals(new BigDecimal("100.00"), priceAsc.get(0).getUnitPrice());
        assertEquals(new BigDecimal("500.00"), priceAsc.get(2).getUnitPrice());

        List<K2639217_Product> nameDesc = productService.browseCatalogue(
                connection, runTag, null, null, null, null,
                K2639217_ProductService.SortOption.NAME_DESC, 1).getItems();
        assertTrue(nameDesc.get(0).getProductName().endsWith("Zebra Zucchini"));
        assertTrue(nameDesc.get(2).getProductName().endsWith("Alpha Apple"));

        List<K2639217_Product> stockDesc = productService.browseCatalogue(
                connection, runTag, null, null, null, null,
                K2639217_ProductService.SortOption.STOCK_QTY_DESC, 1).getItems();
        assertEquals(50, stockDesc.get(0).getStockQuantity());
        assertEquals(15, stockDesc.get(2).getStockQuantity());
    }

    @Test
    @DisplayName("Pagination boundaries at 20 products per page and empty search results")
    void testPaginationAndEmptyResults() throws SQLException {
        for (int i = 1; i <= 25; i++) {
            createProduct("Item " + String.format("%02d", i),
                    K2639217_Category.HOUSEHOLD_ESSENTIALS, "120.00", 20, 5);
        }

        sessionManager.startGuestSession();
        K2639217_ProductService.CataloguePage page1 = productService.browseCatalogue(
                connection, runTag, null, null, null, null,
                K2639217_ProductService.SortOption.NAME_ASC, 1);
        assertEquals(25, page1.getTotalItems());
        assertEquals(2, page1.getTotalPages());
        assertEquals(20, page1.getItems().size());

        K2639217_ProductService.CataloguePage page2 = productService.browseCatalogue(
                connection, runTag, null, null, null, null,
                K2639217_ProductService.SortOption.NAME_ASC, 2);
        assertEquals(2, page2.getCurrentPage());
        assertEquals(5, page2.getItems().size());

        K2639217_ProductService.CataloguePage empty = productService.browseCatalogue(
                connection, "NON_EXISTENT_" + runTag, null, null, null, null,
                K2639217_ProductService.SortOption.DEFAULT, 1);
        assertEquals(0, empty.getTotalItems());
        assertEquals(1, empty.getTotalPages());
        assertTrue(empty.getItems().isEmpty());
    }
}
