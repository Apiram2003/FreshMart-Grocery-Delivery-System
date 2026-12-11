package com.freshmart.service;

import java.util.Objects;

/**
 * Abstract Decorator wrapping a {@link K2639217_BillComponent} (M07).
 * Rejects null wrapped components and null calculation results.
 */
public abstract class K2639217_BillDecorator implements K2639217_BillComponent {

    protected final K2639217_BillComponent wrappedComponent;

    protected K2639217_BillDecorator(K2639217_BillComponent wrappedComponent) {
        this.wrappedComponent = Objects.requireNonNull(wrappedComponent, "Wrapped bill component must not be null.");
    }

    protected K2639217_BillCalculationResult calculateWrapped() {
        K2639217_BillCalculationResult result = wrappedComponent.calculate();
        if (result == null) {
            throw new IllegalStateException("Wrapped bill component returned null calculation result.");
        }
        return result;
    }
}
