package com.freshmart.gui;

import com.freshmart.model.K2639217_AdminDashboardData;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.service.K2639217_DashboardService;
import com.freshmart.session.K2639217_SessionManager;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PiePlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.general.DefaultPieDataset;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Administrator Dashboard panel (M13) with real-time KPI cards, JFreeChart visualizations,
 * recent orders, inventory alerts, stock movements, delivery schedule, and quick actions.
 */
public class K2639217_AdminDashboardPanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Color BG_LIGHT = new Color(0xF3F4F6);
    private static final Color TEXT_PRIMARY = new Color(0x1F2937);
    private static final Color TEXT_SECONDARY = new Color(0x6B7280);
    private static final Color ERROR_RED = new Color(0xDC2626);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font BOLD_FONT = new Font("Segoe UI", Font.BOLD, 13);
    private static final DateTimeFormatter DATE_SHORT = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final K2639217_DashboardService dashboardService;
    private final K2639217_SessionManager sessionManager;
    private final Runnable onManageProducts;
    private final Runnable onManageCategories;
    private final Runnable onManageInventory;
    private final Runnable onManageOrders;
    private final Runnable onViewLowStock;
    private final Runnable onViewPendingOrders;

    private JLabel statusBannerLabel;
    private JLabel lastRefreshedLabel;
    private JButton refreshBtn;
    private JButton retryBtn;

    private JPanel kpiGrid;
    private JPanel chartsPanel;
    private DefaultTableModel recentOrdersModel;
    private DefaultTableModel alertsModel;
    private DefaultTableModel movementsModel;
    private DefaultTableModel scheduleModel;

    public K2639217_AdminDashboardPanel(K2639217_DashboardService dashboardService,
                                        K2639217_SessionManager sessionManager,
                                        Runnable onManageProducts,
                                        Runnable onManageCategories,
                                        Runnable onManageInventory,
                                        Runnable onManageOrders,
                                        Runnable onViewLowStock,
                                        Runnable onViewPendingOrders) {
        this.dashboardService = dashboardService;
        this.sessionManager = sessionManager;
        this.onManageProducts = onManageProducts;
        this.onManageCategories = onManageCategories;
        this.onManageInventory = onManageInventory;
        this.onManageOrders = onManageOrders;
        this.onViewLowStock = onViewLowStock;
        this.onViewPendingOrders = onViewPendingOrders;

        setLayout(new BorderLayout(8, 8));
        setBackground(Color.WHITE);
        initComponents();
    }

    private void initComponents() {
        // Header + Quick Actions
        JPanel headerPanel = new JPanel(new BorderLayout(8, 6));
        headerPanel.setBackground(BG_LIGHT);
        headerPanel.setBorder(new EmptyBorder(10, 14, 10, 14));

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setBackground(BG_LIGHT);
        JLabel title = new JLabel("Administrator Dashboard");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(PRIMARY_GREEN);

        JPanel rightStatus = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightStatus.setBackground(BG_LIGHT);
        lastRefreshedLabel = new JLabel("Not loaded yet");
        lastRefreshedLabel.setFont(UI_FONT);
        lastRefreshedLabel.setForeground(TEXT_SECONDARY);
        refreshBtn = primaryButton("Refresh Dashboard");
        refreshBtn.addActionListener(e -> refreshDashboard());
        retryBtn = secondaryButton("Retry");
        retryBtn.setVisible(false);
        retryBtn.addActionListener(e -> refreshDashboard());
        rightStatus.add(lastRefreshedLabel);
        rightStatus.add(retryBtn);
        rightStatus.add(refreshBtn);

        titleRow.add(title, BorderLayout.WEST);
        titleRow.add(rightStatus, BorderLayout.EAST);

        JPanel quickActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        quickActions.setBackground(BG_LIGHT);
        quickActions.add(actionBtn("Manage Products", onManageProducts));
        quickActions.add(actionBtn("Manage Categories", onManageCategories));
        quickActions.add(actionBtn("Manage Inventory", onManageInventory));
        quickActions.add(actionBtn("Manage Orders", onManageOrders));
        quickActions.add(actionBtn("View Low Stock Products", onViewLowStock));
        quickActions.add(actionBtn("View Pending Orders", onViewPendingOrders));

        statusBannerLabel = new JLabel("Loading dashboard metrics...");
        statusBannerLabel.setFont(UI_FONT);
        statusBannerLabel.setForeground(TEXT_SECONDARY);

        headerPanel.add(titleRow, BorderLayout.NORTH);
        headerPanel.add(quickActions, BorderLayout.CENTER);
        headerPanel.add(statusBannerLabel, BorderLayout.SOUTH);
        add(headerPanel, BorderLayout.NORTH);

        // Scrollable Body
        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(Color.WHITE);
        body.setBorder(new EmptyBorder(10, 14, 14, 14));

        kpiGrid = new JPanel(new GridLayout(2, 4, 10, 10));
        kpiGrid.setBackground(Color.WHITE);
        kpiGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 175));
        body.add(kpiGrid);
        body.add(Box.createVerticalStrut(12));

        chartsPanel = new JPanel(new GridLayout(1, 3, 10, 10));
        chartsPanel.setBackground(Color.WHITE);
        chartsPanel.setPreferredSize(new Dimension(1200, 260));
        chartsPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 280));
        body.add(chartsPanel);
        body.add(Box.createVerticalStrut(12));

        JPanel tablesGrid = new JPanel(new GridLayout(2, 2, 10, 10));
        tablesGrid.setBackground(Color.WHITE);

        recentOrdersModel = new DefaultTableModel(
                new String[]{"Order #", "Customer", "Order Date", "Payable (LKR)", "Status", "Payment"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        alertsModel = new DefaultTableModel(
                new String[]{"Code", "Product", "Category", "Qty", "Effective Status"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        movementsModel = new DefaultTableModel(
                new String[]{"Product", "Type", "Change", "Timestamp"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        scheduleModel = new DefaultTableModel(
                new String[]{"Delivery Date", "Slot", "Order #", "Customer", "Status", "Overdue"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        tablesGrid.add(wrapTable("Recent Orders (Latest 5)", recentOrdersModel));
        tablesGrid.add(wrapTable("Inventory Alerts (Out of Stock / Low Stock)", alertsModel));
        tablesGrid.add(wrapTable("Recent Stock Movements", movementsModel));
        tablesGrid.add(wrapTable("Delivery Schedule (Active & Overdue)", scheduleModel));
        tablesGrid.setPreferredSize(new Dimension(1200, 360));
        body.add(tablesGrid);

        JScrollPane scroll = new JScrollPane(body);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    public void refreshDashboard() {
        if (!sessionManager.isAdministrator()) {
            return;
        }
        long expectedUserId = sessionManager.getUserId();
        refreshBtn.setEnabled(false);
        retryBtn.setVisible(false);
        statusBannerLabel.setForeground(TEXT_SECONDARY);
        statusBannerLabel.setText("Refreshing administrator statistics...");

        new SwingWorker<K2639217_AdminDashboardData, Void>() {
            @Override
            protected K2639217_AdminDashboardData doInBackground() throws Exception {
                return dashboardService.getAdminDashboardData();
            }

            @Override
            protected void done() {
                refreshBtn.setEnabled(true);
                // Prevent stale SwingWorker results after logout or user switch
                if (!sessionManager.isAdministrator() || sessionManager.getUserId() != expectedUserId) {
                    return;
                }
                try {
                    render(get());
                    statusBannerLabel.setForeground(PRIMARY_GREEN);
                    statusBannerLabel.setText("Dashboard synchronized with freshmart_db.");
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    statusBannerLabel.setForeground(ERROR_RED);
                    statusBannerLabel.setText("Failed to load dashboard: " + c.getMessage());
                    retryBtn.setVisible(true);
                }
            }
        }.execute();
    }

    private void render(K2639217_AdminDashboardData d) {
        lastRefreshedLabel.setText("Last refreshed: "
                + (d.getRefreshedAt() != null ? d.getRefreshedAt().format(TS_FMT) : "-"));

        kpiGrid.removeAll();
        kpiGrid.add(kpiCard("Active Products",
                d.getTotalActiveProducts() + " (" + d.getTotalCategories() + " Categories)",
                "In Stock: " + d.getInStockProducts() + " | Low: " + d.getLowStockProducts()
                        + " | Out: " + d.getOutOfStockProducts()));
        kpiGrid.add(kpiCard("Registered Customers",
                String.valueOf(d.getTotalRegisteredCustomers()),
                "Excludes administrator accounts"));
        kpiGrid.add(kpiCard("Orders Overview",
                d.getTotalOrders() + " Total",
                "Active: " + d.getActivePendingOrders() + " | Today: " + d.getTodaysNewOrders()
                        + " | Delivered: " + d.getDeliveredOrders() + " | Cancelled: " + d.getCancelledOrders()));
        kpiGrid.add(kpiCard("Delivery Tracking",
                d.getTodaysScheduledDeliveries() + " Today",
                "Upcoming: " + d.getUpcomingDeliveries() + " | Overdue: " + d.getOverdueDeliveries()));
        kpiGrid.add(kpiCard("Total Collected Revenue",
                "LKR " + d.getTotalCollectedRevenue().toPlainString(),
                "Confirmed COD payments only"));
        kpiGrid.add(kpiCard("Today / Month Revenue",
                "LKR " + d.getTodaysCollectedRevenue().toPlainString(),
                "This Month: LKR " + d.getCurrentMonthCollectedRevenue().toPlainString()));
        kpiGrid.add(kpiCard("Outstanding COD",
                "LKR " + d.getTotalOutstandingCod().toPlainString(),
                "Non-cancelled unpaid orders"));
        kpiGrid.add(kpiCard("Pipeline Breakdown",
                "Conf: " + d.getConfirmedOrders() + " | Proc: " + d.getProcessingOrders(),
                "Packed: " + d.getPackedOrders() + " | Out: " + d.getOutForDeliveryOrders()));
        kpiGrid.revalidate();
        kpiGrid.repaint();

        // JFreeChart Panels
        chartsPanel.removeAll();
        chartsPanel.add(buildWeeklyOrdersChart(d.getWeeklyOrderCounts()));
        chartsPanel.add(buildStatusPieChart(d.getOrderStatusDistribution()));
        chartsPanel.add(buildWeeklyRevenueChart(d.getWeeklyRevenue()));
        chartsPanel.revalidate();
        chartsPanel.repaint();

        // Tables
        recentOrdersModel.setRowCount(0);
        for (K2639217_Order o : d.getRecentOrders()) {
            recentOrdersModel.addRow(new Object[]{
                    o.getOrderCode(), o.getCustomerName(), o.getOrderDate(),
                    o.getFinalPayable().toPlainString(),
                    o.getStatus().getDisplayName(), o.getPaymentStatus().getDisplayName()
            });
        }

        alertsModel.setRowCount(0);
        for (K2639217_Product p : d.getInventoryAlerts()) {
            alertsModel.addRow(new Object[]{
                    p.getProductCode(), p.getProductName(),
                    p.getCategory() != null ? p.getCategory().getCategoryName() : "-",
                    p.getStockQuantity(), p.computeEffectiveStockStatus()
            });
        }

        movementsModel.setRowCount(0);
        for (K2639217_StockMovement m : d.getRecentStockMovements()) {
            movementsModel.addRow(new Object[]{
                    m.getProductCode() + " - " + m.getProductName(),
                    m.getMovementType().name(),
                    (m.getQuantityChange() >= 0 ? "+" : "") + m.getQuantityChange(),
                    m.getTimestamp() != null ? m.getTimestamp().format(TS_FMT) : "-"
            });
        }

        scheduleModel.setRowCount(0);
        LocalDate today = LocalDate.now(K2639217_DashboardService.BUSINESS_ZONE);
        LocalTime now = LocalTime.now(K2639217_DashboardService.BUSINESS_ZONE);
        for (K2639217_Order o : d.getDeliverySchedule()) {
            scheduleModel.addRow(new Object[]{
                    o.getDeliveryDate(), o.getDeliverySlotName(),
                    o.getOrderCode(), o.getCustomerName(),
                    o.getStatus().getDisplayName(),
                    o.isOverdue(today, now) ? "OVERDUE" : "On Time"
            });
        }
    }

    private ChartPanel buildWeeklyOrdersChart(Map<LocalDate, Integer> weekly) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (Map.Entry<LocalDate, Integer> e : weekly.entrySet()) {
            ds.addValue(e.getValue(), "Orders", e.getKey().format(DATE_SHORT));
        }
        JFreeChart chart = ChartFactory.createBarChart(
                "Weekly Order Activity (7 Days)", "Date", "Orders",
                ds, PlotOrientation.VERTICAL, false, true, false);
        styleBarChart(chart, PRIMARY_GREEN);
        return new ChartPanel(chart);
    }

    private ChartPanel buildWeeklyRevenueChart(Map<LocalDate, BigDecimal> weekly) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (Map.Entry<LocalDate, BigDecimal> e : weekly.entrySet()) {
            ds.addValue(e.getValue(), "COD Revenue", e.getKey().format(DATE_SHORT));
        }
        JFreeChart chart = ChartFactory.createBarChart(
                "COD Revenue Trend (7 Days)", "Date", "LKR",
                ds, PlotOrientation.VERTICAL, false, true, false);
        styleBarChart(chart, DARK_GREEN);
        return new ChartPanel(chart);
    }

    private ChartPanel buildStatusPieChart(Map<K2639217_OrderStatus, Integer> dist) {
        DefaultPieDataset<String> ds = new DefaultPieDataset<>();
        int total = 0;
        for (Map.Entry<K2639217_OrderStatus, Integer> e : dist.entrySet()) {
            if (e.getValue() > 0) {
                ds.setValue(e.getKey().getDisplayName() + " (" + e.getValue() + ")", e.getValue());
                total += e.getValue();
            }
        }
        if (total == 0) {
            ds.setValue("No Orders Yet", 1);
        }
        JFreeChart chart = ChartFactory.createPieChart("Order Status Distribution", ds, true, true, false);
        chart.setBackgroundPaint(Color.WHITE);
        PiePlot<?> plot = (PiePlot<?>) chart.getPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setOutlineVisible(false);
        return new ChartPanel(chart);
    }

    private void styleBarChart(JFreeChart chart, Color barColor) {
        chart.setBackgroundPaint(Color.WHITE);
        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setRangeGridlinePaint(new Color(0xE5E7EB));
        plot.getRenderer().setSeriesPaint(0, barColor);
    }

    private JPanel kpiCard(String label, String value, String sub) {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBackground(BG_LIGHT);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5E7EB)),
                new EmptyBorder(10, 12, 10, 12)));

        JLabel lbl = new JLabel(label);
        lbl.setFont(BOLD_FONT);
        lbl.setForeground(TEXT_SECONDARY);

        JLabel val = new JLabel(value);
        val.setFont(new Font("Segoe UI", Font.BOLD, 17));
        val.setForeground(PRIMARY_GREEN);

        JLabel subLbl = new JLabel(sub);
        subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        subLbl.setForeground(TEXT_PRIMARY);

        card.add(lbl, BorderLayout.NORTH);
        card.add(val, BorderLayout.CENTER);
        card.add(subLbl, BorderLayout.SOUTH);
        return card;
    }

    private JPanel wrapTable(String titleText, DefaultTableModel model) {
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.setBackground(Color.WHITE);
        JLabel title = new JLabel(titleText);
        title.setFont(BOLD_FONT);
        title.setForeground(TEXT_PRIMARY);

        JTable table = new JTable(model);
        table.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        table.setRowHeight(24);
        table.getTableHeader().setFont(BOLD_FONT);
        table.getTableHeader().setBackground(PRIMARY_GREEN);
        table.getTableHeader().setForeground(Color.WHITE);

        panel.add(title, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private JButton actionBtn(String text, Runnable action) {
        JButton btn = secondaryButton(text);
        btn.addActionListener(e -> {
            if (action != null) {
                action.run();
            }
        });
        return btn;
    }

    private JButton primaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(BOLD_FONT);
        btn.setBackground(PRIMARY_GREEN);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        return btn;
    }

    private JButton secondaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(UI_FONT);
        btn.setBackground(Color.WHITE);
        btn.setForeground(DARK_GREEN);
        btn.setFocusPainted(false);
        return btn;
    }
}
