package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AG05 Billing Engine & Category Calculation Tests")
class K2639217_BillingServiceTest {

    private final K2639217_BillingService billingService = new K2639217_BillingService();

    private K2639217_CartItem makeItem(long productId, String code, String name,
                                       K2639217_Category category, String unitPrice,
                                       int quantity, int stockQuantity) {
        K2639217_Product product = new K2639217_Product();
        product.setProductId(productId);
        product.setProductCode(code);
        product.setProductName(name);
        product.setCategory(category);
        product.setUnitPrice(new BigDecimal(unitPrice));
        product.setStockQuantity(stockQuantity);
        product.setLowStockThreshold(10);
        product.setStockStatus(product.computeEffectiveStockStatus());
        product.setSoftDelete(false);
        product.setUnitOfMeasure("KG");
        K2639217_CartItem item = new K2639217_CartItem(productId, 1L, product, quantity, product.getUnitPrice());
        item.setPriceAcknowledged(true);
        return item;
    }

    @Test
    @DisplayName("Test 01 - Empty cart returns zero totals and checkout ineligible")
    void test01EmptyCart() {
        K2639217_BillingResult result = billingService.calculate(Collections.emptyList());
        assertEquals(new BigDecimal("0.00"), result.getTotalProductSubtotal());
        assertEquals(new BigDecimal("0.00"), result.getFinalPayableAmount());
        assertFalse(result.isCheckoutEligible());
        assertFalse(result.isDiscountEligible());
        assertTrue(result.getCategorySummaries().isEmpty());
    }

    @Test
    @DisplayName("Test 02 - Vegetables minimum order 2000.00")
    void test02VegetablesMinimumOrder() {
        K2639217_CartItem veg = makeItem(1L, "VEG-0001", "Carrots",
                K2639217_Category.VEGETABLES, "2000.00", 1, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(veg));
        assertTrue(result.isCheckoutEligible());
        assertFalse(result.isDiscountEligible());
        assertEquals(new BigDecimal("2000.00"), result.getTotalProductSubtotal());
        assertEquals(new BigDecimal("0.00"), result.getTotalDiscount());
        assertEquals(new BigDecimal("300.00"), result.getTotalDeliveryFee());
        assertEquals(new BigDecimal("100.00"), result.getTotalTax());
        assertEquals(new BigDecimal("2400.00"), result.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 03 - Vegetables below minimum 1999.99")
    void test03BelowMinimum() {
        K2639217_CartItem veg = makeItem(1L, "VEG-0001", "Carrots",
                K2639217_Category.VEGETABLES, "1999.99", 1, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(veg));
        assertFalse(result.isCheckoutEligible());
        assertEquals(1, result.getCategorySummaries().size());
        K2639217_CategoryBillingSummary summary = result.getCategorySummaries().get(0);
        assertFalse(summary.isMinimumOrderMet());
        assertEquals(new BigDecimal("0.01"), summary.getMinimumOrderShortfall());
    }

    @Test
    @DisplayName("Test 04 - Discount threshold boundary 9999.99 and 10000.00 are not eligible")
    void test04DiscountThresholdBoundary() {
        K2639217_CartItem vegBelow = makeItem(1L, "VEG-0001", "Potatoes",
                K2639217_Category.VEGETABLES, "9999.99", 1, 50);
        K2639217_BillingResult resBelow = billingService.calculate(List.of(vegBelow));
        assertTrue(resBelow.isCheckoutEligible());
        assertFalse(resBelow.isDiscountEligible());
        assertEquals(new BigDecimal("0.00"), resBelow.getTotalDiscount());
        assertEquals(new BigDecimal("300.00"), resBelow.getTotalDeliveryFee());
        assertEquals(new BigDecimal("500.00"), resBelow.getTotalTax());
        assertEquals(new BigDecimal("10799.99"), resBelow.getFinalPayableAmount());

        K2639217_CartItem veg = makeItem(1L, "VEG-0001", "Potatoes",
                K2639217_Category.VEGETABLES, "10000.00", 1, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(veg));
        assertTrue(result.isCheckoutEligible());
        assertFalse(result.isDiscountEligible());
        assertEquals(new BigDecimal("0.00"), result.getTotalDiscount());
        assertEquals(new BigDecimal("300.00"), result.getTotalDeliveryFee());
        assertEquals(new BigDecimal("500.00"), result.getTotalTax());
        assertEquals(new BigDecimal("10800.00"), result.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 05 - Above discount threshold 10000.01 applies 5% discount with HALF_UP rounding")
    void test05AboveDiscountThreshold() {
        K2639217_CartItem veg = makeItem(1L, "VEG-0001", "Organic Bundle",
                K2639217_Category.VEGETABLES, "10000.01", 1, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(veg));
        assertTrue(result.isCheckoutEligible());
        assertTrue(result.isDiscountEligible());
        assertEquals(new BigDecimal("500.00"), result.getTotalDiscount());
        assertEquals(new BigDecimal("9500.01"), result.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("300.00"), result.getTotalDeliveryFee());
        assertEquals(new BigDecimal("475.00"), result.getTotalTax());
        assertEquals(new BigDecimal("10275.01"), result.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 06 - Dairy eligible discount 12000.00")
    void test06DairyEligibleDiscount() {
        K2639217_CartItem dairy = makeItem(2L, "DRY-0001", "Cheese Block",
                K2639217_Category.DAIRY, "12000.00", 1, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(dairy));
        assertTrue(result.isCheckoutEligible());
        assertTrue(result.isDiscountEligible());
        assertEquals(new BigDecimal("960.00"), result.getTotalDiscount());
        assertEquals(new BigDecimal("11040.00"), result.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("400.00"), result.getTotalDeliveryFee());
        assertEquals(new BigDecimal("883.20"), result.getTotalTax());
        assertEquals(new BigDecimal("12323.20"), result.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 07 - Household Essentials eligible discount 15000.00")
    void test07HouseholdEssentials() {
        K2639217_CartItem hh = makeItem(3L, "HHE-0001", "Detergent Pack",
                K2639217_Category.HOUSEHOLD_ESSENTIALS, "15000.00", 1, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(hh));
        assertTrue(result.isCheckoutEligible());
        assertTrue(result.isDiscountEligible());
        assertEquals(new BigDecimal("1500.00"), result.getTotalDiscount());
        assertEquals(new BigDecimal("13500.00"), result.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("500.00"), result.getTotalDeliveryFee());
        assertEquals(new BigDecimal("1350.00"), result.getTotalTax());
        assertEquals(new BigDecimal("15350.00"), result.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 08 - Mixed-category eligible order exact totals and category breakdown")
    void test08MixedCategoryEligibleOrder() {
        K2639217_CartItem veg = makeItem(1L, "VEG-0001", "Tomatoes",
                K2639217_Category.VEGETABLES, "1400.00", 2, 50);
        K2639217_CartItem fruit = makeItem(2L, "FRT-0001", "Mangoes",
                K2639217_Category.FRUITS, "900.00", 3, 50);
        K2639217_CartItem dairy = makeItem(3L, "DRY-0001", "Butter",
                K2639217_Category.DAIRY, "2500.00", 2, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(veg, fruit, dairy));
        assertTrue(result.isCheckoutEligible());
        assertTrue(result.isDiscountEligible());
        assertEquals(new BigDecimal("10500.00"), result.getTotalProductSubtotal());
        assertEquals(new BigDecimal("675.00"), result.getTotalDiscount());
        assertEquals(new BigDecimal("9825.00"), result.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("1050.00"), result.getTotalDeliveryFee());
        assertEquals(new BigDecimal("629.25"), result.getTotalTax());
        assertEquals(new BigDecimal("11504.25"), result.getFinalPayableAmount());

        K2639217_CategoryBillingSummary vegSum = result.getCategorySummaries().get(0);
        assertEquals(new BigDecimal("140.00"), vegSum.getDiscountAmount());
        assertEquals(new BigDecimal("2660.00"), vegSum.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("300.00"), vegSum.getDeliveryFee());
        assertEquals(new BigDecimal("133.00"), vegSum.getTaxAmount());
        assertEquals(new BigDecimal("3093.00"), vegSum.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary fruitSum = result.getCategorySummaries().get(1);
        assertEquals(new BigDecimal("135.00"), fruitSum.getDiscountAmount());
        assertEquals(new BigDecimal("2565.00"), fruitSum.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("350.00"), fruitSum.getDeliveryFee());
        assertEquals(new BigDecimal("128.25"), fruitSum.getTaxAmount());
        assertEquals(new BigDecimal("3043.25"), fruitSum.getCategoryPayableAmount());

        K2639217_CategoryBillingSummary dairySum = result.getCategorySummaries().get(2);
        assertEquals(new BigDecimal("400.00"), dairySum.getDiscountAmount());
        assertEquals(new BigDecimal("4600.00"), dairySum.getDiscountedProductSubtotal());
        assertEquals(new BigDecimal("400.00"), dairySum.getDeliveryFee());
        assertEquals(new BigDecimal("368.00"), dairySum.getTaxAmount());
        assertEquals(new BigDecimal("5368.00"), dairySum.getCategoryPayableAmount());

        BigDecimal sumOfCategories = vegSum.getCategoryPayableAmount()
                .add(fruitSum.getCategoryPayableAmount())
                .add(dairySum.getCategoryPayableAmount());
        assertEquals(sumOfCategories, result.getFinalPayableAmount());
    }

    @Test
    @DisplayName("Test 09 - Multiple products in same category charge delivery fee only once")
    void test09MultipleProductsSameCategorySingleDeliveryFee() {
        K2639217_CartItem v1 = makeItem(1L, "VEG-0001", "Carrots",
                K2639217_Category.VEGETABLES, "1200.00", 1, 50);
        K2639217_CartItem v2 = makeItem(2L, "VEG-0002", "Beans",
                K2639217_Category.VEGETABLES, "1000.00", 1, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(v1, v2));
        assertEquals(1, result.getCategorySummaries().size());
        assertEquals(new BigDecimal("300.00"), result.getTotalDeliveryFee());
        assertEquals(new BigDecimal("2200.00"), result.getTotalProductSubtotal());
    }

    @Test
    @DisplayName("Test 10 - Mixed-category minimum failure cannot be bypassed by overall subtotal")
    void test10MixedCategoryMinimumFailure() {
        K2639217_CartItem veg = makeItem(1L, "VEG-0001", "Carrots",
                K2639217_Category.VEGETABLES, "1500.00", 1, 50);
        K2639217_CartItem dairy = makeItem(2L, "DRY-0001", "Cheese",
                K2639217_Category.DAIRY, "10500.00", 1, 50);

        K2639217_BillingResult result = billingService.calculate(List.of(veg, dairy));
        assertTrue(result.isDiscountEligible());
        assertFalse(result.isCheckoutEligible());
        assertFalse(result.getCategorySummaries().get(0).isMinimumOrderMet());
        assertEquals(new BigDecimal("500.00"), result.getCategorySummaries().get(0).getMinimumOrderShortfall());
        assertTrue(result.getCategorySummaries().get(1).isMinimumOrderMet());
    }

    @Test
    @DisplayName("Additional - Changed rates, zero rates, invalid rates, and precision overflow")
    void testChangedZeroInvalidRatesAndOverflow() {
        K2639217_Category zeroCat = new K2639217_Category(1L, "VEG", "Vegetables", "Zero rates",
                new BigDecimal("0.00"), new BigDecimal("500.00"),
                new BigDecimal("0.00"), new BigDecimal("0.00"));
        K2639217_CartItem zeroItem = makeItem(1L, "VEG-0001", "Carrots", zeroCat, "12000.00", 1, 50);
        K2639217_BillingResult zeroRes = billingService.calculate(List.of(zeroItem));
        assertTrue(zeroRes.isCheckoutEligible());
        assertEquals(new BigDecimal("0.00"), zeroRes.getTotalDiscount());
        assertEquals(new BigDecimal("0.00"), zeroRes.getTotalDeliveryFee());
        assertEquals(new BigDecimal("0.00"), zeroRes.getTotalTax());
        assertEquals(new BigDecimal("12000.00"), zeroRes.getFinalPayableAmount());

        K2639217_Category negRate = new K2639217_Category(1L, "VEG", "Vegetables", "Neg",
                new BigDecimal("100.00"), new BigDecimal("500.00"),
                new BigDecimal("-1.00"), new BigDecimal("5.00"));
        assertThrows(IllegalArgumentException.class, () ->
                billingService.calculate(List.of(makeItem(1L, "VEG-0001", "Carrots", negRate, "1000.00", 1, 50))));

        K2639217_Category overRate = new K2639217_Category(1L, "VEG", "Vegetables", "Over",
                new BigDecimal("100.00"), new BigDecimal("500.00"),
                new BigDecimal("5.00"), new BigDecimal("101.00"));
        assertThrows(IllegalArgumentException.class, () ->
                billingService.calculate(List.of(makeItem(1L, "VEG-0001", "Carrots", overRate, "1000.00", 1, 50))));

        K2639217_CartItem overflowItem = makeItem(1L, "VEG-0001", "Bulk",
                K2639217_Category.VEGETABLES, "9999999999.00", 2, 50);
        assertThrows(IllegalArgumentException.class, () -> billingService.calculate(List.of(overflowItem)));
    }

    @Test
    @DisplayName("Additional - Invalid product price, Low Stock, Out of Stock, soft-deleted, and unacknowledged price")
    void testCartStateAndProductValidationErrors() {
        K2639217_CartItem badPrice = makeItem(1L, "VEG-0001", "Bad",
                K2639217_Category.VEGETABLES, "100.123", 1, 50);
        assertThrows(IllegalArgumentException.class, () -> billingService.calculate(List.of(badPrice)));

        // Low Stock item
        K2639217_CartItem lowStock = makeItem(2L, "VEG-0002", "LowVeg",
                K2639217_Category.VEGETABLES, "2500.00", 1, 5);
        assertFalse(billingService.calculate(List.of(lowStock)).isCheckoutEligible());

        // Out of Stock item
        K2639217_CartItem outOfStock = makeItem(3L, "VEG-0003", "OutVeg",
                K2639217_Category.VEGETABLES, "2500.00", 1, 0);
        assertFalse(billingService.calculate(List.of(outOfStock)).isCheckoutEligible());

        // Soft-deleted item
        K2639217_CartItem deleted = makeItem(4L, "VEG-0004", "DelVeg",
                K2639217_Category.VEGETABLES, "2500.00", 1, 30);
        deleted.getProduct().setSoftDelete(true);
        assertFalse(billingService.calculate(List.of(deleted)).isCheckoutEligible());

        // Insufficient stock (requested 25 > available 20)
        K2639217_CartItem insufficient = makeItem(5L, "VEG-0005", "InsuffVeg",
                K2639217_Category.VEGETABLES, "200.00", 25, 20);
        assertFalse(billingService.calculate(List.of(insufficient)).isCheckoutEligible());

        // Unacknowledged price change
        K2639217_CartItem priceChanged = makeItem(6L, "VEG-0006", "PriceVeg",
                K2639217_Category.VEGETABLES, "2500.00", 1, 30);
        priceChanged.setPriceChanged(true);
        priceChanged.setPriceAcknowledged(false);
        assertFalse(billingService.calculate(List.of(priceChanged)).isCheckoutEligible());
    }

    @Test
    @DisplayName("Database Integration - Uses live category rules from freshmart_db (rollback-safe)")
    void testDatabaseCategoryRulesIntegration() throws SQLException {
        K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
        config.load();
        try (Connection conn = new K2639217_DatabaseConnection(config).getConnection()) {
            conn.setAutoCommit(false);
            try {
                // Temporarily alter Vegetables delivery_fee inside uncommitted transaction
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE categories SET delivery_fee = 450.00 WHERE prefix = 'VEG'")) {
                    ps.executeUpdate();
                }

                K2639217_Cart cart = new K2639217_Cart();
                cart.addItem(makeItem(1L, "VEG-0001", "Carrots",
                        K2639217_Category.VEGETABLES, "2000.00", 1, 50));

                K2639217_BillingResult result = billingService.calculateWithLatestCategoryRules(conn, cart);
                assertTrue(result.isCheckoutEligible());
                assertEquals(new BigDecimal("450.00"), result.getTotalDeliveryFee());
                assertEquals(new BigDecimal("2550.00"), result.getFinalPayableAmount());
            } finally {
                conn.rollback();
            }
        }
    }
}
