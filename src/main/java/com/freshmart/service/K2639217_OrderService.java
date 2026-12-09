package com.freshmart.service;

import com.freshmart.database.K2639217_DatabaseConfig;
import com.freshmart.database.K2639217_DatabaseConnection;
import com.freshmart.model.K2639217_BillingResult;
import com.freshmart.model.K2639217_CancellationReason;
import com.freshmart.model.K2639217_Cart;
import com.freshmart.model.K2639217_CartItem;
import com.freshmart.model.K2639217_Category;
import com.freshmart.model.K2639217_CategoryBillingSummary;
import com.freshmart.model.K2639217_Customer;
import com.freshmart.model.K2639217_DeliveryTimeSlot;
import com.freshmart.model.K2639217_Invoice;
import com.freshmart.model.K2639217_Order;
import com.freshmart.model.K2639217_OrderCancellation;
import com.freshmart.model.K2639217_OrderCategorySummary;
import com.freshmart.model.K2639217_OrderItem;
import com.freshmart.model.K2639217_OrderStatus;
import com.freshmart.model.K2639217_Payment;
import com.freshmart.model.K2639217_PaymentStatus;
import com.freshmart.model.K2639217_Product;
import com.freshmart.model.K2639217_StockMovement;
import com.freshmart.repository.K2639217_CartRepository;
import com.freshmart.repository.K2639217_CategoryRepository;
import com.freshmart.repository.K2639217_CustomerRepository;
import com.freshmart.repository.K2639217_DeliveryTimeSlotRepository;
import com.freshmart.repository.K2639217_InvoiceRepository;
import com.freshmart.repository.K2639217_OrderRepository;
import com.freshmart.repository.K2639217_PaymentRepository;
import com.freshmart.repository.K2639217_ProductRepository;
import com.freshmart.repository.K2639217_StockMovementRepository;
import com.freshmart.session.K2639217_SessionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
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
    public static final int DEFAULT_ORDER_PAGE_SIZE = 20;
    private static final String CONTACT_REGEX = "^(?:0\\d{9}|\\+94\\d{9})$";

    private static final Map<K2639217_OrderStatus, Set<K2639217_OrderStatus>> PERMITTED_TRANSITIONS =
            new EnumMap<>(K2639217_OrderStatus.class);
    private static final Set<K2639217_OrderStatus> CANCELLABLE_STATUSES = EnumSet.of(
            K2639217_OrderStatus.CONFIRMED,
            K2639217_OrderStatus.PROCESSING,
            K2639217_OrderStatus.PACKED
    );

    static {
        PERMITTED_TRANSITIONS.put(K2639217_OrderStatus.CONFIRMED,
                EnumSet.of(K2639217_OrderStatus.PROCESSING, K2639217_OrderStatus.CANCELLED));
        PERMITTED_TRANSITIONS.put(K2639217_OrderStatus.PROCESSING,
                EnumSet.of(K2639217_OrderStatus.PACKED, K2639217_OrderStatus.CANCELLED));
        PERMITTED_TRANSITIONS.put(K2639217_OrderStatus.PACKED,
                EnumSet.of(K2639217_OrderStatus.OUT_FOR_DELIVERY, K2639217_OrderStatus.CANCELLED));
        PERMITTED_TRANSITIONS.put(K2639217_OrderStatus.OUT_FOR_DELIVERY,
                EnumSet.of(K2639217_OrderStatus.DELIVERED));
        PERMITTED_TRANSITIONS.put(K2639217_OrderStatus.DELIVERED,
                EnumSet.noneOf(K2639217_OrderStatus.class));
        PERMITTED_TRANSITIONS.put(K2639217_OrderStatus.CANCELLED,
                EnumSet.noneOf(K2639217_OrderStatus.class));
    }

    private final K2639217_OrderRepository orderRepository;
    private final K2639217_InvoiceRepository invoiceRepository;
    private final K2639217_PaymentRepository paymentRepository;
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
        private final String reviewFingerprint;

        public OrderReviewSnapshot(String checkoutToken, K2639217_Customer customer,
                                   String deliveryAddress, String deliveryContact,
                                   LocalDate deliveryDate, K2639217_DeliveryTimeSlot deliverySlot,
                                   String instructions, List<K2639217_CartItem> items,
                                   K2639217_BillingResult billingResult,
                                   String reviewFingerprint) {
            this.checkoutToken = checkoutToken;
            this.customer = customer;
            this.deliveryAddress = deliveryAddress;
            this.deliveryContact = deliveryContact;
            this.deliveryDate = deliveryDate;
            this.deliverySlot = deliverySlot;
            this.instructions = instructions;
            this.items = new ArrayList<>(items);
            this.billingResult = billingResult;
            this.reviewFingerprint = reviewFingerprint;
        }

        public String getReviewFingerprint() {
            return reviewFingerprint;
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
        this(orderRepository, invoiceRepository, new K2639217_PaymentRepository(),
                cartRepository, productRepository, categoryRepository,
                slotRepository, customerRepository, movementRepository,
                billingService, sessionManager, clock, connectionSupplier);
    }

    public K2639217_OrderService(K2639217_OrderRepository orderRepository,
                                 K2639217_InvoiceRepository invoiceRepository,
                                 K2639217_PaymentRepository paymentRepository,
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
        this.paymentRepository = Objects.requireNonNull(paymentRepository);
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

        String fingerprint = computeReviewFingerprint(
                items, billing, deliveryDate, slot,
                deliveryAddress.trim(), deliveryContact.trim(),
                instructions == null ? null : instructions.trim());

        return new OrderReviewSnapshot(
                UUID.randomUUID().toString(),
                customer,
                deliveryAddress.trim(),
                deliveryContact.trim(),
                deliveryDate,
                slot,
                instructions == null ? null : instructions.trim(),
                items,
                billing,
                fingerprint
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

        // 9. Verify confirmed review matches current billing and full review fingerprint
        String liveFingerprint = computeReviewFingerprint(
                lockedItems, liveBilling, review.getDeliveryDate(), slot,
                review.getDeliveryAddress().trim(), review.getDeliveryContact().trim(),
                review.getInstructions() == null ? null : review.getInstructions().trim());
        if (liveBilling.getFinalPayableAmount().compareTo(review.getExpectedFinalPayable()) != 0
                || !liveFingerprint.equals(review.getReviewFingerprint())) {
            throw new ReviewChangedException(
                    "Order details, item quantities, prices, or category rules changed since your review "
                            + "(current payable: LKR " + liveBilling.getFinalPayableAmount().toPlainString()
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
        try (Connection connection = connectionSupplier.open()) {
            return getOrderById(connection, orderId);
        }
    }

    public K2639217_Order getOrderById(Connection connection, long orderId) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (!sessionManager.isAdministrator() && !sessionManager.isCustomer()) {
            throw new SecurityException("Authentication is required.");
        }
        K2639217_Order order = orderRepository.findById(connection, orderId);
        if (order != null && sessionManager.isCustomer()) {
            sessionManager.requireCustomerOwnership(order.getCustomerId());
        }
        return order;
    }

    public K2639217_OrderRepository.OrderPage getCustomerOrders(String searchTerm,
                                                               K2639217_OrderStatus status,
                                                               LocalDate fromDate,
                                                               LocalDate toDate,
                                                               int page) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getCustomerOrders(connection, searchTerm, status, fromDate, toDate, page);
        }
    }

    public K2639217_OrderRepository.OrderPage getCustomerOrders(Connection connection,
                                                               String searchTerm,
                                                               K2639217_OrderStatus status,
                                                               LocalDate fromDate,
                                                               LocalDate toDate,
                                                               int page) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireCustomer();
        return orderRepository.findOrders(
                connection, sessionManager.getCustomerId(), searchTerm,
                status, null, null, fromDate, toDate, page, DEFAULT_ORDER_PAGE_SIZE);
    }

    public K2639217_OrderRepository.OrderPage getAdminOrders(String searchTerm,
                                                            K2639217_OrderStatus status,
                                                            K2639217_PaymentStatus paymentStatus,
                                                            LocalDate deliveryDate,
                                                            LocalDate orderFromDate,
                                                            LocalDate orderToDate,
                                                            int page) throws SQLException {
        try (Connection connection = connectionSupplier.open()) {
            return getAdminOrders(connection, searchTerm, status, paymentStatus,
                    deliveryDate, orderFromDate, orderToDate, page);
        }
    }

    public K2639217_OrderRepository.OrderPage getAdminOrders(Connection connection,
                                                            String searchTerm,
                                                            K2639217_OrderStatus status,
                                                            K2639217_PaymentStatus paymentStatus,
                                                            LocalDate deliveryDate,
                                                            LocalDate orderFromDate,
                                                            LocalDate orderToDate,
                                                            int page) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();
        return orderRepository.findOrders(
                connection, null, searchTerm, status, paymentStatus,
                deliveryDate, orderFromDate, orderToDate, page, DEFAULT_ORDER_PAGE_SIZE);
    }

    public Set<K2639217_OrderStatus> getPermittedNextStatuses(K2639217_OrderStatus current) {
        if (current == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(PERMITTED_TRANSITIONS.getOrDefault(
                current, EnumSet.noneOf(K2639217_OrderStatus.class)));
    }

    public List<K2639217_OrderStatus> getPermittedProgressionStatuses(K2639217_OrderStatus current) {
        List<K2639217_OrderStatus> list = new ArrayList<>();
        for (K2639217_OrderStatus candidate : getPermittedNextStatuses(current)) {
            if (candidate != K2639217_OrderStatus.CANCELLED) {
                list.add(candidate);
            }
        }
        return list;
    }

    public boolean isOrderCancellable(K2639217_OrderStatus status) {
        return status != null && CANCELLABLE_STATUSES.contains(status);
    }

    /** Returns true if the current business clock time is past the order's scheduled delivery date or slot end time. */
    public boolean isLateForScheduledSlot(K2639217_Order order) {
        if (order == null || order.getDeliveryDate() == null) {
            return false;
        }
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        return today.isAfter(order.getDeliveryDate())
                || (today.isEqual(order.getDeliveryDate())
                && order.getSlotEndTime() != null && now.isAfter(order.getSlotEndTime()));
    }

    public K2639217_Order progressOrderStatus(long orderId, K2639217_OrderStatus targetStatus,
                                              String notes, BigDecimal receivedCodAmount) throws SQLException {
        sessionManager.requireAdministrator();
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                K2639217_Order updated = progressOrderStatus(connection, orderId, targetStatus, notes, receivedCodAmount);
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public K2639217_Order progressOrderStatus(Connection connection, long orderId,
                                              K2639217_OrderStatus targetStatus,
                                              String notes, BigDecimal receivedCodAmount) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        sessionManager.requireAdministrator();
        if (targetStatus == null) {
            throw new IllegalArgumentException("Target order status is required.");
        }
        if (targetStatus == K2639217_OrderStatus.CANCELLED) {
            throw new IllegalArgumentException("Use cancelOrder() for order cancellations.");
        }
        if (notes != null && notes.length() > 200) {
            throw new IllegalArgumentException("Status notes must not exceed 200 characters.");
        }

        K2639217_Order order = orderRepository.findByIdLocked(connection, orderId);
        if (order == null) {
            throw new IllegalArgumentException("Order not found (ID: " + orderId + ").");
        }

        K2639217_OrderStatus current = order.getStatus();
        Set<K2639217_OrderStatus> allowed = PERMITTED_TRANSITIONS.getOrDefault(
                current, EnumSet.noneOf(K2639217_OrderStatus.class));
        if (!allowed.contains(targetStatus)) {
            throw new IllegalStateException("Invalid status transition from "
                    + current.getDisplayName() + " to " + targetStatus.getDisplayName() + ".");
        }

        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);
        boolean isLate = order.getDeliveryDate() != null
                && (today.isAfter(order.getDeliveryDate())
                || (today.isEqual(order.getDeliveryDate())
                && order.getSlotEndTime() != null && now.isAfter(order.getSlotEndTime())));

        if (targetStatus == K2639217_OrderStatus.OUT_FOR_DELIVERY) {
            if (order.getDeliveryDate() != null && today.isBefore(order.getDeliveryDate())) {
                throw new IllegalStateException("Out for Delivery is not permitted before the scheduled delivery date ("
                        + order.getDeliveryDate() + ").");
            }
            if (isLate && (notes == null || notes.isBlank())) {
                throw new IllegalArgumentException("A reason is required for late dispatch after the scheduled delivery slot.");
            }
        }

        String adminActor = sessionManager.getUserId() + ":" + sessionManager.getActorIdentifier();
        if (adminActor.length() > 100) {
            adminActor = adminActor.substring(0, 100);
        }

        if (targetStatus == K2639217_OrderStatus.DELIVERED) {
            if (order.getDeliveryDate() != null && today.isBefore(order.getDeliveryDate())) {
                throw new IllegalStateException("Delivery confirmation is not permitted before the scheduled delivery date ("
                        + order.getDeliveryDate() + ").");
            }
            if (isLate && (notes == null || notes.isBlank())) {
                throw new IllegalArgumentException("A reason is required for late delivery after the scheduled delivery slot.");
            }
            if (order.getPaymentStatus() == K2639217_PaymentStatus.PAID
                    || paymentRepository.findByOrderId(connection, orderId) != null) {
                throw new IllegalStateException("Payment has already been recorded for this order.");
            }
            if (receivedCodAmount == null || receivedCodAmount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Full Cash on Delivery payment amount is required upon delivery.");
            }
            if (receivedCodAmount.setScale(2, RoundingMode.HALF_UP).compareTo(order.getFinalPayable()) != 0) {
                throw new IllegalArgumentException("Received COD amount (LKR "
                        + receivedCodAmount.setScale(2, RoundingMode.HALF_UP).toPlainString()
                        + ") must exactly equal the final payable amount (LKR "
                        + order.getFinalPayable().toPlainString() + ").");
            }

            K2639217_Payment payment = new K2639217_Payment();
            payment.setOrderId(orderId);
            payment.setAmount(order.getFinalPayable());
            payment.setMethod(K2639217_Payment.METHOD_COD);
            payment.setPaidAt(LocalDateTime.now(clock));
            payment.setConfirmedBy(adminActor);
            payment.setNotes(notes);
            paymentRepository.insertPayment(connection, payment);

            orderRepository.updateOrderStatusAndPaymentStatus(
                    connection, orderId, K2639217_OrderStatus.DELIVERED, K2639217_PaymentStatus.PAID);
        } else {
            orderRepository.updateOrderStatus(connection, orderId, targetStatus);
        }

        orderRepository.insertOrderStatusHistory(connection, orderId, current, targetStatus, adminActor, notes);
        return orderRepository.findById(connection, orderId);
    }

    public K2639217_Order cancelOrder(long orderId, K2639217_CancellationReason reason,
                                      String notes) throws SQLException {
        if (!sessionManager.isCustomer() && !sessionManager.isAdministrator()) {
            throw new SecurityException("Only authenticated customers or administrators may cancel orders.");
        }
        try (Connection connection = connectionSupplier.open()) {
            boolean previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                K2639217_Order cancelled = cancelOrder(connection, orderId, reason, notes);
                connection.commit();
                return cancelled;
            } catch (SQLException | RuntimeException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(previousAutoCommit);
            }
        }
    }

    public K2639217_Order cancelOrder(Connection connection, long orderId,
                                      K2639217_CancellationReason reason,
                                      String notes) throws SQLException {
        Objects.requireNonNull(connection, "Database connection must not be null.");
        if (!sessionManager.isCustomer() && !sessionManager.isAdministrator()) {
            throw new SecurityException("Only authenticated customers or administrators may cancel orders.");
        }
        if (reason == null) {
            throw new IllegalArgumentException("Cancellation reason is required.");
        }
        if (sessionManager.isCustomer() && reason.isAdminOnly()) {
            throw new SecurityException("Selected cancellation reason is restricted to administrators.");
        }
        if (notes != null && notes.length() > 500) {
            throw new IllegalArgumentException("Cancellation notes must not exceed 500 characters.");
        }
        if (reason == K2639217_CancellationReason.OTHER && (notes == null || notes.isBlank())) {
            throw new IllegalArgumentException("Explanatory notes are required when 'Other' cancellation reason is selected.");
        }

        // Lock order row first
        K2639217_Order order = orderRepository.findByIdLocked(connection, orderId);
        if (order == null) {
            throw new IllegalArgumentException("Order not found (ID: " + orderId + ").");
        }
        if (sessionManager.isCustomer()) {
            sessionManager.requireCustomerOwnership(order.getCustomerId());
        }

        K2639217_OrderStatus prevStatus = order.getStatus();
        if (!CANCELLABLE_STATUSES.contains(prevStatus)) {
            throw new IllegalStateException("Order cannot be cancelled from status: " + prevStatus.getDisplayName() + ".");
        }
        if (orderRepository.findCancellationByOrderId(connection, orderId) != null) {
            throw new IllegalStateException("Order cancellation has already been processed.");
        }

        // Lock affected products in ascending product_id order and restore stock exactly once
        List<K2639217_OrderItem> items = new ArrayList<>(order.getItems());
        items.sort(Comparator.comparingLong(K2639217_OrderItem::getProductId));

        String actorLabel = sessionManager.getUserId() + ":" + sessionManager.getActorIdentifier();
        if (actorLabel.length() > 100) {
            actorLabel = actorLabel.substring(0, 100);
        }

        for (K2639217_OrderItem item : items) {
            K2639217_Product product = productRepository.findByIdLocked(connection, item.getProductId());
            if (product == null) {
                throw new IllegalStateException("Product missing during cancellation stock restoration (ID: "
                        + item.getProductId() + ").");
            }
            int prevQty = product.getStockQuantity();
            int restoredQty = item.getQuantity();
            int newQty = Math.addExact(prevQty, restoredQty);

            // Restore physical stock while preserving softDelete and manualStockStatusOverride
            product.setStockQuantity(newQty);
            product.setStockStatus(product.computeEffectiveStockStatus());
            productRepository.updateStockState(connection, product);

            K2639217_StockMovement movement = new K2639217_StockMovement();
            movement.setProductId(product.getProductId());
            movement.setProductCode(product.getProductCode());
            movement.setProductName(product.getProductName());
            movement.setCategoryCode(product.getCategory() != null ? product.getCategory().getCodePrefix() : null);
            movement.setMovementType(K2639217_StockMovement.MovementType.ORDER_CANCELLATION);
            movement.setPreviousQuantity(prevQty);
            movement.setQuantityChange(restoredQty);
            movement.setQuantity(restoredQty);
            movement.setNewQuantity(newQty);
            movement.setReason("Cancel " + order.getOrderCode() + " (" + reason.name() + ")");
            movement.setRelatedOrderId(orderId);
            movement.setResponsibleUserId(sessionManager.getUserId());
            movement.setAdministrator(actorLabel);
            movementRepository.insertMovement(connection, movement);
        }

        K2639217_OrderCancellation cancellation = new K2639217_OrderCancellation();
        cancellation.setOrderId(orderId);
        cancellation.setReasonCode(reason);
        cancellation.setNotes(notes == null ? null : notes.trim());
        cancellation.setResponsibleUser(actorLabel);
        cancellation.setStockRestored(true);
        orderRepository.insertCancellation(connection, cancellation);

        orderRepository.updateOrderStatusAndPaymentStatus(
                connection, orderId, K2639217_OrderStatus.CANCELLED, K2639217_PaymentStatus.CANCELLED);

        String historyNote = reason.name() + (notes != null && !notes.isBlank() ? ": " + notes.trim() : "");
        if (historyNote.length() > 200) {
            historyNote = historyNote.substring(0, 200);
        }
        orderRepository.insertOrderStatusHistory(
                connection, orderId, prevStatus, K2639217_OrderStatus.CANCELLED, actorLabel, historyNote);

        return orderRepository.findById(connection, orderId);
    }

    private String computeReviewFingerprint(List<K2639217_CartItem> items,
                                          K2639217_BillingResult billing,
                                          LocalDate deliveryDate,
                                          K2639217_DeliveryTimeSlot slot,
                                          String deliveryAddress,
                                          String deliveryContact,
                                          String instructions) {
        StringBuilder sb = new StringBuilder();
        List<K2639217_CartItem> sortedItems = new ArrayList<>(items);
        sortedItems.sort(Comparator.comparingLong(i -> i.getProduct().getProductId()));
        for (K2639217_CartItem ci : sortedItems) {
            K2639217_Product p = ci.getProduct();
            sb.append("[I:")
                    .append(p.getProductId()).append('|')
                    .append(p.getProductCode()).append('|')
                    .append(p.getCategory() != null ? p.getCategory().getId() : 0L).append('|')
                    .append(p.getUnitPrice().setScale(2, RoundingMode.HALF_UP).toPlainString()).append('|')
                    .append(ci.getQuantity()).append('|')
                    .append(ci.getItemSubtotal().toPlainString()).append(']');
        }
        List<K2639217_CategoryBillingSummary> sortedCats = new ArrayList<>(billing.getCategorySummaries());
        sortedCats.sort(Comparator.comparingLong(K2639217_CategoryBillingSummary::getCategoryId));
        for (K2639217_CategoryBillingSummary cs : sortedCats) {
            sb.append("[C:")
                    .append(cs.getCategoryId()).append('|')
                    .append(cs.getProductSubtotal().toPlainString()).append('|')
                    .append(cs.getMinimumOrderRequirement().toPlainString()).append('|')
                    .append(cs.getDiscountRate().toPlainString()).append('|')
                    .append(cs.getDiscountAmount().toPlainString()).append('|')
                    .append(cs.getDeliveryFee().toPlainString()).append('|')
                    .append(cs.getTaxRate().toPlainString()).append('|')
                    .append(cs.getTaxAmount().toPlainString()).append('|')
                    .append(cs.getCategoryPayableAmount().toPlainString()).append(']');
        }
        sb.append("[B:")
                .append(billing.getTotalProductSubtotal().toPlainString()).append('|')
                .append(billing.isDiscountEligible()).append('|')
                .append(billing.getTotalDiscount().toPlainString()).append('|')
                .append(billing.getTotalDeliveryFee().toPlainString()).append('|')
                .append(billing.getTotalTax().toPlainString()).append('|')
                .append(billing.getFinalPayableAmount().toPlainString()).append(']');
        sb.append("[D:")
                .append(deliveryDate).append('|')
                .append(slot != null ? slot.getId() : 0L).append('|')
                .append(slot != null ? slot.getSlotName() : "").append('|')
                .append(deliveryAddress).append('|')
                .append(deliveryContact).append('|')
                .append(instructions != null ? instructions : "").append(']');
        return sb.toString();
    }
}
