package com.freshmart.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Concrete Decorator applying the category tax stage (M07).
 * Computes tax strictly on {@code discountedProductSubtotal}, excluding delivery fees.
 */
public final class K2639217_TaxDecorator extends K2639217_BillDecorator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    private final BigDecimal taxRate;

    public K2639217_TaxDecorator(K2639217_BillComponent wrappedComponent,
                                 BigDecimal taxRate) {
        super(wrappedComponent);
        if (taxRate == null
                || taxRate.compareTo(BigDecimal.ZERO) < 0
                || taxRate.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException("Category tax percentage must be between 0 and 100.");
        }
        this.taxRate = taxRate.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public K2639217_BillCalculationResult calculate() {
        K2639217_BillCalculationResult prev = calculateWrapped();
        if (!prev.isDiscountApplied() || !prev.isDeliveryFeeApplied()) {
            throw new IllegalStateException("Tax stage requires discount and delivery fee stages to be applied first.");
        }
        if (prev.isTaxApplied()) {
            throw new IllegalStateException("Tax stage has already been applied.");
        }

        BigDecimal taxableAmount = prev.getDiscountedProductSubtotal();
        BigDecimal taxAmount = taxableAmount.multiply(taxRate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);
        BigDecimal finalPayable = prev.getTotalPayable().add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        return new K2639217_BillCalculationResult(
                prev.getCategoryId(),
                prev.getCategoryCodePrefix(),
                prev.getCategoryName(),
                prev.getProductSubtotal(),
                prev.getDiscountRate(),
                prev.getDiscountAmount(),
                taxableAmount,
                prev.getDeliveryFee(),
                taxRate,
                taxAmount,
                finalPayable,
                true,
                true,
                true
        );
    }
}
