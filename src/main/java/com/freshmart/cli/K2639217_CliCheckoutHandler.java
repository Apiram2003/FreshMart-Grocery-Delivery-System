package com.freshmart.cli;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.service.K2639217_AuthService;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.service.K2639217_OrderService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M08 Delivery Order Checkout.
 * Reuses K2639217_CartService, K2639217_AuthService, K2639217_OrderService,
 * and K2639217_CliInvoiceHandler without duplicating billing or transaction logic.
 */
public class K2639217_CliCheckoutHandler {

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_OrderService orderService;
    private final K2639217_CartService cartService;
    private final K2639217_AuthService authService;
    private final K2639217_CliInvoiceHandler invoiceHandler;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliCheckoutHandler(K2639217_CliInput input,
                                       K2639217_CliFormatter formatter,
                                       PrintStream out,
                                       K2639217_OrderService orderService,
                                       K2639217_CartService cartService,
                                       K2639217_AuthService authService,
                                       K2639217_CliInvoiceHandler invoiceHandler,
                                       K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.orderService = Objects.requireNonNull(orderService, "OrderService must not be null.");
        this.cartService = Objects.requireNonNull(cartService, "CartService must not be null.");
        this.authService = Objects.requireNonNull(authService, "AuthService must not be null.");
        this.invoiceHandler = Objects.requireNonNull(invoiceHandler, "CliInvoiceHandler must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Runs the terminal checkout workflow for an authenticated customer. */
    public void runCheckout() {
        if (!sessionManager.isCustomer()) {
            formatter.printError(sessionManager.isGuest()
                    ? "Please sign in or register as a customer before checkout."
                    : "Only authenticated customers can place delivery orders.");
            return;
        }

        try {
            if (!verifyCartEligibility()) {
                return;
            }
            K2639217_Customer customer = authService.getOwnProfile();
            if (customer == null) {
                formatter.printError("Authenticated customer profile not found.");
                return;
            }

            List<K2639217_DeliveryTimeSlot> slots = orderService.getActiveDeliveryTimeSlots();
            if (slots == null || slots.isEmpty()) {
                formatter.printError("No active delivery time slots are currently available.");
                return;
            }

            while (sessionManager.isCustomer()) {
                formatter.printSectionHeader("CHECKOUT - DELIVERY DETAILS (enter 'b' to cancel)");
                out.println("Customer ID:   " + customer.getCustomerId());
                out.println("Full Name:     " + customer.getFullName());
                out.println("NIC:           " + customer.getNic());
                out.println("Email Address: " + customer.getEmail());
                out.println("----------------------------------------");

                String address = readDeliveryAddress(customer.getDefaultDeliveryAddress());
                String contact = readDeliveryContact(customer.getContactNumber());
                String notes = input.readOptionalText("Optional Delivery Notes (max 500 chars): ", 500);
                orderService.validateDeliveryDetails(address, contact, notes);

                LocalDate deliveryDate = readValidDeliveryDate();
                K2639217_DeliveryTimeSlot selectedSlot = selectDeliverySlot(slots);
                if (selectedSlot == null) {
                    formatter.printInfo("Checkout cancelled.");
                    return;
                }

                K2639217_OrderService.OrderReviewSnapshot review = orderService.prepareOrderReview(
                        address, contact, deliveryDate, selectedSlot.getId(), notes);

                boolean placing = true;
                while (placing) {
                    displayOrderReview(review);
                    out.println("[1] Confirm & Place Order  [2] Edit Delivery Details  [0] Cancel Checkout");
                    int choice = input.readMenuChoice("Select an option [0-2]: ", 0, 2);
                    if (choice == 0) {
                        formatter.printInfo("Checkout cancelled. Your cart remains unchanged.");
                        return;
                    }
                    if (choice == 2) {
                        placing = false;
                        continue;
                    }

                    try {
                        K2639217_OrderService.OrderPlacementResult result = orderService.placeOrder(review);
                        displayOrderConfirmation(result);
                        return;
                    } catch (K2639217_OrderService.ReviewChangedException ex) {
                        formatter.printWarning(ex.getMessage());
                        formatter.printInfo("Refreshing order review. Please confirm the updated details.");
                        review = orderService.prepareOrderReview(
                                address, contact, deliveryDate, selectedSlot.getId(), notes);
                    }
                }
            }
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Checkout cancelled. Your cart remains unchanged.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Checkout could not be completed due to a database error.");
        }
    }

    private boolean verifyCartEligibility() throws SQLException {
        K2639217_CartService.CartWithBilling preview = cartService.getCartWithBillingPreview();
        K2639217_Cart cart = preview.getCart();
        K2639217_BillingResult billing = preview.getBillingResult();

        if (cart.getItems().isEmpty()) {
            formatter.printError("Cannot checkout with an empty cart.");
            return false;
        }
        if (cart.hasUnacknowledgedPriceChanges()) {
            formatter.printError("Please acknowledge product price changes in your cart before checkout.");
            return false;
        }
        if (cart.hasAvailabilityWarnings() || !cart.isReadyForFutureCheckout()) {
            formatter.printError("Your cart contains unavailable products or insufficient stock.");
            return false;
        }
        if (billing == null || !billing.isCheckoutEligible()) {
            formatter.printError("Cart is not eligible for checkout:");
            if (billing != null) {
                for (String err : billing.getValidationErrors()) {
                    formatter.printWarning("  - " + err);
                }
            }
            return false;
        }
        return true;
    }

    private String readDeliveryAddress(String defaultAddress) {
        while (true) {
            String raw = input.readOptionalText("Delivery Address [" + defaultAddress + "]: ", 500);
            String candidate = raw.isEmpty() ? defaultAddress : raw.trim();
            if (candidate != null && candidate.length() >= 5 && candidate.length() <= 500) {
                return candidate;
            }
            formatter.printError("Delivery address must be between 5 and 500 characters.");
        }
    }

    private String readDeliveryContact(String defaultContact) {
        while (true) {
            String raw = input.readOptionalText("Delivery Contact [" + defaultContact + "]: ", 20);
            String candidate = raw.isEmpty() ? defaultContact : raw.trim();
            try {
                orderService.validateDeliveryDetails("Valid Address 123", candidate, null);
                return candidate;
            } catch (IllegalArgumentException ex) {
                formatter.printError(ex.getMessage());
            }
        }
    }

    private LocalDate readValidDeliveryDate() {
        LocalDate today = LocalDate.now(K2639217_OrderService.BUSINESS_ZONE);
        LocalDate earliest = today.plusDays(K2639217_OrderService.MIN_LEAD_DAYS);
        LocalDate latest = today.plusDays(K2639217_OrderService.MAX_LEAD_DAYS);
        out.println("Allowed Delivery Dates (Asia/Colombo): " + earliest + " to " + latest);
        while (true) {
            LocalDate date = input.readDate("Delivery Date (YYYY-MM-DD): ");
            try {
                orderService.validateDeliveryDate(date);
                return date;
            } catch (IllegalArgumentException ex) {
                formatter.printError(ex.getMessage());
            }
        }
    }

    private K2639217_DeliveryTimeSlot selectDeliverySlot(List<K2639217_DeliveryTimeSlot> slots) {
        out.println("Available Delivery Time Slots:");
        for (int i = 0; i < slots.size(); i++) {
            K2639217_DeliveryTimeSlot s = slots.get(i);
            out.println("[" + (i + 1) + "] " + s.getSlotName());
        }
        out.println("[0] Cancel");
        int choice = input.readMenuChoice("Select delivery slot [0-" + slots.size() + "]: ", 0, slots.size());
        return choice == 0 ? null : slots.get(choice - 1);
    }

    private void displayOrderReview(K2639217_OrderService.OrderReviewSnapshot review) {
        K2639217_Customer c = review.getCustomer();
        K2639217_BillingResult billing = review.getBillingResult();

        formatter.printSectionHeader("ORDER REVIEW");
        out.println("Customer:         " + c.getFullName() + " (ID: " + c.getCustomerId() + ")");
        out.println("Delivery Address: " + review.getDeliveryAddress());
        out.println("Delivery Contact: " + review.getDeliveryContact());
        out.println("Delivery Date:    " + formatter.formatDate(review.getDeliveryDate()));
        out.println("Delivery Slot:    " + review.getDeliverySlot().getSlotName());
        out.println("Delivery Notes:   " + (review.getInstructions() != null && !review.getInstructions().isBlank()
                ? review.getInstructions() : "-"));
        out.println("Payment Method:   Cash on Delivery (COD) | Initial Status: Confirmed / Unpaid");
        out.println("----------------------------------------");

        List<String[]> itemRows = new ArrayList<>();
        for (K2639217_CartItem item : review.getItems()) {
            itemRows.add(new String[]{
                    item.getProduct().getProductCode(),
                    truncate(item.getProduct().getProductName(), 24),
                    item.getProduct().getCategory().getCategoryName(),
                    formatter.formatCurrency(item.getCurrentUnitPrice()),
                    String.valueOf(item.getQuantity()),
                    formatter.formatCurrency(item.getItemSubtotal())
            });
        }
        formatter.printTable(
                new String[]{"Code", "Product", "Category", "Unit Price", "Qty", "Line Total"},
                itemRows,
                "No items.");

        List<String[]> catRows = new ArrayList<>();
        for (K2639217_CategoryBillingSummary s : billing.getCategorySummaries()) {
            catRows.add(new String[]{
                    s.getCategoryName(),
                    formatter.formatCurrency(s.getProductSubtotal()),
                    s.getDiscountRate().setScale(2, RoundingMode.HALF_UP) + "% (-"
                            + formatter.formatCurrency(s.getDiscountAmount()) + ")",
                    formatter.formatCurrency(s.getDeliveryFee()),
                    s.getTaxRate().setScale(2, RoundingMode.HALF_UP) + "% ("
                            + formatter.formatCurrency(s.getTaxAmount()) + ")",
                    formatter.formatCurrency(s.getCategoryPayableAmount())
            });
        }
        formatter.printTable(
                new String[]{"Category", "Subtotal", "Discount", "Delivery", "Tax", "Cat. Payable"},
                catRows,
                "No category summaries.");

        out.println("Product Subtotal:    " + formatter.formatCurrency(billing.getTotalProductSubtotal()));
        out.println("Total Discount:      -" + formatter.formatCurrency(billing.getTotalDiscount()));
        out.println("Total Delivery Fee:  " + formatter.formatCurrency(billing.getTotalDeliveryFee()));
        out.println("Total Tax:           " + formatter.formatCurrency(billing.getTotalTax()));
        out.println("Final Payable:       " + formatter.formatCurrency(billing.getFinalPayableAmount()));
        out.println("========================================");
    }

    private void displayOrderConfirmation(K2639217_OrderService.OrderPlacementResult result) {
        K2639217_Order order = result.getOrder();
        K2639217_Invoice invoice = result.getInvoice();

        formatter.printSuccess("Order placed successfully!");
        out.println("========================================");
        out.println("           ORDER CONFIRMATION");
        out.println("========================================");
        out.println("Order Number:     " + order.getOrderCode());
        out.println("Invoice Number:   " + (invoice != null ? invoice.getInvoiceNumber() : "-"));
        out.println("Customer Name:    " + order.getCustomerName());
        out.println("Delivery Date:    " + formatter.formatDate(order.getDeliveryDate()));
        out.println("Delivery Slot:    " + order.getDeliverySlotName());
        out.println("Delivery Address: " + order.getDeliveryAddress());
        out.println("Order Status:     " + formatter.formatOrderStatus(order.getStatus()));
        out.println("Payment Status:   " + formatter.formatPaymentStatus(order.getPaymentStatus()));
        out.println("Payment Method:   Cash on Delivery (COD)");
        out.println("Final Payable:    " + formatter.formatCurrency(order.getFinalPayable()));
        out.println("========================================");

        while (invoice != null) {
            out.println("[1] View Invoice  [2] Export Invoice as PDF  [0] Return to Customer Menu");
            int choice = input.readMenuChoice("Select an option [0-2]: ", 0, 2);
            if (choice == 1) {
                invoiceHandler.manageInvoice(invoice);
            } else if (choice == 2) {
                invoiceHandler.exportInvoicePdf(invoice);
            } else {
                return;
            }
        }
    }

    private static String truncate(String text, int maxLen) {
        if (text == null) return "-";
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 3) + "...";
    }
}
