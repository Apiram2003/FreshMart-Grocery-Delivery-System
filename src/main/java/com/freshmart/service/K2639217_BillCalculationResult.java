package com.freshmart.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Immutable intermediate calculation result passed through the Decorator chain (M07).
 * Holds category identity metadata, monetary amounts (scale 2, HALF_UP), and
 * stage-completion flags enforcing BaseBill -> Discount -> DeliveryFee -> Tax ordering.
 */
public final class K2639217_BillCalculationResult {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");
    private static final BigDecimal MAX_DECIMAL_12_2 = new BigDecimal("9999999999.99");

    private final long categoryId;
    private final String categoryCodePrefix;
    private final String categoryName;

    private final BigDecimal productSubtotal;
    private final BigDecimal discountRate;
    private final BigDecimal discountAmount;
    private final BigDecimal discountedProductSubtotal;
    private final BigDecimal deliveryFee;
    private final BigDecimal taxRate;
    private final BigDecimal taxAmount;
    private final BigDecimal totalPayable;

    private final boolean discountApplied;
    private final boolean deliveryFeeApplied;
    private final boolean taxApplied;

    public K2639217_BillCalculationResult(
            long categoryId,
            String categoryCodePrefix,
            String categoryName,
            BigDecimal productSubtotal,
            BigDecimal discountRate,
            BigDecimal discountAmount,
            BigDecimal discountedProductSubtotal,
            BigDecimal deliveryFee,
            BigDecimal taxRate,
            BigDecimal taxAmount,
            BigDecimal totalPayable,
            boolean discountApplied,
            boolean deliveryFeeApplied,
            boolean taxApplied) {
        if (categoryCodePrefix == null || categoryCodePrefix.isBlank()) {
            throw new IllegalArgumentException("Category code prefix must not be blank.");
        }
        this.categoryId = categoryId;
        this.categoryCodePrefix = categoryCodePrefix;
        this.categoryName = Objects.requireNonNull(categoryName, "Category name must not be null.");

        this.productSubtotal = requireNonNegativeScale2(productSubtotal, "Product subtotal");
        this.discountRate = requireRate(discountRate, "Discount rate");
        this.discountAmount = requireNonNegativeScale2(discountAmount, "Discount amount");
        this.discountedProductSubtotal = requireNonNegativeScale2(discountedProductSubtotal, "Discounted product subtotal");
        this.deliveryFee = requireNonNegativeScale2(deliveryFee, "Delivery fee");
        this.taxRate = requireRate(taxRate, "Tax rate");
        this.taxAmount = requireNonNegativeScale2(taxAmount, "Tax amount");
        this.totalPayable = requireNonNegativeScale2(totalPayable, "Total payable");

        validateBounds(this.productSubtotal, "Product subtotal");
        validateBounds(this.deliveryFee, "Delivery fee");
        validateBounds(this.totalPayable, "Category payable amount");

        if (this.discountAmount.compareTo(this.productSubtotal) > 0) {
            throw new IllegalArgumentException("Discount amount cannot exceed product subtotal.");
        }
        BigDecimal expectedDiscounted = this.productSubtotal.subtract(this.discountAmount).setScale(2, RoundingMode.HALF_UP);
        if (this.discountedProductSubtotal.compareTo(expectedDiscounted) != 0) {
            throw new IllegalArgumentException("Discounted product subtotal is inconsistent with product subtotal and discount.");
        }
        BigDecimal expectedPayable = this.discountedProductSubtotal
                .add(this.deliveryFee)
                .add(this.taxAmount)
                .setScale(2, RoundingMode.HALF_UP);
        if (this.totalPayable.compareTo(expectedPayable) != 0) {
            throw new IllegalArgumentException("Total payable is inconsistent with discounted subtotal, delivery fee, and tax.");
        }

        if (!discountApplied && (deliveryFeeApplied || taxApplied)) {
            throw new IllegalStateException("Delivery fee and tax stages cannot be applied before discount stage.");
        }
        if (!deliveryFeeApplied && taxApplied) {
            throw new IllegalStateException("Tax stage cannot be applied before delivery fee stage.");
        }
        if (!discountApplied && (this.discountAmount.compareTo(ZERO) != 0 || this.discountRate.compareTo(ZERO) != 0)) {
            throw new IllegalArgumentException("Unapplied discount stage must have zero discount rate and amount.");
        }
        if (!deliveryFeeApplied && this.deliveryFee.compareTo(ZERO) != 0) {
            throw new IllegalArgumentException("Unapplied delivery fee stage must have zero delivery fee.");
        }
        if (!taxApplied && (this.taxAmount.compareTo(ZERO) != 0 || this.taxRate.compareTo(ZERO) != 0)) {
            throw new IllegalArgumentException("Unapplied tax stage must have zero tax rate and amount.");
        }

        this.discountApplied = discountApplied;
        this.deliveryFeeApplied = deliveryFeeApplied;
        this.taxApplied = taxApplied;
    }

    private static BigDecimal requireNonNegativeScale2(BigDecimal value, String label) {
        if (value == null) {
            throw new IllegalArgumentException(label + " must not be null.");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(label + " cannot be negative.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal requireRate(BigDecimal rate, String label) {
        BigDecimal scaled = requireNonNegativeScale2(rate, label);
        if (scaled.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException(label + " must be between 0 and 100.");
        }
        return scaled;
    }

    private static void validateBounds(BigDecimal value, String label) {
        if (value.compareTo(MAX_DECIMAL_12_2) > 0) {
            throw new IllegalArgumentException(label + " exceeds supported database DECIMAL(12,2) precision.");
        }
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

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public BigDecimal getTotalPayable() {
        return totalPayable;
    }

    public boolean isDiscountApplied() {
        return discountApplied;
    }

    public boolean isDeliveryFeeApplied() {
        return deliveryFeeApplied;
    }

    public boolean isTaxApplied() {
        return taxApplied;
    }
}
