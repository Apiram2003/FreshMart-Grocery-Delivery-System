package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Domain model representing a delivery order and its immutable customer,
 * delivery, item, and category billing snapshots (orders table).
 */
public class K2639217_Order {

    public static final String PAYMENT_METHOD_COD = "Cash on Delivery";

    private long orderId;
    private String orderCode;
    private String checkoutToken;
    private long customerId;
    private String customerNic;
    private String customerName;
    private String customerEmail;
    private String customerContact;
    private String deliveryAddress;
    private LocalDate deliveryDate;
    private Long deliverySlotId;
    private String deliverySlotName;
    private LocalTime slotStartTime;
    private LocalTime slotEndTime;
    private String instructions;
    private K2639217_OrderStatus status = K2639217_OrderStatus.CONFIRMED;
    private K2639217_PaymentStatus paymentStatus = K2639217_PaymentStatus.UNPAID;
    private BigDecimal totalProductValue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private BigDecimal totalDiscount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private BigDecimal totalDeliveryFee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private BigDecimal totalTax = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private BigDecimal finalPayable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private LocalDate orderDate;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final List<K2639217_OrderItem> items = new ArrayList<>();
    private final List<K2639217_OrderCategorySummary> categorySummaries = new ArrayList<>();
    private final List<K2639217_OrderStatusHistory> statusHistories = new ArrayList<>();
    private K2639217_OrderCancellation cancellation;
    private K2639217_Payment payment;

    private static BigDecimal scale2(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : val.setScale(2, RoundingMode.HALF_UP);
    }

    public long getOrderId() {
        return orderId;
    }

    public void setOrderId(long orderId) {
        this.orderId = orderId;
    }

    public String getOrderCode() {
        return orderCode;
    }

    public void setOrderCode(String orderCode) {
        this.orderCode = orderCode;
    }

    public String getCheckoutToken() {
        return checkoutToken;
    }

    public void setCheckoutToken(String checkoutToken) {
        this.checkoutToken = checkoutToken;
    }

    public long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(long customerId) {
        this.customerId = customerId;
    }

    public String getCustomerNic() {
        return customerNic;
    }

    public void setCustomerNic(String customerNic) {
        this.customerNic = customerNic;
    }

    public String getCustomerName() {
        return customerName;
    }

    public void setCustomerName(String customerName) {
        this.customerName = customerName;
    }

    public String getCustomerEmail() {
        return customerEmail;
    }

    public void setCustomerEmail(String customerEmail) {
        this.customerEmail = customerEmail;
    }

    public String getCustomerContact() {
        return customerContact;
    }

    public void setCustomerContact(String customerContact) {
        this.customerContact = customerContact;
    }

    public String getDeliveryAddress() {
        return deliveryAddress;
    }

    public void setDeliveryAddress(String deliveryAddress) {
        this.deliveryAddress = deliveryAddress;
    }

    public LocalDate getDeliveryDate() {
        return deliveryDate;
    }

    public void setDeliveryDate(LocalDate deliveryDate) {
        this.deliveryDate = deliveryDate;
    }

    public Long getDeliverySlotId() {
        return deliverySlotId;
    }

    public void setDeliverySlotId(Long deliverySlotId) {
        this.deliverySlotId = deliverySlotId;
    }

    public String getDeliverySlotName() {
        return deliverySlotName;
    }

    public void setDeliverySlotName(String deliverySlotName) {
        this.deliverySlotName = deliverySlotName;
    }

    public LocalTime getSlotStartTime() {
        return slotStartTime;
    }

    public void setSlotStartTime(LocalTime slotStartTime) {
        this.slotStartTime = slotStartTime;
    }

    public LocalTime getSlotEndTime() {
        return slotEndTime;
    }

    public void setSlotEndTime(LocalTime slotEndTime) {
        this.slotEndTime = slotEndTime;
    }

    public String getInstructions() {
        return instructions;
    }

    public void setInstructions(String instructions) {
        this.instructions = instructions;
    }

    public K2639217_OrderStatus getStatus() {
        return status;
    }

    public void setStatus(K2639217_OrderStatus status) {
        this.status = status;
    }

    public K2639217_PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(K2639217_PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public String getPaymentMethod() {
        return PAYMENT_METHOD_COD;
    }

    public BigDecimal getTotalProductValue() {
        return totalProductValue;
    }

    public void setTotalProductValue(BigDecimal totalProductValue) {
        this.totalProductValue = scale2(totalProductValue);
    }

    public BigDecimal getTotalDiscount() {
        return totalDiscount;
    }

    public void setTotalDiscount(BigDecimal totalDiscount) {
        this.totalDiscount = scale2(totalDiscount);
    }

    public BigDecimal getTotalDeliveryFee() {
        return totalDeliveryFee;
    }

    public void setTotalDeliveryFee(BigDecimal totalDeliveryFee) {
        this.totalDeliveryFee = scale2(totalDeliveryFee);
    }

    public BigDecimal getTotalTax() {
        return totalTax;
    }

    public void setTotalTax(BigDecimal totalTax) {
        this.totalTax = scale2(totalTax);
    }

    public BigDecimal getFinalPayable() {
        return finalPayable;
    }

    public void setFinalPayable(BigDecimal finalPayable) {
        this.finalPayable = scale2(finalPayable);
    }

    public BigDecimal getDiscountedProductSubtotal() {
        return totalProductValue.subtract(totalDiscount).setScale(2, RoundingMode.HALF_UP);
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public void setOrderDate(LocalDate orderDate) {
        this.orderDate = orderDate;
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

    public List<K2639217_OrderItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public void setItems(List<K2639217_OrderItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
    }

    public List<K2639217_OrderCategorySummary> getCategorySummaries() {
        return Collections.unmodifiableList(categorySummaries);
    }

    public void setCategorySummaries(List<K2639217_OrderCategorySummary> summaries) {
        categorySummaries.clear();
        if (summaries != null) {
            categorySummaries.addAll(summaries);
        }
    }

    public List<K2639217_OrderStatusHistory> getStatusHistories() {
        return Collections.unmodifiableList(statusHistories);
    }

    public void setStatusHistories(List<K2639217_OrderStatusHistory> histories) {
        statusHistories.clear();
        if (histories != null) {
            statusHistories.addAll(histories);
        }
    }

    public K2639217_OrderCancellation getCancellation() {
        return cancellation;
    }

    public void setCancellation(K2639217_OrderCancellation cancellation) {
        this.cancellation = cancellation;
    }

    public K2639217_Payment getPayment() {
        return payment;
    }

    public void setPayment(K2639217_Payment payment) {
        this.payment = payment;
    }

    public BigDecimal getOutstandingAmount() {
        if (status == K2639217_OrderStatus.CANCELLED || paymentStatus == K2639217_PaymentStatus.PAID) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return finalPayable;
    }

    public boolean isOverdue(LocalDate currentDate, LocalTime currentTime) {
        if (status == K2639217_OrderStatus.DELIVERED || status == K2639217_OrderStatus.CANCELLED) {
            return false;
        }
        if (deliveryDate == null || currentDate == null) {
            return false;
        }
        if (currentDate.isAfter(deliveryDate)) {
            return true;
        }
        return currentDate.isEqual(deliveryDate) && slotEndTime != null
                && currentTime != null && currentTime.isAfter(slotEndTime);
    }
}
