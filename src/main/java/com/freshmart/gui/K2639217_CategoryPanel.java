package com.freshmart.gui;

import com.freshmart.model.K2639217_Category;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.service.K2639217_CategoryService;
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

/**
 * Category Management panel for the administrator interface.
 * Provides category table display and rule editing functionality.
 * 
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_CategoryPanel extends JPanel {

    private final K2639217_CategoryRepository categoryRepository;
    private final K2639217_CategoryService categoryService;
    private final K2639217_AuthService authService;

    // UI Components
    private JTable categoryTable;
    private DefaultTableModel tableModel;
    private TableRowSorter<DefaultTableModel> sorter;

    // Edit form components
    private JTextField descriptionField;
    private JTextField minimumOrderField;
    private JTextField deliveryFeeField;
    private JTextField discountField;
    private JTextField taxField;
    private JTextField tempCodeField;

    public K2639217_CategoryPanel(
            K2639217_CategoryRepository categoryRepository,
            K2639217_CategoryService categoryService,
            K2639217_AuthService authService) {
        this.categoryRepository = categoryRepository;
        this.categoryService = categoryService;
        this.authService = authService;

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);

        // Initialize UI
        initializeUI();
        loadCategories();
    }

    /**
     * Initialize the user interface components.
     */
    private void initializeUI() {
        // Toolbar panel
        JPanel toolbarPanel = new JPanel(new BorderLayout());
        toolbarPanel.setBackground(new Color(22, 128, 75)); // FreshMart green
        toolbarPanel.setPreferredSize(new Dimension(1366, 50));
        toolbarPanel.setMinimumSize(new Dimension(1366, 50));
        toolbarPanel.setMaximumSize(new Dimension(1366, 50));

        // North toolbar with refresh button
        JPanel northToolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        northToolbar.setBackground(new Color(22, 128, 75));

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        refreshBtn.setBackground(new Color(39, 174, 96));
        refreshBtn.setForeground(Color.WHITE);
        refreshBtn.setFocusPainted(false);
        refreshBtn.addActionListener(e -> loadCategories());
        northToolbar.add(refreshBtn);

        toolbarPanel.add(northToolbar, BorderLayout.NORTH);

        // Center table panel
        JPanel tablePanel = new JPanel(new BorderLayout());
        tablePanel.setBackground(Color.WHITE);
        tablePanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Table model columns
        String[] columnNames = {"Category Code", "Category Name", "Description", "Min Order", "Delivery Fee",
                "Discount %", "Tax %"};
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Table is read-only until edit action
            }
        };

        categoryTable = new JTable(tableModel);
        categoryTable.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        categoryTable.setRowHeight(25);
        categoryTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 12));

        // Row sorter
        sorter = new TableRowSorter<>(tableModel);
        categoryTable.setRowSorter(sorter);

        JScrollPane scrollPane = new JScrollPane(categoryTable);
        scrollPane.setPreferredSize(new Dimension(1366, 400));
        scrollPane.setMinimumSize(new Dimension(1366, 300));
        scrollPane.setMaximumSize(new Dimension(1366, 500));

        tablePanel.add(scrollPane, BorderLayout.CENTER);

        // South button panel
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 10));
        buttonPanel.setBackground(Color.WHITE);
        buttonPanel.setPreferredSize(new Dimension(1366, 60));
        buttonPanel.setMinimumSize(new Dimension(1366, 50));
        buttonPanel.setMaximumSize(new Dimension(1366, 80));

        JButton editRulesBtn = new JButton("Edit Category Rules");
        editRulesBtn.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        editRulesBtn.setBackground(new Color(39, 174, 96));
        editRulesBtn.setForeground(Color.WHITE);
        editRulesBtn.setFocusPainted(false);
        editRulesBtn.addActionListener(e -> showEditCategoryRulesForm());

        JButton refreshBtn2 = new JButton("Refresh");
        refreshBtn2.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        refreshBtn2.setBackground(new Color(149, 165, 166));
        refreshBtn2.setForeground(Color.WHITE);
        refreshBtn2.setFocusPainted(false);
        refreshBtn2.addActionListener(e -> loadCategories());

        buttonPanel.add(editRulesBtn);
        buttonPanel.add(refreshBtn2);

        // Add all panels
        add(toolbarPanel, BorderLayout.NORTH);
        add(tablePanel, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
    }

    /**
     * Load all categories from the database and refresh the table.
     */
    private void loadCategories() {
        try {
            java.util.List<K2639217_Category> categories = categoryRepository.findAll(null);
            tableModel.setRowCount(0);
            for (K2639217_Category cat : categories) {
                Object[] row = {
                    cat.getCodePrefix(),
                    cat.getCategoryName(),
                    cat.getDescription(),
                    cat.getMinimumOrderValue(),
                    cat.getDeliveryFee(),
                    cat.getDiscountPercentage(),
                    cat.getTaxPercentage()
                };
                tableModel.addRow(row);
            }
            // Update column widths after data is loaded
            categoryTable.revalidate();
            categoryTable.repaint();
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this,
                    "Failed to load categories: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            e.printStackTrace();
        }
    }

    /**
     * Show the Edit Category Rules form dialog.
     */
    private void showEditCategoryRulesForm() {
        int selectedRow = categoryTable.getSelectedRow();
        if (selectedRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a category to edit.", "Selection Required",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        // Get the code prefix from the selected row
        String codePrefix = (String) tableModel.getValueAt(selectedRow, 0);

        // Find the category in the database
        try {
            K2639217_Category cat = categoryRepository.findByPrefix(null, codePrefix);
            if (cat != null) {
                // Create form dialog
                JDialog formDialog = new JDialog((JFrame) getTopLevelAncestor(), "Edit Category Rules", true);
                formDialog.setLayout(new BorderLayout());
                formDialog.setSize(450, 400);
                formDialog.setLocationRelativeTo(this);
                formDialog.setResizable(false);

                // Form panel
                JPanel formPanel = new JPanel(new GridBagLayout());
                formPanel.setBackground(Color.WHITE);
                formPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
                GridBagConstraints gbc = new GridBagConstraints();
                gbc.insets = new Insets(8, 8, 8, 8);
                gbc.fill = GridBagConstraints.HORIZONTAL;

                // Description
                gbc.gridx = 0; gbc.gridy = 0;
                formPanel.add(new JLabel("Description:"), gbc);
                gbc.gridx = 1;
                descriptionField = new JTextField(cat.getDescription(), 20);
                formPanel.add(descriptionField, gbc);

                // Minimum order value
                gbc.gridx = 0; gbc.gridy = 1;
                formPanel.add(new JLabel("Minimum Order Value:"), gbc);
                gbc.gridx = 1;
                minimumOrderField = new JTextField(cat.getMinimumOrderValue().toString(), 20);
                formPanel.add(minimumOrderField, gbc);

                // Delivery fee
                gbc.gridx = 0; gbc.gridy = 2;
                formPanel.add(new JLabel("Delivery Fee (LKR):"), gbc);
                gbc.gridx = 1;
                deliveryFeeField = new JTextField(cat.getDeliveryFee().toString(), 20);
                formPanel.add(deliveryFeeField, gbc);

                // Discount percentage
                gbc.gridx = 0; gbc.gridy = 3;
                formPanel.add(new JLabel("Discount %:"), gbc);
                gbc.gridx = 1;
                discountField = new JTextField(cat.getDiscountPercentage().toString(), 20);
                formPanel.add(discountField, gbc);

                // Tax percentage
                gbc.gridx = 0; gbc.gridy = 4;
                formPanel.add(new JLabel("Tax %:"), gbc);
                gbc.gridx = 1;
                taxField = new JTextField(cat.getTaxPercentage().toString(), 20);
                formPanel.add(taxField, gbc);

                // Button panel
                JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
                buttonPanel.setBackground(Color.WHITE);
                JButton updateBtn = new JButton("Update Rules");
                updateBtn.setBackground(new Color(39, 174, 96));
                updateBtn.setForeground(Color.WHITE);
                updateBtn.addActionListener(e -> {
                    try {
                        String codePrefixVal = codePrefix;

                        // Update description
                        String newDesc = descriptionField.getText().trim();
                        if (newDesc.isEmpty()) {
                            JOptionPane.showMessageDialog(formDialog,
                                    "Description cannot be empty.",
                                    "Validation Error", JOptionPane.ERROR_MESSAGE);
                            return;
                        }
                        if (newDesc.length() > 200) {
                            JOptionPane.showMessageDialog(formDialog,
                                    "Description must not exceed 200 characters.",
                                    "Validation Error", JOptionPane.ERROR_MESSAGE);
                            return;
                        }
                        categoryService.updateCategoryDescription(null, codePrefixVal, newDesc);

                        // Update minimum order
                        BigDecimal minOrder = new BigDecimal(minimumOrderField.getText().trim());
                        categoryService.updateMinimumOrder(null, codePrefixVal, minOrder);

                        // Update delivery fee
                        BigDecimal deliveryFee = new BigDecimal(deliveryFeeField.getText().trim());
                        categoryService.updateDeliveryFee(null, codePrefixVal, deliveryFee);

                        // Update discount
                        BigDecimal discount = new BigDecimal(discountField.getText().trim());
                        categoryService.updateDiscount(null, codePrefixVal, discount);

                        // Update tax
                        BigDecimal tax = new BigDecimal(taxField.getText().trim());
                        categoryService.updateTax(null, codePrefixVal, tax);

                        JOptionPane.showMessageDialog(formDialog, "Category rules updated successfully.");
                        formDialog.dispose();
                        loadCategories();
                    } catch (NumberFormatException ex) {
                        JOptionPane.showMessageDialog(formDialog,
                                "Please enter valid numeric values.",
                                "Input Error", JOptionPane.ERROR_MESSAGE);
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(formDialog,
                                "Failed to update category rules: " + ex.getMessage(),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                });

                JButton cancelBtn = new JButton("Cancel");
                cancelBtn.setBackground(new Color(149, 165, 166));
                cancelBtn.setForeground(Color.WHITE);
                cancelBtn.addActionListener(e -> formDialog.dispose());

                buttonPanel.add(updateBtn);
                buttonPanel.add(cancelBtn);

                formPanel.add(buttonPanel, new GridBagConstraints());

                formDialog.add(formPanel, BorderLayout.CENTER);
                formDialog.setVisible(true);
            } else {
                JOptionPane.showMessageDialog(this, "Category not found: " + codePrefix, "Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Error loading category: " + e.getMessage(), "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}