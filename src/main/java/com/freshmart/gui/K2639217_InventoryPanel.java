package com.freshmart.gui;

import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.model.K2639217_Category;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_InventoryRepository;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.service.K2639217_InventoryService;
import com.freshmart.service.K2639217_AuthService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.*;
import javax.swing.*;
import javax.swing.table.*;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

/**
 * Inventory Management panel for the administrator interface.
 * Provides stock management operations: Stock In, Stock Out, Adjust Stock,
 * threshold updates, manual overrides, and movement history.
 *
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_InventoryPanel extends JPanel {

    // UI Components
    private JTable inventoryTable;
    private DefaultTableModel tableModel;
    private TableRowSorter<DefaultTableModel> sorter;

    // Service components
    private final K2639217_InventoryService inventoryService;
    private final K2639217_ProductRepository productRepository;
    private final K2639217_ProductService productService;
    private final K2639217_AuthService authService;

    // Inventory form components
    private JTextField productCodeField;
    private JTextField productNameField;
    private JComboBox<String> categoryCombo;
    private JTextField stockQuantityField;
    private JTextField unitOfMeasureField;
    private JTextField lowStockThresholdField;
    private JTextField reasonField;
    private JTextField administratorField;
    private JButton stockInBtn;
    private JButton stockOutBtn;
    private JButton adjustStockBtn;
    private JButton updateThresholdBtn;
    private JButton resetStatusBtn;
    private JButton movementHistoryBtn;
    private JButton refreshBtn;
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

        // Initialize UI components
        initComponents();
    }

    private void initComponents() {
        setLayout(new BorderLayout(0, 0));

        // Toolbar panel
        JPanel toolbarPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbarPanel.setBackground(new java.awt.Color(240, 240, 240));

        // Search field
        searchField = new JTextField(20);
        searchField.addActionListener(e -> performSearch());

        // Category filter
        categoryFilterCombo = new JComboBox<>();
        categoryFilterCombo.addItem(null);
        categoryFilterCombo.addItem("VEG");
        categoryFilterCombo.addItem("FRT");
        categoryFilterCombo.addItem("DRY");
        categoryFilterCombo.addItem("HHE");
        categoryFilterCombo.addActionListener(e -> performFilter());

        // Stock status filter
        stockStatusFilterCombo = new JComboBox<>();
        stockStatusFilterCombo.addItem(null);
        stockStatusFilterCombo.addItem("In Stock");
        stockStatusFilterCombo.addItem("Low Stock");
        stockStatusFilterCombo.addItem("Out of Stock");
        stockStatusFilterCombo.addActionListener(e -> performFilter());

        // Refresh button
        refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> loadInventory());

        toolbarPanel.add(new JLabel("Search:"));
        toolbarPanel.add(searchField);
        toolbarPanel.add(new JLabel("Category:"));
        toolbarPanel.add(categoryFilterCombo);
        toolbarPanel.add(new JLabel("Stock:"));
        toolbarPanel.add(stockStatusFilterCombo);
        toolbarPanel.add(refreshBtn);

        // Table panel
        tableModel = new DefaultTableModel(
                new Object[][] {},
                new String[] {
                    "Product Code", "Product Name", "Category", "Unit",
                    "Stock Qty", "Low-stock Threshold", "Stock Status", "Manual Override"
                }
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        inventoryTable = new JTable(tableModel);
        sorter = new TableRowSorter<>(tableModel);
        inventoryTable.setRowSorter(sorter);

        JScrollPane tableScroll = new JScrollPane(inventoryTable);

        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.setBackground(new java.awt.Color(240, 240, 240));

        stockInBtn = new JButton("Stock In");
        stockInBtn.addActionListener(e -> showStockInDialog());

        stockOutBtn = new JButton("Stock Out");
        stockOutBtn.addActionListener(e -> showStockOutDialog());

        adjustStockBtn = new JButton("Adjust Stock");
        adjustStockBtn.addActionListener(e -> showAdjustStockDialog());

        updateThresholdBtn = new JButton("Update Threshold");
        updateThresholdBtn.addActionListener(e -> showUpdateThresholdDialog());

        resetStatusBtn = new JButton("Reset Status");
        resetStatusBtn.addActionListener(e -> resetStockStatus());

        movementHistoryBtn = new JButton("Movement History");
        movementHistoryBtn.addActionListener(e -> showMovementHistory());

        buttonPanel.add(stockInBtn);
        buttonPanel.add(stockOutBtn);
        buttonPanel.add(adjustStockBtn);
        buttonPanel.add(updateThresholdBtn);
        buttonPanel.add(resetStatusBtn);
        buttonPanel.add(movementHistoryBtn);

        // Add all panels
        add(toolbarPanel, BorderLayout.NORTH);
        add(tableScroll, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);

        // Load initial inventory
        loadInventory();
    }

    /** Load inventory from the database and refresh the table. */
    private void loadInventory() {
        SwingWorker<List<K2639217_Product>, Void> worker = new SwingWorker<List<K2639217_Product>, Void>() {
            @Override
            protected List<K2639217_Product> doInBackground() {
                try {
                    // Use productService to list all products
                    return productService.listProducts(null, null, null, true);
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                            "Failed to load inventory: " + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                    return null;
                }
            }

            @Override
            protected void done() {
                try {
                    List<K2639217_Product> products = get();
                    if (products != null) {
                        tableModel.setRowCount(0);
                        for (K2639217_Product product : products) {
                            Object[] row = {
                                product.getProductCode(),
                                product.getProductName(),
                                product.getCategory() != null ? product.getCategory().getCategoryName() : "N/A",
                                product.getUnitOfMeasure() != null ? product.getUnitOfMeasure() : "N/A",
                                product.getStockQuantity(),
                                product.getLowStockThreshold(),
                                product.getStockStatus(),
                                "No"  // Manual override flag
                            };
                            tableModel.addRow(row);
                        }
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                            "Failed to load inventory: " + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    /** Perform search based on search field text. */
    private void performSearch() {
        String searchTerm = searchField.getText().trim();
        if (searchTerm.isEmpty()) {
            performFilter();
            return;
        }

        SwingWorker<List<K2639217_Product>, Void> worker = new SwingWorker<List<K2639217_Product>, Void>() {
            @Override
            protected List<K2639217_Product> doInBackground() {
                try {
                    // Use productService to search by code or name
                    // Try exact product code match first (case-insensitive)
                    List<K2639217_Product> products = productService.searchByCode(null, searchTerm);
                    // If no exact code match, do case-insensitive name search
                    if (products.isEmpty()) {
                        products = productService.searchByName(null, searchTerm);
                    }
                    return products;
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            protected void done() {
                try {
                    List<K2639217_Product> products = get();
                    if (products != null) {
                        tableModel.setRowCount(0);
                        for (K2639217_Product product : products) {
                            Object[] row = {
                                product.getProductCode(),
                                product.getProductName(),
                                product.getCategory() != null ? product.getCategory().getCategoryName() : "N/A",
                                product.getUnitOfMeasure() != null ? product.getUnitOfMeasure() : "N/A",
                                product.getStockQuantity(),
                                product.getLowStockThreshold(),
                                product.getStockStatus(),
                                "No"
                            };
                            tableModel.addRow(row);
                        }
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                            "Failed to search inventory: " + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    /** Perform filtering based on category and stock filters. */
    private void performFilter() {
        String categoryCode = (String) categoryFilterCombo.getSelectedItem();
        String stockStatus = (String) stockStatusFilterCombo.getSelectedItem();

        SwingWorker<List<K2639217_Product>, Void> worker = new SwingWorker<List<K2639217_Product>, Void>() {
            @Override
            protected List<K2639217_Product> doInBackground() {
                try {
                    // Use productService to list products with filters
                    return productService.listProducts(categoryCode, stockStatus, null, true);
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            protected void done() {
                try {
                    List<K2639217_Product> products = get();
                    if (products != null) {
                        tableModel.setRowCount(0);
                        for (K2639217_Product product : products) {
                            Object[] row = {
                                product.getProductCode(),
                                product.getProductName(),
                                product.getCategory() != null ? product.getCategory().getCategoryName() : "N/A",
                                product.getUnitOfMeasure() != null ? product.getUnitOfMeasure() : "N/A",
                                product.getStockQuantity(),
                                product.getLowStockThreshold(),
                                product.getStockStatus(),
                                "No"
                            };
                            tableModel.addRow(row);
                        }
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                            "Failed to filter inventory: " + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    /** Show Stock In dialog. */
    private void showStockInDialog() {
        int selectedRow = inventoryTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String productCode = (String) tableModel.getValueAt(selectedRow, 0);
        K2639217_Product product;
        try {
            product = productRepository.findProductLocked(null, productCode);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this,
                    "Database error: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (product == null) {
            JOptionPane.showMessageDialog(this,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }

        JTextField quantityField = new JTextField("1");
        JTextField reasonField = new JTextField();

        Object[] message = {
            "Product Code: " + product.getProductCode(),
            "Product Name: " + product.getProductName(),
            "Current Stock: " + product.getStockQuantity(),
            "Quantity to add:", quantityField,
            "Reason:", reasonField
        };

        int option = JOptionPane.showConfirmDialog(this, message, "Stock In", JOptionPane.OK_CANCEL_OPTION);
        if (option == JOptionPane.OK_OPTION) {
            try {
                int quantity = Integer.parseInt(quantityField.getText().trim());
                String reason = reasonField.getText().trim();

                if (quantity <= 0) {
                    JOptionPane.showMessageDialog(this, "Quantity must be a positive whole number.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                if (reason.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Reason is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                SwingWorker<Boolean, Void> worker = new SwingWorker<Boolean, Void>() {
                    @Override
                    protected Boolean doInBackground() throws Exception {
                        return inventoryService.stockIn(null, product.getProductCode(), quantity, reason, "ADMIN");
                    }

                    @Override
                    protected void done() {
                        try {
                            boolean success = get();
                            if (success) {
                                JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                        "Stock In successful for product " + product.getProductCode(),
                                        "Success", JOptionPane.INFORMATION_MESSAGE);
                                loadInventory();
                            } else {
                                JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                        "Stock In failed.", "Error", JOptionPane.ERROR_MESSAGE);
                            }
                        } catch (Exception e) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Failed to perform Stock In: " + e.getMessage(),
                                    "Error", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                };
                worker.execute();
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, "Invalid quantity format.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /** Show Stock Out dialog. */
    private void showStockOutDialog() {
        int selectedRow = inventoryTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String productCode = (String) tableModel.getValueAt(selectedRow, 0);
        K2639217_Product product;
        try {
            product = productRepository.findProductLocked(null, productCode);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this,
                    "Database error: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (product == null) {
            JOptionPane.showMessageDialog(this,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }

        JTextField quantityField = new JTextField("1");
        JTextField reasonField = new JTextField();

        Object[] message = {
            "Product Code: " + product.getProductCode(),
            "Product Name: " + product.getProductName(),
            "Current Stock: " + product.getStockQuantity(),
            "Quantity to remove:", quantityField,
            "Reason:", reasonField
        };

        int option = JOptionPane.showConfirmDialog(this, message, "Stock Out", JOptionPane.OK_CANCEL_OPTION);
        if (option == JOptionPane.OK_OPTION) {
            try {
                int quantity = Integer.parseInt(quantityField.getText().trim());
                String reason = reasonField.getText().trim();

                if (quantity <= 0) {
                    JOptionPane.showMessageDialog(this, "Quantity must be a positive whole number.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                if (reason.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Reason is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                if (quantity > product.getStockQuantity()) {
                    JOptionPane.showMessageDialog(this, "Insufficient stock. Available: " + product.getStockQuantity(), "Insufficient Stock", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                SwingWorker<Boolean, Void> worker = new SwingWorker<Boolean, Void>() {
                    @Override
                    protected Boolean doInBackground() throws Exception {
                        return inventoryService.stockOut(null, product.getProductCode(), quantity, reason, "ADMIN");
                    }

                    @Override
                    protected void done() {
                        try {
                            boolean success = get();
                            if (success) {
                                JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                        "Stock Out successful for product " + product.getProductCode(),
                                        "Success", JOptionPane.INFORMATION_MESSAGE);
                                loadInventory();
                            } else {
                                JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                        "Stock Out failed.", "Error", JOptionPane.ERROR_MESSAGE);
                            }
                        } catch (Exception e) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Failed to perform Stock Out: " + e.getMessage(),
                                    "Error", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                };
                worker.execute();
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, "Invalid quantity format.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /** Show Adjust Stock dialog. */
    private void showAdjustStockDialog() {
        int selectedRow = inventoryTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String productCode = (String) tableModel.getValueAt(selectedRow, 0);
        K2639217_Product product;
        try {
            product = productRepository.findProductLocked(null, productCode);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this,
                    "Database error: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (product == null) {
            JOptionPane.showMessageDialog(this,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }

        JTextField newQuantityField = new JTextField(String.valueOf(product.getStockQuantity()));
        JTextField reasonField = new JTextField();

        Object[] message = {
            "Product Code: " + product.getProductCode(),
            "Product Name: " + product.getProductName(),
            "Current Stock:", newQuantityField,
            "New stock quantity must be non-negative:",
            "Reason:", reasonField
        };

        int option = JOptionPane.showConfirmDialog(this, message, "Adjust Stock", JOptionPane.OK_CANCEL_OPTION);
        if (option == JOptionPane.OK_OPTION) {
            try {
                int newQuantity = Integer.parseInt(newQuantityField.getText().trim());
                String reason = reasonField.getText().trim();

                if (newQuantity < 0) {
                    JOptionPane.showMessageDialog(this, "Corrected quantity must be non-negative.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                if (reason.isEmpty()) {
                    JOptionPane.showMessageDialog(this, "Reason is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                SwingWorker<Boolean, Void> worker = new SwingWorker<Boolean, Void>() {
                    @Override
                    protected Boolean doInBackground() throws Exception {
                        return inventoryService.adjustStock(null, product.getProductCode(), newQuantity, reason, "ADMIN");
                    }

                    @Override
                    protected void done() {
                        try {
                            boolean success = get();
                            if (success) {
                                JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                        "Stock adjustment successful for product " + product.getProductCode(),
                                        "Success", JOptionPane.INFORMATION_MESSAGE);
                                loadInventory();
                            } else {
                                JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                        "Stock adjustment failed.", "Error", JOptionPane.ERROR_MESSAGE);
                            }
                        } catch (Exception e) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Failed to perform stock adjustment: " + e.getMessage(),
                                    "Error", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                };
                worker.execute();
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, "Invalid quantity format.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /** Show Update Threshold dialog. */
    private void showUpdateThresholdDialog() {
        int selectedRow = inventoryTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String productCode = (String) tableModel.getValueAt(selectedRow, 0);
        K2639217_Product product;
        try {
            product = productRepository.findProductLocked(null, productCode);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this,
                    "Database error: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (product == null) {
            JOptionPane.showMessageDialog(this,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }

        JTextField newThresholdField = new JTextField(String.valueOf(product.getLowStockThreshold()));
        JTextField administratorField = new JTextField("ADMIN");

        Object[] message = {
            "Product Code: " + product.getProductCode(),
            "Product Name: " + product.getProductName(),
            "Current threshold:", newThresholdField,
            "Administrator:", administratorField
        };

        int option = JOptionPane.showConfirmDialog(this, message, "Update Threshold", JOptionPane.OK_CANCEL_OPTION);
        if (option == JOptionPane.OK_OPTION) {
            try {
                int newThreshold = Integer.parseInt(newThresholdField.getText().trim());
                String admin = administratorField.getText().trim();

                if (newThreshold < 0) {
                    JOptionPane.showMessageDialog(this, "Threshold must be non-negative.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }

                SwingWorker<Boolean, Void> worker = new SwingWorker<Boolean, Void>() {
                    @Override
                    protected Boolean doInBackground() throws Exception {
                        return inventoryService.updateThreshold(null, product.getProductCode(), newThreshold, admin);
                    }

                    @Override
                    protected void done() {
                        try {
                            boolean success = get();
                            if (success) {
                                JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                        "Threshold update successful for product " + product.getProductCode(),
                                        "Success", JOptionPane.INFORMATION_MESSAGE);
                                loadInventory();
                            } else {
                                JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                        "Threshold update failed.", "Error", JOptionPane.ERROR_MESSAGE);
                            }
                        } catch (Exception e) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Failed to update threshold: " + e.getMessage(),
                                    "Error", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                };
                worker.execute();
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, "Invalid threshold format.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /** Reset stock status (recalculate automatic status). */
    private void resetStockStatus() {
        int selectedRow = inventoryTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String productCode = (String) tableModel.getValueAt(selectedRow, 0);
        K2639217_Product product;
        try {
            product = productRepository.findProductLocked(null, productCode);
        } catch (SQLException e) {
            JOptionPane.showMessageDialog(this,
                    "Database error: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (product == null) {
            JOptionPane.showMessageDialog(this,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }

        JTextField administratorField = new JTextField("ADMIN");

        Object[] message = {
            "Product Code: " + product.getProductCode(),
            "Product Name: " + product.getProductName(),
            "Reset stock status to automatic calculation?",
            "Administrator:", administratorField
        };

        int option = JOptionPane.showConfirmDialog(this, message, "Reset Status", JOptionPane.YES_NO_OPTION);
        if (option == JOptionPane.YES_OPTION) {
            String admin = administratorField.getText().trim();

            SwingWorker<Boolean, Void> worker = new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return inventoryService.resetStockStatus(null, product.getProductCode(), admin);
                }

                @Override
                protected void done() {
                    try {
                        boolean success = get();
                        if (success) {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Stock status reset successful for product " + product.getProductCode(),
                                    "Success", JOptionPane.INFORMATION_MESSAGE);
                            loadInventory();
                        } else {
                            JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                    "Stock status reset failed.", "Error", JOptionPane.ERROR_MESSAGE);
                        }
                    } catch (Exception e) {
                        JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                                "Failed to reset stock status: " + e.getMessage(),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            };
            worker.execute();
        }
    }

    /** Show Movement History dialog. */
    private void showMovementHistory() {
        SwingWorker<List<K2639217_StockMovement>, Void> worker = new SwingWorker<List<K2639217_StockMovement>, Void>() {
            @Override
            protected List<K2639217_StockMovement> doInBackground() throws Exception {
                return inventoryService.getMovementHistory(null, 0, null, null);
            }

            @Override
            protected void done() {
                try {
                    List<K2639217_StockMovement> movements = get();
                    if (movements != null) {
                        showMovementHistoryDialog(movements);
                    }
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(K2639217_InventoryPanel.this,
                            "Failed to load movement history: " + e.getMessage(),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        worker.execute();
    }

    /** Show movement history dialog. */
    private void showMovementHistoryDialog(List<K2639217_StockMovement> movements) {
        JTextArea textArea = new JTextArea();
        textArea.setEditable(false);
        textArea.setFont(new Font("Monospaced", Font.PLAIN, 11));

        // Build text with headers
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%-10s %-15s %-15s %-10s %-10s %-10s %-15s %-15s %-20s%n",
                "Mov ID", "Product Code", "Product Name", "Type", "Prev Qty", "Chg Qty", "New Qty", "Reason", "Admin/Timestamp"));

        for (K2639217_StockMovement m : movements) {
            sb.append(String.format("%-10d %-15s %-15s %-10s %-10d %-10d %-15d %-15s %-20s%n",
                    m.getMovementId(),
                    m.getProductCode(),
                    m.getProductName(),
                    m.getMovementType(),
                    m.getPreviousQuantity(),
                    m.getQuantityChange(),
                    m.getNewQuantity(),
                    m.getReason(),
                    m.getAdministrator() + " " + m.getTimestamp()));
        }

        textArea.setText(sb.toString());

        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setPreferredSize(new Dimension(600, 400));

        JOptionPane.showMessageDialog(this, scrollPane, "Movement History", JOptionPane.PLAIN_MESSAGE);
    }

    /** Main method for standalone testing. */
    public static void main(String[] args) {
        System.out.println("InventoryPanel main - use within FreshMart application");
    }
}