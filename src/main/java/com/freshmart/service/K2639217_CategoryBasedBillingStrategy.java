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

/**
 * Category-based billing strategy implementing confirmed assignment rules
 * and provisional multi-category billing assumptions using BigDecimal (HALF_UP).
 * Reads all rates, minimum orders, and delivery fees dynamically from Category data.
 */
public class K2639217_CategoryBasedBillingStrategy implements K2639217_BillingStrategy {

    public static final BigDecimal DISCOUNT_ELIGIBILITY_THRESHOLD = new BigDecimal("10000.00");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal MAX_DECIMAL_12_2 = new BigDecimal("9999999999.99");
    private static final BigDecimal MAX_DECIMAL_14_2 = new BigDecimal("999999999999.99");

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
            validateCategoryRules(category);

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
            K2639217_Category cat = bucket.category;
            BigDecimal catSubtotal = bucket.productSubtotal;
            BigDecimal minOrder = cat.getMinimumOrderValue().setScale(2, RoundingMode.HALF_UP);
            boolean minMet = catSubtotal.compareTo(minOrder) >= 0;
            BigDecimal shortfall = minMet ? ZERO : minOrder.subtract(catSubtotal).setScale(2, RoundingMode.HALF_UP);

            if (!minMet) {
                validationErrors.add(cat.getCategoryName()
                        + " minimum order of LKR " + minOrder.toPlainString()
                        + " not met (current: LKR " + catSubtotal.toPlainString()
                        + ", additional required: LKR " + shortfall.toPlainString() + ").");
            }

            BigDecimal discountRate = cat.getDiscountPercentage().setScale(2, RoundingMode.HALF_UP);
            BigDecimal discountAmount = discountEligible
                    ? catSubtotal.multiply(discountRate).divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP)
                    : ZERO;

            BigDecimal discountedCatSubtotal = catSubtotal.subtract(discountAmount)
                    .setScale(2, RoundingMode.HALF_UP);

            BigDecimal deliveryFee = cat.getDeliveryFee().setScale(2, RoundingMode.HALF_UP);
            BigDecimal taxableAmount = discountedCatSubtotal;
            BigDecimal taxRate = cat.getTaxPercentage().setScale(2, RoundingMode.HALF_UP);
            BigDecimal taxAmount = taxableAmount.multiply(taxRate)
                    .divide(ONE_HUNDRED, 2, RoundingMode.HALF_UP);

            BigDecimal categoryPayable = discountedCatSubtotal
                    .add(deliveryFee)
                    .add(taxAmount)
                    .setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(categoryPayable, "Category payable amount");

            summaries.add(new K2639217_CategoryBillingSummary(
                    cat.getId(),
                    cat.getCodePrefix(),
                    cat.getCategoryName(),
                    catSubtotal,
                    minOrder,
                    minMet,
                    shortfall,
                    discountRate,
                    discountAmount,
                    discountedCatSubtotal,
                    deliveryFee,
                    taxRate,
                    taxableAmount,
                    taxAmount,
                    categoryPayable
            ));

            totalDiscount = totalDiscount.add(discountAmount).setScale(2, RoundingMode.HALF_UP);
            totalDiscountedSubtotal = totalDiscountedSubtotal.add(discountedCatSubtotal).setScale(2, RoundingMode.HALF_UP);
            totalDeliveryFee = totalDeliveryFee.add(deliveryFee).setScale(2, RoundingMode.HALF_UP);
            totalTax = totalTax.add(taxAmount).setScale(2, RoundingMode.HALF_UP);
            finalPayableAmount = finalPayableAmount.add(categoryPayable).setScale(2, RoundingMode.HALF_UP);
            validateDecimalBounds(finalPayableAmount, MAX_DECIMAL_14_2, "Final payable amount", "DECIMAL(14,2)");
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

    private void validateCategoryRules(K2639217_Category category) {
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

    private void validateDecimalBounds(BigDecimal value, String label) {
        validateDecimalBounds(value, MAX_DECIMAL_12_2, label, "DECIMAL(12,2)");
    }

    private void validateDecimalBounds(BigDecimal value, BigDecimal max, String label, String colType) {
        if (value.compareTo(max) > 0) {
            throw new IllegalArgumentException(label + " exceeds supported database " + colType + " precision.");
        }
    }
}
