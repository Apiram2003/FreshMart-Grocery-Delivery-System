package com.freshmart.service;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;

import java.util.List;
import java.util.Map;

/**
 * Strategy interface for calculating billing totals, discounts, delivery fees,
 * taxes, and checkout eligibility from cart items and category business rules.
 */
public interface K2639217_BillingStrategy {

    K2639217_BillingResult calculate(List<K2639217_CartItem> items,
                                     Map<Long, K2639217_Category> categoryRulesById);
}
