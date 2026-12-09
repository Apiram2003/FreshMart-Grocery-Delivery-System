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
 * Immutable data transfer model for the Customer Dashboard (M13).
 * Scoped strictly to the authenticated customer's own records.
 */
public final class K2639217_CustomerDashboardData {

    private final long customerId;
    private final String customerName;
    private final int totalOrders;
    private final int activeOrders;
    private final int deliveredOrders;
    private final int cancelledOrders;
    private final int cartDistinctItems;
    private final int cartTotalUnits;
    private final BigDecimal completedSpending;
    private final BigDecimal totalSavings;
    private final BigDecimal outstandingCodAmount;
    private final K2639217_Order upcomingDelivery;
    private final boolean upcomingOverdue;
    private final K2639217_Order progressOrder;
    private final List<K2639217_Order> recentOrders;
    private final Map<LocalDate, Integer> weeklyOrderCounts;
    private final LocalDateTime refreshedAt;

    public K2639217_CustomerDashboardData(
            long customerId, String customerName,
            int totalOrders, int activeOrders, int deliveredOrders, int cancelledOrders,
            int cartDistinctItems, int cartTotalUnits,
            BigDecimal completedSpending, BigDecimal totalSavings, BigDecimal outstandingCodAmount,
            K2639217_Order upcomingDelivery, boolean upcomingOverdue,
            K2639217_Order progressOrder, List<K2639217_Order> recentOrders,
            Map<LocalDate, Integer> weeklyOrderCounts, LocalDateTime refreshedAt) {
        this.customerId = customerId;
        this.customerName = customerName;
        this.totalOrders = totalOrders;
        this.activeOrders = activeOrders;
        this.deliveredOrders = deliveredOrders;
        this.cancelledOrders = cancelledOrders;
        this.cartDistinctItems = cartDistinctItems;
        this.cartTotalUnits = cartTotalUnits;
        this.completedSpending = scale2(completedSpending);
        this.totalSavings = scale2(totalSavings);
        this.outstandingCodAmount = scale2(outstandingCodAmount);
        this.upcomingDelivery = upcomingDelivery;
        this.upcomingOverdue = upcomingOverdue;
        this.progressOrder = progressOrder;
        this.recentOrders = recentOrders == null ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(recentOrders));
        this.weeklyOrderCounts = weeklyOrderCounts == null ? Collections.emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<>(weeklyOrderCounts));
        this.refreshedAt = refreshedAt;
    }

    private static BigDecimal scale2(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : v.setScale(2, RoundingMode.HALF_UP);
    }

    public long getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public int getTotalOrders() { return totalOrders; }
    public int getActiveOrders() { return activeOrders; }
    public int getDeliveredOrders() { return deliveredOrders; }
    public int getCancelledOrders() { return cancelledOrders; }
    public int getCartDistinctItems() { return cartDistinctItems; }
    public int getCartTotalUnits() { return cartTotalUnits; }
    public BigDecimal getCompletedSpending() { return completedSpending; }
    public BigDecimal getTotalSavings() { return totalSavings; }
    public BigDecimal getOutstandingCodAmount() { return outstandingCodAmount; }
    public K2639217_Order getUpcomingDelivery() { return upcomingDelivery; }
    public boolean isUpcomingOverdue() { return upcomingOverdue; }
    public K2639217_Order getProgressOrder() { return progressOrder; }
    public List<K2639217_Order> getRecentOrders() { return recentOrders; }
    public Map<LocalDate, Integer> getWeeklyOrderCounts() { return weeklyOrderCounts; }
    public LocalDateTime getRefreshedAt() { return refreshedAt; }
}
