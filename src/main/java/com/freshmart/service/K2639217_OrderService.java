package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Service layer for Delivery Order Management (M08) and atomic checkout transactions.
 * Enforces Asia/Colombo delivery date window (tomorrow through +14 days),
 * customer-only order placement, UUID checkout idempotency, ascending product row locking,
 * stock deduction with ORDER_DEDUCTION movements, immutable snapshots, and invoice creation.
 */
public class K2639217_OrderService {

    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Colombo");
    public static final int MIN_LEAD_DAYS = 1;
    public static final int MAX_LEAD_DAYS = 14;
    private static final String CONTACT_REGEX = "^(?:0\\d{9}|\\+94\\d{9})$";

    private final K2639217_OrderRepository orderRepository;
    private final K2639217_InvoiceRepository invoiceRepository;
    private final K2639217_CartRepository cartRepository;
    private final K2639217_ProductRepository productRepository;
    private final K2639217_CategoryRepository categoryRepository;
    private final K2639217_DeliveryTimeSlotRepository slotRepository;
    private final K2639217_CustomerRepository customerRepository;
    private final K2639217_StockMovementRepository movementRepository;
    private final K2639217_BillingService billingService;
    private final K2639217_SessionManager sessionManager;
    private final Clock clock;
    private final ConnectionSupplier connectionSupplier;

    @FunctionalInterface
    public interface ConnectionSupplier {
        Connection open() throws SQLException;
    }

    /** Thrown when live pricing/billing changed between Order Review and Confirm Order. */
    public static class ReviewChangedException extends IllegalStateException {
        private final K2639217_BillingResult updatedBilling;

        public ReviewChangedException(String message, K2639217_BillingResult updatedBilling) {
            super(message);
            this.updatedBilling = updatedBilling;
        }

        public K2639217_BillingResult getUpdatedBilling() {
            return updatedBilling;
        }
    }

    /** Immutable snapshot of a reviewed order awaiting explicit customer confirmation. */
    public static final class OrderReviewSnapshot {
        private final String checkoutToken;
        private final K2639217_Customer customer;
        private final String deliveryAddress;
        private final String deliveryContact;
        private final LocalDate deliveryDate;
        private final K2639217_DeliveryTimeSlot deliverySlot;
        private final String instructions;
        private final List<K2639217_CartItem> items;
        private final K2639217_BillingResult billingResult;

        public OrderReviewSnapshot(String checkoutToken, K2639217_Customer customer,
                                   String deliveryAddress, String deliveryContact,
                                   LocalDate deliveryDate, K2639217_DeliveryTimeSlot deliverySlot,
                                   String instructions, List<K2639217_CartItem> items,
                                   K2639217_BillingResult billingResult) {
            this.checkoutToken = checkoutToken;
            this.customer = customer;
            this.deliveryAddress = deliveryAddress;
            this.deliveryContact = deliveryContact;
            this.deliveryDate = deliveryDate;
            this.deliverySlot = deliverySlot;
            this.instructions = instructions;
            this.items = new ArrayList<>(items);
            this.billingResult = billingResult;
        }

        public String getCheckoutToken() {
            return checkoutToken;
        }

        public K2639217_Customer getCustomer() {
            return customer;
        }

        public String getDeliveryAddress() {
            return deliveryAddress;
        }

        public String getDeliveryContact() {
            return deliveryContact;
        }

        public LocalDate getDeliveryDate() {
            return deliveryDate;
        }

        public K2639217_DeliveryTimeSlot getDeliverySlot() {
            return deliverySlot;
        }

        public String getInstructions() {
            return instructions;
        }

        public List<K2639217_CartItem> getItems() {
            return new ArrayList<>(items);
        }

        public K2639217_BillingResult getBillingResult() {
            return billingResult;
        }

        public BigDecimal getExpectedFinalPayable() {
            return billingResult.getFinalPayableAmount();
        }
    }

    /** Result of atomic order placement containing both the persisted Order and Invoice. */
    public static final class OrderPlacementResult {
        private final K2639217_Order order;
        private final K2639217_Invoice invoice;

        public OrderPlacementResult(K2639217_Order order, K2639217_Invoice invoice) {
            this.order = order;
            this.invoice = invoice;
        }

        public K2639217_Order getOrder() {
            return order;
        }

        public K2639217_Invoice getInvoice() {
            return invoice;
        }
    }

    public K2639217_OrderService() {
        this(new K2639217_OrderRepository(),
                new K2639217_InvoiceRepository(),
                new K2639217_CartRepository(),
                new K2639217_ProductRepository(),
                new K2639217_CategoryRepository(),
                new K2639217_DeliveryTimeSlotRepository(),
                new K2639217_CustomerRepository(),
                new K2639217_StockMovementRepository(),
                new K2639217_BillingService(),
                K2639217_SessionManager.getInstance(),
                Clock.system(BUSINESS_ZONE),
                () -> {
                    K2639217_DatabaseConfig config = new K2639217_DatabaseConfig();
                    config.load();
                    return new K2639217_DatabaseConnection(config).getConnection();
                });
    }

    public K2639217_OrderService(K2639217_OrderRepository orderRepository,
                                 K2639217_InvoiceRepository invoiceRepository,
                                 K2639217_CartRepository cartRepository,
                                 K2639217_ProductRepository productRepository,
                                 K2639217_CategoryRepository categoryRepository,
                                 K2639217_DeliveryTimeSlotRepository slotRepository,
                                 K2639217_CustomerRepository customerRepository,
                                 K2639217_StockMovementRepository movementRepository,
                                 K2639217_BillingService billingService,
                                 K2639217_SessionManager sessionManager,
                                 Clock clock,
                                 ConnectionSupplier connectionSupplier) {
        this.orderRepository = Objects.requireNonNull(orderRepository);
        this.invoiceRepository = Objects.requireNonNull(invoiceRepository);
        this.cartRepository = Objects.requireNonNull(cartRepository);
        this.productRepository = Objects.requireNonNull(productRepository);
        this.categoryRepository = Objects.requireNonNull(categoryRepository);
        this.slotRepository = Objects.requireNonNull(slotRepository);
        this.customerRepository = Objects.requireNonNull(customerRepository);
        this.movementRepository = Objects.requireNonNull(movementRepository);
        this.billingService = Objects.requireNonNull(billingService);
        this.sessionManager = Objects.requireNonNull(sessionManager);
        this.clock = Objects.requireNonNull(clock);
        this.connectionSupplier = Objects.requireNonNull(connectionSupplier);
    }

    public List<K2639217_DeliveryTimeSlot> getActiveDeliveryTimeSlots() throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getActiveDeliveryTimeSlots(connection);
        }
    }

    public List<K2639217_DeliveryTimeSlot> getActiveDeliveryTimeSlots(Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        return slotRepository.findActiveSlots(connection);
    }

    public void validateDeliveryDate(LocalDate deliveryDate) {
        if (deliveryDate == null) {
            throw new IllegalArgumentException("Delivery date is required.");
        }
        LocalDate today = LocalDate.now(clock);
        LocalDate earliest = today.plusDays(MIN_LEAD_DAYS);
        LocalDate latest = today.plusDays(MAX_LEAD_DAYS);
        if (deliveryDate.isEqual(today)) {
            throw new IllegalArgumentException("Same-day delivery is not allowed. Earliest date: " + earliest + ".");
        }
        if (deliveryDate.isBefore(earliest)) {
            throw new IllegalArgumentException("Delivery date cannot be in the past. Earliest date: " + earliest + ".");
        }
        if (deliveryDate.isAfter(latest)) {
            throw new IllegalArgumentException("Delivery date must be within 14 days (latest: " + latest + ").");
        }
    }

    public void validateDeliveryDetails(String address, String contact, String instructions) {
        if (address == null || address.trim().length() < 5 || address.trim().length() > 500) {
            throw new IllegalArgumentException("Delivery address must be between 5 and 500 characters.");
        }
        if (contact == null || !contact.trim().matches(CONTACT_REGEX)) {
            throw new IllegalArgumentException("Valid Sri Lankan contact number is required (e.g. 0771234567 or +94771234567).");
        }
        if (instructions != null && instructions.length() > 500) {
            throw new IllegalArgumentException("Delivery notes must not exceed 500 characters.");
        }
    }

    public OrderReviewSnapshot prepareOrderReview(String deliveryAddress,
                                                  String deliveryContact,
                                                  LocalDate deliveryDate,
                                                  long deliverySlotId,
                                                  String instructions) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return prepareOrderReview(connection, deliveryAddress, deliveryContact,
                    deliveryDate, deliverySlotId, instructions);
        }
    }

    public OrderReviewSnapshot prepareOrderReview(Connection connection,
                                                  String deliveryAddress,
                                                  String deliveryContact,
                                                  LocalDate deliveryDate,
                                                  long deliverySlotId,
                                                  String instructions) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        validateDeliveryDate(deliveryDate);
        validateDeliveryDetails(deliveryAddress, deliveryContact, instructions);

        K2639217_Customer customer = customerRepository.getFullProfile(connection, sessionManager.getUserId());
        if (customer == null) {
            throw new IllegalStateException("Customer profile not found.");
        }

        K2639217_DeliveryTimeSlot slot = slotRepository.findById(connection, deliverySlotId);
        if (slot == null || !slot.isActive()) {
            throw new IllegalArgumentException("Selected delivery time slot is invalid or inactive.");
        }

        K2639217_Cart cart = cartRepository.findCartByCustomerId(connection, customer.getCustomerId());
        if (cart == null) {
            throw new IllegalStateException("Shopping cart is empty.");
        }
        List<K2639217_CartItem> items = cartRepository.findCartItems(connection, cart.getCartId());
        if (items.isEmpty()) {
            throw new IllegalStateException("Shopping cart is empty.");
        }

        // Flag unacknowledged price changes before billing validation
        for (K2639217_CartItem item : items) {
            if (item.getLastSeenUnitPrice().compareTo(item.getCurrentUnitPrice()) != 0) {
                item.setPreviousUnitPrice(item.getLastSeenUnitPrice());
                item.setPriceChanged(true);
                item.setPriceAcknowledged(false);
            } else {
                item.setPriceChanged(false);
                item.setPriceAcknowledged(true);
            }
        }
        cart.setItems(items);

        K2639217_BillingResult billing = billingService.calculateWithLatestCategoryRules(connection, cart);
        if (!billing.isCheckoutEligible()) {
            throw new IllegalArgumentException(String.join("\n", billing.getValidationErrors()));
        }

        return new OrderReviewSnapshot(
                UUID.randomUUID().toString(),
                customer,
                deliveryAddress.trim(),
                deliveryContact.trim(),
                deliveryDate,
                slot,
                instructions == null ? null : instructions.trim(),
                items,
                billing
        );
    }

    /**
     * Executes atomic order placement in a single service-owned JDBC transaction.
     */
    public OrderPlacementResult placeOrder(OrderReviewSnapshot review) throws SQLException {
        Objects.requireNonNull(review, "Order review snapshot is required.");
        sessionManager.requireCustomer();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                OrderPlacementResult result = placeOrderInternal(connection, review);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    /**
     * Caller-owned transaction variant for rollback-safe integration testing.
     * Never commits, rolls back, or closes the caller's connection.
     */
    public OrderPlacementResult placeOrder(Connection connection, OrderReviewSnapshot review) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        Objects.requireNonNull(review, "Order review snapshot is required.");
        sessionManager.requireCustomer();
        return placeOrderInternal(connection, review);
    }

    private OrderPlacementResult placeOrderInternal(Connection connection,
                                                      OrderReviewSnapshot review) throws SQLException {
        // 1. Validate authenticated customer & delivery inputs
        sessionManager.requireCustomer();
        long customerId = sessionManager.getCustomerId();
        validateDeliveryDate(review.getDeliveryDate());
        validateDeliveryDetails(review.getDeliveryAddress(), review.getDeliveryContact(), review.getInstructions());

        // 2. Check checkout idempotency token
        String token = review.getCheckoutToken();
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Checkout token is required.");
        }
        K2639217_Order existingOrder = orderRepository.findByCheckoutToken(connection, token);
        if (existingOrder != null) {
            if (existingOrder.getCustomerId() != customerId) {
                throw new SecurityException("Checkout token belongs to another customer.");
            }
            K2639217_Invoice existingInvoice = invoiceRepository.findByOrderId(connection, existingOrder.getOrderId());
            return new OrderPlacementResult(existingOrder, existingInvoice);
        }

        // 3. Lock customer's cart
        Long cartId = orderRepository.lockCustomerCart(connection, customerId);
        if (cartId == null) {
            throw new IllegalStateException("Shopping cart is empty.");
        }

        // 4. Read current cart items
        List<K2639217_CartItem> cartItems = cartRepository.findCartItems(connection, cartId);
        if (cartItems.isEmpty()) {
            throw new IllegalStateException("Shopping cart is empty.");
        }

        // 5. Lock selected product rows in ascending internal product ID order (deadlock prevention)
        cartItems.sort(Comparator.comparingLong(ci -> ci.getProduct().getProductId()));
        List<K2639217_CartItem> lockedItems = new ArrayList<>(cartItems.size());
        Map<Long, K2639217_Product> lockedProductsById = new HashMap<>();

        for (K2639217_CartItem ci : cartItems) {
            long productId = ci.getProduct().getProductId();
            K2639217_Product lockedProduct = productRepository.findByIdLocked(connection, productId);
            if (lockedProduct == null) {
                throw new IllegalStateException("Product no longer exists (ID: " + productId + ").");
            }
            lockedProductsById.put(productId, lockedProduct);

            K2639217_CartItem refreshed = new K2639217_CartItem(
                    ci.getCartItemId(), ci.getCartId(), lockedProduct, ci.getQuantity(), ci.getLastSeenUnitPrice());
            if (ci.getLastSeenUnitPrice().compareTo(lockedProduct.getUnitPrice()) != 0) {
                refreshed.setPreviousUnitPrice(ci.getLastSeenUnitPrice());
                refreshed.setPriceChanged(true);
                refreshed.setPriceAcknowledged(false);
            } else {
                refreshed.setPriceChanged(false);
                refreshed.setPriceAcknowledged(true);
            }
            lockedItems.add(refreshed);
        }

        // 6. Lock applicable category rules and delivery slot
        List<K2639217_Category> lockedCategories = categoryRepository.findAllLocked(connection);
        Map<Long, K2639217_Category> categoriesById = new HashMap<>();
        for (K2639217_Category c : lockedCategories) {
            categoriesById.put(c.getId(), c);
        }

        K2639217_DeliveryTimeSlot slot = slotRepository.findByIdLocked(connection, review.getDeliverySlot().getId());
        if (slot == null || !slot.isActive()) {
            throw new IllegalStateException("Selected delivery time slot is no longer available.");
        }

        K2639217_Customer customer = customerRepository.getFullProfile(connection, sessionManager.getUserId());
        if (customer == null || customer.getCustomerId() != customerId) {
            throw new IllegalStateException("Authenticated customer profile not found.");
        }

        // 7-8. Revalidate & recalculate billing using locked data
        K2639217_BillingResult liveBilling = billingService.calculate(lockedItems, categoriesById);
        if (!liveBilling.isCheckoutEligible()) {
            throw new ReviewChangedException(
                    "Order validation failed with updated data:\n" + String.join("\n", liveBilling.getValidationErrors()),
                    liveBilling);
        }

        // 9. Verify confirmed review matches current billing
        if (liveBilling.getFinalPayableAmount().compareTo(review.getExpectedFinalPayable()) != 0) {
            throw new ReviewChangedException(
                    "Prices or category rules changed since your review (was LKR "
                            + review.getExpectedFinalPayable().toPlainString()
                            + ", now LKR " + liveBilling.getFinalPayableAmount().toPlainString()
                            + "). Please review and confirm again.",
                    liveBilling);
        }

        LocalDate businessDate = LocalDate.now(clock);

        // 10-11. Insert order header and generate public order code ORD-YYYYMMDD-000001
        K2639217_Order order = new K2639217_Order();
        order.setCheckoutToken(token);
        order.setCustomerId(customerId);
        order.setCustomerNic(customer.getNic());
        order.setCustomerName(customer.getFullName());
        order.setCustomerEmail(customer.getEmail());
        order.setCustomerContact(review.getDeliveryContact().trim());
        order.setDeliveryAddress(review.getDeliveryAddress().trim());
        order.setDeliveryDate(review.getDeliveryDate());
        order.setDeliverySlotId(slot.getId());
        order.setDeliverySlotName(slot.getSlotName());
        order.setSlotStartTime(slot.getStartTime());
        order.setSlotEndTime(slot.getEndTime());
        order.setInstructions(review.getInstructions());
        order.setStatus(K2639217_OrderStatus.CONFIRMED);
        order.setPaymentStatus(K2639217_PaymentStatus.UNPAID);
        order.setTotalProductValue(liveBilling.getTotalProductSubtotal());
        order.setTotalDiscount(liveBilling.getTotalDiscount());
        order.setTotalDeliveryFee(liveBilling.getTotalDeliveryFee());
        order.setTotalTax(liveBilling.getTotalTax());
        order.setFinalPayable(liveBilling.getFinalPayableAmount());
        orderRepository.insertOrderHeader(connection, order, businessDate);

        // 12. Insert order item snapshots
        List<K2639217_OrderItem> orderItems = new ArrayList<>(lockedItems.size());
        for (K2639217_CartItem ci : lockedItems) {
            K2639217_Product p = lockedProductsById.get(ci.getProduct().getProductId());
            K2639217_OrderItem oi = new K2639217_OrderItem();
            oi.setOrderId(order.getOrderId());
            oi.setProductId(p.getProductId());
            oi.setProductCode(p.getProductCode());
            oi.setProductName(p.getProductName());
            oi.setCategoryId(p.getCategory() != null ? p.getCategory().getId() : null);
            oi.setCategoryName(p.getCategory() != null ? p.getCategory().getCategoryName() : null);
            oi.setUnitPrice(p.getUnitPrice());
            oi.setQuantity(ci.getQuantity());
            oi.setUnitOfMeasurement(p.getUnitOfMeasure());
            oi.setDiscount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            oi.setSubtotal(ci.getItemSubtotal());
            orderItems.add(oi);
        }
        orderRepository.insertOrderItems(connection, order.getOrderId(), orderItems);
        order.setItems(orderItems);

        // 13. Insert category billing snapshots
        List<K2639217_OrderCategorySummary> catSummaries = new ArrayList<>(liveBilling.getCategorySummaries().size());
        for (K2639217_CategoryBillingSummary cs : liveBilling.getCategorySummaries()) {
            K2639217_OrderCategorySummary ocs = new K2639217_OrderCategorySummary();
            ocs.setOrderId(order.getOrderId());
            ocs.setCategoryId(cs.getCategoryId());
            ocs.setCategoryName(cs.getCategoryName());
            ocs.setSubtotal(cs.getProductSubtotal());
            ocs.setDiscount(cs.getDiscountAmount());
            ocs.setDiscountedSubtotal(cs.getDiscountedProductSubtotal());
            ocs.setDeliveryFee(cs.getDeliveryFee());
            ocs.setTaxRate(cs.getTaxRate());
            ocs.setTaxAmount(cs.getTaxAmount());
            ocs.setPayableAmount(cs.getCategoryPayableAmount());
            catSummaries.add(ocs);
        }
        orderRepository.insertOrderCategorySummaries(connection, order.getOrderId(), catSummaries);
        order.setCategorySummaries(catSummaries);

        // 14-16. Deduct stock, recalculate effective status preserving overrides, insert ORDER_DEDUCTION
        for (K2639217_CartItem ci : lockedItems) {
            K2639217_Product p = lockedProductsById.get(ci.getProduct().getProductId());
            int prevQty = p.getStockQuantity();
            int orderedQty = ci.getQuantity();
            if (orderedQty <= 0 || orderedQty > prevQty) {
                throw new IllegalStateException("Insufficient stock for " + p.getProductName());
            }
            int newQty = prevQty - orderedQty;
            p.setStockQuantity(newQty);
            p.setStockStatus(p.computeEffectiveStockStatus());
            productRepository.updateStockState(connection, p);

            K2639217_StockMovement movement = new K2639217_StockMovement();
            movement.setProductId(p.getProductId());
            movement.setProductCode(p.getProductCode());
            movement.setProductName(p.getProductName());
            movement.setCategoryCode(p.getCategory() != null ? p.getCategory().getCodePrefix() : null);
            movement.setMovementType(K2639217_StockMovement.MovementType.ORDER_DEDUCTION);
            movement.setPreviousQuantity(prevQty);
            movement.setQuantityChange(-orderedQty);
            movement.setQuantity(orderedQty);
            movement.setNewQuantity(newQty);
            movement.setReason("Order " + order.getOrderCode());
            movement.setRelatedOrderId(order.getOrderId());
            movement.setResponsibleUserId(sessionManager.getUserId());
            movement.setAdministrator(customer.getEmail());
            movementRepository.insertMovement(connection, movement);
        }

        // 17. Insert initial order status history
        orderRepository.insertOrderStatusHistory(
                connection,
                order.getOrderId(),
                null,
                K2639217_OrderStatus.CONFIRMED,
                customer.getEmail(),
                "Order placed (Cash on Delivery)"
        );

        // 18. Create invoice record
        K2639217_Invoice invoice = new K2639217_Invoice();
        invoice.setOrderId(order.getOrderId());
        invoice.setOrderCode(order.getOrderCode());
        invoice.setCustomerId(order.getCustomerId());
        invoice.setCustomerNic(order.getCustomerNic());
        invoice.setCustomerName(order.getCustomerName());
        invoice.setCustomerEmail(order.getCustomerEmail());
        invoice.setCustomerContact(order.getCustomerContact());
        invoice.setDeliveryAddress(order.getDeliveryAddress());
        invoice.setDeliveryDate(order.getDeliveryDate());
        invoice.setDeliverySlotName(order.getDeliverySlotName());
        invoice.setTotalProductValue(order.getTotalProductValue());
        invoice.setTotalDiscount(order.getTotalDiscount());
        invoice.setTotalDeliveryFee(order.getTotalDeliveryFee());
        invoice.setTotalTax(order.getTotalTax());
        invoice.setFinalAmount(order.getFinalPayable());
        invoice.setPaymentStatus(order.getPaymentStatus());
        invoice.setTemplateVersion("v1.0");
        invoice.setItems(orderItems);
        invoice.setCategorySummaries(catSummaries);
        invoiceRepository.insertInvoice(connection, invoice, businessDate);

        // 19. Clear customer's persistent cart
        cartRepository.clearCartItems(connection, cartId);
        cartRepository.touchCartTimestamp(connection, cartId);

        return new OrderPlacementResult(order, invoice);
    }

    public K2639217_Order getOrderById(long orderId) throws SQLException {
        if (!sessionManager.isAdministrator() && !sessionManager.isCustomer()) {
            throw new SecurityException("Authentication is required.");
        }
        try (Connection connection = connectionSupplier.open()) {
            K2639217_Order order = orderRepository.findById(connection, orderId);
            if (order != null && sessionManager.isCustomer()) {
                sessionManager.requireCustomerOwnership(order.getCustomerId());
            }
            return order;
        }
    }
}
