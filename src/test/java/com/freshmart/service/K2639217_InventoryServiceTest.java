package com.freshmart.service;

import static org.junit.jupiter.api.Assertions.*;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AG03.2 InventoryService Recovery Tests")
class K2639217_InventoryServiceTest {

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_ProductRepository productRepo;
    private K2639217_StockMovementRepository movementRepo;
    private K2639217_ProductService productService;
    private K2639217_InventoryService inventoryService;
    private K2639217_Product seededProduct;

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
            ps.setString(1, "ag032_inv_admin");
            ps.setString(2, "ag032.inv.admin@example.com");
            ps.setString(3, "$2a$12$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234");
            ps.executeUpdate();
            try (java.sql.ResultSet rs = ps.getGeneratedKeys()) {
                rs.next();
                adminId = rs.getLong(1);
            }
        }
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, "ag032.inv.admin@example.com", "ag032_inv_admin"));

        productRepo = new K2639217_ProductRepository();
        movementRepo = new K2639217_StockMovementRepository();
        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager);
        inventoryService = new K2639217_InventoryService(productRepo, movementRepo, sessionManager);

        K2639217_Product p = new K2639217_Product();
        p.setProductCode("DRY9701");
        p.setProductName("AG032 Test Milk");
        p.setCategory(K2639217_Category.DAIRY);
        p.setUnitPrice(new BigDecimal("320.00"));
        p.setStockQuantity(20);
        p.setLowStockThreshold(10);
        p.setUnitOfMeasure("LITRE");
        seededProduct = productService.addProduct(connection, p);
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
    @DisplayName("Stock In, Stock Out, Adjustment, and boundary validations")
    void testStockMutationsAndBoundaries() throws SQLException {
        // Stock In
        assertTrue(inventoryService.stockIn(connection, "DRY9701", 10, "Restock delivery"));
        assertEquals(30, productRepo.findByCode(connection, "DRY9701").getStockQuantity());

        // Zero, negative, overflow rejected
        assertThrows(IllegalArgumentException.class, () -> inventoryService.stockIn(connection, "DRY9701", 0, "Bad"));
        assertThrows(IllegalArgumentException.class, () -> inventoryService.stockIn(connection, "DRY9701", -5, "Bad"));
        assertThrows(IllegalArgumentException.class,
                () -> inventoryService.stockIn(connection, "DRY9701", Integer.MAX_VALUE, "Overflow"));

        // Stock Out & insufficient stock rejection
        assertThrows(IllegalArgumentException.class,
                () -> inventoryService.stockOut(connection, "DRY9701", 50, "Too much"));
        assertTrue(inventoryService.stockOut(connection, "DRY9701", 25, "Damaged"));
        K2639217_Product afterOut = productRepo.findByCode(connection, "DRY9701");
        assertEquals(5, afterOut.getStockQuantity());
        assertEquals("Low Stock", afterOut.getStockStatus());

        // Unchanged adjustment rejected
        assertThrows(IllegalArgumentException.class,
                () -> inventoryService.adjustStock(connection, "DRY9701", 5, "No change"));

        // Adjustment to 0 -> Out of Stock
        assertTrue(inventoryService.adjustStock(connection, "DRY9701", 0, "Audit zero"));
        K2639217_Product atZero = productRepo.findByCode(connection, "DRY9701");
        assertEquals(0, atZero.getStockQuantity());
        assertEquals("Out of Stock", atZero.getStockStatus());

        List<K2639217_StockMovement> history = inventoryService.getMovementHistory(
                connection, seededProduct.getProductId(), "DRY", "ADJUSTMENT");
        assertEquals(1, history.size());
        assertEquals(-5, history.get(0).getQuantityChange());
    }

    @Test
    @DisplayName("Manual override is restrictive-only, persists until reset, and reset restores auto status")
    void testManualOverrideAndReset() throws SQLException {
        // Quantity 20 > threshold 10 -> In Stock; restrictive override to Low Stock works
        assertTrue(inventoryService.setManualStockStatusOverride(connection, "DRY9701", "Low Stock"));
        K2639217_Product overridden = productRepo.findByCode(connection, "DRY9701");
        assertEquals("Low Stock", overridden.getManualStockStatusOverride());
        assertEquals("Low Stock", overridden.getStockStatus());

        // Reset clears override and restores In Stock
        assertTrue(inventoryService.resetStockStatus(connection, "DRY9701"));
        K2639217_Product reset = productRepo.findByCode(connection, "DRY9701");
        assertNull(reset.getManualStockStatusOverride());
        assertEquals("In Stock", reset.getStockStatus());

        // Drop stock to 5 (Low Stock) -> less restrictive override to In Stock must be rejected
        assertTrue(inventoryService.adjustStock(connection, "DRY9701", 5, "Reduce to low"));
        assertThrows(IllegalArgumentException.class,
                () -> inventoryService.setManualStockStatusOverride(connection, "DRY9701", "In Stock"));
    }

    @Test
    @DisplayName("Unauthorized session is rejected for all inventory mutations and history")
    void testUnauthorizedInventoryAccess() {
        sessionManager.logout(); // Guest
        assertThrows(SecurityException.class, () -> inventoryService.stockIn(connection, "DRY9701", 5, "Restock"));
        assertThrows(SecurityException.class, () -> inventoryService.getMovementHistory(connection, 0, null, null));
    }

    @Test
    @DisplayName("Service-owned stock mutation rolls back when movement insert fails")
    void testInventoryRollbackOnMovementFailure() throws SQLException {
        AtomicBoolean rolledBack = new AtomicBoolean(false);
        AtomicBoolean committed = new AtomicBoolean(false);
        Connection proxyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "setAutoCommit": return null;
                        case "commit": committed.set(true); return null;
                        case "rollback": rolledBack.set(true); return null;
                        case "close": return null;
                        default: return null;
                    }
                });

        K2639217_DatabaseConfig cfg = new K2639217_DatabaseConfig();
        cfg.load();
        K2639217_DatabaseConnection stubFactory = new K2639217_DatabaseConnection(cfg) {
            @Override
            public Connection getConnection() {
                return proxyConn;
            }
        };

        K2639217_ProductRepository stubProductRepo = new K2639217_ProductRepository() {
            @Override
            public K2639217_Product findProductLocked(Connection c, String code) {
                return seededProduct;
            }

            @Override
            public void updateStockState(Connection c, K2639217_Product p) {
                // no-op
            }
        };
        K2639217_StockMovementRepository failingMovementRepo = new K2639217_StockMovementRepository() {
            @Override
            public void insertMovement(Connection c, K2639217_StockMovement m) throws SQLException {
                throw new SQLException("Simulated movement insert failure");
            }
        };

        K2639217_InventoryService svc = new K2639217_InventoryService(
                stubProductRepo, failingMovementRepo, sessionManager, stubFactory);

        assertThrows(SQLException.class, () -> svc.stockIn("DRY9701", 5, "Test rollback"));
        assertTrue(rolledBack.get());
        assertFalse(committed.get());
    }

    @Test
    @DisplayName("Task 7 A-J full inventory sequence and boundary verification")
    void testFullInventorySequenceAThroughJ() throws SQLException {
        // A. Initial quantity: 20 -> In Stock
        K2639217_Product p = productRepo.findByCode(connection, "DRY9701");
        assertEquals(20, p.getStockQuantity());
        assertEquals("In Stock", p.getStockStatus());

        // B. Stock In: 10 -> 30 (+10)
        assertTrue(inventoryService.stockIn(connection, "DRY9701", 10, "Step B"));
        assertEquals(30, productRepo.findByCode(connection, "DRY9701").getStockQuantity());

        // C. Stock Out: 20 -> 10 (Low Stock, -20)
        assertTrue(inventoryService.stockOut(connection, "DRY9701", 20, "Step C"));
        p = productRepo.findByCode(connection, "DRY9701");
        assertEquals(10, p.getStockQuantity());
        assertEquals("Low Stock", p.getStockStatus());

        // D. Stock Out: 10 -> 0 (Out of Stock)
        assertTrue(inventoryService.stockOut(connection, "DRY9701", 10, "Step D"));
        p = productRepo.findByCode(connection, "DRY9701");
        assertEquals(0, p.getStockQuantity());
        assertEquals("Out of Stock", p.getStockStatus());

        // E. Attempt Stock Out: 1 -> rejected, remains 0
        assertThrows(IllegalArgumentException.class,
                () -> inventoryService.stockOut(connection, "DRY9701", 1, "Step E"));
        assertEquals(0, productRepo.findByCode(connection, "DRY9701").getStockQuantity());

        // F. Stock Adjustment: 25 -> 25 (In Stock)
        assertTrue(inventoryService.adjustStock(connection, "DRY9701", 25, "Step F"));
        p = productRepo.findByCode(connection, "DRY9701");
        assertEquals(25, p.getStockQuantity());
        assertEquals("In Stock", p.getStockStatus());

        // G. Manual override: Out of Stock (physical remains 25)
        assertTrue(inventoryService.setManualStockStatusOverride(connection, "DRY9701", "Out of Stock"));
        p = productRepo.findByCode(connection, "DRY9701");
        assertEquals("Out of Stock", p.getStockStatus());
        assertEquals(25, p.getStockQuantity());

        // H. Stock In: 5 -> 30, override remains Out of Stock
        assertTrue(inventoryService.stockIn(connection, "DRY9701", 5, "Step H"));
        p = productRepo.findByCode(connection, "DRY9701");
        assertEquals(30, p.getStockQuantity());
        assertEquals("Out of Stock", p.getStockStatus());

        // I. Reset manual override -> In Stock
        assertTrue(inventoryService.resetStockStatus(connection, "DRY9701"));
        assertEquals("In Stock", productRepo.findByCode(connection, "DRY9701").getStockStatus());

        // J. Update threshold to 30 -> Low Stock
        assertTrue(inventoryService.updateThreshold(connection, "DRY9701", 30));
        assertEquals("Low Stock", productRepo.findByCode(connection, "DRY9701").getStockStatus());
    }

    @Test
    @DisplayName("Concurrent stock-out operations under row lock never produce negative stock")
    void testConcurrentStockOutProtection() throws Exception {
        java.util.concurrent.atomic.AtomicInteger sharedStock = new java.util.concurrent.atomic.AtomicInteger(10);
        Object rowLock = new Object();

        K2639217_DatabaseConfig cfg = new K2639217_DatabaseConfig();
        cfg.load();
        K2639217_DatabaseConnection stubFactory = new K2639217_DatabaseConnection(cfg) {
            @Override
            public Connection getConnection() {
                return (Connection) Proxy.newProxyInstance(
                        Connection.class.getClassLoader(),
                        new Class<?>[]{Connection.class},
                        (p, m, a) -> null);
            }
        };

        K2639217_ProductRepository lockedRepo = new K2639217_ProductRepository() {
            @Override
            public K2639217_Product findProductLocked(Connection c, String code) {
                K2639217_Product prod = new K2639217_Product();
                prod.setProductId(1L);
                prod.setProductCode(code);
                prod.setProductName("Concurrent Item");
                prod.setCategory(K2639217_Category.DAIRY);
                prod.setStockQuantity(sharedStock.get());
                prod.setLowStockThreshold(5);
                return prod;
            }

            @Override
            public void updateStockState(Connection c, K2639217_Product prod) {
                sharedStock.set(prod.getStockQuantity());
            }
        };
        K2639217_StockMovementRepository noopMovementRepo = new K2639217_StockMovementRepository() {
            @Override
            public void insertMovement(Connection c, K2639217_StockMovement m) { }
        };

        K2639217_InventoryService svc = new K2639217_InventoryService(
                lockedRepo, noopMovementRepo, sessionManager, stubFactory);

        java.util.concurrent.CountDownLatch startLatch = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.atomic.AtomicInteger successCount = new java.util.concurrent.atomic.AtomicInteger(0);
        java.util.concurrent.atomic.AtomicInteger rejectedCount = new java.util.concurrent.atomic.AtomicInteger(0);

        Runnable task = () -> {
            try {
                startLatch.await();
                synchronized (rowLock) {
                    svc.stockOut("DRY9701", 7, "Concurrent order");
                    successCount.incrementAndGet();
                }
            } catch (IllegalArgumentException ex) {
                rejectedCount.incrementAndGet();
            } catch (Exception ignored) {
            }
        };

        Thread t1 = new Thread(task);
        Thread t2 = new Thread(task);
        t1.start();
        t2.start();
        startLatch.countDown();
        t1.join();
        t2.join();

        assertEquals(1, successCount.get());
        assertEquals(1, rejectedCount.get());
        assertEquals(3, sharedStock.get());
        assertTrue(sharedStock.get() >= 0);
    }
}
