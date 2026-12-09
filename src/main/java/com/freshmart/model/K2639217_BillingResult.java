package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable overall billing calculation result for a shopping cart or order.
 * Aggregates category summaries, discount eligibility, overall totals,
 * validation errors, and checkout eligibility.
 */
public final class K2639217_BillingResult {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final List<K2639217_CategoryBillingSummary> categorySummaries;
    private final BigDecimal totalProductSubtotal;
    private final boolean discountEligible;
    private final BigDecimal totalDiscount;
    private final BigDecimal discountedProductSubtotal;
    private final BigDecimal totalDeliveryFee;
    private final BigDecimal totalTax;
    private final BigDecimal finalPayableAmount;
    private final List<String> validationErrors;
    private final boolean checkoutEligible;

    public K2639217_BillingResult(
            List<K2639217_CategoryBillingSummary> categorySummaries,
            BigDecimal totalProductSubtotal,
            boolean discountEligible,
            BigDecimal totalDiscount,
            BigDecimal discountedProductSubtotal,
            BigDecimal totalDeliveryFee,
            BigDecimal totalTax,
            BigDecimal finalPayableAmount,
            List<String> validationErrors,
            boolean checkoutEligible) {
        this.categorySummaries = categorySummaries == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(categorySummaries));
        this.totalProductSubtotal = scale2(totalProductSubtotal);
        this.discountEligible = discountEligible;
        this.totalDiscount = scale2(totalDiscount);
        this.discountedProductSubtotal = scale2(discountedProductSubtotal);
        this.totalDeliveryFee = scale2(totalDeliveryFee);
        this.totalTax = scale2(totalTax);
        this.finalPayableAmount = scale2(finalPayableAmount);
        this.validationErrors = validationErrors == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(validationErrors));
        this.checkoutEligible = checkoutEligible;
    }

    public static K2639217_BillingResult empty(List<String> errors) {
        return new K2639217_BillingResult(
                Collections.emptyList(),
                ZERO,
                false,
                ZERO,
                ZERO,
                ZERO,
                ZERO,
                ZERO,
                errors,
                false
        );
    }

    private static BigDecimal scale2(BigDecimal value) {
        return Objects.requireNonNull(value, "Monetary value must not be null.")
                .setScale(2, RoundingMode.HALF_UP);
    }

    public List<K2639217_CategoryBillingSummary> getCategorySummaries() {
        return categorySummaries;
    }

    public BigDecimal getTotalProductSubtotal() {
        return totalProductSubtotal;
    }

    public boolean isDiscountEligible() {
        return discountEligible;
    }

    public BigDecimal getTotalDiscount() {
        return totalDiscount;
    }

    public BigDecimal getDiscountedProductSubtotal() {
        return discountedProductSubtotal;
    }

    public BigDecimal getTotalDeliveryFee() {
        return totalDeliveryFee;
    }

    public BigDecimal getTotalTax() {
        return totalTax;
    }

    public BigDecimal getFinalPayableAmount() {
        return finalPayableAmount;
    }

    public List<String> getValidationErrors() {
        return validationErrors;
    }

    public boolean isCheckoutEligible() {
        return checkoutEligible;
    }
}
