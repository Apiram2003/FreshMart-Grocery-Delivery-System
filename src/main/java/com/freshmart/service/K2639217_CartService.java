package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.session.K2639217_SessionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Service layer for Shopping Cart management (M07).
 * Supports persistent customer carts in MariaDB, in-memory guest carts using LinkedHashMap,
 * atomic guest-to-customer transfer upon login, and live price/availability revalidation.
 * Never reserves or deducts product stock.
 */
public class K2639217_CartService {

    private final K2639217_CartRepository cartRepository;
    private final K2639217_ProductRepository productRepository;
    private final K2639217_SessionManager sessionManager;
    private final ConnectionSupplier connectionSupplier;
    private final K2639217_BillingService billingService;

    /** In-memory guest cart keyed by normalized uppercase product code to preserve insertion order. */
    private final Map<String, K2639217_CartItem> guestItems = new LinkedHashMap<>();

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection open() throws SQLException;
    }

    public static final class CartWithBilling {
        private final K2639217_Cart cart;
        private final K2639217_BillingResult billingResult;

        public CartWithBilling(K2639217_Cart cart, K2639217_BillingResult billingResult) {
            this.cart = Objects.requireNonNull(cart);
            this.billingResult = Objects.requireNonNull(billingResult);
        }

        public K2639217_Cart getCart() {
            return cart;
        }

        public K2639217_BillingResult getBillingResult() {
            return billingResult;
        }
    }

    public K2639217_CartService() {
        this(new K2639217_CartRepository(), new K2639217_ProductRepository(),
                K2639217_SessionManager.getInstance(), () -> {
                    K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
                    config.load();
                    return new K2639217_DatabaseConnection(config).getConnection();
                });
    }

    public K2639217_CartService(K2639217_CartRepository cartRepository,
                                K2639217_ProductRepository productRepository,
                                K2639217_SessionManager sessionManager,
                                ConnectionSupplier connectionSupplier) {
        this(cartRepository, productRepository, sessionManager, connectionSupplier,
                new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy(),
                        new K2639217_CategoryRepository(), connectionSupplier::open));
    }

    public K2639217_CartService(K2639217_CartRepository cartRepository,
                                K2639217_ProductRepository productRepository,
                                K2639217_SessionManager sessionManager,
                                ConnectionSupplier connectionSupplier,
                                K2639217_BillingService billingService) {
        this.cartRepository = Objects.requireNonNull(cartRepository);
        this.productRepository = Objects.requireNonNull(productRepository);
        this.sessionManager = Objects.requireNonNull(sessionManager);
        this.connectionSupplier = Objects.requireNonNull(connectionSupplier);
        this.billingService = Objects.requireNonNull(billingService);
    }

    public CartWithBilling getCartWithBillingPreview() throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getCartWithBillingPreview(connection);
        }
    }

    public CartWithBilling getCartWithBillingPreview(Connection connection) throws SQLException {
        K2639217_Cart cart = getCart(connection);
        K2639217_BillingResult billing = billingService.calculateWithLatestCategoryRules(connection, cart);
        return new CartWithBilling(cart, billing);
    }

    public K2639217_BillingResult calculateBillingPreview(K2639217_Cart cart) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return calculateBillingPreview(connection, cart);
        }
    }

    public K2639217_BillingResult calculateBillingPreview(Connection connection, K2639217_Cart cart) throws SQLException {
        return billingService.calculateWithLatestCategoryRules(connection, cart);
    }

    public K2639217_Cart getCart() throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getCart(connection);
        }
    }

    public K2639217_Cart getCart(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireCustomerOrGuest();

        if (sessionManager.isGuest()) {
            return buildRevalidatedGuestCart(connection);
        }

        long customerId = sessionManager.getCustomerId();
        K2639217_Cart cart = cartRepository.findCartByCustomerId(connection, customerId);
        if (cart == null) {
            cart = new K2639217_Cart();
            cart.setCustomerId(customerId);
            cart.setGuestCart(false);
            return cart;
        }
        List<K2639217_CartItem> items = cartRepository.findCartItems(connection, cart.getCartId());
        revalidateItems(items);
        cart.setItems(items);
        return cart;
    }

    public K2639217_Cart addItem(String productCode, int quantity) throws SQLException {
        if (sessionManager.isGuest()) {
            try (Connection connection = connectionSupplier.open()) {
                return addItem(connection, productCode, quantity);
            }
        }
        requireCustomerOrGuest();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                K2639217_Cart updated = addItem(connection, productCode, quantity);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public K2639217_Cart addItem(Connection connection, String productCode, int quantity) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireCustomerOrGuest();
        if (productCode == null || productCode.isBlank()) {
            throw new IllegalArgumentException("Product code is required.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be a positive integer.");
        }

        String normalizedCode = productCode.trim().toUpperCase();
        K2639217_Product product = productRepository.findByCode(connection, normalizedCode);
        validateProductEligibleForAddition(product);

        if (sessionManager.isGuest()) {
            synchronized (guestItems) {
                K2639217_CartItem existing = guestItems.get(normalizedCode);
                int currentQty = existing != null ? existing.getQuantity() : 0;
                int combinedQty = safeAddQuantity(currentQty, quantity);
                if (combinedQty > product.getStockQuantity()) {
                    throw new IllegalArgumentException("Requested total quantity (" + combinedQty
                            + ") exceeds available stock (" + product.getStockQuantity() + ").");
                }
                if (existing == null) {
                    K2639217_CartItem newItem = new K2639217_CartItem(
                            0L, 0L, product, combinedQty, product.getUnitPrice());
                    newItem.setPriceAcknowledged(true);
                    guestItems.put(normalizedCode, newItem);
                } else {
                    existing.setProduct(product);
                    existing.setQuantity(combinedQty);
                    existing.setLastSeenUnitPrice(product.getUnitPrice());
                    existing.setPriceChanged(false);
                    existing.setPriceAcknowledged(true);
                    existing.setPreviousUnitPrice(null);
                    existing.setAvailabilityWarning(null);
                }
            }
            return buildRevalidatedGuestCart(connection);
        }

        long customerId = sessionManager.getCustomerId();
        K2639217_Cart cart = cartRepository.findOrCreateCart(connection, customerId);
        int existingQty = cartRepository.findItemQuantity(connection, cart.getCartId(), product.getProductId());
        int combinedQty = safeAddQuantity(existingQty, quantity);
        if (combinedQty > product.getStockQuantity()) {
            throw new IllegalArgumentException("Requested total quantity (" + combinedQty
                    + ") exceeds available stock (" + product.getStockQuantity() + ").");
        }

        if (existingQty == 0) {
            cartRepository.insertCartItem(connection, cart.getCartId(),
                    product.getProductId(), combinedQty, product.getUnitPrice());
        } else {
            cartRepository.updateCartItemQuantityAndPrice(connection, cart.getCartId(),
                    product.getProductId(), combinedQty, product.getUnitPrice());
        }
        cartRepository.touchCartTimestamp(connection, cart.getCartId());
        return getCart(connection);
    }

    public K2639217_Cart updateItemQuantity(String productCode, int newQuantity) throws SQLException {
        if (sessionManager.isGuest()) {
            try (Connection connection = connectionSupplier.open()) {
                return updateItemQuantity(connection, productCode, newQuantity);
            }
        }
        requireCustomerOrGuest();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                K2639217_Cart updated = updateItemQuantity(connection, productCode, newQuantity);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public K2639217_Cart updateItemQuantity(Connection connection, String productCode, int newQuantity) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireCustomerOrGuest();
        if (productCode == null || productCode.isBlank()) {
            throw new IllegalArgumentException("Product code is required.");
        }
        if (newQuantity <= 0) {
            throw new IllegalArgumentException("Quantity must be a positive integer.");
        }

        String normalizedCode = productCode.trim().toUpperCase();
        K2639217_Product product = productRepository.findByCode(connection, normalizedCode);
        validateProductEligibleForAddition(product);
        if (newQuantity > product.getStockQuantity()) {
            throw new IllegalArgumentException("Requested quantity (" + newQuantity
                    + ") exceeds available stock (" + product.getStockQuantity() + ").");
        }

        if (sessionManager.isGuest()) {
            synchronized (guestItems) {
                K2639217_CartItem existing = guestItems.get(normalizedCode);
                if (existing == null) {
                    throw new IllegalArgumentException("Product is not in the guest cart: " + normalizedCode);
                }
                existing.setProduct(product);
                existing.setQuantity(newQuantity);
                existing.setLastSeenUnitPrice(product.getUnitPrice());
                existing.setPriceChanged(false);
                existing.setPriceAcknowledged(true);
                existing.setPreviousUnitPrice(null);
                existing.setAvailabilityWarning(null);
            }
            return buildRevalidatedGuestCart(connection);
        }

        long customerId = sessionManager.getCustomerId();
        K2639217_Cart cart = cartRepository.findCartByCustomerId(connection, customerId);
        if (cart == null || !cartRepository.itemExists(connection, cart.getCartId(), product.getProductId())) {
            throw new IllegalArgumentException("Product is not in your shopping cart: " + normalizedCode);
        }
        cartRepository.updateCartItemQuantityAndPrice(connection, cart.getCartId(),
                product.getProductId(), newQuantity, product.getUnitPrice());
        cartRepository.touchCartTimestamp(connection, cart.getCartId());
        return getCart(connection);
    }

    public K2639217_Cart removeItem(String productCode) throws SQLException {
        if (sessionManager.isGuest()) {
            try (Connection connection = connectionSupplier.open()) {
                return removeItem(connection, productCode);
            }
        }
        requireCustomerOrGuest();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                K2639217_Cart updated = removeItem(connection, productCode);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public K2639217_Cart removeItem(Connection connection, String productCode) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireCustomerOrGuest();
        if (productCode == null || productCode.isBlank()) {
            throw new IllegalArgumentException("Product code is required.");
        }
        String normalizedCode = productCode.trim().toUpperCase();

        if (sessionManager.isGuest()) {
            synchronized (guestItems) {
                guestItems.remove(normalizedCode);
            }
            return buildRevalidatedGuestCart(connection);
        }

        K2639217_Product product = productRepository.findByCode(connection, normalizedCode);
        if (product == null) {
            return getCart(connection);
        }
        long customerId = sessionManager.getCustomerId();
        K2639217_Cart cart = cartRepository.findCartByCustomerId(connection, customerId);
        if (cart != null) {
            cartRepository.removeCartItem(connection, cart.getCartId(), product.getProductId());
            cartRepository.touchCartTimestamp(connection, cart.getCartId());
        }
        return getCart(connection);
    }

    public K2639217_Cart clearCart() throws SQLException {
        if (sessionManager.isGuest()) {
            clearGuestCart();
            K2639217_Cart empty = new K2639217_Cart();
            empty.setGuestCart(true);
            return empty;
        }
        requireCustomerOrGuest();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                K2639217_Cart updated = clearCart(connection);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public K2639217_Cart clearCart(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireCustomerOrGuest();
        if (sessionManager.isGuest()) {
            clearGuestCart();
            K2639217_Cart empty = new K2639217_Cart();
            empty.setGuestCart(true);
            return empty;
        }

        long customerId = sessionManager.getCustomerId();
        K2639217_Cart cart = cartRepository.findCartByCustomerId(connection, customerId);
        if (cart != null) {
            cartRepository.clearCartItems(connection, cart.getCartId());
            cartRepository.touchCartTimestamp(connection, cart.getCartId());
        }
        return getCart(connection);
    }

    public K2639217_Cart acknowledgePriceChanges() throws SQLException {
        if (sessionManager.isGuest()) {
            try (Connection connection = connectionSupplier.open()) {
                return acknowledgePriceChanges(connection);
            }
        }
        requireCustomerOrGuest();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                K2639217_Cart updated = acknowledgePriceChanges(connection);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public K2639217_Cart acknowledgePriceChanges(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        requireCustomerOrGuest();

        if (sessionManager.isGuest()) {
            synchronized (guestItems) {
                for (K2639217_CartItem item : guestItems.values()) {
                    K2639217_Product latest = productRepository.findById(connection, item.getProduct().getProductId());
                    if (latest != null) {
                        item.setProduct(latest);
                    }
                    item.setLastSeenUnitPrice(item.getCurrentUnitPrice());
                    item.setPreviousUnitPrice(null);
                    item.setPriceChanged(false);
                    item.setPriceAcknowledged(true);
                }
            }
            return buildRevalidatedGuestCart(connection);
        }

        long customerId = sessionManager.getCustomerId();
        K2639217_Cart cart = cartRepository.findCartByCustomerId(connection, customerId);
        if (cart != null) {
            List<K2639217_CartItem> items = cartRepository.findCartItems(connection, cart.getCartId());
            for (K2639217_CartItem item : items) {
                cartRepository.updateCartItemUnitPrice(
                        connection, cart.getCartId(), item.getProduct().getProductId(), item.getCurrentUnitPrice());
            }
            cartRepository.touchCartTimestamp(connection, cart.getCartId());
        }
        return getCart(connection);
    }

    /**
     * Atomically transfers the in-memory guest cart into the authenticated customer's
     * persistent cart. Combines quantities for matching product IDs, preserves invalid or
     * excessive items with warnings for customer review, and clears the guest cart only
     * after the database transaction commits.
     */
    public K2639217_Cart transferGuestCartToCustomer() throws SQLException {
        sessionManager.requireCustomer();
        if (!hasGuestItems()) {
            return getCart();
        }
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                K2639217_Cart merged = transferGuestCartToCustomerInternal(connection);
                connection.commit();
                clearGuestCart();
                return merged;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    /**
     * Caller-owned transaction variant of guest-to-customer cart transfer.
     * Note: when using a caller-owned transaction, the caller must commit before
     * calling {@link #clearGuestCart()} if rollback safety is required.
     */
    public K2639217_Cart transferGuestCartToCustomer(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        K2639217_Cart merged = transferGuestCartToCustomerInternal(connection);
        clearGuestCart();
        return merged;
    }

    private K2639217_Cart transferGuestCartToCustomerInternal(Connection connection) throws SQLException {
        long customerId = sessionManager.getCustomerId();
        List<K2639217_CartItem> guestSnapshot;
        synchronized (guestItems) {
            if (guestItems.isEmpty()) {
                return getCart(connection);
            }
            guestSnapshot = new ArrayList<>(guestItems.values());
        }

        K2639217_Cart cart = cartRepository.findOrCreateCart(connection, customerId);
        List<K2639217_CartItem> existingItems = cartRepository.findCartItems(connection, cart.getCartId());
        Map<Long, K2639217_CartItem> existingByProductId = new LinkedHashMap<>();
        for (K2639217_CartItem existing : existingItems) {
            existingByProductId.put(existing.getProduct().getProductId(), existing);
        }

        for (K2639217_CartItem guestItem : guestSnapshot) {
            long productId = guestItem.getProduct().getProductId();
            K2639217_CartItem existing = existingByProductId.get(productId);
            if (existing != null) {
                int combinedQty = safeAddQuantity(existing.getQuantity(), guestItem.getQuantity());
                cartRepository.updateCartItemQuantityAndPrice(
                        connection, cart.getCartId(), productId, combinedQty, existing.getLastSeenUnitPrice());
            } else {
                cartRepository.insertCartItem(
                        connection, cart.getCartId(), productId,
                        guestItem.getQuantity(), guestItem.getLastSeenUnitPrice());
            }
        }
        cartRepository.touchCartTimestamp(connection, cart.getCartId());
        return getCart(connection);
    }

    public boolean hasGuestItems() {
        synchronized (guestItems) {
            return !guestItems.isEmpty();
        }
    }

    public int getGuestCartUnitCount() {
        synchronized (guestItems) {
            int total = 0;
            for (K2639217_CartItem item : guestItems.values()) {
                total += item.getQuantity();
            }
            return total;
        }
    }

    public void clearGuestCart() {
        synchronized (guestItems) {
            guestItems.clear();
        }
    }

    public int getActiveCartUnitCount() throws SQLException {
        if (sessionManager.isGuest()) {
            return getGuestCartUnitCount();
        }
        if (sessionManager.isCustomer()) {
            return getCart().getTotalUnits();
        }
        return 0;
    }

    private K2639217_Cart buildRevalidatedGuestCart(Connection connection) throws SQLException {
        K2639217_Cart cart = new K2639217_Cart();
        cart.setGuestCart(true);
        List<K2639217_CartItem> snapshot = new ArrayList<>();
        synchronized (guestItems) {
            for (K2639217_CartItem item : guestItems.values()) {
                K2639217_Product latest = productRepository.findById(connection, item.getProduct().getProductId());
                if (latest != null) {
                    item.setProduct(latest);
                }
                snapshot.add(item);
            }
        }
        revalidateItems(snapshot);
        cart.setItems(snapshot);
        return cart;
    }

    private void revalidateItems(List<K2639217_CartItem> items) {
        for (K2639217_CartItem item : items) {
            K2639217_Product product = item.getProduct();
            BigDecimal currentPrice = item.getCurrentUnitPrice();
            BigDecimal lastSeen = item.getLastSeenUnitPrice()
                    .setScale(2, RoundingMode.HALF_UP);

            if (lastSeen.compareTo(currentPrice) != 0) {
                item.setPreviousUnitPrice(lastSeen);
                item.setPriceChanged(true);
                item.setPriceAcknowledged(false);
            } else {
                item.setPreviousUnitPrice(null);
                item.setPriceChanged(false);
                item.setPriceAcknowledged(true);
            }

            if (product == null || !product.isActive()) {
                item.setAvailabilityWarning("Discontinued / removed from catalogue. Please remove this item.");
            } else {
                String status = product.computeEffectiveStockStatus();
                if ("Out of Stock".equals(status) || product.getStockQuantity() <= 0) {
                    item.setAvailabilityWarning("Out of Stock. Please remove this item.");
                } else if ("Low Stock".equals(status)) {
                    item.setAvailabilityWarning("Low Stock (" + product.getStockQuantity()
                            + " left) — not eligible for order. Please remove.");
                } else if (item.getQuantity() > product.getStockQuantity()) {
                    item.setAvailabilityWarning("Requested " + item.getQuantity()
                            + " exceeds available stock (" + product.getStockQuantity() + "). Reduce quantity.");
                } else {
                    item.setAvailabilityWarning(null);
                }
            }
        }
    }

    private void validateProductEligibleForAddition(K2639217_Product product) {
        if (product == null) {
            throw new IllegalArgumentException("Product not found.");
        }
        if (!product.isActive()) {
            throw new IllegalArgumentException("Product '" + product.getProductName() + "' is no longer active.");
        }
        String effectiveStatus = product.computeEffectiveStockStatus();
        if (!"In Stock".equals(effectiveStatus) || product.getStockQuantity() <= 0) {
            throw new IllegalArgumentException("Only In Stock products can be added to the cart. Current status: "
                    + effectiveStatus + ".");
        }
    }

    private int safeAddQuantity(int currentQty, int addedQty) {
        try {
            return Math.addExact(currentQty, addedQty);
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException("Combined quantity exceeds maximum integer limit.");
        }
    }

    private void requireCustomerOrGuest() {
        if (!sessionManager.isCustomer() && !sessionManager.isGuest()) {
            throw new SecurityException("Only customers and guests can access the shopping cart.");
        }
    }
}
