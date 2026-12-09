package com.freshmart.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Product domain model mapping to the {@code products} database table.
 * Encapsulates all product attributes with BigDecimal for monetary values.
 * 
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_Product {

    /** Unique internal product identifier. */
    private long productId;

    /** Unique public product code (e.g., VEG0001, FRT0002). */
    private String productCode;

    /** Product name. */
    private String productName;

    /** Product category. */
    private K2639217_Category category;

    /** Unit price in LKR. */
    private BigDecimal unitPrice;

    /** Stock quantity. */
    private int stockQuantity;

    /** Stock status (In Stock, Low Stock, Out of Stock). */
    private String stockStatus;

    /** Low-stock threshold. */
    private int lowStockThreshold;

    /** Unit of measurement. */
    private String unitOfMeasure;

    /** Product description. */
    private String description;

    /** Whether the product is active. */
    private boolean active;

    /** Created timestamp. */
    private LocalDateTime createdAt;

    /** Last updated timestamp. */
    private LocalDateTime updatedAt;

    // Default constructor
    public K2639217_Product() {
        this.lowStockThreshold = 10; // default
        this.active = true;
        this.stockStatus = "Out of Stock";
        this.unitOfMeasure = "PIECE";
    }

    // Full constructor
    public K2639217_Product(long productId, String productCode, String productName,
                            K2639217_Category category, BigDecimal unitPrice,
                            int stockQuantity, String stockStatus, int lowStockThreshold,
                            String unitOfMeasure, String description, boolean active) {
        this.productId = productId;
        this.productCode = productCode;
        this.productName = productName;
        this.category = category;
        this.unitPrice = unitPrice;
        this.stockQuantity = stockQuantity;
        this.stockStatus = stockStatus;
        this.lowStockThreshold = lowStockThreshold;
        this.unitOfMeasure = unitOfMeasure;
        this.description = description;
        this.active = active;
    }

    // Getters and Setters
    public long getProductId() {
        return productId;
    }

    public void setProductId(long productId) {
        this.productId = productId;
    }

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public K2639217_Category getCategory() {
        return category;
    }

    public void setCategory(K2639217_Category category) {
        this.category = category;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(int stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public String getStockStatus() {
        return stockStatus;
    }

    public void setStockStatus(String stockStatus) {
        this.stockStatus = stockStatus;
    }

    public int getLowStockThreshold() {
        return lowStockThreshold;
    }

    public void setLowStockThreshold(int lowStockThreshold) {
        this.lowStockThreshold = lowStockThreshold;
    }

    public String getUnitOfMeasure() {
        return unitOfMeasure;
    }

    public void setUnitOfMeasure(String unitOfMeasure) {
        this.unitOfMeasure = unitOfMeasure;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        K2639217_Product product = (K2639217_Product) o;
        return productId == product.productId && active == product.active &&
                Objects.equals(productCode, product.productCode) &&
                Objects.equals(productName, product.productName) &&
                Objects.equals(description, product.description);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId, productCode, productName, active);
    }

    @Override
    public String toString() {
        return "K2639217_Product{" +
                "productId=" + productId +
                ", productCode='" + productCode + '\'' +
                ", productName='" + productName + '\'' +
                ", category=" + category +
                ", unitPrice=" + unitPrice +
                ", stockQuantity=" + stockQuantity +
                ", stockStatus='" + stockStatus + '\'' +
                ", lowStockThreshold=" + lowStockThreshold +
                ", unitOfMeasure='" + unitOfMeasure + '\'' +
                ", description='" + description + '\'' +
                ", active=" + active +
                '}';
    }
}