package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatus;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Concrete State for {@link K2639217_OrderStatus#OUT_FOR_DELIVERY}.
 * Permits delivery completion via COD validation; rejects cancellation, backward transitions,
 * duplicate dispatch, and generic progression bypassing COD payment.
 */
public final class K2639217_OutForDeliveryState implements K2639217_OrderState {

    private static final Set<K2639217_OrderStatus> ALLOWED = Collections.unmodifiableSet(
            EnumSet.of(K2639217_OrderStatus.DELIVERED));

    @Override
    public K2639217_OrderStatus getStatus() {
        return K2639217_OrderStatus.OUT_FOR_DELIVERY;
    }

    @Override
    public Set<K2639217_OrderStatus> getAllowedTransitions() {
        return ALLOWED;
    }

    @Override
    public void validateDeliveryCompletion() {
        // Delivery completion is permitted from OUT_FOR_DELIVERY (COD payment checks remain in OrderService).
    }
}
