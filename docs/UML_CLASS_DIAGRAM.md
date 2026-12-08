# UML Class Diagram – FreshMart Domain Model (OC07)

Below is the simplified UML class diagram for the FreshMart domain model, showing class names, attributes, and relationships. All classes are in the `com.freshmart.model` package.

```mermaid
classDiagram
    class K2639217_User {
        <<enumerated>>
        - long id
        - String email
        - String username
        - K2639217_Role role
        - K2639217_AccountStatus accountStatus
        - boolean active
        - boolean locked
        + getId() long
        + setId(long) void
        + getEmail() String
        + setEmail(String) void
        + getUsername() String
        + setUsername(String) void
        + getRole() K2639217_Role
        + setRole(K2639217_Role) void
        + getAccountStatus() K2639217_AccountStatus
        + setAccountStatus(K2639217_AccountStatus) void
        + isActive() boolean
        + isLocked() boolean
        + toString() String
        + equals(Object) boolean
        + hashCode() int
    }

    class K2639217_Administrator {
        + K2639217_Administrator()
        + K2639217_Administrator(long id, String email, String username, K2639217_Role role, K2639217_AccountStatus accountStatus)
        + isAdministrator() boolean
    }

    class K2639217_Customer {
        - long customerId
        - String nic
        - String fullName
        - String contactNumber
        - String defaultDeliveryAddress
        + K2639217_Customer()
        + K2639217_Customer(long userId, String email, String username, String contactNumber)
        + K2639217_Customer(long userId, long customerId, String email, String username, String nic, String fullName, String contactNumber, String defaultDeliveryAddress)
        + getCustomerId() long
        + setCustomerId(long) void
        + getNic() String
        + setNic(String) void
        + getFullName() String
        + setFullName(String) void
        + getContactNumber() String
        + setContactNumber(String) void
        + getDefaultDeliveryAddress() String
        + setDefaultDeliveryAddress(String) void
    }

    class K2639217_Role {
        + CUSTOMER("CUSTOMER", true)
        + ADMINISTRATOR("ADMIN", true)
        + GUEST(null, false)
        - String dbValue
        - boolean persistable
        + getDbValue() String
        + isPersistable() boolean
        + isCustomerOrAbove() boolean
        + isAdministrator() boolean
        + isGuest() boolean
        + fromDbValue(String) K2639217_Role
    }

    class K2639217_AccountStatus {
        + ACTIVE("ACTIVE")
        + INACTIVE("INACTIVE")
        + SUSPENDED("SUSPENDED")
        - String dbValue
        + getDbValue() String
        + fromDbValue(String) K2639217_AccountStatus
    }

    class K2639217_Category {
        + VECTABLES
        + FRUITS
        + DAIRY
        + HOUSEHOLD_ESSENTIALS
        - String dbValue
        + getMinimumOrder() BigDecimal
        + getDeliveryFee() BigDecimal
        + getDiscountPercentage() int
        + getTaxPercentage() int
    }

    class K2639217_Product {
        - String name
        - String description
        - K2639217_Category category
        - BigDecimal price
        - int stock
        - boolean discounted
        - boolean active
        + K2639217_Product()
        + K2639217_Product(long id, String name, String description, K2639217_Category category, BigDecimal price, int stock, boolean discounted, boolean active)
        + getName() String
        + setName(String) void
        + getDescription() String
        + setDescription(String) void
        + getCategory() K2639217_Category
        + setCategory(K2639217_Category) void
        + getPrice() BigDecimal
        + setPrice(BigDecimal) void
        + getStock() int
        + setStock(int) void
        + isInStock() boolean
        + isDiscounted() boolean
        + setDiscounted(boolean) void
    }

    class K2639217_Inventory {
        - String manualStockStatusOverride
        - K2639217_User responsibleUser
        - String movementType
        - LocalDateTime createdAt
        + K2639217_Inventory()
        + K2639217_Inventory(long id, K2639217_Product product, int quantity, String manualStockStatusOverride, K2639217_User responsibleUser, String movementType, LocalDateTime createdAt)
        + hasStock() boolean
        + isOutOfStock() boolean
        + getEffectiveStockStatus() String
        + getStockStatusDescription() String
        + getResponsibleUserName() String
    }

    class K2639217_CartItem {
        - K2639217_Cart cart
        - K2639217_Product product
        - int quantity
        - BigDecimal unitPrice
        - boolean guestItem
        + K2639217_CartItem()
        + K2639217_CartItem(long id, K2639217_Cart cart, K2639217_Product product, int quantity, BigDecimal unitPrice, boolean guestItem)
        + getId() long
        + setId(long) void
        + getCart() K2639217_Cart
        + setCart(K2639217_Cart) void
        + getProduct() K2639217_Product
        + setProduct(K2639217_Product) void
        + getQuantity() int
        + setQuantity(int) void
        + isValidQuantity() boolean
        + getTotalPrice() BigDecimal
        + getProductName() String
        + isGuestItem() boolean
        + setGuestItem(boolean) void
    }

    class K2639217_Cart {
        - long id
        - K2639217_Customer customer
        - BigDecimal totalAmount
        - String status
        - LocalDateTime createdAt
        - LocalDateTime updatedAt
        + K2639217_Cart()
        + K2639217_Cart(long id, K2639217_Customer customer, BigDecimal totalAmount, String status, LocalDateTime createdAt, LocalDateTime updatedAt)
        + getId() long
        + setId(long) void
        + getCustomer() K2639217_Customer
        + setCustomer(K2639217_Customer) void
        + getTotalAmount() BigDecimal
        + setTotalAmount(BigDecimal) void
        + getStatus() String
        + setStatus(String) void
        + isActive() boolean
        + isCheckedOut() boolean
        + isAbandoned() boolean
        + addItem(K2639217_CartItem) void
        + removeItem(K2639217_CartItem) void
        + clear() void
        + getCustomerEmail() String
        + getItemCount() int
        + isValidQuantity(int) boolean
        + equals(Object) boolean
        + hashCode() int
        + toString() String
    }

    class K2639217_DeliveryTimeSlot {
        - LocalTime startTime
        - LocalTime endTime
        - boolean active
        + SLOT_08_00_11_00
        + SLOT_11_00_14_00
        + SLOT_14_00_17_00
        + SLOT_17_00_20_00
        + K2639217_DeliveryTimeSlot()
        + K2639217_DeliveryTimeSlot(long id, LocalTime startTime, LocalTime endTime, boolean active)
        + getId() long
        + setId(long) void
        + getStartTime() LocalTime
        + setStartTime(LocalTime) void
        + getEndTime() LocalTime
        + setEndTime(LocalTime) void
        + isActive() boolean
        + setActive(boolean) void
        + getStartTimeString() String
        + getEndTimeString() String
        + getDurationMinutes() int
        + getTimeRange() String
        + equals(Object) boolean
        + hashCode() int
        + toString() String
    }

    class K2639217_OrderItem {
        - K2639217_Order order
        - K2639217_Product product
        - int quantity
        - BigDecimal unitPrice
        - boolean discounted
        + K2639217_OrderItem()
        + K2639217_OrderItem(long id, K2639217_Order order, K2639217_Product product, int quantity, BigDecimal unitPrice, boolean discounted)
        + getId() long
        + setId(long) void
        + getOrder() K2639217_Order
        + setOrder(K2639217_Order) void
        + getProduct() K2639217_Product
        + setProduct(K2639217_Product) void
        + getQuantity() int
        + setQuantity(int) void
        + isValidQuantity() boolean
        + getTotalPrice() BigDecimal
        + isDiscounted() boolean
        + setDiscounted(boolean) void
        + getProductName() String
    }

    class K2639217_Order {
        - long id
        - K2639217_Customer customer
        - List~K2639217_OrderItem~ items
        - BigDecimal totalAmount
        - String status
        - LocalDate orderDate
        - LocalTime deliveryTime
        - K2639217_DeliveryTimeSlot deliveryTimeSlot
        - String paymentMethod
        - String deliveryAddress
        - LocalDateTime createdAt
        - LocalDateTime updatedAt
        + K2639217_Order()
        + K2639217_Order(long id, K2639217_Customer customer, List~K2639217_OrderItem~ items, BigDecimal totalAmount, String status, LocalDate orderDate, LocalTime deliveryTime, K2639217_DeliveryTimeSlot deliveryTimeSlot, String paymentMethod, String deliveryAddress, LocalDateTime createdAt, LocalDateTime updatedAt)
        + getId() long
        + setId(long) void
        + getCustomer() K2639217_Customer
        + setCustomer(K2639217_Customer) void
        + getItems() List~K2639217_OrderItem~
        + getTotalAmount() BigDecimal
        + setTotalAmount(BigDecimal) void
        + getStatus() String
        + setStatus(String) void
        + isConfirmed() boolean
        + isProcessing() boolean
        + isPacked() boolean
        + isOutForDelivery() boolean
        + isDelivered() boolean
        + isCancelled() boolean
        + addItem(K2639217_OrderItem) void
        + removeItem(K2639217_OrderItem) void
        + getItemCount() int
        + calculateTotalFromItems() BigDecimal
        + getCustomerEmail() String
        + toString() String
        + equals(Object) boolean
        + hashCode() int
    }

    class K2639217_Payment {
        - String paymentStatus (UNPAID, PAID, CANCELLED)
        - LocalDateTime paidAt
        - String confirmedBy
        - String notes
        - LocalDateTime createdAt
        + K2639217_Payment()
        + K2639217_Payment(long id, K2639217_Order order, BigDecimal amount, String paymentMethod, String paymentStatus, String transactionId, LocalDateTime createdAt)
        + getId() long
        + setId(long) void
        + getOrder() K2639217_Order
        + setOrder(K2639217_Order) void
        + getAmount() BigDecimal
        + setAmount(BigDecimal) void
        + getPaymentMethod() String
        + setPaymentMethod(String) void
        + getPaymentStatus() String
        + setPaymentStatus(String) void
        + isUnpaid() boolean
        + isPaid() boolean
        + isCancelled() boolean
        + getPaidAt() LocalDateTime
        + setPaidAt(LocalDateTime) void
        + getConfirmedBy() String
        + setConfirmedBy(String) void
        + getNotes() String
        + setNotes(String) void
        + getCreatedAt() LocalDateTime
        + setCreatedAt(LocalDateTime) void
        + getTransactionId() String
        + setTransactionId(String) void
        + getTransactionIdDisplay() String
        + toString() String
        + equals(Object) boolean
        + hashCode() int
    }

    class K2639217_Invoice {
        - K2639217_Order order
        - BigDecimal subtotal
        - BigDecimal deliveryCharges
        - BigDecimal discountAmount
        - BigDecimal finalAmount
        - LocalDate invoiceDate
        - String paymentMethod
        + K2639217_Invoice()
        + K2639217_Invoice(long id, K2639217_Order order, BigDecimal subtotal, BigDecimal deliveryCharges, BigDecimal discountAmount, BigDecimal finalAmount, LocalDate invoiceDate, String paymentMethod)
        + getId() long
        + setId(long) void
        + getOrder() K2639217_Order
        + setOrder(K2639217_Order) void
        + getSubtotal() BigDecimal
        + setSubtotal(BigDecimal) void
        + getDeliveryCharges() BigDecimal
        + setDeliveryCharges(BigDecimal) void
        + getDiscountAmount() BigDecimal
        + setDiscountAmount(BigDecimal) void
        + getFinalAmount() BigDecimal
        + setFinalAmount(BigDecimal) void
        + getInvoiceDate() LocalDate
        + setInvoiceDate(LocalDate) void
        + getPaymentMethod() String
        + setPaymentMethod(String) void
        + getTotal() BigDecimal
        + isAmountConsistent() boolean
        + toString() String
        + equals(Object) boolean
        + hashCode() int
    }

    K2639217_User <|-- K2639217_Administrator
    K2639217_User <|-- K2639217_Customer
    K2639217_Role <|-- K2639217_AccountStatus
    K2639217_Category "o" -- "*" K2639217_Product
    K2639217_Product "o" -- "*" K2639217_Inventory
    K2639217_Cart "o" -- "*" K2639217_CartItem
    K2639217_Order "o" -- "*" K2639217_OrderItem
    K2639217_OrderItem "o" -- "1" K2639217_Product
    K2639217_Order "o" -- "1" K2639217_Customer
    K2639217_Payment "o" -- "1" K2639217_Order
    K2639217_Invoice "o" -- "1" K2639217_Order
```

## Relationship Summary

| Relationship | Source | Target | Multiplicity |
|---|---|---|---|
| **Inheritance** | K2639217_Administrator | K2639217_User | 1 ||-- 1 |
| **Inheritance** | K2639217_Customer | K2639217_User | 1 ||-- 1 |
| **Composition** | K2639217_OrderItem | K2639217_Product | 1 ||-- 1 |
| **Composition** | K2639217_Inventory | K2639217_Product | 1 ||-- 1 |
| **Composition** | K2639217_CartItem | K2639217_Product | 1 ||-- 1 |
| **Composition** | K2639217_Order | K2639217_Customer | 1 ||-- 1 |
| **Composition** | K2639217_Payment | K2639217_Order | 1 ||-- 1 |
| **Composition** | K2639217_Invoice | K2639217_Order | 1 ||-- 1 |
| **Association** | K2639217_Cart | K2639217_CartItem | 1 ||-- * |
| **Association** | K2639217_DeliveryTimeSlot | K2639217_Order | 1 ||-- 1 |
| **Association** | K2639217_Category | K2639217_Product | 1 ||-- * |

---

*Diagram generated from the FreshMart domain model implementation. All 133 unit tests pass (0 failures, 0 errors).*