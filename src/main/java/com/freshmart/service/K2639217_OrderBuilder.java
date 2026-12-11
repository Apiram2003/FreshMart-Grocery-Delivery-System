package com.freshmart.service;

import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Order;

import java.time.LocalDate;
import java.util.List;

/**
 * Builder abstraction for step-by-step construction and validation
 * of a delivery {@link K2639217_Order} before database persistence.
 */
public interface K2639217_OrderBuilder {

    K2639217_OrderBuilder reset();

    K2639217_OrderBuilder withCheckoutToken(String checkoutToken);

    K2639217_OrderBuilder withCustomer(K2639217_Customer customer);

    K2639217_OrderBuilder withDeliveryDetails(String deliveryAddress,
                                              String deliveryContact,
                                              String instructions);

    K2639217_OrderBuilder withDeliverySchedule(LocalDate deliveryDate,
                                               K2639217_DeliveryTimeSlot deliverySlot);

    K2639217_OrderBuilder withItems(List<K2639217_CartItem> lockedItems);

    K2639217_OrderBuilder withBillingSummary(K2639217_BillingResult billingResult);

    K2639217_Order build();
}
