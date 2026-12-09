package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Service layer for product management operations (M03).
 * Enforces administrator RBAC, BigDecimal validation, duplicate prevention,
 * immutable product codes, and atomic INITIAL_STOCK movement recording.
 */
public class K2639217_ProductService {

    private static final BigDecimal MIN_UNIT_PRICE = new BigDecimal("0.01");
    private static final BigDecimal MAX_UNIT_PRICE = new BigDecimal("999999.99");
    private static final Set<String> SUPPORTED_UNITS = Set.of(
            "KG", "PIECE", "LITRE", "PACKET", "BOTTLE", "BOX", "GRAM"
    );

    private final K2639217_ProductRepository productRepository;
    private final K2639217_StockMovementRepository movementRepository;
    private final K2639217_SessionManager sessionManager;
    private final K2639217_DatabaseConnection connectionFactory;

    public K2639217_ProductService(K2639217_ProductRepository productRepository) {
        this(productRepository, new K2639217_StockMovementRepository(),
                K2639217_SessionManager.getInstance(), null);
    }

    public K2639217_ProductService(K2639217_ProductRepository productRepository,
                                   K2639217_StockMovementRepository movementRepository,
                                   K2639217_SessionManager sessionManager) {
        this(productRepository, movementRepository, sessionManager, null);
    }

    public K2639217_ProductService(K2639217_ProductRepository productRepository,
                                   K2639217_StockMovementRepository movementRepository,
                                   K2639217_SessionManager sessionManager,
                                   K2639217_DatabaseConnection connectionFactory) {
        this.productRepository = Objects.requireNonNull(productRepository, "ProductRepository must not be null.");
        this.movementRepository = Objects.requireNonNull(movementRepository, "StockMovementRepository must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
        this.connectionFactory = connectionFactory;
    }

    /**
     * Creates a new product in a service-owned atomic transaction (including INITIAL_STOCK movement).
     */
    public K2639217_Product addProduct(K2639217_Product product) throws SQLException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                K2639217_Product created = addProduct(connection, product);
                connection.commit();
                return created;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /**
     * Creates a new product within a caller-owned transaction.
     * Records an INITIAL_STOCK movement when initial stock quantity > 0.
     */
    public K2639217_Product addProduct(Connection connection, K2639217_Product product) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();
        Objects.requireNonNull(product, "Product must not be null.");

        boolean autoGenerateCode = product.getProductCode() == null || product.getProductCode().isBlank();
        validateProductFields(product, connection, autoGenerateCode);

        if (!autoGenerateCode) {
            if (productRepository.findByCode(connection, product.getProductCode()) != null) {
                throw new IllegalArgumentException("Product code already exists: " + product.getProductCode());
            }
        } else {
            // Temporary unique placeholder before replacing with prefix + generated numeric ID
            product.setProductCode("TMP-" + UUID.randomUUID().toString().substring(0, 12));
        }

        product.setStockStatus(product.computeEffectiveStockStatus());
        productRepository.addProduct(connection, product);

        if (autoGenerateCode) {
            String generatedCode = product.getCategory().getCodePrefix().toUpperCase()
                    + String.format("%04d", product.getProductId());
            productRepository.assignGeneratedCode(connection, product.getProductId(), generatedCode);
            product = productRepository.findById(connection, product.getProductId());
        }

        if (product.getStockQuantity() > 0) {
            K2639217_StockMovement movement = new K2639217_StockMovement();
            movement.setProductId(product.getProductId());
            movement.setProductCode(product.getProductCode());
            movement.setProductName(product.getProductName());
            movement.setCategoryCode(product.getCategory().getCodePrefix());
            movement.setMovementType(K2639217_StockMovement.MovementType.INITIAL_STOCK);
            movement.setPreviousQuantity(0);
            movement.setQuantityChange(product.getStockQuantity());
            movement.setNewQuantity(product.getStockQuantity());
            movement.setReason("Initial product stock");
            movement.setResponsibleUserId(sessionManager.getUserId());
            movement.setAdministrator(sessionManager.getActorIdentifier());
            movementRepository.insertMovement(connection, movement);
        }

        return productRepository.findByCode(connection, product.getProductCode());
    }

    /** Service-owned lookup by public product code. */
    public K2639217_Product findByCode(String productCode) throws SQLException {
        try (Connection connection = openConnection()) {
            return productRepository.findByCode(connection, productCode);
        }
    }

    /** Service-owned atomic product edit (never alters stock_quantity or immutable code). */
    public K2639217_Product editProduct(K2639217_Product product) throws SQLException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                K2639217_Product updated = editProduct(connection, product);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /** Service-owned atomic soft delete. */
    public boolean softDeleteProduct(String productCode) throws SQLException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean result = softDeleteProduct(connection, productCode);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /** Service-owned atomic restore. */
    public boolean restoreProduct(String productCode) throws SQLException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean result = restoreProduct(connection, productCode);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    /**
     * Edits an existing product's metadata without modifying stock quantity or immutable product code.
     */
    public K2639217_Product editProduct(Connection connection, K2639217_Product product) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();
        Objects.requireNonNull(product, "Product must not be null.");

        if (product.getProductCode() == null || product.getProductCode().isBlank()) {
            throw new IllegalArgumentException("Product code is required.");
        }

        K2639217_Product existingProduct = productRepository.findByCode(connection, product.getProductCode());
        if (existingProduct == null) {
            throw new IllegalArgumentException("Product not found with code: " + product.getProductCode());
        }

        product.setProductId(existingProduct.getProductId());
        validateProductFields(product, connection, false);

        productRepository.updateProduct(connection, product);
        return productRepository.findByCode(connection, product.getProductCode());
    }

    public boolean softDeleteProduct(Connection connection, String productCode) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (productCode == null || productCode.isBlank()) {
            throw new IllegalArgumentException("Product code is required.");
        }
        K2639217_Product existing = productRepository.findByCode(connection, productCode);
        if (existing == null) {
            return false;
        }
        productRepository.softDeleteProduct(connection, productCode);
        return true;
    }

    public boolean restoreProduct(Connection connection, String productCode) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (productCode == null || productCode.isBlank()) {
            throw new IllegalArgumentException("Product code is required.");
        }
        K2639217_Product product = productRepository.findByCode(connection, productCode);
        if (product == null || product.isActive()) {
            return false;
        }
        productRepository.restoreProduct(connection, productCode);
        return true;
    }

    public List<K2639217_Product> listProducts(Connection connection, String categoryCode,
                                               String stockStatus, String searchTerm,
                                               boolean activeOnly) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        List<K2639217_Product> products = productRepository.findAll(connection, !activeOnly);

        if (searchTerm != null && !searchTerm.isBlank()) {
            String term = searchTerm.trim().toLowerCase();
            products.removeIf(p -> !p.getProductCode().toLowerCase().equals(term)
                    && !p.getProductName().toLowerCase().contains(term));
        }
        if (categoryCode != null && !categoryCode.isBlank()) {
            products.removeIf(p -> p.getCategory() == null
                    || !p.getCategory().getCodePrefix().equalsIgnoreCase(categoryCode.trim()));
        }
        if (stockStatus != null && !stockStatus.isBlank()) {
            String targetDb = K2639217_Product.toDbStockStatus(stockStatus);
            products.removeIf(p -> !K2639217_Product.toDbStockStatus(p.computeEffectiveStockStatus()).equals(targetDb));
        }
        if (activeOnly) {
            products.removeIf(p -> !p.isActive());
        }
        return products;
    }

    public List<K2639217_Product> listProducts(String categoryCode, String stockStatus,
                                               String searchTerm, boolean activeOnly) throws SQLException {
        try (Connection connection = openConnection()) {
            return listProducts(connection, categoryCode, stockStatus, searchTerm, activeOnly);
        }
    }

    public List<K2639217_Product> searchByCode(Connection connection, String productCode) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        return productRepository.searchByCode(connection, productCode);
    }

    public List<K2639217_Product> searchByName(Connection connection, String name) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        return productRepository.searchByName(connection, name);
    }

    public BigDecimal[] getCategoryRules(K2639217_Category category) {
        return new BigDecimal[]{
                category.getDeliveryFee(),
                category.getMinimumOrderValue(),
                category.getDiscountPercentage(),
                category.getTaxPercentage()
        };
    }

    private void validateProductFields(K2639217_Product product, Connection connection,
                                       boolean autoGenerateCode) throws SQLException {
        if (!autoGenerateCode && (product.getProductCode() == null || product.getProductCode().isBlank())) {
            throw new IllegalArgumentException("Product code is required.");
        }
        if (product.getProductName() == null || product.getProductName().trim().isEmpty()) {
            throw new IllegalArgumentException("Product name is required.");
        }
        String name = product.getProductName().trim();
        if (name.length() < 2 || name.length() > 150) {
            throw new IllegalArgumentException("Product name must be between 2 and 150 characters.");
        }
        if (product.getCategory() == null
                || !K2639217_Category.getFixedCategories().contains(product.getCategory())) {
            throw new IllegalArgumentException("A valid fixed category is required.");
        }
        BigDecimal price = product.getUnitPrice();
        if (price == null) {
            throw new IllegalArgumentException("Unit price is required.");
        }
        if (price.scale() > 2) {
            throw new IllegalArgumentException("Unit price must have at most two decimal places.");
        }
        if (price.compareTo(MIN_UNIT_PRICE) < 0 || price.compareTo(MAX_UNIT_PRICE) > 0) {
            throw new IllegalArgumentException("Unit price must be between 0.01 and 999999.99.");
        }
        if (product.getStockQuantity() < 0) {
            throw new IllegalArgumentException("Stock quantity must be non-negative.");
        }
        if (product.getLowStockThreshold() < 0) {
            throw new IllegalArgumentException("Low-stock threshold must be non-negative.");
        }
        if (product.getDescription() != null && product.getDescription().length() > 500) {
            throw new IllegalArgumentException("Description must not exceed 500 characters.");
        }
        String unit = product.getUnitOfMeasure();
        if (unit == null || !SUPPORTED_UNITS.contains(unit.trim().toUpperCase())) {
            throw new IllegalArgumentException("Invalid unit of measurement.");
        }
        if (productRepository.existsDuplicateNameInCategory(
                connection, name, product.getCategory().getCodePrefix(), product.getProductId())) {
            throw new IllegalArgumentException("Duplicate product name in category "
                    + product.getCategory().getCategoryName());
        }
    }

    private Connection openConnection() throws SQLException {
        if (connectionFactory != null) {
            return connectionFactory.getConnection();
        }
        K2639217_DatabaseConfig dbConfig = new K2639217_DatabaseConfig();
        dbConfig.load();
        return new K2639217_DatabaseConnection(dbConfig).getConnection();
    }
}
