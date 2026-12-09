package com.freshmart.model;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AG03.1 Domain Model Recovery Unit Tests")
class K2639217_DomainModelRecoveryTest {

    @Test
    @DisplayName("Role maps ADMIN and CUSTOMER to DB and excludes GUEST from persistence")
    void testRoleMapping() {
        assertEquals("ADMIN", K2639217_Role.ADMIN.getDbValue());
        assertEquals("CUSTOMER", K2639217_Role.CUSTOMER.getDbValue());
        assertNull(K2639217_Role.GUEST.getDbValue());
        assertFalse(K2639217_Role.GUEST.isPersistable());
        assertFalse(K2639217_Role.GUEST.isCustomerOrAbove());
        assertEquals(K2639217_Role.ADMIN, K2639217_Role.fromDbValue("ADMIN"));
        assertNull(K2639217_Role.fromDbValue("GUEST"));
    }

    @Test
    @DisplayName("Administrator and Customer enforce role invariants and non-sensitive toString")
    void testUserHierarchyAndRoleInvariants() {
        K2639217_Administrator admin = new K2639217_Administrator(1L, "admin@freshmart.com", "admin");
        assertTrue(admin.isAdministrator());
        assertThrows(IllegalArgumentException.class, () -> admin.setRole(K2639217_Role.CUSTOMER));

        K2639217_Customer customer = new K2639217_Customer(
                10L, 20L, "cust@example.com", "cust@example.com",
                "200012345678", "Test Customer", "+94771234567", "Colombo 03");
        assertFalse(customer.isAdministrator());
        assertEquals(10L, customer.getId());
        assertEquals(10L, customer.getUserId());
        assertEquals(20L, customer.getCustomerId());
        assertThrows(IllegalArgumentException.class, () -> customer.setRole(K2639217_Role.ADMIN));

        String custStr = customer.toString();
        assertFalse(custStr.contains("200012345678"));
        assertFalse(custStr.contains("+94771234567"));
        assertFalse(custStr.contains("Colombo 03"));
        assertFalse(custStr.contains("cust@example.com"));
    }

    @Test
    @DisplayName("Category preserves original rates with BigDecimal scale 2")
    void testCategoryRates() {
        assertEquals(new BigDecimal("300.00"), K2639217_Category.VEGETABLES.getDeliveryFee());
        assertEquals(new BigDecimal("2000.00"), K2639217_Category.VEGETABLES.getMinimumOrderValue());
        assertEquals(new BigDecimal("350.00"), K2639217_Category.FRUITS.getDeliveryFee());
        assertEquals(new BigDecimal("400.00"), K2639217_Category.DAIRY.getDeliveryFee());
        assertEquals(new BigDecimal("500.00"), K2639217_Category.HOUSEHOLD_ESSENTIALS.getDeliveryFee());
        assertEquals(new BigDecimal("10.00"), K2639217_Category.HOUSEHOLD_ESSENTIALS.getTaxPercentage());
    }

    @Test
    @DisplayName("Product enforces immutable code, restrictive-only override, and DB status mapping")
    void testProductInvariants() {
        K2639217_Product product = new K2639217_Product();
        product.setProductCode("VEG0099");
        assertThrows(IllegalStateException.class, () -> product.setProductCode("VEG0100"));

        product.setStockQuantity(5);
        product.setLowStockThreshold(10);
        product.setManualStockStatusOverride("In Stock");
        assertEquals("Low Stock", product.computeEffectiveStockStatus());

        product.setManualStockStatusOverride("Out of Stock");
        assertEquals("Out of Stock", product.computeEffectiveStockStatus());

        assertEquals("IN_STOCK", K2639217_Product.toDbStockStatus("In Stock"));
        assertEquals("Low Stock", K2639217_Product.fromDbStockStatus("LOW_STOCK"));
    }
}
