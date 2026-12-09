package com.freshmart.gui;

import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_ProductService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * Product Management panel for the administrator interface.
 * Connects all search, filter, create, edit, soft-delete, and restore operations
 * to {@link K2639217_ProductService} via SwingWorker.
 */
public class K2639217_ProductPanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);

    private final K2639217_ProductService productService;
    private final K2639217_ProductRepository productRepository;
    private final K2639217_AuthService authService;

    private JTable productTable;
    private DefaultTableModel tableModel;
    private JTextField searchField;
    private JComboBox<String> categoryFilterCombo;
    private JComboBox<String> stockFilterCombo;
    private JCheckBox includeInactiveCheck;

    public K2639217_ProductPanel(
            K2639217_ProductRepository productRepository,
            K2639217_ProductService productService,
            K2639217_AuthService authService) {
        this.productRepository = productRepository;
        this.productService = productService;
        this.authService = authService;

        setLayout(new BorderLayout(0, 8));
        setBackground(Color.WHITE);
        initComponents();
        loadProducts();
    }

    private void initComponents() {
        JPanel toolbarPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        toolbarPanel.setBackground(new Color(0xF3F4F6));

        searchField = new JTextField(18);
        searchField.setFont(UI_FONT);
        searchField.addActionListener(e -> loadProducts());

        JButton searchBtn = new JButton("Search");
        searchBtn.setFont(UI_FONT);
        searchBtn.addActionListener(e -> loadProducts());

        categoryFilterCombo = new JComboBox<>(new String[]{"All", "VEG", "FRT", "DRY", "HHE"});
        categoryFilterCombo.addActionListener(e -> loadProducts());

        stockFilterCombo = new JComboBox<>(new String[]{"All", "In Stock", "Low Stock", "Out of Stock"});
        stockFilterCombo.addActionListener(e -> loadProducts());

        includeInactiveCheck = new JCheckBox("Include Inactive");
        includeInactiveCheck.setBackground(new Color(0xF3F4F6));
        includeInactiveCheck.addActionListener(e -> loadProducts());

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.setFont(UI_FONT);
        refreshBtn.setBackground(DARK_GREEN);
        refreshBtn.setForeground(Color.WHITE);
        refreshBtn.setFocusPainted(false);
        refreshBtn.addActionListener(e -> loadProducts());

        toolbarPanel.add(new JLabel("Search (Name / Code):"));
        toolbarPanel.add(searchField);
        toolbarPanel.add(searchBtn);
        toolbarPanel.add(new JLabel("Category:"));
        toolbarPanel.add(categoryFilterCombo);
        toolbarPanel.add(new JLabel("Stock Status:"));
        toolbarPanel.add(stockFilterCombo);
        toolbarPanel.add(includeInactiveCheck);
        toolbarPanel.add(refreshBtn);

        tableModel = new DefaultTableModel(
                new String[]{"Product Code", "Product Name", "Category", "Unit Price (LKR)",
                        "Stock Qty", "Stock Status", "Active"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        productTable = new JTable(tableModel);
        productTable.setFont(UI_FONT);
        productTable.setRowHeight(25);
        productTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        productTable.setRowSorter(new TableRowSorter<>(tableModel));
        productTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel tableWrapper = new JPanel(new BorderLayout());
        tableWrapper.setBackground(Color.WHITE);
        tableWrapper.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        tableWrapper.add(new JScrollPane(productTable), BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttonPanel.setBackground(Color.WHITE);

        JButton addBtn = styledActionButton("Add Product", PRIMARY_GREEN);
        addBtn.addActionListener(e -> showAddProductForm());

        JButton editBtn = styledActionButton("Edit Product", DARK_GREEN);
        editBtn.addActionListener(e -> showEditProductForm());

        JButton removeBtn = styledActionButton("Remove Product", new Color(0xDC2626));
        removeBtn.addActionListener(e -> softDeleteSelectedProduct());

        JButton restoreBtn = styledActionButton("Restore Product", new Color(0x2563EB));
        restoreBtn.addActionListener(e -> restoreSelectedProduct());

        buttonPanel.add(addBtn);
        buttonPanel.add(editBtn);
        buttonPanel.add(removeBtn);
        buttonPanel.add(restoreBtn);

        add(toolbarPanel, BorderLayout.NORTH);
        add(tableWrapper, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
    }

    public void loadProducts() {
        String cat = (String) categoryFilterCombo.getSelectedItem();
        String categoryFilter = (cat == null || "All".equals(cat)) ? null : cat;
        String stock = (String) stockFilterCombo.getSelectedItem();
        String stockFilter = (stock == null || "All".equals(stock)) ? null : stock;
        String search = searchField.getText().trim();
        boolean activeOnly = !includeInactiveCheck.isSelected();

        new SwingWorker<List<K2639217_Product>, Void>() {
            @Override
            protected List<K2639217_Product> doInBackground() throws Exception {
                return productService.listProducts(categoryFilter, stockFilter,
                        search.isEmpty() ? null : search, activeOnly);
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
                                p.getCategory() != null ? p.getCategory().getCategoryName() : "N/A",
                                p.getUnitPrice(),
                                p.getStockQuantity(),
                                p.computeEffectiveStockStatus(),
                                p.isActive() ? "Yes" : "No"
                        });
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_ProductPanel.this,
                            "Failed to load products: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void showAddProductForm() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Add New Product", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(480, 460);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout());

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField codeField = new JTextField(20);
        JTextField nameField = new JTextField(20);
        JComboBox<String> catCombo = new JComboBox<>(new String[]{"VEG", "FRT", "DRY", "HHE"});
        JTextField priceField = new JTextField(20);
        JTextField stockField = new JTextField("0", 20);
        JTextField thresholdField = new JTextField("10", 20);
        JComboBox<String> unitCombo = new JComboBox<>(
                new String[]{"KG", "PIECE", "LITRE", "PACKET", "BOTTLE", "BOX", "GRAM"});
        JTextField descField = new JTextField(20);

        addRow(form, gbc, 0, "Product Code (blank = auto):", codeField);
        addRow(form, gbc, 1, "Product Name:", nameField);
        addRow(form, gbc, 2, "Category:", catCombo);
        addRow(form, gbc, 3, "Unit Price (LKR):", priceField);
        addRow(form, gbc, 4, "Initial Stock Qty:", stockField);
        addRow(form, gbc, 5, "Low-Stock Threshold:", thresholdField);
        addRow(form, gbc, 6, "Unit of Measurement:", unitCombo);
        addRow(form, gbc, 7, "Description (optional):", descField);

        JButton saveBtn = styledActionButton("Create Product", PRIMARY_GREEN);
        saveBtn.addActionListener(e -> {
            BigDecimal price;
            int qty;
            int threshold;
            try {
                price = new BigDecimal(priceField.getText().trim());
                qty = Integer.parseInt(stockField.getText().trim());
                threshold = Integer.parseInt(thresholdField.getText().trim());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dialog, "Enter valid numeric values for price, stock, and threshold.",
                        "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            K2639217_Product product = new K2639217_Product();
            String code = codeField.getText().trim();
            if (!code.isEmpty()) {
                product.setProductCode(code.toUpperCase());
            }
            product.setProductName(nameField.getText().trim());
            product.setCategory(K2639217_Category.fromCodePrefix((String) catCombo.getSelectedItem()));
            product.setUnitPrice(price);
            product.setStockQuantity(qty);
            product.setLowStockThreshold(threshold);
            product.setUnitOfMeasure((String) unitCombo.getSelectedItem());
            product.setDescription(descField.getText().trim());

            saveBtn.setEnabled(false);
            new SwingWorker<K2639217_Product, Void>() {
                @Override
                protected K2639217_Product doInBackground() throws Exception {
                    return productService.addProduct(product);
                }

                @Override
                protected void done() {
                    saveBtn.setEnabled(true);
                    try {
                        K2639217_Product created = get();
                        JOptionPane.showMessageDialog(dialog,
                                "Product created: " + created.getProductCode(),
                                "Success", JOptionPane.INFORMATION_MESSAGE);
                        dialog.dispose();
                        loadProducts();
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(dialog,
                                "Failed to create product: " + unwrapMessage(ex),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });

        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> dialog.dispose());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.setBackground(Color.WHITE);
        btns.add(saveBtn);
        btns.add(cancelBtn);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(btns, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void showEditProductForm() {
        String code = getSelectedProductCode();
        if (code == null) {
            return;
        }
        new SwingWorker<K2639217_Product, Void>() {
            @Override
            protected K2639217_Product doInBackground() throws Exception {
                return productService.findByCode(code);
            }

            @Override
            protected void done() {
                try {
                    K2639217_Product existing = get();
                    if (existing == null) {
                        JOptionPane.showMessageDialog(K2639217_ProductPanel.this,
                                "Product not found: " + code, "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    openEditDialog(existing);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_ProductPanel.this,
                            "Error loading product: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void openEditDialog(K2639217_Product existing) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Edit Product - " + existing.getProductCode(),
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(480, 440);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout());

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Color.WHITE);
        form.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField codeField = new JTextField(existing.getProductCode(), 20);
        codeField.setEditable(false);
        JTextField nameField = new JTextField(existing.getProductName(), 20);
        JComboBox<String> catCombo = new JComboBox<>(new String[]{"VEG", "FRT", "DRY", "HHE"});
        if (existing.getCategory() != null) {
            catCombo.setSelectedItem(existing.getCategory().getCodePrefix());
        }
        JTextField priceField = new JTextField(existing.getUnitPrice().toString(), 20);
        JTextField stockReadOnly = new JTextField(
                existing.getStockQuantity() + " (Use Inventory Management)", 20);
        stockReadOnly.setEditable(false);
        JTextField thresholdField = new JTextField(String.valueOf(existing.getLowStockThreshold()), 20);
        JComboBox<String> unitCombo = new JComboBox<>(
                new String[]{"KG", "PIECE", "LITRE", "PACKET", "BOTTLE", "BOX", "GRAM"});
        if (existing.getUnitOfMeasure() != null) {
            unitCombo.setSelectedItem(existing.getUnitOfMeasure().toUpperCase());
        }
        JTextField descField = new JTextField(
                existing.getDescription() != null ? existing.getDescription() : "", 20);

        addRow(form, gbc, 0, "Product Code (Immutable):", codeField);
        addRow(form, gbc, 1, "Product Name:", nameField);
        addRow(form, gbc, 2, "Category:", catCombo);
        addRow(form, gbc, 3, "Unit Price (LKR):", priceField);
        addRow(form, gbc, 4, "Stock Qty (Read-Only):", stockReadOnly);
        addRow(form, gbc, 5, "Low-Stock Threshold:", thresholdField);
        addRow(form, gbc, 6, "Unit of Measurement:", unitCombo);
        addRow(form, gbc, 7, "Description:", descField);

        JButton saveBtn = styledActionButton("Save Changes", PRIMARY_GREEN);
        saveBtn.addActionListener(e -> {
            BigDecimal price;
            int threshold;
            try {
                price = new BigDecimal(priceField.getText().trim());
                threshold = Integer.parseInt(thresholdField.getText().trim());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dialog, "Enter valid numeric values for price and threshold.",
                        "Validation Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            existing.setProductName(nameField.getText().trim());
            existing.setCategory(K2639217_Category.fromCodePrefix((String) catCombo.getSelectedItem()));
            existing.setUnitPrice(price);
            existing.setLowStockThreshold(threshold);
            existing.setUnitOfMeasure((String) unitCombo.getSelectedItem());
            existing.setDescription(descField.getText().trim());

            saveBtn.setEnabled(false);
            new SwingWorker<K2639217_Product, Void>() {
                @Override
                protected K2639217_Product doInBackground() throws Exception {
                    return productService.editProduct(existing);
                }

                @Override
                protected void done() {
                    saveBtn.setEnabled(true);
                    try {
                        get();
                        JOptionPane.showMessageDialog(dialog, "Product updated successfully.",
                                "Success", JOptionPane.INFORMATION_MESSAGE);
                        dialog.dispose();
                        loadProducts();
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(dialog,
                                "Failed to update product: " + unwrapMessage(ex),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });

        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> dialog.dispose());
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btns.setBackground(Color.WHITE);
        btns.add(saveBtn);
        btns.add(cancelBtn);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(btns, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void softDeleteSelectedProduct() {
        String code = getSelectedProductCode();
        if (code == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Remove product '" + code + "'? It will be soft-deleted and hidden from customers.",
                "Confirm Remove", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return productService.softDeleteProduct(code);
            }

            @Override
            protected void done() {
                try {
                    if (Boolean.TRUE.equals(get())) {
                        JOptionPane.showMessageDialog(K2639217_ProductPanel.this,
                                "Product removed (soft-deleted).", "Success", JOptionPane.INFORMATION_MESSAGE);
                        loadProducts();
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_ProductPanel.this,
                            "Failed to remove product: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void restoreSelectedProduct() {
        String code = getSelectedProductCode();
        if (code == null) {
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Restore soft-deleted product '" + code + "'?",
                "Confirm Restore", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }
        new SwingWorker<Boolean, Void>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                return productService.restoreProduct(code);
            }

            @Override
            protected void done() {
                try {
                    if (Boolean.TRUE.equals(get())) {
                        JOptionPane.showMessageDialog(K2639217_ProductPanel.this,
                                "Product restored.", "Success", JOptionPane.INFORMATION_MESSAGE);
                        loadProducts();
                    } else {
                        JOptionPane.showMessageDialog(K2639217_ProductPanel.this,
                                "Product is already active or not found.", "Info", JOptionPane.INFORMATION_MESSAGE);
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_ProductPanel.this,
                            "Failed to restore product: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private String getSelectedProductCode() {
        int viewRow = productTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a product.",
                    "Selection Required", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        int modelRow = productTable.convertRowIndexToModel(viewRow);
        return (String) tableModel.getValueAt(modelRow, 0);
    }

    private static JButton styledActionButton(String text, Color bg) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 12));
        btn.setBackground(bg);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        return btn;
    }

    private static void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        panel.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        panel.add(field, gbc);
    }

    private static String unwrapMessage(Exception ex) {
        Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
        return cause.getMessage() != null ? cause.getMessage() : cause.getClass().getSimpleName();
    }
}
