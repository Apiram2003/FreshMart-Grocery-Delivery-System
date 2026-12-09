package com.freshmart.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Domain model representing a persistent customer shopping cart or in-memory guest cart.
 * Maps to the carts table (id, customer_id, create_ts, update_ts).
 */
public class K2639217_Cart {

    private long cartId;
    private long customerId;
    private boolean guestCart;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final List<K2639217_CartItem> items;

    public K2639217_Cart() {
        this.items = new ArrayList<>();
    }

    public K2639217_Cart(long cartId, long customerId, boolean guestCart,
                         LocalDateTime createdAt, LocalDateTime updatedAt,
                         List<K2639217_CartItem> items) {
        this.cartId = cartId;
        this.customerId = customerId;
        this.guestCart = guestCart;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.items = items == null ? new ArrayList<>() : new ArrayList<>(items);
    }

    public long getCartId() {
        return cartId;
    }

    public void setCartId(long cartId) {
        this.cartId = cartId;
    }

    public long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(long customerId) {
        this.customerId = customerId;
    }

    public boolean isGuestCart() {
        return guestCart;
    }

    public void setGuestCart(boolean guestCart) {
        this.guestCart = guestCart;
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

    public List<K2639217_CartItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    public void setItems(List<K2639217_CartItem> newItems) {
        this.items.clear();
        if (newItems != null) {
            this.items.addAll(newItems);
        }
    }

    public void addItem(K2639217_CartItem item) {
        if (item != null) {
            this.items.add(item);
        }
    }

    public int getDistinctProductCount() {
        return items.size();
    }

    public int getTotalUnits() {
        int total = 0;
        for (K2639217_CartItem item : items) {
            total += item.getQuantity();
        }
        return total;
    }

    public BigDecimal getEstimatedSubtotal() {
        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (K2639217_CartItem item : items) {
            total = total.add(item.getItemSubtotal());
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    public boolean hasUnacknowledgedPriceChanges() {
        for (K2639217_CartItem item : items) {
            if (item.isPriceChanged() && !item.isPriceAcknowledged()) {
                return true;
            }
        }
        return false;
    }

    public boolean hasAvailabilityWarnings() {
        for (K2639217_CartItem item : items) {
            if (item.getAvailabilityWarning() != null && !item.getAvailabilityWarning().isBlank()) {
                return true;
            }
        }
        return false;
    }

    public boolean isReadyForFutureCheckout() {
        if (items.isEmpty()) {
            return false;
        }
        for (K2639217_CartItem item : items) {
            if (!item.isEligibleForCheckout()) {
                return false;
            }
        }
        return true;
    }
}
