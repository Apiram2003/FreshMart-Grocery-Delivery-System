package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_CategoryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("M07.3 Bill Decorator Pattern Unit & Composition Tests")
class K2639217_BillDecoratorTest {

    private K2639217_Category mutableCategory() {
        return new K2639217_Category(
                1L, "VEG", "Vegetables", "Fresh vegetables",
                new BigDecimal("300.00"), new BigDecimal("2000.00"),
                new BigDecimal("5.00"), new BigDecimal("5.00"));
    }

    @Test
    @DisplayName("Test 01 - BaseBill validation, bounds, metadata immutability, and repeated calculation")
    void testBaseBillComponent() {
        K2639217_Category cat = mutableCategory();
        K2639217_BaseBill base = new K2639217_BaseBill(cat, new BigDecimal("2500.00"));

        // Mutate original Category after BaseBill construction
        cat.setCategoryName("Mutated Name");

        K2639217_BillCalculationResult r1 = base.calculate();
        K2639217_BillCalculationResult r2 = base.calculate();
        assertEquals("Vegetables", r1.getCategoryName());
        assertEquals("VEG", r1.getCategoryCodePrefix());
        assertEquals(new BigDecimal("2500.00"), r1.getProductSubtotal());
        assertEquals(new BigDecimal("0.00"), r1.getDiscountAmount());
        assertEquals(new BigDecimal("2500.00"), r1.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("0.00"), r1.getDeliveryFee());
        assertEquals(new BigDecimal("0.00"), r1.getTaxAmount());
        assertEquals(new BigDecimal("2500.00"), r1.getTotalPayable());
        assertFalse(r1.isDiscountApplied());
        assertFalse(r1.isDeliveryFeeApplied());
        assertFalse(r1.isTaxApplied());
        assertEquals(r1.getTotalPayable(), r2.getTotalPayable());

        // Zero and upper DECIMAL(12,2) bound allowed
        assertEquals(new BigDecimal("0.00"), new K2639217_BaseBill(mutableCategory(), BigDecimal.ZERO).calculate().getTotalPayable());
        assertEquals(new BigDecimal("9999999999.99"),
                new K2639217_BaseBill(mutableCategory(), new BigDecimal("9999999999.99")).calculate().getTotalPayable());

        // Invalid BaseBill inputs
        assertThrows(NullPointerException.class, () -> new K2639217_BaseBill(null, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_BaseBill(new K2639217_Category(), BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_BaseBill(mutableCategory(), null));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_BaseBill(mutableCategory(), new BigDecimal("-0.01")));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_BaseBill(mutableCategory(), new BigDecimal("10000000000.00")));
    }

    @Test
    @DisplayName("Test 02 - DiscountDecorator eligibility, HALF_UP rounding, rate bounds, and ordering")
    void testDiscountDecorator() {
        K2639217_BillComponent base = new K2639217_BaseBill(mutableCategory(), new BigDecimal("2250.00"));

        // Eligible 5% -> 112.50
        K2639217_BillCalculationResult eligibleRes = new K2639217_DiscountDecorator(
                base, new BigDecimal("5.00"), true).calculate();
        assertEquals(new BigDecimal("112.50"), eligibleRes.getDiscountAmount());
        assertEquals(new BigDecimal("2137.50"), eligibleRes.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("2137.50"), eligibleRes.getTotalPayable());
        assertTrue(eligibleRes.isDiscountApplied());

        // Ineligible -> 0.00 discount, stage still marked applied
        K2639217_BillCalculationResult ineligibleRes = new K2639217_DiscountDecorator(
                base, new BigDecimal("5.00"), false).calculate();
        assertEquals(new BigDecimal("0.00"), ineligibleRes.getDiscountAmount());
        assertEquals(new BigDecimal("2250.00"), ineligibleRes.getDiscountedProductSubtotal());
        assertTrue(ineligibleRes.isDiscountApplied());

        // 0% and 100% bounds
        assertEquals(new BigDecimal("0.00"),
                new K2639217_DiscountDecorator(base, BigDecimal.ZERO, true).calculate().getDiscountAmount());
        assertEquals(new BigDecimal("2250.00"),
                new K2639217_DiscountDecorator(base, new BigDecimal("100.00"), true).calculate().getDiscountAmount());

        // HALF_UP rounding check: 100.05 * 5% = 5.0025 -> 5.00; 100.10 * 5% = 5.005 -> 5.01
        K2639217_BillComponent baseRound = new K2639217_BaseBill(mutableCategory(), new BigDecimal("100.10"));
        assertEquals(new BigDecimal("5.01"),
                new K2639217_DiscountDecorator(baseRound, new BigDecimal("5.00"), true).calculate().getDiscountAmount());

        // Invalid rates and duplicate discount
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DiscountDecorator(base, null, true));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DiscountDecorator(base, new BigDecimal("-1.00"), true));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DiscountDecorator(base, new BigDecimal("100.01"), true));
        K2639217_BillComponent discounted = new K2639217_DiscountDecorator(base, new BigDecimal("5.00"), true);
        assertThrows(IllegalStateException.class,
                () -> new K2639217_DiscountDecorator(discounted, new BigDecimal("5.00"), true).calculate());
    }

    @Test
    @DisplayName("Test 03 - DeliveryFeeDecorator preserves discounted subtotal, enforces bounds and ordering")
    void testDeliveryFeeDecorator() {
        K2639217_BillComponent base = new K2639217_BaseBill(mutableCategory(), new BigDecimal("2250.00"));
        K2639217_BillComponent discounted = new K2639217_DiscountDecorator(base, new BigDecimal("5.00"), true);

        K2639217_BillCalculationResult withFee = new K2639217_DeliveryFeeDecorator(
                discounted, new BigDecimal("300.00")).calculate();
        assertEquals(new BigDecimal("2250.00"), withFee.getProductSubtotal());
        assertEquals(new BigDecimal("112.50"), withFee.getDiscountAmount());
        assertEquals(new BigDecimal("2137.50"), withFee.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("300.00"), withFee.getDeliveryFee());
        assertEquals(new BigDecimal("2437.50"), withFee.getTotalPayable());
        assertTrue(withFee.isDeliveryFeeApplied());

        // Zero fee still marks stage applied
        assertTrue(new K2639217_DeliveryFeeDecorator(discounted, BigDecimal.ZERO).calculate().isDeliveryFeeApplied());

        // Invalid fees & ordering
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DeliveryFeeDecorator(discounted, null));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DeliveryFeeDecorator(discounted, new BigDecimal("-0.01")));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_DeliveryFeeDecorator(discounted, new BigDecimal("10000000000.00")));
        assertThrows(IllegalStateException.class, () -> new K2639217_DeliveryFeeDecorator(base, new BigDecimal("300.00")).calculate());
        K2639217_BillComponent feeApplied = new K2639217_DeliveryFeeDecorator(discounted, new BigDecimal("300.00"));
        assertThrows(IllegalStateException.class, () -> new K2639217_DeliveryFeeDecorator(feeApplied, new BigDecimal("300.00")).calculate());
    }

    @Test
    @DisplayName("Test 04 - TaxDecorator taxes discounted subtotal only, enforces rounding, ordering, and overflow")
    void testTaxDecorator() {
        K2639217_BillComponent base = new K2639217_BaseBill(mutableCategory(), new BigDecimal("2250.00"));
        K2639217_BillComponent discounted = new K2639217_DiscountDecorator(base, new BigDecimal("5.00"), true);
        K2639217_BillComponent withFee = new K2639217_DeliveryFeeDecorator(discounted, new BigDecimal("300.00"));

        // 5% of 2137.50 = 106.875 -> 106.88 HALF_UP (delivery fee 300.00 excluded)
        K2639217_BillCalculationResult taxed = new K2639217_TaxDecorator(withFee, new BigDecimal("5.00")).calculate();
        assertEquals(new BigDecimal("106.88"), taxed.getTaxAmount());
        assertEquals(new BigDecimal("2544.38"), taxed.getTotalPayable());
        assertTrue(taxed.isTaxApplied());

        // Zero tax marks stage applied
        assertTrue(new K2639217_TaxDecorator(withFee, BigDecimal.ZERO).calculate().isTaxApplied());

        // Invalid tax rates, missing prior stages, duplicate tax, and payable overflow
        assertThrows(IllegalArgumentException.class, () -> new K2639217_TaxDecorator(withFee, null));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_TaxDecorator(withFee, new BigDecimal("-0.01")));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_TaxDecorator(withFee, new BigDecimal("100.01")));
        assertThrows(IllegalStateException.class, () -> new K2639217_TaxDecorator(base, new BigDecimal("5.00")).calculate());
        assertThrows(IllegalStateException.class, () -> new K2639217_TaxDecorator(discounted, new BigDecimal("5.00")).calculate());
        K2639217_BillComponent taxApplied = new K2639217_TaxDecorator(withFee, new BigDecimal("5.00"));
        assertThrows(IllegalStateException.class, () -> new K2639217_TaxDecorator(taxApplied, new BigDecimal("5.00")).calculate());
        assertThrows(IllegalStateException.class, () -> new K2639217_DiscountDecorator(taxApplied, new BigDecimal("5.00"), true).calculate());
        assertThrows(IllegalStateException.class, () -> new K2639217_DeliveryFeeDecorator(taxApplied, new BigDecimal("100.00")).calculate());

        K2639217_BillComponent nearMax = new K2639217_DeliveryFeeDecorator(
                new K2639217_DiscountDecorator(
                        new K2639217_BaseBill(mutableCategory(), new BigDecimal("9999999999.00")),
                        BigDecimal.ZERO, false),
                new BigDecimal("1.00"));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_TaxDecorator(nearMax, new BigDecimal("10.00")).calculate());
    }

    @Test
    @DisplayName("Test 05 - Complete Decorator composition, single-call delegation, and null guards")
    void testCompleteCompositionAndDelegation() {
        AtomicInteger baseCalls = new AtomicInteger();
        K2639217_BaseBill realBase = new K2639217_BaseBill(mutableCategory(), new BigDecimal("12000.00"));
        K2639217_BillComponent recordingBase = () -> {
            baseCalls.incrementAndGet();
            return realBase.calculate();
        };

        K2639217_BillComponent discountStage = new K2639217_DiscountDecorator(recordingBase, new BigDecimal("5.00"), true);
        K2639217_BillComponent feeStage = new K2639217_DeliveryFeeDecorator(discountStage, new BigDecimal("300.00"));
        K2639217_BillComponent taxStage = new K2639217_TaxDecorator(feeStage, new BigDecimal("5.00"));

        assertInstanceOf(K2639217_BillDecorator.class, discountStage);
        assertInstanceOf(K2639217_BillDecorator.class, feeStage);
        assertInstanceOf(K2639217_BillDecorator.class, taxStage);

        K2639217_BillCalculationResult rBase = realBase.calculate();
        assertEquals(new BigDecimal("12000.00"), rBase.getTotalPayable());

        K2639217_BillCalculationResult rDisc = discountStage.calculate();
        assertEquals(new BigDecimal("600.00"), rDisc.getDiscountAmount());
        assertEquals(new BigDecimal("11400.00"), rDisc.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("11400.00"), rDisc.getTotalPayable());

        K2639217_BillCalculationResult rFee = feeStage.calculate();
        assertEquals(new BigDecimal("300.00"), rFee.getDeliveryFee());
        assertEquals(new BigDecimal("11400.00"), rFee.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("11700.00"), rFee.getTotalPayable());

        K2639217_BillCalculationResult rTax1 = taxStage.calculate();
        K2639217_BillCalculationResult rTax2 = taxStage.calculate();
        assertEquals(new BigDecimal("570.00"), rTax1.getTaxAmount());
        assertEquals(new BigDecimal("12270.00"), rTax1.getTotalPayable());
        assertEquals(rTax1.getTotalPayable(), rTax2.getTotalPayable());
        assertEquals(4, baseCalls.get(), "Each outer calculate() must invoke wrapped base exactly once");

        // Null wrapped component and null calculation result guards
        assertThrows(NullPointerException.class, () -> new K2639217_DiscountDecorator(null, BigDecimal.ZERO, false));
        K2639217_BillComponent nullReturning = () -> null;
        assertThrows(IllegalStateException.class, () ->
                new K2639217_DiscountDecorator(nullReturning, BigDecimal.ZERO, false).calculate());
    }

    @Test
    @DisplayName("Test 06 - BillCalculationResult enforces all financial and stage-flag invariants")
    void testBillCalculationResultInvariants() {
        BigDecimal z = new BigDecimal("0.00");
        BigDecimal hundred = new BigDecimal("100.00");

        // Discount > subtotal
        assertThrows(IllegalArgumentException.class, () -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, new BigDecimal("10.00"),
                new BigDecimal("110.00"), z, z, z, z, z, true, false, false));

        // Inconsistent discounted subtotal
        assertThrows(IllegalArgumentException.class, () -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, new BigDecimal("10.00"),
                new BigDecimal("10.00"), hundred, z, z, z, hundred, true, false, false));

        // Inconsistent total payable
        assertThrows(IllegalArgumentException.class, () -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, new BigDecimal("10.00"),
                new BigDecimal("10.00"), new BigDecimal("90.00"), z, z, z, hundred, true, false, false));

        // All 4 valid stage-flag combinations: (F,F,F), (T,F,F), (T,T,F), (T,T,T)
        assertDoesNotThrow(() -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, z, z, hundred, z, z, z, hundred, false, false, false));
        assertDoesNotThrow(() -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, z, z, hundred, z, z, z, hundred, true, false, false));
        assertDoesNotThrow(() -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, z, z, hundred, z, z, z, hundred, true, true, false));
        assertDoesNotThrow(() -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, z, z, hundred, z, z, z, hundred, true, true, true));

        // All 4 invalid stage-flag combinations: (F,F,T), (F,T,F), (F,T,T), (T,F,T)
        assertThrows(IllegalStateException.class, () -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, z, z, hundred, z, z, z, hundred, false, false, true));
        assertThrows(IllegalStateException.class, () -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, z, z, hundred, z, z, z, hundred, false, true, false));
        assertThrows(IllegalStateException.class, () -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, z, z, hundred, z, z, z, hundred, false, true, true));
        assertThrows(IllegalStateException.class, () -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, z, z, hundred, z, z, z, hundred, true, false, true));
        assertThrows(IllegalArgumentException.class, () -> new K2639217_BillCalculationResult(
                1L, "VEG", "Vegetables", hundred, new BigDecimal("5.00"), z, hundred, z, z, z, hundred, false, false, false));

        // Duplicate and out-of-order Decorator layers rejected even when financial adjustment is zero
        K2639217_BillComponent zeroBase = new K2639217_BaseBill(mutableCategory(), hundred);
        K2639217_BillComponent zeroDisc = new K2639217_DiscountDecorator(zeroBase, z, false);
        K2639217_BillComponent zeroFee = new K2639217_DeliveryFeeDecorator(zeroDisc, z);
        K2639217_BillComponent zeroTax = new K2639217_TaxDecorator(zeroFee, z);
        assertThrows(IllegalStateException.class, () -> new K2639217_DiscountDecorator(zeroDisc, z, false).calculate());
        assertThrows(IllegalStateException.class, () -> new K2639217_DeliveryFeeDecorator(zeroBase, z).calculate());
        assertThrows(IllegalStateException.class, () -> new K2639217_DeliveryFeeDecorator(zeroFee, z).calculate());
        assertThrows(IllegalStateException.class, () -> new K2639217_TaxDecorator(zeroBase, z).calculate());
        assertThrows(IllegalStateException.class, () -> new K2639217_TaxDecorator(zeroDisc, z).calculate());
        assertThrows(IllegalStateException.class, () -> new K2639217_TaxDecorator(zeroTax, z).calculate());
    }

    private K2639217_CartItem makeCartItem(long productId, String code, String name,
                                           K2639217_Category cat, String unitPrice, int qty) {
        K2639217_Product p = new K2639217_Product();
        p.setProductId(productId);
        p.setProductCode(code);
        p.setProductName(name);
        p.setCategory(cat);
        p.setUnitPrice(new BigDecimal(unitPrice));
        p.setStockQuantity(100);
        p.setLowStockThreshold(10);
        p.setStockStatus(p.computeEffectiveStockStatus());
        p.setSoftDelete(false);
        p.setUnitOfMeasure("UNIT");
        K2639217_CartItem item = new K2639217_CartItem(productId, 1L, p, qty, p.getUnitPrice());
        item.setPriceAcknowledged(true);
        return item;
    }

    @Test
    @DisplayName("Test 07 - Immediate single-call delegation per Decorator layer and 4-category intermediate breakdown")
    void testImmediateDelegationPerLayerAndFourCategoryIntermediates() {
        K2639217_Category cat = mutableCategory();
        AtomicInteger baseCalls = new AtomicInteger();
        AtomicInteger afterDiscountProbeCalls = new AtomicInteger();
        AtomicInteger afterDeliveryProbeCalls = new AtomicInteger();
        AtomicInteger afterTaxProbeCalls = new AtomicInteger();

        K2639217_BillComponent base = new K2639217_BaseBill(cat, new BigDecimal("2500.00"));
        K2639217_BillComponent baseProbe = () -> {
            baseCalls.incrementAndGet();
            return base.calculate();
        };
        K2639217_BillComponent discount = new K2639217_DiscountDecorator(baseProbe, new BigDecimal("5.00"), true);
        K2639217_BillComponent discountProbe = () -> {
            afterDiscountProbeCalls.incrementAndGet();
            return discount.calculate();
        };
        K2639217_BillComponent delivery = new K2639217_DeliveryFeeDecorator(discountProbe, new BigDecimal("300.00"));
        K2639217_BillComponent deliveryProbe = () -> {
            afterDeliveryProbeCalls.incrementAndGet();
            return delivery.calculate();
        };
        K2639217_BillComponent tax = new K2639217_TaxDecorator(deliveryProbe, new BigDecimal("5.00"));
        K2639217_BillComponent taxProbe = () -> {
            afterTaxProbeCalls.incrementAndGet();
            return tax.calculate();
        };

        K2639217_BillCalculationResult first = taxProbe.calculate();
        assertEquals(1, taxProbe != null ? afterTaxProbeCalls.get() : 0);
        assertEquals(1, afterDeliveryProbeCalls.get());
        assertEquals(1, afterDiscountProbeCalls.get());
        assertEquals(1, baseCalls.get());
        assertEquals(new BigDecimal("2793.75"), first.getTotalPayable());

        K2639217_BillCalculationResult second = taxProbe.calculate();
        assertEquals(2, afterTaxProbeCalls.get());
        assertEquals(2, afterDeliveryProbeCalls.get());
        assertEquals(2, afterDiscountProbeCalls.get());
        assertEquals(2, baseCalls.get());
        assertNotSame(first, second);
        assertEquals(first.getProductSubtotal(), second.getProductSubtotal());
        assertEquals(first.getDiscountAmount(), second.getDiscountAmount());
        assertEquals(first.getDiscountedProductSubtotal(), second.getDiscountedProductSubtotal());
        assertEquals(first.getDeliveryFee(), second.getDeliveryFee());
        assertEquals(first.getTaxAmount(), second.getTaxAmount());
        assertEquals(first.getTotalPayable(), second.getTotalPayable());

        // Verify all intermediate category values across all 4 categories via BillingService
        K2639217_BillingService billingService = new K2639217_BillingService();
        List<K2639217_CartItem> items = List.of(
                makeCartItem(1L, "VEG1", "Carrot", K2639217_Category.VEGETABLES, "2500.00", 1),
                makeCartItem(2L, "FRT1", "Mango", K2639217_Category.FRUITS, "2600.00", 1),
                makeCartItem(3L, "DRY1", "Cheese", K2639217_Category.DAIRY, "3200.00", 1),
                makeCartItem(4L, "HHE1", "Detergent", K2639217_Category.HOUSEHOLD_ESSENTIALS, "4500.00", 1)
        );
        K2639217_BillingResult result = billingService.calculate(items);
        assertTrue(result.isCheckoutEligible());
        assertTrue(result.isDiscountEligible());

        Map<String, K2639217_CategoryBillingSummary> byPrefix = result.getCategorySummaries().stream()
                .collect(Collectors.toMap(K2639217_CategoryBillingSummary::getCategoryCodePrefix, Function.identity()));

        K2639217_CategoryBillingSummary veg = byPrefix.get("VEG");
        assertEquals(new BigDecimal("2500.00"), veg.getProductSubtotal());
        assertEquals(new BigDecimal("125.00"), veg.getDiscountAmount());
        assertEquals(new BigDecimal("2375.00"), veg.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("300.00"), veg.getDeliveryFee());
        assertEquals(new BigDecimal("118.75"), veg.getTaxAmount());
        assertEquals(new BigDecimal("2793.75"), veg.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary frt = byPrefix.get("FRT");
        assertEquals(new BigDecimal("2600.00"), frt.getProductSubtotal());
        assertEquals(new BigDecimal("130.00"), frt.getDiscountAmount());
        assertEquals(new BigDecimal("2470.00"), frt.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("350.00"), frt.getDeliveryFee());
        assertEquals(new BigDecimal("123.50"), frt.getTaxAmount());
        assertEquals(new BigDecimal("2943.50"), frt.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary dry = byPrefix.get("DRY");
        assertEquals(new BigDecimal("3200.00"), dry.getProductSubtotal());
        assertEquals(new BigDecimal("256.00"), dry.getDiscountAmount());
        assertEquals(new BigDecimal("2944.00"), dry.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("400.00"), dry.getDeliveryFee());
        assertEquals(new BigDecimal("235.52"), dry.getTaxAmount());
        assertEquals(new BigDecimal("3579.52"), dry.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary hhe = byPrefix.get("HHE");
        assertEquals(new BigDecimal("4500.00"), hhe.getProductSubtotal());
        assertEquals(new BigDecimal("450.00"), hhe.getDiscountAmount());
        assertEquals(new BigDecimal("4050.00"), hhe.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("500.00"), hhe.getDeliveryFee());
        assertEquals(new BigDecimal("405.00"), hhe.getTaxAmount());
        assertEquals(new BigDecimal("4955.00"), hhe.getCategoryPayableAmount());

        assertEquals(new BigDecimal("12800.00"), result.getTotalProductSubtotal());
        assertEquals(new BigDecimal("961.00"), result.getTotalDiscount());
        assertEquals(new BigDecimal("11839.00"), result.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("1550.00"), result.getTotalDeliveryFee());
        assertEquals(new BigDecimal("882.77"), result.getTotalTax());
        assertEquals(new BigDecimal("14271.77"), result.getFinalPayableAmount());

        // Also verify original 4-category reference fixture (VEG 2250, FRT 3000, DRY 3300, HHE 4250 -> 14273.26)
        List<K2639217_CartItem> origItems = List.of(
                makeCartItem(11L, "VEG2", "Carrot", K2639217_Category.VEGETABLES, "2250.00", 1),
                makeCartItem(12L, "FRT2", "Mango", K2639217_Category.FRUITS, "3000.00", 1),
                makeCartItem(13L, "DRY2", "Cheese", K2639217_Category.DAIRY, "3300.00", 1),
                makeCartItem(14L, "HHE2", "Detergent", K2639217_Category.HOUSEHOLD_ESSENTIALS, "4250.00", 1)
        );
        K2639217_BillingResult origResult = billingService.calculate(origItems);
        assertTrue(origResult.isCheckoutEligible());
        assertTrue(origResult.isDiscountEligible());

        Map<String, K2639217_CategoryBillingSummary> origByPrefix = origResult.getCategorySummaries().stream()
                .collect(Collectors.toMap(K2639217_CategoryBillingSummary::getCategoryCodePrefix, Function.identity()));

        K2639217_CategoryBillingSummary oVeg = origByPrefix.get("VEG");
        assertEquals(new BigDecimal("2250.00"), oVeg.getProductSubtotal());
        assertEquals(new BigDecimal("112.50"), oVeg.getDiscountAmount());
        assertEquals(new BigDecimal("2137.50"), oVeg.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("300.00"), oVeg.getDeliveryFee());
        assertEquals(new BigDecimal("106.88"), oVeg.getTaxAmount());
        assertEquals(new BigDecimal("2544.38"), oVeg.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary oFrt = origByPrefix.get("FRT");
        assertEquals(new BigDecimal("3000.00"), oFrt.getProductSubtotal());
        assertEquals(new BigDecimal("150.00"), oFrt.getDiscountAmount());
        assertEquals(new BigDecimal("2850.00"), oFrt.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("350.00"), oFrt.getDeliveryFee());
        assertEquals(new BigDecimal("142.50"), oFrt.getTaxAmount());
        assertEquals(new BigDecimal("3342.50"), oFrt.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary oDry = origByPrefix.get("DRY");
        assertEquals(new BigDecimal("3300.00"), oDry.getProductSubtotal());
        assertEquals(new BigDecimal("264.00"), oDry.getDiscountAmount());
        assertEquals(new BigDecimal("3036.00"), oDry.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("400.00"), oDry.getDeliveryFee());
        assertEquals(new BigDecimal("242.88"), oDry.getTaxAmount());
        assertEquals(new BigDecimal("3678.88"), oDry.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary oHhe = origByPrefix.get("HHE");
        assertEquals(new BigDecimal("4250.00"), oHhe.getProductSubtotal());
        assertEquals(new BigDecimal("425.00"), oHhe.getDiscountAmount());
        assertEquals(new BigDecimal("3825.00"), oHhe.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("500.00"), oHhe.getDeliveryFee());
        assertEquals(new BigDecimal("382.50"), oHhe.getTaxAmount());
        assertEquals(new BigDecimal("4707.50"), oHhe.getCategoryPayableAmount());

        assertEquals(new BigDecimal("12800.00"), origResult.getTotalProductSubtotal());
        assertEquals(new BigDecimal("951.50"), origResult.getTotalDiscount());
        assertEquals(new BigDecimal("11848.50"), origResult.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("1550.00"), origResult.getTotalDeliveryFee());
        assertEquals(new BigDecimal("874.76"), origResult.getTotalTax());
        assertEquals(new BigDecimal("14273.26"), origResult.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 08 - AbstractCategoryBillingStrategy all four resolve* hooks consumed by Decorator chain")
    void testStrategyFourResolveHooksConsumedByDecoratorChain() {
        K2639217_Category cat = mutableCategory(); // VEG defaults: 2000 min, 5% disc, 300 fee, 5% tax
        K2639217_AbstractCategoryBillingStrategy custom = new K2639217_AbstractCategoryBillingStrategy("VEG") {
            @Override
            protected BigDecimal resolveMinimumOrder(K2639217_Category category) {
                return new BigDecimal("1500.00");
            }

            @Override
            protected BigDecimal resolveDiscountRate(K2639217_Category category) {
                return new BigDecimal("12.00");
            }

            @Override
            protected BigDecimal resolveDeliveryFee(K2639217_Category category) {
                return new BigDecimal("250.00");
            }

            @Override
            protected BigDecimal resolveTaxRate(K2639217_Category category) {
                return new BigDecimal("7.00");
            }
        };

        List<String> belowMinErrors = new ArrayList<>();
        custom.calculateCategory(cat, new BigDecimal("1499.99"), false, belowMinErrors);
        assertEquals(1, belowMinErrors.size());
        assertTrue(belowMinErrors.get(0).contains("1500.00"));

        List<String> validErrors = new ArrayList<>();
        K2639217_CategoryBillingSummary summary = custom.calculateCategory(
                cat, new BigDecimal("2000.00"), true, validErrors);
        assertTrue(validErrors.isEmpty());
        assertEquals(new BigDecimal("240.00"), summary.getDiscountAmount());       // 12% of 2000
        assertEquals(new BigDecimal("1760.00"), summary.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("250.00"), summary.getDeliveryFee());
        assertEquals(new BigDecimal("123.20"), summary.getTaxAmount());            // 7% of 1760
        assertEquals(new BigDecimal("2133.20"), summary.getCategoryPayableAmount());
    }

    @Test
    @DisplayName("Test 09 - Isolated DB integration: discount, delivery fee, and tax changes reflected via Decorator chain and restored")
    void testIsolatedDbDiscountDeliveryTaxChangesAndRollback() throws SQLException {
        String isolatedPath = System.getProperty("freshmart.schema.test.config");
        String prevConfig = System.getProperty("freshmart.db.config");
        if (isolatedPath != null && !isolatedPath.isBlank()) {
            System.setProperty("freshmart.db.config", isolatedPath);
        }
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        try {
            config.load();
        } finally {
            if (isolatedPath != null && !isolatedPath.isBlank()) {
                if (prevConfig == null) {
                    System.clearProperty("freshmart.db.config");
                } else {
                    System.setProperty("freshmart.db.config", prevConfig);
                }
            }
        }

        K2639217_DatabaseConnection dbConn = new K2639217_DatabaseConnection(config);
        try (Connection conn = dbConn.getConnection()) {
            try (Statement st = conn.createStatement();
                 ResultSet dbRs = st.executeQuery("SELECT DATABASE()")) {
                assertTrue(dbRs.next());
                assertEquals("freshmart_installation_test", dbRs.getString(1),
                        "Test must execute only against freshmart_installation_test");
            }

            conn.setAutoCommit(false);
            try {
                K2639217_BillingService billingService = new K2639217_BillingService(
                        new K2639217_CategoryBasedBillingStrategy(),
                        new K2639217_CategoryRepository(),
                        () -> conn);

                K2639217_Cart cart = new K2639217_Cart();
                cart.setItems(List.of(
                        makeCartItem(1L, "VEG1", "Carrot", K2639217_Category.VEGETABLES, "12000.00", 1)
                ));

                K2639217_BillingResult before = billingService.calculateWithLatestCategoryRules(conn, cart);
                assertEquals(new BigDecimal("600.00"), before.getTotalDiscount());
                assertEquals(new BigDecimal("300.00"), before.getTotalDeliveryFee());
                assertEquals(new BigDecimal("570.00"), before.getTotalTax());
                assertEquals(new BigDecimal("12270.00"), before.getFinalPayableAmount());

                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE categories SET discount_rate = 10.00, delivery_fee = 450.00, tax_rate = 12.00 WHERE prefix = 'VEG'")) {
                    assertEquals(1, ps.executeUpdate());
                }

                K2639217_BillingResult after = billingService.calculateWithLatestCategoryRules(conn, cart);
                assertEquals(new BigDecimal("1200.00"), after.getTotalDiscount());
                assertEquals(new BigDecimal("10800.00"), after.getDiscountedProductSubtotal());
                assertEquals(new BigDecimal("450.00"), after.getTotalDeliveryFee());
                assertEquals(new BigDecimal("1296.00"), after.getTotalTax());
                assertEquals(new BigDecimal("12546.00"), after.getFinalPayableAmount());
            } finally {
                conn.rollback();
            }
        }

        // Verify on a separate connection that rollback restored original VEG rates
        try (Connection verifyConn = dbConn.getConnection()) {
            K2639217_Category vegRestored = new K2639217_CategoryRepository().findByPrefix(verifyConn, "VEG");
            assertEquals(new BigDecimal("5.00"), vegRestored.getDiscountPercentage());
            assertEquals(new BigDecimal("300.00"), vegRestored.getDeliveryFee());
            assertEquals(new BigDecimal("5.00"), vegRestored.getTaxPercentage());
        }
    }
}
