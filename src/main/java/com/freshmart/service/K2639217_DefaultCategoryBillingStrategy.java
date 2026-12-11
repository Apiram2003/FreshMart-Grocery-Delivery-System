package com.freshmart.service;

/**
 * Default fallback category billing strategy for additional valid categories
 * not explicitly registered by prefix in {@link K2639217_CategoryStrategyRegistry}.
 * Reads all billing rules dynamically from the supplied {@link com.freshmart.model.K2639217_Category}.
 */
public class K2639217_DefaultCategoryBillingStrategy extends K2639217_AbstractCategoryBillingStrategy {

    public K2639217_DefaultCategoryBillingStrategy() {
        super(WILDCARD_PREFIX);
    }
}
