package com.freshmart.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Stock movement domain model mapping to the {@code stock_movements} database table.
 * Records all inventory changes with full audit trail.
 * 
 * @author Student K2639217
 * @version 1.0.0
 */
public class K2639217_StockMovement {

    /** Unique movement identifier. */
    private long movementId;

    /** Product identifier. */
    private long productId;

    /** Product code (denormalized for easy querying). */
    private String productCode;

    /** Product name (denormalized for easy querying). */
    private String productName;

    /** Category code (denormalized for easy querying). */
    private String categoryCode;

    /** Movement type. */
    public enum MovementType {
        INITIAL_STOCK,
        STOCK_IN,
        STOCK_OUT,
        ADJUSTMENT,
        ORDER_DEDUCTION,
        ORDER_CANCELLATION
    }

    private MovementType movementType;

    /** Previous stock quantity before this movement. */
    private int previousQuantity;

    /** Signed quantity change (positive for STOCK_IN/INITIAL_STOCK, 
     * negative for STOCK_OUT/ADJUSTMENT with decrease, etc.). */
    private int quantityChange;

    /** New stock quantity after this movement. */
    private int newQuantity;

    /** Reason for the movement (e.g., "Initial stock", "Customer purchase", 
     * "Stock adjustment", etc.). */
    private String reason;

    /** Authenticated administrator who performed the movement. */
    private String administrator;

    /** Timestamp of the movement. */
    private LocalDateTime timestamp;

    /** Order reference where applicable (e.g., order ID for ORDER_DEDUCTION/CANCELLATION). */
    private String orderReference;

    // Default constructor
    public K2639217_StockMovement() {
        this.movementId = 0;
        this.productId = 0;
        this.productCode = "";
        this.productName = "";
        this.categoryCode = "";
        this.movementType = MovementType.INITIAL_STOCK;
        this.previousQuantity = 0;
        this.quantityChange = 0;
        this.newQuantity = 0;
        this.reason = "";
        this.administrator = "";
        this.timestamp = LocalDateTime.now();
        this.orderReference = "";
    }

    // Full constructor
    public K2639217_StockMovement(long movementId, long productId, String productCode,
                                   String productName, String categoryCode, MovementType movementType,
                                   int previousQuantity, int quantityChange, int newQuantity,
                                   String reason, String administrator, LocalDateTime timestamp,
                                   String orderReference) {
        this.movementId = movementId;
        this.productId = productId;
        this.productCode = productCode;
        this.productName = productName;
        this.categoryCode = categoryCode;
        this.movementType = movementType;
        this.previousQuantity = previousQuantity;
        this.quantityChange = quantityChange;
        this.newQuantity = newQuantity;
        this.reason = reason;
        this.administrator = administrator;
        this.timestamp = timestamp;
        this.orderReference = orderReference;
    }

    // Getters and Setters
    public long getMovementId() {
        return movementId;
    }

    public void setMovementId(long movementId) {
        this.movementId = movementId;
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

    public void setProductCode(String productCode) {
        this.productCode = productCode;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getCategoryCode() {
        return categoryCode;
    }

    public void setCategoryCode(String categoryCode) {
        this.categoryCode = categoryCode;
    }

    public MovementType getMovementType() {
        return movementType;
    }

    public void setMovementType(MovementType movementType) {
        this.movementType = movementType;
    }

    public int getPreviousQuantity() {
        return previousQuantity;
    }

    public void setPreviousQuantity(int previousQuantity) {
        this.previousQuantity = previousQuantity;
    }

    public int getQuantityChange() {
        return quantityChange;
    }

    public void setQuantityChange(int quantityChange) {
        this.quantityChange = quantityChange;
    }

    public int getNewQuantity() {
        return newQuantity;
    }

    public void setNewQuantity(int newQuantity) {
        this.newQuantity = newQuantity;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public String getAdministrator() {
        return administrator;
    }

    public void setAdministrator(String administrator) {
        this.administrator = administrator;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }

    public String getOrderReference() {
        return orderReference;
    }

    public void setOrderReference(String orderReference) {
        this.orderReference = orderReference;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        K2639217_StockMovement that = (K2639217_StockMovement) o;
        return movementId == that.movementId;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(movementId);
    }

    @Override
    public String toString() {
        return "K2639217_StockMovement{" +
                "movementId=" + movementId +
                ", productId=" + productId +
                ", productCode='" + productCode + '\'' +
                ", productName='" + productName + '\'' +
                ", categoryCode='" + categoryCode + '\'' +
                ", movementType=" + movementType +
                ", previousQuantity=" + previousQuantity +
                ", quantityChange=" + quantityChange +
                ", newQuantity=" + newQuantity +
                ", reason='" + reason + '\'' +
                ", administrator='" + administrator + '\'' +
                ", timestamp=" + timestamp +
                ", orderReference='" + orderReference + '\'' +
                '}';
    }
}