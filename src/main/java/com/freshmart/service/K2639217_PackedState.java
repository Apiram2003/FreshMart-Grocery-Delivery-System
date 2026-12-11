package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatus;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Concrete State for {@link K2639217_OrderStatus#PACKED}.
 * Permits dispatch to OUT_FOR_DELIVERY and cancellation; rejects backward transitions and direct delivery.
 */
public final class K2639217_PackedState implements K2639217_OrderState {

    private static final Set<K2639217_OrderStatus> ALLOWED = Collections.unmodifiableSet(
            EnumSet.of(K2639217_OrderStatus.OUT_FOR_DELIVERY, K2639217_OrderStatus.CANCELLED));

    @Override
    public K2639217_OrderStatus getStatus() {
        return K2639217_OrderStatus.PACKED;
    }

    @Override
    public Set<K2639217_OrderStatus> getAllowedTransitions() {
        return ALLOWED;
    }

    @Override
    public void validateDispatch() {
        // Dispatch is permitted from PACKED (schedule and late-reason checks remain in OrderService).
    }
}
