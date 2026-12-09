package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_AdminDashboardData;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_CustomerDashboardData;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_DashboardRepository;
import com.freshmart.session.K2639217_SessionManager;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

/**
 * Service layer for Role-Based Dashboards (M13).
 * Enforces strict RBAC for Administrator, Customer, and Guest dashboards using Asia/Colombo time.
 */
public class K2639217_DashboardService {

    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Colombo");

    private final K2639217_DashboardRepository dashboardRepository;
    private final K2639217_CategoryRepository categoryRepository;
    private final K2639217_SessionManager sessionManager;
    private final Clock clock;
    private final ConnectionSupplier connectionSupplier;

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection open() throws SQLException;
    }

    /** Public data transfer snapshot for Guest Dashboard (no private or admin data). */
    public static final class GuestDashboardData {
        private final List<K2639217_Category> categories;
        private final List<K2639217_Product> featuredInStockProducts;
        private final int guestCartDistinctItems;
        private final int guestCartUnits;
        private final BigDecimal guestCartEstimatedSubtotal;
        private final LocalDateTime refreshedAt;

        public GuestDashboardData(List<K2639217_Category> categories,
                                  List<K2639217_Product> featuredInStockProducts,
                                  int guestCartDistinctItems, int guestCartUnits,
                                  BigDecimal guestCartEstimatedSubtotal, LocalDateTime refreshedAt) {
            this.categories = categories;
            this.featuredInStockProducts = featuredInStockProducts;
            this.guestCartDistinctItems = guestCartDistinctItems;
            this.guestCartUnits = guestCartUnits;
            this.guestCartEstimatedSubtotal = guestCartEstimatedSubtotal;
            this.refreshedAt = refreshedAt;
        }

        public List<K2639217_Category> getCategories() { return categories; }
        public List<K2639217_Product> getFeaturedInStockProducts() { return featuredInStockProducts; }
        public int getGuestCartDistinctItems() { return guestCartDistinctItems; }
        public int getGuestCartUnits() { return guestCartUnits; }
        public BigDecimal getGuestCartEstimatedSubtotal() { return guestCartEstimatedSubtotal; }
        public LocalDateTime getRefreshedAt() { return refreshedAt; }
    }

    public K2639217_DashboardService() {
        this(new K2639217_DashboardRepository(),
                new K2639217_CategoryRepository(),
                K2639217_SessionManager.getInstance(),
                Clock.system(BUSINESS_ZONE),
                () -> {
                    K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
                    config.load();
                    return new K2639217_DatabaseConnection(config).getConnection();
                });
    }

    public K2639217_DashboardService(K2639217_DashboardRepository dashboardRepository,
                                     K2639217_CategoryRepository categoryRepository,
                                     K2639217_SessionManager sessionManager,
                                     Clock clock,
                                     ConnectionSupplier connectionSupplier) {
        this.dashboardRepository = Objects.requireNonNull(dashboardRepository);
        this.categoryRepository = Objects.requireNonNull(categoryRepository);
        this.sessionManager = Objects.requireNonNull(sessionManager);
        this.clock = Objects.requireNonNull(clock);
        this.connectionSupplier = Objects.requireNonNull(connectionSupplier);
    }

    public K2639217_AdminDashboardData getAdminDashboardData() throws SQLException {
        sessionManager.requireAdministrator();
        try (Connection connection = connectionSupplier.open()) {
            return getAdminDashboardData(connection);
        }
    }

    public K2639217_AdminDashboardData getAdminDashboardData(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        LocalDateTime refreshedAt = LocalDateTime.now(clock);
        return dashboardRepository.fetchAdminDashboardData(connection, today, now, refreshedAt);
    }

    public K2639217_CustomerDashboardData getCustomerDashboardData() throws SQLException {
        sessionManager.requireCustomer();
        try (Connection connection = connectionSupplier.open()) {
            return getCustomerDashboardData(connection);
        }
    }

    public K2639217_CustomerDashboardData getCustomerDashboardData(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        long customerId = sessionManager.getCustomerId();
        K2639217_Customer customer = sessionManager.getCurrentCustomer();
        String name = customer != null && customer.getFullName() != null
                ? customer.getFullName() : "Customer #" + customerId;
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        LocalDateTime refreshedAt = LocalDateTime.now(clock);
        return dashboardRepository.fetchCustomerDashboardData(
                connection, customerId, name, today, now, refreshedAt);
    }

    public GuestDashboardData getGuestDashboardData(K2639217_CartService cartService) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getGuestDashboardData(connection, cartService);
        }
    }

    public GuestDashboardData getGuestDashboardData(Connection connection,
                                                    K2639217_CartService cartService) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (!sessionManager.isGuest()) {
            throw new SecurityException("Guest session is required for guest dashboard.");
        }
        List<K2639217_Category> categories = categoryRepository.findAll(connection);
        List<K2639217_Product> featured = dashboardRepository.fetchPublicInStockSample(connection);

        int distinct = 0;
        int units = 0;
        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, java.math.RoundingMode.HALF_UP);
        if (cartService != null) {
            K2639217_Cart guestCart = cartService.getCart(connection);
            distinct = guestCart.getDistinctProductCount();
            units = guestCart.getTotalUnits();
            subtotal = guestCart.getEstimatedSubtotal();
        }
        return new GuestDashboardData(
                categories, featured, distinct, units, subtotal, LocalDateTime.now(clock));
    }
}
