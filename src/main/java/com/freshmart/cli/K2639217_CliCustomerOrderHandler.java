package com.freshmart.cli;

import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCancellation;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_OrderStatusHistory;
import com.freshmart.model.K2639217_Payment;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M11 Customer Order History and Cancellation.
 * Also provides shared order detail, status history, and cancellation input helpers
 * reused by K2639217_CliAdminOrderHandler.
 */
public class K2639217_CliCustomerOrderHandler {

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_OrderService orderService;
    private final K2639217_InvoiceService invoiceService;
    private final K2639217_CliInvoiceHandler invoiceHandler;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliCustomerOrderHandler(K2639217_CliInput input,
                                            K2639217_CliFormatter formatter,
                                            PrintStream out,
                                            K2639217_OrderService orderService,
                                            K2639217_InvoiceService invoiceService,
                                            K2639217_CliInvoiceHandler invoiceHandler,
                                            K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.orderService = Objects.requireNonNull(orderService, "OrderService must not be null.");
        this.invoiceService = Objects.requireNonNull(invoiceService, "InvoiceService must not be null.");
        this.invoiceHandler = Objects.requireNonNull(invoiceHandler, "CliInvoiceHandler must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Iterative Customer My Orders menu restricted to authenticated customers. */
    public void runMenu() {
        if (!sessionManager.isCustomer()) {
            formatter.printError("Authenticated customer access is required to view orders.");
            return;
        }
        while (sessionManager.isCustomer()) {
            out.println();
            out.println("========================================");
            out.println("              MY ORDERS");
            out.println("========================================");
            out.println("[1] View All Orders");
            out.println("[2] Search Orders");
            out.println("[3] Filter Orders");
            out.println("[4] View Order Details");
            out.println("[5] Cancel Order");
            out.println("[6] View Invoice");
            out.println("[7] Export Invoice as PDF");
            out.println("[0] Back");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-7]: ", 0, 7);
            switch (choice) {
                case 1:
                    browseOrders(null, null, null, null);
                    break;
                case 2:
                    searchOrders();
                    break;
                case 3:
                    filterOrders();
                    break;
                case 4:
                    viewOrderDetails();
                    break;
                case 5:
                    cancelOwnOrder();
                    break;
                case 6:
                    viewOrderInvoice(false);
                    break;
                case 7:
                    viewOrderInvoice(true);
                    break;
                case 0:
                    return;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
    }

    private void searchOrders() {
        formatter.printSectionHeader("SEARCH MY ORDERS (enter 'b' to back)");
        try {
            String term = input.readRequiredText("Enter Order Number (e.g. ORD-...): ", 2, 40);
            browseOrders(term, null, null, null);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Search cancelled.");
        }
    }

    private void filterOrders() {
        formatter.printSectionHeader("FILTER MY ORDERS (leave blank for any, 'b' to back)");
        try {
            String term = input.readOptionalText("Order Number (blank = all): ", 40);
            K2639217_OrderStatus status = selectOptionalOrderStatus(input, out);
            LocalDate fromDate = readOptionalDate(input, formatter, "Order Date From (YYYY-MM-DD, blank = all): ");
            LocalDate toDate = readOptionalDate(input, formatter, "Order Date To (YYYY-MM-DD, blank = all): ");
            if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                formatter.printError("From date cannot be after To date.");
                return;
            }
            browseOrders(term.isBlank() ? null : term, status, fromDate, toDate);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Filter cancelled.");
        }
    }

    private void browseOrders(String searchTerm, K2639217_OrderStatus status,
                              LocalDate fromDate, LocalDate toDate) {
        int page = 1;
        while (sessionManager.isCustomer()) {
            try {
                K2639217_OrderRepository.OrderPage result = orderService.getCustomerOrders(
                        searchTerm, status, fromDate, toDate, page);
                page = result.getCurrentPage();

                formatter.printSectionHeader(
                        "MY ORDER HISTORY (Page " + result.getCurrentPage()
                                + " of " + result.getTotalPages()
                                + ", Total: " + result.getTotalItems() + ")");
                List<String[]> rows = new ArrayList<>();
                for (K2639217_Order o : result.getItems()) {
                    rows.add(new String[]{
                            o.getOrderCode(),
                            formatter.formatDate(o.getOrderDate()),
                            formatter.formatDate(o.getDeliveryDate()),
                            o.getDeliverySlotName() != null
                            ? K2639217_DeliveryTimeSlot.formatSlotLabel(o.getDeliverySlotName()) : "-",
                            formatter.formatOrderStatus(o.getStatus()),
                            formatter.formatPaymentStatus(o.getPaymentStatus()),
                            formatter.formatCurrency(o.getFinalPayable())
                    });
                }
                formatter.printTable(
                        new String[]{"Order No", "Order Date", "Delivery Date", "Slot", "Order Status", "Payment", "Final Payable"},
                        rows,
                        "No orders found.");
                if (result.getTotalPages() <= 1) {
                    return;
                }
                out.println("[1] Next Page  [2] Previous Page  [0] Done");
                int nav = input.readMenuChoice("Select an option [0-2]: ", 0, 2);
                if (nav == 1) {
                    if (page < result.getTotalPages()) page++;
                    else formatter.printInfo("Already on the last page.");
                } else if (nav == 2) {
                    if (page > 1) page--;
                    else formatter.printInfo("Already on the first page.");
                } else {
                    return;
                }
            } catch (SecurityException ex) {
                formatter.printError(ex.getMessage());
                return;
            } catch (SQLException ex) {
                formatter.printError("Unable to load order history due to a database error.");
                return;
            }
        }
    }

    private void viewOrderDetails() {
        formatter.printSectionHeader("VIEW ORDER DETAILS (enter 'b' to back)");
        try {
            K2639217_Order order = findOwnOrderByCode();
            if (order == null) {
                return;
            }
            displayOrderDetails(formatter, out, order);
            displayStatusHistory(formatter, out, order);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load order details due to a database error.");
        }
    }

    private void cancelOwnOrder() {
        formatter.printSectionHeader("CANCEL ORDER (enter 'b' to back)");
        try {
            K2639217_Order order = findOwnOrderByCode();
            if (order == null) {
                return;
            }
            displayOrderDetails(formatter, out, order);
            promptAndExecuteCancellation(input, formatter, out, orderService, order, false);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Cancellation withdrawn.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to cancel order due to a database error.");
        }
    }

    private void viewOrderInvoice(boolean exportDirect) {
        formatter.printSectionHeader(exportDirect ? "EXPORT ORDER INVOICE PDF" : "VIEW ORDER INVOICE");
        try {
            String code = input.readRequiredText("Enter Order Number (ORD-...) or Invoice Number (INV-...): ", 3, 40);
            K2639217_Invoice invoice = code.toUpperCase().startsWith("INV-")
                    ? invoiceService.getInvoiceByNumber(code)
                    : invoiceService.getInvoiceByOrderCode(code);
            if (invoice == null) {
                formatter.printError("Invoice not found for: " + code);
                return;
            }
            if (exportDirect) {
                invoiceHandler.exportInvoicePdf(invoice);
            } else {
                invoiceHandler.manageInvoice(invoice);
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load invoice due to a database error.");
        }
    }

    private K2639217_Order findOwnOrderByCode() throws SQLException {
        String code = input.readRequiredText("Enter Order Number (e.g. ORD-...): ", 3, 40).trim();
        K2639217_OrderRepository.OrderPage page = orderService.getCustomerOrders(code, null, null, null, 1);
        for (K2639217_Order candidate : page.getItems()) {
            if (candidate.getOrderCode() != null && candidate.getOrderCode().equalsIgnoreCase(code)) {
                return orderService.getOrderById(candidate.getOrderId());
            }
        }
        formatter.printError("Order not found in your account: " + code);
        return null;
    }

    /** Shared immutable order snapshot presenter for Customer and Administrator handlers. */
    static void displayOrderDetails(K2639217_CliFormatter formatter, PrintStream out, K2639217_Order o) {
        formatter.printSectionHeader("ORDER DETAILS - " + o.getOrderCode());
        out.println("Order Date:       " + formatter.formatDate(o.getOrderDate()));
        out.println("Customer:         " + o.getCustomerName() + " (ID: " + o.getCustomerId()
                + ", NIC: " + o.getCustomerNic() + ")");
        out.println("Customer Email:   " + o.getCustomerEmail());
        out.println("Delivery Address: " + o.getDeliveryAddress());
        out.println("Delivery Contact: " + o.getCustomerContact());
        out.println("Delivery Date:    " + formatter.formatDate(o.getDeliveryDate())
                + " | Slot: " + K2639217_DeliveryTimeSlot.formatSlotLabel(o.getDeliverySlotName()));
        out.println("Delivery Notes:   " + (o.getInstructions() != null && !o.getInstructions().isBlank()
                ? o.getInstructions() : "-"));
        out.println("Order Status:     " + formatter.formatOrderStatus(o.getStatus()));
        out.println("Payment Method:   " + (o.getPaymentMethod() != null ? o.getPaymentMethod() : "COD"));
        out.println("Payment Status:   " + formatter.formatPaymentStatus(o.getPaymentStatus()));
        out.println("Outstanding:      " + formatter.formatCurrency(o.getOutstandingAmount()));

        List<String[]> itemRows = new ArrayList<>();
        for (K2639217_OrderItem item : o.getItems()) {
            itemRows.add(new String[]{
                    item.getProductCode(),
                    item.getProductName(),
                    item.getCategoryName(),
                    formatter.formatCurrency(item.getUnitPrice()),
                    String.valueOf(item.getQuantity()),
                    formatter.formatCurrency(item.getSubtotal())
            });
        }
        formatter.printTable(
                new String[]{"Code", "Product", "Category", "Unit Price", "Qty", "Line Total"},
                itemRows, "No order items.");

        List<String[]> catRows = new ArrayList<>();
        for (K2639217_OrderCategorySummary s : o.getCategorySummaries()) {
            catRows.add(new String[]{
                    s.getCategoryName(),
                    formatter.formatCurrency(s.getSubtotal()),
                    "-" + formatter.formatCurrency(s.getDiscount()),
                    formatter.formatCurrency(s.getDeliveryFee()),
                    formatter.formatCurrency(s.getTaxAmount()),
                    formatter.formatCurrency(s.getPayableAmount())
            });
        }
        formatter.printTable(
                new String[]{"Category", "Subtotal", "Discount", "Delivery", "Tax", "Payable"},
                catRows, "No category summaries.");

        out.println("Product Subtotal: " + formatter.formatCurrency(o.getTotalProductValue()));
        out.println("Total Discount:   -" + formatter.formatCurrency(o.getTotalDiscount()));
        out.println("Delivery Fees:    " + formatter.formatCurrency(o.getTotalDeliveryFee()));
        out.println("Total Tax:        " + formatter.formatCurrency(o.getTotalTax()));
        out.println("Final Payable:    " + formatter.formatCurrency(o.getFinalPayable()));

        K2639217_Payment p = o.getPayment();
        if (p != null) {
            out.println("Payment Record:   " + formatter.formatCurrency(p.getAmount())
                    + " (" + p.getMethod() + ") paid at " + formatter.formatDateTime(p.getPaidAt())
                    + " confirmed by " + p.getConfirmedBy());
        }
        K2639217_OrderCancellation c = o.getCancellation();
        if (c != null) {
            out.println("Cancellation:     " + c.getReasonCode().getDisplayName()
                    + " | Stock Restored: " + (c.isStockRestored() ? "Yes" : "No")
                    + " | By: " + c.getResponsibleUser()
                    + " at " + formatter.formatDateTime(c.getCreatedAt()));
            if (c.getNotes() != null && !c.getNotes().isBlank()) {
                out.println("Cancel Notes:     " + c.getNotes());
            }
        }
        out.println("----------------------------------------");
    }

    /** Shared chronological status history presenter. */
    static void displayStatusHistory(K2639217_CliFormatter formatter, PrintStream out, K2639217_Order o) {
        formatter.printSectionHeader("ORDER STATUS HISTORY - " + o.getOrderCode());
        List<String[]> rows = new ArrayList<>();
        for (K2639217_OrderStatusHistory h : o.getStatusHistories()) {
            rows.add(new String[]{
                    h.getFromStatus() != null ? formatter.formatOrderStatus(h.getFromStatus()) : "-",
                    formatter.formatOrderStatus(h.getToStatus()),
                    h.getChangedBy() != null ? h.getChangedBy() : "-",
                    formatter.formatDateTime(h.getCreatedAt()),
                    h.getNotes() != null && !h.getNotes().isBlank() ? h.getNotes() : "-"
            });
        }
        formatter.printTable(
                new String[]{"Previous Status", "New Status", "Responsible User", "Date & Time", "Notes"},
                rows,
                "No status history recorded.");
    }

    /** Shared cancellation workflow for Customer and Administrator handlers. */
    static void promptAndExecuteCancellation(K2639217_CliInput input,
                                             K2639217_CliFormatter formatter,
                                             PrintStream out,
                                             K2639217_OrderService orderService,
                                             K2639217_Order order,
                                             boolean isAdmin) throws SQLException {
        if (!orderService.isOrderCancellable(order.getStatus())) {
            formatter.printError("Order " + order.getOrderCode() + " cannot be cancelled in status: "
                    + formatter.formatOrderStatus(order.getStatus()));
            return;
        }
        List<K2639217_CancellationReason> reasons = new ArrayList<>();
        for (K2639217_CancellationReason r : K2639217_CancellationReason.values()) {
            if (isAdmin || !r.isAdminOnly()) {
                reasons.add(r);
            }
        }
        out.println("Select Cancellation Reason:");
        for (int i = 0; i < reasons.size(); i++) {
            out.println("[" + (i + 1) + "] " + reasons.get(i).getDisplayName());
        }
        out.println("[0] Withdraw Cancellation");
        int choice = input.readMenuChoice("Select reason [0-" + reasons.size() + "]: ", 0, reasons.size());
        if (choice == 0) {
            formatter.printInfo("Cancellation withdrawn.");
            return;
        }
        K2639217_CancellationReason selected = reasons.get(choice - 1);
        String notes;
        if (selected == K2639217_CancellationReason.OTHER || isAdmin) {
            notes = input.readRequiredText("Mandatory Cancellation Notes: ", 3, 500);
        } else {
            notes = input.readOptionalText("Optional Cancellation Notes: ", 500);
        }

        formatter.printSectionHeader("CANCELLATION REVIEW");
        out.println("Order Number: " + order.getOrderCode());
        out.println("Reason:       " + selected.getDisplayName());
        out.println("Notes:        " + (notes.isBlank() ? "-" : notes));
        out.println("----------------------------------------");
        if (!input.readConfirmation("Confirm order cancellation? Ordered stock will be restored.")) {
            formatter.printInfo("Cancellation withdrawn.");
            return;
        }

        K2639217_Order cancelled = orderService.cancelOrder(order.getOrderId(), selected, notes);
        formatter.printSuccess("Order " + cancelled.getOrderCode() + " cancelled ("
                + formatter.formatOrderStatus(cancelled.getStatus()) + ").");
    }

    static K2639217_OrderStatus selectOptionalOrderStatus(K2639217_CliInput input, PrintStream out) {
        K2639217_OrderStatus[] statuses = K2639217_OrderStatus.values();
        out.println("Order Status ([0] All):");
        for (int i = 0; i < statuses.length; i++) {
            out.println("[" + (i + 1) + "] " + statuses[i].getDisplayName());
        }
        int idx = input.readMenuChoice("Select status [0-" + statuses.length + "]: ", 0, statuses.length);
        return idx == 0 ? null : statuses[idx - 1];
    }

    static LocalDate readOptionalDate(K2639217_CliInput input, K2639217_CliFormatter formatter, String prompt) {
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
}
