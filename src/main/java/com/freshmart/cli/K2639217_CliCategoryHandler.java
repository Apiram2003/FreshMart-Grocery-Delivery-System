package com.freshmart.cli;

import com.freshmart.model.K2639217_Category;
import com.freshmart.service.K2639217_CategoryService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M04 Category Management (Read-Only).
 * Preserves fixed coursework category rates (VEG, FRT, DRY, HHE).
 */
public class K2639217_CliCategoryHandler {

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_CategoryService categoryService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliCategoryHandler(K2639217_CliInput input,
                                       K2639217_CliFormatter formatter,
                                       PrintStream out,
                                       K2639217_CategoryService categoryService,
                                       K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.categoryService = Objects.requireNonNull(categoryService, "CategoryService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Iterative Category Management menu restricted to administrators. */
    public void runMenu() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        boolean inMenu = true;
        while (inMenu && sessionManager.isAdministrator()) {
            out.println();
            out.println("========================================");
            out.println("          CATEGORY MANAGEMENT");
            out.println("========================================");
            out.println("[1] View All Categories");
            out.println("[2] View Category Details");
            out.println("[0] Back");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-2]: ", 0, 2);
            switch (choice) {
                case 1:
                    viewAllCategories();
                    break;
                case 2:
                    viewCategoryDetails();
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

    private void viewAllCategories() {
        try {
            List<K2639217_Category> categories = categoryService.listCategories();
            List<String[]> rows = new ArrayList<>();
            if (categories != null) {
                for (K2639217_Category c : categories) {
                    rows.add(new String[]{
                            c.getCodePrefix(),
                            c.getCategoryName(),
                            formatter.formatCurrency(c.getMinimumOrderValue()),
                            formatter.formatCurrency(c.getDeliveryFee()),
                            c.getDiscountPercentage().setScale(2, RoundingMode.HALF_UP).toPlainString() + "%",
                            c.getTaxPercentage().setScale(2, RoundingMode.HALF_UP).toPlainString() + "%"
                    });
                }
            }
            formatter.printSectionHeader("FIXED PRODUCT CATEGORIES");
            formatter.printTable(
                    new String[]{"Prefix", "Category", "Min Order", "Delivery Fee", "Discount", "Tax"},
                    rows,
                    "No categories found.");
            formatter.printInfo("Category rates are fixed per FreshMart policy and cannot be modified.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load categories due to a database error.");
        }
    }

    private void viewCategoryDetails() {
        try {
            K2639217_Category category = selectCategory("Select category to view");
            if (category == null) {
                return;
            }
            printCategoryDetails("CATEGORY DETAILS", category);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load category details due to a database error.");
        }
    }

    private K2639217_Category selectCategory(String promptTitle) throws SQLException {
        List<K2639217_Category> categories = categoryService.listCategories();
        if (categories == null || categories.isEmpty()) {
            formatter.printEmpty("No categories available.");
            return null;
        }
        out.println(promptTitle + ":");
        for (int i = 0; i < categories.size(); i++) {
            K2639217_Category c = categories.get(i);
            out.println("[" + (i + 1) + "] " + c.getCategoryName() + " (" + c.getCodePrefix() + ")");
        }
        out.println("[0] Back");
        int choice = input.readMenuChoice("Select category [0-" + categories.size() + "]: ", 0, categories.size());
        return choice == 0 ? null : categories.get(choice - 1);
    }

    private void printCategoryDetails(String heading, K2639217_Category c) {
        formatter.printSectionHeader(heading);
        out.println("Prefix:        " + c.getCodePrefix());
        out.println("Category Name: " + c.getCategoryName());
        out.println("Minimum Order: " + formatter.formatCurrency(c.getMinimumOrderValue()));
        out.println("Delivery Fee:  " + formatter.formatCurrency(c.getDeliveryFee()));
        out.println("Discount Rate: " + c.getDiscountPercentage().setScale(2, RoundingMode.HALF_UP) + "%");
        out.println("Tax Rate:      " + c.getTaxPercentage().setScale(2, RoundingMode.HALF_UP) + "%");
        out.println("Description:   " + (c.getDescription() != null ? c.getDescription() : "-"));
        out.println("----------------------------------------");
    }
}
