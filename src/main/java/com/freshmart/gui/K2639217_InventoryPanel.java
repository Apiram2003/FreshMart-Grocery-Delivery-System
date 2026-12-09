package com.freshmart.gui;

import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_InventoryService;
import com.freshmart.service.K2639217_ProductService;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Inventory Management panel for the administrator interface.
 * Uses {@link K2639217_InventoryService} and {@link SwingWorker} for all operations.
 */
public class K2639217_InventoryPanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);

    private final K2639217_InventoryService inventoryService;
    private final K2639217_ProductRepository productRepository;
    private final K2639217_ProductService productService;
    private final K2639217_AuthService authService;

    private JTable inventoryTable;
    private DefaultTableModel tableModel;
    private JTextField searchField;
    private JComboBox<String> categoryFilterCombo;
    private JComboBox<String> stockStatusFilterCombo;

    public K2639217_InventoryPanel(
            K2639217_ProductRepository productRepository,
            K2639217_InventoryService inventoryService,
            K2639217_ProductService productService,
            K2639217_AuthService authService) {
        this.productRepository = productRepository;
        this.inventoryService = inventoryService;
        this.productService = productService;
        this.authService = authService;

        setLayout(new BorderLayout(0, 8));
        setBackground(Color.WHITE);
        initComponents();
        loadInventory();
    }

    public void filterByStockStatus(String status) {
        if (stockStatusFilterCombo != null) {
            stockStatusFilterCombo.setSelectedItem(status);
            loadInventory();
        }
    }

    private void initComponents() {
        JPanel toolbarPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        toolbarPanel.setBackground(new Color(0xF3F4F6));

        searchField = new JTextField(18);
        searchField.setFont(UI_FONT);
        searchField.addActionListener(e -> loadInventory());

        JButton searchBtn = new JButton("Search");
        searchBtn.addActionListener(e -> loadInventory());

        categoryFilterCombo = new JComboBox<>(new String[]{"All", "VEG", "FRT", "DRY", "HHE"});
        categoryFilterCombo.addActionListener(e -> loadInventory());

        stockStatusFilterCombo = new JComboBox<>(new String[]{"All", "In Stock", "Low Stock", "Out of Stock"});
        stockStatusFilterCombo.addActionListener(e -> loadInventory());

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.setBackground(DARK_GREEN);
        refreshBtn.setForeground(Color.WHITE);
        refreshBtn.setFocusPainted(false);
        refreshBtn.addActionListener(e -> loadInventory());

        toolbarPanel.add(new JLabel("Search:"));
        toolbarPanel.add(searchField);
        toolbarPanel.add(searchBtn);
        toolbarPanel.add(new JLabel("Category:"));
        toolbarPanel.add(categoryFilterCombo);
        toolbarPanel.add(new JLabel("Stock Status:"));
        toolbarPanel.add(stockStatusFilterCombo);
        toolbarPanel.add(refreshBtn);

        tableModel = new DefaultTableModel(
                new String[]{"Product Code", "Product Name", "Category", "Unit",
                        "Stock Qty", "Low-Stock Threshold", "Effective Stock Status", "Manual Override"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        inventoryTable = new JTable(tableModel);
        inventoryTable.setFont(UI_FONT);
        inventoryTable.setRowHeight(25);
        inventoryTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        inventoryTable.setRowSorter(new TableRowSorter<>(tableModel));
        inventoryTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel tableWrapper = new JPanel(new BorderLayout());
        tableWrapper.setBackground(Color.WHITE);
        tableWrapper.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        tableWrapper.add(new JScrollPane(inventoryTable), BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        buttonPanel.setBackground(Color.WHITE);

        JButton stockInBtn = actionBtn("Stock In", PRIMARY_GREEN);
        stockInBtn.addActionListener(e -> performStockIn());

        JButton stockOutBtn = actionBtn("Stock Out", new Color(0xD97706));
        stockOutBtn.addActionListener(e -> performStockOut());

        JButton adjustBtn = actionBtn("Adjust Stock", DARK_GREEN);
        adjustBtn.addActionListener(e -> performAdjustStock());

        JButton thresholdBtn = actionBtn("Update Threshold", new Color(0x2563EB));
        thresholdBtn.addActionListener(e -> performUpdateThreshold());

        JButton overrideBtn = actionBtn("Set Manual Status", new Color(0x7C3AED));
        overrideBtn.addActionListener(e -> performSetManualOverride());

        JButton resetBtn = actionBtn("Reset Stock Status", new Color(0x6B7280));
        resetBtn.addActionListener(e -> performResetStatus());

        JButton historyBtn = actionBtn("Movement History", new Color(0x1F2937));
        historyBtn.addActionListener(e -> showMovementHistoryDialog());

        buttonPanel.add(stockInBtn);
        buttonPanel.add(stockOutBtn);
        buttonPanel.add(adjustBtn);
        buttonPanel.add(thresholdBtn);
        buttonPanel.add(overrideBtn);
        buttonPanel.add(resetBtn);
        buttonPanel.add(historyBtn);

        add(toolbarPanel, BorderLayout.NORTH);
        add(tableWrapper, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
    }

    public void loadInventory() {
        String cat = (String) categoryFilterCombo.getSelectedItem();
        String categoryFilter = (cat == null || "All".equals(cat)) ? null : cat;
        String status = (String) stockStatusFilterCombo.getSelectedItem();
        String statusFilter = (status == null || "All".equals(status)) ? null : status;
        String search = searchField.getText().trim();

        new SwingWorker<List<K2639217_Product>, Void>() {
            @Override
            protected List<K2639217_Product> doInBackground() throws Exception {
                return productService.listProducts(categoryFilter, statusFilter,
                        search.isEmpty() ? null : search, false);
            }

            @Override
            protected void done() {
                try {
                    List<K2639217_Product> products = get();
                    tableModel.setRowCount(0);
                    for (K2639217_Product p : products) {
                        tableModel.addRow(new Object[]{
                                p.getProductCode(),
                                p.getProductName(),
                                p.getCategory() != null ? p.getCategory().getCodePrefix() : "N/A",
                                p.getUnitOfMeasure(),
                                p.getStockQuantity(),
                                p.getLowStockThreshold(),
                                p.computeEffectiveStockStatus(),
                                p.getManualStockStatusOverride() != null ? p.getManualStockStatusOverride() : "None"
                        });
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                            "Failed to load inventory: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void performStockIn() {
        loadSelectedProductThen(product -> showStockQuantityDialog(product, "Stock In", true));
    }

    private void performStockOut() {
        loadSelectedProductThen(product -> showStockQuantityDialog(product, "Stock Out", false));
    }

    private void showStockQuantityDialog(K2639217_Product product, String title, boolean isIn) {
        JTextField qtyField = new JTextField(12);
        JTextField reasonField = new JTextField(20);
        JLabel resultLabel = new JLabel("Resulting Quantity: " + product.getStockQuantity());

        qtyField.getDocument().addDocumentListener(new DocumentListener() {
            private void updatePreview() {
                try {
                    int delta = Integer.parseInt(qtyField.getText().trim());
                    int resulting = isIn ? product.getStockQuantity() + delta : product.getStockQuantity() - delta;
                    resultLabel.setText("Resulting Quantity: " + resulting);
                } catch (NumberFormatException ex) {
                    resultLabel.setText("Resulting Quantity: -");
                }
            }
            @Override public void insertUpdate(DocumentEvent e) { updatePreview(); }
            @Override public void removeUpdate(DocumentEvent e) { updatePreview(); }
            @Override public void changedUpdate(DocumentEvent e) { updatePreview(); }
        });

        Object[] fields = {
                "Product: " + product.getProductCode() + " - " + product.getProductName(),
                "Current Quantity: " + product.getStockQuantity(),
                (isIn ? "Quantity to Add:" : "Quantity to Remove:"), qtyField,
                resultLabel,
                "Mandatory Reason:", reasonField
        };

        int opt = JOptionPane.showConfirmDialog(this, fields, title, JOptionPane.OK_CANCEL_OPTION);
        if (opt != JOptionPane.OK_OPTION) {
            return;
        }
        int qty;
        try {
            qty = Integer.parseInt(qtyField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Enter a valid whole number quantity.",
                    "Validation Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        String reason = reasonField.getText().trim();

        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return isIn
                        ? inventoryService.stockIn(product.getProductCode(), qty, reason)
                        : inventoryService.stockOut(product.getProductCode(), qty, reason);
            }

            @Override
            protected void done() {
                try {
                    if (Boolean.TRUE.equals(get())) {
                        JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                title + " completed for " + product.getProductCode(),
                                "Success", JOptionPane.INFORMATION_MESSAGE);
                        loadInventory();
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                            title + " failed: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void performAdjustStock() {
        loadSelectedProductThen(product -> {
            JTextField newQtyField = new JTextField(String.valueOf(product.getStockQuantity()), 12);
            JTextField reasonField = new JTextField(20);
            JLabel deltaLabel = new JLabel("Resulting Change: 0");

            newQtyField.getDocument().addDocumentListener(new DocumentListener() {
                private void updatePreview() {
                    try {
                        int target = Integer.parseInt(newQtyField.getText().trim());
                        int diff = target - product.getStockQuantity();
                        deltaLabel.setText("Resulting Change: " + (diff >= 0 ? "+" + diff : diff)
                                + " (New Qty: " + target + ")");
                    } catch (NumberFormatException ex) {
                        deltaLabel.setText("Resulting Change: -");
                    }
                }
                @Override public void insertUpdate(DocumentEvent e) { updatePreview(); }
                @Override public void removeUpdate(DocumentEvent e) { updatePreview(); }
                @Override public void changedUpdate(DocumentEvent e) { updatePreview(); }
            });

            Object[] fields = {
                    "Product: " + product.getProductCode() + " - " + product.getProductName(),
                    "Current Quantity: " + product.getStockQuantity(),
                    "Corrected Quantity:", newQtyField,
                    deltaLabel,
                    "Mandatory Reason:", reasonField
            };

            int opt = JOptionPane.showConfirmDialog(this, fields, "Adjust Stock", JOptionPane.OK_CANCEL_OPTION);
            if (opt != JOptionPane.OK_OPTION) {
                return;
            }
            int newQty;
            try {
                newQty = Integer.parseInt(newQtyField.getText().trim());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Enter a valid non-negative integer.",
                        "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            String reason = reasonField.getText().trim();

            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return inventoryService.adjustStock(product.getProductCode(), newQty, reason);
                }

                @Override
                protected void done() {
                    try {
                        if (Boolean.TRUE.equals(get())) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Stock adjusted for " + product.getProductCode(),
                                    "Success", JOptionPane.INFORMATION_MESSAGE);
                            loadInventory();
                        }
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                "Stock adjustment failed: " + unwrapMessage(ex),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });
    }

    private void performUpdateThreshold() {
        loadSelectedProductThen(product -> {
            String input = JOptionPane.showInputDialog(this,
                    "Current Low-Stock Threshold for " + product.getProductCode() + ": "
                            + product.getLowStockThreshold() + "\nEnter new threshold:",
                    String.valueOf(product.getLowStockThreshold()));
            if (input == null) {
                return;
            }
            int threshold;
            try {
                threshold = Integer.parseInt(input.trim());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Enter a valid non-negative integer.",
                        "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return inventoryService.updateThreshold(product.getProductCode(), threshold);
                }

                @Override
                protected void done() {
                    try {
                        if (Boolean.TRUE.equals(get())) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Threshold updated.", "Success", JOptionPane.INFORMATION_MESSAGE);
                            loadInventory();
                        }
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                "Threshold update failed: " + unwrapMessage(ex),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });
    }

    private void performSetManualOverride() {
        loadSelectedProductThen(product -> {
            JComboBox<String> statusCombo = new JComboBox<>(new String[]{"Low Stock", "Out of Stock", "In Stock"});
            Object[] msg = {
                    "Product: " + product.getProductCode() + " - " + product.getProductName(),
                    "Current Qty: " + product.getStockQuantity()
                            + " | Effective Status: " + product.computeEffectiveStockStatus(),
                    "Restrictive Manual Override:", statusCombo
            };
            int opt = JOptionPane.showConfirmDialog(this, msg, "Set Manual Stock Status", JOptionPane.OK_CANCEL_OPTION);
            if (opt != JOptionPane.OK_OPTION) {
                return;
            }
            String chosen = (String) statusCombo.getSelectedItem();
            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return inventoryService.setManualStockStatusOverride(product.getProductCode(), chosen);
                }

                @Override
                protected void done() {
                    try {
                        if (Boolean.TRUE.equals(get())) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Manual stock status override saved.", "Success", JOptionPane.INFORMATION_MESSAGE);
                            loadInventory();
                        }
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                "Override rejected: " + unwrapMessage(ex),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });
    }

    private void performResetStatus() {
        loadSelectedProductThen(product -> {
            int opt = JOptionPane.showConfirmDialog(this,
                    "Clear manual override and recalculate automatic status for " + product.getProductCode() + "?",
                    "Reset Stock Status", JOptionPane.YES_NO_OPTION);
            if (opt != JOptionPane.YES_OPTION) {
                return;
            }
            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return inventoryService.resetStockStatus(product.getProductCode());
                }

                @Override
                protected void done() {
                    try {
                        if (Boolean.TRUE.equals(get())) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Stock status reset to automatic calculation.",
                                    "Success", JOptionPane.INFORMATION_MESSAGE);
                            loadInventory();
                        }
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                "Reset failed: " + unwrapMessage(ex),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });
    }

    // -------------------------------------------------------------------------
    // Read-Only Movement History & UTF-8 CSV Export (Task 13)
    // -------------------------------------------------------------------------

    private void showMovementHistoryDialog() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Stock Movement History (Read-Only)",
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(1020, 560);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout(0, 8));

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        filterPanel.setBackground(new Color(0xF3F4F6));

        JTextField prodFilterField = new JTextField(10);
        JComboBox<String> catCombo = new JComboBox<>(new String[]{"All", "VEG", "FRT", "DRY", "HHE"});
        JComboBox<String> typeCombo = new JComboBox<>(new String[]{
                "All", "INITIAL_STOCK", "STOCK_IN", "STOCK_OUT",
                "ADJUSTMENT", "ORDER_DEDUCTION", "ORDER_CANCELLATION"
        });
        JTextField fromDateField = new JTextField(9);
        JTextField toDateField = new JTextField(9);
        JButton applyBtn = new JButton("Filter");
        JButton exportBtn = actionBtn("Export CSV", PRIMARY_GREEN);

        filterPanel.add(new JLabel("Product Code:"));
        filterPanel.add(prodFilterField);
        filterPanel.add(new JLabel("Category:"));
        filterPanel.add(catCombo);
        filterPanel.add(new JLabel("Type:"));
        filterPanel.add(typeCombo);
        filterPanel.add(new JLabel("From (YYYY-MM-DD):"));
        filterPanel.add(fromDateField);
        filterPanel.add(new JLabel("To (YYYY-MM-DD):"));
        filterPanel.add(toDateField);
        filterPanel.add(applyBtn);
        filterPanel.add(exportBtn);

        DefaultTableModel histModel = new DefaultTableModel(
                new String[]{"Movement ID", "Product Code", "Product Name", "Movement Type",
                        "Previous Qty", "Signed Change", "New Qty", "Reason",
                        "Responsible User", "Date & Time"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable histTable = new JTable(histModel);
        histTable.setFont(UI_FONT);
        histTable.setRowHeight(24);
        histTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));

        Runnable loadHistory = () -> {
            LocalDateTime fromDt = null;
            LocalDateTime toDt = null;
            try {
                if (!fromDateField.getText().trim().isEmpty()) {
                    fromDt = LocalDate.parse(fromDateField.getText().trim()).atStartOfDay();
                }
                if (!toDateField.getText().trim().isEmpty()) {
                    toDt = LocalDate.parse(toDateField.getText().trim()).atTime(LocalTime.MAX);
                }
            } catch (DateTimeParseException ex) {
                JOptionPane.showMessageDialog(dialog, "Dates must use YYYY-MM-DD format.",
                        "Invalid Date", JOptionPane.ERROR_MESSAGE);
                return;
            }

            final String prodCode = prodFilterField.getText().trim();
            final String cat = "All".equals(catCombo.getSelectedItem()) ? null : (String) catCombo.getSelectedItem();
            final String type = "All".equals(typeCombo.getSelectedItem()) ? null : (String) typeCombo.getSelectedItem();
            final LocalDateTime fFrom = fromDt;
            final LocalDateTime fTo = toDt;

            new SwingWorker<List<K2639217_StockMovement>, Void>() {
                @Override
                protected List<K2639217_StockMovement> doInBackground() throws Exception {
                    long productId = 0L;
                    if (!prodCode.isEmpty()) {
                        K2639217_Product p = inventoryService.findProductByCode(prodCode);
                        if (p == null) {
                            return List.of();
                        }
                        productId = p.getProductId();
                    }
                    return inventoryService.getMovementHistory(productId, cat, type, fFrom, fTo);
                }

                @Override
                protected void done() {
                    try {
                        List<K2639217_StockMovement> list = get();
                        histModel.setRowCount(0);
                        for (K2639217_StockMovement m : list) {
                            String signed = m.getQuantityChange() > 0
                                    ? "+" + m.getQuantityChange()
                                    : String.valueOf(m.getQuantityChange());
                            histModel.addRow(new Object[]{
                                    m.getMovementId(),
                                    m.getProductCode(),
                                    m.getProductName(),
                                    m.getMovementType(),
                                    m.getPreviousQuantity(),
                                    signed,
                                    m.getNewQuantity(),
                                    m.getReason(),
                                    m.getAdministrator(),
                                    m.getTimestamp()
                            });
                        }
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(dialog,
                                "Failed to load movement history: " + unwrapMessage(ex),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        };

        applyBtn.addActionListener(e -> loadHistory.run());
        exportBtn.addActionListener(e -> exportTableToCsv(dialog, histModel));

        dialog.add(filterPanel, BorderLayout.NORTH);
        dialog.add(new JScrollPane(histTable), BorderLayout.CENTER);

        loadHistory.run();
        dialog.setVisible(true);
    }

    private void exportTableToCsv(Component parent, DefaultTableModel model) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Stock Movement History (UTF-8 CSV)");
        chooser.setSelectedFile(new File("freshmart_stock_movements.csv"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8))) {
            int cols = model.getColumnCount();
            for (int c = 0; c < cols; c++) {
                if (c > 0) writer.write(',');
                writer.write(escapeCsvText(model.getColumnName(c)));
            }
            writer.newLine();

            for (int r = 0; r < model.getRowCount(); r++) {
                for (int c = 0; c < cols; c++) {
                    if (c > 0) writer.write(',');
                    Object val = model.getValueAt(r, c);
                    String str = val != null ? val.toString() : "";
                    boolean isNumericCol = (c == 0 || c == 4 || c == 5 || c == 6);
                    writer.write(isNumericCol ? escapeCsvRaw(str) : escapeCsvText(str));
                }
                writer.newLine();
            }
            JOptionPane.showMessageDialog(parent, "Exported CSV to: " + file.getAbsolutePath(),
                    "Export Complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(parent, "CSV export failed: " + ex.getMessage(),
                    "Export Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Escapes CSV text fields and neutralizes spreadsheet formula injection (=, +, -, @, tab, CR). */
    public static String escapeCsvText(String value) {
        if (value == null) {
            return "\"\"";
        }
        String sanitized = value;
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@'
                    || first == '\t' || first == '\r') {
                sanitized = "'" + sanitized;
            }
        }
        return escapeCsvRaw(sanitized);
    }

    private static String escapeCsvRaw(String value) {
        if (value == null) {
            return "\"\"";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    private interface ProductConsumer {
        void accept(K2639217_Product product);
    }

    private void loadSelectedProductThen(ProductConsumer consumer) {
        int viewRow = inventoryTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product.",
                    "Selection Required", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int modelRow = inventoryTable.convertRowIndexToModel(viewRow);
        String code = (String) tableModel.getValueAt(modelRow, 0);

        new SwingWorker<K2639217_Product, Void>() {
            @Override
            protected K2639217_Product doInBackground() throws Exception {
                return inventoryService.findProductByCode(code);
            }

            @Override
            protected void done() {
                try {
                    K2639217_Product product = get();
                    if (product == null) {
                        JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                "Product not found: " + code, "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    consumer.accept(product);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                            "Error loading product: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private static JButton actionBtn(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        return btn;
    }

    private static String unwrapMessage(Exception ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }
}
