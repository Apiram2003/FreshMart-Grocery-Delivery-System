package com.freshmart.cli;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Product;
import com.freshmart.service.K2639217_CartService;
import com.freshmart.session.K2639217_SessionManager;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Terminal presentation handler for M07 Shopping Cart and M09 Billing Preview.
 * Reuses K2639217_CartService and K2639217_BillingResult without duplicating
 * billing logic.
 */
public class K2639217_CliCartHandler {

    /** Exit action returned to the caller menu so navigation stays iterative. */
    public enum CartExitAction {
        BACK,
        CONTINUE_SHOPPING,
        PROCEED_TO_CHECKOUT,
        SIGN_IN,
        REGISTER
    }

    private final K2639217_CliInput input;
    private final K2639217_CliFormatter formatter;
    private final PrintStream out;
    private final K2639217_CartService cartService;
    private final K2639217_SessionManager sessionManager;

    public K2639217_CliCartHandler(K2639217_CliInput input,
            K2639217_CliFormatter formatter,
            PrintStream out,
            K2639217_CartService cartService,
            K2639217_SessionManager sessionManager) {
        this.input = Objects.requireNonNull(input, "CliInput must not be null.");
        this.formatter = Objects.requireNonNull(formatter, "CliFormatter must not be null.");
        this.out = Objects.requireNonNull(out, "PrintStream must not be null.");
        this.cartService = Objects.requireNonNull(cartService, "CartService must not be null.");
        this.sessionManager = Objects.requireNonNull(sessionManager, "SessionManager must not be null.");
    }

    /** Iterative Shopping Cart & Billing menu for Customers and Guests. */
    public CartExitAction runMenu() {
        if (!sessionManager.isCustomer() && !sessionManager.isGuest()) {
            formatter.printError("Only customers and guests can access the shopping cart.");
            return CartExitAction.BACK;
        }
        while (sessionManager.isCustomer() || sessionManager.isGuest()) {
            out.println();
            out.println("========================================");
            out.println("              SHOPPING CART");
            out.println("========================================");
            out.println("[1] View Cart");
            out.println("[2] Update Quantity");
            out.println("[3] Remove Product");
            out.println("[4] Clear Cart");
            out.println("[5] Continue Shopping");
            out.println("[6] Refresh Billing");
            out.println("[7] Acknowledge Price Changes");
            out.println("[8] Proceed to Checkout");
            out.println("[0] Back");
            out.println("========================================");

            int choice = input.readMenuChoice("Select an option [0-8]: ", 0, 8);
            switch (choice) {
                case 1:
                case 6:
                    viewCartAndBilling();
                    break;
                case 2:
                    updateQuantity();
                    break;
                case 3:
                    removeProduct();
                    break;
                case 4:
                    clearCart();
                    break;
                case 5:
                    return CartExitAction.CONTINUE_SHOPPING;
                case 7:
                    acknowledgePriceChanges();
                    break;
                case 8:
                    CartExitAction checkoutAction = proceedToCheckout();
                    if (checkoutAction != null) {
                        return checkoutAction;
                    }
                    break;
                case 0:
                    return CartExitAction.BACK;
                default:
                    formatter.printError("Unsupported option.");
                    break;
            }
        }
        return CartExitAction.BACK;
    }

    public void viewCartAndBilling() {
        try {
            K2639217_CartService.CartWithBilling preview = cartService.getCartWithBillingPreview();
            K2639217_Cart cart = preview.getCart();
            K2639217_BillingResult billing = preview.getBillingResult();

            formatter.printSectionHeader(cart.isGuestCart()
                    ? "GUEST SHOPPING CART (In-Memory)"
                    : "CUSTOMER SHOPPING CART");
            if (cart.getItems().isEmpty()) {
                formatter.printEmpty("Your shopping cart is empty.");
                return;
            }

            List<String[]> rows = new ArrayList<>();
            for (K2639217_CartItem item : cart.getItems()) {
                K2639217_Product p = item.getProduct();
                String code = p != null ? p.getProductCode() : "-";
                String name = p != null ? truncate(p.getProductName(), 24) : "-";
                String cat = (p != null && p.getCategory() != null) ? p.getCategory().getCategoryName() : "-";
                String avail = item.getAvailabilityWarning() != null && !item.getAvailabilityWarning().isBlank()
                        ? item.getAvailabilityWarning()
                        : "Available";
                String priceWarn = "";
                if (item.isPriceChanged()) {
                    String prevStr = item.getPreviousUnitPrice() != null
                            ? formatter.formatCurrency(item.getPreviousUnitPrice())
                            : "-";
                    priceWarn = (item.isPriceAcknowledged() ? "Ack: " : "CHANGED: ")
                            + prevStr + " -> " + formatter.formatCurrency(item.getCurrentUnitPrice());
                }
                rows.add(new String[] {
                        code,
                        name,
                        cat,
                        String.valueOf(item.getQuantity()),
                        formatter.formatCurrency(item.getCurrentUnitPrice()),
                        formatter.formatCurrency(item.getItemSubtotal()),
                        truncate(avail, 28),
                        priceWarn.isEmpty() ? "-" : priceWarn
                });
            }
            formatter.printTable(
                    new String[] { "Code", "Product", "Category", "Qty", "Unit Price", "Line Total", "Availability",
                            "Price Note" },
                    rows,
                    "Cart is empty.");
            out.println("Total Distinct Items: " + cart.getDistinctProductCount()
                    + " | Total Units: " + cart.getTotalUnits());

            printBillingBreakdown(billing);
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to load shopping cart due to a database error.");
        }
    }

    private void printBillingBreakdown(K2639217_BillingResult billing) {
        if (billing == null) {
            return;
        }
        formatter.printSectionHeader("BILLING PREVIEW (Category Breakdown)");
        List<String[]> catRows = new ArrayList<>();
        for (K2639217_CategoryBillingSummary s : billing.getCategorySummaries()) {
            String minStatus = s.isMinimumOrderMet()
                    ? "Met"
                    : "Short " + formatter.formatCurrency(s.getMinimumOrderShortfall());
            catRows.add(new String[] {
                    s.getCategoryName(),
                    formatter.formatCurrency(s.getProductSubtotal()),
                    formatter.formatCurrency(s.getMinimumOrderRequirement()) + " (" + minStatus + ")",
                    s.getDiscountRate().setScale(2, RoundingMode.HALF_UP) + "% (-"
                            + formatter.formatCurrency(s.getDiscountAmount()) + ")",
                    formatter.formatCurrency(s.getDiscountedProductSubtotal()),
                    formatter.formatCurrency(s.getDeliveryFee()),
                    s.getTaxRate().setScale(2, RoundingMode.HALF_UP) + "% ("
                            + formatter.formatCurrency(s.getTaxAmount()) + ")",
                    formatter.formatCurrency(s.getCategoryPayableAmount())
            });
        }
        formatter.printTable(
                new String[] { "Category", "Subtotal", "Min Order", "Discount", "After Disc.", "Delivery", "Tax",
                        "Cat. Payable" },
                catRows,
                "No categories in cart.");

        formatter.printSectionHeader("OVERALL BILLING SUMMARY");
        out.println("Product Subtotal:    " + formatter.formatCurrency(billing.getTotalProductSubtotal()));
        out.println("Discount Eligible:   " + (billing.isDiscountEligible()
                ? "Yes (Total > LKR 10,000.00)"
                : "No (Requires total > LKR 10,000.00)"));
        out.println("Total Discount:      -" + formatter.formatCurrency(billing.getTotalDiscount()));
        out.println("Discounted Subtotal: " + formatter.formatCurrency(billing.getDiscountedProductSubtotal()));
        out.println("Total Delivery Fee:  " + formatter.formatCurrency(billing.getTotalDeliveryFee()));
        out.println("Total Tax:           " + formatter.formatCurrency(billing.getTotalTax()));
        out.println("Final Payable:       " + formatter.formatCurrency(billing.getFinalPayableAmount()));
        out.println("Checkout Eligible:   " + (billing.isCheckoutEligible() ? "YES" : "NO"));
        if (!billing.getValidationErrors().isEmpty()) {
            out.println("Blocking Issues:");
            for (String err : billing.getValidationErrors()) {
                formatter.printWarning("  - " + err);
            }
        }
        out.println("----------------------------------------");
    }

    private void updateQuantity() {
        formatter.printSectionHeader("UPDATE CART QUANTITY (enter 'b' to back)");
        try {
            String code = input.readRequiredText("Enter Product Code to update: ", 3, 20).toUpperCase();
            int newQty = input.readPositiveInt("New Quantity: ");
            cartService.updateItemQuantity(code, newQty);
            formatter.printSuccess("Updated quantity for " + code + " to " + newQty + ".");
            viewCartAndBilling();
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Quantity update cancelled.");
        } catch (SecurityException | IllegalArgumentException | IllegalStateException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to update quantity due to a database error.");
        }
    }

    private void removeProduct() {
        formatter.printSectionHeader("REMOVE PRODUCT FROM CART (enter 'b' to back)");
        try {
            String code = input.readRequiredText("Enter Product Code to remove: ", 3, 20).toUpperCase();
            if (!input.readConfirmation("Remove " + code + " from your cart?")) {
                formatter.printInfo("Removal cancelled.");
                return;
            }
            cartService.removeItem(code);
            formatter.printSuccess("Removed " + code + " from cart.");
            viewCartAndBilling();
        } catch (K2639217_CliInput.BackNavigationException ex) {
            formatter.printInfo("Removal cancelled.");
        } catch (SecurityException | IllegalArgumentException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to remove product due to a database error.");
        }
    }

    private void clearCart() {
        try {
            K2639217_Cart current = cartService.getCart();
            if (current.getItems().isEmpty()) {
                formatter.printInfo("Your cart is already empty.");
                return;
            }
            if (!input.readConfirmation("Clear all " + current.getTotalUnits() + " item(s) from your cart?")) {
                formatter.printInfo("Clear cart cancelled.");
                return;
            }
            cartService.clearCart();
            formatter.printSuccess("Shopping cart cleared.");
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to clear cart due to a database error.");
        }
    }

    private void acknowledgePriceChanges() {
        try {
            K2639217_Cart cart = cartService.getCart();
            List<K2639217_CartItem> unacked = new ArrayList<>();
            for (K2639217_CartItem item : cart.getItems()) {
                if (item.isPriceChanged() && !item.isPriceAcknowledged()) {
                    unacked.add(item);
                }
            }
            if (unacked.isEmpty()) {
                formatter.printInfo("There are no unacknowledged price changes in your cart.");
                return;
            }

            formatter.printSectionHeader("PRICE CHANGES REQUIRING ACKNOWLEDGEMENT");
            for (K2639217_CartItem item : unacked) {
                BigDecimal prevUnit = item.getPreviousUnitPrice() != null
                        ? item.getPreviousUnitPrice()
                        : item.getCurrentUnitPrice();
                BigDecimal currUnit = item.getCurrentUnitPrice();
                BigDecimal diffTotal = currUnit.subtract(prevUnit)
                        .multiply(BigDecimal.valueOf(item.getQuantity()))
                        .setScale(2, RoundingMode.HALF_UP);
                String sign = diffTotal.compareTo(BigDecimal.ZERO) >= 0 ? "+" : "";
                out.println(item.getProduct().getProductCode() + " - " + item.getProduct().getProductName()
                        + " (Qty " + item.getQuantity() + "): "
                        + formatter.formatCurrency(prevUnit) + " -> " + formatter.formatCurrency(currUnit)
                        + " | Line Diff: " + sign + formatter.formatCurrency(diffTotal));
            }
            if (!input.readConfirmation("Acknowledge updated prices and continue?")) {
                formatter.printInfo("Price changes were not acknowledged.");
                return;
            }
            cartService.acknowledgePriceChanges();
            formatter.printSuccess("Price changes acknowledged.");
            viewCartAndBilling();
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
        } catch (SQLException ex) {
            formatter.printError("Unable to acknowledge price changes due to a database error.");
        }
    }

    private CartExitAction proceedToCheckout() {
        if (sessionManager.isGuest()) {
            formatter.printWarning(
                    "Authentication is required to proceed to checkout. Your guest cart will be preserved.");
            out.println("[1] Sign In  [2] Create Account  [0] Back");
            int choice = input.readMenuChoice("Select an option [0-2]: ", 0, 2);
            if (choice == 1) {
                return CartExitAction.SIGN_IN;
            }
            if (choice == 2) {
                return CartExitAction.REGISTER;
            }
            return null;
        }

        try {
            K2639217_CartService.CartWithBilling preview = cartService.getCartWithBillingPreview();
            K2639217_Cart cart = preview.getCart();
            K2639217_BillingResult billing = preview.getBillingResult();

            if (cart.getItems().isEmpty()) {
                formatter.printError("Cannot checkout with an empty cart.");
                return null;
            }
            if (cart.hasUnacknowledgedPriceChanges()) {
                formatter.printError("Please acknowledge product price changes before proceeding to checkout.");
                return null;
            }
            if (cart.hasAvailabilityWarnings() || !cart.isReadyForFutureCheckout()) {
                formatter.printError(
                        "Your cart contains unavailable items or stock issues. Resolve them before checkout.");
                return null;
            }
            if (billing == null || !billing.isCheckoutEligible()) {
                formatter.printError("Cart is not eligible for checkout:");
                if (billing != null) {
                    for (String err : billing.getValidationErrors()) {
                        formatter.printWarning("  - " + err);
                    }
                }
                return null;
            }

            formatter.printSuccess("Cart is eligible for checkout (Final Payable: "
                    + formatter.formatCurrency(billing.getFinalPayableAmount()) + ").");
            return CartExitAction.PROCEED_TO_CHECKOUT;
        } catch (SecurityException ex) {
            formatter.printError(ex.getMessage());
            return null;
        } catch (SQLException ex) {
            formatter.printError("Unable to verify checkout eligibility due to a database error.");
            return null;
        }
    }

    private static String truncate(String text, int maxLen) {
        if (text == null)
            return "-";
        return text.length() <= maxLen ? text : text.substring(0, maxLen - 3) + "...";
    }
}
