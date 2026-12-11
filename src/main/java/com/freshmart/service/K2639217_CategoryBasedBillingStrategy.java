package com.freshmart.service;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Product;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Cart-level billing strategy orchestrator (M05/M09) implementing confirmed assignment rules
 * and provisional multi-category billing assumptions using BigDecimal (HALF_UP).
 * Groups cart items by category, evaluates overall discount eligibility (> LKR 10,000),
 * and delegates per-category calculation to {@link K2639217_CategoryStrategyRegistry}.
 */
public class K2639217_CategoryBasedBillingStrategy implements K2639217_BillingStrategy {

    public static final BigDecimal DISCOUNT_ELIGIBILITY_THRESHOLD = new BigDecimal("10000.00");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal MAX_DECIMAL_12_2 = new BigDecimal("9999999999.99");
    private static final BigDecimal MAX_DECIMAL_14_2 = new BigDecimal("999999999999.99");

    private final K2639217_CategoryStrategyRegistry strategyRegistry;

    public K2639217_CategoryBasedBillingStrategy() {
        this(K2639217_CategoryStrategyRegistry.createDefault());
    }

    public K2639217_CategoryBasedBillingStrategy(K2639217_CategoryStrategyRegistry strategyRegistry) {
        this.strategyRegistry = Objects.requireNonNull(strategyRegistry, "Category strategy registry must not be null.");
    }

    public K2639217_CategoryStrategyRegistry getStrategyRegistry() {
        return strategyRegistry;
    }

    private static final class CategoryBucket {
        final K2639217_Category category;
        BigDecimal productSubtotal = ZERO;

        CategoryBucket(K2639217_Category category) {
            this.category = category;
        }
    }

    @Override
    public K2639217_BillingResult calculate(List<K2639217_CartItem> items,
                                            Map<Long, K2639217_Category> categoryRulesById) {
        if (items == null || items.isEmpty()) {
            return K2639217_BillingResult.empty(List.of("Shopping cart is empty."));
        }

        List<String> validationErrors = new ArrayList<>();
        Map<Long, CategoryBucket> buckets = new LinkedHashMap<>();
        BigDecimal totalProductSubtotal = ZERO;

        // Step 1-4: Compute line subtotals, validate item inputs/availability, and group by category
        for (K2639217_CartItem item : items) {
            if (item == null || item.getProduct() == null) {
                throw new IllegalArgumentException("Cart item and product reference must not be null.");
            }
            K2639217_Product product = item.getProduct();
            int qty = item.getQuantity();
            if (qty <= 0) {
                throw new IllegalArgumentException("Quantity must be positive for product: " + product.getProductName());
            }

            BigDecimal unitPrice = product.getUnitPrice();
            if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0 || unitPrice.scale() > 2) {
                throw new IllegalArgumentException("Invalid unit price for product: " + product.getProductName());
            }

            K2639217_Category rawCategory = product.getCategory();
            if (rawCategory == null) {
                throw new IllegalArgumentException("Category is missing for product: " + product.getProductName());
            }
            K2639217_Category category = (categoryRulesById != null && categoryRulesById.containsKey(rawCategory.getId()))
                    ? categoryRulesById.get(rawCategory.getId())
                    : rawCategory;
            K2639217_AbstractCategoryBillingStrategy.validateCategoryRules(category);

            // Cart-state validations (preserve items for preview, mark checkout ineligible)
            if (!product.isActive()) {
                validationErrors.add("Product '" + product.getProductName() + "' is no longer active.");
            } else {
                String effectiveStatus = product.computeEffectiveStockStatus();
                if (!"In Stock".equals(effectiveStatus)) {
                    validationErrors.add("Product '" + product.getProductName()
                            + "' is currently " + effectiveStatus + " and cannot be ordered.");
                } else if (qty > product.getStockQuantity()) {
                    validationErrors.add("Requested quantity (" + qty + ") for '"
                            + product.getProductName() + "' exceeds available stock ("
                            + product.getStockQuantity() + ").");
                }
            }
            if (item.isPriceChanged() && !item.isPriceAcknowledged()) {
                validationErrors.add("Price change for '" + product.getProductName()
                        + "' must be acknowledged before checkout.");
            }

            BigDecimal lineSubtotal = unitPrice.multiply(BigDecimal.valueOf(qty))
                    .setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(lineSubtotal, "Line subtotal");

            CategoryBucket bucket = buckets.computeIfAbsent(category.getId(), id -> new CategoryBucket(category));
            bucket.productSubtotal = bucket.productSubtotal.add(lineSubtotal).setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(bucket.productSubtotal, "Category subtotal");

            totalProductSubtotal = totalProductSubtotal.add(lineSubtotal).setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(totalProductSubtotal, MAX_DECIMAL_14_2, "Total product subtotal", "DECIMAL(14,2)");
        }

        // Step 6: Overall discount eligibility strictly greater than LKR 10,000.00
        boolean discountEligible = totalProductSubtotal.compareTo(DISCOUNT_ELIGIBILITY_THRESHOLD) > 0;

        // Steps 5, 7-12: Per-category minimum check, discount, delivery fee, tax, and overall totals
        List<K2639217_CategoryBillingSummary> summaries = new ArrayList<>(buckets.size());
        BigDecimal totalDiscount = ZERO;
        BigDecimal totalDiscountedSubtotal = ZERO;
        BigDecimal totalDeliveryFee = ZERO;
        BigDecimal totalTax = ZERO;
        BigDecimal finalPayableAmount = ZERO;

        for (CategoryBucket bucket : buckets.values()) {
            K2639217_CategoryBillingStrategy categoryStrategy = strategyRegistry.getStrategy(bucket.category);
            K2639217_CategoryBillingSummary summary = categoryStrategy.calculateCategory(
                    bucket.category,
                    bucket.productSubtotal,
                    discountEligible,
                    validationErrors
            );
            validateCategorySummaryContract(bucket, summary);
            summaries.add(summary);

            totalDiscount = totalDiscount.add(summary.getDiscountAmount()).setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(totalDiscount, MAX_DECIMAL_14_2, "Total discount", "DECIMAL(14,2)");
            totalDiscountedSubtotal = totalDiscountedSubtotal.add(summary.getDiscountedProductSubtotal()).setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(totalDiscountedSubtotal, MAX_DECIMAL_14_2, "Total discounted subtotal", "DECIMAL(14,2)");
            totalDeliveryFee = totalDeliveryFee.add(summary.getDeliveryFee()).setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(totalDeliveryFee, MAX_DECIMAL_14_2, "Total delivery fee", "DECIMAL(14,2)");
            totalTax = totalTax.add(summary.getTaxAmount()).setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(totalTax, MAX_DECIMAL_14_2, "Total tax", "DECIMAL(14,2)");
            finalPayableAmount = finalPayableAmount.add(summary.getCategoryPayableAmount()).setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(finalPayableAmount, MAX_DECIMAL_14_2, "Final payable amount", "DECIMAL(14,2)");
        }

        BigDecimal expectedFinalPayable = totalDiscountedSubtotal.add(totalDeliveryFee).add(totalTax);
        if (finalPayableAmount.compareTo(expectedFinalPayable) != 0) {
            throw new IllegalStateException("Aggregate payable amount is inconsistent with discounted subtotal, delivery fee, and tax.");
        }

        boolean checkoutEligible = validationErrors.isEmpty() && !summaries.isEmpty();

        return new K2639217_BillingResult(
                summaries,
                totalProductSubtotal,
                discountEligible,
                totalDiscount,
                totalDiscountedSubtotal,
                totalDeliveryFee,
                totalTax,
                finalPayableAmount,
                validationErrors,
                checkoutEligible
        );
    }

    private void validateCategorySummaryContract(CategoryBucket bucket, K2639217_CategoryBillingSummary summary) {
        if (summary == null) {
            throw new IllegalStateException("Category billing strategy returned null summary for "
                    + bucket.category.getCategoryName() + ".");
        }
        if (summary.getCategoryId() != bucket.category.getId()) {
            throw new IllegalStateException("Category summary ID mismatch for "
                    + bucket.category.getCategoryName() + ".");
        }
        if (summary.getProductSubtotal() == null
                || summary.getDiscountAmount() == null
                || summary.getDiscountedProductSubtotal() == null
                || summary.getDeliveryFee() == null
                || summary.getTaxableAmount() == null
                || summary.getTaxAmount() == null
                || summary.getCategoryPayableAmount() == null
                || summary.getMinimumOrderRequirement() == null
                || summary.getMinimumOrderShortfall() == null) {
            throw new IllegalStateException("Category billing summary contains null monetary values for "
                    + bucket.category.getCategoryName() + ".");
        }
        if (summary.getProductSubtotal().compareTo(bucket.productSubtotal) != 0) {
            throw new IllegalStateException("Category summary subtotal mismatch for "
                    + bucket.category.getCategoryName() + ".");
        }
        if (summary.getDiscountAmount().scale() > 2
                || summary.getDiscountedProductSubtotal().scale() > 2
                || summary.getDeliveryFee().scale() > 2
                || summary.getTaxableAmount().scale() > 2
                || summary.getTaxAmount().scale() > 2
                || summary.getCategoryPayableAmount().scale() > 2) {
            throw new IllegalStateException("Category billing summary monetary values must not exceed 2 decimal places for "
                    + bucket.category.getCategoryName() + ".");
        }
        if (summary.getDiscountAmount().compareTo(BigDecimal.ZERO) < 0
                || summary.getDiscountedProductSubtotal().compareTo(BigDecimal.ZERO) < 0
                || summary.getDeliveryFee().compareTo(BigDecimal.ZERO) < 0
                || summary.getTaxableAmount().compareTo(BigDecimal.ZERO) < 0
                || summary.getTaxAmount().compareTo(BigDecimal.ZERO) < 0
                || summary.getCategoryPayableAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Category billing summary contains negative monetary values for "
                    + bucket.category.getCategoryName() + ".");
        }
        if (summary.getDiscountAmount().compareTo(summary.getProductSubtotal()) > 0) {
            throw new IllegalStateException("Category discount cannot exceed product subtotal for "
                    + bucket.category.getCategoryName() + ".");
        }
        BigDecimal expectedDiscounted = summary.getProductSubtotal().subtract(summary.getDiscountAmount());
        if (summary.getDiscountedProductSubtotal().compareTo(expectedDiscounted) != 0) {
            throw new IllegalStateException("Category discounted subtotal is inconsistent for "
                    + bucket.category.getCategoryName() + ".");
        }
        validateDecimalBounds(summary.getDiscountAmount(), "Category discount amount");
        validateDecimalBounds(summary.getDiscountedProductSubtotal(), "Category discounted subtotal");
        validateDecimalBounds(summary.getDeliveryFee(), "Category delivery fee");
        validateDecimalBounds(summary.getTaxableAmount(), "Category taxable amount");
        validateDecimalBounds(summary.getTaxAmount(), "Category tax amount");
        validateDecimalBounds(summary.getCategoryPayableAmount(), "Category payable amount");
        validateDecimalBounds(summary.getMinimumOrderRequirement(), "Category minimum order requirement");
        validateDecimalBounds(summary.getMinimumOrderShortfall(), "Category minimum order shortfall");
        BigDecimal expectedPayable = summary.getDiscountedProductSubtotal()
                .add(summary.getDeliveryFee())
                .add(summary.getTaxAmount());
        if (summary.getCategoryPayableAmount().compareTo(expectedPayable) != 0) {
            throw new IllegalStateException("Category summary payable total is inconsistent for "
                    + bucket.category.getCategoryName() + ".");
        }
    }

    private void validateDecimalBounds(BigDecimal value, String label) {
        validateDecimalBounds(value, MAX_DECIMAL_12_2, label, "DECIMAL(12,2)");
    }

    private void validateDecimalBounds(BigDecimal value, BigDecimal max, String label, String colType) {
        if (value.compareTo(max) > 0) {
            throw new IllegalArgumentException(label + " exceeds supported database " + colType + " precision.");
        }
    }
}
