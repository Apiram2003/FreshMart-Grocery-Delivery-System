package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatus;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Stateless State resolver mapping persisted {@link K2639217_OrderStatus} values
 * to their corresponding {@link K2639217_OrderState} implementations (M06).
 */
public final class K2639217_OrderStateFactory {

    private static final Map<K2639217_OrderStatus, K2639217_OrderState> STATES;

    static {
        Map<K2639217_OrderStatus, K2639217_OrderState> map = new EnumMap<>(K2639217_OrderStatus.class);
        map.put(K2639217_OrderStatus.CONFIRMED, new K2639217_ConfirmedState());
        map.put(K2639217_OrderStatus.PROCESSING, new K2639217_ProcessingState());
        map.put(K2639217_OrderStatus.PACKED, new K2639217_PackedState());
        map.put(K2639217_OrderStatus.OUT_FOR_DELIVERY, new K2639217_OutForDeliveryState());
        map.put(K2639217_OrderStatus.DELIVERED, new K2639217_DeliveredState());
        map.put(K2639217_OrderStatus.CANCELLED, new K2639217_CancelledState());
        STATES = Collections.unmodifiableMap(map);
    }

    private K2639217_OrderStateFactory() {
    }

    public static K2639217_OrderState resolve(K2639217_OrderStatus status) {
        if (status == null) {
            throw new IllegalArgumentException("Order status must not be null.");
        }
        K2639217_OrderState state = STATES.get(status);
        if (state == null) {
            throw new IllegalArgumentException("Unsupported order status: " + status);
        }
        return state;
    }
}
