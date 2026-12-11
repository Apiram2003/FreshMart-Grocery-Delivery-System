package com.freshmart.service;

import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Shared abstract base class for category-specific billing strategies (M05).
 * Centralizes BigDecimal (HALF_UP, scale 2) calculation, minimum-order checks,
 * discount-before-tax ordering, delivery-fee application, and bounds validation
 * while reading all rates dynamically from {@link K2639217_Category}.
 */
public abstract class K2639217_AbstractCategoryBillingStrategy implements K2639217_CategoryBillingStrategy {

    public static final String WILDCARD_PREFIX = "*";
    protected static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    protected static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    protected static final BigDecimal MAX_DECIMAL_12_2 = new BigDecimal("9999999999.99");

    private final String supportedPrefix;

    protected K2639217_AbstractCategoryBillingStrategy(String supportedPrefix) {
        if (supportedPrefix == null || supportedPrefix.isBlank()) {
            throw new IllegalArgumentException("Supported category prefix must not be blank.");
        }
        this.supportedPrefix = supportedPrefix.trim().toUpperCase(Locale.ROOT);
    }

    @Override
    public String getSupportedCategoryPrefix() {
        return supportedPrefix;
    }

    @Override
    public K2639217_CategoryBillingSummary calculateCategory(K2639217_Category category,
                                                             BigDecimal productSubtotal,
                                                             boolean discountEligible,
                                                             List<String> validationErrors) {
        Objects.requireNonNull(category, "Category must not be null.");
        Objects.requireNonNull(productSubtotal, "Product subtotal must not be null.");
        Objects.requireNonNull(validationErrors, "Validation errors list must not be null.");

        if (category.getCodePrefix() == null || category.getCodePrefix().isBlank()) {
            throw new IllegalArgumentException("Category code prefix must not be blank.");
        }
        String actualPrefix = category.getCodePrefix().trim().toUpperCase(Locale.ROOT);
        if (!WILDCARD_PREFIX.equals(supportedPrefix) && !supportedPrefix.equals(actualPrefix)) {
            throw new IllegalArgumentException("Strategy for '" + supportedPrefix
                    + "' cannot calculate category '" + actualPrefix + "'.");
        }
        if (productSubtotal.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Category product subtotal cannot be negative.");
        }

        validateCategoryRules(category);

        BigDecimal catSubtotal = productSubtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal minOrder = resolveMinimumOrder(category);
        boolean minMet = catSubtotal.compareTo(minOrder) >= 0;
        BigDecimal shortfall = minMet ? ZERO : minOrder.subtract(catSubtotal).setScale(2, RoundingMode.HALF_UP);

        if (!minMet) {
            validationErrors.add(category.getCategoryName()
                    + " minimum order of LKR " + minOrder.toPlainString()
                    + " not met (current: LKR " + catSubtotal.toPlainString()
                    + ", additional required: LKR " + shortfall.toPlainString() + ").");
        }

        BigDecimal resolvedDiscountRate = resolveDiscountRate(category);
        BigDecimal resolvedDeliveryFee = resolveDeliveryFee(category);
        BigDecimal resolvedTaxRate = resolveTaxRate(category);

        K2639217_BillComponent bill = new K2639217_TaxDecorator(
                new K2639217_DeliveryFeeDecorator(
                        new K2639217_DiscountDecorator(
                                new K2639217_BaseBill(category, catSubtotal),
                                resolvedDiscountRate,
                                discountEligible
                        ),
                        resolvedDeliveryFee
                ),
                resolvedTaxRate
        );

        K2639217_BillCalculationResult result = bill.calculate();
        if (!result.isDiscountApplied() || !result.isDeliveryFeeApplied() || !result.isTaxApplied()) {
            throw new IllegalStateException("Production billing calculation did not complete all Decorator stages.");
        }

        return new K2639217_CategoryBillingSummary(
                result.getCategoryId(),
                result.getCategoryCodePrefix(),
                result.getCategoryName(),
                result.getProductSubtotal(),
                minOrder,
                minMet,
                shortfall,
                result.getDiscountRate(),
                result.getDiscountAmount(),
                result.getDiscountedProductSubtotal(),
                result.getDeliveryFee(),
                result.getTaxRate(),
                result.getDiscountedProductSubtotal(),
                result.getTaxAmount(),
                result.getTotalPayable()
        );
    }

    protected BigDecimal resolveMinimumOrder(K2639217_Category category) {
        return category.getMinimumOrderValue().setScale(2, RoundingMode.HALF_UP);
    }

    protected BigDecimal resolveDeliveryFee(K2639217_Category category) {
        return category.getDeliveryFee().setScale(2, RoundingMode.HALF_UP);
    }

    protected BigDecimal resolveDiscountRate(K2639217_Category category) {
        return category.getDiscountPercentage().setScale(2, RoundingMode.HALF_UP);
    }

    protected BigDecimal resolveTaxRate(K2639217_Category category) {
        return category.getTaxPercentage().setScale(2, RoundingMode.HALF_UP);
    }

    public static void validateCategoryRules(K2639217_Category category) {
        if (category.getMinimumOrderValue() == null
                || category.getMinimumOrderValue().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Category minimum order value cannot be negative: "
                    + category.getCategoryName());
        }
        if (category.getDeliveryFee() == null
                || category.getDeliveryFee().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Category delivery fee cannot be negative: "
                    + category.getCategoryName());
        }
        if (category.getDiscountPercentage() == null
                || category.getDiscountPercentage().compareTo(BigDecimal.ZERO) < 0
                || category.getDiscountPercentage().compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException("Category discount percentage must be between 0 and 100: "
                    + category.getCategoryName());
        }
        if (category.getTaxPercentage() == null
                || category.getTaxPercentage().compareTo(BigDecimal.ZERO) < 0
                || category.getTaxPercentage().compareTo(ONE_HUNDRED) > 0) {
            throw new IllegalArgumentException("Category tax percentage must be between 0 and 100: "
                    + category.getCategoryName());
        }
        validateDecimalBounds(category.getMinimumOrderValue(), "Category minimum order");
        validateDecimalBounds(category.getDeliveryFee(), "Category delivery fee");
    }

    protected static void validateDecimalBounds(BigDecimal value, String label) {
        if (value.compareTo(MAX_DECIMAL_12_2) > 0) {
            throw new IllegalArgumentException(label + " exceeds supported database DECIMAL(12,2) precision.");
        }
    }
}
