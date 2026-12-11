package com.freshmart.service;

/**
 * Category-specific billing strategy for Fruits (prefix: FRT).
 * Reads minimum order, delivery fee, discount rate, and tax rate dynamically
 * from the database-managed {@link com.freshmart.model.K2639217_Category} record.
 */
public class K2639217_FruitBillingStrategy extends K2639217_AbstractCategoryBillingStrategy {

    public static final String CATEGORY_PREFIX = "FRT";

    public K2639217_FruitBillingStrategy() {
        super(CATEGORY_PREFIX);
    }
}
