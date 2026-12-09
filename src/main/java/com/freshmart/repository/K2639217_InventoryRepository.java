package com.freshmart.repository;

import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * Consolidated inventory facade repository that delegates product lookup/locking to
 * {@link K2639217_ProductRepository} and movement persistence/queries to
 * {@link K2639217_StockMovementRepository} with zero duplicated SQL.
 */
public class K2639217_InventoryRepository {

    private final K2639217_ProductRepository productRepository;
    private final K2639217_StockMovementRepository movementRepository;

    public K2639217_InventoryRepository() {
        this(new K2639217_ProductRepository(), new K2639217_StockMovementRepository());
    }

    public K2639217_InventoryRepository(K2639217_ProductRepository productRepository,
                                        K2639217_StockMovementRepository movementRepository) {
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
    }

    public K2639217_Product findProductLocked(Connection connection, String productCode) throws SQLException {
        return productRepository.findProductLocked(connection, productCode);
    }

    public K2639217_Product findProductByIdLocked(Connection connection, long productId) throws SQLException {
        return productRepository.findByIdLocked(connection, productId);
    }

    public List<K2639217_Product> findProductsByCategory(Connection connection, String categoryCode) throws SQLException {
        return productRepository.findByCategory(connection, categoryCode);
    }

    public void insertMovement(Connection connection, K2639217_StockMovement movement) throws SQLException {
        movementRepository.insertMovement(connection, movement);
    }

    public List<K2639217_StockMovement> findMovements(Connection connection, Long productId,
                                                      String categoryCode, String movementType) throws SQLException {
        return movementRepository.findMovements(connection, productId, categoryCode, movementType);
    }

    public List<K2639217_StockMovement> findAllMovements(Connection connection) throws SQLException {
        return movementRepository.findAllMovements(connection);
    }

    public List<K2639217_StockMovement> findMovementsByProduct(Connection connection, long productId) throws SQLException {
        return movementRepository.findMovementsByProduct(connection, productId);
    }

    public List<K2639217_StockMovement> findMovementsByCategory(Connection connection, String categoryCode) throws SQLException {
        return movementRepository.findMovementsByCategory(connection, categoryCode);
    }

    public List<K2639217_StockMovement> findMovementsByType(Connection connection, String movementType) throws SQLException {
        return movementRepository.findMovementsByType(connection, movementType);
    }
}
