package com.freshmart.gui;

import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCancellation;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_OrderStatusHistory;
import com.freshmart.model.K2639217_Payment;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared Swing dialogs for Order Details, Invoice Preview/Export, and Order Cancellation
 * used by both Customer Order History and Administrator Order Management panels.
 */
public final class K2639217_OrderDialogs {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color BG_LIGHT = new Color(0xF3F4F6);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font BOLD_FONT = new Font("Segoe UI", Font.BOLD, 13);
    private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private K2639217_OrderDialogs() {
    }

    public static void showOrderDetailsDialog(Component parent, K2639217_Order o) {
        StringBuilder sb = new StringBuilder();
        sb.append("Order Number : ").append(o.getOrderCode()).append("\n");
        sb.append("Order Date   : ").append(o.getOrderDate()).append("\n");
        sb.append("Status       : ").append(o.getStatus().getDisplayName())
                .append("  |  Payment: ").append(o.getPaymentMethod())
                .append(" (").append(o.getPaymentStatus().getDisplayName()).append(")\n");
        sb.append("Customer     : ").append(o.getCustomerName())
                .append(" (ID: ").append(o.getCustomerId())
                .append(", NIC: ").append(o.getCustomerNic()).append(")\n");
        sb.append("Email/Contact: ").append(o.getCustomerEmail())
                .append(" | ").append(o.getCustomerContact()).append("\n");
        sb.append("Delivery     : ").append(o.getDeliveryDate())
                .append(" | Slot: ").append(o.getDeliverySlotName()).append("\n");
        sb.append("Address      : ").append(o.getDeliveryAddress()).append("\n");
        if (o.getInstructions() != null && !o.getInstructions().isBlank()) {
            sb.append("Notes        : ").append(o.getInstructions()).append("\n");
        }
        sb.append("\n--- Ordered Products (Historical Snapshot) ---\n");
        for (K2639217_OrderItem item : o.getItems()) {
            sb.append(String.format("%s | %s (%s) | LKR %s x %d %s = LKR %s%n",
                    item.getProductCode(), item.getProductName(),
                    item.getCategoryName() != null ? item.getCategoryName() : "-",
                    item.getUnitPrice().toPlainString(), item.getQuantity(),
                    item.getUnitOfMeasurement() != null ? item.getUnitOfMeasurement() : "",
                    item.getSubtotal().toPlainString()));
        }
        sb.append("\n--- Billing Breakdown ---\n");
        for (K2639217_OrderCategorySummary cs : o.getCategorySummaries()) {
            sb.append(String.format("%s -> Sub: %s | Disc: %s | Deliv: %s | Tax(%s%%): %s | Payable: %s%n",
                    cs.getCategoryName(), cs.getSubtotal().toPlainString(), cs.getDiscount().toPlainString(),
                    cs.getDeliveryFee().toPlainString(), cs.getTaxRate().toPlainString(),
                    cs.getTaxAmount().toPlainString(), cs.getPayableAmount().toPlainString()));
        }
        sb.append(String.format("Product Subtotal: LKR %s | Discount: -LKR %s | Delivery: LKR %s | Tax: LKR %s%n",
                o.getTotalProductValue().toPlainString(), o.getTotalDiscount().toPlainString(),
                o.getTotalDeliveryFee().toPlainString(), o.getTotalTax().toPlainString()));
        sb.append("Final Payable   : LKR ").append(o.getFinalPayable().toPlainString())
                .append("  |  Outstanding: LKR ").append(o.getOutstandingAmount().toPlainString()).append("\n");

        if (o.getCancellation() != null) {
            K2639217_OrderCancellation c = o.getCancellation();
            sb.append("\n--- Cancellation Details ---\n");
            sb.append("Reason : ").append(c.getReasonCode().getDisplayName()).append("\n");
            sb.append("Time   : ").append(c.getCreatedAt() != null ? c.getCreatedAt().format(TS_FMT) : "N/A").append("\n");
            sb.append("By     : ").append(c.getResponsibleUser()).append("\n");
            if (c.getNotes() != null && !c.getNotes().isBlank()) {
                sb.append("Notes  : ").append(c.getNotes()).append("\n");
            }
        }
        if (o.getPayment() != null) {
            K2639217_Payment p = o.getPayment();
            sb.append("\n--- COD Payment Confirmation ---\n");
            sb.append("Amount Received : LKR ").append(p.getAmount().toPlainString()).append("\n");
            sb.append("Received At     : ").append(p.getPaidAt() != null ? p.getPaidAt().format(TS_FMT) : "N/A").append("\n");
            sb.append("Confirmed By    : ").append(p.getConfirmedBy()).append("\n");
        }
        sb.append("\n--- Status History Timeline ---\n");
        for (K2639217_OrderStatusHistory h : o.getStatusHistories()) {
            sb.append(String.format("%s | %s -> %s | By: %s%s%n",
                    h.getCreatedAt() != null ? h.getCreatedAt().format(TS_FMT) : "-",
                    h.getFromStatus() != null ? h.getFromStatus().getDisplayName() : "NEW",
                    h.getToStatus().getDisplayName(),
                    h.getChangedBy(),
                    (h.getNotes() != null && !h.getNotes().isBlank()) ? " | " + h.getNotes() : ""));
        }

        JTextArea area = new JTextArea(sb.toString(), 24, 72);
        area.setFont(new Font("Monospaced", Font.PLAIN, 12));
        area.setEditable(false);
        area.setCaretPosition(0);
        JOptionPane.showMessageDialog(parent, new JScrollPane(area),
                "Order Details - " + o.getOrderCode(), JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showInvoiceDialog(Component parent, K2639217_Invoice inv,
                                         K2639217_InvoiceService invoiceService) {
        StringBuilder sb = new StringBuilder();
        sb.append("Invoice No   : ").append(inv.getInvoiceNumber()).append("\n");
        sb.append("Order No     : ").append(inv.getOrderCode())
                .append("  |  Order Status: ").append(inv.getOrderStatus().getDisplayName()).append("\n");
        sb.append("Payment      : ").append(inv.getPaymentMethod())
                .append(" (").append(inv.getPaymentStatus().getDisplayName()).append(")\n");
        sb.append("Customer     : ").append(inv.getCustomerName())
                .append(" (ID: ").append(inv.getCustomerId()).append(", NIC: ").append(inv.getCustomerNic()).append(")\n");
        sb.append("Delivery     : ").append(inv.getDeliveryDate()).append(" | ").append(inv.getDeliverySlotName()).append("\n");
        sb.append("Address      : ").append(inv.getDeliveryAddress()).append("\n\n");
        for (K2639217_OrderItem item : inv.getItems()) {
            sb.append(String.format("%-10s %-26s LKR %9s x %3d = LKR %10s%n",
                    item.getProductCode(), item.getProductName(),
                    item.getUnitPrice().toPlainString(), item.getQuantity(),
                    item.getSubtotal().toPlainString()));
        }
        sb.append("\nOriginal Invoice Total : LKR ").append(inv.getFinalAmount().toPlainString()).append("\n");
        sb.append("Outstanding Amount     : LKR ").append(inv.getOutstandingAmount().toPlainString()).append("\n");
        if (inv.getPayment() != null) {
            sb.append("COD Payment Received   : LKR ").append(inv.getPayment().getAmount().toPlainString())
                    .append(" (Confirmed by ").append(inv.getPayment().getConfirmedBy()).append(")\n");
        }
        if (inv.getCancellation() != null) {
            sb.append("Cancelled Reason       : ").append(inv.getCancellation().getReasonCode().getDisplayName()).append("\n");
        }

        JTextArea area = new JTextArea(sb.toString(), 20, 68);
        area.setFont(new Font("Monospaced", Font.PLAIN, 12));
        area.setEditable(false);
        area.setCaretPosition(0);

        Object[] options = {"Export PDF", "Print", "Close"};
        int choice = JOptionPane.showOptionDialog(parent, new JScrollPane(area),
                "Invoice - " + inv.getInvoiceNumber(),
                JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE,
                null, options, options[2]);

        if (choice == 0) {
            exportInvoicePdf(parent, inv, invoiceService);
        } else if (choice == 1) {
            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return invoiceService.printInvoice(inv);
                }

                @Override
                protected void done() {
                    try {
                        if (Boolean.TRUE.equals(get())) {
                            JOptionPane.showMessageDialog(parent, "Invoice sent to printer.",
                                    "Print Complete", JOptionPane.INFORMATION_MESSAGE);
                        }
                    } catch (Exception ex) {
                        Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                        JOptionPane.showMessageDialog(parent, "Print failed: " + c.getMessage(),
                                "Print Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        }
    }

    public static void exportInvoicePdf(Component parent, K2639217_Invoice inv,
                                        K2639217_InvoiceService invoiceService) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Invoice PDF");
        chooser.setFileFilter(new FileNameExtensionFilter("PDF Documents (*.pdf)", "pdf"));
        chooser.setSelectedFile(new File(inv.getInvoiceNumber() + ".pdf"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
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
                invoiceService.exportInvoiceToPdf(inv, finalTarget);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    JOptionPane.showMessageDialog(parent,
                            "Invoice PDF exported to:\n" + finalTarget.getAbsolutePath(),
                            "PDF Exported", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(parent, "PDF export failed: " + c.getMessage(),
                            "Export Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    public static void showCancelOrderDialog(Component parent, K2639217_Order order,
                                             boolean isAdmin, K2639217_OrderService orderService,
                                             Runnable onSuccess) {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(BG_LIGHT);
        panel.setBorder(new EmptyBorder(10, 12, 10, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        List<K2639217_CancellationReason> reasons = new ArrayList<>();
        for (K2639217_CancellationReason r : K2639217_CancellationReason.values()) {
            if (isAdmin || !r.isAdminOnly()) {
                reasons.add(r);
            }
        }
        JComboBox<K2639217_CancellationReason> reasonCombo = new JComboBox<>(
                reasons.toArray(new K2639217_CancellationReason[0]));
        JTextArea notesArea = new JTextArea(3, 28);
        notesArea.setLineWrap(true);
        notesArea.setWrapStyleWord(true);

        gbc.gridx = 0; gbc.gridy = 0;
        panel.add(new JLabel("Order Number:"), gbc);
        gbc.gridx = 1;
        JLabel ordLbl = new JLabel(order.getOrderCode() + " (" + order.getStatus().getDisplayName() + ")");
        ordLbl.setFont(BOLD_FONT);
        panel.add(ordLbl, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        panel.add(new JLabel("Original Payable:"), gbc);
        gbc.gridx = 1;
        panel.add(new JLabel("LKR " + order.getFinalPayable().toPlainString()), gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        panel.add(new JLabel("Cancellation Reason:"), gbc);
        gbc.gridx = 1;
        panel.add(reasonCombo, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        panel.add(new JLabel("Notes (required for Other):"), gbc);
        gbc.gridx = 1;
        panel.add(new JScrollPane(notesArea), gbc);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        JLabel warn = new JLabel("Note: Cancellation applies to the entire order and restores reserved stock.");
        warn.setFont(UI_FONT);
        warn.setForeground(PRIMARY_GREEN);
        panel.add(warn, gbc);

        Object[] btns = {"Confirm Cancellation", "Back"};
        int choice = JOptionPane.showOptionDialog(parent, panel,
                "Cancel Order " + order.getOrderCode(),
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE,
                null, btns, btns[1]);

        if (choice != 0) {
            return;
        }
        K2639217_CancellationReason reason = (K2639217_CancellationReason) reasonCombo.getSelectedItem();
        String notes = notesArea.getText();

        new SwingWorker<K2639217_Order, Void>() {
            @Override
            protected K2639217_Order doInBackground() throws Exception {
                return orderService.cancelOrder(order.getOrderId(), reason, notes);
            }

            @Override
            protected void done() {
                try {
                    K2639217_Order cancelled = get();
                    JOptionPane.showMessageDialog(parent,
                            "Order " + cancelled.getOrderCode() + " has been cancelled.\n"
                                    + "Payment Status: " + cancelled.getPaymentStatus().getDisplayName()
                                    + " | Outstanding: LKR " + cancelled.getOutstandingAmount().toPlainString(),
                            "Order Cancelled", JOptionPane.INFORMATION_MESSAGE);
                    if (onSuccess != null) {
                        onSuccess.run();
                    }
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(parent, "Cancellation failed: " + c.getMessage(),
                            "Cancellation Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }
}
