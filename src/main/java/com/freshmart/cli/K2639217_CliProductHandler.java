package com.freshmart.cli;

import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.service.K2639217_CategoryService;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M03 Product Management.
 * Reuses K2639217_ProductService and K2639217_CategoryService with administrator RBAC.
 */
public class K2639217_CliProductHandler {

    private static final int PAGE_SIZE = K2639217_ProductService.DEFAULT_CATALOGUE_PAGE_SIZE;
    private static final List<String> SUPPORTED_UNITS = Arrays.asList(
            "KG", "PIECE", "LITRE", "PACKET", "BOTTLE", "BOX", "GRAM"
    );

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_ProductService productService;
    private final K2639217_CategoryService categoryService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliProductHandler(K2639217_CliInput input,
                                      K2639217_CliFormatter formatter,
                                      PrintStream out,
                                      K2639217_ProductService productService,
                                      K2639217_CategoryService categoryService,
                                      K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.productService = Objects.requireNonNull(productService, "ProductService must not be null.");
        this.categoryService = Objects.requireNonNull(categoryService, "CategoryService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Iterative Product Management menu restricted to administrators. */
    public void runMenu() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        boolean inMenu = true;
        while (inMenu && sessionManager.isAdministrator()) {
            out.println();
            out.println("========================================");
            out.println("          PRODUCT MANAGEMENT");
            out.println("========================================");
            out.println("[1] View All Products");
            out.println("[2] Search Products");
            out.println("[3] Add New Product");
            out.println("[4] Update Product");
            out.println("[5] Remove Product");
            out.println("[6] Restore Product");
            out.println("[0] Back");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-6]: ", 0, 6);
            switch (choice) {
                case 1:
                    viewAllProducts();
                    break;
                case 2:
                    searchProducts();
                    break;
                case 3:
                    addNewProduct();
                    break;
                case 4:
                    updateProduct();
                    break;
                case 5:
                    removeProduct();
                    break;
                case 6:
                    restoreProduct();
                    break;
                case 0:
                    inMenu = false;
                    break;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
    }

    private void viewAllProducts() {
        try {
            boolean activeOnly = input.readConfirmation("Show active products only? (n = include removed)");
            List<K2639217_Product> products = productService.listProducts(null, null, null, activeOnly);
            displayPaginatedProducts("ALL PRODUCTS", products);
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load products due to a database error.");
        }
    }

    private void searchProducts() {
        formatter.printSectionHeader("SEARCH PRODUCTS (leave blank for any, 'b' to back)");
        try {
            String searchTerm = input.readOptionalText("Search by Product Code or Partial Name: ", 150);
            String categoryCode = selectOptionalCategoryPrefix();
            String stockStatus = selectOptionalStockStatus();
            boolean activeOnly = input.readConfirmation("Show active products only? (n = include removed)");

            List<K2639217_Product> products = productService.listProducts(
                    categoryCode, stockStatus, searchTerm.isBlank() ? null : searchTerm, activeOnly);
            displayPaginatedProducts("SEARCH RESULTS", products);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Product search cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to search products due to a database error.");
        }
    }

    private void displayPaginatedProducts(String heading, List<K2639217_Product> products) {
        if (products == null || products.isEmpty()) {
            formatter.printEmpty("No matching products found.");
            return;
        }
        int total = products.size();
        int totalPages = (int) Math.ceil((double) total / PAGE_SIZE);
        int page = 1;
        while (true) {
            int from = (page - 1) * PAGE_SIZE;
            int to = Math.min(from + PAGE_SIZE, total);
            List<String[]> rows = new ArrayList<>();
            for (int i = from; i < to; i++) {
                K2639217_Product p = products.get(i);
                rows.add(new String[]{
                        p.getProductCode(),
                        truncate(p.getProductName(), 28),
                        p.getCategory() != null ? p.getCategory().getCategoryName() : "-",
                        formatter.formatCurrency(p.getUnitPrice()),
                        String.valueOf(p.getStockQuantity()),
                        p.computeEffectiveStockStatus(),
                        p.getUnitOfMeasure(),
                        p.isActive() ? "Active" : "Removed"
                });
            }
            formatter.printSectionHeader(heading + " (Page " + page + " of " + totalPages + ", Total: " + total + ")");
            formatter.printTable(
                    new String[]{"Code", "Name", "Category", "Unit Price", "Stock", "Status", "Unit", "State"},
                    rows,
                    "No products found.");
            if (totalPages <= 1) {
                return;
            }
            out.println("[1] Next Page  [2] Previous Page  [0] Done Viewing");
            int nav = input.readMenuChoice("Select an option [0-2]: ", 0, 2);
            if (nav == 1) {
                if (page < totalPages) {
                    page++;
                } else {
                    formatter.printInfo("Already on the last page.");
                }
            } else if (nav == 2) {
                if (page > 1) {
                    page--;
                } else {
                    formatter.printInfo("Already on the first page.");
                }
            } else {
                return;
            }
        }
    }

    private void addNewProduct() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("ADD NEW PRODUCT (enter 'b' to cancel)");
        try {
            String name = input.readRequiredText("Product Name (2-150 chars): ", 2, 150);
            K2639217_Category category = selectRequiredCategory();
            BigDecimal price = readValidPrice("Unit Price (LKR 0.01 - 999999.99): ");
            int initialStock = input.readInt("Initial Stock Quantity (0 or more): ", 0, Integer.MAX_VALUE);
            int threshold = input.readInt("Low Stock Threshold (default 10): ", 0, Integer.MAX_VALUE);
            String unit = selectUnitOfMeasurement(null);
            String description = input.readOptionalText("Optional Description (max 500 chars): ", 500);

            K2639217_Product draft = new K2639217_Product();
            draft.setProductName(name);
            draft.setCategory(category);
            draft.setUnitPrice(price);
            draft.setStockQuantity(initialStock);
            draft.setLowStockThreshold(threshold);
            draft.setUnitOfMeasure(unit);
            draft.setDescription(description);
            draft.setActive(true);

            formatter.printSectionHeader("NEW PRODUCT REVIEW");
            out.println("Product Name:        " + draft.getProductName());
            out.println("Category:            " + category.getCategoryName() + " (" + category.getCodePrefix() + ")");
            out.println("Unit Price:          " + formatter.formatCurrency(draft.getUnitPrice()));
            out.println("Initial Stock:       " + draft.getStockQuantity());
            out.println("Low Stock Threshold: " + draft.getLowStockThreshold());
            out.println("Auto Stock Status:   " + draft.computeEffectiveStockStatus());
            out.println("Unit of Measurement: " + draft.getUnitOfMeasure());
            out.println("Description:         " + (description.isEmpty() ? "-" : description));
            out.println("----------------------------------------");

            if (!input.readConfirmation("Save this new product?")) {
                formatter.printInfo("Product creation cancelled.");
                return;
            }

            K2639217_Product created = productService.addProduct(draft);
            formatter.printSuccess("Product created with generated code: " + created.getProductCode());
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Product creation cancelled.");
        } catch (SecurityException | IllegalArgumentException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to create product due to a database error.");
        }
    }

    private void updateProduct() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("UPDATE PRODUCT (enter 'b' to cancel)");
        try {
            String code = input.readRequiredText("Enter Product Code (e.g. VEG-0001): ", 3, 20).toUpperCase();
            K2639217_Product existing = productService.findByCode(code);
            if (existing == null) {
                formatter.printError("Product not found: " + code);
                return;
            }
            printProductDetails("CURRENT PRODUCT DETAILS", existing);

            out.println("Leave blank to retain existing value (product code and stock quantity cannot be edited here):");
            String nameRaw = input.readOptionalText("Product Name [" + existing.getProductName() + "]: ", 150);
            String newName = nameRaw.isEmpty() ? existing.getProductName() : nameRaw;
            if (newName.trim().length() < 2) {
                formatter.printError("Product name must be at least 2 characters.");
                return;
            }

            K2639217_Category newCategory = existing.getCategory();
            if (input.readConfirmation("Change category? (Current: " + existing.getCategory().getCategoryName() + ")")) {
                newCategory = selectRequiredCategory();
            }

            BigDecimal newPrice = readOptionalPrice("Unit Price [" + existing.getUnitPrice().toPlainString() + "]: ",
                    existing.getUnitPrice());
            int newThreshold = readOptionalNonNegativeInt(
                    "Low Stock Threshold [" + existing.getLowStockThreshold() + "]: ",
                    existing.getLowStockThreshold());
            String newUnit = existing.getUnitOfMeasure();
            if (input.readConfirmation("Change unit of measurement? (Current: " + existing.getUnitOfMeasure() + ")")) {
                newUnit = selectUnitOfMeasurement(existing.getUnitOfMeasure());
            }
            String descCurrent = existing.getDescription() != null ? existing.getDescription() : "";
            String descRaw = input.readOptionalText("Description [" + truncate(descCurrent, 40) + "]: ", 500);
            String newDesc = descRaw.isEmpty() ? descCurrent : descRaw;

            formatter.printSectionHeader("PROPOSED PRODUCT UPDATE");
            out.println("Immutable Code:      " + existing.getProductCode());
            out.println("Product Name:        " + newName.trim());
            out.println("Category:            " + newCategory.getCategoryName());
            out.println("Unit Price:          " + formatter.formatCurrency(newPrice));
            out.println("Low Stock Threshold: " + newThreshold);
            out.println("Unit of Measurement: " + newUnit);
            out.println("Description:         " + (newDesc.isEmpty() ? "-" : newDesc));
            out.println("----------------------------------------");

            if (!input.readConfirmation("Save product updates?")) {
                formatter.printInfo("Product update cancelled.");
                return;
            }

            K2639217_Product updated = new K2639217_Product();
            updated.setProductId(existing.getProductId());
            updated.setProductCode(existing.getProductCode());
            updated.setProductName(newName.trim());
            updated.setCategory(newCategory);
            updated.setUnitPrice(newPrice);
            updated.setStockQuantity(existing.getStockQuantity());
            updated.setLowStockThreshold(newThreshold);
            updated.setUnitOfMeasure(newUnit);
            updated.setDescription(newDesc);
            updated.setActive(existing.isActive());

            productService.editProduct(updated);
            formatter.printSuccess("Product " + existing.getProductCode() + " updated successfully.");
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Product update cancelled.");
        } catch (SecurityException | IllegalArgumentException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to update product due to a database error.");
        }
    }

    private void removeProduct() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("REMOVE PRODUCT (SOFT DELETE)");
        try {
            String code = input.readRequiredText("Enter Product Code to remove (or 'b' to back): ", 3, 20).toUpperCase();
            K2639217_Product existing = productService.findByCode(code);
            if (existing == null) {
                formatter.printError("Product not found: " + code);
                return;
            }
            if (!existing.isActive()) {
                formatter.printWarning("Product " + code + " is already removed.");
                return;
            }
            printProductDetails("PRODUCT TO REMOVE", existing);
            if (!input.readConfirmation("Soft-delete this product? Historical orders and movements will be preserved.")) {
                formatter.printInfo("Product removal cancelled.");
                return;
            }
            if (productService.softDeleteProduct(code)) {
                formatter.printSuccess("Product " + code + " has been removed (soft-deleted).");
            } else {
                formatter.printError("Could not remove product " + code + ".");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Product removal cancelled.");
        } catch (SecurityException | IllegalArgumentException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to remove product due to a database error.");
        }
    }

    private void restoreProduct() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("RESTORE PRODUCT");
        try {
            String code = input.readRequiredText("Enter Product Code to restore (or 'b' to back): ", 3, 20).toUpperCase();
            K2639217_Product existing = productService.findByCode(code);
            if (existing == null) {
                formatter.printError("Product not found: " + code);
                return;
            }
            if (existing.isActive()) {
                formatter.printWarning("Product " + code + " is already active.");
                return;
            }
            printProductDetails("PRODUCT TO RESTORE", existing);
            if (!input.readConfirmation("Restore this product to active catalogue?")) {
                formatter.printInfo("Product restoration cancelled.");
                return;
            }
            if (productService.restoreProduct(code)) {
                formatter.printSuccess("Product " + code + " has been restored.");
            } else {
                formatter.printError("Could not restore product " + code + ".");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Product restoration cancelled.");
        } catch (SecurityException | IllegalArgumentException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to restore product due to a database error.");
        }
    }

    private void printProductDetails(String heading, K2639217_Product p) {
        formatter.printSectionHeader(heading);
        out.println("Product Code:        " + p.getProductCode());
        out.println("Product Name:        " + p.getProductName());
        out.println("Category:            " + (p.getCategory() != null ? p.getCategory().getCategoryName() : "-"));
        out.println("Unit Price:          " + formatter.formatCurrency(p.getUnitPrice()));
        out.println("Stock Quantity:      " + p.getStockQuantity());
        out.println("Low Stock Threshold: " + p.getLowStockThreshold());
        out.println("Effective Status:    " + p.computeEffectiveStockStatus());
        out.println("Unit of Measurement: " + p.getUnitOfMeasure());
        out.println("State:               " + (p.isActive() ? "Active" : "Removed"));
        out.println("----------------------------------------");
    }

    private K2639217_Category selectRequiredCategory() throws SQLException {
        List<K2639217_Category> categories = categoryService.listCategories();
        if (categories == null || categories.isEmpty()) {
            categories = K2639217_Category.getFixedCategories();
        }
        out.println("Available Categories:");
        for (int i = 0; i < categories.size(); i++) {
            K2639217_Category c = categories.get(i);
            out.println("[" + (i + 1) + "] " + c.getCategoryName() + " (" + c.getCodePrefix() + ")");
        }
        int idx = input.readInt("Select category [1-" + categories.size() + "]: ", 1, categories.size());
        return categories.get(idx - 1);
    }

    private String selectOptionalCategoryPrefix() throws SQLException {
        List<K2639217_Category> categories = categoryService.listCategories();
        if (categories == null || categories.isEmpty()) {
            categories = K2639217_Category.getFixedCategories();
        }
        out.println("Filter by Category ([0] All):");
        for (int i = 0; i < categories.size(); i++) {
            K2639217_Category c = categories.get(i);
            out.println("[" + (i + 1) + "] " + c.getCategoryName() + " (" + c.getCodePrefix() + ")");
        }
        int idx = input.readMenuChoice("Select category [0-" + categories.size() + "]: ", 0, categories.size());
        return idx == 0 ? null : categories.get(idx - 1).getCodePrefix();
    }

    private String selectOptionalStockStatus() {
        out.println("Filter by Stock Status: [0] All  [1] In Stock  [2] Low Stock  [3] Out of Stock");
        int idx = input.readMenuChoice("Select status [0-3]: ", 0, 3);
        switch (idx) {
            case 1:
                return "In Stock";
            case 2:
                return "Low Stock";
            case 3:
                return "Out of Stock";
            default:
                return null;
        }
    }

    private String selectUnitOfMeasurement(String current) {
        out.println("Supported Units:");
        for (int i = 0; i < SUPPORTED_UNITS.size(); i++) {
            out.println("[" + (i + 1) + "] " + SUPPORTED_UNITS.get(i));
        }
        String prompt = current != null
                ? "Select unit [1-" + SUPPORTED_UNITS.size() + "] (current " + current + "): "
                : "Select unit [1-" + SUPPORTED_UNITS.size() + "]: ";
        int idx = input.readInt(prompt, 1, SUPPORTED_UNITS.size());
        return SUPPORTED_UNITS.get(idx - 1);
    }

    private BigDecimal readValidPrice(String prompt) {
        while (true) {
            BigDecimal amount = input.readMonetaryAmount(prompt, false);
            if (amount.compareTo(new BigDecimal("999999.99")) <= 0) {
                return amount;
            }
            formatter.printError("Unit price must not exceed LKR 999999.99.");
        }
    }

    private BigDecimal readOptionalPrice(String prompt, BigDecimal current) {
        while (true) {
            String raw = input.readOptionalText(prompt, 20);
            if (raw.isEmpty()) {
                return current;
            }
            try {
                BigDecimal val = new BigDecimal(raw);
                if (val.scale() > 2) {
                    formatter.printError("Unit price must have at most 2 decimal places.");
                    continue;
                }
                if (val.compareTo(new BigDecimal("0.01")) < 0 || val.compareTo(new BigDecimal("999999.99")) > 0) {
                    formatter.printError("Unit price must be between 0.01 and 999999.99.");
                    continue;
                }
                return val.setScale(2, RoundingMode.HALF_UP);
            } catch (NumberFormatException ex) {
                formatter.printError("Please enter a valid decimal price.");
            }
        }
    }

    private int readOptionalNonNegativeInt(String prompt, int current) {
        while (true) {
            String raw = input.readOptionalText(prompt, 12);
            if (raw.isEmpty()) {
                return current;
            }
            try {
                int val = Integer.parseInt(raw);
                if (val < 0) {
                    formatter.printError("Value must be 0 or greater.");
                    continue;
                }
                return val;
            } catch (NumberFormatException ex) {
                formatter.printError("Please enter a valid whole number.");
            }
        }
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) {
            return "-";
        }
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 3) + "...";
    }
}
