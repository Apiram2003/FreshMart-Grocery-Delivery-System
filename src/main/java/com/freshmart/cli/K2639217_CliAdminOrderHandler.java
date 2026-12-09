package com.freshmart.cli;

import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.service.K2639217_InvoiceService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M12 Administrator Order Management,
 * Status Progression, Cancellation, and COD Payment Confirmation.
 */
public class K2639217_CliAdminOrderHandler {

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_OrderService orderService;
    private final K2639217_InvoiceService invoiceService;
    private final K2639217_CliInvoiceHandler invoiceHandler;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliAdminOrderHandler(K2639217_CliInput input,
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

    /** Iterative Administrator Order Management menu. */
    public void runMenu() {
        if (!sessionManager.isAdministrator()) {
            formatter.printError("Administrator authorization is required.");
            return;
        }
        while (sessionManager.isAdministrator()) {
            out.println();
            out.println("========================================");
            out.println("          ORDER MANAGEMENT");
            out.println("========================================");
            out.println("[1] View All Orders");
            out.println("[2] Search Orders");
            out.println("[3] Filter Orders");
            out.println("[4] View Order Details");
            out.println("[5] Update Order Status");
            out.println("[6] Confirm COD Payment & Delivery");
            out.println("[7] Cancel Order");
            out.println("[8] View Status History");
            out.println("[9] View / Export Invoice");
            out.println("[0] Back");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-9]: ", 0, 9);
            switch (choice) {
                case 1:
                    browseOrders(null, null, null, null, null, null);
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
                    updateOrderStatus();
                    break;
                case 6:
                    confirmCodPaymentAndDelivery();
                    break;
                case 7:
                    cancelOrder();
                    break;
                case 8:
                    viewStatusHistory();
                    break;
                case 9:
                    viewOrExportInvoice();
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
        formatter.printSectionHeader("SEARCH ORDERS (enter 'b' to back)");
        try {
            String term = input.readRequiredText("Order Number, Customer Name, or Customer ID: ", 1, 100);
            browseOrders(term, null, null, null, null, null);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Search cancelled.");
        }
    }

    private void filterOrders() {
        formatter.printSectionHeader("FILTER ORDERS (leave blank for any, 'b' to back)");
        try {
            String term = input.readOptionalText("Order No / Customer Name / ID (blank = all): ", 100);
            K2639217_OrderStatus status = K2639217_CliCustomerOrderHandler.selectOptionalOrderStatus(input, out);
            K2639217_PaymentStatus paymentStatus = selectOptionalPaymentStatus();
            LocalDate deliveryDate = K2639217_CliCustomerOrderHandler.readOptionalDate(
                    input, formatter, "Delivery Date (YYYY-MM-DD, blank = all): ");
            LocalDate fromDate = K2639217_CliCustomerOrderHandler.readOptionalDate(
                    input, formatter, "Order Date From (YYYY-MM-DD, blank = all): ");
            LocalDate toDate = K2639217_CliCustomerOrderHandler.readOptionalDate(
                    input, formatter, "Order Date To (YYYY-MM-DD, blank = all): ");
            if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                formatter.printError("Order From date cannot be after Order To date.");
                return;
            }
            browseOrders(term.isBlank() ? null : term, status, paymentStatus, deliveryDate, fromDate, toDate);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Filter cancelled.");
        }
    }

    private void browseOrders(String searchTerm, K2639217_OrderStatus status,
                              K2639217_PaymentStatus paymentStatus, LocalDate deliveryDate,
                              LocalDate fromDate, LocalDate toDate) {
        int page = 1;
        while (sessionManager.isAdministrator()) {
            try {
                K2639217_OrderRepository.OrderPage result = orderService.getAdminOrders(
                        searchTerm, status, paymentStatus, deliveryDate, fromDate, toDate, page);
                page = result.getCurrentPage();

                LocalDate today = LocalDate.now(K2639217_OrderService.BUSINESS_ZONE);
                LocalTime nowTime = LocalTime.now(K2639217_OrderService.BUSINESS_ZONE);

                formatter.printSectionHeader(
                        "SYSTEM ORDERS (Page " + result.getCurrentPage()
                                + " of " + result.getTotalPages()
                                + ", Total: " + result.getTotalItems() + ")");
                List<String[]> rows = new ArrayList<>();
                for (K2639217_Order o : result.getItems()) {
                    rows.add(new String[]{
                            o.getOrderCode(),
                            truncate(o.getCustomerName(), 22),
                            formatter.formatDate(o.getDeliveryDate()),
                            o.getDeliverySlotName() != null ? o.getDeliverySlotName() : "-",
                            formatter.formatOrderStatus(o.getStatus()),
                            formatter.formatPaymentStatus(o.getPaymentStatus()),
                            formatter.formatCurrency(o.getFinalPayable()),
                            o.isOverdue(today, nowTime) ? "OVERDUE" : "-"
                    });
                }
                formatter.printTable(
                        new String[]{"Order No", "Customer", "Delivery Date", "Slot", "Order Status", "Payment", "Payable", "Overdue"},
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
                formatter.printError("Unable to load orders due to a database error.");
                return;
            }
        }
    }

    private void viewOrderDetails() {
        formatter.printSectionHeader("VIEW ORDER DETAILS (enter 'b' to back)");
        try {
            K2639217_Order order = findOrderByCode();
            if (order == null) return;
            K2639217_CliCustomerOrderHandler.displayOrderDetails(formatter, out, order);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load order details due to a database error.");
        }
    }

    private void viewStatusHistory() {
        formatter.printSectionHeader("VIEW STATUS HISTORY (enter 'b' to back)");
        try {
            K2639217_Order order = findOrderByCode();
            if (order == null) return;
            K2639217_CliCustomerOrderHandler.displayStatusHistory(formatter, out, order);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Cancelled.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load status history due to a database error.");
        }
    }

    private void updateOrderStatus() {
        formatter.printSectionHeader("UPDATE ORDER STATUS (enter 'b' to back)");
        try {
            K2639217_Order order = findOrderByCode();
            if (order == null) return;

            out.println("Order Number:   " + order.getOrderCode());
            out.println("Current Status: " + formatter.formatOrderStatus(order.getStatus()));
            out.println("Delivery Date:  " + formatter.formatDate(order.getDeliveryDate())
                    + " | Slot: " + order.getDeliverySlotName());

            List<K2639217_OrderStatus> nextStatuses = orderService.getPermittedProgressionStatuses(order.getStatus());
            if (nextStatuses.isEmpty()) {
                formatter.printInfo("Order is in terminal status ("
                        + formatter.formatOrderStatus(order.getStatus()) + "); no further transitions permitted.");
                return;
            }
            out.println("Permitted Next Status:");
            for (int i = 0; i < nextStatuses.size(); i++) {
                out.println("[" + (i + 1) + "] " + formatter.formatOrderStatus(nextStatuses.get(i)));
            }
            out.println("[0] Cancel");
            int choice = input.readMenuChoice("Select target status [0-" + nextStatuses.size() + "]: ",
                    0, nextStatuses.size());
            if (choice == 0) {
                formatter.printInfo("Status update cancelled.");
                return;
            }
            K2639217_OrderStatus target = nextStatuses.get(choice - 1);
            if (target == K2639217_OrderStatus.DELIVERED) {
                confirmCodForOrder(order);
                return;
            }

            boolean lateDispatch = target == K2639217_OrderStatus.OUT_FOR_DELIVERY
                    && LocalDate.now(K2639217_OrderService.BUSINESS_ZONE).isAfter(order.getDeliveryDate());
            String notes = lateDispatch
                    ? input.readRequiredText("Mandatory Late-Dispatch Reason: ", 3, 500)
                    : input.readOptionalText("Optional Status Notes: ", 500);

            if (!input.readConfirmation("Update order " + order.getOrderCode()
                    + " to " + formatter.formatOrderStatus(target) + "?")) {
                formatter.printInfo("Status update cancelled.");
                return;
            }

            K2639217_Order updated = orderService.progressOrderStatus(order.getOrderId(), target, notes, null);
            formatter.printSuccess("Order " + updated.getOrderCode() + " updated to "
                    + formatter.formatOrderStatus(updated.getStatus()) + ".");
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Status update cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to update order status due to a database error.");
        }
    }

    private void confirmCodPaymentAndDelivery() {
        formatter.printSectionHeader("CONFIRM COD PAYMENT & DELIVERY (enter 'b' to back)");
        try {
            K2639217_Order order = findOrderByCode();
            if (order == null) return;
            confirmCodForOrder(order);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("COD payment confirmation cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to confirm COD payment due to a database error.");
        }
    }

    private void confirmCodForOrder(K2639217_Order order) throws SQLException {
        if (order.getStatus() != K2639217_OrderStatus.OUT_FOR_DELIVERY) {
            formatter.printError("COD payment & delivery can only be confirmed when order status is Out for Delivery.");
            return;
        }
        formatter.printSectionHeader("COD PAYMENT & DELIVERY SUMMARY");
        out.println("Order Number:       " + order.getOrderCode());
        out.println("Order Status:       " + formatter.formatOrderStatus(order.getStatus()));
        out.println("Payment Status:     " + formatter.formatPaymentStatus(order.getPaymentStatus()));
        out.println("Payment Method:     Cash on Delivery (COD)");
        out.println("Final Payable:      " + formatter.formatCurrency(order.getFinalPayable()));
        out.println("Outstanding Amount: " + formatter.formatCurrency(order.getOutstandingAmount()));
        out.println("----------------------------------------");

        BigDecimal receivedAmount = input.readMonetaryAmount("COD Payment Amount Received (LKR): ", false);
        boolean lateDelivery = LocalDate.now(K2639217_OrderService.BUSINESS_ZONE).isAfter(order.getDeliveryDate());
        String notes = lateDelivery
                ? input.readRequiredText("Mandatory Late-Delivery Reason: ", 3, 500)
                : input.readOptionalText("Optional Delivery/Payment Notes: ", 500);

        if (!input.readConfirmation("Confirm receipt of " + formatter.formatCurrency(receivedAmount)
                + " and mark order " + order.getOrderCode() + " Delivered & Paid?")) {
            formatter.printInfo("COD payment confirmation cancelled.");
            return;
        }

        K2639217_Order completed = orderService.progressOrderStatus(
                order.getOrderId(), K2639217_OrderStatus.DELIVERED, notes, receivedAmount);
        formatter.printSuccess("Order " + completed.getOrderCode() + " marked Delivered and Paid ("
                + formatter.formatCurrency(receivedAmount) + ").");
    }

    private void cancelOrder() {
        formatter.printSectionHeader("ADMINISTRATOR ORDER CANCELLATION (enter 'b' to back)");
        try {
            K2639217_Order order = findOrderByCode();
            if (order == null) return;
            K2639217_CliCustomerOrderHandler.displayOrderDetails(formatter, out, order);
            K2639217_CliCustomerOrderHandler.promptAndExecuteCancellation(
                    input, formatter, out, orderService, order, true);
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Cancellation withdrawn.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to cancel order due to a database error.");
        }
    }

    private void viewOrExportInvoice() {
        invoiceHandler.lookupAndManageInvoice();
    }

    private K2639217_Order findOrderByCode() throws SQLException {
        String code = input.readRequiredText("Enter Order Number (e.g. ORD-...): ", 3, 40).trim();
        K2639217_OrderRepository.OrderPage page = orderService.getAdminOrders(
                code, null, null, null, null, null, 1);
        for (K2639217_Order candidate : page.getItems()) {
            if (candidate.getOrderCode() != null && candidate.getOrderCode().equalsIgnoreCase(code)) {
                return orderService.getOrderById(candidate.getOrderId());
            }
        }
        formatter.printError("Order not found: " + code);
        return null;
    }

    private K2639217_PaymentStatus selectOptionalPaymentStatus() {
        K2639217_PaymentStatus[] statuses = K2639217_PaymentStatus.values();
        out.println("Payment Status ([0] All):");
        for (int i = 0; i < statuses.length; i++) {
            out.println("[" + (i + 1) + "] " + statuses[i].getDisplayName());
        }
        int idx = input.readMenuChoice("Select payment status [0-" + statuses.length + "]: ", 0, statuses.length);
        return idx == 0 ? null : statuses[idx - 1];
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "-";
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 3) + "...";
    }
}
