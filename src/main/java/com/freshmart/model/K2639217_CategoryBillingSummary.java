package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable billing breakdown for a single product category in a cart or order.
 * Holds pre-discount subtotal, minimum order validation, discount, delivery fee,
 * taxable amount, tax, and category payable total using BigDecimal scale 2 (HALF_UP).
 */
public final class K2639217_CategoryBillingSummary {

    private final long categoryId;
    private final String categoryCodePrefix;
    private final String categoryName;
    private final BigDecimal productSubtotal;
    private final BigDecimal minimumOrderRequirement;
    private final boolean minimumOrderMet;
    private final BigDecimal minimumOrderShortfall;
    private final BigDecimal discountRate;
    private final BigDecimal discountAmount;
    private final BigDecimal discountedProductSubtotal;
    private final BigDecimal deliveryFee;
    private final BigDecimal taxRate;
    private final BigDecimal taxableAmount;
    private final BigDecimal taxAmount;
    private final BigDecimal categoryPayableAmount;

    public K2639217_CategoryBillingSummary(
            long categoryId,
            String categoryCodePrefix,
            String categoryName,
            BigDecimal productSubtotal,
            BigDecimal minimumOrderRequirement,
            boolean minimumOrderMet,
            BigDecimal minimumOrderShortfall,
            BigDecimal discountRate,
            BigDecimal discountAmount,
            BigDecimal discountedProductSubtotal,
            BigDecimal deliveryFee,
            BigDecimal taxRate,
            BigDecimal taxableAmount,
            BigDecimal taxAmount,
            BigDecimal categoryPayableAmount) {
        this.categoryId = categoryId;
        this.categoryCodePrefix = Objects.requireNonNull(categoryCodePrefix, "Category code prefix is required.");
        this.categoryName = Objects.requireNonNull(categoryName, "Category name is required.");
        this.productSubtotal = scale2(productSubtotal);
        this.minimumOrderRequirement = scale2(minimumOrderRequirement);
        this.minimumOrderMet = minimumOrderMet;
        this.minimumOrderShortfall = scale2(minimumOrderShortfall);
        this.discountRate = scale2(discountRate);
        this.discountAmount = scale2(discountAmount);
        this.discountedProductSubtotal = scale2(discountedProductSubtotal);
        this.deliveryFee = scale2(deliveryFee);
        this.taxRate = scale2(taxRate);
        this.taxableAmount = scale2(taxableAmount);
        this.taxAmount = scale2(taxAmount);
        this.categoryPayableAmount = scale2(categoryPayableAmount);
    }

    private static BigDecimal scale2(BigDecimal value) {
        return Objects.requireNonNull(value, "Monetary value must not be null.")
                .setScale(2, RoundingMode.HALF_UP);
    }

    public long getCategoryId() {
        return categoryId;
    }

    public String getCategoryCodePrefix() {
        return categoryCodePrefix;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public BigDecimal getProductSubtotal() {
        return productSubtotal;
    }

    public BigDecimal getMinimumOrderRequirement() {
        return minimumOrderRequirement;
    }

    public boolean isMinimumOrderMet() {
        return minimumOrderMet;
    }

    public BigDecimal getMinimumOrderShortfall() {
        return minimumOrderShortfall;
    }

    public BigDecimal getDiscountRate() {
        return discountRate;
    }

    public BigDecimal getDiscountAmount() {
        return discountAmount;
    }

    public BigDecimal getDiscountedProductSubtotal() {
        return discountedProductSubtotal;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public BigDecimal getTaxableAmount() {
        return taxableAmount;
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public BigDecimal getCategoryPayableAmount() {
        return categoryPayableAmount;
    }
}
