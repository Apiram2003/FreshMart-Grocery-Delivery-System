package com.freshmart.service;

/**
 * Category-specific billing strategy for Vegetables (prefix: VEG).
 * Reads minimum order, delivery fee, discount rate, and tax rate dynamically
 * from the database-managed {@link com.freshmart.model.K2639217_Category} record.
 */
public class K2639217_VegetableBillingStrategy extends K2639217_AbstractCategoryBillingStrategy {

    public static final String CATEGORY_PREFIX = "VEG";

    public K2639217_VegetableBillingStrategy() {
        super(CATEGORY_PREFIX);
    }
}
