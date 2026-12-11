package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatus;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Concrete State for {@link K2639217_OrderStatus#CONFIRMED}.
 * Permits progression to PROCESSING and cancellation; rejects dispatch and delivery completion.
 */
public final class K2639217_ConfirmedState implements K2639217_OrderState {

    private static final Set<K2639217_OrderStatus> ALLOWED = Collections.unmodifiableSet(
            EnumSet.of(K2639217_OrderStatus.PROCESSING, K2639217_OrderStatus.CANCELLED));

    @Override
    public K2639217_OrderStatus getStatus() {
        return K2639217_OrderStatus.CONFIRMED;
    }

    @Override
    public Set<K2639217_OrderStatus> getAllowedTransitions() {
        return ALLOWED;
    }
}
