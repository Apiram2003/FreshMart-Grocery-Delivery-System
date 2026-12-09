package com.freshmart.model;

import java.math.BigDecimal;

/**
 * Category class representing the four fixed FreshMart product categories.
 * Contains category business rules (delivery fees, minimum orders, discounts, taxes).
 * Supports updating category descriptions and rules from the database.
 * 
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_Category {

    private final String codePrefix;
    private String categoryName;
    private String description;
    private BigDecimal deliveryFee;
    private BigDecimal minimumOrderValue;
    private BigDecimal discountPercentage;
    private BigDecimal taxPercentage;

    // Fixed category instances - these should not be modified
    public static final K2639217_Category VEGETABLES = new K2639217_Category("VEG", "Vegetables",
            "Fresh vegetables and produce", BigDecimal.valueOf(300), BigDecimal.valueOf(2000),
            BigDecimal.valueOf(5), BigDecimal.valueOf(5));

    public static final K2639217_Category FRUITS = new K2639217_Category("FRT", "Fruits",
            "Fresh fruits and produce", BigDecimal.valueOf(350), BigDecimal.valueOf(2500),
            BigDecimal.valueOf(5), BigDecimal.valueOf(5));

    public static final K2639217_Category DAIRY = new K2639217_Category("DRY", "Dairy",
            "Dairy products and alternatives", BigDecimal.valueOf(400), BigDecimal.valueOf(3000),
            BigDecimal.valueOf(8), BigDecimal.valueOf(8));

    public static final K2639217_Category HOUSEHOLD_ESSENTIALS = new K2639217_Category("HHE", "Household Essentials",
            "Household and daily essential items", BigDecimal.valueOf(500), BigDecimal.valueOf(4000),
            BigDecimal.valueOf(10), BigDecimal.valueOf(10));

    /**
     * Default constructor (for deserialization).
     */
    public K2639217_Category() {
        this.codePrefix = "";
        this.categoryName = "";
        this.description = "";
        this.deliveryFee = BigDecimal.ZERO;
        this.minimumOrderValue = BigDecimal.ZERO;
        this.discountPercentage = BigDecimal.ZERO;
        this.taxPercentage = BigDecimal.ZERO;
    }

    /**
     * Parameterized constructor.
     * 
     * @param codePrefix The category code prefix (VEG, FRT, DRY, HHE)
     * @param categoryName The category name
     * @param description The category description
     * @param deliveryFee The delivery fee in LKR
     * @param minimumOrderValue The minimum order value in LKR
     * @param discountPercentage The discount percentage
     * @param taxPercentage The tax percentage
     */
    public K2639217_Category(String codePrefix, String categoryName, String description,
                             BigDecimal deliveryFee, BigDecimal minimumOrderValue,
                             BigDecimal discountPercentage, BigDecimal taxPercentage) {
        this.codePrefix = codePrefix;
        this.categoryName = categoryName;
        this.description = description;
        this.deliveryFee = deliveryFee;
        this.minimumOrderValue = minimumOrderValue;
        this.discountPercentage = discountPercentage;
        this.taxPercentage = taxPercentage;
    }

    /** Get the code prefix (e.g., "VEG", "FRT", "DRY", "HHE"). */
    public String getCodePrefix() {
        return codePrefix;
    }

    /** Get the category name. */
    public String getCategoryName() {
        return categoryName;
    }

    /** Set the category name. */
    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    /** Get the description. */
    public String getDescription() {
        return description;
    }

    /** Set the description. */
    public void setDescription(String description) {
        this.description = description;
    }

    /** Get the delivery fee. */
    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    /** Set the delivery fee. */
    public void setDeliveryFee(BigDecimal deliveryFee) {
        this.deliveryFee = deliveryFee;
    }

    /** Get the minimum order value. */
    public BigDecimal getMinimumOrderValue() {
        return minimumOrderValue;
    }

    /** Set the minimum order value. */
    public void setMinimumOrderValue(BigDecimal minimumOrderValue) {
        this.minimumOrderValue = minimumOrderValue;
    }

    /** Get the discount percentage. */
    public BigDecimal getDiscountPercentage() {
        return discountPercentage;
    }

    /** Set the discount percentage. */
    public void setDiscountPercentage(BigDecimal discountPercentage) {
        this.discountPercentage = discountPercentage;
    }

    /** Get the tax percentage. */
    public BigDecimal getTaxPercentage() {
        return taxPercentage;
    }

    /** Set the tax percentage. */
    public void setTaxPercentage(BigDecimal taxPercentage) {
        this.taxPercentage = taxPercentage;
    }

    /** Get the four fixed categories. */
    public static java.util.List<K2639217_Category> getFixedCategories() {
        return java.util.List.of(VEGETABLES, FRUITS, DAIRY, HOUSEHOLD_ESSENTIALS);
    }

    /** Get category by code prefix. */
    public static K2639217_Category fromCodePrefix(String prefix) {
        if (prefix == null) return null;
        switch (prefix.toUpperCase()) {
            case "VEG": return VEGETABLES;
            case "FRT": return FRUITS;
            case "DRY": return DAIRY;
            case "HHE": return HOUSEHOLD_ESSENTIALS;
            default: return null;
        }
    }

    /** Get category by category name. */
    public static K2639217_Category fromName(String name) {
        if (name == null) return null;
        K2639217_Category[] categories = {VEGETABLES, FRUITS, DAIRY, HOUSEHOLD_ESSENTIALS};
        for (K2639217_Category cat : categories) {
            if (cat.categoryName.equalsIgnoreCase(name)) return cat;
        }
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        K2639217_Category that = (K2639217_Category) o;
        return codePrefix.equals(that.codePrefix);
    }

    @Override
    public int hashCode() {
        return codePrefix.hashCode();
    }

    @Override
    public String toString() {
        return "K2639217_Category{" +
                "codePrefix='" + codePrefix + '\'' +
                ", categoryName='" + categoryName + '\'' +
                ", description='" + description + '\'' +
                ", deliveryFee=" + deliveryFee +
                ", minimumOrderValue=" + minimumOrderValue +
                ", discountPercentage=" + discountPercentage +
                ", taxPercentage=" + taxPercentage +
                '}';
    }
}