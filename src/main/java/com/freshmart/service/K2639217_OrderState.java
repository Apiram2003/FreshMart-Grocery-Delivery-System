package com.freshmart.service;

import com.freshmart.model.K2639217_OrderStatus;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * State interface for FreshMart order lifecycle management (M06).
 * Encapsulates state-dependent transition eligibility, progression, dispatch,
 * COD delivery completion, cancellation, and terminal state behaviour.
 * Implementations are stateless and free of JDBC dependencies.
 */
public interface K2639217_OrderState {

    K2639217_OrderStatus getStatus();

    Set<K2639217_OrderStatus> getAllowedTransitions();

    default List<K2639217_OrderStatus> getAllowedProgressionStatuses() {
        List<K2639217_OrderStatus> list = new ArrayList<>();
        for (K2639217_OrderStatus candidate : getAllowedTransitions()) {
            if (candidate != K2639217_OrderStatus.CANCELLED) {
                list.add(candidate);
            }
        }
        return Collections.unmodifiableList(list);
    }

    default boolean canTransitionTo(K2639217_OrderStatus targetStatus) {
        return targetStatus != null && getAllowedTransitions().contains(targetStatus);
    }

    default boolean canCancel() {
        return canTransitionTo(K2639217_OrderStatus.CANCELLED);
    }

    default boolean isTerminal() {
        return getAllowedTransitions().isEmpty();
    }

    default void validateProgression(K2639217_OrderStatus targetStatus) {
        if (targetStatus == null) {
            throw new IllegalArgumentException("Target order status is required.");
        }
        if (targetStatus == K2639217_OrderStatus.CANCELLED) {
            throw new IllegalArgumentException("Use cancelOrder() for order cancellations.");
        }
        if (targetStatus == K2639217_OrderStatus.DELIVERED) {
            throw new IllegalStateException("Invalid status transition from "
                    + getStatus().getDisplayName() + " to " + targetStatus.getDisplayName()
                    + ". Delivery requires Cash on Delivery completion from Out for Delivery.");
        }
        if (!canTransitionTo(targetStatus)) {
            throw new IllegalStateException("Invalid status transition from "
                    + getStatus().getDisplayName() + " to " + targetStatus.getDisplayName() + ".");
        }
    }

    default void validateDispatch() {
        throw new IllegalStateException("Invalid status transition from "
                + getStatus().getDisplayName() + " to "
                + K2639217_OrderStatus.OUT_FOR_DELIVERY.getDisplayName() + ".");
    }

    default void validateDeliveryCompletion() {
        throw new IllegalStateException("Invalid status transition from "
                + getStatus().getDisplayName() + " to "
                + K2639217_OrderStatus.DELIVERED.getDisplayName() + ".");
    }

    default void validateCancellation() {
        if (!canCancel()) {
            throw new IllegalStateException("Order cannot be cancelled from status: "
                    + getStatus().getDisplayName() + ".");
        }
    }
}
