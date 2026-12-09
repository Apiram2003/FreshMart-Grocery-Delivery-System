package com.freshmart.gui;

import com.freshmart.model.K2639217_CustomerDashboardData;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.service.K2639217_DashboardService;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.session.K2639217_SessionManager;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Customer Dashboard panel (M13) displaying personal KPIs, upcoming delivery,
 * order progress tracker, recent orders & invoice shortcuts, 7-day activity chart, and quick actions.
 */
public class K2639217_CustomerDashboardPanel extends JPanel {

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
    private final K2639217_OrderService orderService;
    private final K2639217_InvoiceService invoiceService;
    private final K2639217_SessionManager sessionManager;
    private final Runnable onBrowseProducts;
    private final Runnable onOpenCart;
    private final Runnable onOpenMyOrders;
    private final Runnable onOpenProfile;

    private JLabel greetingLabel;
    private JLabel statusBannerLabel;
    private JLabel lastRefreshedLabel;
    private JButton refreshBtn;
    private JButton retryBtn;

    private JPanel kpiGrid;
    private JTextArea upcomingArea;
    private JButton viewUpcomingBtn;
    private JPanel progressStrip;
    private JPanel chartContainer;
    private JTable recentOrdersTable;
    private DefaultTableModel recentOrdersModel;

    private K2639217_Order currentUpcoming;
    private List<K2639217_Order> currentRecent = new ArrayList<>();

    public K2639217_CustomerDashboardPanel(K2639217_DashboardService dashboardService,
                                           K2639217_OrderService orderService,
                                           K2639217_InvoiceService invoiceService,
                                           K2639217_SessionManager sessionManager,
                                           Runnable onBrowseProducts,
                                           Runnable onOpenCart,
                                           Runnable onOpenMyOrders,
                                           Runnable onOpenProfile) {
        this.dashboardService = dashboardService;
        this.orderService = orderService;
        this.invoiceService = invoiceService;
        this.sessionManager = sessionManager;
        this.onBrowseProducts = onBrowseProducts;
        this.onOpenCart = onOpenCart;
        this.onOpenMyOrders = onOpenMyOrders;
        this.onOpenProfile = onOpenProfile;

        setLayout(new BorderLayout(8, 8));
        setBackground(Color.WHITE);
        initComponents();
    }

    private void initComponents() {
        JPanel header = new JPanel(new BorderLayout(8, 6));
        header.setBackground(BG_LIGHT);
        header.setBorder(new EmptyBorder(10, 14, 10, 14));

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setBackground(BG_LIGHT);
        greetingLabel = new JLabel("Welcome back!");
        greetingLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        greetingLabel.setForeground(PRIMARY_GREEN);

        JPanel rightRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightRow.setBackground(BG_LIGHT);
        lastRefreshedLabel = new JLabel("Not loaded yet");
        lastRefreshedLabel.setFont(UI_FONT);
        lastRefreshedLabel.setForeground(TEXT_SECONDARY);
        refreshBtn = primaryButton("Refresh Dashboard");
        refreshBtn.addActionListener(e -> refreshDashboard());
        retryBtn = secondaryButton("Retry");
        retryBtn.setVisible(false);
        retryBtn.addActionListener(e -> refreshDashboard());
        rightRow.add(lastRefreshedLabel);
        rightRow.add(retryBtn);
        rightRow.add(refreshBtn);

        topRow.add(greetingLabel, BorderLayout.WEST);
        topRow.add(rightRow, BorderLayout.EAST);

        JPanel quickActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        quickActions.setBackground(BG_LIGHT);
        quickActions.add(actionBtn("Browse Products", onBrowseProducts));
        quickActions.add(actionBtn("Shopping Cart", onOpenCart));
        quickActions.add(actionBtn("My Orders", onOpenMyOrders));
        quickActions.add(actionBtn("My Profile", onOpenProfile));
        quickActions.add(actionBtn("Continue Shopping", onBrowseProducts));

        statusBannerLabel = new JLabel("Loading your dashboard...");
        statusBannerLabel.setFont(UI_FONT);
        statusBannerLabel.setForeground(TEXT_SECONDARY);

        header.add(topRow, BorderLayout.NORTH);
        header.add(quickActions, BorderLayout.CENTER);
        header.add(statusBannerLabel, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(Color.WHITE);
        body.setBorder(new EmptyBorder(10, 14, 14, 14));

        kpiGrid = new JPanel(new GridLayout(1, 5, 10, 10));
        kpiGrid.setBackground(Color.WHITE);
        kpiGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 95));
        body.add(kpiGrid);
        body.add(Box.createVerticalStrut(12));

        // Middle: Upcoming Delivery + Order Progress + Chart
        JPanel midGrid = new JPanel(new GridLayout(1, 2, 10, 10));
        midGrid.setBackground(Color.WHITE);
        midGrid.setPreferredSize(new Dimension(1200, 230));
        midGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, 250));

        JPanel upcomingPanel = new JPanel(new BorderLayout(6, 6));
        upcomingPanel.setBackground(BG_LIGHT);
        upcomingPanel.setBorder(new EmptyBorder(10, 12, 10, 12));
        JLabel upTitle = new JLabel("Upcoming Delivery & Order Progress");
        upTitle.setFont(BOLD_FONT);
        upTitle.setForeground(TEXT_PRIMARY);
        upcomingArea = new JTextArea(4, 30);
        upcomingArea.setFont(UI_FONT);
        upcomingArea.setEditable(false);
        upcomingArea.setBackground(Color.WHITE);
        upcomingArea.setBorder(new EmptyBorder(6, 8, 6, 8));

        progressStrip = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4));
        progressStrip.setBackground(BG_LIGHT);

        viewUpcomingBtn = secondaryButton("View Order Details");
        viewUpcomingBtn.setEnabled(false);
        viewUpcomingBtn.addActionListener(e -> {
            if (currentUpcoming != null) {
                openOrderDetails(currentUpcoming.getOrderId());
            }
        });
        JPanel upBottom = new JPanel(new BorderLayout());
        upBottom.setBackground(BG_LIGHT);
        upBottom.add(progressStrip, BorderLayout.CENTER);
        upBottom.add(viewUpcomingBtn, BorderLayout.EAST);

        upcomingPanel.add(upTitle, BorderLayout.NORTH);
        upcomingPanel.add(new JScrollPane(upcomingArea), BorderLayout.CENTER);
        upcomingPanel.add(upBottom, BorderLayout.SOUTH);

        chartContainer = new JPanel(new BorderLayout());
        chartContainer.setBackground(Color.WHITE);

        midGrid.add(upcomingPanel);
        midGrid.add(chartContainer);
        body.add(midGrid);
        body.add(Box.createVerticalStrut(12));

        // Recent Orders & Invoice Shortcuts
        JPanel recentPanel = new JPanel(new BorderLayout(0, 6));
        recentPanel.setBackground(Color.WHITE);
        JPanel recentHeader = new JPanel(new BorderLayout());
        recentHeader.setBackground(Color.WHITE);
        JLabel rTitle = new JLabel("Recent Orders (Latest 5)");
        rTitle.setFont(BOLD_FONT);
        JPanel rBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        rBtns.setBackground(Color.WHITE);
        JButton viewOrderBtn = secondaryButton("View Order");
        viewOrderBtn.addActionListener(e -> openSelectedRecentOrder());
        JButton viewInvBtn = secondaryButton("View Invoice");
        viewInvBtn.addActionListener(e -> openSelectedRecentInvoice());
        JButton allOrdersBtn = primaryButton("My Orders");
        allOrdersBtn.addActionListener(e -> {
            if (onOpenMyOrders != null) {
                onOpenMyOrders.run();
            }
        });
        rBtns.add(viewOrderBtn);
        rBtns.add(viewInvBtn);
        rBtns.add(allOrdersBtn);
        recentHeader.add(rTitle, BorderLayout.WEST);
        recentHeader.add(rBtns, BorderLayout.EAST);

        recentOrdersModel = new DefaultTableModel(
                new String[]{"Order Number", "Order Date", "Final Payable (LKR)", "Order Status", "Payment Status"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        recentOrdersTable = new JTable(recentOrdersModel);
        recentOrdersTable.setFont(UI_FONT);
        recentOrdersTable.setRowHeight(26);
        recentOrdersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        recentOrdersTable.getTableHeader().setFont(BOLD_FONT);
        recentOrdersTable.getTableHeader().setBackground(PRIMARY_GREEN);
        recentOrdersTable.getTableHeader().setForeground(Color.WHITE);

        recentPanel.add(recentHeader, BorderLayout.NORTH);
        recentPanel.add(new JScrollPane(recentOrdersTable), BorderLayout.CENTER);
        recentPanel.setPreferredSize(new Dimension(1200, 210));
        body.add(recentPanel);

        JScrollPane scroll = new JScrollPane(body);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);
    }

    public void refreshDashboard() {
        if (!sessionManager.isCustomer()) {
            return;
        }
        long expectedCustomerId = sessionManager.getCustomerId();
        refreshBtn.setEnabled(false);
        retryBtn.setVisible(false);
        statusBannerLabel.setForeground(TEXT_SECONDARY);
        statusBannerLabel.setText("Refreshing your dashboard...");

        new SwingWorker<K2639217_CustomerDashboardData, Void>() {
            @Override
            protected K2639217_CustomerDashboardData doInBackground() throws Exception {
                return dashboardService.getCustomerDashboardData();
            }

            @Override
            protected void done() {
                refreshBtn.setEnabled(true);
                if (!sessionManager.isCustomer() || sessionManager.getCustomerId() != expectedCustomerId) {
                    return;
                }
                try {
                    render(get());
                    statusBannerLabel.setForeground(PRIMARY_GREEN);
                    statusBannerLabel.setText("Dashboard up to date.");
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    statusBannerLabel.setForeground(ERROR_RED);
                    statusBannerLabel.setText("Failed to load dashboard: " + c.getMessage());
                    retryBtn.setVisible(true);
                }
            }
        }.execute();
    }

    private void render(K2639217_CustomerDashboardData d) {
        greetingLabel.setText("Welcome, " + d.getCustomerName() + " (Customer ID: " + d.getCustomerId() + ")");
        lastRefreshedLabel.setText("Last refreshed: "
                + (d.getRefreshedAt() != null ? d.getRefreshedAt().format(TS_FMT) : "-"));

        kpiGrid.removeAll();
        kpiGrid.add(kpiCard("My Orders", String.valueOf(d.getTotalOrders()),
                "Active: " + d.getActiveOrders() + " | Deliv: " + d.getDeliveredOrders()
                        + " | Canc: " + d.getCancelledOrders()));
        kpiGrid.add(kpiCard("Shopping Cart", d.getCartDistinctItems() + " Items",
                d.getCartTotalUnits() + " Total Units"));
        kpiGrid.add(kpiCard("Completed Spending", "LKR " + d.getCompletedSpending().toPlainString(),
                "Delivered & Paid orders"));
        kpiGrid.add(kpiCard("Total Savings", "LKR " + d.getTotalSavings().toPlainString(),
                "Discounts on completed orders"));
        kpiGrid.add(kpiCard("Outstanding COD", "LKR " + d.getOutstandingCodAmount().toPlainString(),
                "Unpaid active orders"));
        kpiGrid.revalidate();
        kpiGrid.repaint();

        currentUpcoming = d.getUpcomingDelivery();
        if (currentUpcoming == null) {
            upcomingArea.setText("No upcoming active delivery scheduled. Browse products to place an order!");
            viewUpcomingBtn.setEnabled(false);
        } else {
            String warn = d.isUpcomingOverdue() ? " [OVERDUE - Contact Support]" : "";
            upcomingArea.setText(
                    "Order: " + currentUpcoming.getOrderCode() + warn + "\n"
                            + "Delivery: " + currentUpcoming.getDeliveryDate()
                            + " | Slot: " + currentUpcoming.getDeliverySlotName() + "\n"
                            + "Address: " + currentUpcoming.getDeliveryAddress() + "\n"
                            + "Status: " + currentUpcoming.getStatus().getDisplayName()
                            + " | Payable: LKR " + currentUpcoming.getFinalPayable().toPlainString()
                            + " (" + currentUpcoming.getPaymentStatus().getDisplayName() + ")"
            );
            viewUpcomingBtn.setEnabled(true);
        }

        renderProgressStrip(d.getProgressOrder());

        chartContainer.removeAll();
        chartContainer.add(buildPersonalChart(d.getWeeklyOrderCounts()), BorderLayout.CENTER);
        chartContainer.revalidate();
        chartContainer.repaint();

        currentRecent = new ArrayList<>(d.getRecentOrders());
        recentOrdersModel.setRowCount(0);
        for (K2639217_Order o : currentRecent) {
            recentOrdersModel.addRow(new Object[]{
                    o.getOrderCode(), o.getOrderDate(),
                    o.getFinalPayable().toPlainString(),
                    o.getStatus().getDisplayName(), o.getPaymentStatus().getDisplayName()
            });
        }
    }

    private void renderProgressStrip(K2639217_Order progressOrder) {
        progressStrip.removeAll();
        if (progressOrder == null) {
            progressStrip.add(new JLabel("No recent order progress."));
        } else if (progressOrder.getStatus() == K2639217_OrderStatus.CANCELLED) {
            JLabel lbl = new JLabel(progressOrder.getOrderCode() + ": CANCELLED");
            lbl.setFont(BOLD_FONT);
            lbl.setForeground(ERROR_RED);
            progressStrip.add(lbl);
        } else {
            K2639217_OrderStatus[] steps = {
                    K2639217_OrderStatus.CONFIRMED,
                    K2639217_OrderStatus.PROCESSING,
                    K2639217_OrderStatus.PACKED,
                    K2639217_OrderStatus.OUT_FOR_DELIVERY,
                    K2639217_OrderStatus.DELIVERED
            };
            int currentIdx = progressOrder.getStatus().ordinal();
            for (int i = 0; i < steps.length; i++) {
                JLabel stepLbl = new JLabel(steps[i].getDisplayName());
                stepLbl.setFont(new Font("Segoe UI", i <= currentIdx ? Font.BOLD : Font.PLAIN, 11));
                stepLbl.setForeground(i <= currentIdx ? PRIMARY_GREEN : TEXT_SECONDARY);
                progressStrip.add(stepLbl);
                if (i < steps.length - 1) {
                    progressStrip.add(new JLabel("->"));
                }
            }
        }
        progressStrip.revalidate();
        progressStrip.repaint();
    }

    private ChartPanel buildPersonalChart(Map<LocalDate, Integer> weekly) {
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        for (Map.Entry<LocalDate, Integer> e : weekly.entrySet()) {
            ds.addValue(e.getValue(), "My Orders", e.getKey().format(DATE_SHORT));
        }
        JFreeChart chart = ChartFactory.createBarChart(
                "My Order Activity (Last 7 Days)", "Date", "Orders",
                ds, PlotOrientation.VERTICAL, false, true, false);
        chart.setBackgroundPaint(Color.WHITE);
        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setRangeGridlinePaint(new Color(0xE5E7EB));
        plot.getRenderer().setSeriesPaint(0, PRIMARY_GREEN);
        return new ChartPanel(chart);
    }

    private void openSelectedRecentOrder() {
        int row = recentOrdersTable.getSelectedRow();
        if (row < 0 || row >= currentRecent.size()) {
            JOptionPane.showMessageDialog(this, "Please select a recent order first.",
                    "Selection Required", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        openOrderDetails(currentRecent.get(row).getOrderId());
    }

    private void openOrderDetails(long orderId) {
        new SwingWorker<K2639217_Order, Void>() {
            @Override
            protected K2639217_Order doInBackground() throws Exception {
                return orderService.getOrderById(orderId);
            }

            @Override
            protected void done() {
                try {
                    K2639217_Order full = get();
                    if (full != null) {
                        K2639217_OrderDialogs.showOrderDetailsDialog(K2639217_CustomerDashboardPanel.this, full);
                    }
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CustomerDashboardPanel.this,
                            c.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void openSelectedRecentInvoice() {
        int row = recentOrdersTable.getSelectedRow();
        if (row < 0 || row >= currentRecent.size()) {
            JOptionPane.showMessageDialog(this, "Please select a recent order first.",
                    "Selection Required", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        long orderId = currentRecent.get(row).getOrderId();
        new SwingWorker<K2639217_Invoice, Void>() {
            @Override
            protected K2639217_Invoice doInBackground() throws Exception {
                return invoiceService.getInvoiceByOrderId(orderId);
            }

            @Override
            protected void done() {
                try {
                    K2639217_Invoice inv = get();
                    if (inv != null) {
                        K2639217_OrderDialogs.showInvoiceDialog(
                                K2639217_CustomerDashboardPanel.this, inv, invoiceService);
                    }
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CustomerDashboardPanel.this,
                            c.getMessage(), "Invoice Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private JPanel kpiCard(String label, String value, String sub) {
        JPanel card = new JPanel(new BorderLayout(4, 4));
        card.setBackground(BG_LIGHT);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE5E7EB)),
                new EmptyBorder(8, 10, 8, 10)));
        JLabel lbl = new JLabel(label);
        lbl.setFont(BOLD_FONT);
        lbl.setForeground(TEXT_SECONDARY);
        JLabel val = new JLabel(value);
        val.setFont(new Font("Segoe UI", Font.BOLD, 16));
        val.setForeground(PRIMARY_GREEN);
        JLabel subLbl = new JLabel(sub);
        subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        card.add(lbl, BorderLayout.NORTH);
        card.add(val, BorderLayout.CENTER);
        card.add(subLbl, BorderLayout.SOUTH);
        return card;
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
