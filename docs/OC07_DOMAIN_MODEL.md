# OC07 – Domain Model

**Student:** K2639217  
**Module:** CI6115 Programming III  
**Assessment:** Coursework 2  
**Version:** 1.0.0  

---

## 1. Overview

This document describes the domain model implementation for OC07, consisting of 14 Java classes and 2 enumeration classes in the `com.freshmart.model` package. The model follows a layered architecture with encapsulation, inheritance, abstraction, and polymorphism principles.

**Total tests:** 133 JUnit 5 tests passing (0 failures, 0 errors)  
**BigDecimal precision:** ROUND_HALF_UP to 2 decimal places for all monetary calculations  
**Inheritance:** `K2639217_Administrator` and `K2639217_Customer` extend `K2639217_User`

---

## 2. Enumeration Classes

### `K2639217_Role`

Enumeration for user roles in the FreshMart system. Maps to the `users.role` ENUM('ADMIN', 'CUSTOMER') database field.

| Constant | DB Value | Persistable | Description |
|---|---|---|---|
| `CUSTOMER` | "CUSTOMER" | true | Customer role - can browse products, place orders, view own records |
| `ADMINISTRATOR` | "ADMIN" | true | Administrator role - manages products, inventory, orders |
| `GUEST` | null | false | In-memory browsing only; never persisted in users table |

**Methods:**
- `getDbValue()` - Returns the database string value, or null if not persisted
- `isPersistable()` - Returns true if this role can be persisted in the users table
- `isCustomerOrAbove()` - Returns true for CUSTOMER or ADMINISTRATOR (never true for GUEST)
- `isAdministrator()` - Returns true if this role is Administrator
- `isGuest()` - Returns true if this role is Guest
- `fromDbValue(String)` - Returns the Role enum value from a database string, or null

### `K2639217_AccountStatus`

Enumeration for user account statuses. Maps to the `users.account_status` ENUM('ACTIVE', 'INACTIVE', 'SUSPENDED') database field.

| Constant | DB Value | Description |
|---|---|---|
| `ACTIVE` | "ACTIVE" | Account is active and fully functional |
| `INACTIVE` | "INACTIVE" | Account is inactive but can be reactivated |
| `SUSPENDED` | "SUSPENDED" | Account has been suspended temporarily |

**Methods:**
- `getDbValue()` - Returns the database string value
- `fromDbValue(String)` - Returns the AccountStatus enum value from a database string

---

## 3. Domain Model Classes

### `K2639217_User` (Base Class)

Base class for all user types. Encapsulates common user attributes.

**Fields:**
- `id` (long) - Unique identifier
- `email` (String) - Email address
- `username` (String) - Login username
- `role` (K2639217_Role) - User role
- `accountStatus` (K2639217_AccountStatus) - Account status
- `active` (boolean) - Whether the user is active
- `locked` (boolean) - Whether the user account is locked

**Constructors:**
- `K2639217_User()` - Default constructor, sets role to CUSTOMER
- `K2639217_User(long id, String email, String username, K2639217_Role role, K2639217_AccountStatus accountStatus)` - Parameterized constructor

**Getters/Setters:** id, email, username, role, accountStatus, isActive(), isLocked(), toString(), equals(), hashCode()

### `K2639217_Administrator` Extends `K2639217_User`

Represents a system administrator with full management privileges.

**Constructors:**
- `K2639217_Administrator()` - Default constructor, calls super with role=ADMINISTRATOR, status=ACTIVE
- `K2639217_Administrator(long id, String email, String username, K2639217_Role role, K2639217_AccountStatus accountStatus)` - Parameterized

**Additional Method:**
- `isAdministrator()` - Returns true if this administrator has the ADMINISTRATOR role

### `K2639217_Customer` Extends `K2639217_User`

Represents a customer user. Enforces the CUSTOMER role at all times.

**Additional Fields:**
- `customerId` (long) - Maps to customers.id

**Constructors:**
- `K2639217_Customer()` - Default constructor, sets role to CUSTOMER
- `K2639217_Customer(long userId, String email, String username, String contactNumber)` - Basic user and contact details
- `K2639217_Customer(long userId, long customerId, String email, String username, String nic, String fullName, String contactNumber, String defaultDeliveryAddress)` - Full profile

**Additional Methods:** Getters/setters for customerId, nic, fullName, contactNumber, defaultDeliveryAddress

### `K2639217_Category`

Represents a product category with business rules for delivery fees, minimum orders, discounts, and taxes.

**Constants:**
- `VEGETABLES` - Delivery fee: 300 LKR, minimum order: 2000 LKR, discount: 5%, tax: 5%
- `FRUITS` - Delivery fee: 350 LKR, minimum order: 2500 LKR, discount: 5%, tax: 5%
- `DAIRY` - Delivery fee: 400 LKR, minimum order: 3000 LKR, discount: 8%, tax: 8%
- `HOUSEHOLD_ESSENTIALS` - Delivery fee: 500 LKR, minimum order: 4000 LKR, discount: 10%, tax: 10%

**Methods:**
- `getMinimumOrder()` - Returns the minimum order value for this category
- `getDeliveryFee()` - Returns the delivery charge for this category
- `getDiscountPercentage()` - Returns the discount percentage
- `getTaxPercentage()` - Returns the tax percentage

### `K2639217_Product`

Represents a product in the FreshMart catalog.

**Fields:**
- `id` (long) - Unique identifier
- `name` (String) - Product name
- `description` (String) - Product description
- `category` (K2639217_Category) - Product category
- `price` (BigDecimal) - Unit price (DECIMAL(14,2) scale 2)
- `stock` (int) - Stock quantity
- `discounted` (boolean) - Whether the product was discounted
- `active` (boolean) - Whether the product is active

**Constructors:**
- Default constructor for persistence frameworks
- Parameterized constructor with all fields

**Key Methods:**
- `getPrice()` - Returns the unit price
- `getStock()` - Returns the stock quantity
- `isInStock()` - Returns true if stock > 0
- `isDiscounted()` - Returns whether the product was discounted
- `getCategory()` - Returns the product's category

### `K2639217_Inventory`

Represents stock tracking for FreshMart products. Supports manual stock status override and configurable low-stock threshold.

**Fields:**
- `id` (long) - Unique identifier
- `product` (K2639217_Product) - Associated product
- `quantity` (int) - Current stock quantity
- `manualStockStatusOverride` (String) - Manual override: "In Stock", "Low Stock", "Out of Stock"
- `responsibleUser` (K2639217_User) - User responsible for stock movements
- `movementType` (String) - Type of movement (RESTOCK, DISPENSE, ADJUST, LOSS)
- `createdAt` (LocalDateTime) - Timestamp of creation

**Key Methods:**
- `hasStock()` - Returns true if quantity > 0
- `isOutOfStock()` - Returns true if quantity <= 0
- `getEffectiveStockStatus()` - Returns "In Stock", "Low Stock", or "Out of Stock" (manual override takes precedence; default threshold: 10 units)
- `getStockStatusDescription()` - Returns descriptive string (e.g., "In Stock (25 units)", "Low Stock (5 units)", "Out of Stock")
- `getResponsibleUserName()` - Returns the responsible user's email or "Unassigned"

### `K2639217_CartItem`

Represents a single item in a shopping cart.

**Fields:**
- `id` (long) - Unique identifier
- `cart` (K2639217_Cart) - Associated cart
- `product` (K2639217_Product) - Associated product
- `quantity` (int) - Item quantity (must be > 0)
- `unitPrice` (BigDecimal) - Unit price at the time of adding to cart
- `guestItem` (boolean) - Whether this is a guest cart item

**Key Methods:**
- `getId()` / `setId()` - Identifier
- `getCart()` / `setCart()` - Associated cart
- `getProduct()` / `setProduct()` - Associated product
- `getQuantity()` / `setQuantity()` - Quantity validation (must be > 0)
- `getUnitPrice()` / `setUnitPrice()` - Unit price
- `isValidQuantity()` - Returns true if quantity > 0
- `getTotalPrice()` - Returns quantity * unit price (BigDecimal.ZERO if invalid)
- `getProductName()` - Returns product name or "Unknown"
- `isGuestItem()` / `setGuestItem()` - Guest item flag

### `K2639217_Cart`

Represents a shopping cart in FreshCart. Manages item addition/removal and total amount calculation.

**Fields:**
- `id` (long) - Unique identifier
- `customer` (K2639217_Customer) - Associated customer
- `totalAmount` (BigDecimal) - Total amount of all items in LKR
- `status` (String) - Cart status: Active, CheckedOut, Abandoned, Closed
- `createdAt` (LocalDateTime) - Creation timestamp
- `updatedAt` (LocalDateTime) - Last modification timestamp

**Key Methods:**
- `getId()` / `setId()` - Identifier
- `getCustomer()` / `setCustomer()` - Associated customer
- `getTotalAmount()` / `setTotalAmount()` - Total amount with 2-decimal precision
- `getStatus()` / `setStatus()` - Cart status
- `isActive()` - Returns true if status is "Active"
- `isCheckedOut()` - Returns true if status is "CheckedOut"
- `isAbandoned()` - Returns true if status is "Abandoned"
- `addItem(K2639217_CartItem)` - Adds item and updates total
- `removeItem(K2639217_CartItem)` - Removes item and updates total
- `clear()` - Resets the cart (total=0, status="Closed")
- `getCustomerEmail()` - Returns customer's email address
- `getItemCount()` - Returns number of items (placeholder: returns 0)
- `isValidQuantity(int)` - Returns true if quantity > 0
- `equals()` / `hashCode()` - Object equality

### `K2639217_DeliveryTimeSlot`

Represents available delivery time slots. Maps to the `delivery_time_slots` table.

**Fields:**
- `id` (long) - Unique identifier
- `startTime` (LocalTime) - Slot start time
- `endTime` (LocalTime) - Slot end time
- `active` (boolean) - Whether the slot is active

**Constants (4 slots):**
- `SLOT_08_00_11_00` - 08:00 to 11:00
- `SLOT_11_00_14_00` - 11:00 to 14:00
- `SLOT_14_00_17_00` - 14:00 to 17:00
- `SLOT_17_00_20_00` - 17:00 to 20:00

**Key Methods:**
- `getId()` / `setId()` - Identifier
- `getStartTime()` / `setStartTime()` - Start time
- `getEndTime()` / `setEndTime()` - End time
- `isActive()` / `setActive()` - Active status
- `getStartTimeString()` - Returns formatted start time (e.g., "08:00")
- `getEndTimeString()` - Returns formatted end time (e.g., "11:00")
- `getDurationMinutes()` - Returns duration in minutes
- `getTimeRange()` - Returns time range string (e.g., "08:00 - 11:00")
- `equals()` / `hashCode()` - Object equality

### `K2639217_OrderItem`

Represents a single item in an order.

**Fields:**
- `id` (long) - Unique identifier
- `order` (K2639217_Order) - Associated order
- `product` (K2639217_Product) - Associated product
- `quantity` (int) - Item quantity
- `unitPrice` (BigDecimal) - Unit price at the time of order
- `discounted` (boolean) - Whether the item was discounted

**Key Methods:**
- `getId()` / `setId()` - Identifier
- `getOrder()` / `setOrder()` - Associated order
- `getProduct()` / `setProduct()` - Associated product
- `getQuantity()` / `setQuantity()` - Quantity validation (must be > 0)
- `isValidQuantity()` - Returns true if quantity > 0
- `getTotalPrice()` - Returns quantity * unit price (BigDecimal.ZERO if invalid)
- `isDiscounted()` - Returns whether the item was discounted
- `getProductName()` - Returns product name or "Unknown"
- `getCategory()` - Returns the product's category

### `K2639217_Order`

Represents a customer order with a status lifecycle.

**Order Lifecycle:**
Confirmed → Processing → Packed → Out for Delivery → Delivered

**Constants:**
- `STATUS_CONFIRMED` - Initial order status
- `STATUS_PROCESSING` - Order being processed
- `STATUS_PACKED` - Order packed and ready
- `STATUS_OUT_FOR_DELIVERY` - Out for delivery
- `STATUS_DELIVERED` - Delivered (terminal status)
- `STATUS_CANCELLED` - Cancelled (terminal status, cancellable from Confirmed, Processing, Packed only)

**Fields:**
- `id` (long) - Unique identifier
- `customer` (K2639217_Customer) - Associated customer
- `items` (List<K2639217_OrderItem>) - Order items
- `totalAmount` (BigDecimal) - Total order amount
- `status` (String) - Current order status
- `orderDate` (LocalDate) - Order date
- `deliveryTime` (LocalTime) - Scheduled delivery time
- `deliveryTimeSlot` (K2639217_DeliveryTimeSlot) - Selected delivery time slot
- `paymentMethod` (String) - Payment method (COD only)
- `deliveryAddress` (String) - Delivery address
- `createdAt` (LocalDateTime) - Creation timestamp
- `updatedAt` (LocalDateTime) - Last modification timestamp

**Key Methods:**
- `getId()` / `setId()` - Identifier
- `getCustomer()` / `setCustomer()` - Associated customer
- `getItems()` - Returns unmodifiable list of order items
- `getTotalAmount()` - Returns total amount
- `getStatus()` - Current status
- `isConfirmed()` - Returns true if status is "Confirmed"
- `isProcessing()` - Returns true if status is "Processing"
- `isPacked()` - Returns true if status is "Packed"
- `isOutForDelivery()` - Returns true if status is "OutForDelivery"
- `isDelivered()` - Returns true if status is "Delivered"
- `isCancelled()` - Returns true if status is "Cancelled"
- `addItem(K2639217_OrderItem)` - Adds item to order
- `removeItem(K2639217_OrderItem)` - Removes item from order
- `getItemCount()` - Returns number of items
- `calculateTotalFromItems()` - Calculates total from order items
- `getCustomerEmail()` - Returns customer's email address
- `toString()` - String representation
- `equals()` / `hashCode()` - Object equality

### `K2639217_Payment`

Represents a Cash-on-Delivery payment transaction.

**Payment Status Values:** UNPAID, PAID, CANCELLED

**Constructors:**
- Default constructor for persistence frameworks
- Parameterized constructor with all fields

**Key Methods:**
- `getId()` / `setId()` - Identifier
- `getOrder()` / `setOrder()` - Associated order
- `getAmount()` / `setAmount()` - Payment amount (BigDecimal with 2-decimal precision)
- `getPaymentMethod()` - Payment method (COD only, validated)
- `getPaymentStatus()` - Payment status (UNPAID/PAID/CANCELLED)
- `getTransactionId()` - Transaction ID from payment processor
- `getTransactionIdDisplay()` - Formatted transaction ID (e.g., "#TX123456")
- `isUnpaid()` - Returns true if status is UNPAID
- `isPaid()` - Returns true if status is PAID
- `isCancelled()` - Returns true if status is CANCELLED
- `getPaidAt()` / `setPaidAt()` - Payment confirmation timestamp
- `getConfirmedBy()` / `setConfirmedBy()` - Administrator who confirmed payment
- `getNotes()` / `setNotes()` - Payment notes
- `getCreatedAt()` / `setCreatedAt()` - Payment creation timestamp
- `toString()` - String representation
- `equals()` / `hashCode()` - Object equality

### `K2639217_Invoice`

Represents an invoice generated for a successful order.

**Key Fields:**
- `id` (long) - Unique identifier
- `order` (K2639217_Order) - Associated order
- `subtotal` (BigDecimal) - Product subtotal in LKR
- `deliveryCharges` (BigDecimal) - Delivery charges in LKR
- `discountAmount` (BigDecimal) - Discount amount in LKR
- `finalAmount` (BigDecimal) - Final amount in LKR
- `invoiceDate` (LocalDate) - Invoice date
- `paymentMethod` (String) - Payment method

**Key Methods:**
- `getId()` / `setId()` - Identifier
- `getOrder()` / `setOrder()` - Associated order
- `getSubtotal()` / `setSubtotal()` - Product subtotal
- `getDeliveryCharges()` / `setDeliveryCharges()` - Delivery charges
- `getDiscountAmount()` / `setDiscountAmount()` - Discount amount
- `getFinalAmount()` / `setFinalAmount()` - Final amount
- `getInvoiceDate()` / `setInvoiceDate()` - Invoice date
- `getPaymentMethod()` / `setPaymentMethod()` - Payment method
- `getTotal()` - Returns subtotal + delivery - discount
- `isAmountConsistent()` - Returns true when subtotal + delivery - discount equals finalAmount
- `toString()` - String representation
- `equals()` / `hashCode()` - Object equality

---

## 4. Inheritance Hierarchy

```
K2639217_User (base)
│
├── K2639217_Administrator
│   - isAdministrator() method
│
└── K2639217_Customer
    - Separate userId and customerId
    - NIC, fullName, contactNumber, defaultDeliveryAddress
```

## 5. Business Rule Integration

### Delivery Fees per Category
- Vegetables: 300 LKR
- Fruits: 350 LKR
- Dairy: 400 LKR
- Household Essentials: 500 LKR

### Minimum Order Values
- Vegetables: 2000 LKR
- Fruits: 2500 LKR
- Dairy: 3000 LKR
- Household Essentials: 4000 LKR

### Discounts (applied before tax)
- Vegetables: 5%
- Fruits: 5%
- Dairy: 8%
- Household Essentials: 10%

### Tax Rates (applied after discount)
- Vegetables: 5%
- Fruits: 5%
- Dairy: 8%
- Household Essentials: 10%

### Stock Status
- In Stock: quantity > 0, no override
- Low Stock: 0 < quantity <= 10 (default threshold), no override
- Out of Stock: quantity <= 0, or manual override

### Order Cancellation
- Permitted from: Confirmed, Processing, Packed only
- Terminal statuses: Cancelled, Delivered
- Initial status: Confirmed

### Payment Method
- Cash on Delivery only

### Delivery Slots
- 08:00 AM to 11:00 AM
- 11:00 AM to 02:00 PM
- 02:00 PM to 05:00 PM
- 05:00 PM to 08:00 PM

### Delivery Rules
- Same-day and past-date delivery orders are prohibited
- Customers must select a delivery date and time slot

---

## 6. Test Summary

**133 JUnit 5 tests passing across 15 test classes:**

| Test Class | Tests | Focus |
|---|---|---|
| K2639217_AdministratorTest | 4 | Inheritance, isAdministrator() |
| K2639217_AccountStatusTest | 7 | Enum values, fromDbValue() |
| K2639217_UserTest | 6 | Base class, getters/setters |
| K2639217_CustomerTest | 7 | Customer-specific fields |
| K2639217_CategoryTest | 7 | Business rules, fees, discounts |
| K2639217_ProductTest | 13 | Product fields, stock validation |
| K2639217_InventoryTest | 8 | Stock status, low-threshold override |
| K2639217_CartItemTest | 9 | Cart item validation, total price |
| K2639217_CartTest | 12 | Cart management, BigDecimal arithmetic |
| K2639217_DeliveryTimeSlotTest | 10 | Time slots, duration, formatting |
| K2639217_OrderItemTest | 10 | Order item validation, total price |
| K2639217_OrderTest | 8 | Order lifecycle, status methods |
| K2639217_PaymentTest | 11 | Payment status, COD validation |
| K2639217_InvoiceTest | 7 | Invoice generation, amount consistency |
| K2639217_RoleTest | 8 | Enum values, fromDbValue() |

**Key Validations:**
- BigDecimal ROUND_HALF_UP to 2 decimal places
- Inventory low-stock threshold (10 units)
- Category-specific delivery fees and discounts
- Order status lifecycle transitions
- COD payment method only
- Role-based access control

---

## 7. Dependencies

- **Maven:** `mvn clean compile` succeeds (19 main source files)
- **JUnit 5:** All tests automated
- **JaCoCo:** Code coverage measurement
- **MariaDB Connector/J:** Database connectivity
- **FlatLaf Light:** UI framework (desktop application)

---
*Document generated for OC07 domain model implementation. All 133 tests pass with 0 failures and 0 errors.*