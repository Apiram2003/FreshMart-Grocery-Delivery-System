package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_Category;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.session.K2639217_SessionManager;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;

/**
 * Service layer for category management operations (M04).
 * Enforces administrator authorization via {@link K2639217_SessionManager}
 * and validates BigDecimal monetary and percentage rules without Swing UI dependencies.
 */
public class K2639217_CategoryService {

    private static final BigDecimal MAX_MONETARY_VALUE = new BigDecimal("99999999.99");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final K2639217_CategoryRepository categoryRepository;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CategoryService(K2639217_CategoryRepository categoryRepository) {
        this(categoryRepository, K2639217_SessionManager.getInstance());
    }

    public K2639217_CategoryService(K2639217_CategoryRepository categoryRepository,
                                    K2639217_SessionManager sessionManager) {
        this.categoryRepository = Objects.requireNonNull(categoryRepository, "CategoryRepository must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    public List<K2639217_Category> listCategories(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        return categoryRepository.findAll(connection);
    }

    public K2639217_Category getCategoryById(Connection connection, long id) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        return categoryRepository.findById(connection, id);
    }

    public K2639217_Category getCategoryByPrefix(Connection connection, String codePrefix) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        return categoryRepository.findByPrefix(connection, codePrefix);
    }

    public boolean updateCategoryDescription(Connection connection, String codePrefix,
                                             String newDescription) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (newDescription == null || newDescription.trim().isEmpty()) {
            throw new IllegalArgumentException("Category description cannot be empty.");
        }
        if (newDescription.trim().length() > 200) {
            throw new IllegalArgumentException("Category description must not exceed 200 characters.");
        }
        requireExistingCategory(connection, codePrefix);
        return categoryRepository.updateDescription(connection, codePrefix, newDescription.trim());
    }

    public boolean updateMinimumOrder(Connection connection, String codePrefix,
                                      BigDecimal newMinimumOrder) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (newMinimumOrder == null || newMinimumOrder.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Minimum order value must be positive.");
        }
        if (newMinimumOrder.scale() > 2) {
            throw new IllegalArgumentException("Minimum order value must have at most two decimal places.");
        }
        if (newMinimumOrder.compareTo(MAX_MONETARY_VALUE) > 0) {
            throw new IllegalArgumentException("Minimum order value is too large.");
        }
        requireExistingCategory(connection, codePrefix);
        return categoryRepository.updateMinimumOrder(connection, codePrefix, newMinimumOrder);
    }

    public boolean updateDeliveryFee(Connection connection, String codePrefix,
                                     BigDecimal newDeliveryFee) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (newDeliveryFee == null || newDeliveryFee.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Delivery fee must be non-negative.");
        }
        if (newDeliveryFee.scale() > 2) {
            throw new IllegalArgumentException("Delivery fee must have at most two decimal places.");
        }
        if (newDeliveryFee.compareTo(MAX_MONETARY_VALUE) > 0) {
            throw new IllegalArgumentException("Delivery fee is too large.");
        }
        requireExistingCategory(connection, codePrefix);
        return categoryRepository.updateDeliveryFee(connection, codePrefix, newDeliveryFee);
    }

    public boolean updateDiscount(Connection connection, String codePrefix,
                                  BigDecimal newDiscount) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (newDiscount == null || newDiscount.compareTo(BigDecimal.ZERO) < 0
                || newDiscount.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException("Discount percentage must be between 0 and 100.");
        }
        if (newDiscount.scale() > 2) {
            throw new IllegalArgumentException("Discount percentage must have at most two decimal places.");
        }
        requireExistingCategory(connection, codePrefix);
        return categoryRepository.updateDiscount(connection, codePrefix, newDiscount);
    }

    public boolean updateTax(Connection connection, String codePrefix,
                             BigDecimal newTax) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();

        if (newTax == null || newTax.compareTo(BigDecimal.ZERO) < 0
                || newTax.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException("Tax percentage must be between 0 and 100.");
        }
        if (newTax.scale() > 2) {
            throw new IllegalArgumentException("Tax percentage must have at most two decimal places.");
        }
        requireExistingCategory(connection, codePrefix);
        return categoryRepository.updateTax(connection, codePrefix, newTax);
    }

    private void requireExistingCategory(Connection connection, String codePrefix) throws SQLException {
        if (codePrefix == null || codePrefix.isBlank()
                || categoryRepository.findByPrefix(connection, codePrefix) == null) {
            throw new IllegalArgumentException("Category not found with code prefix: " + codePrefix);
        }
    }

    public List<K2639217_Category> listCategories() throws SQLException {
        try (Connection connection = openConnection()) {
            return listCategories(connection);
        }
    }

    public K2639217_Category getCategoryByPrefix(String codePrefix) throws SQLException {
        try (Connection connection = openConnection()) {
            return getCategoryByPrefix(connection, codePrefix);
        }
    }

    /** Updates all editable category rules in a single atomic service-owned transaction. */
    public boolean updateCategoryRules(String codePrefix, String newDescription,
                                       BigDecimal newMinimumOrder, BigDecimal newDeliveryFee,
                                       BigDecimal newDiscount, BigDecimal newTax) throws SQLException {
        sessionManager.requireAdministrator();
        try (Connection connection = openConnection()) {
            connection.setAutoCommit(false);
            try {
                updateCategoryDescription(connection, codePrefix, newDescription);
                updateMinimumOrder(connection, codePrefix, newMinimumOrder);
                updateDeliveryFee(connection, codePrefix, newDeliveryFee);
                updateDiscount(connection, codePrefix, newDiscount);
                updateTax(connection, codePrefix, newTax);
                connection.commit();
                return true;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            }
        }
    }

    private Connection openConnection() throws SQLException {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        return new K2639217_DatabaseConnection(config).getConnection();
    }
}
