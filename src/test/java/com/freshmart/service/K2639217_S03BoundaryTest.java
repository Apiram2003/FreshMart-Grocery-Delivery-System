package com.freshmart.service;

import com.freshmart.model.K2639217_Administrator;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_Product;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S03 boundary verification tests for category minimums, discount threshold,
 * mixed-category minimum enforcement, and inverted stock movement date range validation.
 */
@DisplayName("S03 Boundary & Validation Tests")
class K2639217_S03BoundaryTest {

    private K2639217_BillingService billingService;

    @BeforeEach
    void setUp() {
        billingService = new K2639217_BillingService(new K2639217_CategoryBasedBillingStrategy());
    }

    @Test
    @DisplayName("Category minimum order boundaries (1999.99/2000.00, 2499.99/2500.00, 2999.99/3000.00, 3999.99/4000.00)")
    void testAllCategoryMinimumBoundaries() {
        assertCategoryMinBoundary(K2639217_Category.VEGETABLES, "1999.99", "2000.00", "2000.01");
        assertCategoryMinBoundary(K2639217_Category.FRUITS, "2499.99", "2500.00", "2500.01");
        assertCategoryMinBoundary(K2639217_Category.DAIRY, "2999.99", "3000.00", "3000.01");
        assertCategoryMinBoundary(K2639217_Category.HOUSEHOLD_ESSENTIALS, "3999.99", "4000.00", "4000.01");
    }

    @Test
    @DisplayName("Mixed-category order enforces minimum for every included category")
    void testMixedCategoryEnforcesEveryMinimum() {
        K2639217_CartItem vegBelow = item(K2639217_Category.VEGETABLES, "1999.99");
        K2639217_CartItem hheAbove = item(K2639217_Category.HOUSEHOLD_ESSENTIALS, "4000.00");

        K2639217_BillingResult result = billingService.calculate(List.of(vegBelow, hheAbove));
        assertFalse(result.isCheckoutEligible(), "Mixed order with one category below minimum must be rejected");
        assertFalse(result.getValidationErrors().isEmpty());
    }

    @Test
    @DisplayName("Discount boundary: 9999.99 and 10000.00 receive zero discount; 10000.01 receives category discount before tax")
    void testDiscountThresholdBoundaries() {
        // 9,999.99 (VEG 4000.00 + FRT 5999.99) -> no discount
        K2639217_BillingResult r9999 = billingService.calculate(List.of(
                item(K2639217_Category.VEGETABLES, "4000.00"),
                item(K2639217_Category.FRUITS, "5999.99")));
        assertTrue(r9999.isCheckoutEligible());
        assertFalse(r9999.isDiscountEligible());
        assertEquals(0, BigDecimal.ZERO.compareTo(r9999.getTotalDiscount()));
        assertEquals(new BigDecimal("650.00"), r9999.getTotalDeliveryFee());
        // Tax: 5% of 4000.00 (200.00) + 5% of 5999.99 (300.00 HALF_UP from 299.9995) = 500.00
        assertEquals(new BigDecimal("500.00"), r9999.getTotalTax());
        assertEquals(new BigDecimal("11149.99"), r9999.getFinalPayableAmount());

        // 10,000.00 (VEG 4000.00 + FRT 6000.00) -> strictly > 10000 required, so no discount
        K2639217_BillingResult r10000 = billingService.calculate(List.of(
                item(K2639217_Category.VEGETABLES, "4000.00"),
                item(K2639217_Category.FRUITS, "6000.00")));
        assertTrue(r10000.isCheckoutEligible());
        assertFalse(r10000.isDiscountEligible());
        assertEquals(0, BigDecimal.ZERO.compareTo(r10000.getTotalDiscount()));
        assertEquals(new BigDecimal("650.00"), r10000.getTotalDeliveryFee());
        assertEquals(new BigDecimal("500.00"), r10000.getTotalTax());
        assertEquals(new BigDecimal("11150.00"), r10000.getFinalPayableAmount());

        // 10,000.01 (VEG 4000.00 + FRT 6000.01) -> discount applies before tax
        K2639217_BillingResult r1000001 = billingService.calculate(List.of(
                item(K2639217_Category.VEGETABLES, "4000.00"),
                item(K2639217_Category.FRUITS, "6000.01")));
        assertTrue(r1000001.isCheckoutEligible());
        assertTrue(r1000001.isDiscountEligible());
        // VEG: 4000.00 * 5% = 200.00; discounted = 3800.00; tax = 190.00; delivery = 300.00
        // FRT: 6000.01 * 5% = 300.0005 -> 300.00; discounted = 5700.01; tax = 285.0005 -> 285.00; delivery = 350.00
        assertEquals(new BigDecimal("500.00"), r1000001.getTotalDiscount());
        assertEquals(new BigDecimal("650.00"), r1000001.getTotalDeliveryFee());
        assertEquals(new BigDecimal("475.00"), r1000001.getTotalTax());
        assertEquals(new BigDecimal("10625.01"), r1000001.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Inverted stock movement date range throws IllegalArgumentException")
    void testInvertedStockMovementDateRangeRejected() {
        K2639217_SessionManager sm = new K2639217_SessionManager();
        K2639217_Administrator admin = new K2639217_Administrator();
        admin.setId(1L);
        admin.setUsername("admin");
        sm.loginAsAdministrator(admin);
        K2639217_InventoryService invService = new K2639217_InventoryService(
                new K2639217_ProductRepository(), new K2639217_StockMovementRepository(), sm);

        Connection dummyConn = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (p, m, a) -> null);

        LocalDateTime from = LocalDateTime.of(2026, 12, 10, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 9, 23, 59);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                invService.getMovementHistory(dummyConn, 0L, null, null, from, to));
        assertTrue(ex.getMessage().contains("Start date must not be after end date"));
    }

    private void assertCategoryMinBoundary(K2639217_Category category, String below, String exact, String above) {
        K2639217_BillingResult rBelow = billingService.calculate(List.of(item(category, below)));
        assertFalse(rBelow.isCheckoutEligible(), category.getCategoryName() + " " + below + " should be rejected");

        K2639217_BillingResult rExact = billingService.calculate(List.of(item(category, exact)));
        assertTrue(rExact.isCheckoutEligible(), category.getCategoryName() + " " + exact + " should be accepted");

        K2639217_BillingResult rAbove = billingService.calculate(List.of(item(category, above)));
        assertTrue(rAbove.isCheckoutEligible(), category.getCategoryName() + " " + above + " should be accepted");
    }

    private static K2639217_CartItem item(K2639217_Category category, String price) {
        K2639217_Product p = new K2639217_Product();
        p.setProductId(category.getId());
        p.setProductCode(category.getCodePrefix() + "0001");
        p.setProductName(category.getCategoryName() + " Item");
        p.setCategory(category);
        p.setUnitPrice(new BigDecimal(price));
        p.setStockQuantity(50);
        p.setStockStatus("In Stock");
        p.setActive(true);
        return new K2639217_CartItem(0L, 0L, p, 1, p.getUnitPrice());
    }
}
