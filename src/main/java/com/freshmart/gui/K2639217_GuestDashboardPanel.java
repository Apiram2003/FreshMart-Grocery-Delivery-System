package com.freshmart.gui;

import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_DashboardService;
import com.freshmart.session.K2639217_SessionManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;

/**
 * Public Guest Dashboard panel (M13) showing FreshMart welcome, available categories,
 * a sample of active In Stock products, temporary in-memory cart summary, and public actions.
 */
public class K2639217_GuestDashboardPanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Color BG_LIGHT = new Color(0xF3F4F6);
    private static final Color TEXT_SECONDARY = new Color(0x6B7280);
    private static final Color ERROR_RED = new Color(0xDC2626);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font BOLD_FONT = new Font("Segoe UI", Font.BOLD, 13);
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final K2639217_DashboardService dashboardService;
    private final K2639217_CartService cartService;
    private final K2639217_SessionManager sessionManager;
    private final Runnable onBrowseProducts;
    private final Runnable onOpenCart;
    private final Runnable onSignIn;
    private final Runnable onCreateAccount;
    private final Runnable onExitGuest;

    private JLabel statusLabel;
    private JLabel cartSummaryLabel;
    private DefaultTableModel categoryTableModel;
    private DefaultTableModel sampleProductsModel;

    public K2639217_GuestDashboardPanel(K2639217_DashboardService dashboardService,
                                        K2639217_CartService cartService,
                                        K2639217_SessionManager sessionManager,
                                        Runnable onBrowseProducts,
                                        Runnable onOpenCart,
                                        Runnable onSignIn,
                                        Runnable onCreateAccount,
                                        Runnable onExitGuest) {
        this.dashboardService = dashboardService;
        this.cartService = cartService;
        this.sessionManager = sessionManager;
        this.onBrowseProducts = onBrowseProducts;
        this.onOpenCart = onOpenCart;
        this.onSignIn = onSignIn;
        this.onCreateAccount = onCreateAccount;
        this.onExitGuest = onExitGuest;

        setLayout(new BorderLayout(10, 10));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(12, 14, 12, 14));
        initComponents();
    }

    private void initComponents() {
        JPanel top = new JPanel(new BorderLayout(8, 6));
        top.setBackground(BG_LIGHT);
        top.setBorder(new EmptyBorder(12, 14, 12, 14));

        JLabel welcome = new JLabel("Welcome to FreshMart Grocery Delivery (Guest Mode)");
        welcome.setFont(new Font("Segoe UI", Font.BOLD, 19));
        welcome.setForeground(PRIMARY_GREEN);

        JLabel subtitle = new JLabel("Browse fresh groceries and build a temporary cart. Sign in or create an account to place orders.");
        subtitle.setFont(UI_FONT);
        subtitle.setForeground(TEXT_SECONDARY);

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBox.setBackground(BG_LIGHT);
        titleBox.add(welcome);
        titleBox.add(subtitle);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        actions.setBackground(BG_LIGHT);
        actions.add(actionBtn("Browse Products", onBrowseProducts, true));
        actions.add(actionBtn("Shopping Cart", onOpenCart, false));
        actions.add(actionBtn("Sign In", onSignIn, true));
        actions.add(actionBtn("Create Account", onCreateAccount, false));
        actions.add(actionBtn("Exit Guest Mode", onExitGuest, false));
        JButton refreshBtn = actionBtn("Refresh", this::refreshDashboard, false);
        actions.add(refreshBtn);

        cartSummaryLabel = new JLabel("Temporary Cart: 0 items (0 units) | Est. Subtotal: LKR 0.00");
        cartSummaryLabel.setFont(BOLD_FONT);
        cartSummaryLabel.setForeground(PRIMARY_GREEN);

        statusLabel = new JLabel("Loading public catalogue...");
        statusLabel.setFont(UI_FONT);
        statusLabel.setForeground(TEXT_SECONDARY);

        JPanel bottomTop = new JPanel(new BorderLayout());
        bottomTop.setBackground(BG_LIGHT);
        bottomTop.add(cartSummaryLabel, BorderLayout.WEST);
        bottomTop.add(statusLabel, BorderLayout.EAST);

        top.add(titleBox, BorderLayout.NORTH);
        top.add(actions, BorderLayout.CENTER);
        top.add(bottomTop, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        JPanel center = new JPanel(new GridLayout(1, 2, 12, 10));
        center.setBackground(Color.WHITE);

        categoryTableModel = new DefaultTableModel(
                new String[]{"Category", "Min Order (LKR)", "Delivery Fee (LKR)", "Discount %", "Tax %"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        sampleProductsModel = new DefaultTableModel(
                new String[]{"Code", "Product Name", "Category", "Price (LKR)", "Unit"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        center.add(wrapTable("Available Product Categories", categoryTableModel));
        center.add(wrapTable("Featured In-Stock Products", sampleProductsModel));
        add(center, BorderLayout.CENTER);
    }

    public void refreshDashboard() {
        if (!sessionManager.isGuest()) {
            return;
        }
        statusLabel.setForeground(TEXT_SECONDARY);
        statusLabel.setText("Refreshing public catalogue...");

        new SwingWorker<K2639217_DashboardService.GuestDashboardData, Void>() {
            @Override
            protected K2639217_DashboardService.GuestDashboardData doInBackground() throws Exception {
                return dashboardService.getGuestDashboardData(cartService);
            }

            @Override
            protected void done() {
                if (!sessionManager.isGuest()) {
                    return;
                }
                try {
                    K2639217_DashboardService.GuestDashboardData d = get();
                    cartSummaryLabel.setText("Temporary Cart: " + d.getGuestCartDistinctItems()
                            + " items (" + d.getGuestCartUnits() + " units) | Est. Subtotal: LKR "
                            + d.getGuestCartEstimatedSubtotal().toPlainString());

                    categoryTableModel.setRowCount(0);
                    for (K2639217_Category c : d.getCategories()) {
                        categoryTableModel.addRow(new Object[]{
                                c.getCategoryName(),
                                c.getMinimumOrderValue().toPlainString(),
                                c.getDeliveryFee().toPlainString(),
                                c.getDiscountPercentage().toPlainString() + "%",
                                c.getTaxPercentage().toPlainString() + "%"
                        });
                    }

                    sampleProductsModel.setRowCount(0);
                    for (K2639217_Product p : d.getFeaturedInStockProducts()) {
                        sampleProductsModel.addRow(new Object[]{
                                p.getProductCode(), p.getProductName(),
                                p.getCategory() != null ? p.getCategory().getCategoryName() : "-",
                                p.getUnitPrice().toPlainString(), p.getUnitOfMeasure()
                        });
                    }
                    statusLabel.setForeground(PRIMARY_GREEN);
                    statusLabel.setText("Updated: " + d.getRefreshedAt().format(TS_FMT));
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    statusLabel.setForeground(ERROR_RED);
                    statusLabel.setText("Error: " + c.getMessage());
                }
            }
        }.execute();
    }

    private JPanel wrapTable(String titleText, DefaultTableModel model) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBackground(Color.WHITE);
        JLabel title = new JLabel(titleText);
        title.setFont(BOLD_FONT);
        JTable table = new JTable(model);
        table.setFont(UI_FONT);
        table.setRowHeight(26);
        table.getTableHeader().setFont(BOLD_FONT);
        table.getTableHeader().setBackground(PRIMARY_GREEN);
        table.getTableHeader().setForeground(Color.WHITE);
        panel.add(title, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private JButton actionBtn(String text, Runnable action, boolean primary) {
        JButton btn = new JButton(text);
        btn.setFont(primary ? BOLD_FONT : UI_FONT);
        btn.setBackground(primary ? PRIMARY_GREEN : Color.WHITE);
        btn.setForeground(primary ? Color.WHITE : DARK_GREEN);
        btn.setFocusPainted(false);
        btn.addActionListener(e -> {
            if (action != null) {
                action.run();
            }
        });
        return btn;
    }
}
