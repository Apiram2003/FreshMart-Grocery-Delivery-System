package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Historical category billing snapshot stored in order_category_summaries table.
 */
public class K2639217_OrderCategorySummary {

    private long id;
    private long orderId;
    private long categoryId;
    private String categoryName;
    private BigDecimal subtotal;
    private BigDecimal discount;
    private BigDecimal discountedSubtotal;
    private BigDecimal deliveryFee;
    private BigDecimal taxRate;
    private BigDecimal taxAmount;
    private BigDecimal payableAmount;
    private LocalDateTime createdAt;

    public K2639217_OrderCategorySummary() {
    }

    private static BigDecimal scale2(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : val.setScale(2, RoundingMode.HALF_UP);
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    public long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(long categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public BigDecimal getSubtotal() {
        return subtotal;
    }

    public void setSubtotal(BigDecimal subtotal) {
        this.subtotal = scale2(subtotal);
    }

    public BigDecimal getDiscount() {
        return discount;
    }

    public void setDiscount(BigDecimal discount) {
        this.discount = scale2(discount);
    }

    public BigDecimal getDiscountedSubtotal() {
        return discountedSubtotal;
    }

    public void setDiscountedSubtotal(BigDecimal discountedSubtotal) {
        this.discountedSubtotal = scale2(discountedSubtotal);
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    public void setDeliveryFee(BigDecimal deliveryFee) {
        this.deliveryFee = scale2(deliveryFee);
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = scale2(taxRate);
    }

    public BigDecimal getTaxAmount() {
        return taxAmount;
    }

    public void setTaxAmount(BigDecimal taxAmount) {
        this.taxAmount = scale2(taxAmount);
    }

    public BigDecimal getPayableAmount() {
        return payableAmount;
    }

    public void setPayableAmount(BigDecimal payableAmount) {
        this.payableAmount = scale2(payableAmount);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
