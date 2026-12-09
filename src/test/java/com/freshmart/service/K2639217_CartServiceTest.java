package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AG04 Shopping Cart Service & Persistence Tests")
class K2639217_CartServiceTest {

    private Connection connection;
    private K2639217_SessionManager sessionManager;
    private K2639217_ProductRepository productRepo;
    private K2639217_CartRepository cartRepo;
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

        adminId = insertUser("ADMIN", "adm_c_" + tag, null);
        customer1 = insertCustomer("cust1_" + tag + "@freshmart.lk", "991234561V");
        customer2 = insertCustomer("cust2_" + tag + "@freshmart.lk", "991234562V");

        productRepo = new K2639217_ProductRepository();
        cartRepo = new K2639217_CartRepository();
        K2639217_StockMovementRepository movementRepo = new K2639217_StockMovementRepository();
        productService = new K2639217_ProductService(productRepo, movementRepo, sessionManager,
                new K2639217_DatabaseConnection(config));
        cartService = new K2639217_CartService(cartRepo, productRepo, sessionManager, () -> connection);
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
            ps.setString(3, "Test Customer " + tag);
            ps.setString(4, "0771234567");
            ps.setString(5, "123 Galle Road, Colombo");
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                assertTrue(rs.next());
                return new K2639217_Customer(userId, rs.getLong(1), email, null, nic,
                        "Test Customer " + tag, "0771234567", "123 Galle Road, Colombo");
            }
        }
    }

    private K2639217_Product createProduct(String name, K2639217_Category cat,
                                           String price, int stock, int threshold) throws SQLException {
        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_c_" + tag));
        K2639217_Product p = new K2639217_Product();
        p.setProductName("CT" + tag + " " + name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(stock);
        p.setLowStockThreshold(threshold);
        p.setUnitOfMeasure("KG");
        return productService.addProduct(connection, p);
    }

    @Test
    @DisplayName("Add valid product, merge duplicate quantities, update, remove, clear, and no stock deduction")
    void testCustomerCartCrudAndNoStockDeduction() throws SQLException {
        K2639217_Product p1 = createProduct("Potato", K2639217_Category.VEGETABLES, "150.50", 20, 5);
        K2639217_Product p2 = createProduct("Apple", K2639217_Category.FRUITS, "300.00", 15, 5);

        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, p1.getProductCode(), 2);
        K2639217_Cart cart = cartService.addItem(connection, p1.getProductCode(), 3);
        assertEquals(1, cart.getDistinctProductCount());
        assertEquals(5, cart.getTotalUnits());
        assertEquals(new BigDecimal("752.50"), cart.getEstimatedSubtotal());

        cart = cartService.addItem(connection, p2.getProductCode(), 2);
        assertEquals(2, cart.getDistinctProductCount());
        assertEquals(7, cart.getTotalUnits());
        assertEquals(new BigDecimal("1352.50"), cart.getEstimatedSubtotal());

        cart = cartService.updateItemQuantity(connection, p1.getProductCode(), 4);
        assertEquals(6, cart.getTotalUnits());
        assertEquals(new BigDecimal("1202.00"), cart.getEstimatedSubtotal());

        // Verify stock was NOT deducted
        K2639217_Product reloaded = productRepo.findByCode(connection, p1.getProductCode());
        assertEquals(20, reloaded.getStockQuantity());

        cart = cartService.removeItem(connection, p2.getProductCode());
        assertEquals(1, cart.getDistinctProductCount());

        cart = cartService.clearCart(connection);
        assertEquals(0, cart.getDistinctProductCount());
    }

    @Test
    @DisplayName("Reject zero, negative, excessive, Low Stock, Out of Stock, and soft-deleted products")
    void testValidationRejections() throws SQLException {
        K2639217_Product inStock = createProduct("Tomato", K2639217_Category.VEGETABLES, "100.00", 12, 5);
        K2639217_Product lowStock = createProduct("Butter", K2639217_Category.DAIRY, "400.00", 5, 10);
        K2639217_Product outOfStock = createProduct("Soap", K2639217_Category.HOUSEHOLD_ESSENTIALS, "200.00", 0, 5);
        K2639217_Product deleted = createProduct("Old Pear", K2639217_Category.FRUITS, "200.00", 20, 5);
        productService.softDeleteProduct(connection, deleted.getProductCode());

        sessionManager.loginAsCustomer(customer1);
        assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem(connection, inStock.getProductCode(), 0));
        assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem(connection, inStock.getProductCode(), -2));
        assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem(connection, inStock.getProductCode(), 13));
        assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem(connection, lowStock.getProductCode(), 1));
        assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem(connection, outOfStock.getProductCode(), 1));
        assertThrows(IllegalArgumentException.class,
                () -> cartService.addItem(connection, deleted.getProductCode(), 1));
    }

    @Test
    @DisplayName("Customer cart ownership isolation and administrator rejection")
    void testCustomerOwnershipIsolation() throws SQLException {
        K2639217_Product p1 = createProduct("Rice", K2639217_Category.HOUSEHOLD_ESSENTIALS, "220.00", 30, 5);

        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, p1.getProductCode(), 3);

        sessionManager.loginAsCustomer(customer2);
        K2639217_Cart cust2Cart = cartService.getCart(connection);
        assertEquals(0, cust2Cart.getDistinctProductCount());

        sessionManager.loginAsAdministrator(new K2639217_Administrator(adminId, null, "adm_c_" + tag));
        assertThrows(SecurityException.class, () -> cartService.getCart(connection));
    }

    @Test
    @DisplayName("Guest cart in-memory persistence and atomic guest-to-customer merge")
    void testGuestCartAndGuestToCustomerTransfer() throws SQLException {
        K2639217_Product p1 = createProduct("Onion", K2639217_Category.VEGETABLES, "180.00", 12, 5);
        K2639217_Product p2 = createProduct("Milk", K2639217_Category.DAIRY, "350.00", 20, 5);

        // Customer1 already has 8 Onion in persistent cart
        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, p1.getProductCode(), 8);

        // Guest adds 6 Onion (total 14 > stock 12!) and 2 Milk
        sessionManager.startGuestSession();
        cartService.addItem(connection, p1.getProductCode(), 6);
        cartService.addItem(connection, p2.getProductCode(), 2);
        assertEquals(8, cartService.getGuestCartUnitCount());

        // Customer1 logs in and merges guest cart
        sessionManager.loginAsCustomer(customer1);
        K2639217_Cart merged = cartService.transferGuestCartToCustomer(connection);

        assertFalse(cartService.hasGuestItems());
        assertEquals(2, merged.getDistinctProductCount());

        K2639217_CartItem onionItem = merged.getItems().get(0);
        assertEquals(14, onionItem.getQuantity());
        assertNotNull(onionItem.getAvailabilityWarning());
        assertFalse(merged.isReadyForFutureCheckout());
    }

    @Test
    @DisplayName("Price change and availability revalidation on cart reload")
    void testPriceAndAvailabilityRevalidation() throws SQLException {
        K2639217_Product p1 = createProduct("Cheese", K2639217_Category.DAIRY, "500.00", 20, 5);
        K2639217_Product p2 = createProduct("Kale", K2639217_Category.VEGETABLES, "120.00", 20, 5);

        sessionManager.loginAsCustomer(customer1);
        cartService.addItem(connection, p1.getProductCode(), 2);
        cartService.addItem(connection, p2.getProductCode(), 1);

        // Simulate admin updating p1 unit_price and dropping p2 stock to Low Stock (3 <= 5)
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE products SET unit_price = 600.00 WHERE id = ?")) {
            ps.setLong(1, p1.getProductId());
            ps.executeUpdate();
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE products SET stock_quantity = 3, stock_status = 'LOW_STOCK' WHERE id = ?")) {
            ps.setLong(1, p2.getProductId());
            ps.executeUpdate();
        }

        K2639217_Cart revalidated = cartService.getCart(connection);
        assertTrue(revalidated.hasUnacknowledgedPriceChanges());
        assertTrue(revalidated.hasAvailabilityWarnings());
        assertEquals(new BigDecimal("1320.00"), revalidated.getEstimatedSubtotal());

        K2639217_CartItem cheeseItem = revalidated.getItems().get(0);
        assertEquals(new BigDecimal("500.00"), cheeseItem.getPreviousUnitPrice());
        assertEquals(new BigDecimal("600.00"), cheeseItem.getCurrentUnitPrice());

        K2639217_Cart acknowledged = cartService.acknowledgePriceChanges(connection);
        assertFalse(acknowledged.hasUnacknowledgedPriceChanges());
    }

    @Test
    @DisplayName("Transaction rollback on persistence failure preserves guest cart")
    void testRollbackOnPersistenceFailure() throws SQLException {
        K2639217_Product p1 = createProduct("Soap", K2639217_Category.HOUSEHOLD_ESSENTIALS, "150.00", 20, 5);

        sessionManager.startGuestSession();
        cartService.addItem(connection, p1.getProductCode(), 2);

        AtomicBoolean rolledBack = new AtomicBoolean(false);
        AtomicBoolean committed = new AtomicBoolean(false);
        Connection proxyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getAutoCommit":
                            return true;
                        case "setAutoCommit":
                            return null;
                        case "commit":
                            committed.set(true);
                            return null;
                        case "rollback":
                            rolledBack.set(true);
                            return null;
                        case "close":
                            return null;
                        default:
                            return method.invoke(connection, args);
                    }
                });

        K2639217_CartRepository failingRepo = new K2639217_CartRepository() {
            @Override
            public long insertCartItem(Connection conn, long cartId, long productId,
                                       int quantity, BigDecimal unitPrice) throws SQLException {
                throw new SQLException("Simulated cart_items insert failure");
            }
        };

        K2639217_CartService failingService = new K2639217_CartService(
                failingRepo, productRepo, sessionManager, () -> proxyConn);
        // Copy guest item into failingService via guest session
        sessionManager.startGuestSession();
        failingService.addItem(connection, p1.getProductCode(), 2);

        sessionManager.loginAsCustomer(customer1);
        assertThrows(SQLException.class, failingService::transferGuestCartToCustomer);
        assertTrue(rolledBack.get(), "Expected transaction rollback on failure");
        assertFalse(committed.get(), "Commit must not run on failure");
        assertTrue(failingService.hasGuestItems(), "Guest cart must be preserved on transfer failure");
    }
}
