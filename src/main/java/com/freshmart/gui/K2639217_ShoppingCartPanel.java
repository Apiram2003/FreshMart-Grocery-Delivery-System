package com.freshmart.gui;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_CategoryBillingSummary;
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
    private final Runnable onProceedToCheckout;

    private JLabel bannerLabel;
    private JButton acknowledgePricesBtn;
    private JButton proceedToCheckoutBtn;
    private JTable cartTable;
    private DefaultTableModel tableModel;
    private JTable categoryBillingTable;
    private DefaultTableModel categoryBillingTableModel;

    private JLabel distinctCountLabel;
    private JLabel productSubtotalLabel;
    private JLabel discountLabel;
    private JLabel discountedSubtotalLabel;
    private JLabel deliveryFeeLabel;
    private JLabel taxLabel;
    private JLabel finalPayableLabel;
    private JLabel eligibilityLabel;
    private JTextArea validationWarningsArea;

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
        this(cartService, sessionManager, onContinueShopping, onCartChanged,
                onGuestSignIn, onGuestRegister, null);
    }

    public K2639217_ShoppingCartPanel(K2639217_CartService cartService,
                                      K2639217_SessionManager sessionManager,
                                      Runnable onContinueShopping,
                                      Runnable onCartChanged,
                                      Runnable onGuestSignIn,
                                      Runnable onGuestRegister,
                                      Runnable onProceedToCheckout) {
        this.cartService = cartService;
        this.sessionManager = sessionManager;
        this.onContinueShopping = onContinueShopping;
        this.onCartChanged = onCartChanged;
        this.onGuestSignIn = onGuestSignIn;
        this.onGuestRegister = onGuestRegister;
        this.onProceedToCheckout = onProceedToCheckout;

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

        JPanel actionsContainer = new JPanel(new BorderLayout(8, 2));
        actionsContainer.setBackground(BG_LIGHT);

        JPanel leftActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        leftActions.setBackground(BG_LIGHT);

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

        leftActions.add(incBtn);
        leftActions.add(decBtn);
        leftActions.add(editQtyBtn);
        leftActions.add(removeBtn);
        leftActions.add(clearBtn);
        leftActions.add(refreshBtn);

        JPanel rightActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        rightActions.setBackground(BG_LIGHT);

        JButton continueBtn = secondaryButton("Continue Shopping");
        continueBtn.addActionListener(e -> {
            if (onContinueShopping != null) {
                onContinueShopping.run();
            }
        });

        acknowledgePricesBtn = primaryButton("Acknowledge Price Changes");
        acknowledgePricesBtn.setVisible(false);
        acknowledgePricesBtn.addActionListener(e -> acknowledgePrices());

        proceedToCheckoutBtn = primaryButton("Proceed to Checkout");
        proceedToCheckoutBtn.setVisible(false);
        proceedToCheckoutBtn.setEnabled(false);
        proceedToCheckoutBtn.addActionListener(e -> {
            if (onProceedToCheckout != null) {
                onProceedToCheckout.run();
            }
        });

        rightActions.add(continueBtn);
        rightActions.add(acknowledgePricesBtn);
        rightActions.add(proceedToCheckoutBtn);

        actionsContainer.add(leftActions, BorderLayout.WEST);
        actionsContainer.add(rightActions, BorderLayout.EAST);

        bannerLabel = new JLabel("Loading shopping cart...");
        bannerLabel.setFont(BOLD_FONT);
        bannerLabel.setForeground(TEXT_SECONDARY);

        topPanel.add(actionsContainer, BorderLayout.NORTH);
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

        // Category Billing Breakdown Table
        String[] catColumns = {
                "Category", "Product Subtotal", "Min Order", "Discount Rate",
                "Discount", "Delivery Fee", "Tax Rate", "Tax", "Category Payable", "Min Order Status"
        };
        categoryBillingTableModel = new DefaultTableModel(catColumns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        categoryBillingTable = new JTable(categoryBillingTableModel);
        categoryBillingTable.setFont(UI_FONT);
        categoryBillingTable.setRowHeight(25);
        categoryBillingTable.getTableHeader().setFont(BOLD_FONT);
        categoryBillingTable.getTableHeader().setBackground(DARK_GREEN);
        categoryBillingTable.getTableHeader().setForeground(Color.WHITE);

        JPanel breakdownPanel = new JPanel(new BorderLayout(0, 4));
        breakdownPanel.setBackground(Color.WHITE);
        JLabel breakdownTitle = new JLabel("Category Billing Breakdown (Estimated)");
        breakdownTitle.setFont(BOLD_FONT);
        breakdownTitle.setForeground(TEXT_PRIMARY);
        breakdownPanel.add(breakdownTitle, BorderLayout.NORTH);
        breakdownPanel.add(new JScrollPane(categoryBillingTable), BorderLayout.CENTER);

        JSplitPane centerSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(cartTable), breakdownPanel);
        centerSplit.setResizeWeight(0.58);
        centerSplit.setDividerSize(6);
        add(centerSplit, BorderLayout.CENTER);

        // Bottom Summary & Warnings Panel
        JPanel bottomPanel = new JPanel(new BorderLayout(12, 8));
        bottomPanel.setBackground(BG_LIGHT);
        bottomPanel.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel leftBottom = new JPanel(new BorderLayout(0, 6));
        leftBottom.setBackground(BG_LIGHT);

        JPanel guestPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        guestPanel.setBackground(BG_LIGHT);
        guestNoticeLabel = new JLabel("Guest mode: you may preview billing, but you must sign in to place orders.");
        guestNoticeLabel.setFont(UI_FONT);
        guestNoticeLabel.setForeground(TEXT_SECONDARY);

        guestSignInBtn = primaryButton("Sign In to Checkout");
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

        validationWarningsArea = new JTextArea(4, 42);
        validationWarningsArea.setFont(UI_FONT);
        validationWarningsArea.setEditable(false);
        validationWarningsArea.setLineWrap(true);
        validationWarningsArea.setWrapStyleWord(true);
        validationWarningsArea.setBackground(Color.WHITE);
        validationWarningsArea.setForeground(ERROR_RED);
        validationWarningsArea.setBorder(new EmptyBorder(4, 6, 4, 6));

        leftBottom.add(guestPanel, BorderLayout.NORTH);
        leftBottom.add(new JScrollPane(validationWarningsArea), BorderLayout.CENTER);

        JPanel summaryPanel = new JPanel(new GridLayout(8, 1, 0, 2));
        summaryPanel.setBackground(BG_LIGHT);

        distinctCountLabel = rightLabel("Distinct Products: 0 | Total Units: 0", UI_FONT, TEXT_SECONDARY);
        productSubtotalLabel = rightLabel("Product Subtotal: LKR 0.00", UI_FONT, TEXT_PRIMARY);
        discountLabel = rightLabel("Discount: LKR 0.00", UI_FONT, TEXT_PRIMARY);
        discountedSubtotalLabel = rightLabel("Discounted Product Subtotal: LKR 0.00", UI_FONT, TEXT_PRIMARY);
        deliveryFeeLabel = rightLabel("Delivery Fee: LKR 0.00", UI_FONT, TEXT_PRIMARY);
        taxLabel = rightLabel("Tax: LKR 0.00", UI_FONT, TEXT_PRIMARY);
        finalPayableLabel = rightLabel("Estimated Final Payable: LKR 0.00",
                new Font("Segoe UI", Font.BOLD, 15), PRIMARY_GREEN);
        eligibilityLabel = rightLabel("Checkout Status: Cart is empty", BOLD_FONT, TEXT_SECONDARY);

        summaryPanel.add(distinctCountLabel);
        summaryPanel.add(productSubtotalLabel);
        summaryPanel.add(discountLabel);
        summaryPanel.add(discountedSubtotalLabel);
        summaryPanel.add(deliveryFeeLabel);
        summaryPanel.add(taxLabel);
        summaryPanel.add(finalPayableLabel);
        summaryPanel.add(eligibilityLabel);

        bottomPanel.add(leftBottom, BorderLayout.CENTER);
        bottomPanel.add(summaryPanel, BorderLayout.EAST);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    private JLabel rightLabel(String text, Font font, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font);
        l.setForeground(color);
        l.setHorizontalAlignment(SwingConstants.RIGHT);
        return l;
    }

    public void refreshCart() {
        boolean isGuest = sessionManager.isGuest();
        guestNoticeLabel.setVisible(isGuest);
        guestSignInBtn.setVisible(isGuest);
        guestRegisterBtn.setVisible(isGuest);

        bannerLabel.setForeground(TEXT_SECONDARY);
        bannerLabel.setText("Revalidating cart items and calculating billing preview...");

        new SwingWorker<K2639217_CartService.CartWithBilling, Void>() {
            @Override
            protected K2639217_CartService.CartWithBilling doInBackground() throws Exception {
                return cartService.getCartWithBillingPreview();
            }

            @Override
            protected void done() {
                try {
                    renderCartWithBilling(get());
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

    private void renderCartWithBilling(K2639217_CartService.CartWithBilling data) {
        K2639217_Cart cart = data.getCart();
        K2639217_BillingResult billing = data.getBillingResult();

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

        categoryBillingTableModel.setRowCount(0);
        for (K2639217_CategoryBillingSummary s : billing.getCategorySummaries()) {
            String minStatus = s.isMinimumOrderMet()
                    ? "Met"
                    : "Shortfall: LKR " + s.getMinimumOrderShortfall().toPlainString();
            categoryBillingTableModel.addRow(new Object[]{
                    s.getCategoryName(),
                    "LKR " + s.getProductSubtotal().toPlainString(),
                    "LKR " + s.getMinimumOrderRequirement().toPlainString(),
                    s.getDiscountRate().toPlainString() + "%",
                    "LKR " + s.getDiscountAmount().toPlainString(),
                    "LKR " + s.getDeliveryFee().toPlainString(),
                    s.getTaxRate().toPlainString() + "%",
                    "LKR " + s.getTaxAmount().toPlainString(),
                    "LKR " + s.getCategoryPayableAmount().toPlainString(),
                    minStatus
            });
        }

        distinctCountLabel.setText("Distinct Products: " + cart.getDistinctProductCount()
                + " | Total Units: " + cart.getTotalUnits());
        productSubtotalLabel.setText("Product Subtotal: LKR " + billing.getTotalProductSubtotal().toPlainString());
        discountLabel.setText("Discount (" + (billing.isDiscountEligible() ? "Eligible > LKR 10,000.00" : "Not Eligible")
                + "): -LKR " + billing.getTotalDiscount().toPlainString());
        discountedSubtotalLabel.setText("Discounted Product Subtotal: LKR "
                + billing.getDiscountedProductSubtotal().toPlainString());
        deliveryFeeLabel.setText("Delivery Fee: LKR " + billing.getTotalDeliveryFee().toPlainString());
        taxLabel.setText("Tax: LKR " + billing.getTotalTax().toPlainString());
        finalPayableLabel.setText("Estimated Final Payable: LKR " + billing.getFinalPayableAmount().toPlainString());

        boolean unackPrices = cart.hasUnacknowledgedPriceChanges();
        boolean availWarn = cart.hasAvailabilityWarnings();
        acknowledgePricesBtn.setVisible(unackPrices);
        boolean showCheckout = !sessionManager.isGuest() && onProceedToCheckout != null;
        proceedToCheckoutBtn.setVisible(showCheckout);
        proceedToCheckoutBtn.setEnabled(showCheckout && billing.isCheckoutEligible());

        if (currentItems.isEmpty()) {
            eligibilityLabel.setForeground(TEXT_SECONDARY);
            eligibilityLabel.setText("Checkout Status: Cart is empty");
            validationWarningsArea.setForeground(TEXT_SECONDARY);
            validationWarningsArea.setText("Your shopping cart is empty. Browse products to add items.");
            bannerLabel.setForeground(TEXT_SECONDARY);
            bannerLabel.setText("Your shopping cart is empty. Browse products to add items.");
        } else if (!billing.isCheckoutEligible()) {
            eligibilityLabel.setForeground(ERROR_RED);
            eligibilityLabel.setText("Checkout Status: Ineligible (see warnings)");
            validationWarningsArea.setForeground(ERROR_RED);
            validationWarningsArea.setText(String.join("\n", billing.getValidationErrors()));
            bannerLabel.setForeground(availWarn ? ERROR_RED : WARN_AMBER);
            bannerLabel.setText("Billing preview calculated, but checkout requirements are not yet met.");
        } else if (sessionManager.isGuest()) {
            eligibilityLabel.setForeground(WARN_AMBER);
            eligibilityLabel.setText("Checkout Status: Guest preview only (Sign in required)");
            validationWarningsArea.setForeground(TEXT_SECONDARY);
            validationWarningsArea.setText("All cart items and category minimums are valid. Sign in or register to place an order.");
            bannerLabel.setForeground(PRIMARY_GREEN);
            bannerLabel.setText("Billing preview up to date.");
        } else {
            eligibilityLabel.setForeground(PRIMARY_GREEN);
            eligibilityLabel.setText("Checkout Status: Eligible");
            validationWarningsArea.setForeground(PRIMARY_GREEN);
            validationWarningsArea.setText("All items are in stock, prices are acknowledged, and category minimums are met.");
            bannerLabel.setForeground(PRIMARY_GREEN);
            bannerLabel.setText("All cart items and category billing rules are valid.");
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
        new SwingWorker<K2639217_CartService.CartWithBilling, Void>() {
            @Override
            protected K2639217_CartService.CartWithBilling doInBackground() throws Exception {
                K2639217_Cart updatedCart = task.run();
                K2639217_BillingResult billing = cartService.calculateBillingPreview(updatedCart);
                return new K2639217_CartService.CartWithBilling(updatedCart, billing);
            }

            @Override
            protected void done() {
                try {
                    renderCartWithBilling(get());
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
