package com.freshmart.service;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Concrete Builder for constructing and validating a delivery {@link K2639217_Order}
 * step by step prior to transactional persistence in {@link K2639217_OrderService}.
 */
public class K2639217_DeliveryOrderBuilder implements K2639217_OrderBuilder {

    public static final int MIN_LEAD_DAYS = 1;
    public static final int MAX_LEAD_DAYS = 14;
    private static final String CONTACT_REGEX = "^(?:0\\d{9}|\\+94\\d{9})$";

    private final Clock clock;

    private String checkoutToken;
    private K2639217_Customer customer;
    private String deliveryAddress;
    private String deliveryContact;
    private String instructions;
    private LocalDate deliveryDate;
    private K2639217_DeliveryTimeSlot deliverySlot;
    private List<K2639217_CartItem> items;
    private K2639217_BillingResult billingResult;

    public K2639217_DeliveryOrderBuilder() {
        this(Clock.system(K2639217_OrderService.BUSINESS_ZONE));
    }

    public K2639217_DeliveryOrderBuilder(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "Clock must not be null.");
    }

    static void validateDeliveryDate(LocalDate deliveryDate, Clock clock) {
        if (deliveryDate == null) {
            throw new IllegalArgumentException("Delivery date is required.");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate earliest = today.plusDays(MIN_LEAD_DAYS);
        LocalDate latest = today.plusDays(MAX_LEAD_DAYS);
        if (deliveryDate.isEqual(today)) {
            throw new IllegalArgumentException("Same-day delivery is not allowed. Earliest date: " + earliest + ".");
        }
        if (deliveryDate.isBefore(earliest)) {
            throw new IllegalArgumentException("Delivery date cannot be in the past. Earliest date: " + earliest + ".");
        }
        if (deliveryDate.isAfter(latest)) {
            throw new IllegalArgumentException("Delivery date must be within 14 days (latest: " + latest + ").");
        }
    }

    static void validateDeliveryDetails(String address, String contact, String instructions) {
        if (address == null || address.trim().length() < 5 || address.trim().length() > 500) {
            throw new IllegalArgumentException("Delivery address must be between 5 and 500 characters.");
        }
        if (contact == null || !contact.trim().matches(CONTACT_REGEX)) {
            throw new IllegalArgumentException("Valid Sri Lankan contact number is required (e.g. 0771234567 or +94771234567).");
        }
        if (instructions != null && instructions.length() > 500) {
            throw new IllegalArgumentException("Delivery notes must not exceed 500 characters.");
        }
    }

    @Override
    public K2639217_OrderBuilder reset() {
        this.checkoutToken = null;
        this.customer = null;
        this.deliveryAddress = null;
        this.deliveryContact = null;
        this.instructions = null;
        this.deliveryDate = null;
        this.deliverySlot = null;
        this.items = null;
        this.billingResult = null;
        return this;
    }

    @Override
    public K2639217_OrderBuilder withCheckoutToken(String checkoutToken) {
        if (checkoutToken == null || checkoutToken.isBlank()) {
            throw new IllegalArgumentException("Checkout token is required.");
        }
        this.checkoutToken = checkoutToken.trim();
        return this;
    }

    @Override
    public K2639217_OrderBuilder withCustomer(K2639217_Customer customer) {
        if (customer == null) {
            throw new IllegalArgumentException("Customer profile is required.");
        }
        if (customer.getCustomerId() <= 0) {
            throw new IllegalArgumentException("Valid customer ID is required.");
        }
        if (customer.getFullName() == null || customer.getFullName().isBlank()) {
            throw new IllegalArgumentException("Customer full name is required.");
        }
        if (customer.getEmail() == null || customer.getEmail().isBlank()) {
            throw new IllegalArgumentException("Customer email is required.");
        }
        if (customer.getNic() == null || customer.getNic().isBlank()) {
            throw new IllegalArgumentException("Customer NIC is required.");
        }
        this.customer = customer;
        return this;
    }

    @Override
    public K2639217_OrderBuilder withDeliveryDetails(String deliveryAddress,
                                                     String deliveryContact,
                                                     String instructions) {
        validateDeliveryDetails(deliveryAddress, deliveryContact, instructions);
        this.deliveryAddress = deliveryAddress.trim();
        this.deliveryContact = deliveryContact.trim();
        this.instructions = instructions == null ? null : instructions.trim();
        return this;
    }

    @Override
    public K2639217_OrderBuilder withDeliverySchedule(LocalDate deliveryDate,
                                                      K2639217_DeliveryTimeSlot deliverySlot) {
        validateDeliveryDate(deliveryDate, clock);
        if (deliverySlot == null || !deliverySlot.isActive()) {
            throw new IllegalArgumentException("Selected delivery time slot is invalid or inactive.");
        }
        this.deliveryDate = deliveryDate;
        this.deliverySlot = deliverySlot;
        return this;
    }

    @Override
    public K2639217_OrderBuilder withItems(List<K2639217_CartItem> lockedItems) {
        if (lockedItems == null || lockedItems.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one product.");
        }
        List<K2639217_CartItem> copy = new ArrayList<>(lockedItems.size());
        for (K2639217_CartItem ci : lockedItems) {
            if (ci == null || ci.getProduct() == null) {
                throw new IllegalArgumentException("Order item and product must not be null.");
            }
            if (ci.getQuantity() <= 0) {
                throw new IllegalArgumentException("Order item quantity must be positive.");
            }
            if (ci.getProduct().getUnitPrice() == null
                    || ci.getProduct().getUnitPrice().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Order item unit price must be positive.");
            }
            copy.add(ci);
        }
        this.items = copy;
        return this;
    }

    @Override
    public K2639217_OrderBuilder withBillingSummary(K2639217_BillingResult billingResult) {
        if (billingResult == null) {
            throw new IllegalArgumentException("Billing result is required.");
        }
        if (!billingResult.isCheckoutEligible()) {
            String detail = billingResult.getValidationErrors().isEmpty()
                    ? "Order is not eligible for checkout."
                    : String.join("; ", billingResult.getValidationErrors());
            throw new IllegalArgumentException(detail);
        }
        if (billingResult.getCategorySummaries().isEmpty()) {
            throw new IllegalArgumentException("Billing category summaries must not be empty.");
        }
        this.billingResult = billingResult;
        return this;
    }

    @Override
    public K2639217_Order build() {
        List<String> missing = new ArrayList<>();
        if (checkoutToken == null) {
            missing.add("checkoutToken");
        }
        if (customer == null) {
            missing.add("customer");
        }
        if (deliveryAddress == null || deliveryContact == null) {
            missing.add("deliveryDetails");
        }
        if (deliveryDate == null || deliverySlot == null) {
            missing.add("deliverySchedule");
        }
        if (items == null || items.isEmpty()) {
            missing.add("items");
        }
        if (billingResult == null) {
            missing.add("billingSummary");
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Cannot build order; missing required steps: " + String.join(", ", missing) + ".");
        }

        BigDecimal itemsTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        List<K2639217_OrderItem> orderItems = new ArrayList<>(items.size());
        for (K2639217_CartItem ci : items) {
            K2639217_Product p = ci.getProduct();
            BigDecimal lineSubtotal = ci.getItemSubtotal();
            itemsTotal = itemsTotal.add(lineSubtotal).setScale(2, RoundingMode.HALF_UP);

            K2639217_OrderItem oi = new K2639217_OrderItem();
            oi.setProductId(p.getProductId());
            oi.setProductCode(p.getProductCode());
            oi.setProductName(p.getProductName());
            oi.setCategoryId(p.getCategory() != null ? p.getCategory().getId() : null);
            oi.setCategoryName(p.getCategory() != null ? p.getCategory().getCategoryName() : null);
            oi.setUnitPrice(p.getUnitPrice());
            oi.setQuantity(ci.getQuantity());
            oi.setUnitOfMeasurement(p.getUnitOfMeasure());
            oi.setDiscount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            oi.setSubtotal(lineSubtotal);
            orderItems.add(oi);
        }

        if (itemsTotal.compareTo(billingResult.getTotalProductSubtotal()) != 0) {
            throw new IllegalStateException("Order items subtotal (LKR " + itemsTotal.toPlainString()
                    + ") does not match billing product subtotal (LKR "
                    + billingResult.getTotalProductSubtotal().toPlainString() + ").");
        }

        List<K2639217_OrderCategorySummary> catSummaries = new ArrayList<>(billingResult.getCategorySummaries().size());
        for (K2639217_CategoryBillingSummary cs : billingResult.getCategorySummaries()) {
            K2639217_OrderCategorySummary ocs = new K2639217_OrderCategorySummary();
            ocs.setCategoryId(cs.getCategoryId());
            ocs.setCategoryName(cs.getCategoryName());
            ocs.setSubtotal(cs.getProductSubtotal());
            ocs.setDiscount(cs.getDiscountAmount());
            ocs.setDiscountedSubtotal(cs.getDiscountedProductSubtotal());
            ocs.setDeliveryFee(cs.getDeliveryFee());
            ocs.setTaxRate(cs.getTaxRate());
            ocs.setTaxAmount(cs.getTaxAmount());
            ocs.setPayableAmount(cs.getCategoryPayableAmount());
            catSummaries.add(ocs);
        }

        K2639217_Order order = new K2639217_Order();
        order.setCheckoutToken(checkoutToken);
        order.setCustomerId(customer.getCustomerId());
        order.setCustomerNic(customer.getNic());
        order.setCustomerName(customer.getFullName());
        order.setCustomerEmail(customer.getEmail());
        order.setCustomerContact(deliveryContact);
        order.setDeliveryAddress(deliveryAddress);
        order.setDeliveryDate(deliveryDate);
        order.setDeliverySlotId(deliverySlot.getId());
        order.setDeliverySlotName(deliverySlot.getSlotName());
        order.setSlotStartTime(deliverySlot.getStartTime());
        order.setSlotEndTime(deliverySlot.getEndTime());
        order.setInstructions(instructions);
        order.setStatus(K2639217_OrderStatus.CONFIRMED);
        order.setPaymentStatus(K2639217_PaymentStatus.UNPAID);
        order.setTotalProductValue(billingResult.getTotalProductSubtotal());
        order.setTotalDiscount(billingResult.getTotalDiscount());
        order.setTotalDeliveryFee(billingResult.getTotalDeliveryFee());
        order.setTotalTax(billingResult.getTotalTax());
        order.setFinalPayable(billingResult.getFinalPayableAmount());
        order.setItems(orderItems);
        order.setCategorySummaries(catSummaries);
        return order;
    }
}
