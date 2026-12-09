package com.freshmart.cli;

import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_CategoryService;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M06 Product Browsing and Search (Customer & Guest).
 * Reuses K2639217_ProductService search/filter/sort/pagination and K2639217_CartService.
 */
public class K2639217_CliCatalogueHandler {

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_ProductService productService;
    private final K2639217_CategoryService categoryService;
    private final K2639217_CartService cartService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliCatalogueHandler(K2639217_CliInput input,
                                        K2639217_CliFormatter formatter,
                                        PrintStream out,
                                        K2639217_ProductService productService,
                                        K2639217_CategoryService categoryService,
                                        K2639217_CartService cartService,
                                        K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.productService = Objects.requireNonNull(productService, "ProductService must not be null.");
        this.categoryService = Objects.requireNonNull(categoryService, "CategoryService must not be null.");
        this.cartService = Objects.requireNonNull(cartService, "CartService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Action returned to caller when user requests to jump to Shopping Cart. */
    public boolean browseCatalogue() {
        return runCatalogueLoop(null, null, null, null, null, K2639217_ProductService.SortOption.DEFAULT);
    }

    /** Prompts search/filter/sort criteria first, then opens paginated catalogue view. */
    public boolean searchProducts() {
        if (!requireCustomerOrGuest()) {
            return false;
        }
        try {
            FilterCriteria criteria = promptFilterCriteria();
            return runCatalogueLoop(
                    criteria.searchTerm, criteria.categoryCode, criteria.stockStatus,
                    criteria.minPrice, criteria.maxPrice, criteria.sortOption);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Search cancelled.");
            return false;
        } catch (SQLException ex) {
            formatter.printError("Unable to load categories due to a database error.");
            return false;
        }
    }

    private boolean runCatalogueLoop(String searchTerm, String categoryCode, String stockStatus,
                                     BigDecimal minPrice, BigDecimal maxPrice,
                                     K2639217_ProductService.SortOption sortOption) {
        if (!requireCustomerOrGuest()) {
            return false;
        }
        int page = 1;
        while (sessionManager.isCustomer() || sessionManager.isGuest()) {
            try {
                K2639217_ProductService.CataloguePage result = productService.browseCatalogue(
                        searchTerm, categoryCode, stockStatus, minPrice, maxPrice, sortOption, page);
                page = result.getCurrentPage();

                formatter.printSectionHeader(
                        "PRODUCT CATALOGUE (Page " + result.getCurrentPage()
                                + " of " + result.getTotalPages()
                                + ", Total Results: " + result.getTotalItems() + ")");
                printActiveFilters(searchTerm, categoryCode, stockStatus, minPrice, maxPrice, sortOption);

                List<String[]> rows = new ArrayList<>();
                for (K2639217_Product p : result.getItems()) {
                    String effStatus = p.computeEffectiveStockStatus();
                    String avail = "In Stock".equalsIgnoreCase(effStatus)
                            ? "In Stock (" + p.getStockQuantity() + ")"
                            : effStatus + " (Unavailable)";
                    rows.add(new String[]{
                            p.getProductCode(),
                            truncate(p.getProductName(), 28),
                            p.getCategory() != null ? p.getCategory().getCategoryName() : "-",
                            formatter.formatCurrency(p.getUnitPrice()),
                            p.getUnitOfMeasure(),
                            String.valueOf(p.getStockQuantity()),
                            avail
                    });
                }
                formatter.printTable(
                        new String[]{"Code", "Product Name", "Category", "Unit Price", "Unit", "Stock", "Availability"},
                        rows,
                        "No active products match your search criteria.");

                out.println("[1] Next Page  [2] Previous Page  [3] Search / Filter / Sort");
                out.println("[4] Clear Filters  [5] View Details / Add to Cart  [6] View Shopping Cart  [0] Back");
                int choice = input.readMenuChoice("Select an option [0-6]: ", 0, 6);
                switch (choice) {
                    case 1:
                        if (page < result.getTotalPages()) {
                            page++;
                        } else {
                            formatter.printInfo("Already on the last page.");
                        }
                        break;
                    case 2:
                        if (page > 1) {
                            page--;
                        } else {
                            formatter.printInfo("Already on the first page.");
                        }
                        break;
                    case 3:
                        try {
                            FilterCriteria updated = promptFilterCriteria();
                            searchTerm = updated.searchTerm;
                            categoryCode = updated.categoryCode;
                            stockStatus = updated.stockStatus;
                            minPrice = updated.minPrice;
                            maxPrice = updated.maxPrice;
                            sortOption = updated.sortOption;
                            page = 1;
                        } catch (K2639217_CliInput.BackNavigationException ex) {
                            formatter.printInfo("Filter update cancelled.");
                        }
                        break;
                    case 4:
                        searchTerm = null;
                        categoryCode = null;
                        stockStatus = null;
                        minPrice = null;
                        maxPrice = null;
                        sortOption = K2639217_ProductService.SortOption.DEFAULT;
                        page = 1;
                        formatter.printInfo("All filters cleared.");
                        break;
                    case 5:
                        viewProductDetailsAndAdd();
                        break;
                    case 6:
                        return true;
                    case 0:
                        return false;
                    default:
                        formatter.printError("Unsupported option.");
                        break;
                }
            } catch (IllegalArgumentException ex) {
                formatter.printError(ex.getMessage());
                minPrice = null;
                maxPrice = null;
            } catch (SQLException ex) {
                formatter.printError("Unable to load product catalogue due to a database error.");
                return false;
            }
        }
        return false;
    }

    private void viewProductDetailsAndAdd() {
        formatter.printSectionHeader("PRODUCT DETAILS (enter 'b' to back)");
        try {
            String code = input.readRequiredText("Enter Product Code (e.g. VEG-0001): ", 3, 20).toUpperCase();
            K2639217_Product product = productService.findByCode(code);
            if (product == null || !product.isActive()) {
                formatter.printError("Product not found or is no longer available: " + code);
                return;
            }
            String effStatus = product.computeEffectiveStockStatus();
            formatter.printSectionHeader("PRODUCT INFORMATION");
            out.println("Product Code:        " + product.getProductCode());
            out.println("Product Name:        " + product.getProductName());
            out.println("Category:            " + (product.getCategory() != null ? product.getCategory().getCategoryName() : "-"));
            out.println("Description:         " + (product.getDescription() != null && !product.getDescription().isBlank()
                    ? product.getDescription() : "-"));
            out.println("Unit Price:          " + formatter.formatCurrency(product.getUnitPrice()));
            out.println("Unit of Measurement: " + product.getUnitOfMeasure());
            out.println("Available Stock:     " + product.getStockQuantity());
            out.println("Effective Status:    " + effStatus);
            out.println("----------------------------------------");

            out.println("[1] Add to Cart  [0] Back");
            int action = input.readMenuChoice("Select an option [0-1]: ", 0, 1);
            if (action == 0) {
                return;
            }
            if (!"In Stock".equalsIgnoreCase(effStatus) || product.getStockQuantity() <= 0) {
                formatter.printError("Only products with effective status 'In Stock' can be ordered.");
                return;
            }

            int quantity = input.readPositiveInt("Quantity to add: ");
            if (quantity > product.getStockQuantity()) {
                formatter.printError("Requested quantity (" + quantity + ") exceeds available stock ("
                        + product.getStockQuantity() + ").");
                return;
            }
            BigDecimal estimatedLine = product.getUnitPrice()
                    .multiply(BigDecimal.valueOf(quantity))
                    .setScale(2, RoundingMode.HALF_UP);

            formatter.printSectionHeader("ADD TO CART REVIEW");
            out.println("Product:         " + product.getProductCode() + " - " + product.getProductName());
            out.println("Unit Price:      " + formatter.formatCurrency(product.getUnitPrice()));
            out.println("Available Stock: " + product.getStockQuantity());
            out.println("Quantity:        " + quantity);
            out.println("Est. Line Total: " + formatter.formatCurrency(estimatedLine));
            out.println("----------------------------------------");

            if (!input.readConfirmation("Add item to shopping cart?")) {
                formatter.printInfo("Add to cart cancelled.");
                return;
            }

            K2639217_Cart updatedCart = cartService.addItem(product.getProductCode(), quantity);
            formatter.printSuccess("Added " + quantity + " x " + product.getProductName()
                    + " to cart. Cart now has " + updatedCart.getDistinctProductCount()
                    + " item(s), " + updatedCart.getTotalUnits() + " unit(s).");
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to complete cart operation due to a database error.");
        }
    }

    private FilterCriteria promptFilterCriteria() throws SQLException {
        formatter.printSectionHeader("SEARCH & FILTER CATALOGUE (leave blank for any, 'b' to back)");
        String searchTerm = input.readOptionalText("Product Code or Partial Name: ", 150);
        String categoryCode = selectOptionalCategory();
        String stockStatus = selectOptionalStockStatus();
        BigDecimal minPrice = readOptionalPrice("Minimum Price (LKR, blank = none): ");
        BigDecimal maxPrice = readOptionalPrice("Maximum Price (LKR, blank = none): ");
        while (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            formatter.printError("Minimum price cannot exceed maximum price.");
            minPrice = readOptionalPrice("Minimum Price (LKR, blank = none): ");
            maxPrice = readOptionalPrice("Maximum Price (LKR, blank = none): ");
        }
        K2639217_ProductService.SortOption sort = selectSortOption();
        return new FilterCriteria(
                searchTerm.isBlank() ? null : searchTerm.trim(),
                categoryCode, stockStatus, minPrice, maxPrice, sort);
    }

    private String selectOptionalCategory() throws SQLException {
        List<K2639217_Category> categories = categoryService.listCategories();
        if (categories == null || categories.isEmpty()) {
            categories = K2639217_Category.getFixedCategories();
        }
        out.println("Category ([0] All):");
        for (int i = 0; i < categories.size(); i++) {
            K2639217_Category c = categories.get(i);
            out.println("[" + (i + 1) + "] " + c.getCategoryName() + " (" + c.getCodePrefix() + ")");
        }
        int idx = input.readMenuChoice("Select category [0-" + categories.size() + "]: ", 0, categories.size());
        return idx == 0 ? null : categories.get(idx - 1).getCodePrefix();
    }

    private String selectOptionalStockStatus() {
        out.println("Stock Status: [0] All  [1] In Stock  [2] Low Stock  [3] Out of Stock");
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

    private K2639217_ProductService.SortOption selectSortOption() {
        K2639217_ProductService.SortOption[] options = K2639217_ProductService.SortOption.values();
        out.println("Sort By:");
        for (int i = 0; i < options.length; i++) {
            out.println("[" + (i + 1) + "] " + options[i].getDisplayName());
        }
        int idx = input.readMenuChoice("Select sort [1-" + options.length + "]: ", 1, options.length);
        return options[idx - 1];
    }

    private BigDecimal readOptionalPrice(String prompt) {
        while (true) {
            String raw = input.readOptionalText(prompt, 20);
            if (raw.isEmpty()) {
                return null;
            }
            try {
                BigDecimal val = new BigDecimal(raw);
                if (val.scale() > 2) {
                    formatter.printError("Price must have at most 2 decimal places.");
                    continue;
                }
                if (val.compareTo(BigDecimal.ZERO) < 0) {
                    formatter.printError("Price cannot be negative.");
                    continue;
                }
                return val.setScale(2, RoundingMode.HALF_UP);
            } catch (NumberFormatException ex) {
                formatter.printError("Please enter a valid decimal amount.");
            }
        }
    }

    private void printActiveFilters(String searchTerm, String categoryCode, String stockStatus,
                                    BigDecimal minPrice, BigDecimal maxPrice,
                                    K2639217_ProductService.SortOption sortOption) {
        out.println("Filters -> Search: " + (searchTerm != null ? searchTerm : "All")
                + " | Category: " + (categoryCode != null ? categoryCode : "All")
                + " | Status: " + (stockStatus != null ? stockStatus : "All")
                + " | Price: " + (minPrice != null ? formatter.formatCurrency(minPrice) : "Any")
                + " - " + (maxPrice != null ? formatter.formatCurrency(maxPrice) : "Any")
                + " | Sort: " + (sortOption != null ? sortOption.getDisplayName() : "Default"));
    }

    private boolean requireCustomerOrGuest() {
        if (!sessionManager.isCustomer() && !sessionManager.isGuest()) {
            formatter.printError("Only customers and guests can browse the product catalogue.");
            return false;
        }
        return true;
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "-";
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 3) + "...";
    }

    private static final class FilterCriteria {
        final String searchTerm;
        final String categoryCode;
        final String stockStatus;
        final BigDecimal minPrice;
        final BigDecimal maxPrice;
        final K2639217_ProductService.SortOption sortOption;

        FilterCriteria(String searchTerm, String categoryCode, String stockStatus,
                       BigDecimal minPrice, BigDecimal maxPrice,
                       K2639217_ProductService.SortOption sortOption) {
            this.searchTerm = searchTerm;
            this.categoryCode = categoryCode;
            this.stockStatus = stockStatus;
            this.minPrice = minPrice;
            this.maxPrice = maxPrice;
            this.sortOption = sortOption;
        }
    }
}
