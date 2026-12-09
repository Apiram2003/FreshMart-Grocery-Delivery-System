package com.freshmart.model;

import java.time.LocalDateTime;

/**
 * Stock movement domain model mapping to the {@code stock_movements} database table
 * (id, product_id, type, quantity, previous_quantity, new_quantity, reason,
 * related_order_id, responsible_user_id, responsible_user, create_ts).
 */
public class K2639217_StockMovement {

    /** Movement type matching the database ENUM. */
    public enum MovementType {
        INITIAL_STOCK,
        STOCK_IN,
        STOCK_OUT,
        ADJUSTMENT,
        ORDER_DEDUCTION,
        ORDER_CANCELLATION
    }

    /** Unique movement identifier (stock_movements.id). */
    private long movementId;

    /** Product identifier (stock_movements.product_id). */
    private long productId;

    /** Product code (populated via JOIN with products). */
    private String productCode;

    /** Product name (populated via JOIN with products). */
    private String productName;

    /** Category prefix code (populated via JOIN with categories). */
    private String categoryCode;

    /** Movement type (stock_movements.type). */
    private MovementType movementType;

    /** Previous stock quantity before this movement (stock_movements.previous_quantity). */
    private int previousQuantity;

    /** Signed quantity change (newQuantity - previousQuantity). */
    private int quantityChange;

    /** Unsigned movement quantity (stock_movements.quantity). */
    private int quantity;

    /** New stock quantity after this movement (stock_movements.new_quantity). */
    private int newQuantity;

    /** Reason for the movement (stock_movements.reason). */
    private String reason;

    /** Optional related order ID (stock_movements.related_order_id). */
    private Long relatedOrderId;

    /** Optional responsible user ID (stock_movements.responsible_user_id). */
    private Long responsibleUserId;

    /** Responsible administrator/user label (stock_movements.responsible_user). */
    private String administrator;

    /** Timestamp of the movement (stock_movements.create_ts). */
    private LocalDateTime timestamp;

    /** Order reference string for display. */
    private String orderReference;

    public K2639217_StockMovement() {
        this.movementType = MovementType.INITIAL_STOCK;
        this.timestamp = LocalDateTime.now();
    }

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
        this.quantity = Math.abs(quantityChange);
        this.newQuantity = newQuantity;
        this.reason = reason;
        this.administrator = administrator;
        this.timestamp = timestamp;
        this.orderReference = orderReference;
    }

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
        this.quantity = Math.abs(quantityChange);
    }

    public int getQuantity() {
        return quantity > 0 ? quantity : Math.abs(quantityChange);
    }

    public void setQuantity(int quantity) {
        this.quantity = Math.abs(quantity);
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

    public Long getRelatedOrderId() {
        return relatedOrderId;
    }

    public void setRelatedOrderId(Long relatedOrderId) {
        this.relatedOrderId = relatedOrderId;
    }

    public Long getResponsibleUserId() {
        return responsibleUserId;
    }

    public void setResponsibleUserId(Long responsibleUserId) {
        this.responsibleUserId = responsibleUserId;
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
        return "K2639217_StockMovement{movementId=" + movementId + ", productId=" + productId
                + ", movementType=" + movementType + ", previousQuantity=" + previousQuantity
                + ", quantityChange=" + quantityChange + ", newQuantity=" + newQuantity
                + ", timestamp=" + timestamp + "}";
    }
}
