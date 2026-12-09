package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Category domain model mapping to the {@code categories} database table
 * (id, name, prefix, description, minimum_order, delivery_fee, discount_rate, tax_rate, create_ts, update_ts).
 */
public class K2639217_Category {

    private long id;
    private final String codePrefix;
    private String categoryName;
    private String description;
    private BigDecimal deliveryFee;
    private BigDecimal minimumOrderValue;
    private BigDecimal discountPercentage;
    private BigDecimal taxPercentage;
    private LocalDateTime createTs;
    private LocalDateTime updateTs;

    public static final K2639217_Category VEGETABLES = new K2639217_Category(1L, "VEG", "Vegetables",
            "Fresh vegetables and produce", new BigDecimal("300.00"), new BigDecimal("2000.00"),
            new BigDecimal("5.00"), new BigDecimal("5.00"));

    public static final K2639217_Category FRUITS = new K2639217_Category(2L, "FRT", "Fruits",
            "Fresh fruits and produce", new BigDecimal("350.00"), new BigDecimal("2500.00"),
            new BigDecimal("5.00"), new BigDecimal("5.00"));

    public static final K2639217_Category DAIRY = new K2639217_Category(3L, "DRY", "Dairy",
            "Dairy products and alternatives", new BigDecimal("400.00"), new BigDecimal("3000.00"),
            new BigDecimal("8.00"), new BigDecimal("8.00"));

    public static final K2639217_Category HOUSEHOLD_ESSENTIALS = new K2639217_Category(4L, "HHE", "Household Essentials",
            "Household and daily essential items", new BigDecimal("500.00"), new BigDecimal("4000.00"),
            new BigDecimal("10.00"), new BigDecimal("10.00"));

    public K2639217_Category() {
        this.codePrefix = "";
        this.categoryName = "";
        this.description = "";
        this.deliveryFee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.minimumOrderValue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.discountPercentage = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        this.taxPercentage = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public K2639217_Category(String codePrefix, String categoryName, String description,
                             BigDecimal deliveryFee, BigDecimal minimumOrderValue,
                             BigDecimal discountPercentage, BigDecimal taxPercentage) {
        this(0L, codePrefix, categoryName, description, deliveryFee, minimumOrderValue, discountPercentage, taxPercentage);
    }

    public K2639217_Category(long id, String codePrefix, String categoryName, String description,
                             BigDecimal deliveryFee, BigDecimal minimumOrderValue,
                             BigDecimal discountPercentage, BigDecimal taxPercentage) {
        this.id = id;
        this.codePrefix = codePrefix != null ? codePrefix : "";
        this.categoryName = categoryName;
        this.description = description;
        this.deliveryFee = scale2(deliveryFee);
        this.minimumOrderValue = scale2(minimumOrderValue);
        this.discountPercentage = scale2(discountPercentage);
        this.taxPercentage = scale2(taxPercentage);
    }

    private static BigDecimal scale2(BigDecimal value) {
        return value != null ? value.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public String getCodePrefix() {
        return codePrefix;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public void setDeliveryFee(BigDecimal deliveryFee) {
        this.deliveryFee = scale2(deliveryFee);
    }

    public BigDecimal getMinimumOrderValue() {
        return minimumOrderValue;
    }

    public void setMinimumOrderValue(BigDecimal minimumOrderValue) {
        this.minimumOrderValue = scale2(minimumOrderValue);
    }

    public BigDecimal getDiscountPercentage() {
        return discountPercentage;
    }

    public void setDiscountPercentage(BigDecimal discountPercentage) {
        this.discountPercentage = scale2(discountPercentage);
    }

    public BigDecimal getTaxPercentage() {
        return taxPercentage;
    }

    public void setTaxPercentage(BigDecimal taxPercentage) {
        this.taxPercentage = scale2(taxPercentage);
    }

    public LocalDateTime getCreateTs() {
        return createTs;
    }

    public void setCreateTs(LocalDateTime createTs) {
        this.createTs = createTs;
    }

    public LocalDateTime getUpdateTs() {
        return updateTs;
    }

    public void setUpdateTs(LocalDateTime updateTs) {
        this.updateTs = updateTs;
    }

    public static List<K2639217_Category> getFixedCategories() {
        return List.of(VEGETABLES, FRUITS, DAIRY, HOUSEHOLD_ESSENTIALS);
    }

    public static K2639217_Category fromCodePrefix(String prefix) {
        if (prefix == null) return null;
        switch (prefix.trim().toUpperCase()) {
            case "VEG": return VEGETABLES;
            case "FRT": return FRUITS;
            case "DRY": return DAIRY;
            case "HHE": return HOUSEHOLD_ESSENTIALS;
            default: return null;
        }
    }

    public static K2639217_Category fromName(String name) {
        if (name == null) return null;
        for (K2639217_Category cat : getFixedCategories()) {
            if (cat.categoryName.equalsIgnoreCase(name.trim())) return cat;
        }
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        K2639217_Category that = (K2639217_Category) o;
        return Objects.equals(codePrefix, that.codePrefix);
    }

    @Override
    public int hashCode() {
        return Objects.hash(codePrefix);
    }

    @Override
    public String toString() {
        return "K2639217_Category{id=" + id + ", codePrefix='" + codePrefix + "', categoryName='" + categoryName
                + "', deliveryFee=" + deliveryFee + ", minimumOrderValue=" + minimumOrderValue
                + ", discountPercentage=" + discountPercentage + ", taxPercentage=" + taxPercentage + "}";
    }
}
