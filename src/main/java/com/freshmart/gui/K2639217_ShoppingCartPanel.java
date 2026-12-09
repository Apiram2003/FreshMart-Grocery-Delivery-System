package com.freshmart.gui;

import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Product;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.session.K2639217_SessionManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Shopping Cart panel for Customers and Guests (M07).
 * Revalidates prices and availability on load/refresh, preserves invalid items
 * with clear warnings until addressed, and displays estimated product subtotal only.
 */
public class K2639217_ShoppingCartPanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Color BG_LIGHT = new Color(0xF3F4F6);
    private static final Color TEXT_PRIMARY = new Color(0x1F2937);
    private static final Color TEXT_SECONDARY = new Color(0x6B7280);
    private static final Color ERROR_RED = new Color(0xDC2626);
    private static final Color WARN_AMBER = new Color(0xD97706);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font BOLD_FONT = new Font("Segoe UI", Font.BOLD, 13);

    private final K2639217_CartService cartService;
    private final K2639217_SessionManager sessionManager;
    private final Runnable onContinueShopping;
    private final Runnable onCartChanged;
    private final Runnable onGuestSignIn;
    private final Runnable onGuestRegister;

    private JLabel bannerLabel;
    private JButton acknowledgePricesBtn;
    private JTable cartTable;
    private DefaultTableModel tableModel;

    private JLabel distinctCountLabel;
    private JLabel totalUnitsLabel;
    private JLabel subtotalLabel;
    private JLabel guestNoticeLabel;
    private JButton guestSignInBtn;
    private JButton guestRegisterBtn;

    private List<K2639217_CartItem> currentItems = new ArrayList<>();

    public K2639217_ShoppingCartPanel(K2639217_CartService cartService,
                                      K2639217_SessionManager sessionManager,
                                      Runnable onContinueShopping,
                                      Runnable onCartChanged,
                                      Runnable onGuestSignIn,
                                      Runnable onGuestRegister) {
        this.cartService = cartService;
        this.sessionManager = sessionManager;
        this.onContinueShopping = onContinueShopping;
        this.onCartChanged = onCartChanged;
        this.onGuestSignIn = onGuestSignIn;
        this.onGuestRegister = onGuestRegister;

        setLayout(new BorderLayout(10, 10));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(12, 12, 12, 12));
        initComponents();
    }

    private void initComponents() {
        // Top toolbar & warnings
        JPanel topPanel = new JPanel(new BorderLayout(8, 6));
        topPanel.setBackground(BG_LIGHT);
        topPanel.setBorder(new EmptyBorder(8, 10, 8, 10));

        JPanel actionsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actionsRow.setBackground(BG_LIGHT);

        JButton incBtn = secondaryButton("+1 Qty");
        incBtn.addActionListener(e -> adjustSelectedQuantity(1));

        JButton decBtn = secondaryButton("-1 Qty");
        decBtn.addActionListener(e -> adjustSelectedQuantity(-1));

        JButton editQtyBtn = secondaryButton("Edit Quantity");
        editQtyBtn.addActionListener(e -> editSelectedQuantity());

        JButton removeBtn = secondaryButton("Remove Item");
        removeBtn.addActionListener(e -> removeSelectedItem());

        JButton clearBtn = secondaryButton("Clear Cart");
        clearBtn.addActionListener(e -> clearAllItems());

        JButton refreshBtn = secondaryButton("Refresh");
        refreshBtn.addActionListener(e -> refreshCart());

        JButton continueBtn = primaryButton("Continue Shopping");
        continueBtn.addActionListener(e -> {
            if (onContinueShopping != null) {
                onContinueShopping.run();
            }
        });

        acknowledgePricesBtn = primaryButton("Acknowledge Price Changes");
        acknowledgePricesBtn.setVisible(false);
        acknowledgePricesBtn.addActionListener(e -> acknowledgePrices());

        actionsRow.add(incBtn);
        actionsRow.add(decBtn);
        actionsRow.add(editQtyBtn);
        actionsRow.add(removeBtn);
        actionsRow.add(clearBtn);
        actionsRow.add(refreshBtn);
        actionsRow.add(continueBtn);
        actionsRow.add(acknowledgePricesBtn);

        bannerLabel = new JLabel("Loading shopping cart...");
        bannerLabel.setFont(BOLD_FONT);
        bannerLabel.setForeground(TEXT_SECONDARY);

        topPanel.add(actionsRow, BorderLayout.NORTH);
        topPanel.add(bannerLabel, BorderLayout.SOUTH);
        add(topPanel, BorderLayout.NORTH);

        // Center Table
        String[] columns = {
                "Product ID", "Product Name", "Category", "Unit Price (LKR)",
                "Previous Price", "Requested Qty", "Available Stock", "Item Subtotal (LKR)", "Status / Warning"
        };
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        cartTable = new JTable(tableModel);
        cartTable.setFont(UI_FONT);
        cartTable.setRowHeight(28);
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        cartTable.getTableHeader().setFont(BOLD_FONT);
        cartTable.getTableHeader().setBackground(PRIMARY_GREEN);
        cartTable.getTableHeader().setForeground(Color.WHITE);

        add(new JScrollPane(cartTable), BorderLayout.CENTER);

        // Bottom Summary Panel
        JPanel bottomPanel = new JPanel(new BorderLayout(10, 8));
        bottomPanel.setBackground(BG_LIGHT);
        bottomPanel.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel guestPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        guestPanel.setBackground(BG_LIGHT);
        guestNoticeLabel = new JLabel("Guest cart is temporary. Sign in or create an account to save & transfer items.");
        guestNoticeLabel.setFont(UI_FONT);
        guestNoticeLabel.setForeground(TEXT_SECONDARY);

        guestSignInBtn = primaryButton("Sign In");
        guestSignInBtn.addActionListener(e -> {
            if (onGuestSignIn != null) {
                onGuestSignIn.run();
            }
        });
        guestRegisterBtn = secondaryButton("Create Account");
        guestRegisterBtn.addActionListener(e -> {
            if (onGuestRegister != null) {
                onGuestRegister.run();
            }
        });

        guestPanel.add(guestNoticeLabel);
        guestPanel.add(guestSignInBtn);
        guestPanel.add(guestRegisterBtn);

        JPanel summaryPanel = new JPanel(new GridLayout(3, 1, 0, 3));
        summaryPanel.setBackground(BG_LIGHT);

        distinctCountLabel = new JLabel("Distinct Products: 0");
        distinctCountLabel.setFont(UI_FONT);
        distinctCountLabel.setHorizontalAlignment(SwingConstants.RIGHT);

        totalUnitsLabel = new JLabel("Total Requested Units: 0");
        totalUnitsLabel.setFont(UI_FONT);
        totalUnitsLabel.setHorizontalAlignment(SwingConstants.RIGHT);

        subtotalLabel = new JLabel("Estimated Product Subtotal: LKR 0.00 (excludes delivery, discounts & tax)");
        subtotalLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        subtotalLabel.setForeground(PRIMARY_GREEN);
        subtotalLabel.setHorizontalAlignment(SwingConstants.RIGHT);

        summaryPanel.add(distinctCountLabel);
        summaryPanel.add(totalUnitsLabel);
        summaryPanel.add(subtotalLabel);

        bottomPanel.add(guestPanel, BorderLayout.WEST);
        bottomPanel.add(summaryPanel, BorderLayout.EAST);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    public void refreshCart() {
        boolean isGuest = sessionManager.isGuest();
        guestNoticeLabel.setVisible(isGuest);
        guestSignInBtn.setVisible(isGuest);
        guestRegisterBtn.setVisible(isGuest);

        bannerLabel.setForeground(TEXT_SECONDARY);
        bannerLabel.setText("Revalidating cart items...");

        new SwingWorker<K2639217_Cart, Void>() {
            @Override
            protected K2639217_Cart doInBackground() throws Exception {
                return cartService.getCart();
            }

            @Override
            protected void done() {
                try {
                    renderCart(get());
                    if (onCartChanged != null) {
                        onCartChanged.run();
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    bannerLabel.setForeground(ERROR_RED);
                    bannerLabel.setText("Failed to load cart: " + cause.getMessage());
                }
            }
        }.execute();
    }

    private void renderCart(K2639217_Cart cart) {
        currentItems = new ArrayList<>(cart.getItems());
        tableModel.setRowCount(0);

        for (K2639217_CartItem item : currentItems) {
            K2639217_Product p = item.getProduct();
            String warningText = buildWarningText(item);
            String prevPriceText = item.isPriceChanged() && item.getPreviousUnitPrice() != null
                    ? "LKR " + item.getPreviousUnitPrice().toPlainString()
                    : "-";
            tableModel.addRow(new Object[]{
                    p != null ? p.getProductCode() : "",
                    p != null ? p.getProductName() : "",
                    p != null && p.getCategory() != null ? p.getCategory().getCategoryName() : "",
                    item.getCurrentUnitPrice().toPlainString(),
                    prevPriceText,
                    item.getQuantity(),
                    p != null ? p.getStockQuantity() : 0,
                    item.getItemSubtotal().toPlainString(),
                    warningText
            });
        }

        distinctCountLabel.setText("Distinct Products: " + cart.getDistinctProductCount());
        totalUnitsLabel.setText("Total Requested Units: " + cart.getTotalUnits());
        subtotalLabel.setText("Estimated Product Subtotal: LKR "
                + cart.getEstimatedSubtotal().toPlainString()
                + " (excludes delivery, discounts & tax)");

        boolean unackPrices = cart.hasUnacknowledgedPriceChanges();
        boolean availWarn = cart.hasAvailabilityWarnings();
        acknowledgePricesBtn.setVisible(unackPrices);

        if (currentItems.isEmpty()) {
            bannerLabel.setForeground(TEXT_SECONDARY);
            bannerLabel.setText("Your shopping cart is empty. Browse products to add items.");
        } else if (availWarn && unackPrices) {
            bannerLabel.setForeground(ERROR_RED);
            bannerLabel.setText("Attention: Some items have availability warnings and unacknowledged price changes.");
        } else if (availWarn) {
            bannerLabel.setForeground(ERROR_RED);
            bannerLabel.setText("Attention: One or more items are unavailable or exceed stock. Please adjust or remove them.");
        } else if (unackPrices) {
            bannerLabel.setForeground(WARN_AMBER);
            bannerLabel.setText("Price change detected. Please review updated prices and click 'Acknowledge Price Changes'.");
        } else {
            bannerLabel.setForeground(PRIMARY_GREEN);
            bannerLabel.setText("All cart items are in stock and up to date.");
        }
    }

    private String buildWarningText(K2639217_CartItem item) {
        List<String> parts = new ArrayList<>();
        if (item.getAvailabilityWarning() != null && !item.getAvailabilityWarning().isBlank()) {
            parts.add(item.getAvailabilityWarning());
        }
        if (item.isPriceChanged() && !item.isPriceAcknowledged()) {
            parts.add("Price changed from LKR " + item.getPreviousUnitPrice().toPlainString()
                    + " to LKR " + item.getCurrentUnitPrice().toPlainString() + " (unacknowledged)");
        }
        return parts.isEmpty() ? "OK (In Stock)" : String.join(" | ", parts);
    }

    private K2639217_CartItem getSelectedItem() {
        int row = cartTable.getSelectedRow();
        if (row < 0 || row >= currentItems.size()) {
            JOptionPane.showMessageDialog(this, "Please select a cart item first.",
                    "Selection Required", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentItems.get(row);
    }

    private void adjustSelectedQuantity(int delta) {
        K2639217_CartItem item = getSelectedItem();
        if (item == null) {
            return;
        }
        int newQty = item.getQuantity() + delta;
        if (newQty <= 0) {
            int confirm = JOptionPane.showConfirmDialog(this,
                    "Remove " + item.getProduct().getProductName() + " from cart?",
                    "Remove Item", JOptionPane.YES_NO_OPTION);
            if (confirm == JOptionPane.YES_OPTION) {
                executeCartMutation(() -> cartService.removeItem(item.getProduct().getProductCode()));
            }
            return;
        }
        executeCartMutation(() -> cartService.updateItemQuantity(item.getProduct().getProductCode(), newQty));
    }

    private void editSelectedQuantity() {
        K2639217_CartItem item = getSelectedItem();
        if (item == null) {
            return;
        }
        String input = JOptionPane.showInputDialog(this,
                "Enter new quantity for " + item.getProduct().getProductName()
                        + " (Available: " + item.getProduct().getStockQuantity() + "):",
                String.valueOf(item.getQuantity()));
        if (input == null) {
            return;
        }
        int newQty;
        try {
            newQty = Integer.parseInt(input.trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter a valid positive whole number.",
                    "Invalid Quantity", JOptionPane.ERROR_MESSAGE);
            return;
        }
        executeCartMutation(() -> cartService.updateItemQuantity(item.getProduct().getProductCode(), newQty));
    }

    private void removeSelectedItem() {
        K2639217_CartItem item = getSelectedItem();
        if (item == null) {
            return;
        }
        executeCartMutation(() -> cartService.removeItem(item.getProduct().getProductCode()));
    }

    private void clearAllItems() {
        if (currentItems.isEmpty()) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Clear all items from your shopping cart?",
                "Confirm Clear Cart", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            executeCartMutation(cartService::clearCart);
        }
    }

    private void acknowledgePrices() {
        executeCartMutation(cartService::acknowledgePriceChanges);
    }

    @FunctionalInterface
    private interface CartTask {
        K2639217_Cart run() throws Exception;
    }

    private void executeCartMutation(CartTask task) {
        new SwingWorker<K2639217_Cart, Void>() {
            @Override
            protected K2639217_Cart doInBackground() throws Exception {
                return task.run();
            }

            @Override
            protected void done() {
                try {
                    renderCart(get());
                    if (onCartChanged != null) {
                        onCartChanged.run();
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_ShoppingCartPanel.this,
                            cause.getMessage(),
                            "Cart Update Failed",
                            JOptionPane.WARNING_MESSAGE);
                }
            }
        }.execute();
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
