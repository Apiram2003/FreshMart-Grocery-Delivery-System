package com.freshmart.gui;

import com.freshmart.model.K2639217_Category;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_CategoryService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * Category Management panel for the administrator interface.
 * Displays the four fixed categories and allows atomic rule editing via {@link K2639217_CategoryService}.
 */
public class K2639217_CategoryPanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);

    private final K2639217_CategoryRepository categoryRepository;
    private final K2639217_CategoryService categoryService;
    private final K2639217_AuthService authService;

    private JTable categoryTable;
    private DefaultTableModel tableModel;

    public K2639217_CategoryPanel(
            K2639217_CategoryRepository categoryRepository,
            K2639217_CategoryService categoryService,
            K2639217_AuthService authService) {
        this.categoryRepository = categoryRepository;
        this.categoryService = categoryService;
        this.authService = authService;

        setLayout(new BorderLayout(0, 8));
        setBackground(Color.WHITE);
        initializeUI();
        loadCategories();
    }

    private void initializeUI() {
        JPanel headerPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 10));
        headerPanel.setBackground(new Color(0xF3F4F6));

        JLabel title = new JLabel("Category Business Rules Management");
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));
        title.setForeground(PRIMARY_GREEN);
        headerPanel.add(title);

        String[] columnNames = {
                "Prefix", "Category Name", "Description",
                "Min Order (LKR)", "Delivery Fee (LKR)", "Discount %", "Tax %"
        };
        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        categoryTable = new JTable(tableModel);
        categoryTable.setFont(UI_FONT);
        categoryTable.setRowHeight(26);
        categoryTable.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        categoryTable.setRowSorter(new TableRowSorter<>(tableModel));
        categoryTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JPanel tableWrapper = new JPanel(new BorderLayout());
        tableWrapper.setBackground(Color.WHITE);
        tableWrapper.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        tableWrapper.add(new JScrollPane(categoryTable), BorderLayout.CENTER);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
        buttonPanel.setBackground(Color.WHITE);

        JButton editRulesBtn = new JButton("Edit Category Rules");
        editRulesBtn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        editRulesBtn.setBackground(PRIMARY_GREEN);
        editRulesBtn.setForeground(Color.WHITE);
        editRulesBtn.setFocusPainted(false);
        editRulesBtn.addActionListener(e -> showEditCategoryRulesForm());

        JButton refreshBtn = new JButton("Refresh");
        refreshBtn.setFont(UI_FONT);
        refreshBtn.setBackground(DARK_GREEN);
        refreshBtn.setForeground(Color.WHITE);
        refreshBtn.setFocusPainted(false);
        refreshBtn.addActionListener(e -> loadCategories());

        buttonPanel.add(editRulesBtn);
        buttonPanel.add(refreshBtn);

        add(headerPanel, BorderLayout.NORTH);
        add(tableWrapper, BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.SOUTH);
    }

    private void loadCategories() {
        new SwingWorker<List<K2639217_Category>, Void>() {
            @Override
            protected List<K2639217_Category> doInBackground() throws Exception {
                return categoryService.listCategories();
            }

            @Override
            protected void done() {
                try {
                    List<K2639217_Category> categories = get();
                    tableModel.setRowCount(0);
                    for (K2639217_Category cat : categories) {
                        tableModel.addRow(new Object[]{
                                cat.getCodePrefix(),
                                cat.getCategoryName(),
                                cat.getDescription(),
                                cat.getMinimumOrderValue(),
                                cat.getDeliveryFee(),
                                cat.getDiscountPercentage(),
                                cat.getTaxPercentage()
                        });
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_CategoryPanel.this,
                            "Failed to load categories: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void showEditCategoryRulesForm() {
        int viewRow = categoryTable.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Please select a category to edit.",
                    "Selection Required", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int modelRow = categoryTable.convertRowIndexToModel(viewRow);
        String codePrefix = (String) tableModel.getValueAt(modelRow, 0);

        new SwingWorker<K2639217_Category, Void>() {
            @Override
            protected K2639217_Category doInBackground() throws Exception {
                return categoryService.getCategoryByPrefix(codePrefix);
            }

            @Override
            protected void done() {
                try {
                    K2639217_Category cat = get();
                    if (cat == null) {
                        JOptionPane.showMessageDialog(K2639217_CategoryPanel.this,
                                "Category not found: " + codePrefix, "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    openEditDialog(cat);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(K2639217_CategoryPanel.this,
                            "Error loading category: " + unwrapMessage(ex),
                            "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private void openEditDialog(K2639217_Category cat) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dialog = new JDialog(owner, "Edit Category Rules - " + cat.getCategoryName(),
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setLayout(new BorderLayout());
        dialog.setSize(480, 420);
        dialog.setLocationRelativeTo(this);

        JPanel formPanel = new JPanel(new GridBagLayout());
        formPanel.setBackground(Color.WHITE);
        formPanel.setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField prefixField = new JTextField(cat.getCodePrefix(), 20);
        prefixField.setEditable(false);
        JTextField nameField = new JTextField(cat.getCategoryName(), 20);
        nameField.setEditable(false);
        JTextField descriptionField = new JTextField(cat.getDescription() != null ? cat.getDescription() : "", 20);
        JTextField minimumOrderField = new JTextField(cat.getMinimumOrderValue().toString(), 20);
        JTextField deliveryFeeField = new JTextField(cat.getDeliveryFee().toString(), 20);
        JTextField discountField = new JTextField(cat.getDiscountPercentage().toString(), 20);
        JTextField taxField = new JTextField(cat.getTaxPercentage().toString(), 20);

        addRow(formPanel, gbc, 0, "Prefix (Protected):", prefixField);
        addRow(formPanel, gbc, 1, "Name (Protected):", nameField);
        addRow(formPanel, gbc, 2, "Description:", descriptionField);
        addRow(formPanel, gbc, 3, "Minimum Order (LKR):", minimumOrderField);
        addRow(formPanel, gbc, 4, "Delivery Fee (LKR):", deliveryFeeField);
        addRow(formPanel, gbc, 5, "Discount %:", discountField);
        addRow(formPanel, gbc, 6, "Tax %:", taxField);

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnPanel.setBackground(Color.WHITE);

        JButton updateBtn = new JButton("Save Rules");
        updateBtn.setBackground(PRIMARY_GREEN);
        updateBtn.setForeground(Color.WHITE);
        updateBtn.addActionListener(e -> {
            BigDecimal minOrder;
            BigDecimal deliveryFee;
            BigDecimal discount;
            BigDecimal tax;
            try {
                minOrder = new BigDecimal(minimumOrderField.getText().trim());
                deliveryFee = new BigDecimal(deliveryFeeField.getText().trim());
                discount = new BigDecimal(discountField.getText().trim());
                tax = new BigDecimal(taxField.getText().trim());
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(dialog, "Please enter valid numeric values.",
                        "Input Error", JOptionPane.ERROR_MESSAGE);
                return;
            }

            int confirm = JOptionPane.showConfirmDialog(dialog,
                    "Save updated business rules for " + cat.getCategoryName() + "?",
                    "Confirm Category Update", JOptionPane.YES_NO_OPTION);
            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }

            updateBtn.setEnabled(false);
            String desc = descriptionField.getText().trim();

            new SwingWorker<Boolean, Void>() {
                @Override
                protected Boolean doInBackground() throws Exception {
                    return categoryService.updateCategoryRules(
                            cat.getCodePrefix(), desc, minOrder, deliveryFee, discount, tax);
                }

                @Override
                protected void done() {
                    updateBtn.setEnabled(true);
                    try {
                        if (Boolean.TRUE.equals(get())) {
                            JOptionPane.showMessageDialog(dialog, "Category rules updated successfully.",
                                    "Success", JOptionPane.INFORMATION_MESSAGE);
                            dialog.dispose();
                            loadCategories();
                        }
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(dialog,
                                "Failed to update category rules: " + unwrapMessage(ex),
                                "Error", JOptionPane.ERROR_MESSAGE);
                    }
                }
            }.execute();
        });

        JButton cancelBtn = new JButton("Cancel");
        cancelBtn.addActionListener(e -> dialog.dispose());
        btnPanel.add(updateBtn);
        btnPanel.add(cancelBtn);

        dialog.add(formPanel, BorderLayout.CENTER);
        dialog.add(btnPanel, BorderLayout.SOUTH);
        dialog.setVisible(true);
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
