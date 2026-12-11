package com.freshmart.service;

import com.freshmart.model.K2639217_Category;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Concrete Component representing the validated base product subtotal
 * for a single category before discount, delivery fee, or tax decorators (M07).
 */
public final class K2639217_BaseBill implements K2639217_BillComponent {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal MAX_DECIMAL_12_2 = new BigDecimal("9999999999.99");

    private final long categoryId;
    private final String categoryCodePrefix;
    private final String categoryName;
    private final BigDecimal productSubtotal;

    public K2639217_BaseBill(K2639217_Category category, BigDecimal productSubtotal) {
        Objects.requireNonNull(category, "Category must not be null.");
        if (category.getCodePrefix() == null || category.getCodePrefix().isBlank()) {
            throw new IllegalArgumentException("Category code prefix must not be blank.");
        }
        if (category.getCategoryName() == null) {
            throw new IllegalArgumentException("Category name must not be null.");
        }
        if (productSubtotal == null) {
            throw new IllegalArgumentException("Category product subtotal must not be null.");
        }
        if (productSubtotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Category product subtotal cannot be negative.");
        }
        BigDecimal scaled = productSubtotal.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(MAX_DECIMAL_12_2) > 0) {
            throw new IllegalArgumentException("Category product subtotal exceeds supported database DECIMAL(12,2) precision.");
        }
        this.categoryId = category.getId();
        this.categoryCodePrefix = category.getCodePrefix();
        this.categoryName = category.getCategoryName();
        this.productSubtotal = scaled;
    }

    @Override
    public K2639217_BillCalculationResult calculate() {
        return new K2639217_BillCalculationResult(
                categoryId,
                categoryCodePrefix,
                categoryName,
                productSubtotal,
                ZERO,
                ZERO,
                productSubtotal,
                ZERO,
                ZERO,
                ZERO,
                productSubtotal,
                false,
                false,
                false
        );
    }
}
