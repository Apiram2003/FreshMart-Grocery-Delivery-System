package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Domain model representing a single line item in a customer or guest shopping cart.
 * Maps to the cart_items table (id, cart_id, product_id, quantity, unit_price)
 * and tracks live product revalidation state (price changes and availability warnings).
 */
public class K2639217_CartItem {

    private long cartItemId;
    private long cartId;
    private K2639217_Product product;
    private int quantity;
    private BigDecimal lastSeenUnitPrice;
    private BigDecimal previousUnitPrice;
    private boolean priceChanged;
    private boolean priceAcknowledged;
    private String availabilityWarning;

    public K2639217_CartItem() {
        this.lastSeenUnitPrice = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public K2639217_CartItem(long cartItemId, long cartId, K2639217_Product product,
                             int quantity, BigDecimal lastSeenUnitPrice) {
        this.cartItemId = cartItemId;
        this.cartId = cartId;
        this.product = Objects.requireNonNull(product, "Product must not be null.");
        setQuantity(quantity);
        setLastSeenUnitPrice(lastSeenUnitPrice != null ? lastSeenUnitPrice : product.getUnitPrice());
    }

    public long getCartItemId() {
        return cartItemId;
    }

    public void setCartItemId(long cartItemId) {
        this.cartItemId = cartItemId;
    }

    public long getCartId() {
        return cartId;
    }

    public void setCartId(long cartId) {
        this.cartId = cartId;
    }

    public K2639217_Product getProduct() {
        return product;
    }

    public void setProduct(K2639217_Product product) {
        this.product = Objects.requireNonNull(product, "Product must not be null.");
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Cart item quantity must be positive.");
        }
        this.quantity = quantity;
    }

    public BigDecimal getLastSeenUnitPrice() {
        return lastSeenUnitPrice;
    }

    public void setLastSeenUnitPrice(BigDecimal lastSeenUnitPrice) {
        if (lastSeenUnitPrice == null || lastSeenUnitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Last-seen unit price must be non-negative.");
        }
        this.lastSeenUnitPrice = lastSeenUnitPrice.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getPreviousUnitPrice() {
        return previousUnitPrice;
    }

    public void setPreviousUnitPrice(BigDecimal previousUnitPrice) {
        this.previousUnitPrice = previousUnitPrice == null
                ? null : previousUnitPrice.setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isPriceChanged() {
        return priceChanged;
    }

    public void setPriceChanged(boolean priceChanged) {
        this.priceChanged = priceChanged;
    }

    public boolean isPriceAcknowledged() {
        return priceAcknowledged;
    }

    public void setPriceAcknowledged(boolean priceAcknowledged) {
        this.priceAcknowledged = priceAcknowledged;
    }

    public String getAvailabilityWarning() {
        return availabilityWarning;
    }

    public void setAvailabilityWarning(String availabilityWarning) {
        this.availabilityWarning = availabilityWarning;
    }

    public BigDecimal getCurrentUnitPrice() {
        if (product != null && product.getUnitPrice() != null) {
            return product.getUnitPrice().setScale(2, RoundingMode.HALF_UP);
        }
        return lastSeenUnitPrice;
    }

    public BigDecimal getItemSubtotal() {
        return getCurrentUnitPrice()
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public boolean hasWarning() {
        return (availabilityWarning != null && !availabilityWarning.isBlank())
                || (priceChanged && !priceAcknowledged);
    }

    public boolean isEligibleForCheckout() {
        if (product == null || !product.isActive()) {
            return false;
        }
        if (!"In Stock".equals(product.computeEffectiveStockStatus())) {
            return false;
        }
        if (quantity <= 0 || quantity > product.getStockQuantity()) {
            return false;
        }
        return !priceChanged || priceAcknowledged;
    }
}
