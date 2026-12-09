package com.freshmart.gui;

import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.service.K2639217_ProductService;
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
import java.util.List;
import java.util.Optional;

/**
 * Product Management panel for the administrator interface.
 * Provides product table display, search/filter, and CRUD operations.
 * 
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_ProductPanel extends JPanel {

    // UI Components
    private JTable productTable;
    private DefaultTableModel tableModel;
    private TableRowSorter<DefaultTableModel> sorter;

    // Service components
    private final K2639217_ProductService productService;
    private final K2639217_ProductRepository productRepository;
    private final K2639217_AuthService authService;

    // Product form components (reusable)
    private JTextField productCodeField;
    private JTextField productNameField;
    private JComboBox<String> categoryCombo;
    private JTextField unitPriceField;
    private JTextField stockQuantityField;
    private JTextField lowStockThresholdField;
    private JTextField descriptionField;
    private JTextField unitOfMeasureField;
    private JButton addProductBtn;
    private JButton editProductBtn;
    private JButton removeProductBtn;
    private JButton restoreProductBtn;
    private JButton refreshBtn;
    private JTextField searchField;
    private JComboBox<String> categoryFilterCombo;
    private JComboBox<String> stockFilterCombo;

    public K2639217_ProductPanel(
            K2639217_ProductRepository productRepository,
            K2639217_ProductService productService,
            K2639217_AuthService authService) {
        this.productRepository = productRepository;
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
        stockFilterCombo = new JComboBox<>();
        stockFilterCombo.addItem(null);
        stockFilterCombo.addItem("In Stock");
        stockFilterCombo.addItem("Low Stock");
        stockFilterCombo.addItem("Out of Stock");
        stockFilterCombo.addActionListener(e -> performFilter());

        // Refresh button
        refreshBtn = new JButton("Refresh");
        refreshBtn.addActionListener(e -> loadProducts());

        toolbarPanel.add(new JLabel("Search:"));
        toolbarPanel.add(searchField);
        toolbarPanel.add(new JLabel("Category:"));
        toolbarPanel.add(categoryFilterCombo);
        toolbarPanel.add(new JLabel("Stock:"));
        toolbarPanel.add(stockFilterCombo);
        toolbarPanel.add(refreshBtn);

        // Table panel
        tableModel = new DefaultTableModel(
                new Object[][] {},
                new String[] {
                    "Product Code", "Product Name", "Category", "Unit Price",
                    "Stock Qty", "Stock Status", "Active"
                }
        ) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        productTable = new JTable(tableModel);
        sorter = new TableRowSorter<>(tableModel);
        productTable.setRowSorter(sorter);

        JScrollPane tableScroll = new JScrollPane(productTable);

        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.setBackground(new java.awt.Color(240, 240, 240));

        addProductBtn = new JButton("Add Product");
        addProductBtn.addActionListener(e -> showAddProductForm());

        editProductBtn = new JButton("Edit Product");
        editProductBtn.addActionListener(e -> showEditProductForm());

        removeProductBtn = new JButton("Remove Product");
        removeProductBtn.addActionListener(e -> softDeleteProduct());

        restoreProductBtn = new JButton("Restore Product");
        restoreProductBtn.addActionListener(e -> restoreProduct());

        buttonPanel.add(addProductBtn);
        buttonPanel.add(editProductBtn);
        buttonPanel.add(removeProductBtn);
        buttonPanel.add(restoreProductBtn);

        // Add all panels
        add(toolbarPanel, BorderLayout.NORTH);
        add(tableScroll, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);

        // Load initial products
        loadProducts();
    }

    /**
     * Load all products from the database and refresh the table.
     */
    private void loadProducts() {
        try {
            java.util.List<K2639217_Product> products = productService.listProducts(null, null, null, true); // All active products
            tableModel.setRowCount(0);
            for (K2639217_Product product : products) {
                Object[] row = {
                    product.getProductCode(),
                    product.getProductName(),
                    product.getCategory() != null ? product.getCategory().getCategoryName() : "N/A",
                    product.getUnitPrice(),
                    product.getStockQuantity(),
                    product.getStockStatus(),
                    product.isActive() ? "Yes" : "No"
                };
                tableModel.addRow(row);
            }
            // Update column widths after data is loaded
            productTable.revalidate();
            productTable.repaint();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to load products: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Perform search based on search field text.
     * Supports case-insensitive partial product name search,
     * exact product code search, and combined filters.
     */
    private void performSearch() {
        String searchTerm = searchField.getText().trim();
        if (searchTerm.isEmpty()) {
            // Empty search - apply filters only
            performFilter();
            return;
        }

        try {
            // Try exact product code match first (case-insensitive)
            java.util.List<K2639217_Product> products = productService.searchByCode(null, searchTerm);

            // If no exact code match, do case-insensitive name search
            if (products.isEmpty()) {
                products = productService.searchByName(null, searchTerm);
            }

            tableModel.setRowCount(0);
            for (K2639217_Product product : products) {
                Object[] row = {
                    product.getProductCode(),
                    product.getProductName(),
                    product.getCategory() != null ? product.getCategory().getCategoryName() : "N/A",
                    product.getUnitPrice(),
                    product.getStockQuantity(),
                    product.getStockStatus(),
                    product.isActive() ? "Yes" : "No"
                };
                tableModel.addRow(row);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to search products: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Perform filtering based on category and stock filters.
     * Also applies search term if present.
     */
    private void performFilter() {
        String searchTerm = searchField.getText().trim();
        String categoryCode = (String) categoryFilterCombo.getSelectedItem();
        String stockStatus = (String) stockFilterCombo.getSelectedItem();

        try {
            java.util.List<K2639217_Product> products;

            if (!searchTerm.isEmpty()) {
                // Search within filtered results
                products = productService.listProducts(categoryCode, stockStatus, searchTerm, true);
            } else {
                products = productService.listProducts(categoryCode, stockStatus, null, true);
            }

            tableModel.setRowCount(0);
            for (K2639217_Product product : products) {
                Object[] row = {
                    product.getProductCode(),
                    product.getProductName(),
                    product.getCategory() != null ? product.getCategory().getCategoryName() : "N/A",
                    product.getUnitPrice(),
                    product.getStockQuantity(),
                    product.getStockStatus(),
                    product.isActive() ? "Yes" : "No"
                };
                tableModel.addRow(row);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to filter products: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Show add product form dialog.
     */
    private void showAddProductForm() {
        JDialog formDialog = new JDialog((JFrame) getTopLevelAncestor(), "Add Product", true);
        formDialog.setLayout(new BorderLayout());
        formDialog.setSize(500, 600);
        formDialog.setLocationRelativeTo(this);
        formDialog.setResizable(false);

        // Product form panel
        JPanel formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Product code (auto-generated, read-only)
        productCodeField = new JTextField(20);
        productCodeField.setEditable(false);
        productCodeField.setText("AUTO-GEN");

        // Product name
        productNameField = new JTextField(20);

        // Category
        categoryCombo = new JComboBox<>();
        categoryCombo.addItem("VEG - Vegetables");
        categoryCombo.addItem("FRT - Fruits");
        categoryCombo.addItem("DRY - Dairy");
        categoryCombo.addItem("HHE - Household Essentials");

        // Unit price
        unitPriceField = new JTextField(20);

        // Stock quantity
        stockQuantityField = new JTextField(20);

        // Low-stock threshold
        lowStockThresholdField = new JTextField("10"); // default

        // Description
        descriptionField = new JTextField(20);

        // Unit of measure
        unitOfMeasureField = new JTextField(20);
        unitOfMeasureField.setText("PIECE");

        // Form layout
        gbc.gridx = 0;
        gbc.gridy = 0;
        formPanel.add(new JLabel("Product Code:"), gbc);
        gbc.gridx = 1;
        formPanel.add(productCodeField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("Product Name:"), gbc);
        gbc.gridx = 1;
        formPanel.add(productNameField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        formPanel.add(new JLabel("Category:"), gbc);
        gbc.gridx = 1;
        formPanel.add(categoryCombo, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        formPanel.add(new JLabel("Unit Price (LKR):"), gbc);
        gbc.gridx = 1;
        formPanel.add(unitPriceField, gbc);

        gbc.gridx = 0; gbc.gridy = 4;
        formPanel.add(new JLabel("Stock Qty:"), gbc);
        gbc.gridx = 1;
        formPanel.add(stockQuantityField, gbc);

        gbc.gridx = 0; gbc.gridy = 5;
        formPanel.add(new JLabel("Low-stock Threshold:"), gbc);
        gbc.gridx = 1;
        formPanel.add(lowStockThresholdField, gbc);

        gbc.gridx = 0; gbc.gridy = 6;
        formPanel.add(new JLabel("Description:"), gbc);
        gbc.gridx = 1;
        formPanel.add(descriptionField, gbc);

        gbc.gridx = 0; gbc.gridy = 7;
        formPanel.add(new JLabel("Unit of Measure:"), gbc);
        gbc.gridx = 1;
        formPanel.add(unitOfMeasureField, gbc);

        // Buttons
        JPanel buttonPane = new JPanel();
        JButton saveBtn = new JButton("Save Product");
        saveBtn.addActionListener(e -> saveProduct(formDialog));
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> formDialog.dispose());

        buttonPane.add(saveBtn);
        buttonPane.add(cancelBtn);

        gbc.gridx = 0; gbc.gridy = 8; gbc.gridwidth = 2;
        formPanel.add(buttonPane, gbc);

        formDialog.add(formPanel, BorderLayout.CENTER);
        formDialog.setVisible(true);
    }

    /**
     * Save the product form data.
     */
    private void saveProduct(JDialog formDialog) {
        try {
            // Create product object
            K2639217_Product product = new K2639217_Product();

            // Set product code (auto-generated)
            product.setProductCode(productCodeField.getText().trim());

            // Set product name
            product.setProductName(productNameField.getText().trim());

            // Set category based on selection
            String selectedCategory = (String) categoryCombo.getSelectedItem();
            if (selectedCategory != null) {
                String codePrefix = selectedCategory.split(" - ")[0];
                K2639217_Category cat = K2639217_Category.fromCodePrefix(codePrefix);
                if (cat != null) {
                    product.setCategory(cat);
                }
            }

            // Set unit price
            String priceText = unitPriceField.getText().trim();
            if (priceText.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Unit price is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            product.setUnitPrice(new BigDecimal(priceText));

            // Set stock quantity
            String stockText = stockQuantityField.getText().trim();
            if (stockText.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Stock quantity is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            product.setStockQuantity(Integer.parseInt(stockText));

            // Set low-stock threshold
            String thresholdText = lowStockThresholdField.getText().trim();
            if (thresholdText.isEmpty()) {
                product.setLowStockThreshold(10); // default
            } else {
                product.setLowStockThreshold(Integer.parseInt(thresholdText));
            }

            // Set description
            product.setDescription(descriptionField.getText().trim());

            // Set unit of measure
            String unit = unitOfMeasureField.getText().trim().toUpperCase();
            if (unit.isEmpty()) {
                unit = "PIECE";
            }
            product.setUnitOfMeasure(unit);

            // Validate and add product
            K2639217_Product addedProduct = productService.addProduct(null, product);
            if (addedProduct != null) {
                JOptionPane.showMessageDialog(this,
                        "Product added successfully: " + addedProduct.getProductCode(),
                        "Success", JOptionPane.INFORMATION_MESSAGE);
                loadProducts();
                formDialog.dispose();
            } else {
                JOptionPane.showMessageDialog(this,
                        "Failed to add product. Please check the validation errors.",
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Error saving product: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Show edit product form dialog.
     */
    private void showEditProductForm() {
        int selectedRow = productTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product to edit.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Get product code from selected row
        String productCode = (String) tableModel.getValueAt(selectedRow, 0);

        // Find the product in the database
        K2639217_Product product;
        try {
            product = productRepository.findByCode(null, productCode);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to find product: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (product == null) {
            JOptionPane.showMessageDialog(this,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }

        JDialog formDialog = new JDialog((JFrame) getTopLevelAncestor(), "Edit Product", true);
        formDialog.setLayout(new BorderLayout());
        formDialog.setSize(500, 600);
        formDialog.setLocationRelativeTo(this);
        formDialog.setResizable(false);

        // Product form panel
        JPanel formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Product code (read-only, immutable)
        productCodeField = new JTextField(product.getProductCode());
        productCodeField.setEditable(false);

        // Product name
        productNameField = new JTextField(product.getProductName());

        // Category
        categoryCombo = new JComboBox<>();
        categoryCombo.addItem(product.getCategory().getCodePrefix() + " - " + product.getCategory().getCategoryName());
        categoryCombo.addItem("VEG - Vegetables");
        categoryCombo.addItem("FRT - Fruits");
        categoryCombo.addItem("DRY - Dairy");
        categoryCombo.addItem("HHE - Household Essentials");

        // Unit price
        unitPriceField = new JTextField(String.valueOf(product.getUnitPrice()));

        // Stock quantity
        stockQuantityField = new JTextField(String.valueOf(product.getStockQuantity()));

        // Low-stock threshold
        lowStockThresholdField = new JTextField(String.valueOf(product.getLowStockThreshold()));

        // Description
        descriptionField = new JTextField(product.getDescription());

        // Unit of measure
        unitOfMeasureField = new JTextField(product.getUnitOfMeasure());

        // Form layout
        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("Product Code:"), gbc);
        gbc.gridx = 1;
        formPanel.add(productCodeField, gbc);

        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("Product Name:"), gbc);
        gbc.gridx = 1;
        formPanel.add(productNameField, gbc);

        gbc.gridx = 0; gbc.gridy = 2;
        formPanel.add(new JLabel("Category:"), gbc);
        gbc.gridx = 1;
        formPanel.add(categoryCombo, gbc);

        gbc.gridx = 0; gbc.gridy = 3;
        formPanel.add(new JLabel("Unit Price (LKR):"), gbc);
        gbc.gridx = 1;
        formPanel.add(unitPriceField, gbc);

        gbc.gridx = 0; gbc.gridy = 4;
        formPanel.add(new JLabel("Stock Qty:"), gbc);
        gbc.gridx = 1;
        formPanel.add(stockQuantityField, gbc);

        gbc.gridx = 0; gbc.gridy = 5;
        formPanel.add(new JLabel("Low-stock Threshold:"), gbc);
        gbc.gridx = 1;
        formPanel.add(lowStockThresholdField, gbc);

        gbc.gridx = 0; gbc.gridy = 6;
        formPanel.add(new JLabel("Description:"), gbc);
        gbc.gridx = 1;
        formPanel.add(descriptionField, gbc);

        gbc.gridx = 0; gbc.gridy = 7;
        formPanel.add(new JLabel("Unit of Measure:"), gbc);
        gbc.gridx = 1;
        formPanel.add(unitOfMeasureField, gbc);

        // Buttons
        JPanel buttonPane = new JPanel();
        JButton saveBtn = new JButton("Update Product");
        saveBtn.addActionListener(e -> updateProduct(formDialog));
        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> formDialog.dispose());

        buttonPane.add(saveBtn);
        buttonPane.add(cancelBtn);

        gbc.gridx = 0; gbc.gridy = 8; gbc.gridwidth = 2;
        formPanel.add(buttonPane, gbc);

        formDialog.add(formPanel, BorderLayout.CENTER);
        formDialog.setVisible(true);
    }

    /**
     * Update the product with form data.
     */
    private void updateProduct(JDialog formDialog) {
        try {
            // Get product code from the selected row
            String productCode = (String) tableModel.getValueAt(productTable.getSelectedRow(), 0);

            // Create product object
            K2639217_Product product = new K2639217_Product();

            // Set product code (immutable - must match existing)
            product.setProductCode(productCode);

            // Set product name
            product.setProductName(productNameField.getText().trim());

            // Set category based on selection
            String selectedCategory = (String) categoryCombo.getSelectedItem();
            if (selectedCategory != null && selectedCategory.contains(" - ")) {
                String codePrefix = selectedCategory.split(" - ")[0];
                K2639217_Category cat = K2639217_Category.fromCodePrefix(codePrefix);
                if (cat != null) {
                    product.setCategory(cat);
                }
            }

            // Set unit price
            String priceText = unitPriceField.getText().trim();
            if (priceText.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Unit price is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            product.setUnitPrice(new BigDecimal(priceText));

            // Set stock quantity
            String stockText = stockQuantityField.getText().trim();
            if (stockText.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Stock quantity is required.", "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            product.setStockQuantity(Integer.parseInt(stockText));

            // Set low-stock threshold
            String thresholdText = lowStockThresholdField.getText().trim();
            if (thresholdText.isEmpty()) {
                product.setLowStockThreshold(10); // default
            } else {
                product.setLowStockThreshold(Integer.parseInt(thresholdText));
            }

            // Set description
            product.setDescription(descriptionField.getText().trim());

            // Set unit of measure
            String unit = unitOfMeasureField.getText().trim().toUpperCase();
            if (unit.isEmpty()) {
                unit = "PIECE";
            }
            product.setUnitOfMeasure(unit);

            // Validate and edit product
            K2639217_Product updatedProduct = productService.editProduct(null, product);
            if (updatedProduct != null) {
                JOptionPane.showMessageDialog(this,
                        "Product updated successfully: " + updatedProduct.getProductCode(),
                        "Success", JOptionPane.INFORMATION_MESSAGE);
                loadProducts();
                formDialog.dispose();
            } else {
                JOptionPane.showMessageDialog(this,
                        "Failed to update product. Code is immutable or name is a duplicate.",
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Error updating product: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Soft delete a product (mark as inactive).
     */
    private void softDeleteProduct() {
        int selectedRow = productTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product to remove.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Get product code from selected row
        String productCode = (String) tableModel.getValueAt(selectedRow, 0);

        // Confirm before removal
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to remove product '" + productCode + "'?\n"
                + "The product will be soft-deleted (inactive) and can be restored later.",
                "Confirm Product Removal", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            productService.softDeleteProduct(null, productCode);
            JOptionPane.showMessageDialog(this,
                    "Product '" + productCode + "' has been soft-deleted.",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            loadProducts();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to remove product: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Restore a soft-deleted product (set active = true).
     */
    private void restoreProduct() {
        int selectedRow = productTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product to restore.", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Get product code from selected row
        String productCode = (String) tableModel.getValueAt(selectedRow, 0);

        // Check product exists and is currently inactive
        K2639217_Product product;
        try {
            product = productRepository.findByCode(null, productCode);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to find product: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (product == null) {
            JOptionPane.showMessageDialog(this,
                    "Product not found with code: " + productCode,
                    "Product Not Found", JOptionPane.ERROR_MESSAGE);
            return;
        }

        if (product.isActive()) {
            JOptionPane.showMessageDialog(this,
                    "Product is not removed (already active).",
                    "Product Already Active", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // Confirm before restoration
        int confirm = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to restore product '" + productCode + "'?",
                "Confirm Product Restoration", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            productRepository.restoreProduct(null, productCode);
            JOptionPane.showMessageDialog(this,
                    "Product '" + productCode + "' has been restored.",
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            loadProducts();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to restore product: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Main method for standalone testing.
     */
    public static void main(String[] args) {
        // Just for testing - would normally be added to the application frame
        System.out.println("ProductPanel main - use within FreshMart application");
    }
}