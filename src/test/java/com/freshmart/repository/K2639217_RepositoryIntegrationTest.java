package com.freshmart.repository;

import static org.junit.jupiter.api.Assertions.*;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_Role;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.model.K2639217_User;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("database-integration")
@DisplayName("AG03.1 Repository Rollback-Safe Integration Tests")
class K2639217_RepositoryIntegrationTest {

    private Connection connection;
    private K2639217_CategoryRepository categoryRepo;
    private K2639217_UserRepository userRepo;
    private K2639217_CustomerRepository customerRepo;
    private K2639217_ProductRepository productRepo;
    private K2639217_StockMovementRepository movementRepo;

    @BeforeEach
    void setUp() throws SQLException {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        connection = new K2639217_DatabaseConnection(config).getConnection();
        connection.setAutoCommit(false);

        categoryRepo = new K2639217_CategoryRepository();
        userRepo = new K2639217_UserRepository();
        customerRepo = new K2639217_CustomerRepository();
        productRepo = new K2639217_ProductRepository();
        movementRepo = new K2639217_StockMovementRepository();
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
    @DisplayName("Repositories reject null Connection")
    void testNullConnectionContract() {
        assertThrows(NullPointerException.class, () -> categoryRepo.findAll(null));
        assertThrows(NullPointerException.class, () -> userRepo.findByUsername(null, "admin"));
        assertThrows(NullPointerException.class, () -> customerRepo.getFullProfile(null, 1L));
        assertThrows(NullPointerException.class, () -> productRepo.findAll(null));
        assertThrows(NullPointerException.class, () -> movementRepo.findAllMovements(null));
    }

    @Test
    @DisplayName("CategoryRepository reads seeded categories accurately")
    void testCategoryRepositoryRead() throws SQLException {
        List<K2639217_Category> categories = categoryRepo.findAll(connection);
        assertEquals(4, categories.size());

        K2639217_Category veg = categoryRepo.findByPrefix(connection, "VEG");
        assertNotNull(veg);
        assertEquals("Vegetables", veg.getCategoryName());
        assertEquals(new BigDecimal("300.00"), veg.getDeliveryFee());
        assertEquals(new BigDecimal("2000.00"), veg.getMinimumOrderValue());
        assertNotNull(categoryRepo.findById(connection, veg.getId()));
    }

    @Test
    @DisplayName("UserRepository and CustomerRepository CRUD with synthetic data (rolled back)")
    void testUserAndCustomerCrud() throws SQLException {
        String email = "ag031.test.user@example.com";
        K2639217_Customer customer = new K2639217_Customer();
        customer.setUsername(email);
        customer.setEmail(email);
        customer.setPasswordHash("$2a$12$abcdefghijklmnopqrstuuABCDEFGHIJKLMNOPQRSTUVWXYZ01234");
        customer.setNic("200099887766");
        customer.setFullName("Test Synthetic Customer");
        customer.setContactNumber("+94771234567");
        customer.setDefaultDeliveryAddress("100 Test Road, Colombo");

        userRepo.createUserAndCustomer(connection, customer);
        assertTrue(customer.getUserId() > 0);
        assertTrue(customer.getCustomerId() > 0);

        K2639217_User byEmail = userRepo.findByEmail(connection, email);
        assertNotNull(byEmail);
        assertInstanceOf(K2639217_Customer.class, byEmail);
        assertEquals(K2639217_Role.CUSTOMER, byEmail.getRole());

        K2639217_Customer fullProfile = customerRepo.getFullProfile(connection, customer.getUserId());
        assertNotNull(fullProfile);
        assertEquals("Test Synthetic Customer", fullProfile.getFullName());
        assertEquals("+94771234567", fullProfile.getContactNumber());
        assertEquals(email, fullProfile.getEmail());

        fullProfile.setFullName("Updated Synthetic Customer");
        customerRepo.updateProfile(connection, fullProfile);
        K2639217_Customer reloaded = customerRepo.findByCustomerId(connection, fullProfile.getCustomerId());
        assertEquals("Updated Synthetic Customer", reloaded.getFullName());

        assertFalse(customerRepo.isNicExistsExcludingCustomer(connection, "200099887766", fullProfile.getCustomerId()));
        assertTrue(userRepo.isEmailExists(connection, email));
    }

    @Test
    @DisplayName("ProductRepository and StockMovementRepository CRUD and combined filters (rolled back)")
    void testProductAndStockMovementCrud() throws SQLException {
        K2639217_Category veg = categoryRepo.findByPrefix(connection, "VEG");
        assertNotNull(veg);

        K2639217_Product product = new K2639217_Product();
        product.setProductCode("VEG9901");
        product.setProductName("Synthetic Test Carrot");
        product.setCategory(veg);
        product.setUnitPrice(new BigDecimal("250.00"));
        product.setStockQuantity(25);
        product.setLowStockThreshold(10);
        product.setUnitOfMeasure("KG");
        product.setDescription("Synthetic test item");
        product.setStockStatus("In Stock");

        productRepo.addProduct(connection, product);
        assertTrue(product.getProductId() > 0);

        K2639217_Product locked = productRepo.findProductLocked(connection, "VEG9901");
        assertNotNull(locked);
        assertEquals(25, locked.getStockQuantity());

        // General product update must not overwrite stock_quantity
        locked.setStockQuantity(999);
        locked.setProductName("Synthetic Test Carrot Updated");
        productRepo.updateProduct(connection, locked);
        K2639217_Product afterGeneralUpdate = productRepo.findByCode(connection, "VEG9901");
        assertEquals("Synthetic Test Carrot Updated", afterGeneralUpdate.getProductName());
        assertEquals(25, afterGeneralUpdate.getStockQuantity());

        // Inventory update persists stock_quantity and stock_status
        afterGeneralUpdate.setStockQuantity(30);
        afterGeneralUpdate.setStockStatus("In Stock");
        productRepo.updateStockState(connection, afterGeneralUpdate);
        assertEquals(30, productRepo.findByCode(connection, "VEG9901").getStockQuantity());

        // Soft delete and restore
        productRepo.softDeleteProduct(connection, "VEG9901");
        assertTrue(productRepo.findByCode(connection, "VEG9901").isSoftDelete());
        productRepo.restoreProduct(connection, "VEG9901");
        assertFalse(productRepo.findByCode(connection, "VEG9901").isSoftDelete());

        // Stock movement insert and combined filter query
        K2639217_StockMovement movement = new K2639217_StockMovement();
        movement.setProductId(product.getProductId());
        movement.setMovementType(K2639217_StockMovement.MovementType.STOCK_IN);
        movement.setPreviousQuantity(25);
        movement.setQuantityChange(5);
        movement.setNewQuantity(30);
        movement.setReason("Synthetic restock test");
        movement.setAdministrator("ADMIN_TEST");
        movementRepo.insertMovement(connection, movement);
        assertTrue(movement.getMovementId() > 0);

        List<K2639217_StockMovement> filtered = movementRepo.findMovements(
                connection, product.getProductId(), "VEG", "STOCK_IN");
        assertEquals(1, filtered.size());
        assertEquals("VEG9901", filtered.get(0).getProductCode());
    }
}
