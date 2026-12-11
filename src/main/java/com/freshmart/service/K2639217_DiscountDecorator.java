package com.freshmart.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Concrete Decorator applying the category discount stage (M07).
 * Uses the whole-cart discount eligibility decision and category discount rate.
 */
public final class K2639217_DiscountDecorator extends K2639217_BillDecorator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final BigDecimal discountRate;
    private final boolean discountEligible;

    public K2639217_DiscountDecorator(K2639217_BillComponent wrappedComponent,
                                      BigDecimal discountRate,
                                      boolean discountEligible) {
        super(wrappedComponent);
        if (discountRate == null
                || discountRate.compareTo(BigDecimal.ZERO) < 0
                || discountRate.compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException("Category discount percentage must be between 0 and 100.");
        }
        this.discountRate = discountRate.setScale(2, RoundingMode.HALF_UP);
        this.discountEligible = discountEligible;
    }

    @Override
    public K2639217_BillCalculationResult calculate() {
        K2639217_BillCalculationResult prev = calculateWrapped();
        if (prev.isDiscountApplied()) {
            throw new IllegalStateException("Discount stage has already been applied.");
        }
        if (prev.isDeliveryFeeApplied() || prev.isTaxApplied()) {
            throw new IllegalStateException("Discount stage must be applied before delivery fee and tax stages.");
        }

        BigDecimal subtotal = prev.getProductSubtotal();
        BigDecimal discountAmount = discountEligible
                ? subtotal.multiply(discountRate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP)
                : ZERO;
        BigDecimal discountedSubtotal = subtotal.subtract(discountAmount).setScale(2, RoundingMode.HALF_UP);

        return new K2639217_BillCalculationResult(
                prev.getCategoryId(),
                prev.getCategoryCodePrefix(),
                prev.getCategoryName(),
                subtotal,
                discountRate,
                discountAmount,
                discountedSubtotal,
                prev.getDeliveryFee(),
                prev.getTaxRate(),
                prev.getTaxAmount(),
                discountedSubtotal,
                true,
                false,
                false
        );
    }
}
