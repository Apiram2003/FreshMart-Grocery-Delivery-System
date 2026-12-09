package com.freshmart.cli;

import com.freshmart.model.K2639217_AdminDashboardData;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CustomerDashboardData;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_OrderStatusHistory;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_DashboardService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Terminal presentation handler for M13 Role-Based Dashboards
 * (Administrator, Customer, and Guest). Reuses K2639217_DashboardService
 * and renders ASCII tables and bar summaries without Swing or JFreeChart.
 */
public class K2639217_CliDashboardHandler {

    /** Exit actions returned to K2639217_CliApplication for iterative navigation. */
    public enum DashboardExitAction {
        BACK,
        ADMIN_PRODUCTS,
        ADMIN_INVENTORY,
        ADMIN_ORDERS,
        CUSTOMER_BROWSE,
        CUSTOMER_CART,
        CUSTOMER_ORDERS,
        GUEST_BROWSE,
        GUEST_CART,
        GUEST_SIGN_IN,
        GUEST_REGISTER
    }

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_DashboardService dashboardService;
    private final K2639217_CartService cartService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliDashboardHandler(K2639217_CliInput input,
                                        K2639217_CliFormatter formatter,
                                        PrintStream out,
                                        K2639217_DashboardService dashboardService,
                                        K2639217_CartService cartService,
                                        K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.dashboardService = Objects.requireNonNull(dashboardService, "DashboardService must not be null.");
        this.cartService = Objects.requireNonNull(cartService, "CartService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Iterative Administrator Dashboard with refresh and management shortcuts. */
    public DashboardExitAction runAdminDashboard() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return DashboardExitAction.BACK;
        }
        while (sessionManager.isAdministrator()) {
            try {
                K2639217_AdminDashboardData data = dashboardService.getAdminDashboardData();
                renderAdminDashboard(data);
            } catch (SecurityException ex) {
                formatter.printError(ex.getMessage());
                return DashboardExitAction.BACK;
            } catch (SQLException ex) {
                formatter.printError("Unable to load Administrator Dashboard due to a database error.");
            }

            out.println("[1] Refresh Dashboard  [2] Product Management  [3] Inventory Management  [4] Order Management  [0] Back");
            int choice = input.readMenuChoice("Select an option [0-4]: ", 0, 4);
            switch (choice) {
                case 1:
                    break;
                case 2:
                    return DashboardExitAction.ADMIN_PRODUCTS;
                case 3:
                    return DashboardExitAction.ADMIN_INVENTORY;
                case 4:
                    return DashboardExitAction.ADMIN_ORDERS;
                case 0:
                    return DashboardExitAction.BACK;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
        return DashboardExitAction.BACK;
    }

    private void renderAdminDashboard(K2639217_AdminDashboardData d) {
        out.println();
        out.println("========================================");
        out.println("        ADMINISTRATOR DASHBOARD");
        out.println("========================================");
        out.println("Refreshed At (Asia/Colombo): " + formatter.formatDateTime(d.getRefreshedAt()));

        formatter.printSectionHeader("STORE & INVENTORY OVERVIEW");
        out.println("Active Products:      " + d.getTotalActiveProducts()
                + " (In Stock: " + d.getInStockProducts()
                + ", Low Stock: " + d.getLowStockProducts()
                + ", Out of Stock: " + d.getOutOfStockProducts() + ")");
        out.println("Total Categories:     " + d.getTotalCategories()
                + " | Registered Customers: " + d.getTotalRegisteredCustomers());

        List<String[]> catRows = new ArrayList<>();
        for (Map.Entry<String, Integer> e : d.getCategoryProductDistribution().entrySet()) {
            catRows.add(new String[]{e.getKey(), String.valueOf(e.getValue())});
        }
        formatter.printTable(new String[]{"Category", "Active Products"}, catRows, "No category distribution.");

        formatter.printSectionHeader("REVENUE & COD SUMMARY (Delivered & Paid Only)");
        out.println("Total Collected Revenue:   " + formatter.formatCurrency(d.getTotalCollectedRevenue()));
        out.println("Today's Collected Revenue: " + formatter.formatCurrency(d.getTodaysCollectedRevenue()));
        out.println("Current Month Revenue:     " + formatter.formatCurrency(d.getCurrentMonthCollectedRevenue()));
        out.println("Total Outstanding COD:     " + formatter.formatCurrency(d.getTotalOutstandingCod()));

        formatter.printSectionHeader("ORDER & DELIVERY SUMMARY");
        out.println("Total Orders: " + d.getTotalOrders()
                + " | Active Pending: " + d.getActivePendingOrders()
                + " | Today's New: " + d.getTodaysNewOrders());
        out.println("Today's Deliveries: " + d.getTodaysScheduledDeliveries()
                + " | Upcoming: " + d.getUpcomingDeliveries()
                + " | Overdue: " + d.getOverdueDeliveries());

        int totalOrders = d.getTotalOrders();
        List<String[]> statusRows = new ArrayList<>();
        for (K2639217_OrderStatus st : K2639217_OrderStatus.values()) {
            int count = d.getOrderStatusDistribution().getOrDefault(st, 0);
            statusRows.add(new String[]{
                    st.getDisplayName(),
                    String.valueOf(count),
                    asciiBar(count, totalOrders)
            });
        }
        formatter.printTable(new String[]{"Order Status", "Count", "Distribution"}, statusRows, "No orders.");

        List<String[]> weekRows = new ArrayList<>();
        for (Map.Entry<LocalDate, Integer> e : d.getWeeklyOrderCounts().entrySet()) {
            BigDecimal rev = d.getWeeklyRevenue().getOrDefault(e.getKey(), BigDecimal.ZERO);
            weekRows.add(new String[]{
                    formatter.formatDate(e.getKey()),
                    String.valueOf(e.getValue()),
                    formatter.formatCurrency(rev)
            });
        }
        formatter.printSectionHeader("LAST 7 CALENDAR DAYS ACTIVITY");
        formatter.printTable(new String[]{"Date", "Orders", "Collected Revenue"}, weekRows, "No weekly activity.");

        formatter.printSectionHeader("INVENTORY ALERTS (Up to 8 Low/Out of Stock)");
        List<String[]> alertRows = new ArrayList<>();
        for (K2639217_Product p : d.getInventoryAlerts()) {
            alertRows.add(new String[]{
                    p.getProductCode(),
                    K2639217_CliFormatter.truncate(p.getProductName(), 24),
                    p.getCategory() != null ? p.getCategory().getCategoryName() : "-",
                    String.valueOf(p.getStockQuantity()),
                    String.valueOf(p.getLowStockThreshold()),
                    p.computeEffectiveStockStatus()
            });
        }
        formatter.printTable(
                new String[]{"Code", "Product", "Category", "Qty", "Threshold", "Effective Status"},
                alertRows,
                "No low-stock or out-of-stock alerts.");

        formatter.printSectionHeader("RECENT ORDERS (Latest 5)");
        List<String[]> orderRows = new ArrayList<>();
        for (K2639217_Order o : d.getRecentOrders()) {
            orderRows.add(new String[]{
                    o.getOrderCode(),
                    K2639217_CliFormatter.truncate(o.getCustomerName(), 20),
                    formatter.formatDate(o.getOrderDate()),
                    formatter.formatCurrency(o.getFinalPayable()),
                    formatter.formatOrderStatus(o.getStatus()),
                    formatter.formatPaymentStatus(o.getPaymentStatus())
            });
        }
        formatter.printTable(
                new String[]{"Order No", "Customer", "Date", "Payable", "Status", "Payment"},
                orderRows,
                "No recent orders.");

        formatter.printSectionHeader("RECENT STOCK MOVEMENTS");
        List<String[]> movRows = new ArrayList<>();
        for (K2639217_StockMovement m : d.getRecentStockMovements()) {
            String delta = m.getQuantityChange() >= 0 ? "+" + m.getQuantityChange() : String.valueOf(m.getQuantityChange());
            movRows.add(new String[]{
                    m.getProductCode() != null ? m.getProductCode() : "#" + m.getProductId(),
                    m.getMovementType() != null ? m.getMovementType().name() : "-",
                    delta,
                    formatter.formatDateTime(m.getTimestamp())
            });
        }
        formatter.printTable(new String[]{"Product", "Type", "Change", "Timestamp"}, movRows, "No recent stock movements.");

        formatter.printSectionHeader("DELIVERY SCHEDULE");
        LocalDate today = LocalDate.now(K2639217_DashboardService.BUSINESS_ZONE);
        LocalTime nowTime = LocalTime.now(K2639217_DashboardService.BUSINESS_ZONE);
        List<String[]> schedRows = new ArrayList<>();
        for (K2639217_Order o : d.getDeliverySchedule()) {
            schedRows.add(new String[]{
                    o.getOrderCode(),
                    K2639217_CliFormatter.truncate(o.getCustomerName(), 20),
                    formatter.formatDate(o.getDeliveryDate()),
                    o.getDeliverySlotName() != null
                            ? K2639217_DeliveryTimeSlot.formatSlotLabel(o.getDeliverySlotName()) : "-",
                    formatter.formatOrderStatus(o.getStatus()),
                    o.isOverdue(today, nowTime) ? "OVERDUE" : "-"
            });
        }
        formatter.printTable(
                new String[]{"Order No", "Customer", "Delivery Date", "Slot", "Status", "Overdue"},
                schedRows,
                "No scheduled deliveries.");
    }

    /** Iterative Customer Dashboard with refresh and shopping/order shortcuts. */
    public DashboardExitAction runCustomerDashboard() {
        if (!sessionManager.isCustomer()) {
            formatter.printError("Authenticated customer access is required.");
            return DashboardExitAction.BACK;
        }
        while (sessionManager.isCustomer()) {
            try {
                K2639217_CustomerDashboardData data = dashboardService.getCustomerDashboardData();
                renderCustomerDashboard(data);
            } catch (SecurityException ex) {
                formatter.printError(ex.getMessage());
                return DashboardExitAction.BACK;
            } catch (SQLException ex) {
                formatter.printError("Unable to load Customer Dashboard due to a database error.");
            }

            out.println("[1] Refresh Dashboard  [2] Browse Products  [3] Shopping Cart  [4] My Orders  [0] Back");
            int choice = input.readMenuChoice("Select an option [0-4]: ", 0, 4);
            switch (choice) {
                case 1:
                    break;
                case 2:
                    return DashboardExitAction.CUSTOMER_BROWSE;
                case 3:
                    return DashboardExitAction.CUSTOMER_CART;
                case 4:
                    return DashboardExitAction.CUSTOMER_ORDERS;
                case 0:
                    return DashboardExitAction.BACK;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
        return DashboardExitAction.BACK;
    }

    private void renderCustomerDashboard(K2639217_CustomerDashboardData d) {
        out.println();
        out.println("========================================");
        out.println("          CUSTOMER DASHBOARD");
        out.println("========================================");
        out.println("Welcome, " + d.getCustomerName() + " (Customer ID: " + d.getCustomerId() + ")");
        out.println("Refreshed At (Asia/Colombo): " + formatter.formatDateTime(d.getRefreshedAt()));

        formatter.printSectionHeader("ORDERS, CART & SPENDING SUMMARY");
        out.println("Orders:       Total: " + d.getTotalOrders()
                + " | Active: " + d.getActiveOrders()
                + " | Delivered: " + d.getDeliveredOrders()
                + " | Cancelled: " + d.getCancelledOrders());
        out.println("Cart:         " + d.getCartDistinctItems() + " distinct item(s), "
                + d.getCartTotalUnits() + " unit(s)");
        out.println("Completed Spending: " + formatter.formatCurrency(d.getCompletedSpending())
                + " | Total Savings: " + formatter.formatCurrency(d.getTotalSavings()));
        out.println("Outstanding COD:    " + formatter.formatCurrency(d.getOutstandingCodAmount()));

        formatter.printSectionHeader("NEXT SCHEDULED DELIVERY");
        K2639217_Order next = d.getUpcomingDelivery();
        if (next == null) {
            formatter.printInfo("No upcoming scheduled deliveries.");
        } else {
            out.println("Order Number:  " + next.getOrderCode()
                    + (d.isUpcomingOverdue() ? " [OVERDUE]" : ""));
            out.println("Delivery Date: " + formatter.formatDate(next.getDeliveryDate())
                    + " | Slot: " + K2639217_DeliveryTimeSlot.formatSlotLabel(next.getDeliverySlotName()));
            out.println("Order Status:  " + formatter.formatOrderStatus(next.getStatus())
                    + " | Final Payable: " + formatter.formatCurrency(next.getFinalPayable()));
        }

        if (d.getProgressOrder() != null && !d.getProgressOrder().getStatusHistories().isEmpty()) {
            formatter.printSectionHeader("LATEST ORDER STATUS TIMELINE (" + d.getProgressOrder().getOrderCode() + ")");
            List<String[]> tlRows = new ArrayList<>();
            for (K2639217_OrderStatusHistory h : d.getProgressOrder().getStatusHistories()) {
                tlRows.add(new String[]{
                        formatter.formatOrderStatus(h.getToStatus()),
                        formatter.formatDateTime(h.getCreatedAt()),
                        h.getNotes() != null ? K2639217_CliFormatter.truncate(h.getNotes(), 30) : "-"
                });
            }
            formatter.printTable(new String[]{"Status", "Timestamp", "Notes"}, tlRows, "No timeline entries.");
        }

        formatter.printSectionHeader("RECENT ORDERS");
        List<String[]> ordRows = new ArrayList<>();
        for (K2639217_Order o : d.getRecentOrders()) {
            ordRows.add(new String[]{
                    o.getOrderCode(),
                    formatter.formatDate(o.getOrderDate()),
                    formatter.formatOrderStatus(o.getStatus()),
                    formatter.formatPaymentStatus(o.getPaymentStatus()),
                    formatter.formatCurrency(o.getFinalPayable())
            });
        }
        formatter.printTable(
                new String[]{"Order No", "Order Date", "Status", "Payment", "Final Payable"},
                ordRows,
                "You have no orders yet.");

        if (!d.getWeeklyOrderCounts().isEmpty()) {
            formatter.printSectionHeader("LAST 7 DAYS ORDER ACTIVITY");
            List<String[]> wkRows = new ArrayList<>();
            for (Map.Entry<LocalDate, Integer> e : d.getWeeklyOrderCounts().entrySet()) {
                wkRows.add(new String[]{formatter.formatDate(e.getKey()), String.valueOf(e.getValue())});
            }
            formatter.printTable(new String[]{"Date", "Orders"}, wkRows, "No weekly activity.");
        }
    }

    /** Iterative Guest Dashboard showing public categories, featured In-Stock products, and guest cart summary. */
    public DashboardExitAction runGuestDashboard() {
        if (!sessionManager.isGuest()) {
            formatter.printError("Guest dashboard is only available in Guest Mode.");
            return DashboardExitAction.BACK;
        }
        while (sessionManager.isGuest()) {
            try {
                K2639217_DashboardService.GuestDashboardData data = dashboardService.getGuestDashboardData(cartService);
                renderGuestDashboard(data);
            } catch (SQLException ex) {
                formatter.printError("Unable to load Guest Dashboard due to a database error.");
            }

            out.println("[1] Refresh Dashboard  [2] Browse Products  [3] Shopping Cart  [4] Sign In  [5] Create Account  [0] Back");
            int choice = input.readMenuChoice("Select an option [0-5]: ", 0, 5);
            switch (choice) {
                case 1:
                    break;
                case 2:
                    return DashboardExitAction.GUEST_BROWSE;
                case 3:
                    return DashboardExitAction.GUEST_CART;
                case 4:
                    return DashboardExitAction.GUEST_SIGN_IN;
                case 5:
                    return DashboardExitAction.GUEST_REGISTER;
                case 0:
                    return DashboardExitAction.BACK;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
        return DashboardExitAction.BACK;
    }

    private void renderGuestDashboard(K2639217_DashboardService.GuestDashboardData d) {
        out.println();
        out.println("========================================");
        out.println("     WELCOME TO FRESHMART (GUEST)");
        out.println("========================================");
        out.println("Refreshed At (Asia/Colombo): " + formatter.formatDateTime(d.getRefreshedAt()));
        out.println("Temporary Guest Cart: " + d.getGuestCartDistinctItems() + " item(s), "
                + d.getGuestCartUnits() + " unit(s) | Est. Subtotal: "
                + formatter.formatCurrency(d.getGuestCartEstimatedSubtotal()));

        formatter.printSectionHeader("PRODUCT CATEGORIES & DELIVERY RULES");
        List<String[]> catRows = new ArrayList<>();
        for (K2639217_Category c : d.getCategories()) {
            catRows.add(new String[]{
                    c.getCodePrefix(),
                    c.getCategoryName(),
                    formatter.formatCurrency(c.getMinimumOrderValue()),
                    formatter.formatCurrency(c.getDeliveryFee()),
                    c.getDiscountPercentage().setScale(2, RoundingMode.HALF_UP) + "%",
                    c.getTaxPercentage().setScale(2, RoundingMode.HALF_UP) + "%"
            });
        }
        formatter.printTable(
                new String[]{"Prefix", "Category", "Min Order", "Delivery Fee", "Discount", "Tax"},
                catRows,
                "No categories available.");

        formatter.printSectionHeader("FEATURED IN-STOCK PRODUCTS (Up to 8)");
        List<String[]> prodRows = new ArrayList<>();
        for (K2639217_Product p : d.getFeaturedInStockProducts()) {
            prodRows.add(new String[]{
                    p.getProductCode(),
                    K2639217_CliFormatter.truncate(p.getProductName(), 24),
                    p.getCategory() != null ? p.getCategory().getCategoryName() : "-",
                    formatter.formatCurrency(p.getUnitPrice()),
                    p.getUnitOfMeasure(),
                    String.valueOf(p.getStockQuantity())
            });
        }
        formatter.printTable(
                new String[]{"Code", "Product", "Category", "Unit Price", "Unit", "Stock"},
                prodRows,
                "No featured products currently in stock.");
    }

    static String asciiBar(int count, int total) {
        if (total <= 0 || count <= 0) {
            return "(0%)";
        }
        int pct = (int) Math.round((count * 100.0) / total);
        int blocks = Math.max(1, Math.min(20, (int) Math.round((count * 20.0) / total)));
        return "#".repeat(blocks) + " (" + pct + "%)";
    }
}
