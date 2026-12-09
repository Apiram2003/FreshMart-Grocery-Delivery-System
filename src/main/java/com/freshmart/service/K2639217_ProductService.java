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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
    public static final int DEFAULT_CATALOGUE_PAGE_SIZE = 20;
    private static final Set<String> SUPPORTED_UNITS = Set.of(
            "KG", "PIECE", "LITRE", "PACKET", "BOTTLE", "BOX", "GRAM"
    );

    public enum SortOption {
        DEFAULT("Default Sequence"),
        NAME_ASC("Name (A-Z)"),
        NAME_DESC("Name (Z-A)"),
        PRICE_ASC("Price (Low to High)"),
        PRICE_DESC("Price (High to Low)"),
        STOCK_QTY_DESC("Stock Quantity (High to Low)"),
        STOCK_QTY_ASC("Stock Quantity (Low to High)");

        private final String displayName;

        SortOption(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    public static final class CataloguePage {
        private final List<K2639217_Product> items;
        private final int currentPage;
        private final int pageSize;
        private final int totalItems;
        private final int totalPages;

        public CataloguePage(List<K2639217_Product> items, int currentPage, int pageSize,
                             int totalItems, int totalPages) {
            this.items = new ArrayList<>(items);
            this.currentPage = currentPage;
            this.pageSize = pageSize;
            this.totalItems = totalItems;
            this.totalPages = totalPages;
        }

        public List<K2639217_Product> getItems() {
            return new ArrayList<>(items);
        }

        public int getCurrentPage() {
            return currentPage;
        }

        public int getPageSize() {
            return pageSize;
        }

        public int getTotalItems() {
            return totalItems;
        }

        public int getTotalPages() {
            return totalPages;
        }
    }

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

    /**
     * Builds an O(1) HashMap index keyed by normalized uppercase product code.
     */
    public Map<String, K2639217_Product> buildProductCodeMap(List<K2639217_Product> products) {
        Map<String, K2639217_Product> codeMap = new HashMap<>();
        if (products == null) {
            return codeMap;
        }
        for (K2639217_Product product : products) {
            if (product != null && product.getProductCode() != null) {
                codeMap.put(product.getProductCode().trim().toUpperCase(), product);
            }
        }
        return codeMap;
    }

    /**
     * Performs an O(1) average-time exact public product code lookup using a HashMap.
     */
    public K2639217_Product findExactByCodeInCatalogue(List<K2639217_Product> products, String productCode) {
        if (productCode == null || productCode.isBlank()) {
            return null;
        }
        return buildProductCodeMap(products).get(productCode.trim().toUpperCase());
    }

    /**
     * Performs an O(n) linear scan for case-insensitive partial product name matching.
     */
    public List<K2639217_Product> searchByPartialNameLinear(List<K2639217_Product> products, String partialName) {
        List<K2639217_Product> matches = new ArrayList<>();
        if (products == null) {
            return matches;
        }
        if (partialName == null || partialName.isBlank()) {
            matches.addAll(products);
            return matches;
        }
        String term = partialName.trim().toLowerCase();
        for (K2639217_Product product : products) {
            if (product != null && product.getProductName() != null
                    && product.getProductName().toLowerCase().contains(term)) {
                matches.add(product);
            }
        }
        return matches;
    }

    /**
     * Browses active products (soft_delete = 0) with exact code HashMap lookup,
     * linear partial name search, category/stock/price filters, Comparator sorting,
     * and 20-item pagination. Accessible to Customers and Guests.
     */
    public CataloguePage browseCatalogue(Connection connection, String searchTerm,
                                         String categoryCode, String stockStatus,
                                         BigDecimal minPrice, BigDecimal maxPrice,
                                         SortOption sortOption, int page) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (minPrice != null && minPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Minimum price cannot be negative.");
        }
        if (maxPrice != null && maxPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Maximum price cannot be negative.");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("Minimum price cannot exceed maximum price.");
        }

        List<K2639217_Product> activeProducts = new ArrayList<>(productRepository.findAll(connection, false));
        List<K2639217_Product> matched;

        if (searchTerm != null && !searchTerm.isBlank()) {
            String trimmed = searchTerm.trim();
            K2639217_Product exactMatch = findExactByCodeInCatalogue(activeProducts, trimmed);
            if (exactMatch != null) {
                matched = new ArrayList<>();
                matched.add(exactMatch);
            } else {
                matched = searchByPartialNameLinear(activeProducts, trimmed);
            }
        } else {
            matched = new ArrayList<>(activeProducts);
        }

        List<K2639217_Product> filtered = new ArrayList<>();
        String targetCategory = (categoryCode == null || categoryCode.isBlank()) ? null : categoryCode.trim();
        String targetStockDb = (stockStatus == null || stockStatus.isBlank())
                ? null : K2639217_Product.toDbStockStatus(stockStatus);

        for (K2639217_Product p : matched) {
            if (!p.isActive()) {
                continue;
            }
            if (targetCategory != null && (p.getCategory() == null
                    || !p.getCategory().getCodePrefix().equalsIgnoreCase(targetCategory))) {
                continue;
            }
            if (targetStockDb != null
                    && !K2639217_Product.toDbStockStatus(p.computeEffectiveStockStatus()).equals(targetStockDb)) {
                continue;
            }
            if (minPrice != null && p.getUnitPrice().compareTo(minPrice) < 0) {
                continue;
            }
            if (maxPrice != null && p.getUnitPrice().compareTo(maxPrice) > 0) {
                continue;
            }
            filtered.add(p);
        }

        SortOption effectiveSort = sortOption != null ? sortOption : SortOption.DEFAULT;
        filtered.sort(comparatorFor(effectiveSort));

        int totalItems = filtered.size();
        int totalPages = totalItems == 0 ? 1 : (int) Math.ceil((double) totalItems / DEFAULT_CATALOGUE_PAGE_SIZE);
        int safePage = Math.max(1, Math.min(page, totalPages));
        int fromIndex = (safePage - 1) * DEFAULT_CATALOGUE_PAGE_SIZE;
        int toIndex = Math.min(fromIndex + DEFAULT_CATALOGUE_PAGE_SIZE, totalItems);

        List<K2639217_Product> pageItems = totalItems == 0
                ? new ArrayList<>()
                : new ArrayList<>(filtered.subList(fromIndex, toIndex));

        return new CataloguePage(pageItems, safePage, DEFAULT_CATALOGUE_PAGE_SIZE, totalItems, totalPages);
    }

    public CataloguePage browseCatalogue(String searchTerm, String categoryCode,
                                         String stockStatus, BigDecimal minPrice,
                                         BigDecimal maxPrice, SortOption sortOption,
                                         int page) throws SQLException {
        try (Connection connection = openConnection()) {
            return browseCatalogue(connection, searchTerm, categoryCode, stockStatus,
                    minPrice, maxPrice, sortOption, page);
        }
    }

    private Comparator<K2639217_Product> comparatorFor(SortOption sortOption) {
        switch (sortOption) {
            case NAME_ASC:
                return Comparator.comparing(K2639217_Product::getProductName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparingLong(K2639217_Product::getProductId);
            case NAME_DESC:
                return Comparator.comparing(K2639217_Product::getProductName, String.CASE_INSENSITIVE_ORDER)
                        .reversed()
                        .thenComparingLong(K2639217_Product::getProductId);
            case PRICE_ASC:
                return Comparator.comparing(K2639217_Product::getUnitPrice)
                        .thenComparing(K2639217_Product::getProductName, String.CASE_INSENSITIVE_ORDER);
            case PRICE_DESC:
                return Comparator.comparing(K2639217_Product::getUnitPrice).reversed()
                        .thenComparing(K2639217_Product::getProductName, String.CASE_INSENSITIVE_ORDER);
            case STOCK_QTY_DESC:
                return Comparator.comparingInt(K2639217_Product::getStockQuantity).reversed()
                        .thenComparing(K2639217_Product::getProductName, String.CASE_INSENSITIVE_ORDER);
            case STOCK_QTY_ASC:
                return Comparator.comparingInt(K2639217_Product::getStockQuantity)
                        .thenComparing(K2639217_Product::getProductName, String.CASE_INSENSITIVE_ORDER);
            case DEFAULT:
            default:
                return Comparator.comparingLong(K2639217_Product::getProductId);
        }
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
