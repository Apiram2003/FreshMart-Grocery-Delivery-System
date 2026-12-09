package com.freshmart.gui;

import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Administrator Order Management panel (M12 + COD payment confirmation).
 * Supports multi-criteria search/filtering, 20/page pagination, status progression,
 * COD payment confirmation on delivery, and order cancellation.
 */
public class K2639217_AdminOrderManagementPanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Color BG_LIGHT = new Color(0xF3F4F6);
    private static final Color TEXT_SECONDARY = new Color(0x6B7280);
    private static final Color ERROR_RED = new Color(0xDC2626);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font BOLD_FONT = new Font("Segoe UI", Font.BOLD, 13);

    private final K2639217_OrderService orderService;
    private final K2639217_InvoiceService invoiceService;

    private JTextField searchField;
    private JComboBox<Object> statusCombo;
    private JComboBox<Object> paymentCombo;
    private JTextField deliveryDateField;
    private JTable orderTable;
    private DefaultTableModel tableModel;
    private JLabel statusLabel;
    private JButton prevBtn;
    private JButton nextBtn;
    private JLabel pageLabel;
    private JButton updateStatusBtn;
    private JButton cancelOrderBtn;

    private int currentPage = 1;
    private int totalPages = 1;
    private List<K2639217_Order> currentOrders = new ArrayList<>();

    public K2639217_AdminOrderManagementPanel(K2639217_OrderService orderService,
                                              K2639217_InvoiceService invoiceService) {
        this.orderService = orderService;
        this.invoiceService = invoiceService;

        setLayout(new BorderLayout(10, 10));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(12, 12, 12, 12));
        initComponents();
        loadOrders(1);
    }

    private void initComponents() {
        JPanel top = new JPanel(new GridLayout(2, 1, 0, 6));
        top.setBackground(BG_LIGHT);
        top.setBorder(new EmptyBorder(8, 10, 8, 10));

        JPanel filterRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        filterRow.setBackground(BG_LIGHT);

        searchField = new JTextField(16);
        searchField.setFont(UI_FONT);
        searchField.addActionListener(e -> loadOrders(1));

        statusCombo = new JComboBox<>();
        statusCombo.setFont(UI_FONT);
        statusCombo.addItem("All Statuses");
        for (K2639217_OrderStatus st : K2639217_OrderStatus.values()) {
            statusCombo.addItem(st);
        }

        paymentCombo = new JComboBox<>();
        paymentCombo.setFont(UI_FONT);
        paymentCombo.addItem("All Payments");
        for (K2639217_PaymentStatus ps : K2639217_PaymentStatus.values()) {
            paymentCombo.addItem(ps);
        }

        deliveryDateField = new JTextField(9);
        deliveryDateField.setToolTipText("YYYY-MM-DD");

        JButton searchBtn = primaryButton("Search");
        searchBtn.addActionListener(e -> loadOrders(1));

        JButton clearBtn = secondaryButton("Clear");
        clearBtn.addActionListener(e -> {
            searchField.setText("");
            statusCombo.setSelectedIndex(0);
            paymentCombo.setSelectedIndex(0);
            deliveryDateField.setText("");
            loadOrders(1);
        });

        JButton refreshBtn = secondaryButton("Refresh");
        refreshBtn.addActionListener(e -> loadOrders(currentPage));

        filterRow.add(new JLabel("Order # / Customer:"));
        filterRow.add(searchField);
        filterRow.add(new JLabel("Status:"));
        filterRow.add(statusCombo);
        filterRow.add(new JLabel("Payment:"));
        filterRow.add(paymentCombo);
        filterRow.add(new JLabel("Delivery Date:"));
        filterRow.add(deliveryDateField);
        filterRow.add(searchBtn);
        filterRow.add(clearBtn);
        filterRow.add(refreshBtn);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actionRow.setBackground(BG_LIGHT);

        JButton detailsBtn = secondaryButton("View Details");
        detailsBtn.addActionListener(e -> openSelectedDetails());

        JButton invoiceBtn = secondaryButton("View Invoice");
        invoiceBtn.addActionListener(e -> openSelectedInvoice());

        updateStatusBtn = primaryButton("Update Status");
        updateStatusBtn.setEnabled(false);
        updateStatusBtn.addActionListener(e -> updateSelectedStatus());

        cancelOrderBtn = secondaryButton("Cancel Order");
        cancelOrderBtn.setForeground(ERROR_RED);
        cancelOrderBtn.setEnabled(false);
        cancelOrderBtn.addActionListener(e -> cancelSelectedOrder());

        statusLabel = new JLabel("Loading orders...");
        statusLabel.setFont(UI_FONT);
        statusLabel.setForeground(TEXT_SECONDARY);

        actionRow.add(detailsBtn);
        actionRow.add(invoiceBtn);
        actionRow.add(updateStatusBtn);
        actionRow.add(cancelOrderBtn);
        actionRow.add(Box.createHorizontalStrut(12));
        actionRow.add(statusLabel);

        top.add(filterRow);
        top.add(actionRow);
        add(top, BorderLayout.NORTH);

        String[] cols = {
                "Order Number", "Customer Name", "Delivery Date", "Delivery Slot",
                "Final Payable (LKR)", "Order Status", "Payment Status", "Overdue"
        };
        tableModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        orderTable = new JTable(tableModel);
        orderTable.setFont(UI_FONT);
        orderTable.setRowHeight(28);
        orderTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        orderTable.getTableHeader().setFont(BOLD_FONT);
        orderTable.getTableHeader().setBackground(PRIMARY_GREEN);
        orderTable.getTableHeader().setForeground(Color.WHITE);
        orderTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionButtons();
            }
        });
        add(new JScrollPane(orderTable), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        bottom.setBackground(BG_LIGHT);
        prevBtn = secondaryButton("Previous");
        prevBtn.addActionListener(e -> {
            if (currentPage > 1) {
                loadOrders(currentPage - 1);
            }
        });
        pageLabel = new JLabel("Page 1 of 1");
        pageLabel.setFont(UI_FONT);
        nextBtn = secondaryButton("Next");
        nextBtn.addActionListener(e -> {
            if (currentPage < totalPages) {
                loadOrders(currentPage + 1);
            }
        });
        bottom.add(prevBtn);
        bottom.add(pageLabel);
        bottom.add(nextBtn);
        add(bottom, BorderLayout.SOUTH);
    }

    public void reloadOrders() {
        loadOrders(currentPage);
    }

    public void filterByStatus(K2639217_OrderStatus status) {
        if (statusCombo != null) {
            statusCombo.setSelectedItem(status != null ? status : "All Statuses");
            loadOrders(1);
        }
    }

    private void loadOrders(int page) {
        LocalDate deliveryDate;
        try {
            deliveryDate = parseOptionalDate(deliveryDateField.getText(), "Delivery date");
        } catch (IllegalArgumentException ex) {
            statusLabel.setForeground(ERROR_RED);
            statusLabel.setText(ex.getMessage());
            return;
        }
        String search = searchField.getText();
        Object selStatus = statusCombo.getSelectedItem();
        K2639217_OrderStatus status = selStatus instanceof K2639217_OrderStatus
                ? (K2639217_OrderStatus) selStatus : null;
        Object selPay = paymentCombo.getSelectedItem();
        K2639217_PaymentStatus paymentStatus = selPay instanceof K2639217_PaymentStatus
                ? (K2639217_PaymentStatus) selPay : null;

        statusLabel.setForeground(TEXT_SECONDARY);
        statusLabel.setText("Loading orders...");

        new SwingWorker<K2639217_OrderRepository.OrderPage, Void>() {
            @Override
            protected K2639217_OrderRepository.OrderPage doInBackground() throws Exception {
                return orderService.getAdminOrders(search, status, paymentStatus, deliveryDate, null, null, page);
            }

            @Override
            protected void done() {
                try {
                    K2639217_OrderRepository.OrderPage res = get();
                    currentPage = res.getCurrentPage();
                    totalPages = res.getTotalPages();
                    currentOrders = res.getItems();
                    LocalDate today = LocalDate.now(K2639217_OrderService.BUSINESS_ZONE);
                    LocalTime now = LocalTime.now(K2639217_OrderService.BUSINESS_ZONE);

                    tableModel.setRowCount(0);
                    for (K2639217_Order o : currentOrders) {
                        tableModel.addRow(new Object[]{
                                o.getOrderCode(),
                                o.getCustomerName(),
                                o.getDeliveryDate(),
                                o.getDeliverySlotName(),
                                o.getFinalPayable().toPlainString(),
                                o.getStatus().getDisplayName(),
                                o.getPaymentStatus().getDisplayName(),
                                o.isOverdue(today, now) ? "OVERDUE" : "-"
                        });
                    }
                    pageLabel.setText("Page " + currentPage + " of " + totalPages);
                    prevBtn.setEnabled(currentPage > 1);
                    nextBtn.setEnabled(currentPage < totalPages);
                    statusLabel.setForeground(TEXT_SECONDARY);
                    statusLabel.setText("Showing " + currentOrders.size() + " of " + res.getTotalItems() + " orders.");
                    updateActionButtons();
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    statusLabel.setForeground(ERROR_RED);
                    statusLabel.setText("Failed to load orders: " + c.getMessage());
                }
            }
        }.execute();
    }

    private void updateActionButtons() {
        int row = orderTable.getSelectedRow();
        if (row >= 0 && row < currentOrders.size()) {
            K2639217_Order selected = currentOrders.get(row);
            updateStatusBtn.setEnabled(!orderService.getPermittedProgressionStatuses(selected.getStatus()).isEmpty());
            cancelOrderBtn.setEnabled(orderService.isOrderCancellable(selected.getStatus()));
        } else {
            updateStatusBtn.setEnabled(false);
            cancelOrderBtn.setEnabled(false);
        }
    }

    private K2639217_Order getSelectedOrder() {
        int row = orderTable.getSelectedRow();
        if (row < 0 || row >= currentOrders.size()) {
            JOptionPane.showMessageDialog(this, "Please select an order first.",
                    "Selection Required", JOptionPane.INFORMATION_MESSAGE);
            return null;
        }
        return currentOrders.get(row);
    }

    private void openSelectedDetails() {
        K2639217_Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }
        new SwingWorker<K2639217_Order, Void>() {
            @Override
            protected K2639217_Order doInBackground() throws Exception {
                return orderService.getOrderById(selected.getOrderId());
            }

            @Override
            protected void done() {
                try {
                    K2639217_Order full = get();
                    if (full != null) {
                        K2639217_OrderDialogs.showOrderDetailsDialog(K2639217_AdminOrderManagementPanel.this, full);
                    }
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_AdminOrderManagementPanel.this,
                            c.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void openSelectedInvoice() {
        K2639217_Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }
        new SwingWorker<K2639217_Invoice, Void>() {
            @Override
            protected K2639217_Invoice doInBackground() throws Exception {
                return invoiceService.getInvoiceByOrderId(selected.getOrderId());
            }

            @Override
            protected void done() {
                try {
                    K2639217_Invoice inv = get();
                    if (inv != null) {
                        K2639217_OrderDialogs.showInvoiceDialog(
                                K2639217_AdminOrderManagementPanel.this, inv, invoiceService);
                    }
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_AdminOrderManagementPanel.this,
                            c.getMessage(), "Invoice Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void updateSelectedStatus() {
        K2639217_Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }
        List<K2639217_OrderStatus> nextStatuses = orderService.getPermittedProgressionStatuses(selected.getStatus());
        if (nextStatuses.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No forward status transitions available for this order.",
                    "Terminal Status", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JComboBox<K2639217_OrderStatus> nextCombo = new JComboBox<>(
                nextStatuses.toArray(new K2639217_OrderStatus[0]));
        JTextField notesField = new JTextField(24);
        JTextField codAmountField = new JTextField(selected.getFinalPayable().toPlainString(), 12);
        JCheckBox codConfirmedBox = new JCheckBox("Confirm full COD payment received (LKR "
                + selected.getFinalPayable().toPlainString() + ")");

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(BG_LIGHT);
        form.setBorder(new EmptyBorder(10, 12, 10, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 6, 5, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0; gbc.gridy = 0;
        form.add(new JLabel("Order:"), gbc);
        gbc.gridx = 1;
        form.add(new JLabel(selected.getOrderCode() + " (" + selected.getStatus().getDisplayName() + ")"), gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        form.add(new JLabel("Next Status:"), gbc);
        gbc.gridx = 1;
        form.add(nextCombo, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        form.add(new JLabel("Notes / Late Reason:"), gbc);
        gbc.gridx = 1;
        form.add(notesField, gbc);

        JLabel codLabel = new JLabel("COD Amount Received (LKR):");
        gbc.gridx = 0; gbc.gridy = 3;
        form.add(codLabel, gbc);
        gbc.gridx = 1;
        form.add(codAmountField, gbc);

        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        form.add(codConfirmedBox, gbc);

        Runnable toggleCodFields = () -> {
            boolean isDelivered = nextCombo.getSelectedItem() == K2639217_OrderStatus.DELIVERED;
            codLabel.setVisible(isDelivered);
            codAmountField.setVisible(isDelivered);
            codConfirmedBox.setVisible(isDelivered);
        };
        nextCombo.addActionListener(e -> toggleCodFields.run());
        toggleCodFields.run();

        int choice = JOptionPane.showConfirmDialog(this, form,
                "Update Order Status", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (choice != JOptionPane.OK_OPTION) {
            return;
        }

        K2639217_OrderStatus target = (K2639217_OrderStatus) nextCombo.getSelectedItem();
        BigDecimal codAmount = null;
        if (target == K2639217_OrderStatus.DELIVERED) {
            if (!codConfirmedBox.isSelected()) {
                JOptionPane.showMessageDialog(this, "You must confirm that the full COD payment was received.",
                        "COD Confirmation Required", JOptionPane.WARNING_MESSAGE);
                return;
            }
            try {
                codAmount = new BigDecimal(codAmountField.getText().trim());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Invalid COD amount format.",
                        "Invalid Amount", JOptionPane.ERROR_MESSAGE);
                return;
            }
        }
        final BigDecimal finalCodAmount = codAmount;
        final String notes = notesField.getText();

        new SwingWorker<K2639217_Order, Void>() {
            @Override
            protected K2639217_Order doInBackground() throws Exception {
                return orderService.progressOrderStatus(selected.getOrderId(), target, notes, finalCodAmount);
            }

            @Override
            protected void done() {
                try {
                    K2639217_Order updated = get();
                    JOptionPane.showMessageDialog(K2639217_AdminOrderManagementPanel.this,
                            "Order " + updated.getOrderCode() + " updated to "
                                    + updated.getStatus().getDisplayName()
                                    + " (Payment: " + updated.getPaymentStatus().getDisplayName() + ").",
                            "Status Updated", JOptionPane.INFORMATION_MESSAGE);
                    loadOrders(currentPage);
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_AdminOrderManagementPanel.this,
                            c.getMessage(), "Status Update Failed", JOptionPane.WARNING_MESSAGE);
                }
            }
        }.execute();
    }

    private void cancelSelectedOrder() {
        K2639217_Order selected = getSelectedOrder();
        if (selected == null) {
            return;
        }
        K2639217_OrderDialogs.showCancelOrderDialog(
                this, selected, true, orderService, () -> loadOrders(currentPage));
    }

    private LocalDate parseOptionalDate(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(label + " must use YYYY-MM-DD format.");
        }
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
