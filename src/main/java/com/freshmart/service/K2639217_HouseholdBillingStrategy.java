package com.freshmart.service;

/**
 * Category-specific billing strategy for Household Essentials (prefix: HHE).
 * Reads minimum order, delivery fee, discount rate, and tax rate dynamically
 * from the database-managed {@link com.freshmart.model.K2639217_Category} record.
 */
public class K2639217_HouseholdBillingStrategy extends K2639217_AbstractCategoryBillingStrategy {

    public static final String CATEGORY_PREFIX = "HHE";

    public K2639217_HouseholdBillingStrategy() {
        super(CATEGORY_PREFIX);
    }
}
