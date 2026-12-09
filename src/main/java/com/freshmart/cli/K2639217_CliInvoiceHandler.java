package com.freshmart.cli;

import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M10 Invoice Viewing and PDF Export.
 * Reuses K2639217_InvoiceService without opening Swing previews or graphical print dialogs.
 */
public class K2639217_CliInvoiceHandler {

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_InvoiceService invoiceService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliInvoiceHandler(K2639217_CliInput input,
                                      K2639217_CliFormatter formatter,
                                      PrintStream out,
                                      K2639217_InvoiceService invoiceService,
                                      K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.invoiceService = Objects.requireNonNull(invoiceService, "InvoiceService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Prompts for an Invoice Number (INV-...) or Order Number (ORD-...) and displays it if authorized. */
    public void lookupAndManageInvoice() {
        if (sessionManager.isGuest() || sessionManager.getUserId() <= 0) {
            formatter.printError("Authentication is required to view invoices.");
            return;
        }
        formatter.printSectionHeader("VIEW INVOICE (enter 'b' to back)");
        try {
            String ref = input.readRequiredText(
                    "Enter Invoice Number (INV-...) or Order Number (ORD-...): ", 3, 40).trim();
            K2639217_Invoice invoice = resolveInvoice(ref);
            if (invoice == null) {
                formatter.printError("Invoice not found for reference: " + ref);
                return;
            }
            manageInvoice(invoice);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Invoice lookup cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to retrieve invoice due to a database error.");
        }
    }

    private K2639217_Invoice resolveInvoice(String ref) throws SQLException {
        if (ref.toUpperCase().startsWith("ORD-")) {
            return invoiceService.getInvoiceByOrderCode(ref);
        }
        K2639217_Invoice byNum = invoiceService.getInvoiceByNumber(ref);
        if (byNum != null) {
            return byNum;
        }
        return invoiceService.getInvoiceByOrderCode(ref);
    }

    /** Displays an authorized invoice and provides PDF export without graphical print dialogs. */
    public void manageInvoice(K2639217_Invoice invoice) {
        if (invoice == null) {
            formatter.printError("Invoice is unavailable.");
            return;
        }
        displayInvoice(invoice);
        while (true) {
            out.println("[1] Export Invoice as PDF  [2] Re-display Invoice  [0] Back");
            int choice = input.readMenuChoice("Select an option [0-2]: ", 0, 2);
            switch (choice) {
                case 1:
                    exportInvoicePdf(invoice);
                    break;
                case 2:
                    displayInvoice(invoice);
                    break;
                case 0:
                    return;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
    }

    /** Renders full immutable invoice snapshot to the terminal. */
    public void displayInvoice(K2639217_Invoice inv) {
        out.println();
        out.println("========================================");
        out.println("  FRESHMART GROCERY DELIVERY SYSTEM");
        out.println("               INVOICE");
        out.println("========================================");
        out.println("Invoice Number:   " + safe(inv.getInvoiceNumber()));
        out.println("Order Number:     " + safe(inv.getOrderCode()));
        out.println("Issue Date:       " + formatter.formatDateTime(inv.getIssueTimestamp()));
        out.println("----------------------------------------");
        out.println("Customer ID:      " + inv.getCustomerId());
        out.println("Customer Name:    " + safe(inv.getCustomerName()));
        out.println("NIC:              " + safe(inv.getCustomerNic()));
        out.println("Contact Number:   " + safe(inv.getCustomerContact()));
        out.println("Email Address:    " + safe(inv.getCustomerEmail()));
        out.println("Delivery Address: " + safe(inv.getDeliveryAddress()));
        out.println("Delivery Date:    " + formatter.formatDate(inv.getDeliveryDate()));
        out.println("Delivery Slot:    " + safe(inv.getDeliverySlotName()));
        out.println("----------------------------------------");

        List<String[]> itemRows = new ArrayList<>();
        for (K2639217_OrderItem item : inv.getItems()) {
            itemRows.add(new String[]{
                    item.getProductCode() != null ? item.getProductCode() : "#" + item.getProductId(),
                    truncate(item.getProductName(), 24),
                    safe(item.getCategoryName()),
                    formatter.formatCurrency(item.getUnitPrice()),
                    String.valueOf(item.getQuantity()),
                    formatter.formatCurrency(item.getSubtotal())
            });
        }
        formatter.printTable(
                new String[]{"Product", "Name", "Category", "Unit Price", "Qty", "Line Total"},
                itemRows,
                "No line items recorded.");

        if (!inv.getCategorySummaries().isEmpty()) {
            List<String[]> catRows = new ArrayList<>();
            for (K2639217_OrderCategorySummary s : inv.getCategorySummaries()) {
                catRows.add(new String[]{
                        safe(s.getCategoryName()),
                        formatter.formatCurrency(s.getSubtotal()),
                        "-" + formatter.formatCurrency(s.getDiscount()),
                        formatter.formatCurrency(s.getDeliveryFee()),
                        formatter.formatCurrency(s.getTaxAmount()),
                        formatter.formatCurrency(s.getPayableAmount())
                });
            }
            formatter.printTable(
                    new String[]{"Category", "Subtotal", "Discount", "Delivery", "Tax", "Payable"},
                    catRows,
                    "No category breakdown.");
        }

        out.println("Product Subtotal:   " + formatter.formatCurrency(inv.getTotalProductValue()));
        out.println("Category Discounts: -" + formatter.formatCurrency(inv.getTotalDiscount()));
        out.println("Delivery Fees:      " + formatter.formatCurrency(inv.getTotalDeliveryFee()));
        out.println("Tax:                " + formatter.formatCurrency(inv.getTotalTax()));
        out.println("Final Payable:      " + formatter.formatCurrency(inv.getFinalAmount()));
        out.println("----------------------------------------");
        out.println("Order Status:       " + formatter.formatOrderStatus(inv.getOrderStatus()));
        out.println("Payment Method:     " + safe(inv.getPaymentMethod()));
        out.println("Payment Status:     " + formatter.formatPaymentStatus(inv.getPaymentStatus()));
        out.println("Outstanding Amount: " + formatter.formatCurrency(inv.getOutstandingAmount()));
        out.println("========================================");
    }

    /** Exports the authorized invoice to a user-specified PDF file path. */
    public void exportInvoicePdf(K2639217_Invoice invoice) {
        formatter.printSectionHeader("EXPORT INVOICE AS PDF (enter 'b' to cancel)");
        try {
            String defaultName = (invoice.getInvoiceNumber() != null ? invoice.getInvoiceNumber() : "invoice") + ".pdf";
            String pathStr = input.readRequiredText(
                    "Destination PDF path (e.g. " + defaultName + "): ", 1, 260);
            Path target;
            try {
                target = Paths.get(pathStr).toAbsolutePath().normalize();
            } catch (InvalidPathException ex) {
                formatter.printError("Invalid file path.");
                return;
            }
            if (Files.exists(target) && Files.isDirectory(target)) {
                formatter.printError("Destination path is a directory. Please specify a .pdf file path.");
                return;
            }
            if (Files.exists(target) && !input.readConfirmation("File already exists. Overwrite?")) {
                formatter.printInfo("PDF export cancelled.");
                return;
            }
            Path parent = target.getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            invoiceService.exportInvoiceToPdf(invoice, target.toFile());
            formatter.printSuccess("Invoice PDF saved to: " + target);
            formatter.printInfo("To print this invoice, open the exported PDF in an external PDF reader.");
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("PDF export cancelled.");
        } catch (SecurityException | IllegalArgumentException ex) {
            formatter.printError(ex.getMessage());
        } catch (IOException ex) {
            formatter.printError("PDF export failed: " + ex.getMessage());
        }
    }

    private static String safe(String text) {
        return text == null || text.isBlank() ? "-" : text;
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "-";
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 3) + "...";
    }
}
