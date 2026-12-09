package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable data transfer model for the Administrator Dashboard (M13).
 */
public final class K2639217_AdminDashboardData {

    private final int totalActiveProducts;
    private final int inStockProducts;
    private final int lowStockProducts;
    private final int outOfStockProducts;
    private final int totalCategories;
    private final int totalRegisteredCustomers;

    private final int totalOrders;
    private final int confirmedOrders;
    private final int processingOrders;
    private final int packedOrders;
    private final int outForDeliveryOrders;
    private final int deliveredOrders;
    private final int cancelledOrders;
    private final int activePendingOrders;
    private final int todaysNewOrders;
    private final int todaysScheduledDeliveries;
    private final int upcomingDeliveries;
    private final int overdueDeliveries;

    private final BigDecimal totalCollectedRevenue;
    private final BigDecimal todaysCollectedRevenue;
    private final BigDecimal currentMonthCollectedRevenue;
    private final BigDecimal totalOutstandingCod;

    private final List<K2639217_Order> recentOrders;
    private final List<K2639217_Product> inventoryAlerts;
    private final List<K2639217_StockMovement> recentStockMovements;
    private final List<K2639217_Order> deliverySchedule;

    private final Map<LocalDate, Integer> weeklyOrderCounts;
    private final Map<LocalDate, BigDecimal> weeklyRevenue;
    private final Map<K2639217_OrderStatus, Integer> orderStatusDistribution;
    private final Map<String, Integer> categoryProductDistribution;
    private final LocalDateTime refreshedAt;

    public K2639217_AdminDashboardData(
            int totalActiveProducts, int inStockProducts, int lowStockProducts, int outOfStockProducts,
            int totalCategories, int totalRegisteredCustomers,
            int totalOrders, int confirmedOrders, int processingOrders, int packedOrders,
            int outForDeliveryOrders, int deliveredOrders, int cancelledOrders, int activePendingOrders,
            int todaysNewOrders, int todaysScheduledDeliveries, int upcomingDeliveries, int overdueDeliveries,
            BigDecimal totalCollectedRevenue, BigDecimal todaysCollectedRevenue,
            BigDecimal currentMonthCollectedRevenue, BigDecimal totalOutstandingCod,
            List<K2639217_Order> recentOrders, List<K2639217_Product> inventoryAlerts,
            List<K2639217_StockMovement> recentStockMovements, List<K2639217_Order> deliverySchedule,
            Map<LocalDate, Integer> weeklyOrderCounts, Map<LocalDate, BigDecimal> weeklyRevenue,
            Map<K2639217_OrderStatus, Integer> orderStatusDistribution,
            Map<String, Integer> categoryProductDistribution, LocalDateTime refreshedAt) {
        this.totalActiveProducts = totalActiveProducts;
        this.inStockProducts = inStockProducts;
        this.lowStockProducts = lowStockProducts;
        this.outOfStockProducts = outOfStockProducts;
        this.totalCategories = totalCategories;
        this.totalRegisteredCustomers = totalRegisteredCustomers;
        this.totalOrders = totalOrders;
        this.confirmedOrders = confirmedOrders;
        this.processingOrders = processingOrders;
        this.packedOrders = packedOrders;
        this.outForDeliveryOrders = outForDeliveryOrders;
        this.deliveredOrders = deliveredOrders;
        this.cancelledOrders = cancelledOrders;
        this.activePendingOrders = activePendingOrders;
        this.todaysNewOrders = todaysNewOrders;
        this.todaysScheduledDeliveries = todaysScheduledDeliveries;
        this.upcomingDeliveries = upcomingDeliveries;
        this.overdueDeliveries = overdueDeliveries;
        this.totalCollectedRevenue = scale2(totalCollectedRevenue);
        this.todaysCollectedRevenue = scale2(todaysCollectedRevenue);
        this.currentMonthCollectedRevenue = scale2(currentMonthCollectedRevenue);
        this.totalOutstandingCod = scale2(totalOutstandingCod);
        this.recentOrders = recentOrders == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(recentOrders));
        this.inventoryAlerts = inventoryAlerts == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(inventoryAlerts));
        this.recentStockMovements = recentStockMovements == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(recentStockMovements));
        this.deliverySchedule = deliverySchedule == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(deliverySchedule));
        this.weeklyOrderCounts = weeklyOrderCounts == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(weeklyOrderCounts));
        this.weeklyRevenue = weeklyRevenue == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(weeklyRevenue));
        this.orderStatusDistribution = orderStatusDistribution == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(orderStatusDistribution));
        this.categoryProductDistribution = categoryProductDistribution == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(categoryProductDistribution));
        this.refreshedAt = refreshedAt;
    }

    private static BigDecimal scale2(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : v.setScale(2, RoundingMode.HALF_UP);
    }

    public int getTotalActiveProducts() { return totalActiveProducts; }
    public int getInStockProducts() { return inStockProducts; }
    public int getLowStockProducts() { return lowStockProducts; }
    public int getOutOfStockProducts() { return outOfStockProducts; }
    public int getTotalCategories() { return totalCategories; }
    public int getTotalRegisteredCustomers() { return totalRegisteredCustomers; }
    public int getTotalOrders() { return totalOrders; }
    public int getConfirmedOrders() { return confirmedOrders; }
    public int getProcessingOrders() { return processingOrders; }
    public int getPackedOrders() { return packedOrders; }
    public int getOutForDeliveryOrders() { return outForDeliveryOrders; }
    public int getDeliveredOrders() { return deliveredOrders; }
    public int getCancelledOrders() { return cancelledOrders; }
    public int getActivePendingOrders() { return activePendingOrders; }
    public int getTodaysNewOrders() { return todaysNewOrders; }
    public int getTodaysScheduledDeliveries() { return todaysScheduledDeliveries; }
    public int getUpcomingDeliveries() { return upcomingDeliveries; }
    public int getOverdueDeliveries() { return overdueDeliveries; }
    public BigDecimal getTotalCollectedRevenue() { return totalCollectedRevenue; }
    public BigDecimal getTodaysCollectedRevenue() { return todaysCollectedRevenue; }
    public BigDecimal getCurrentMonthCollectedRevenue() { return currentMonthCollectedRevenue; }
    public BigDecimal getTotalOutstandingCod() { return totalOutstandingCod; }
    public List<K2639217_Order> getRecentOrders() { return recentOrders; }
    public List<K2639217_Product> getInventoryAlerts() { return inventoryAlerts; }
    public List<K2639217_StockMovement> getRecentStockMovements() { return recentStockMovements; }
    public List<K2639217_Order> getDeliverySchedule() { return deliverySchedule; }
    public Map<LocalDate, Integer> getWeeklyOrderCounts() { return weeklyOrderCounts; }
    public Map<LocalDate, BigDecimal> getWeeklyRevenue() { return weeklyRevenue; }
    public Map<K2639217_OrderStatus, Integer> getOrderStatusDistribution() { return orderStatusDistribution; }
    public Map<String, Integer> getCategoryProductDistribution() { return categoryProductDistribution; }
    public LocalDateTime getRefreshedAt() { return refreshedAt; }
}
