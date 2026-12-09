package com.freshmart.gui;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.session.K2639217_SessionManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Multi-step Customer Checkout, Order Review, Order Confirmation, and Invoice Preview panel (M08 & M10).
 * Uses internal CardLayout and SwingWorker for all database and PDF operations.
 */
public class K2639217_CheckoutPanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Color BG_LIGHT = new Color(0xF3F4F6);
    private static final Color TEXT_PRIMARY = new Color(0x1F2937);
    private static final Color TEXT_SECONDARY = new Color(0x6B7280);
    private static final Color ERROR_RED = new Color(0xDC2626);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font BOLD_FONT = new Font("Segoe UI", Font.BOLD, 13);

    private static final String STEP_FORM = "form";
    private static final String STEP_REVIEW = "review";
    private static final String STEP_CONFIRMATION = "confirmation";
    private static final String STEP_INVOICE = "invoice";

    private final K2639217_OrderService orderService;
    private final K2639217_InvoiceService invoiceService;
    private final K2639217_CartService cartService;
    private final K2639217_AuthService authService;
    private final K2639217_SessionManager sessionManager;
    private final Runnable onBackToCart;
    private final Runnable onContinueShopping;
    private final Runnable onOrderCompleted;

    private final CardLayout stepLayout = new CardLayout();
    private final JPanel stepContainer = new JPanel(stepLayout);

    // Step 1: Form fields
    private JLabel custIdLabel;
    private JLabel custNicLabel;
    private JLabel custNameLabel;
    private JLabel custEmailLabel;
    private JTextField contactField;
    private JTextArea addressArea;
    private JComboBox<LocalDate> dateCombo;
    private JComboBox<K2639217_DeliveryTimeSlot> slotCombo;
    private JTextArea notesArea;
    private JLabel formBillingSummaryLabel;
    private JButton reviewOrderBtn;

    // Step 2: Review fields
    private JTextArea reviewHeaderArea;
    private DefaultTableModel reviewItemsModel;
    private JLabel reviewTotalsLabel;
    private JButton confirmOrderBtn;

    // Step 3: Confirmation fields
    private JTextArea confirmationSummaryArea;

    // Step 4: Invoice Preview fields
    private JTextArea invoicePreviewArea;

    private K2639217_OrderService.OrderReviewSnapshot currentReview;
    private K2639217_OrderService.OrderPlacementResult currentPlacement;

    public K2639217_CheckoutPanel(K2639217_OrderService orderService,
                                  K2639217_InvoiceService invoiceService,
                                  K2639217_CartService cartService,
                                  K2639217_AuthService authService,
                                  K2639217_SessionManager sessionManager,
                                  Runnable onBackToCart,
                                  Runnable onContinueShopping,
                                  Runnable onOrderCompleted) {
        this.orderService = orderService;
        this.invoiceService = invoiceService;
        this.cartService = cartService;
        this.authService = authService;
        this.sessionManager = sessionManager;
        this.onBackToCart = onBackToCart;
        this.onContinueShopping = onContinueShopping;
        this.onOrderCompleted = onOrderCompleted;

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);

        stepContainer.add(buildFormStep(), STEP_FORM);
        stepContainer.add(buildReviewStep(), STEP_REVIEW);
        stepContainer.add(buildConfirmationStep(), STEP_CONFIRMATION);
        stepContainer.add(buildInvoiceStep(), STEP_INVOICE);

        add(stepContainer, BorderLayout.CENTER);
    }

    public void loadCheckout() {
        sessionManager.requireCustomer();
        currentReview = null;
        currentPlacement = null;
        stepLayout.show(stepContainer, STEP_FORM);
        reviewOrderBtn.setEnabled(false);

        new SwingWorker<CheckoutInitData, Void>() {
            @Override
            protected CheckoutInitData doInBackground() throws Exception {
                K2639217_Customer profile = authService.getOwnProfile();
                List<K2639217_DeliveryTimeSlot> slots = orderService.getActiveDeliveryTimeSlots();
                K2639217_CartService.CartWithBilling cartData = cartService.getCartWithBillingPreview();
                return new CheckoutInitData(profile, slots, cartData);
            }

            @Override
            protected void done() {
                try {
                    CheckoutInitData data = get();
                    K2639217_Customer c = data.profile;
                    custIdLabel.setText(String.valueOf(c.getCustomerId()));
                    custNicLabel.setText(c.getNic());
                    custNameLabel.setText(c.getFullName());
                    custEmailLabel.setText(c.getEmail());
                    contactField.setText(c.getContactNumber());
                    addressArea.setText(c.getDefaultDeliveryAddress());
                    notesArea.setText("");

                    dateCombo.removeAllItems();
                    LocalDate today = LocalDate.now(K2639217_OrderService.BUSINESS_ZONE);
                    for (int d = K2639217_OrderService.MIN_LEAD_DAYS; d <= K2639217_OrderService.MAX_LEAD_DAYS; d++) {
                        dateCombo.addItem(today.plusDays(d));
                    }

                    slotCombo.removeAllItems();
                    for (K2639217_DeliveryTimeSlot slot : data.slots) {
                        slotCombo.addItem(slot);
                    }

                    K2639217_BillingResult billing = data.cartData.getBillingResult();
                    formBillingSummaryLabel.setText(
                            "Subtotal: LKR " + billing.getTotalProductSubtotal().toPlainString()
                                    + "  |  Discount: -LKR " + billing.getTotalDiscount().toPlainString()
                                    + "  |  Delivery: LKR " + billing.getTotalDeliveryFee().toPlainString()
                                    + "  |  Tax: LKR " + billing.getTotalTax().toPlainString()
                                    + "  |  Final Payable: LKR " + billing.getFinalPayableAmount().toPlainString()
                    );
                    reviewOrderBtn.setEnabled(billing.isCheckoutEligible());
                    if (!billing.isCheckoutEligible()) {
                        JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                                String.join("\n", billing.getValidationErrors()),
                                "Checkout Not Eligible", JOptionPane.WARNING_MESSAGE);
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                            "Unable to initialize checkout: " + cause.getMessage(),
                            "Checkout Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private JPanel buildFormStep() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(16, 20, 16, 20));

        JLabel title = new JLabel("Checkout - Delivery Details (Cash on Delivery)");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(PRIMARY_GREEN);
        panel.add(title, BorderLayout.NORTH);

        JPanel formGrid = new JPanel(new GridBagLayout());
        formGrid.setBackground(BG_LIGHT);
        formGrid.setBorder(new EmptyBorder(16, 20, 16, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 8, 6, 8);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        custIdLabel = new JLabel("-");
        custNicLabel = new JLabel("-");
        custNameLabel = new JLabel("-");
        custEmailLabel = new JLabel("-");
        contactField = new JTextField(24);
        addressArea = new JTextArea(3, 28);
        addressArea.setLineWrap(true);
        addressArea.setWrapStyleWord(true);
        dateCombo = new JComboBox<>();
        slotCombo = new JComboBox<>();
        notesArea = new JTextArea(3, 28);
        notesArea.setLineWrap(true);
        notesArea.setWrapStyleWord(true);

        addRow(formGrid, gbc, 0, "Customer ID:", custIdLabel);
        addRow(formGrid, gbc, 1, "NIC:", custNicLabel);
        addRow(formGrid, gbc, 2, "Full Name:", custNameLabel);
        addRow(formGrid, gbc, 3, "Email:", custEmailLabel);
        addRow(formGrid, gbc, 4, "Delivery Contact Number:", contactField);
        addRow(formGrid, gbc, 5, "Delivery Address:", new JScrollPane(addressArea));
        addRow(formGrid, gbc, 6, "Delivery Date (Tomorrow to +14 Days):", dateCombo);
        addRow(formGrid, gbc, 7, "Delivery Time Slot:", slotCombo);
        addRow(formGrid, gbc, 8, "Delivery Notes (Optional, max 500):", new JScrollPane(notesArea));

        panel.add(new JScrollPane(formGrid), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(8, 8));
        bottom.setBackground(Color.WHITE);
        formBillingSummaryLabel = new JLabel(" ");
        formBillingSummaryLabel.setFont(BOLD_FONT);
        formBillingSummaryLabel.setForeground(PRIMARY_GREEN);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setBackground(Color.WHITE);

        JButton backBtn = secondaryButton("Back to Cart");
        backBtn.addActionListener(e -> {
            if (onBackToCart != null) {
                onBackToCart.run();
            }
        });
        JButton cancelBtn = secondaryButton("Cancel Checkout");
        cancelBtn.addActionListener(e -> {
            if (onBackToCart != null) {
                onBackToCart.run();
            }
        });
        reviewOrderBtn = primaryButton("Review Order");
        reviewOrderBtn.addActionListener(e -> prepareReview());

        btns.add(backBtn);
        btns.add(cancelBtn);
        btns.add(reviewOrderBtn);

        bottom.add(formBillingSummaryLabel, BorderLayout.WEST);
        bottom.add(btns, BorderLayout.EAST);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildReviewStep() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(16, 20, 16, 20));

        JLabel title = new JLabel("Order Review - Please Confirm Details");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(PRIMARY_GREEN);
        panel.add(title, BorderLayout.NORTH);

        reviewHeaderArea = new JTextArea(6, 50);
        reviewHeaderArea.setFont(UI_FONT);
        reviewHeaderArea.setEditable(false);
        reviewHeaderArea.setBackground(BG_LIGHT);
        reviewHeaderArea.setBorder(new EmptyBorder(8, 10, 8, 10));

        String[] cols = {"Code", "Product Name", "Category", "Unit Price (LKR)", "Qty", "Subtotal (LKR)"};
        reviewItemsModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        JTable itemsTable = new JTable(reviewItemsModel);
        itemsTable.setFont(UI_FONT);
        itemsTable.setRowHeight(26);
        itemsTable.getTableHeader().setFont(BOLD_FONT);
        itemsTable.getTableHeader().setBackground(PRIMARY_GREEN);
        itemsTable.getTableHeader().setForeground(Color.WHITE);

        JPanel center = new JPanel(new BorderLayout(0, 8));
        center.setBackground(Color.WHITE);
        center.add(new JScrollPane(reviewHeaderArea), BorderLayout.NORTH);
        center.add(new JScrollPane(itemsTable), BorderLayout.CENTER);
        panel.add(center, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(8, 8));
        bottom.setBackground(BG_LIGHT);
        bottom.setBorder(new EmptyBorder(10, 12, 10, 12));

        reviewTotalsLabel = new JLabel(" ");
        reviewTotalsLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        reviewTotalsLabel.setForeground(PRIMARY_GREEN);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setBackground(BG_LIGHT);
        JButton backBtn = secondaryButton("Back to Edit");
        backBtn.addActionListener(e -> stepLayout.show(stepContainer, STEP_FORM));
        confirmOrderBtn = primaryButton("Confirm Order");
        confirmOrderBtn.addActionListener(e -> confirmOrder());

        btns.add(backBtn);
        btns.add(confirmOrderBtn);

        bottom.add(reviewTotalsLabel, BorderLayout.WEST);
        bottom.add(btns, BorderLayout.EAST);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildConfirmationStep() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(20, 24, 20, 24));

        JLabel title = new JLabel("Order Successfully Placed!");
        title.setFont(new Font("Segoe UI", Font.BOLD, 20));
        title.setForeground(PRIMARY_GREEN);
        panel.add(title, BorderLayout.NORTH);

        confirmationSummaryArea = new JTextArea(14, 50);
        confirmationSummaryArea.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        confirmationSummaryArea.setEditable(false);
        confirmationSummaryArea.setBackground(BG_LIGHT);
        confirmationSummaryArea.setBorder(new EmptyBorder(16, 16, 16, 16));
        panel.add(new JScrollPane(confirmationSummaryArea), BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        btns.setBackground(Color.WHITE);

        JButton viewInvoiceBtn = primaryButton("View Invoice");
        viewInvoiceBtn.addActionListener(e -> showInvoicePreview());

        JButton exportPdfBtn = primaryButton("Export Invoice PDF");
        exportPdfBtn.addActionListener(e -> exportInvoicePdf());

        JButton printBtn = secondaryButton("Print Invoice");
        printBtn.addActionListener(e -> printCurrentInvoice());

        JButton continueBtn = secondaryButton("Continue Shopping");
        continueBtn.addActionListener(e -> {
            if (onContinueShopping != null) {
                onContinueShopping.run();
            }
        });

        btns.add(viewInvoiceBtn);
        btns.add(exportPdfBtn);
        btns.add(printBtn);
        btns.add(continueBtn);
        panel.add(btns, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel buildInvoiceStep() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(new EmptyBorder(16, 20, 16, 20));

        JLabel title = new JLabel("Invoice Preview");
        title.setFont(new Font("Segoe UI", Font.BOLD, 18));
        title.setForeground(PRIMARY_GREEN);
        panel.add(title, BorderLayout.NORTH);

        invoicePreviewArea = new JTextArea(22, 72);
        invoicePreviewArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        invoicePreviewArea.setEditable(false);
        invoicePreviewArea.setBackground(BG_LIGHT);
        invoicePreviewArea.setBorder(new EmptyBorder(12, 12, 12, 12));
        panel.add(new JScrollPane(invoicePreviewArea), BorderLayout.CENTER);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 8));
        btns.setBackground(Color.WHITE);

        JButton exportBtn = primaryButton("Export Invoice PDF");
        exportBtn.addActionListener(e -> exportInvoicePdf());

        JButton printBtn = secondaryButton("Print Invoice");
        printBtn.addActionListener(e -> printCurrentInvoice());

        JButton backBtn = secondaryButton("Back to Confirmation");
        backBtn.addActionListener(e -> stepLayout.show(stepContainer, STEP_CONFIRMATION));

        JButton continueBtn = secondaryButton("Continue Shopping");
        continueBtn.addActionListener(e -> {
            if (onContinueShopping != null) {
                onContinueShopping.run();
            }
        });

        btns.add(exportBtn);
        btns.add(printBtn);
        btns.add(backBtn);
        btns.add(continueBtn);
        panel.add(btns, BorderLayout.SOUTH);
        return panel;
    }

    private void prepareReview() {
        LocalDate selectedDate = (LocalDate) dateCombo.getSelectedItem();
        K2639217_DeliveryTimeSlot selectedSlot = (K2639217_DeliveryTimeSlot) slotCombo.getSelectedItem();
        if (selectedDate == null || selectedSlot == null) {
            JOptionPane.showMessageDialog(this, "Please select a delivery date and time slot.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String addr = addressArea.getText();
        String contact = contactField.getText();
        String notes = notesArea.getText();

        reviewOrderBtn.setEnabled(false);
        new SwingWorker<K2639217_OrderService.OrderReviewSnapshot, Void>() {
            @Override
            protected K2639217_OrderService.OrderReviewSnapshot doInBackground() throws Exception {
                return orderService.prepareOrderReview(addr, contact, selectedDate, selectedSlot.getId(), notes);
            }

            @Override
            protected void done() {
                reviewOrderBtn.setEnabled(true);
                try {
                    currentReview = get();
                    populateReviewScreen(currentReview);
                    stepLayout.show(stepContainer, STEP_REVIEW);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                            cause.getMessage(), "Order Review Failed", JOptionPane.WARNING_MESSAGE);
                }
            }
        }.execute();
    }

    private void populateReviewScreen(K2639217_OrderService.OrderReviewSnapshot review) {
        K2639217_Customer c = review.getCustomer();
        reviewHeaderArea.setText(
                "Customer: " + c.getFullName() + " (ID: " + c.getCustomerId() + ", NIC: " + c.getNic() + ")\n"
                        + "Email: " + c.getEmail() + "  |  Delivery Contact: " + review.getDeliveryContact() + "\n"
                        + "Delivery Address: " + review.getDeliveryAddress() + "\n"
                        + "Delivery Date: " + review.getDeliveryDate()
                        + "  |  Time Slot: " + review.getDeliverySlot().getSlotName() + "\n"
                        + "Payment Method: " + K2639217_Order.PAYMENT_METHOD_COD + "\n"
                        + "Notes: " + (review.getInstructions() != null ? review.getInstructions() : "None")
        );

        reviewItemsModel.setRowCount(0);
        for (K2639217_CartItem item : review.getItems()) {
            reviewItemsModel.addRow(new Object[]{
                    item.getProduct().getProductCode(),
                    item.getProduct().getProductName(),
                    item.getProduct().getCategory().getCategoryName(),
                    item.getCurrentUnitPrice().toPlainString(),
                    item.getQuantity(),
                    item.getItemSubtotal().toPlainString()
            });
        }

        K2639217_BillingResult b = review.getBillingResult();
        reviewTotalsLabel.setText(
                "Subtotal: LKR " + b.getTotalProductSubtotal().toPlainString()
                        + " | Discount: -LKR " + b.getTotalDiscount().toPlainString()
                        + " | Delivery: LKR " + b.getTotalDeliveryFee().toPlainString()
                        + " | Tax: LKR " + b.getTotalTax().toPlainString()
                        + " | Final Payable (COD): LKR " + b.getFinalPayableAmount().toPlainString()
        );
    }

    private void confirmOrder() {
        if (currentReview == null) {
            return;
        }
        confirmOrderBtn.setEnabled(false);

        new SwingWorker<K2639217_OrderService.OrderPlacementResult, Void>() {
            @Override
            protected K2639217_OrderService.OrderPlacementResult doInBackground() throws Exception {
                return orderService.placeOrder(currentReview);
            }

            @Override
            protected void done() {
                confirmOrderBtn.setEnabled(true);
                try {
                    currentPlacement = get();
                    if (onOrderCompleted != null) {
                        onOrderCompleted.run();
                    }
                    populateConfirmationScreen(currentPlacement);
                    stepLayout.show(stepContainer, STEP_CONFIRMATION);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    if (cause instanceof K2639217_OrderService.ReviewChangedException) {
                        JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                                cause.getMessage(),
                                "Order Review Updated", JOptionPane.WARNING_MESSAGE);
                        prepareReview();
                    } else {
                        JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                                "Order placement failed: " + cause.getMessage(),
                                "Order Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }
        }.execute();
    }

    private void populateConfirmationScreen(K2639217_OrderService.OrderPlacementResult result) {
        K2639217_Order o = result.getOrder();
        K2639217_Invoice inv = result.getInvoice();
        confirmationSummaryArea.setText(
                "Order Number: " + o.getOrderCode() + "\n"
                        + "Invoice Number: " + inv.getInvoiceNumber() + "\n"
                        + "Order Status: " + o.getStatus().getDisplayName() + "\n"
                        + "Delivery Date: " + o.getDeliveryDate() + "\n"
                        + "Delivery Time Slot: " + o.getDeliverySlotName() + "\n"
                        + "Delivery Address: " + o.getDeliveryAddress() + "\n"
                        + "Final Payable Amount: LKR " + o.getFinalPayable().toPlainString() + "\n"
                        + "Payment Method: " + o.getPaymentMethod() + "\n"
                        + "Payment Status: " + o.getPaymentStatus().getDisplayName() + "\n"
        );
    }

    private void showInvoicePreview() {
        if (currentPlacement == null) {
            return;
        }
        long orderId = currentPlacement.getOrder().getOrderId();
        new SwingWorker<K2639217_Invoice, Void>() {
            @Override
            protected K2639217_Invoice doInBackground() throws Exception {
                return invoiceService.getInvoiceByOrderId(orderId);
            }

            @Override
            protected void done() {
                try {
                    K2639217_Invoice inv = get();
                    StringBuilder sb = new StringBuilder();
                    sb.append("====================================================================\n");
                    sb.append("                  FRESHMART GROCERY DELIVERY SYSTEM                 \n");
                    sb.append("====================================================================\n");
                    sb.append("Invoice No   : ").append(inv.getInvoiceNumber()).append("\n");
                    sb.append("Issued At    : ").append(inv.getIssueTimestamp() != null
                            ? inv.getIssueTimestamp().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "N/A").append("\n");
                    sb.append("Order No     : ").append(inv.getOrderCode()).append("\n");
                    sb.append("Customer     : ").append(inv.getCustomerName())
                            .append(" (ID: ").append(inv.getCustomerId())
                            .append(", NIC: ").append(inv.getCustomerNic()).append(")\n");
                    sb.append("Contact/Email: ").append(inv.getCustomerContact())
                            .append(" | ").append(inv.getCustomerEmail()).append("\n");
                    sb.append("Delivery     : ").append(inv.getDeliveryDate())
                            .append(" (").append(inv.getDeliverySlotName()).append(")\n");
                    sb.append("Address      : ").append(inv.getDeliveryAddress()).append("\n");
                    sb.append("Payment      : ").append(inv.getPaymentMethod())
                            .append(" [").append(inv.getPaymentStatus().getDisplayName()).append("]\n");
                    sb.append("--------------------------------------------------------------------\n");
                    sb.append(String.format("%-10s %-24s %-12s %10s %5s %10s%n",
                            "Code", "Product", "Category", "Price", "Qty", "Subtotal"));
                    sb.append("--------------------------------------------------------------------\n");
                    for (K2639217_OrderItem item : inv.getItems()) {
                        sb.append(String.format("%-10s %-24s %-12s %10s %5d %10s%n",
                                truncate(item.getProductCode(), 10),
                                truncate(item.getProductName(), 24),
                                truncate(item.getCategoryName(), 12),
                                item.getUnitPrice().toPlainString(),
                                item.getQuantity(),
                                item.getSubtotal().toPlainString()));
                    }
                    sb.append("--------------------------------------------------------------------\n");
                    for (K2639217_OrderCategorySummary cat : inv.getCategorySummaries()) {
                        sb.append(String.format("%s -> Sub: %s | Disc: %s | Deliv: %s | Tax(%s%%): %s | Total: %s%n",
                                cat.getCategoryName(),
                                cat.getSubtotal().toPlainString(),
                                cat.getDiscount().toPlainString(),
                                cat.getDeliveryFee().toPlainString(),
                                cat.getTaxRate().toPlainString(),
                                cat.getTaxAmount().toPlainString(),
                                cat.getPayableAmount().toPlainString()));
                    }
                    sb.append("--------------------------------------------------------------------\n");
                    sb.append("Product Subtotal    : LKR ").append(inv.getTotalProductValue().toPlainString()).append("\n");
                    sb.append("Discount Applied    : -LKR ").append(inv.getTotalDiscount().toPlainString()).append("\n");
                    sb.append("Discounted Subtotal : LKR ").append(inv.getDiscountedProductSubtotal().toPlainString()).append("\n");
                    sb.append("Delivery Fees       : LKR ").append(inv.getTotalDeliveryFee().toPlainString()).append("\n");
                    sb.append("Tax                 : LKR ").append(inv.getTotalTax().toPlainString()).append("\n");
                    sb.append("FINAL PAYABLE (COD) : LKR ").append(inv.getFinalAmount().toPlainString()).append("\n");
                    invoicePreviewArea.setText(sb.toString());
                    invoicePreviewArea.setCaretPosition(0);
                    stepLayout.show(stepContainer, STEP_INVOICE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                            "Unable to load invoice: " + cause.getMessage(),
                            "Invoice Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void exportInvoicePdf() {
        if (currentPlacement == null) {
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Invoice PDF");
        chooser.setFileFilter(new FileNameExtensionFilter("PDF Documents (*.pdf)", "pdf"));
        chooser.setSelectedFile(new File(currentPlacement.getInvoice().getInvoiceNumber() + ".pdf"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File target = chooser.getSelectedFile();
        if (!target.getName().toLowerCase().endsWith(".pdf")) {
            target = new File(target.getParentFile(), target.getName() + ".pdf");
        }
        final File finalTarget = target;

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                K2639217_Invoice freshInvoice = invoiceService.getInvoiceByOrderId(
                        currentPlacement.getOrder().getOrderId());
                invoiceService.exportInvoiceToPdf(freshInvoice, finalTarget);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                            "Invoice PDF exported to:\n" + finalTarget.getAbsolutePath(),
                            "PDF Exported", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                            "Failed to export PDF: " + cause.getMessage(),
                            "PDF Export Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void printCurrentInvoice() {
        if (currentPlacement == null) {
            return;
        }
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                K2639217_Invoice freshInvoice = invoiceService.getInvoiceByOrderId(
                        currentPlacement.getOrder().getOrderId());
                return invoiceService.printInvoice(freshInvoice);
            }

            @Override
            protected void done() {
                try {
                    if (Boolean.TRUE.equals(get())) {
                        JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                                "Invoice sent to printer.",
                                "Print Complete", JOptionPane.INFORMATION_MESSAGE);
                    }
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CheckoutPanel.this,
                            "Printing failed: " + cause.getMessage(),
                            "Print Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private String truncate(String val, int max) {
        if (val == null) {
            return "";
        }
        return val.length() <= max ? val : val.substring(0, max - 3) + "...";
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent comp) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.25;
        JLabel l = new JLabel(label);
        l.setFont(BOLD_FONT);
        l.setForeground(TEXT_PRIMARY);
        panel.add(l, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.75;
        comp.setFont(UI_FONT);
        panel.add(comp, gbc);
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

    private static final class CheckoutInitData {
        final K2639217_Customer profile;
        final List<K2639217_DeliveryTimeSlot> slots;
        final K2639217_CartService.CartWithBilling cartData;

        CheckoutInitData(K2639217_Customer profile,
                         List<K2639217_DeliveryTimeSlot> slots,
                         K2639217_CartService.CartWithBilling cartData) {
            this.profile = profile;
            this.slots = slots;
            this.cartData = cartData;
        }
    }
}
