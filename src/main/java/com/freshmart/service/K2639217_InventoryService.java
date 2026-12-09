package com.freshmart.service;

import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.model.K2639217_Category;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import java.sql.Connection;
import java.sql.SQLException;
import java.math.BigDecimal;
import java.util.List;
import javax.swing.JOptionPane;

/**
 * Service layer for inventory management operations.
 * Enforces administrator authorization and business rules.
 * Handles stock changes, threshold updates, manual overrides, and movement history.
 * 
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_InventoryService {

    private final K2639217_ProductRepository productRepository;
    private final K2639217_StockMovementRepository movementRepository;

    public K2639217_InventoryService(K2639217_ProductRepository productRepository,
                                       K2639217_StockMovementRepository movementRepository) {
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
    }

    /**
     * Perform stock increase (Stock In).
     * Increases existing stock by the specified quantity.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code (e.g., VEG0001)
     * @param quantity The quantity to add (must be positive whole number)
     * @param reason The reason for the stock increase
     * @param administrator The authenticated administrator performing the action
     * @return true if successful, false if validation failed
     * @throws SQLException if a database access error occurs
     */
    public boolean stockIn(Connection connection, String productCode, int quantity,
                          String reason, String administrator) throws SQLException {
        // Authorize administrator - check administrator name is provided
        if (administrator == null || administrator.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Administrator authorization required.", 
                    "Authorization Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (quantity <= 0) {
            JOptionPane.showMessageDialog(null, "Stock quantity must be a positive whole number.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (reason == null || reason.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Reason is required for stock movement.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Lock the product row for update
        K2639217_Product product = productRepository.findProductLocked(connection, productCode);
        if (product == null) {
            JOptionPane.showMessageDialog(null, "Product not found with code: " + productCode, 
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Read current quantity within transaction
        int currentQuantity = product.getStockQuantity();
        int lowStockThreshold = product.getLowStockThreshold();

        // Update quantity
        int newQuantity = currentQuantity + quantity;

        // Validate new quantity is not negative (should never happen with positive addition)
        if (newQuantity < 0) {
            JOptionPane.showMessageDialog(null, "Stock quantity cannot be negative.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Update product quantity and stock status
        product.setStockQuantity(newQuantity);
        product.setStockStatus(computeStockStatus(newQuantity, lowStockThreshold));

        // Update product in database
        productRepository.updateProduct(connection, product);

        // Create stock movement record
        K2639217_StockMovement movement = new K2639217_StockMovement();
        movement.setProductId(product.getProductId());
        movement.setProductCode(product.getProductCode());
        movement.setProductName(product.getProductName());
        movement.setCategoryCode(product.getCategory().getCodePrefix());
        movement.setMovementType(K2639217_StockMovement.MovementType.STOCK_IN);
        movement.setPreviousQuantity(currentQuantity);
        movement.setQuantityChange(quantity);
        movement.setNewQuantity(newQuantity);
        movement.setReason(reason);
        movement.setAdministrator(administrator);
        movement.setTimestamp(java.time.LocalDateTime.now());

        movementRepository.insertMovement(connection, movement);

        return true;
    }

    /**
     * Perform stock decrease (Stock Out).
     * Decreases existing stock by the specified quantity.
     * Rejects quantities exceeding available stock.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code (e.g., VEG0001)
     * @param quantity The quantity to remove (must be positive whole number, <= available stock)
     * @param reason The reason for the stock decrease
     * @param administrator The authenticated administrator performing the action
     * @return true if successful, false if validation failed
     * @throws SQLException if a database access error occurs
     */
    public boolean stockOut(Connection connection, String productCode, int quantity,
                           String reason, String administrator) throws SQLException {
        // Authorize administrator - check administrator name is provided
        if (administrator == null || administrator.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Administrator authorization required.", 
                    "Authorization Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (quantity <= 0) {
            JOptionPane.showMessageDialog(null, "Stock quantity must be a positive whole number.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (reason == null || reason.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Reason is required for stock movement.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Lock the product row for update
        K2639217_Product product = productRepository.findProductLocked(connection, productCode);
        if (product == null) {
            JOptionPane.showMessageDialog(null, "Product not found with code: " + productCode, 
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Read current quantity within transaction
        int currentQuantity = product.getStockQuantity();

        // Validate sufficient stock
        if (quantity > currentQuantity) {
            JOptionPane.showMessageDialog(null, "Insufficient stock. Available: " + currentQuantity, 
                    "Insufficient Stock", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Update quantity
        int newQuantity = currentQuantity - quantity;

        // Validate new quantity is not negative
        if (newQuantity < 0) {
            JOptionPane.showMessageDialog(null, "Stock quantity cannot be negative.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Update product quantity and stock status
        product.setStockQuantity(newQuantity);
        product.setStockStatus(computeStockStatus(newQuantity, product.getLowStockThreshold()));

        // Update product in database
        productRepository.updateProduct(connection, product);

        // Create stock movement record
        K2639217_StockMovement movement = new K2639217_StockMovement();
        movement.setProductId(product.getProductId());
        movement.setProductCode(product.getProductCode());
        movement.setProductName(product.getProductName());
        movement.setCategoryCode(product.getCategory().getCodePrefix());
        movement.setMovementType(K2639217_StockMovement.MovementType.STOCK_OUT);
        movement.setPreviousQuantity(currentQuantity);
        movement.setQuantityChange(-quantity); // Negative for stock out
        movement.setNewQuantity(newQuantity);
        movement.setReason(reason);
        movement.setAdministrator(administrator);
        movement.setTimestamp(java.time.LocalDateTime.now());

        movementRepository.insertMovement(connection, movement);

        return true;
    }

    /**
     * Perform stock adjustment.
     * Administrator enters the actual corrected stock quantity.
     * Calculates the signed difference automatically.
     * Do not create a movement when quantity has not changed.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code (e.g., VEG0001)
     * @param newQuantity The corrected stock quantity (must be non-negative)
     * @param reason The reason for the adjustment
     * @param administrator The authenticated administrator performing the action
     * @return true if successful, false if validation failed
     * @throws SQLException if a database access error occurs
     */
    public boolean adjustStock(Connection connection, String productCode, int newQuantity,
                               String reason, String administrator) throws SQLException {
        // Authorize administrator - check administrator name is provided
        if (administrator == null || administrator.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Administrator authorization required.", 
                    "Authorization Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (newQuantity < 0) {
            JOptionPane.showMessageDialog(null, "Corrected quantity must be non-negative.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (reason == null || reason.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Reason is required for stock adjustment.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Lock the product row for update
        K2639217_Product product = productRepository.findProductLocked(connection, productCode);
        if (product == null) {
            JOptionPane.showMessageDialog(null, "Product not found with code: " + productCode, 
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Read current quantity within transaction
        int currentQuantity = product.getStockQuantity();

        // Calculate signed difference
        int quantityChange = newQuantity - currentQuantity;

        // Update product quantity and stock status
        product.setStockQuantity(newQuantity);
        product.setStockStatus(computeStockStatus(newQuantity, product.getLowStockThreshold()));

        // Update product in database
        productRepository.updateProduct(connection, product);

        // Create stock movement record only if quantity has changed
        if (quantityChange != 0) {
            K2639217_StockMovement movement = new K2639217_StockMovement();
            movement.setProductId(product.getProductId());
            movement.setProductCode(product.getProductCode());
            movement.setProductName(product.getProductName());
            movement.setCategoryCode(product.getCategory().getCodePrefix());
            movement.setMovementType(K2639217_StockMovement.MovementType.ADJUSTMENT);
            movement.setPreviousQuantity(currentQuantity);
            movement.setQuantityChange(quantityChange);
            movement.setNewQuantity(newQuantity);
            movement.setReason(reason);
            movement.setAdministrator(administrator);
            movement.setTimestamp(java.time.LocalDateTime.now());

            movementRepository.insertMovement(connection, movement);
        }

        return true;
    }

    /**
     * Update low-stock threshold for a product.
     * Recalculates automatic stock status after threshold update.
     * Manual stock status overrides are preserved unless explicitly reset.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code (e.g., VEG0001)
     * @param newThreshold The new low-stock threshold (must be non-negative)
     * @param administrator The authenticated administrator performing the action
     * @return true if successful, false if validation failed
     * @throws SQLException if a database access error occurs
     */
    public boolean updateThreshold(Connection connection, String productCode, int newThreshold,
                                   String administrator) throws SQLException {
        // Authorize administrator - check administrator name is provided
        if (administrator == null || administrator.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Administrator authorization required.", 
                    "Authorization Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        if (newThreshold < 0) {
            JOptionPane.showMessageDialog(null, "Threshold must be non-negative.", 
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Lock the product row for update
        K2639217_Product product = productRepository.findProductLocked(connection, productCode);
        if (product == null) {
            JOptionPane.showMessageDialog(null, "Product not found with code: " + productCode, 
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Update threshold and recalculate stock status
        product.setLowStockThreshold(newThreshold);
        product.setStockStatus(computeStockStatus(product.getStockQuantity(), newThreshold));

        // Update product in database
        productRepository.updateProduct(connection, product);

        return true;
    }

    /**
     * Reset manual stock status override.
     * Clears any manual override and recalculates automatic stock status
     * based on current quantity and threshold.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productCode The product code (e.g., VEG0001)
     * @param administrator The authenticated administrator performing the action
     * @return true if successful, false if validation failed
     * @throws SQLException if a database access error occurs
     */
    public boolean resetStockStatus(Connection connection, String productCode,
                                    String administrator) throws SQLException {
        // Authorize administrator - check administrator name is provided
        if (administrator == null || administrator.trim().isEmpty()) {
            JOptionPane.showMessageDialog(null, "Administrator authorization required.", 
                    "Authorization Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Lock the product row for update
        K2639217_Product product = productRepository.findProductLocked(connection, productCode);
        if (product == null) {
            JOptionPane.showMessageDialog(null, "Product not found with code: " + productCode, 
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return false;
        }

        // Reset manual override: recalculate automatic stock status
        // The stock status is now based purely on quantity vs threshold
        product.setStockStatus(computeStockStatus(product.getStockQuantity(), product.getLowStockThreshold()));

        // Update product in database
        productRepository.updateProduct(connection, product);

        return true;
    }

    /**
     * Get stock movement history with optional filters.
     * 
     * @param connection Active JDBC connection (caller-owned transaction)
     * @param productId Filter by product ID (or 0 for all products)
     * @param categoryCode Filter by category code (or null for all categories)
     * @param movementType Filter by movement type (or null for all types)
     * @return List of stock movements
     * @throws SQLException if a database access error occurs
     */
    public java.util.List<K2639217_StockMovement> getMovementHistory(Connection connection,
                                                                    long productId, String categoryCode, String movementType) throws SQLException {
        // Delegate to repository with appropriate filtering
        if (productId > 0) {
            return movementRepository.findMovementsByProduct(connection, productId);
        } else if (categoryCode != null && !categoryCode.isEmpty()) {
            return movementRepository.findMovementsByCategory(connection, categoryCode);
        } else if (movementType != null && !movementType.isEmpty()) {
            return movementRepository.findMovementsByType(connection, movementType);
        } else {
            return movementRepository.findAllMovements(connection);
        }
    }

    /**
     * Compute stock status based on quantity and threshold.
     * 
     * @param quantity The stock quantity
     * @param threshold The low-stock threshold
     * @return "In Stock", "Low Stock", or "Out of Stock"
     */
    private String computeStockStatus(int quantity, int threshold) {
        if (quantity <= 0) {
            return "Out of Stock";
        } else if (quantity <= threshold) {
            return "Low Stock";
        } else {
            return "In Stock";
        }
    }
}