package com.freshmart.service;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M03.2 DeliveryOrderBuilder Unit Tests")
class K2639217_DeliveryOrderBuilderTest {

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-01T04:30:00Z"),
            K2639217_OrderService.BUSINESS_ZONE);

    private static final LocalDate TODAY = LocalDate.now(FIXED_CLOCK);

    private final K2639217_BillingService billingService = new K2639217_BillingService();

    private K2639217_Customer makeCustomer() {
        return new K2639217_Customer(
                10L, 100L, "customer@freshmart.lk", "cust100",
                "200012345678", "Nimal Perera", "0771234567", "123 Galle Road, Colombo 03");
    }

    private K2639217_DeliveryTimeSlot makeSlot(boolean active) {
        return new K2639217_DeliveryTimeSlot(
                1L, "08:00 AM - 11:00 AM", LocalTime.of(8, 0), LocalTime.of(11, 0), active, null);
    }

    private K2639217_Category makeVegetablesCategory() {
        return K2639217_Category.VEGETABLES;
    }

    private List<K2639217_CartItem> makeItems(K2639217_Category cat, String price, int qty) {
        K2639217_Product product = new K2639217_Product();
        product.setProductId(101L);
        product.setProductCode("VEG1001");
        product.setProductName("Fresh Carrot");
        product.setCategory(cat);
        product.setUnitPrice(new BigDecimal(price));
        product.setStockQuantity(50);
        product.setLowStockThreshold(10);
        product.setStockStatus(product.computeEffectiveStockStatus());
        product.setSoftDelete(false);
        product.setUnitOfMeasure("KG");
        K2639217_CartItem item = new K2639217_CartItem(1L, 1L, product, qty, product.getUnitPrice());
        item.setPriceAcknowledged(true);
        return new ArrayList<>(List.of(item));
    }

    @Test
    @DisplayName("Test 01 - Successful complete step-by-step order construction")
    void testSuccessfulCompleteOrderConstruction() {
        List<K2639217_CartItem> items = makeItems(makeVegetablesCategory(), "500.00", 5);
        K2639217_BillingResult billing = billingService.calculate(items);

        K2639217_Order order = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withCheckoutToken("token-001")
                .withCustomer(makeCustomer())
                .withDeliveryDetails("45 Kandy Road, Kadawatha", "+94771234567", "Leave at gate")
                .withDeliverySchedule(TODAY.plusDays(1), makeSlot(true))
                .withItems(items)
                .withBillingSummary(billing)
                .build();

        assertNotNull(order);
        assertEquals("token-001", order.getCheckoutToken());
        assertEquals(100L, order.getCustomerId());
        assertEquals("Nimal Perera", order.getCustomerName());
        assertEquals("+94771234567", order.getCustomerContact());
        assertEquals("45 Kandy Road, Kadawatha", order.getDeliveryAddress());
        assertEquals("Leave at gate", order.getInstructions());
        assertEquals(TODAY.plusDays(1), order.getDeliveryDate());
        assertEquals(1L, order.getDeliverySlotId());
        assertEquals(K2639217_OrderStatus.CONFIRMED, order.getStatus());
        assertEquals(K2639217_PaymentStatus.UNPAID, order.getPaymentStatus());
        assertEquals(new BigDecimal("2500.00"), order.getTotalProductValue());
        assertEquals(billing.getFinalPayableAmount(), order.getFinalPayable());
        assertEquals(1, order.getItems().size());
        assertEquals(1, order.getCategorySummaries().size());
    }

    @Test
    @DisplayName("Test 02 - Missing mandatory construction steps throws IllegalStateException")
    void testMissingMandatoryStepsRejected() {
        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withCheckoutToken("token-002")
                .withCustomer(makeCustomer());

        IllegalStateException ex = assertThrows(IllegalStateException.class, builder::build);
        assertTrue(ex.getMessage().contains("deliveryDetails"));
        assertTrue(ex.getMessage().contains("deliverySchedule"));
        assertTrue(ex.getMessage().contains("items"));
        assertTrue(ex.getMessage().contains("billingSummary"));
    }

    @Test
    @DisplayName("Test 03 - Empty or invalid order items rejected")
    void testEmptyAndInvalidItemsRejected() {
        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK);

        assertThrows(IllegalArgumentException.class, () -> builder.withItems(null));
        assertThrows(IllegalArgumentException.class, () -> builder.withItems(Collections.emptyList()));
        assertThrows(IllegalArgumentException.class, () -> builder.withItems(Collections.singletonList(null)));
    }

    @Test
    @DisplayName("Test 04 - Invalid customer details rejected")
    void testInvalidCustomerDetailsRejected() {
        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK);

        assertThrows(IllegalArgumentException.class, () -> builder.withCustomer(null));

        K2639217_Customer missingId = new K2639217_Customer(
                10L, 0L, "c@freshmart.lk", "c", "200012345678", "Nimal", "0771234567", "Colombo");
        assertThrows(IllegalArgumentException.class, () -> builder.withCustomer(missingId));

        K2639217_Customer blankNic = new K2639217_Customer(
                10L, 5L, "c@freshmart.lk", "c", " ", "Nimal", "0771234567", "Colombo");
        assertThrows(IllegalArgumentException.class, () -> builder.withCustomer(blankNic));
    }

    @Test
    @DisplayName("Test 05 - Invalid delivery address, contact, and notes rejected")
    void testInvalidDeliveryDetailsRejected() {
        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK);

        assertThrows(IllegalArgumentException.class,
                () -> builder.withDeliveryDetails("123", "0771234567", null));
        assertThrows(IllegalArgumentException.class,
                () -> builder.withDeliveryDetails("Valid Address 12", "12345", null));
        String tooLongNotes = "x".repeat(501);
        assertThrows(IllegalArgumentException.class,
                () -> builder.withDeliveryDetails("Valid Address 12", "0771234567", tooLongNotes));
    }

    @Test
    @DisplayName("Test 06 - Same-day, past, and >14-day delivery dates rejected")
    void testInvalidDeliveryDatesRejected() {
        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK);
        K2639217_DeliveryTimeSlot slot = makeSlot(true);

        assertThrows(IllegalArgumentException.class, () -> builder.withDeliverySchedule(TODAY, slot));
        assertThrows(IllegalArgumentException.class, () -> builder.withDeliverySchedule(TODAY.minusDays(1), slot));
        assertThrows(IllegalArgumentException.class, () -> builder.withDeliverySchedule(TODAY.plusDays(15), slot));
    }

    @Test
    @DisplayName("Test 07 - Tomorrow (+1) and maximum (+14) delivery date boundaries accepted")
    void testDeliveryDateBoundariesAccepted() {
        List<K2639217_CartItem> items = makeItems(makeVegetablesCategory(), "500.00", 5);
        K2639217_BillingResult billing = billingService.calculate(items);

        K2639217_Order earliest = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withCheckoutToken("token-min")
                .withCustomer(makeCustomer())
                .withDeliveryDetails("123 Galle Road", "0771234567", null)
                .withDeliverySchedule(TODAY.plusDays(1), makeSlot(true))
                .withItems(items)
                .withBillingSummary(billing)
                .build();
        assertEquals(TODAY.plusDays(1), earliest.getDeliveryDate());

        K2639217_Order latest = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withCheckoutToken("token-max")
                .withCustomer(makeCustomer())
                .withDeliveryDetails("123 Galle Road", "0771234567", null)
                .withDeliverySchedule(TODAY.plusDays(14), makeSlot(true))
                .withItems(items)
                .withBillingSummary(billing)
                .build();
        assertEquals(TODAY.plusDays(14), latest.getDeliveryDate());
    }

    @Test
    @DisplayName("Test 08 - Inactive or null delivery slot rejected")
    void testInactiveDeliverySlotRejected() {
        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK);

        assertThrows(IllegalArgumentException.class,
                () -> builder.withDeliverySchedule(TODAY.plusDays(1), null));
        assertThrows(IllegalArgumentException.class,
                () -> builder.withDeliverySchedule(TODAY.plusDays(1), makeSlot(false)));
    }

    @Test
    @DisplayName("Test 09 - Ineligible or inconsistent billing rejected")
    void testIneligibleAndInconsistentBillingRejected() {
        K2639217_Category veg = makeVegetablesCategory();
        List<K2639217_CartItem> belowMinItems = makeItems(veg, "500.00", 2);
        K2639217_BillingResult ineligible = billingService.calculate(belowMinItems);
        assertFalse(ineligible.isCheckoutEligible());

        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK);
        assertThrows(IllegalArgumentException.class, () -> builder.withBillingSummary(ineligible));

        // Mismatched items vs billing subtotal
        List<K2639217_CartItem> itemsA = makeItems(veg, "500.00", 5); // 2500.00
        List<K2639217_CartItem> itemsB = makeItems(veg, "500.00", 6); // 3000.00
        K2639217_BillingResult billingB = billingService.calculate(itemsB);

        builder.withCheckoutToken("token-mismatch")
                .withCustomer(makeCustomer())
                .withDeliveryDetails("123 Galle Road", "0771234567", null)
                .withDeliverySchedule(TODAY.plusDays(2), makeSlot(true))
                .withItems(itemsA)
                .withBillingSummary(billingB);

        assertThrows(IllegalStateException.class, builder::build);
    }

    @Test
    @DisplayName("Test 10 - Defensive copying, builder reset, and independent built instances")
    void testDefensiveCopyingResetAndIndependentInstances() {
        K2639217_Category veg = makeVegetablesCategory();
        List<K2639217_CartItem> mutableItems = makeItems(veg, "500.00", 5);
        K2639217_BillingResult billing1 = billingService.calculate(mutableItems);

        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withCheckoutToken("token-first")
                .withCustomer(makeCustomer())
                .withDeliveryDetails("123 Galle Road", "0771234567", "First")
                .withDeliverySchedule(TODAY.plusDays(1), makeSlot(true))
                .withItems(mutableItems)
                .withBillingSummary(billing1);

        // Mutate caller's list after withItems(); builder must retain its defensive copy
        mutableItems.clear();

        K2639217_Order firstOrder = builder.build();
        assertEquals(1, firstOrder.getItems().size());

        // Reset and build a second independent order
        List<K2639217_CartItem> secondItems = makeItems(veg, "500.00", 6);
        K2639217_BillingResult billing2 = billingService.calculate(secondItems);

        K2639217_Order secondOrder = builder.reset()
                .withCheckoutToken("token-second")
                .withCustomer(makeCustomer())
                .withDeliveryDetails("789 Peradeniya Road", "+94779876543", null)
                .withDeliverySchedule(TODAY.plusDays(3), makeSlot(true))
                .withItems(secondItems)
                .withBillingSummary(billing2)
                .build();

        assertNotSame(firstOrder, secondOrder);
        assertEquals("token-first", firstOrder.getCheckoutToken());
        assertEquals(new BigDecimal("2500.00"), firstOrder.getTotalProductValue());
        assertEquals("token-second", secondOrder.getCheckoutToken());
        assertEquals(new BigDecimal("3000.00"), secondOrder.getTotalProductValue());
        assertNull(secondOrder.getInstructions());
    }

    @Test
    @DisplayName("Test 11 - B01: Deep snapshot isolation against post-step mutation of Customer, Slot, CartItem, and Product")
    void testDeepSnapshotIsolationAgainstPostStepMutations() {
        K2639217_Category veg = makeVegetablesCategory();
        K2639217_Customer customer = makeCustomer();
        K2639217_DeliveryTimeSlot slot = makeSlot(true);
        List<K2639217_CartItem> items = makeItems(veg, "500.00", 5);
        K2639217_BillingResult billing = billingService.calculate(items);

        K2639217_OrderBuilder builder = new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withCheckoutToken("token-snap")
                .withCustomer(customer)
                .withDeliveryDetails("123 Galle Road", "0771234567", "Leave at gate")
                .withDeliverySchedule(TODAY.plusDays(1), slot)
                .withItems(items)
                .withBillingSummary(billing);

        // Mutate every mutable domain input after capture
        customer.setCustomerId(999L);
        customer.setFullName("Mutated Attacker");
        customer.setEmail("mutated@example.com");
        customer.setNic("000000000V");
        slot.setActive(false);
        slot.setSlotName("23:00-23:59");
        slot.setId(888L);
        items.get(0).setQuantity(99);
        items.get(0).getProduct().setProductName("Mutated Product");
        items.get(0).getProduct().setUnitPrice(new BigDecimal("1.00"));
        items.clear();

        K2639217_Order order = builder.build();
        assertEquals(100L, order.getCustomerId());
        assertEquals("Nimal Perera", order.getCustomerName());
        assertEquals("customer@freshmart.lk", order.getCustomerEmail());
        assertEquals("200012345678", order.getCustomerNic());
        assertEquals(1L, order.getDeliverySlotId());
        assertEquals("08:00 AM - 11:00 AM", order.getDeliverySlotName());
        assertEquals(1, order.getItems().size());
        assertEquals(5, order.getItems().get(0).getQuantity());
        assertEquals("Fresh Carrot", order.getItems().get(0).getProductName());
        assertEquals(new BigDecimal("500.00"), order.getItems().get(0).getUnitPrice());
        assertEquals(new BigDecimal("2500.00"), order.getTotalProductValue());
    }

    @Test
    @DisplayName("Test 12 - B02: Financial consistency validation rejects mismatched, duplicate, unexpected, and inconsistent BillingResult")
    void testFinancialConsistencyValidationRejections() {
        K2639217_Category veg = makeVegetablesCategory();
        K2639217_Category frt = new K2639217_Category(2L, "FRT", "Fruits", "Fresh fruits",
                new BigDecimal("350.00"), new BigDecimal("2500.00"), new BigDecimal("5.00"), new BigDecimal("5.00"));

        List<K2639217_CartItem> vegItems = makeItems(veg, "500.00", 5); // 2500.00
        K2639217_CategoryBillingSummary validVegSummary = new K2639217_CategoryBillingSummary(
                1L, "VEG", "Vegetables", new BigDecimal("2500.00"), new BigDecimal("2000.00"), true,
                BigDecimal.ZERO, new BigDecimal("5.00"), BigDecimal.ZERO, new BigDecimal("2500.00"),
                new BigDecimal("300.00"), new BigDecimal("5.00"), new BigDecimal("2500.00"),
                new BigDecimal("125.00"), new BigDecimal("2925.00"));
        K2639217_CategoryBillingSummary validFrtSummary = new K2639217_CategoryBillingSummary(
                2L, "FRT", "Fruits", new BigDecimal("2500.00"), new BigDecimal("2500.00"), true,
                BigDecimal.ZERO, new BigDecimal("5.00"), BigDecimal.ZERO, new BigDecimal("2500.00"),
                new BigDecimal("350.00"), new BigDecimal("5.00"), new BigDecimal("2500.00"),
                new BigDecimal("125.00"), new BigDecimal("2975.00"));

        // Duplicate category summary
        K2639217_BillingResult dupSummary = new K2639217_BillingResult(
                List.of(validVegSummary, validVegSummary),
                new BigDecimal("5000.00"), false, BigDecimal.ZERO, new BigDecimal("5000.00"),
                new BigDecimal("600.00"), new BigDecimal("250.00"), new BigDecimal("5850.00"),
                List.of(), true);
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withBillingSummary(dupSummary));

        // Inconsistent aggregate discount
        K2639217_BillingResult badAggDiscount = new K2639217_BillingResult(
                List.of(validVegSummary),
                new BigDecimal("2500.00"), false, new BigDecimal("10.00"), new BigDecimal("2500.00"),
                new BigDecimal("300.00"), new BigDecimal("125.00"), new BigDecimal("2925.00"),
                List.of(), true);
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withBillingSummary(badAggDiscount));

        // Inconsistent aggregate delivery fee / tax / payable
        K2639217_BillingResult badAggFee = new K2639217_BillingResult(
                List.of(validVegSummary),
                new BigDecimal("2500.00"), false, BigDecimal.ZERO, new BigDecimal("2500.00"),
                new BigDecimal("999.00"), new BigDecimal("125.00"), new BigDecimal("2925.00"),
                List.of(), true);
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withBillingSummary(badAggFee));

        K2639217_BillingResult badAggTax = new K2639217_BillingResult(
                List.of(validVegSummary),
                new BigDecimal("2500.00"), false, BigDecimal.ZERO, new BigDecimal("2500.00"),
                new BigDecimal("300.00"), new BigDecimal("999.00"), new BigDecimal("2925.00"),
                List.of(), true);
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withBillingSummary(badAggTax));

        K2639217_BillingResult badFinalPayable = new K2639217_BillingResult(
                List.of(validVegSummary),
                new BigDecimal("2500.00"), false, BigDecimal.ZERO, new BigDecimal("2500.00"),
                new BigDecimal("300.00"), new BigDecimal("125.00"), new BigDecimal("3000.00"),
                List.of(), true);
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withBillingSummary(badFinalPayable));

        // Unexpected category summary (items are VEG, billing is FRT)
        K2639217_BillingResult wrongCategoryBilling = new K2639217_BillingResult(
                List.of(validFrtSummary),
                new BigDecimal("2500.00"), false, BigDecimal.ZERO, new BigDecimal("2500.00"),
                new BigDecimal("350.00"), new BigDecimal("125.00"), new BigDecimal("2975.00"),
                List.of(), true);
        assertThrows(IllegalStateException.class, () -> new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withCheckoutToken("token-wrong-cat")
                .withCustomer(makeCustomer())
                .withDeliveryDetails("123 Galle Road", "0771234567", null)
                .withDeliverySchedule(TODAY.plusDays(1), makeSlot(true))
                .withItems(vegItems)
                .withBillingSummary(wrongCategoryBilling)
                .build());

        // Missing category summary (items have VEG + FRT, billing only has combined VEG)
        List<K2639217_CartItem> mixedItems = new ArrayList<>();
        mixedItems.addAll(makeItems(veg, "500.00", 5));
        mixedItems.addAll(makeItems(frt, "500.00", 5));
        K2639217_CategoryBillingSummary combinedVegSummary = new K2639217_CategoryBillingSummary(
                1L, "VEG", "Vegetables", new BigDecimal("5000.00"), new BigDecimal("2000.00"), true,
                BigDecimal.ZERO, new BigDecimal("5.00"), BigDecimal.ZERO, new BigDecimal("5000.00"),
                new BigDecimal("300.00"), new BigDecimal("5.00"), new BigDecimal("5000.00"),
                new BigDecimal("250.00"), new BigDecimal("5550.00"));
        K2639217_BillingResult missingCatBilling = new K2639217_BillingResult(
                List.of(combinedVegSummary),
                new BigDecimal("5000.00"), false, BigDecimal.ZERO, new BigDecimal("5000.00"),
                new BigDecimal("300.00"), new BigDecimal("250.00"), new BigDecimal("5550.00"),
                List.of(), true);
        assertThrows(IllegalStateException.class, () -> new K2639217_DeliveryOrderBuilder(FIXED_CLOCK)
                .withCheckoutToken("token-missing-cat")
                .withCustomer(makeCustomer())
                .withDeliveryDetails("123 Galle Road", "0771234567", null)
                .withDeliverySchedule(TODAY.plusDays(1), makeSlot(true))
                .withItems(mixedItems)
                .withBillingSummary(missingCatBilling)
                .build());
    }
}
