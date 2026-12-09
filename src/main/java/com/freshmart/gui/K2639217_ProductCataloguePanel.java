package com.freshmart.gui;

import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_ProductService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Reusable Product Catalogue panel for Customer and Guest browsing (M06).
 * Supports partial name search, exact code lookup, category/stock/price filters,
 * Comparator sorting, 20-item pagination, and adding In Stock items to the cart.
 */
public class K2639217_ProductCataloguePanel extends JPanel {

    private static final Color PRIMARY_GREEN = new Color(0x16804B);
    private static final Color DARK_GREEN = new Color(0x12653B);
    private static final Color BG_LIGHT = new Color(0xF3F4F6);
    private static final Color TEXT_PRIMARY = new Color(0x1F2937);
    private static final Color TEXT_SECONDARY = new Color(0x6B7280);
    private static final Color ERROR_RED = new Color(0xDC2626);
    private static final Color WARN_AMBER = new Color(0xD97706);
    private static final Font UI_FONT = new Font("Segoe UI", Font.PLAIN, 13);
    private static final Font BOLD_FONT = new Font("Segoe UI", Font.BOLD, 13);

    private final K2639217_ProductService productService;
    private final K2639217_CartService cartService;
    private final Runnable onOpenCart;
    private final Runnable onCartChanged;

    private JTextField searchField;
    private JComboBox<String> categoryCombo;
    private JComboBox<String> stockCombo;
    private JTextField minPriceField;
    private JTextField maxPriceField;
    private JComboBox<K2639217_ProductService.SortOption> sortCombo;

    private JTable productTable;
    private DefaultTableModel tableModel;
    private JLabel statusBannerLabel;

    private JLabel detailTitleLabel;
    private JTextArea detailDescArea;
    private JLabel detailMetaLabel;
    private JSpinner qtySpinner;
    private JButton addToCartBtn;
    private JButton viewCartBtn;

    private JButton prevPageBtn;
    private JButton nextPageBtn;
    private JLabel pageInfoLabel;

    private int currentPage = 1;
    private int totalPages = 1;
    private List<K2639217_Product> currentPageProducts = new ArrayList<>();

    public K2639217_ProductCataloguePanel(K2639217_ProductService productService,
                                          K2639217_CartService cartService,
                                          Runnable onOpenCart,
                                          Runnable onCartChanged) {
        this.productService = productService;
        this.cartService = cartService;
        this.onOpenCart = onOpenCart;
        this.onCartChanged = onCartChanged;

        setLayout(new BorderLayout(10, 10));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(12, 12, 12, 12));
        initComponents();
        loadCatalogue(1);
    }

    private void initComponents() {
        // Top Filter Panel (2 rows for clean 1366x768 fit)
        JPanel filterContainer = new JPanel(new GridLayout(2, 1, 0, 6));
        filterContainer.setBackground(BG_LIGHT);
        filterContainer.setBorder(new EmptyBorder(8, 10, 8, 10));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        row1.setBackground(BG_LIGHT);

        searchField = new JTextField(18);
        searchField.setFont(UI_FONT);
        searchField.addActionListener(e -> loadCatalogue(1));

        categoryCombo = new JComboBox<>();
        categoryCombo.setFont(UI_FONT);
        categoryCombo.addItem("All Categories");
        for (K2639217_Category cat : K2639217_Category.getFixedCategories()) {
            categoryCombo.addItem(cat.getCodePrefix() + " - " + cat.getCategoryName());
        }

        stockCombo = new JComboBox<>(new String[]{"All Statuses", "In Stock", "Low Stock", "Out of Stock"});
        stockCombo.setFont(UI_FONT);

        sortCombo = new JComboBox<>(K2639217_ProductService.SortOption.values());
        sortCombo.setFont(UI_FONT);
        sortCombo.addActionListener(e -> loadCatalogue(1));

        row1.add(label("Search (Name / ID):"));
        row1.add(searchField);
        row1.add(label("Category:"));
        row1.add(categoryCombo);
        row1.add(label("Status:"));
        row1.add(stockCombo);
        row1.add(label("Sort:"));
        row1.add(sortCombo);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        row2.setBackground(BG_LIGHT);

        minPriceField = new JTextField(7);
        minPriceField.setFont(UI_FONT);
        maxPriceField = new JTextField(7);
        maxPriceField.setFont(UI_FONT);

        JButton searchBtn = primaryButton("Apply Filters");
        searchBtn.addActionListener(e -> loadCatalogue(1));

        JButton clearBtn = secondaryButton("Clear Filters");
        clearBtn.addActionListener(e -> clearFilters());

        JButton refreshBtn = secondaryButton("Refresh");
        refreshBtn.addActionListener(e -> loadCatalogue(currentPage));

        viewCartBtn = primaryButton("View Cart");
        viewCartBtn.addActionListener(e -> {
            if (onOpenCart != null) {
                onOpenCart.run();
            }
        });

        row2.add(label("Min Price (LKR):"));
        row2.add(minPriceField);
        row2.add(label("Max Price (LKR):"));
        row2.add(maxPriceField);
        row2.add(searchBtn);
        row2.add(clearBtn);
        row2.add(refreshBtn);
        row2.add(Box.createHorizontalStrut(12));
        row2.add(viewCartBtn);

        filterContainer.add(row1);
        filterContainer.add(row2);
        add(filterContainer, BorderLayout.NORTH);

        // Center: Table + Status Banner
        JPanel centerPanel = new JPanel(new BorderLayout(0, 6));
        centerPanel.setBackground(Color.WHITE);

        statusBannerLabel = new JLabel("Loading catalogue...");
        statusBannerLabel.setFont(UI_FONT);
        statusBannerLabel.setForeground(TEXT_SECONDARY);
        centerPanel.add(statusBannerLabel, BorderLayout.NORTH);

        String[] columns = {"Product ID", "Product Name", "Category", "Unit", "Unit Price (LKR)", "Available Stock", "Status"};
        tableModel = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        productTable = new JTable(tableModel);
        productTable.setFont(UI_FONT);
        productTable.setRowHeight(28);
        productTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        productTable.getTableHeader().setFont(BOLD_FONT);
        productTable.getTableHeader().setBackground(PRIMARY_GREEN);
        productTable.getTableHeader().setForeground(Color.WHITE);

        productTable.getColumnModel().getColumn(6).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                           boolean hasFocus, int row, int column) {
                Component comp = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                String status = value != null ? value.toString() : "";
                if (!isSelected) {
                    if ("In Stock".equals(status)) {
                        comp.setForeground(PRIMARY_GREEN);
                    } else if ("Low Stock".equals(status)) {
                        comp.setForeground(WARN_AMBER);
                    } else {
                        comp.setForeground(ERROR_RED);
                    }
                }
                return comp;
            }
        });

        productTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateSelectedProductDetails();
            }
        });

        centerPanel.add(new JScrollPane(productTable), BorderLayout.CENTER);
        add(centerPanel, BorderLayout.CENTER);

        // Bottom: Details + Add to Cart + Pagination
        JPanel bottomPanel = new JPanel(new BorderLayout(10, 8));
        bottomPanel.setBackground(BG_LIGHT);
        bottomPanel.setBorder(new EmptyBorder(10, 12, 10, 12));

        JPanel detailsLeft = new JPanel(new BorderLayout(4, 4));
        detailsLeft.setBackground(BG_LIGHT);

        detailTitleLabel = new JLabel("Select a product to view details");
        detailTitleLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        detailTitleLabel.setForeground(TEXT_PRIMARY);

        detailMetaLabel = new JLabel(" ");
        detailMetaLabel.setFont(UI_FONT);
        detailMetaLabel.setForeground(TEXT_SECONDARY);

        detailDescArea = new JTextArea(2, 40);
        detailDescArea.setFont(UI_FONT);
        detailDescArea.setLineWrap(true);
        detailDescArea.setWrapStyleWord(true);
        detailDescArea.setEditable(false);
        detailDescArea.setBackground(BG_LIGHT);
        detailDescArea.setForeground(TEXT_PRIMARY);

        detailsLeft.add(detailTitleLabel, BorderLayout.NORTH);
        detailsLeft.add(detailMetaLabel, BorderLayout.CENTER);
        detailsLeft.add(detailDescArea, BorderLayout.SOUTH);

        JPanel actionRight = new JPanel(new GridLayout(2, 1, 0, 6));
        actionRight.setBackground(BG_LIGHT);

        JPanel cartActionRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        cartActionRow.setBackground(BG_LIGHT);

        qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 9999, 1));
        qtySpinner.setFont(UI_FONT);
        qtySpinner.setPreferredSize(new Dimension(75, 28));

        addToCartBtn = primaryButton("Add to Cart");
        addToCartBtn.setEnabled(false);
        addToCartBtn.addActionListener(e -> addSelectedProductToCart());

        cartActionRow.add(label("Qty:"));
        cartActionRow.add(qtySpinner);
        cartActionRow.add(addToCartBtn);

        JPanel pageRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pageRow.setBackground(BG_LIGHT);

        prevPageBtn = secondaryButton("Previous");
        prevPageBtn.addActionListener(e -> {
            if (currentPage > 1) {
                loadCatalogue(currentPage - 1);
            }
        });

        pageInfoLabel = new JLabel("Page 1 of 1");
        pageInfoLabel.setFont(UI_FONT);

        nextPageBtn = secondaryButton("Next");
        nextPageBtn.addActionListener(e -> {
            if (currentPage < totalPages) {
                loadCatalogue(currentPage + 1);
            }
        });

        pageRow.add(prevPageBtn);
        pageRow.add(pageInfoLabel);
        pageRow.add(nextPageBtn);

        actionRight.add(cartActionRow);
        actionRight.add(pageRow);

        bottomPanel.add(detailsLeft, BorderLayout.CENTER);
        bottomPanel.add(actionRight, BorderLayout.EAST);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    public void reloadCatalogue() {
        loadCatalogue(currentPage);
    }

    private void clearFilters() {
        searchField.setText("");
        categoryCombo.setSelectedIndex(0);
        stockCombo.setSelectedIndex(0);
        minPriceField.setText("");
        maxPriceField.setText("");
        sortCombo.setSelectedIndex(0);
        loadCatalogue(1);
    }

    private void loadCatalogue(int targetPage) {
        BigDecimal minPrice;
        BigDecimal maxPrice;
        try {
            minPrice = parseOptionalPrice(minPriceField.getText(), "Minimum price");
            maxPrice = parseOptionalPrice(maxPriceField.getText(), "Maximum price");
        } catch (IllegalArgumentException ex) {
            statusBannerLabel.setForeground(ERROR_RED);
            statusBannerLabel.setText(ex.getMessage());
            return;
        }

        String search = searchField.getText();
        String categorySelection = (String) categoryCombo.getSelectedItem();
        String categoryPrefix = (categorySelection != null && !"All Categories".equals(categorySelection))
                ? categorySelection.split(" - ")[0].trim()
                : null;
        String stockSelection = (String) stockCombo.getSelectedItem();
        String stockStatus = (stockSelection != null && !"All Statuses".equals(stockSelection))
                ? stockSelection
                : null;
        K2639217_ProductService.SortOption sortOption =
                (K2639217_ProductService.SortOption) sortCombo.getSelectedItem();

        statusBannerLabel.setForeground(TEXT_SECONDARY);
        statusBannerLabel.setText("Loading products...");
        prevPageBtn.setEnabled(false);
        nextPageBtn.setEnabled(false);

        new SwingWorker<K2639217_ProductService.CataloguePage, Void>() {
            @Override
            protected K2639217_ProductService.CataloguePage doInBackground() throws Exception {
                return productService.browseCatalogue(
                        search, categoryPrefix, stockStatus, minPrice, maxPrice, sortOption, targetPage);
            }

            @Override
            protected void done() {
                try {
                    K2639217_ProductService.CataloguePage page = get();
                    currentPage = page.getCurrentPage();
                    totalPages = page.getTotalPages();
                    currentPageProducts = page.getItems();

                    tableModel.setRowCount(0);
                    for (K2639217_Product p : currentPageProducts) {
                        tableModel.addRow(new Object[]{
                                p.getProductCode(),
                                p.getProductName(),
                                p.getCategory() != null ? p.getCategory().getCategoryName() : "",
                                p.getUnitOfMeasure(),
                                p.getUnitPrice().toPlainString(),
                                p.getStockQuantity(),
                                p.computeEffectiveStockStatus()
                        });
                    }

                    if (page.getTotalItems() == 0) {
                        statusBannerLabel.setForeground(WARN_AMBER);
                        statusBannerLabel.setText("No matching products found. Try clearing or adjusting your filters.");
                    } else {
                        statusBannerLabel.setForeground(TEXT_SECONDARY);
                        statusBannerLabel.setText("Showing " + currentPageProducts.size()
                                + " of " + page.getTotalItems() + " active products (20 per page). "
                                + "Only In Stock items can be added to cart.");
                    }

                    pageInfoLabel.setText("Page " + currentPage + " of " + totalPages);
                    prevPageBtn.setEnabled(currentPage > 1);
                    nextPageBtn.setEnabled(currentPage < totalPages);
                    updateSelectedProductDetails();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    statusBannerLabel.setForeground(ERROR_RED);
                    statusBannerLabel.setText("Failed to load catalogue: " + cause.getMessage());
                }
            }
        }.execute();
    }

    private void updateSelectedProductDetails() {
        int row = productTable.getSelectedRow();
        if (row < 0 || row >= currentPageProducts.size()) {
            detailTitleLabel.setText("Select a product to view details");
            detailMetaLabel.setText(" ");
            detailDescArea.setText("");
            addToCartBtn.setEnabled(false);
            return;
        }
        K2639217_Product p = currentPageProducts.get(row);
        String effectiveStatus = p.computeEffectiveStockStatus();
        detailTitleLabel.setText(p.getProductCode() + " - " + p.getProductName());
        detailMetaLabel.setText("Category: " + (p.getCategory() != null ? p.getCategory().getCategoryName() : "-")
                + " | Price: LKR " + p.getUnitPrice().toPlainString() + " / " + p.getUnitOfMeasure()
                + " | Available: " + p.getStockQuantity()
                + " | Status: " + effectiveStatus);
        detailDescArea.setText(p.getDescription() != null && !p.getDescription().isBlank()
                ? p.getDescription()
                : "No description provided.");

        boolean eligible = p.isActive() && "In Stock".equals(effectiveStatus) && p.getStockQuantity() > 0;
        addToCartBtn.setEnabled(eligible);
        if (eligible) {
            qtySpinner.setModel(new SpinnerNumberModel(1, 1, p.getStockQuantity(), 1));
            qtySpinner.setEnabled(true);
        } else {
            qtySpinner.setEnabled(false);
        }
    }

    private void addSelectedProductToCart() {
        int row = productTable.getSelectedRow();
        if (row < 0 || row >= currentPageProducts.size()) {
            return;
        }
        K2639217_Product product = currentPageProducts.get(row);
        int qty = ((Number) qtySpinner.getValue()).intValue();
        addToCartBtn.setEnabled(false);

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                cartService.addItem(product.getProductCode(), qty);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    if (onCartChanged != null) {
                        onCartChanged.run();
                    }
                    JOptionPane.showMessageDialog(K2639217_ProductCataloguePanel.this,
                            "Added " + qty + " x " + product.getProductName() + " to your shopping cart.",
                            "Added to Cart",
                            JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(K2639217_ProductCataloguePanel.this,
                            cause.getMessage(),
                            "Cannot Add to Cart",
                            JOptionPane.WARNING_MESSAGE);
                } finally {
                    updateSelectedProductDetails();
                }
            }
        }.execute();
    }

    private BigDecimal parseOptionalPrice(String raw, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            BigDecimal val = new BigDecimal(raw.trim());
            if (val.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException(fieldName + " cannot be negative.");
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " must be a valid decimal number.");
        }
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(UI_FONT);
        l.setForeground(TEXT_PRIMARY);
        return l;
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
