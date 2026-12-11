package com.freshmart.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Concrete Decorator applying the single per-category delivery fee stage (M07).
 * Must wrap a component whose discount stage is completed, and keeps
 * delivery fee excluded from {@code discountedProductSubtotal}.
 */
public final class K2639217_DeliveryFeeDecorator extends K2639217_BillDecorator {

    private static final BigDecimal MAX_DECIMAL_12_2 = new BigDecimal("9999999999.99");

    private final BigDecimal deliveryFee;

    public K2639217_DeliveryFeeDecorator(K2639217_BillComponent wrappedComponent,
                                         BigDecimal deliveryFee) {
        super(wrappedComponent);
        if (deliveryFee == null || deliveryFee.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Category delivery fee cannot be negative.");
        }
        BigDecimal scaled = deliveryFee.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(MAX_DECIMAL_12_2) > 0) {
            throw new IllegalArgumentException("Category delivery fee exceeds supported database DECIMAL(12,2) precision.");
        }
        this.deliveryFee = scaled;
    }

    @Override
    public K2639217_BillCalculationResult calculate() {
        K2639217_BillCalculationResult prev = calculateWrapped();
        if (!prev.isDiscountApplied()) {
            throw new IllegalStateException("Delivery fee stage requires discount stage to be applied first.");
        }
        if (prev.isDeliveryFeeApplied()) {
            throw new IllegalStateException("Delivery fee stage has already been applied.");
        }
        if (prev.isTaxApplied()) {
            throw new IllegalStateException("Delivery fee stage must be applied before tax stage.");
        }

        BigDecimal totalPayable = prev.getTotalPayable().add(deliveryFee).setScale(2, RoundingMode.HALF_UP);

        return new K2639217_BillCalculationResult(
                prev.getCategoryId(),
                prev.getCategoryCodePrefix(),
                prev.getCategoryName(),
                prev.getProductSubtotal(),
                prev.getDiscountRate(),
                prev.getDiscountAmount(),
                prev.getDiscountedProductSubtotal(),
                deliveryFee,
                prev.getTaxRate(),
                prev.getTaxAmount(),
                totalPayable,
                true,
                true,
                false
        );
    }
}
