package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Domain model representing a generated invoice snapshot (invoices table)
 * enriched with immutable order, delivery, item, and category billing snapshots.
 */
public class K2639217_Invoice {

    private long invoiceId;
    private long orderId;
    private String orderCode;
    private String invoiceNumber;
    private long customerId;
    private String customerNic;
    private String customerName;
    private String customerEmail;
    private String customerContact;
    private String deliveryAddress;
    private LocalDate deliveryDate;
    private String deliverySlotName;
    private BigDecimal totalProductValue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private BigDecimal totalDiscount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private BigDecimal totalDeliveryFee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private BigDecimal totalTax = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private BigDecimal finalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private K2639217_OrderStatus orderStatus = K2639217_OrderStatus.CONFIRMED;
    private K2639217_PaymentStatus paymentStatus = K2639217_PaymentStatus.UNPAID;
    private K2639217_OrderCancellation cancellation;
    private K2639217_Payment payment;
    private LocalDateTime issueTimestamp;
    private String templateVersion = "v1.0";
    private String pdfPath;
    private LocalDateTime createdAt;
    private final List<K2639217_OrderItem> items = new ArrayList<>();
    private final List<K2639217_OrderCategorySummary> categorySummaries = new ArrayList<>();

    private static BigDecimal scale2(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : val.setScale(2, RoundingMode.HALF_UP);
    }

    public long getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(long invoiceId) {
        this.invoiceId = invoiceId;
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

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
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

    public String getDeliverySlotName() {
        return deliverySlotName;
    }

    public void setDeliverySlotName(String deliverySlotName) {
        this.deliverySlotName = deliverySlotName;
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

    public BigDecimal getDiscountedProductSubtotal() {
        return totalProductValue.subtract(totalDiscount).setScale(2, RoundingMode.HALF_UP);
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

    public BigDecimal getFinalAmount() {
        return finalAmount;
    }

    public void setFinalAmount(BigDecimal finalAmount) {
        this.finalAmount = scale2(finalAmount);
    }

    public String getPaymentMethod() {
        return K2639217_Order.PAYMENT_METHOD_COD;
    }

    public K2639217_PaymentStatus getPaymentStatus() {
        return paymentStatus;
    }

    public void setPaymentStatus(K2639217_PaymentStatus paymentStatus) {
        this.paymentStatus = paymentStatus;
    }

    public LocalDateTime getIssueTimestamp() {
        return issueTimestamp;
    }

    public void setIssueTimestamp(LocalDateTime issueTimestamp) {
        this.issueTimestamp = issueTimestamp;
    }

    public String getTemplateVersion() {
        return templateVersion;
    }

    public void setTemplateVersion(String templateVersion) {
        this.templateVersion = templateVersion;
    }

    public String getPdfPath() {
        return pdfPath;
    }

    public void setPdfPath(String pdfPath) {
        this.pdfPath = pdfPath;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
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

    public K2639217_OrderStatus getOrderStatus() {
        return orderStatus;
    }

    public void setOrderStatus(K2639217_OrderStatus orderStatus) {
        this.orderStatus = orderStatus;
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
        if (orderStatus == K2639217_OrderStatus.CANCELLED || paymentStatus == K2639217_PaymentStatus.PAID) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return finalAmount;
    }
}
