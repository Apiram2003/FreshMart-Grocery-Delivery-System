package com.freshmart.service;

/**
 * Category-specific billing strategy for Dairy Products (prefix: DRY).
 * Reads minimum order, delivery fee, discount rate, and tax rate dynamically
 * from the database-managed {@link com.freshmart.model.K2639217_Category} record.
 */
public class K2639217_DairyBillingStrategy extends K2639217_AbstractCategoryBillingStrategy {

    public static final String CATEGORY_PREFIX = "DRY";

    public K2639217_DairyBillingStrategy() {
        super(CATEGORY_PREFIX);
    }
}
