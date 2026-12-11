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
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Concrete Builder for constructing and validating a delivery {@link K2639217_Order}
 * step by step prior to transactional persistence in {@link K2639217_OrderService}.
 */
public class K2639217_DeliveryOrderBuilder implements K2639217_OrderBuilder {

    public static final int MIN_LEAD_DAYS = 1;
    public static final int MAX_LEAD_DAYS = 14;
    private static final String CONTACT_REGEX = "^(?:0\\d{9}|\\+94\\d{9})$";
    private static final BigDecimal MAX_DECIMAL_12_2 = new BigDecimal("9999999999.99");
    private static final BigDecimal MAX_DECIMAL_14_2 = new BigDecimal("999999999999.99");

    private static final class CustomerSnapshot {
        final long customerId;
        final String nic;
        final String fullName;
        final String email;

        CustomerSnapshot(long customerId, String nic, String fullName, String email) {
            this.customerId = customerId;
            this.nic = nic;
            this.fullName = fullName;
            this.email = email;
        }
    }

    private static final class DeliverySlotSnapshot {
        final long slotId;
        final String slotName;
        final LocalTime startTime;
        final LocalTime endTime;

        DeliverySlotSnapshot(long slotId, String slotName, LocalTime startTime, LocalTime endTime) {
            this.slotId = slotId;
            this.slotName = slotName;
            this.startTime = startTime;
            this.endTime = endTime;
        }
    }

    private static final class ItemSnapshot {
        final long productId;
        final String productCode;
        final String productName;
        final long categoryId;
        final String categoryName;
        final BigDecimal unitPrice;
        final int quantity;
        final String unitOfMeasure;
        final BigDecimal lineSubtotal;

        ItemSnapshot(long productId, String productCode, String productName,
                     long categoryId, String categoryName, BigDecimal unitPrice,
                     int quantity, String unitOfMeasure, BigDecimal lineSubtotal) {
            this.productId = productId;
            this.productCode = productCode;
            this.productName = productName;
            this.categoryId = categoryId;
            this.categoryName = categoryName;
            this.unitPrice = unitPrice;
            this.quantity = quantity;
            this.unitOfMeasure = unitOfMeasure;
            this.lineSubtotal = lineSubtotal;
        }
    }

    private static final class CategorySummarySnapshot {
        final long categoryId;
        final String categoryName;
        final BigDecimal productSubtotal;
        final BigDecimal discountAmount;
        final BigDecimal discountedProductSubtotal;
        final BigDecimal deliveryFee;
        final BigDecimal taxRate;
        final BigDecimal taxAmount;
        final BigDecimal categoryPayableAmount;

        CategorySummarySnapshot(long categoryId, String categoryName,
                                BigDecimal productSubtotal, BigDecimal discountAmount,
                                BigDecimal discountedProductSubtotal, BigDecimal deliveryFee,
                                BigDecimal taxRate, BigDecimal taxAmount, BigDecimal categoryPayableAmount) {
            this.categoryId = categoryId;
            this.categoryName = categoryName;
            this.productSubtotal = productSubtotal;
            this.discountAmount = discountAmount;
            this.discountedProductSubtotal = discountedProductSubtotal;
            this.deliveryFee = deliveryFee;
            this.taxRate = taxRate;
            this.taxAmount = taxAmount;
            this.categoryPayableAmount = categoryPayableAmount;
        }
    }

    private static final class BillingSnapshot {
        final BigDecimal totalProductSubtotal;
        final BigDecimal totalDiscount;
        final BigDecimal discountedProductSubtotal;
        final BigDecimal totalDeliveryFee;
        final BigDecimal totalTax;
        final BigDecimal finalPayableAmount;
        final List<CategorySummarySnapshot> categorySummaries;

        BillingSnapshot(BigDecimal totalProductSubtotal, BigDecimal totalDiscount,
                        BigDecimal discountedProductSubtotal, BigDecimal totalDeliveryFee,
                        BigDecimal totalTax, BigDecimal finalPayableAmount,
                        List<CategorySummarySnapshot> categorySummaries) {
            this.totalProductSubtotal = totalProductSubtotal;
            this.totalDiscount = totalDiscount;
            this.discountedProductSubtotal = discountedProductSubtotal;
            this.totalDeliveryFee = totalDeliveryFee;
            this.totalTax = totalTax;
            this.finalPayableAmount = finalPayableAmount;
            this.categorySummaries = categorySummaries;
        }
    }

    private final Clock clock;

    private String checkoutToken;
    private CustomerSnapshot customerSnapshot;
    private String deliveryAddress;
    private String deliveryContact;
    private String instructions;
    private LocalDate deliveryDate;
    private DeliverySlotSnapshot deliverySlotSnapshot;
    private List<ItemSnapshot> itemSnapshots;
    private BillingSnapshot billingSnapshot;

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
        this.customerSnapshot = null;
        this.deliveryAddress = null;
        this.deliveryContact = null;
        this.instructions = null;
        this.deliveryDate = null;
        this.deliverySlotSnapshot = null;
        this.itemSnapshots = null;
        this.billingSnapshot = null;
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
        this.customerSnapshot = new CustomerSnapshot(
                customer.getCustomerId(),
                customer.getNic().trim(),
                customer.getFullName().trim(),
                customer.getEmail().trim()
        );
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
        this.deliverySlotSnapshot = new DeliverySlotSnapshot(
                deliverySlot.getId(),
                deliverySlot.getSlotName(),
                deliverySlot.getStartTime(),
                deliverySlot.getEndTime()
        );
        return this;
    }

    @Override
    public K2639217_OrderBuilder withItems(List<K2639217_CartItem> lockedItems) {
        if (lockedItems == null || lockedItems.isEmpty()) {
            throw new IllegalArgumentException("Order must contain at least one product.");
        }
        List<ItemSnapshot> snapshots = new ArrayList<>(lockedItems.size());
        for (K2639217_CartItem ci : lockedItems) {
            if (ci == null || ci.getProduct() == null) {
                throw new IllegalArgumentException("Order item and product must not be null.");
            }
            K2639217_Product p = ci.getProduct();
            if (ci.getQuantity() <= 0) {
                throw new IllegalArgumentException("Order item quantity must be positive.");
            }
            if (p.getUnitPrice() == null || p.getUnitPrice().compareTo(BigDecimal.ZERO) <= 0 || p.getUnitPrice().scale() > 2) {
                throw new IllegalArgumentException("Order item unit price must be positive.");
            }
            if (p.getCategory() == null || p.getCategory().getId() <= 0) {
                throw new IllegalArgumentException("Order item category is required.");
            }
            BigDecimal unitPrice = p.getUnitPrice().setScale(2, RoundingMode.HALF_UP);
            BigDecimal lineSubtotal = unitPrice.multiply(BigDecimal.valueOf(ci.getQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            if (lineSubtotal.compareTo(MAX_DECIMAL_12_2) > 0) {
                throw new IllegalArgumentException("Order item subtotal exceeds supported database DECIMAL(12,2) precision.");
            }
            snapshots.add(new ItemSnapshot(
                    p.getProductId(),
                    p.getProductCode(),
                    p.getProductName(),
                    p.getCategory().getId(),
                    p.getCategory().getCategoryName(),
                    unitPrice,
                    ci.getQuantity(),
                    p.getUnitOfMeasure(),
                    lineSubtotal
            ));
        }
        this.itemSnapshots = snapshots;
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
        List<K2639217_CategoryBillingSummary> rawSummaries = billingResult.getCategorySummaries();
        if (rawSummaries == null || rawSummaries.isEmpty()) {
            throw new IllegalArgumentException("Billing category summaries must not be empty.");
        }

        BigDecimal totalProductSubtotal = requireMonetary(billingResult.getTotalProductSubtotal(), "Total product subtotal", MAX_DECIMAL_14_2);
        BigDecimal totalDiscount = requireMonetary(billingResult.getTotalDiscount(), "Total discount", MAX_DECIMAL_14_2);
        BigDecimal discountedProductSubtotal = requireMonetary(billingResult.getDiscountedProductSubtotal(), "Total discounted subtotal", MAX_DECIMAL_14_2);
        BigDecimal totalDeliveryFee = requireMonetary(billingResult.getTotalDeliveryFee(), "Total delivery fee", MAX_DECIMAL_14_2);
        BigDecimal totalTax = requireMonetary(billingResult.getTotalTax(), "Total tax", MAX_DECIMAL_14_2);
        BigDecimal finalPayableAmount = requireMonetary(billingResult.getFinalPayableAmount(), "Final payable amount", MAX_DECIMAL_14_2);

        List<CategorySummarySnapshot> summarySnapshots = new ArrayList<>(rawSummaries.size());
        Map<Long, CategorySummarySnapshot> seenCategories = new LinkedHashMap<>();

        BigDecimal sumSubtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumDiscount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumDiscounted = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumDelivery = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumTax = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal sumPayable = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (K2639217_CategoryBillingSummary cs : rawSummaries) {
            if (cs == null || cs.getCategoryId() <= 0) {
                throw new IllegalArgumentException("Category billing summary and category ID must be valid.");
            }
            if (seenCategories.containsKey(cs.getCategoryId())) {
                throw new IllegalArgumentException("Duplicate category billing summary for category ID: " + cs.getCategoryId());
            }
            BigDecimal catSubtotal = requireMonetary(cs.getProductSubtotal(), "Category product subtotal", MAX_DECIMAL_12_2);
            BigDecimal catDiscount = requireMonetary(cs.getDiscountAmount(), "Category discount", MAX_DECIMAL_12_2);
            if (catDiscount.compareTo(catSubtotal) > 0) {
                throw new IllegalArgumentException("Category discount cannot exceed category product subtotal.");
            }
            BigDecimal catDiscounted = requireMonetary(cs.getDiscountedProductSubtotal(), "Category discounted subtotal", MAX_DECIMAL_12_2);
            if (catDiscounted.compareTo(catSubtotal.subtract(catDiscount)) != 0) {
                throw new IllegalArgumentException("Category discounted subtotal is inconsistent with subtotal and discount.");
            }
            BigDecimal catDelivery = requireMonetary(cs.getDeliveryFee(), "Category delivery fee", MAX_DECIMAL_12_2);
            BigDecimal catTaxRate = requireMonetary(cs.getTaxRate(), "Category tax rate", new BigDecimal("100.00"));
            BigDecimal catTax = requireMonetary(cs.getTaxAmount(), "Category tax amount", MAX_DECIMAL_12_2);
            BigDecimal catPayable = requireMonetary(cs.getCategoryPayableAmount(), "Category payable amount", MAX_DECIMAL_12_2);

            BigDecimal expectedCatPayable = catDiscounted.add(catDelivery).add(catTax);
            if (catPayable.compareTo(expectedCatPayable) != 0) {
                throw new IllegalArgumentException("Category payable amount is inconsistent with discounted subtotal, delivery fee, and tax.");
            }

            CategorySummarySnapshot snap = new CategorySummarySnapshot(
                    cs.getCategoryId(),
                    cs.getCategoryName(),
                    catSubtotal,
                    catDiscount,
                    catDiscounted,
                    catDelivery,
                    catTaxRate,
                    catTax,
                    catPayable
            );
            seenCategories.put(cs.getCategoryId(), snap);
            summarySnapshots.add(snap);

            sumSubtotal = sumSubtotal.add(catSubtotal);
            sumDiscount = sumDiscount.add(catDiscount);
            sumDiscounted = sumDiscounted.add(catDiscounted);
            sumDelivery = sumDelivery.add(catDelivery);
            sumTax = sumTax.add(catTax);
            sumPayable = sumPayable.add(catPayable);
        }

        if (sumSubtotal.compareTo(totalProductSubtotal) != 0
                || sumDiscount.compareTo(totalDiscount) != 0
                || sumDiscounted.compareTo(discountedProductSubtotal) != 0
                || sumDelivery.compareTo(totalDeliveryFee) != 0
                || sumTax.compareTo(totalTax) != 0
                || sumPayable.compareTo(finalPayableAmount) != 0) {
            throw new IllegalArgumentException("Aggregate billing totals do not match category billing summaries.");
        }
        BigDecimal expectedFinalPayable = discountedProductSubtotal.add(totalDeliveryFee).add(totalTax);
        if (finalPayableAmount.compareTo(expectedFinalPayable) != 0) {
            throw new IllegalArgumentException("Final payable amount is inconsistent with aggregate billing components.");
        }

        this.billingSnapshot = new BillingSnapshot(
                totalProductSubtotal,
                totalDiscount,
                discountedProductSubtotal,
                totalDeliveryFee,
                totalTax,
                finalPayableAmount,
                summarySnapshots
        );
        return this;
    }

    private static BigDecimal requireMonetary(BigDecimal value, String label, BigDecimal max) {
        if (value == null) {
            throw new IllegalArgumentException(label + " must not be null.");
        }
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(label + " cannot be negative.");
        }
        if (value.scale() > 2) {
            throw new IllegalArgumentException(label + " must not exceed 2 decimal places.");
        }
        if (value.compareTo(max) > 0) {
            throw new IllegalArgumentException(label + " exceeds supported database precision.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public K2639217_Order build() {
        List<String> missing = new ArrayList<>();
        if (checkoutToken == null) {
            missing.add("checkoutToken");
        }
        if (customerSnapshot == null) {
            missing.add("customer");
        }
        if (deliveryAddress == null || deliveryContact == null) {
            missing.add("deliveryDetails");
        }
        if (deliveryDate == null || deliverySlotSnapshot == null) {
            missing.add("deliverySchedule");
        }
        if (itemSnapshots == null || itemSnapshots.isEmpty()) {
            missing.add("items");
        }
        if (billingSnapshot == null) {
            missing.add("billingSummary");
        }
        if (!missing.isEmpty()) {
            throw new IllegalStateException("Cannot build order; missing required steps: " + String.join(", ", missing) + ".");
        }

        BigDecimal itemsTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        Map<Long, BigDecimal> itemCategoryTotals = new LinkedHashMap<>();
        List<K2639217_OrderItem> orderItems = new ArrayList<>(itemSnapshots.size());
        for (ItemSnapshot snap : itemSnapshots) {
            itemsTotal = itemsTotal.add(snap.lineSubtotal).setScale(2, RoundingMode.HALF_UP);
            itemCategoryTotals.merge(snap.categoryId, snap.lineSubtotal, BigDecimal::add);

            K2639217_OrderItem oi = new K2639217_OrderItem();
            oi.setProductId(snap.productId);
            oi.setProductCode(snap.productCode);
            oi.setProductName(snap.productName);
            oi.setCategoryId(snap.categoryId);
            oi.setCategoryName(snap.categoryName);
            oi.setUnitPrice(snap.unitPrice);
            oi.setQuantity(snap.quantity);
            oi.setUnitOfMeasurement(snap.unitOfMeasure);
            oi.setDiscount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            oi.setSubtotal(snap.lineSubtotal);
            orderItems.add(oi);
        }

        if (itemsTotal.compareTo(billingSnapshot.totalProductSubtotal) != 0) {
            throw new IllegalStateException("Order items subtotal (LKR " + itemsTotal.toPlainString()
                    + ") does not match billing product subtotal (LKR "
                    + billingSnapshot.totalProductSubtotal.toPlainString() + ").");
        }
        if (itemCategoryTotals.size() != billingSnapshot.categorySummaries.size()) {
            throw new IllegalStateException("Order item categories do not match billing category summaries.");
        }

        List<K2639217_OrderCategorySummary> catSummaries = new ArrayList<>(billingSnapshot.categorySummaries.size());
        for (CategorySummarySnapshot cs : billingSnapshot.categorySummaries) {
            BigDecimal itemCatTotal = itemCategoryTotals.get(cs.categoryId);
            if (itemCatTotal == null || itemCatTotal.compareTo(cs.productSubtotal) != 0) {
                throw new IllegalStateException("Category subtotal mismatch for category ID: " + cs.categoryId + ".");
            }
            K2639217_OrderCategorySummary ocs = new K2639217_OrderCategorySummary();
            ocs.setCategoryId(cs.categoryId);
            ocs.setCategoryName(cs.categoryName);
            ocs.setSubtotal(cs.productSubtotal);
            ocs.setDiscount(cs.discountAmount);
            ocs.setDiscountedSubtotal(cs.discountedProductSubtotal);
            ocs.setDeliveryFee(cs.deliveryFee);
            ocs.setTaxRate(cs.taxRate);
            ocs.setTaxAmount(cs.taxAmount);
            ocs.setPayableAmount(cs.categoryPayableAmount);
            catSummaries.add(ocs);
        }

        K2639217_Order order = new K2639217_Order();
        order.setCheckoutToken(checkoutToken);
        order.setCustomerId(customerSnapshot.customerId);
        order.setCustomerNic(customerSnapshot.nic);
        order.setCustomerName(customerSnapshot.fullName);
        order.setCustomerEmail(customerSnapshot.email);
        order.setCustomerContact(deliveryContact);
        order.setDeliveryAddress(deliveryAddress);
        order.setDeliveryDate(deliveryDate);
        order.setDeliverySlotId(deliverySlotSnapshot.slotId);
        order.setDeliverySlotName(deliverySlotSnapshot.slotName);
        order.setSlotStartTime(deliverySlotSnapshot.startTime);
        order.setSlotEndTime(deliverySlotSnapshot.endTime);
        order.setInstructions(instructions);
        order.setStatus(K2639217_OrderStatus.CONFIRMED);
        order.setPaymentStatus(K2639217_PaymentStatus.UNPAID);
        order.setTotalProductValue(billingSnapshot.totalProductSubtotal);
        order.setTotalDiscount(billingSnapshot.totalDiscount);
        order.setTotalDeliveryFee(billingSnapshot.totalDeliveryFee);
        order.setTotalTax(billingSnapshot.totalTax);
        order.setFinalPayable(billingSnapshot.finalPayableAmount);
        order.setItems(orderItems);
        order.setCategorySummaries(catSummaries);
        return order;
    }
}
