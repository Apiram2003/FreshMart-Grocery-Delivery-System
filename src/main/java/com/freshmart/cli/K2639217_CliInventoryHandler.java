package com.freshmart.cli;

import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.service.K2639217_CategoryService;
import com.freshmart.service.K2639217_InventoryService;
import com.freshmart.service.K2639217_ProductService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M05 Inventory Management, Stock Movement History,
 * and UTF-8 CSV Export. Delegates all stock transactions and RBAC to K2639217_InventoryService.
 */
public class K2639217_CliInventoryHandler {

    private static final int PAGE_SIZE = 20;

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_InventoryService inventoryService;
    private final K2639217_ProductService productService;
    private final K2639217_CategoryService categoryService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliInventoryHandler(K2639217_CliInput input,
                                        K2639217_CliFormatter formatter,
                                        PrintStream out,
                                        K2639217_InventoryService inventoryService,
                                        K2639217_ProductService productService,
                                        K2639217_CategoryService categoryService,
                                        K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.inventoryService = Objects.requireNonNull(inventoryService, "InventoryService must not be null.");
        this.productService = Objects.requireNonNull(productService, "ProductService must not be null.");
        this.categoryService = Objects.requireNonNull(categoryService, "CategoryService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Iterative Inventory Management menu restricted to administrators. */
    public void runMenu() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        boolean inMenu = true;
        while (inMenu && sessionManager.isAdministrator()) {
            out.println();
            out.println("========================================");
            out.println("         INVENTORY MANAGEMENT");
            out.println("========================================");
            out.println("[1] View Inventory");
            out.println("[2] Stock In");
            out.println("[3] Stock Out");
            out.println("[4] Stock Adjustment");
            out.println("[5] Update Low Stock Threshold");
            out.println("[6] Manual Stock Status Override");
            out.println("[7] Reset Stock Status Override");
            out.println("[8] Stock Movement History");
            out.println("[9] Export Stock History as CSV");
            out.println("[0] Back");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-9]: ", 0, 9);
            switch (choice) {
                case 1:
                    viewInventory();
                    break;
                case 2:
                    performStockIn();
                    break;
                case 3:
                    performStockOut();
                    break;
                case 4:
                    performStockAdjustment();
                    break;
                case 5:
                    updateLowStockThreshold();
                    break;
                case 6:
                    applyManualOverride();
                    break;
                case 7:
                    resetManualOverride();
                    break;
                case 8:
                    viewStockMovementHistory();
                    break;
                case 9:
                    exportStockHistoryCsv();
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

    private void viewInventory() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        try {
            List<K2639217_Category> categories = categoryService.listCategories();
            if (categories == null) {
                categories = new ArrayList<>();
            }
            formatter.printSectionHeader("VIEW INVENTORY BY CATEGORY");
            out.println("[1] All Categories");
            for (int i = 0; i < categories.size(); i++) {
                out.println("[" + (i + 2) + "] " + categories.get(i).getCategoryName());
            }
            out.println("[0] Back");
            int maxOption = 1 + categories.size();
            int choice = input.readMenuChoice("Select category [0-" + maxOption + "]: ", 0, maxOption);
            if (choice == 0) {
                return;
            }
            String categoryCode = choice == 1 ? null : categories.get(choice - 2).getCodePrefix();
            String heading = choice == 1
                    ? "CURRENT INVENTORY STATUS - ALL CATEGORIES"
                    : "CURRENT INVENTORY STATUS - " + categories.get(choice - 2).getCategoryName().toUpperCase();

            List<K2639217_Product> products = productService.listProducts(categoryCode, null, null, true);
            if (products == null || products.isEmpty()) {
                formatter.printEmpty("No active inventory products found for the selected category.");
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
                    String categoryName = p.getCategory() != null ? p.getCategory().getCategoryName() : "-";
                    rows.add(new String[]{
                            p.getProductCode(),
                            K2639217_CliFormatter.truncate(p.getProductName(), 28),
                            categoryName,
                            String.valueOf(p.getStockQuantity()),
                            String.valueOf(p.getLowStockThreshold()),
                            autoStatusLabel(p),
                            p.getManualStockStatusOverride() != null ? p.getManualStockStatusOverride() : "None",
                            p.computeEffectiveStockStatus()
                    });
                }
                formatter.printSectionHeader(heading + " (Page " + page + " of " + totalPages + ", Total: " + total + ")");
                formatter.printTable(
                        new String[]{"Code", "Product Name", "Category", "Qty", "Threshold", "Auto Status", "Override", "Effective"},
                        rows,
                        "No inventory records found.");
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
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load inventory due to a database error.");
        }
    }

    private void performStockIn() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("STOCK IN (enter 'b' to cancel)");
        try {
            K2639217_Product product = selectProductByCode();
            if (product == null) {
                return;
            }
            int quantity = input.readPositiveInt("Quantity to Add: ");
            String reason = input.readRequiredText("Mandatory Reason: ", 2, 255);

            out.println("Proposed Change: " + product.getStockQuantity() + " + " + quantity);
            if (!input.readConfirmation("Confirm Stock In?")) {
                formatter.printInfo("Stock In cancelled.");
                return;
            }
            if (inventoryService.stockIn(product.getProductCode(), quantity, reason)) {
                K2639217_Product updated = inventoryService.findProductByCode(product.getProductCode());
                printUpdatedStockSummary("Stock In completed.", updated);
            } else {
                formatter.printError("Stock In failed.");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Stock In cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to perform Stock In due to a database error.");
        }
    }

    private void performStockOut() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("STOCK OUT (enter 'b' to cancel)");
        try {
            K2639217_Product product = selectProductByCode();
            if (product == null) {
                return;
            }
            int quantity = input.readPositiveInt("Quantity to Deduct: ");
            String reason = input.readRequiredText("Mandatory Reason: ", 2, 255);

            out.println("Proposed Change: " + product.getStockQuantity() + " - " + quantity);
            if (!input.readConfirmation("Confirm Stock Out?")) {
                formatter.printInfo("Stock Out cancelled.");
                return;
            }
            if (inventoryService.stockOut(product.getProductCode(), quantity, reason)) {
                K2639217_Product updated = inventoryService.findProductByCode(product.getProductCode());
                printUpdatedStockSummary("Stock Out completed.", updated);
            } else {
                formatter.printError("Stock Out failed.");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Stock Out cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to perform Stock Out due to a database error.");
        }
    }

    private void performStockAdjustment() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("STOCK ADJUSTMENT (enter 'b' to cancel)");
        try {
            K2639217_Product product = selectProductByCode();
            if (product == null) {
                return;
            }
            int newQuantity = input.readInt("New Exact Stock Quantity (0 or more): ", 0, Integer.MAX_VALUE);
            String reason = input.readRequiredText("Mandatory Reason: ", 2, 255);

            out.println("Proposed Change: " + product.getStockQuantity() + " -> " + newQuantity);
            if (!input.readConfirmation("Confirm Stock Adjustment?")) {
                formatter.printInfo("Stock Adjustment cancelled.");
                return;
            }
            if (inventoryService.adjustStock(product.getProductCode(), newQuantity, reason)) {
                K2639217_Product updated = inventoryService.findProductByCode(product.getProductCode());
                printUpdatedStockSummary("Stock Adjustment completed.", updated);
            } else {
                formatter.printError("Stock Adjustment failed.");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Stock Adjustment cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to adjust stock due to a database error.");
        }
    }

    private void updateLowStockThreshold() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("UPDATE LOW STOCK THRESHOLD (enter 'b' to cancel)");
        try {
            K2639217_Product product = selectProductByCode();
            if (product == null) {
                return;
            }
            out.println("Current Threshold:   " + product.getLowStockThreshold());
            out.println("Current Auto Status: " + autoStatusLabel(product));
            int newThreshold = input.readInt("New Low Stock Threshold (0 or more): ", 0, Integer.MAX_VALUE);

            out.println("Proposed Threshold:  " + product.getLowStockThreshold() + " -> " + newThreshold);
            if (!input.readConfirmation("Confirm threshold update?")) {
                formatter.printInfo("Threshold update cancelled.");
                return;
            }
            if (inventoryService.updateThreshold(product.getProductCode(), newThreshold)) {
                K2639217_Product updated = inventoryService.findProductByCode(product.getProductCode());
                printUpdatedStockSummary("Low stock threshold updated.", updated);
            } else {
                formatter.printError("Failed to update threshold.");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Threshold update cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to update threshold due to a database error.");
        }
    }

    private void applyManualOverride() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("MANUAL STOCK STATUS OVERRIDE (restrictive only)");
        try {
            K2639217_Product product = selectProductByCode();
            if (product == null) {
                return;
            }
            out.println("Select Restrictive Override Status:");
            out.println("[1] Low Stock");
            out.println("[2] Out of Stock");
            out.println("[0] Cancel");
            int choice = input.readMenuChoice("Select override [0-2]: ", 0, 2);
            if (choice == 0) {
                formatter.printInfo("Override cancelled.");
                return;
            }
            String overrideStatus = (choice == 1) ? "Low Stock" : "Out of Stock";
            if (!input.readConfirmation("Apply restrictive override '" + overrideStatus + "'?")) {
                formatter.printInfo("Override cancelled.");
                return;
            }
            if (inventoryService.setManualStockStatusOverride(product.getProductCode(), overrideStatus)) {
                K2639217_Product updated = inventoryService.findProductByCode(product.getProductCode());
                printUpdatedStockSummary("Manual stock status override applied.", updated);
            } else {
                formatter.printError("Could not apply manual override.");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Override cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to apply override due to a database error.");
        }
    }

    private void resetManualOverride() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("RESET STOCK STATUS OVERRIDE");
        try {
            K2639217_Product product = selectProductByCode();
            if (product == null) {
                return;
            }
            if (product.getManualStockStatusOverride() == null) {
                formatter.printInfo("No manual override is currently set on " + product.getProductCode() + ".");
                return;
            }
            if (!input.readConfirmation("Reset manual override and restore automatic status?")) {
                formatter.printInfo("Reset cancelled.");
                return;
            }
            if (inventoryService.resetStockStatus(product.getProductCode())) {
                K2639217_Product updated = inventoryService.findProductByCode(product.getProductCode());
                printUpdatedStockSummary("Manual stock status override reset.", updated);
            } else {
                formatter.printError("Could not reset manual override.");
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Reset cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to reset override due to a database error.");
        }
    }

    /**
     * Read-only Stock Movement History with combined filters and pagination.
     * Also invoked directly from Administrator Menu option [6].
     */
    public void viewStockMovementHistory() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        try {
            List<K2639217_StockMovement> movements = queryFilteredMovements();
            if (movements == null || movements.isEmpty()) {
                formatter.printEmpty("No stock movement records found.");
                return;
            }
            int total = movements.size();
            int totalPages = (int) Math.ceil((double) total / PAGE_SIZE);
            int page = 1;
            while (true) {
                int from = (page - 1) * PAGE_SIZE;
                int to = Math.min(from + PAGE_SIZE, total);
                List<String[]> rows = new ArrayList<>();
                for (int i = from; i < to; i++) {
                    K2639217_StockMovement m = movements.get(i);
                    String prodLabel = m.getProductCode() != null ? m.getProductCode() : "#" + m.getProductId();
                    String changeStr = m.getQuantityChange() >= 0
                            ? "+" + m.getQuantityChange()
                            : String.valueOf(m.getQuantityChange());
                    rows.add(new String[]{
                            String.valueOf(m.getMovementId()),
                            prodLabel,
                            m.getMovementType() != null ? m.getMovementType().name() : "-",
                            String.valueOf(m.getPreviousQuantity()),
                            changeStr,
                            String.valueOf(m.getNewQuantity()),
                            K2639217_CliFormatter.truncate(m.getReason(), 24),
                            m.getOrderReference() != null ? m.getOrderReference() : "-",
                            m.getAdministrator() != null ? m.getAdministrator() : "-",
                            formatter.formatDateTime(m.getTimestamp())
                    });
                }
                formatter.printSectionHeader(
                        "STOCK MOVEMENT HISTORY (Page " + page + " of " + totalPages + ", Total: " + total + ")");
                formatter.printTable(
                        new String[]{"ID", "Product", "Type", "Prev", "Change", "New", "Reason", "Order", "User", "Timestamp"},
                        rows,
                        "No stock movements found.");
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
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Movement history cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load stock movement history due to a database error.");
        }
    }

    private void exportStockHistoryCsv() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        formatter.printSectionHeader("EXPORT STOCK MOVEMENT HISTORY (UTF-8 CSV)");
        try {
            List<K2639217_StockMovement> movements = queryFilteredMovements();
            if (movements == null || movements.isEmpty()) {
                formatter.printEmpty("No stock movements match your filters; nothing to export.");
                return;
            }
            String pathStr = input.readRequiredText(
                    "Destination CSV file path (e.g. freshmart_stock_movements.csv): ", 1, 260);
            Path target;
            try {
                target = Paths.get(pathStr).toAbsolutePath().normalize();
            } catch (InvalidPathException ex) {
                formatter.printError("Invalid file path.");
                return;
            }
            if (Files.exists(target) && Files.isDirectory(target)) {
                formatter.printError("Destination path is a directory. Please specify a file path.");
                return;
            }
            if (Files.exists(target) && !input.readConfirmation("File already exists. Overwrite?")) {
                formatter.printInfo("CSV export cancelled.");
                return;
            }

            exportMovementsToCsv(movements, target);
            formatter.printSuccess("Exported " + movements.size() + " movements to: " + target);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("CSV export cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (IOException ex) {
            formatter.printError("CSV export failed: " + ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load stock movements due to a database error.");
        }
    }

    /**
     * Exports stock movements to a UTF-8 CSV file with RFC 4180 quoting and
     * spreadsheet formula-injection neutralization for text columns.
     */
    public static void exportMovementsToCsv(List<K2639217_StockMovement> movements, Path target) throws IOException {
        Path parent = target.getParent();
        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent);
        }
        String[] headers = {
                "Movement ID", "Product Code", "Product Name", "Movement Type",
                "Previous Qty", "Quantity Change", "New Qty", "Reason",
                "Order Reference", "Responsible User", "Timestamp"
        };
        try (BufferedWriter writer = Files.newBufferedWriter(target, StandardCharsets.UTF_8)) {
            for (int i = 0; i < headers.length; i++) {
                if (i > 0) writer.write(',');
                writer.write(escapeCsvText(headers[i]));
            }
            writer.newLine();

            for (K2639217_StockMovement m : movements) {
                String[] cells = {
                        String.valueOf(m.getMovementId()),
                        m.getProductCode() != null ? m.getProductCode() : "#" + m.getProductId(),
                        m.getProductName() != null ? m.getProductName() : "",
                        m.getMovementType() != null ? m.getMovementType().name() : "",
                        String.valueOf(m.getPreviousQuantity()),
                        String.valueOf(m.getQuantityChange()),
                        String.valueOf(m.getNewQuantity()),
                        m.getReason() != null ? m.getReason() : "",
                        m.getOrderReference() != null ? m.getOrderReference() : "",
                        m.getAdministrator() != null ? m.getAdministrator() : "",
                        m.getTimestamp() != null ? m.getTimestamp().toString() : ""
                };
                for (int c = 0; c < cells.length; c++) {
                    if (c > 0) writer.write(',');
                    boolean isNumericCol = (c == 0 || c == 4 || c == 5 || c == 6);
                    writer.write(isNumericCol ? escapeCsvRaw(cells[c]) : escapeCsvText(cells[c]));
                }
                writer.newLine();
            }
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
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private List<K2639217_StockMovement> queryFilteredMovements() throws SQLException {
        formatter.printSectionHeader("MOVEMENT HISTORY FILTERS (leave blank for all, 'b' to back)");
        long productId = 0L;
        String codeRaw = input.readOptionalText("Product Code (blank = all): ", 20);
        if (!codeRaw.isEmpty()) {
            K2639217_Product p = inventoryService.findProductByCode(codeRaw.toUpperCase());
            if (p == null) {
                formatter.printWarning("Product code not found: " + codeRaw + ". Returning empty results.");
                return new ArrayList<>();
            }
            productId = p.getProductId();
        }
        String movementType = selectOptionalMovementType();
        LocalDate fromDate;
        LocalDate toDate;
        while (true) {
            fromDate = readOptionalDate("Date From (YYYY-MM-DD, blank = all): ");
            toDate = readOptionalDate("Date To (YYYY-MM-DD, blank = all): ");
            if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                formatter.printError("Start date (" + fromDate + ") must not be after end date (" + toDate + "). Please re-enter.");
                continue;
            }
            break;
        }

        LocalDateTime fromTs = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toTs = toDate != null ? toDate.atTime(LocalTime.MAX) : null;
        return inventoryService.getMovementHistory(productId, null, movementType, fromTs, toTs);
    }

    private String selectOptionalMovementType() {
        K2639217_StockMovement.MovementType[] types = K2639217_StockMovement.MovementType.values();
        out.println("Movement Type ([0] All):");
        for (int i = 0; i < types.length; i++) {
            out.println("[" + (i + 1) + "] " + types[i].name());
        }
        int choice = input.readMenuChoice("Select type [0-" + types.length + "]: ", 0, types.length);
        return choice == 0 ? null : types[choice - 1].name();
    }

    private LocalDate readOptionalDate(String prompt) {
        while (true) {
            String raw = input.readOptionalText(prompt, 20);
            if (raw.isEmpty()) {
                return null;
            }
            try {
                return LocalDate.parse(raw);
            } catch (DateTimeParseException ex) {
                formatter.printError("Invalid date format. Please use YYYY-MM-DD.");
            }
        }
    }

    private K2639217_Product selectProductByCode() throws SQLException {
        String code = input.readRequiredText("Enter Product Code (e.g. VEG0001, or 'b' to back): ", 3, 20).toUpperCase();
        K2639217_Product product = inventoryService.findProductByCode(code);
        if (product == null) {
            formatter.printError("Product not found: " + code);
            return null;
        }
        out.println("Product:          " + product.getProductCode() + " - " + product.getProductName());
        out.println("Current Stock:    " + product.getStockQuantity() + " " + product.getUnitOfMeasure());
        out.println("Auto Status:      " + autoStatusLabel(product));
        out.println("Manual Override:  " + (product.getManualStockStatusOverride() != null
                ? product.getManualStockStatusOverride() : "None"));
        out.println("Effective Status: " + product.computeEffectiveStockStatus());
        return product;
    }

    private void printUpdatedStockSummary(String message, K2639217_Product updated) {
        formatter.printSuccess(message);
        if (updated != null) {
            out.println("Updated Stock:    " + updated.getStockQuantity() + " " + updated.getUnitOfMeasure());
            out.println("Auto Status:      " + autoStatusLabel(updated));
            out.println("Manual Override:  " + (updated.getManualStockStatusOverride() != null
                    ? updated.getManualStockStatusOverride() : "None"));
            out.println("Effective Status: " + updated.computeEffectiveStockStatus());
        }
    }

    private static String autoStatusLabel(K2639217_Product p) {
        if (p.getStockQuantity() <= 0) {
            return "Out of Stock";
        }
        return p.getStockQuantity() <= p.getLowStockThreshold() ? "Low Stock" : "In Stock";
    }
}
