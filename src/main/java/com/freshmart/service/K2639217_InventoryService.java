package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.model.K2639217_StockMovement.MovementType;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Service layer for inventory management operations (M05).
 * Enforces administrator RBAC via {@link K2639217_SessionManager},
 * atomic row-locked transactions, restrictive-only manual overrides,
 * and immutable stock movement audit tracking.
 */
public class K2639217_InventoryService {

    private final K2639217_ProductRepository productRepository;
    private final K2639217_StockMovementRepository movementRepository;
    private final K2639217_SessionManager sessionManager;
    private final K2639217_DatabaseConnection connectionFactory;

    public K2639217_InventoryService(K2639217_ProductRepository productRepository,
                                     K2639217_StockMovementRepository movementRepository) {
        this(productRepository, movementRepository, K2639217_SessionManager.getInstance(), null);
    }

    public K2639217_InventoryService(K2639217_ProductRepository productRepository,
                                     K2639217_StockMovementRepository movementRepository,
                                     K2639217_SessionManager sessionManager) {
        this(productRepository, movementRepository, sessionManager, null);
    }

    public K2639217_InventoryService(K2639217_ProductRepository productRepository,
                                     K2639217_StockMovementRepository movementRepository,
                                     K2639217_SessionManager sessionManager,
                                     K2639217_DatabaseConnection connectionFactory) {
        this.productRepository = Objects.requireNonNull(productRepository, "ProductRepository must not be null.");
        this.movementRepository = Objects.requireNonNull(movementRepository, "StockMovementRepository must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
        this.connectionFactory = connectionFactory;
    }

    // -------------------------------------------------------------------------
    // Service-owned transaction overloads
    // -------------------------------------------------------------------------

    public boolean stockIn(String productCode, int quantity, String reason) throws SQLException {
        return executeInTransaction(conn -> stockIn(conn, productCode, quantity, reason));
    }

    public boolean stockOut(String productCode, int quantity, String reason) throws SQLException {
        return executeInTransaction(conn -> stockOut(conn, productCode, quantity, reason));
    }

    public boolean adjustStock(String productCode, int newQuantity, String reason) throws SQLException {
        return executeInTransaction(conn -> adjustStock(conn, productCode, newQuantity, reason));
    }

    public boolean updateThreshold(String productCode, int newThreshold) throws SQLException {
        return executeInTransaction(conn -> updateThreshold(conn, productCode, newThreshold));
    }

    public boolean setManualStockStatusOverride(String productCode, String overrideStatus) throws SQLException {
        return executeInTransaction(conn -> setManualStockStatusOverride(conn, productCode, overrideStatus));
    }

    public boolean resetStockStatus(String productCode) throws SQLException {
        return executeInTransaction(conn -> resetStockStatus(conn, productCode));
    }

    public K2639217_Product findProductByCode(String productCode) throws SQLException {
        sessionManager.requireAdministrator();
        try (Connection connection = openConnection()) {
            return productRepository.findByCode(connection, productCode);
        }
    }

    public List<K2639217_StockMovement> getMovementHistory(long productId, String categoryCode,
                                                           String movementType, LocalDateTime fromDate,
                                                           LocalDateTime toDate) throws SQLException {
        sessionManager.requireAdministrator();
        try (Connection connection = openConnection()) {
            return getMovementHistory(connection, productId, categoryCode, movementType, fromDate, toDate);
        }
    }

    // -------------------------------------------------------------------------
    // Caller-owned transaction methods
    // -------------------------------------------------------------------------

    public boolean stockIn(Connection connection, String productCode, int quantity,
                           String reason, String ignoredAdmin) throws SQLException {
        return stockIn(connection, productCode, quantity, reason);
    }

    public boolean stockIn(Connection connection, String productCode, int quantity,
                           String reason) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (quantity <= 0) {
            throw new IllegalArgumentException("Stock In quantity must be a positive whole number.");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Reason is required for Stock In.");
        }

        K2639217_Product product = requireLockedProduct(connection, productCode);
        int currentQuantity = product.getStockQuantity();
        int newQuantity;
        try {
            newQuantity = Math.addExact(currentQuantity, quantity);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Stock quantity overflow.", ex);
        }

        product.setStockQuantity(newQuantity);
        product.setStockStatus(product.computeEffectiveStockStatus());
        productRepository.updateStockState(connection, product);

        recordMovement(connection, product, MovementType.STOCK_IN,
                currentQuantity, quantity, newQuantity, reason.trim());
        return true;
    }

    public boolean stockOut(Connection connection, String productCode, int quantity,
                            String reason, String ignoredAdmin) throws SQLException {
        return stockOut(connection, productCode, quantity, reason);
    }

    public boolean stockOut(Connection connection, String productCode, int quantity,
                            String reason) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (quantity <= 0) {
            throw new IllegalArgumentException("Stock Out quantity must be a positive whole number.");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Reason is required for Stock Out.");
        }

        K2639217_Product product = requireLockedProduct(connection, productCode);
        int currentQuantity = product.getStockQuantity();
        if (quantity > currentQuantity) {
            throw new IllegalArgumentException("Insufficient stock. Available: " + currentQuantity);
        }

        int newQuantity = currentQuantity - quantity;
        product.setStockQuantity(newQuantity);
        product.setStockStatus(product.computeEffectiveStockStatus());
        productRepository.updateStockState(connection, product);

        recordMovement(connection, product, MovementType.STOCK_OUT,
                currentQuantity, -quantity, newQuantity, reason.trim());
        return true;
    }

    public boolean adjustStock(Connection connection, String productCode, int newQuantity,
                               String reason, String ignoredAdmin) throws SQLException {
        return adjustStock(connection, productCode, newQuantity, reason);
    }

    public boolean adjustStock(Connection connection, String productCode, int newQuantity,
                               String reason) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (newQuantity < 0) {
            throw new IllegalArgumentException("Adjusted stock quantity must be non-negative.");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Reason is required for stock adjustment.");
        }

        K2639217_Product product = requireLockedProduct(connection, productCode);
        int currentQuantity = product.getStockQuantity();
        int quantityChange = newQuantity - currentQuantity;
        if (quantityChange == 0) {
            throw new IllegalArgumentException("Adjustment rejected: quantity has not changed.");
        }

        product.setStockQuantity(newQuantity);
        product.setStockStatus(product.computeEffectiveStockStatus());
        productRepository.updateStockState(connection, product);

        recordMovement(connection, product, MovementType.ADJUSTMENT,
                currentQuantity, quantityChange, newQuantity, reason.trim());
        return true;
    }

    public boolean updateThreshold(Connection connection, String productCode, int newThreshold,
                                   String ignoredAdmin) throws SQLException {
        return updateThreshold(connection, productCode, newThreshold);
    }

    public boolean updateThreshold(Connection connection, String productCode,
                                   int newThreshold) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (newThreshold < 0) {
            throw new IllegalArgumentException("Low-stock threshold must be non-negative.");
        }

        K2639217_Product product = requireLockedProduct(connection, productCode);
        product.setLowStockThreshold(newThreshold);
        product.setStockStatus(product.computeEffectiveStockStatus());
        productRepository.updateStockState(connection, product);
        return true;
    }

    /**
     * Sets a persistent manual stock status override that can only make availability more restrictive.
     */
    public boolean setManualStockStatusOverride(Connection connection, String productCode,
                                                String overrideStatus) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (overrideStatus == null || overrideStatus.isBlank()) {
            throw new IllegalArgumentException("Manual override status must not be empty.");
        }

        K2639217_Product product = requireLockedProduct(connection, productCode);
        int naturalRank = naturalStatusRank(product.getStockQuantity(), product.getLowStockThreshold());
        int overrideRank = parseOverrideRank(overrideStatus);
        if (overrideRank > naturalRank) {
            throw new IllegalArgumentException(
                    "Manual stock status override can only make availability more restrictive.");
        }

        product.setManualStockStatusOverride(K2639217_Product.fromDbStockStatus(
                K2639217_Product.toDbStockStatus(overrideStatus)));
        product.setStockStatus(product.computeEffectiveStockStatus());
        productRepository.updateStockState(connection, product);
        return true;
    }

    public boolean resetStockStatus(Connection connection, String productCode,
                                    String ignoredAdmin) throws SQLException {
        return resetStockStatus(connection, productCode);
    }

    /** Clears any stored manual override and recalculates automatic stock status. */
    public boolean resetStockStatus(Connection connection, String productCode) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        K2639217_Product product = requireLockedProduct(connection, productCode);
        product.setManualStockStatusOverride(null);
        product.setStockStatus(product.computeEffectiveStockStatus());
        productRepository.updateStockState(connection, product);
        return true;
    }

    public List<K2639217_StockMovement> getMovementHistory(Connection connection, long productId,
                                                           String categoryCode, String movementType) throws SQLException {
        return getMovementHistory(connection, productId, categoryCode, movementType, null, null);
    }

    public List<K2639217_StockMovement> getMovementHistory(Connection connection, long productId,
                                                           String categoryCode, String movementType,
                                                           LocalDateTime fromDate, LocalDateTime toDate) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("Start date must not be after end date.");
        }

        List<K2639217_StockMovement> movements = movementRepository.findMovements(
                connection, productId > 0 ? productId : null, categoryCode, movementType);

        if (fromDate != null) {
            movements.removeIf(m -> m.getTimestamp() != null && m.getTimestamp().isBefore(fromDate));
        }
        if (toDate != null) {
            movements.removeIf(m -> m.getTimestamp() != null && m.getTimestamp().isAfter(toDate));
        }
        return movements;
    }

    private K2639217_Product requireLockedProduct(Connection connection, String productCode) throws SQLException {
        if (productCode == null || productCode.isBlank()) {
            throw new IllegalArgumentException("Product code is required.");
        }
        K2639217_Product product = productRepository.findProductLocked(connection, productCode.trim());
        if (product == null) {
            throw new IllegalArgumentException("Product not found with code: " + productCode);
        }
        return product;
    }

    private void recordMovement(Connection connection, K2639217_Product product, MovementType type,
                                int previousQty, int signedChange, int newQty, String reason) throws SQLException {
        K2639217_StockMovement movement = new K2639217_StockMovement();
        movement.setProductId(product.getProductId());
        movement.setProductCode(product.getProductCode());
        movement.setProductName(product.getProductName());
        movement.setCategoryCode(product.getCategory() != null ? product.getCategory().getCodePrefix() : null);
        movement.setMovementType(type);
        movement.setPreviousQuantity(previousQty);
        movement.setQuantityChange(signedChange);
        movement.setNewQuantity(newQty);
        movement.setReason(reason);
        movement.setResponsibleUserId(sessionManager.getUserId());
        movement.setAdministrator(sessionManager.getActorIdentifier());
        movementRepository.insertMovement(connection, movement);
    }

    private static int naturalStatusRank(int quantity, int threshold) {
        if (quantity <= 0) return 0;
        if (quantity <= threshold) return 1;
        return 2;
    }

    private static int parseOverrideRank(String status) {
        String normalized = status.trim().toUpperCase().replace(' ', '_');
        switch (normalized) {
            case "OUT_OF_STOCK": return 0;
            case "LOW_STOCK": return 1;
            case "IN_STOCK": return 2;
            default: throw new IllegalArgumentException("Invalid stock status override: " + status);
        }
    }

    @FunctionalInterface
    private interface SqlWork {
        boolean run(Connection connection) throws SQLException;
    }

    private boolean executeInTransaction(SqlWork work) throws SQLException {
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    private Connection openConnection() throws SQLException {
        if (connectionFactory != null) {
            return connectionFactory.getConnection();
        }
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        return new K2639217_DatabaseConnection(config).getConnection();
    }
}
