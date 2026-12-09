package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Product domain model mapping to the {@code products} database table.
 * Supports immutable public product codes, BigDecimal pricing, soft deletion,
 * and restrictive-only manual stock status overrides.
 */
public class K2639217_Product {

    public static final int DEFAULT_LOW_STOCK_THRESHOLD = 10;

    /** Unique internal product identifier (products.id). */
    private long productId;

    /** Immutable public product code (products.code, e.g., VEG0001). */
    private String productCode;

    /** Product name (products.name). */
    private String productName;

    /** Product category (products.category_id -> categories). */
    private K2639217_Category category;

    /** Unit price in LKR (products.unit_price DECIMAL(12,2)). */
    private BigDecimal unitPrice;

    /** Current stock quantity (products.stock_quantity INT UNSIGNED). */
    private int stockQuantity;

    /** Stock status (products.stock_status ENUM('IN_STOCK', 'LOW_STOCK', 'OUT_OF_STOCK')). */
    private String stockStatus;

    /** Configurable low-stock threshold (products.low_stock_threshold, default 10). */
    private int lowStockThreshold;

    /** Persistent manual stock status override (products.manual_stock_status_override). */
    private String manualStockStatusOverride;

    /** Unit of measurement (products.unit_of_measurement). */
    private String unitOfMeasure;

    /** Product description (products.description). */
    private String description;

    /** Soft deletion flag (products.soft_delete: false = active, true = soft-deleted). */
    private boolean softDelete;

    /** Creation timestamp (products.create_ts). */
    private LocalDateTime createdAt;

    /** Last update timestamp (products.update_ts). */
    private LocalDateTime updatedAt;

    public K2639217_Product() {
        this.lowStockThreshold = DEFAULT_LOW_STOCK_THRESHOLD;
        this.softDelete = false;
        this.stockStatus = "Out of Stock";
        this.unitOfMeasure = "PIECE";
    }

    public K2639217_Product(long productId, String productCode, String productName,
                            K2639217_Category category, BigDecimal unitPrice,
                            int stockQuantity, String stockStatus, int lowStockThreshold,
                            String unitOfMeasure, String description, boolean active) {
        this.productId = productId;
        this.productCode = productCode;
        this.productName = productName;
        this.category = category;
        this.unitPrice = unitPrice != null ? unitPrice.setScale(2, RoundingMode.HALF_UP) : null;
        this.stockQuantity = stockQuantity;
        this.stockStatus = stockStatus;
        this.lowStockThreshold = lowStockThreshold;
        this.unitOfMeasure = unitOfMeasure;
        this.description = description;
        this.softDelete = !active;
    }

    public long getProductId() {
        return productId;
    }

    public void setProductId(long productId) {
        this.productId = productId;
    }

    public String getProductCode() {
        return productCode;
    }

    /** Sets the public product code; immutable once a non-blank code is assigned. */
    public void setProductCode(String productCode) {
        if (this.productCode != null && !this.productCode.isBlank()
                && !Objects.equals(this.productCode, productCode)) {
            throw new IllegalStateException("Product code is immutable once assigned.");
        }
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
        if (stockQuantity < 0) {
            throw new IllegalArgumentException("Stock quantity must not be negative.");
        }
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
        if (lowStockThreshold < 0) {
            throw new IllegalArgumentException("Low stock threshold must not be negative.");
        }
        this.lowStockThreshold = lowStockThreshold;
    }

    public String getManualStockStatusOverride() {
        return manualStockStatusOverride;
    }

    public void setManualStockStatusOverride(String manualStockStatusOverride) {
        this.manualStockStatusOverride = manualStockStatusOverride;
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

    public boolean isSoftDelete() {
        return softDelete;
    }

    public void setSoftDelete(boolean softDelete) {
        this.softDelete = softDelete;
    }

    /** Convenience inverse of {@link #isSoftDelete()}. */
    public boolean isActive() {
        return !softDelete;
    }

    /** Convenience inverse of {@link #setSoftDelete(boolean)}. */
    public void setActive(boolean active) {
        this.softDelete = !active;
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

    /**
     * Computes effective display stock status ("In Stock", "Low Stock", "Out of Stock"),
     * ensuring manual overrides can only make availability more restrictive.
     */
    public String computeEffectiveStockStatus() {
        if (softDelete || stockQuantity <= 0) {
            return "Out of Stock";
        }
        int naturalRank = stockQuantity <= lowStockThreshold ? 1 : 2;
        int effectiveRank = naturalRank;
        if (manualStockStatusOverride != null && !manualStockStatusOverride.isBlank()) {
            int overrideRank = statusRank(manualStockStatusOverride);
            if (overrideRank >= 0) {
                effectiveRank = Math.min(naturalRank, overrideRank);
            }
        }
        return rankToDisplay(effectiveRank);
    }

    /** Converts a display or enum stock status string to the DB ENUM value ('IN_STOCK', 'LOW_STOCK', 'OUT_OF_STOCK'). */
    public static String toDbStockStatus(String status) {
        if (status == null || status.isBlank()) {
            return "OUT_OF_STOCK";
        }
        String normalized = status.trim().toUpperCase().replace(' ', '_');
        switch (normalized) {
            case "IN_STOCK": return "IN_STOCK";
            case "LOW_STOCK": return "LOW_STOCK";
            default: return "OUT_OF_STOCK";
        }
    }

    /** Converts a DB ENUM stock status value to display text ('In Stock', 'Low Stock', 'Out of Stock'). */
    public static String fromDbStockStatus(String dbStatus) {
        if (dbStatus == null || dbStatus.isBlank()) {
            return "Out of Stock";
        }
        switch (dbStatus.trim().toUpperCase()) {
            case "IN_STOCK": return "In Stock";
            case "LOW_STOCK": return "Low Stock";
            default: return "Out of Stock";
        }
    }

    private static int statusRank(String status) {
        String normalized = status.trim().toUpperCase().replace(' ', '_');
        switch (normalized) {
            case "OUT_OF_STOCK": return 0;
            case "LOW_STOCK": return 1;
            case "IN_STOCK": return 2;
            default: return -1;
        }
    }

    private static String rankToDisplay(int rank) {
        switch (rank) {
            case 2: return "In Stock";
            case 1: return "Low Stock";
            default: return "Out of Stock";
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        K2639217_Product product = (K2639217_Product) o;
        return productId == product.productId
                && softDelete == product.softDelete
                && Objects.equals(productCode, product.productCode)
                && Objects.equals(productName, product.productName)
                && Objects.equals(description, product.description);
    }

    @Override
    public int hashCode() {
        return Objects.hash(productId, productCode, productName, softDelete);
    }

    @Override
    public String toString() {
        return "K2639217_Product{productId=" + productId + ", productCode='" + productCode + "'"
                + ", productName='" + productName + "', unitPrice=" + unitPrice
                + ", stockQuantity=" + stockQuantity + ", stockStatus='" + stockStatus + "'"
                + ", active=" + isActive() + "}";
    }
}
