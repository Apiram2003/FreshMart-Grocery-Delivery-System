package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.repository.K2639217_CategoryRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Reusable billing calculation service (M09).
 * Delegates calculation to {@link K2639217_BillingStrategy} and optionally fetches
 * live category business rules from {@link K2639217_CategoryRepository}.
 * Independent of Swing and does not persist orders, invoices, or payments.
 */
public class K2639217_BillingService {

    private final K2639217_BillingStrategy billingStrategy;
    private final K2639217_CategoryRepository categoryRepository;
    private final ConnectionSupplier connectionSupplier;

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection open() throws SQLException;
    }

    public K2639217_BillingService() {
        this(new K2639217_CategoryBasedBillingStrategy(),
                new K2639217_CategoryRepository(),
                () -> {
                    K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
                    config.load();
                    return new K2639217_DatabaseConnection(config).getConnection();
                });
    }

    public K2639217_BillingService(K2639217_BillingStrategy billingStrategy) {
        this(billingStrategy, new K2639217_CategoryRepository(), () -> {
            K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
            config.load();
            return new K2639217_DatabaseConnection(config).getConnection();
        });
    }

    public K2639217_BillingService(K2639217_BillingStrategy billingStrategy,
                                   K2639217_CategoryRepository categoryRepository,
                                   ConnectionSupplier connectionSupplier) {
        this.billingStrategy = Objects.requireNonNull(billingStrategy, "Billing strategy must not be null.");
        this.categoryRepository = Objects.requireNonNull(categoryRepository, "Category repository must not be null.");
        this.connectionSupplier = Objects.requireNonNull(connectionSupplier, "Connection supplier must not be null.");
    }

    /**
     * Pure calculation using the category rules already attached to each item's product.
     */
    public K2639217_BillingResult calculate(List<K2639217_CartItem> items) {
        return billingStrategy.calculate(items, Collections.emptyMap());
    }

    /**
     * Pure calculation using explicitly provided category rules keyed by category ID.
     */
    public K2639217_BillingResult calculate(List<K2639217_CartItem> items,
                                            Map<Long, K2639217_Category> categoryRulesById) {
        return billingStrategy.calculate(items, categoryRulesById);
    }

    /**
     * Pure calculation for a cart using the category rules attached to its items.
     */
    public K2639217_BillingResult calculate(K2639217_Cart cart) {
        if (cart == null) {
            return K2639217_BillingResult.empty(List.of("Shopping cart is empty."));
        }
        return billingStrategy.calculate(cart.getItems(), Collections.emptyMap());
    }

    /**
     * Calculates billing using live category rules fetched from MariaDB.
     */
    public K2639217_BillingResult calculateWithLatestCategoryRules(K2639217_Cart cart) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return calculateWithLatestCategoryRules(connection, cart);
        }
    }

    /**
     * Caller-owned connection variant that loads live category rules from MariaDB
     * and computes the billing result without committing or closing the connection.
     */
    public K2639217_BillingResult calculateWithLatestCategoryRules(Connection connection,
                                                                 K2639217_Cart cart) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (cart == null || cart.getItems().isEmpty()) {
            return K2639217_BillingResult.empty(List.of("Shopping cart is empty."));
        }
        List<K2639217_Category> categories = categoryRepository.findAll(connection);
        Map<Long, K2639217_Category> rulesById = new HashMap<>();
        for (K2639217_Category category : categories) {
            rulesById.put(category.getId(), category);
        }
        return billingStrategy.calculate(cart.getItems(), rulesById);
    }
}
