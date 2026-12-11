package com.freshmart.service;

import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;

import java.math.BigDecimal;
import java.util.List;

/**
 * Category-level billing Strategy interface (M05).
 * Implementations compute category minimum-order validation, discount,
 * delivery fee, tax, and payable amount from database-backed category rules.
 */
public interface K2639217_CategoryBillingStrategy {

    String getSupportedCategoryPrefix();

    K2639217_CategoryBillingSummary calculateCategory(K2639217_Category category,
                                                      BigDecimal productSubtotal,
                                                      boolean discountEligible,
                                                      List<String> validationErrors);
}
