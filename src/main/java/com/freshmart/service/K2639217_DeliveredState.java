package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatus;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Terminal State for {@link K2639217_OrderStatus#DELIVERED}.
 * Rejects all further progression, dispatch, cancellation, and duplicate delivery completion.
 */
public final class K2639217_DeliveredState implements K2639217_OrderState {

    private static final Set<K2639217_OrderStatus> ALLOWED = Collections.unmodifiableSet(
            EnumSet.noneOf(K2639217_OrderStatus.class));

    @Override
    public K2639217_OrderStatus getStatus() {
        return K2639217_OrderStatus.DELIVERED;
    }

    @Override
    public Set<K2639217_OrderStatus> getAllowedTransitions() {
        return ALLOWED;
    }
}
