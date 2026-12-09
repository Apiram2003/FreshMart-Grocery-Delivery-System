package com.freshmart.gui;

import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Customer Order History and Cancellation panel (M11).
 * Displays only the authenticated customer's orders with search, filters, 20/page pagination,
 * order details, invoice preview/PDF export, and eligible full-order cancellation.
 */
public class K2639217_CustomerOrderHistoryPanel extends JPanel {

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
    private JTextField fromDateField;
    private JTextField toDateField;
    private JTable orderTable;
    private DefaultTableModel tableModel;
    private JLabel statusLabel;
    private JButton prevBtn;
    private JButton nextBtn;
    private JLabel pageLabel;
    private JButton cancelOrderBtn;

    private int currentPage = 1;
    private int totalPages = 1;
    private List<K2639217_Order> currentOrders = new ArrayList<>();

    public K2639217_CustomerOrderHistoryPanel(K2639217_OrderService orderService,
                                              K2639217_InvoiceService invoiceService) {
        this.orderService = orderService;
        this.invoiceService = invoiceService;

        setLayout(new BorderLayout(10, 10));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(12, 12, 12, 12));
        initComponents();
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

        fromDateField = new JTextField(9);
        fromDateField.setToolTipText("YYYY-MM-DD");
        toDateField = new JTextField(9);
        toDateField.setToolTipText("YYYY-MM-DD");

        JButton searchBtn = primaryButton("Search");
        searchBtn.addActionListener(e -> loadOrders(1));

        JButton clearBtn = secondaryButton("Clear");
        clearBtn.addActionListener(e -> {
            searchField.setText("");
            statusCombo.setSelectedIndex(0);
            fromDateField.setText("");
            toDateField.setText("");
            loadOrders(1);
        });

        JButton refreshBtn = secondaryButton("Refresh");
        refreshBtn.addActionListener(e -> loadOrders(currentPage));

        filterRow.add(new JLabel("Order #:"));
        filterRow.add(searchField);
        filterRow.add(new JLabel("Status:"));
        filterRow.add(statusCombo);
        filterRow.add(new JLabel("From (YYYY-MM-DD):"));
        filterRow.add(fromDateField);
        filterRow.add(new JLabel("To:"));
        filterRow.add(toDateField);
        filterRow.add(searchBtn);
        filterRow.add(clearBtn);
        filterRow.add(refreshBtn);

        JPanel actionRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        actionRow.setBackground(BG_LIGHT);

        JButton detailsBtn = primaryButton("View Order Details");
        detailsBtn.addActionListener(e -> openSelectedDetails());

        JButton invoiceBtn = secondaryButton("View Invoice");
        invoiceBtn.addActionListener(e -> openSelectedInvoice(false));

        JButton pdfBtn = secondaryButton("Export Invoice PDF");
        pdfBtn.addActionListener(e -> openSelectedInvoice(true));

        cancelOrderBtn = secondaryButton("Cancel Order");
        cancelOrderBtn.setForeground(ERROR_RED);
        cancelOrderBtn.setEnabled(false);
        cancelOrderBtn.addActionListener(e -> cancelSelectedOrder());

        statusLabel = new JLabel("Loading your orders...");
        statusLabel.setFont(UI_FONT);
        statusLabel.setForeground(TEXT_SECONDARY);

        actionRow.add(detailsBtn);
        actionRow.add(invoiceBtn);
        actionRow.add(pdfBtn);
        actionRow.add(cancelOrderBtn);
        actionRow.add(Box.createHorizontalStrut(12));
        actionRow.add(statusLabel);

        top.add(filterRow);
        top.add(actionRow);
        add(top, BorderLayout.NORTH);

        String[] cols = {
                "Order Number", "Order Date", "Delivery Date", "Delivery Slot",
                "Products", "Final Payable (LKR)", "Order Status", "Payment Status"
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
                updateCancelButtonState();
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

    private void loadOrders(int page) {
        LocalDate fromDate;
        LocalDate toDate;
        try {
            fromDate = parseOptionalDate(fromDateField.getText(), "From date");
            toDate = parseOptionalDate(toDateField.getText(), "To date");
        } catch (IllegalArgumentException ex) {
            statusLabel.setForeground(ERROR_RED);
            statusLabel.setText(ex.getMessage());
            return;
        }
        String search = searchField.getText();
        Object selStatus = statusCombo.getSelectedItem();
        K2639217_OrderStatus status = selStatus instanceof K2639217_OrderStatus
                ? (K2639217_OrderStatus) selStatus : null;

        statusLabel.setForeground(TEXT_SECONDARY);
        statusLabel.setText("Loading orders...");
        prevBtn.setEnabled(false);
        nextBtn.setEnabled(false);

        new SwingWorker<K2639217_OrderRepository.OrderPage, Void>() {
            @Override
            protected K2639217_OrderRepository.OrderPage doInBackground() throws Exception {
                return orderService.getCustomerOrders(search, status, fromDate, toDate, page);
            }

            @Override
            protected void done() {
                try {
                    K2639217_OrderRepository.OrderPage result = get();
                    currentPage = result.getCurrentPage();
                    totalPages = result.getTotalPages();
                    currentOrders = result.getItems();
                    tableModel.setRowCount(0);
                    for (K2639217_Order o : currentOrders) {
                        tableModel.addRow(new Object[]{
                                o.getOrderCode(),
                                o.getOrderDate(),
                                o.getDeliveryDate(),
                                o.getDeliverySlotName(),
                                o.getItems().size(),
                                o.getFinalPayable().toPlainString(),
                                o.getStatus().getDisplayName(),
                                o.getPaymentStatus().getDisplayName()
                        });
                    }
                    pageLabel.setText("Page " + currentPage + " of " + totalPages);
                    prevBtn.setEnabled(currentPage > 1);
                    nextBtn.setEnabled(currentPage < totalPages);
                    statusLabel.setForeground(TEXT_SECONDARY);
                    statusLabel.setText("Showing " + currentOrders.size() + " of " + result.getTotalItems() + " orders.");
                    updateCancelButtonState();
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    statusLabel.setForeground(ERROR_RED);
                    statusLabel.setText("Failed to load orders: " + c.getMessage());
                }
            }
        }.execute();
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

    private void updateCancelButtonState() {
        int row = orderTable.getSelectedRow();
        if (row >= 0 && row < currentOrders.size()) {
            cancelOrderBtn.setEnabled(orderService.isOrderCancellable(currentOrders.get(row).getStatus()));
        } else {
            cancelOrderBtn.setEnabled(false);
        }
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
                        K2639217_OrderDialogs.showOrderDetailsDialog(K2639217_CustomerOrderHistoryPanel.this, full);
                    }
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CustomerOrderHistoryPanel.this,
                            c.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void openSelectedInvoice(boolean directExport) {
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
                    if (inv == null) {
                        JOptionPane.showMessageDialog(K2639217_CustomerOrderHistoryPanel.this,
                                "Invoice not found for this order.", "Not Found", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    if (directExport) {
                        K2639217_OrderDialogs.exportInvoicePdf(
                                K2639217_CustomerOrderHistoryPanel.this, inv, invoiceService);
                    } else {
                        K2639217_OrderDialogs.showInvoiceDialog(
                                K2639217_CustomerOrderHistoryPanel.this, inv, invoiceService);
                    }
                } catch (Exception ex) {
                    Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_CustomerOrderHistoryPanel.this,
                            c.getMessage(), "Invoice Error", JOptionPane.ERROR_MESSAGE);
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
                this, selected, false, orderService, () -> loadOrders(currentPage));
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
