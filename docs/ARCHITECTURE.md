# FreshMart Grocery Delivery System – Architecture Design

**Student:** K2639217  
**Module:** CI6115 Programming III  
**Assessment:** Coursework 2  
**Version:** 1.0.0  

> **Important:** This document is a preliminary internal design document for student review. It does not represent a final academic submission. The design may be modified as the implementation evolves. All code implementations must finalize this architecture.

---

## 1. Technology Stack

Preserve the confirmed technology stack:

- **Java JDK 21 LTS** – Development runtime; compiler target Java 17.
- **Java 17 compiler target** – `maven.compiler.release` set to 17 in pom.xml.
- **Java Swing** – Desktop UI toolkit (FlatLaf Light).
- **FlatLaf Light** – Modern Look and Feel (com.formdev:flatlaf:3.5.4).
- **Apache Maven** – Build and dependency management.
- **MariaDB 10.4.32** – Database server (via XAMPP).
- **MariaDB Connector/J** – JDBC driver for MariaDB.
- **JDBC** – Standard database connectivity API.
- **jBCrypt** – Password hashing (work factor 12).
- **Apache PDFBox** – A4 PDF invoice generation.
- **JFreeChart** – Dashboard charts (optional P2 enhancement).
- **JUnit 5** – Automated unit testing.
- **JaCoCo** – Code coverage measurement.
- **Database:** `freshmart_db`
- **IDE:** Visual Studio Code.

Do not introduce additional frameworks (Prisma, React, Node.js, Spring Boot, Hibernate).

---

## 2. Layered Architecture

The system uses a **simple layered architecture** with clear separation of concerns. Layers from top to bottom:

| Layer | Responsibility | Dependencies | Key Principles |
|---|---|---|---|
| **Presentation** | Swing-based UI components, forms, tables, dialogs. | Uses Controller and Service APIs. | FlatLaf Light, EDT, SwingWorker, role-specific navigation. |
| **Controller** | Mediates between UI and business logic. | Calls Service layer. | Handles user input, delegates to Service, updates UI. |
| **Service** | Core business logic, validation, orchestration. | Uses Repository for persistence; domain entities for data. | Transaction boundaries, business rules, BCrypt auth, BigDecimal billing. |
| **Domain Model** | Shared business entities (entities, enums, value objects). | No Swing, no JDBC. Pure POJOs with business rules. | Encapsulation, invariants, calculated fields. |
| **Repository** | Abstract data access, JDBC operations, DAO pattern. | Uses JDBC, SQL queries, result set mapping. | DAO pattern, parameterized queries, transaction coordination. |
| **Database** | MariaDB `freshmart_db`, InnoDB, utf8mb4. | Repositories via JDBC. | Tables, constraints, indexes, generated identifiers. |

### Data Flow

1. **User action** in UI → Controller receives event.
2. Controller **validates input** and calls Service method.
3. Service **orchestrates** business rules, calls Repository methods.
4. Repository **executes JDBC operations** on `freshmart_db`.
5. Database **returns results** → Repository → Service → Controller → Presentation.
6. **SwingWorker** ensures database operations never block the Event Dispatch Thread (EDT).
7. **EDT** updates UI only after asynchronous operation completes.

### Critical Rules

- The **Domain Model** contains shared business entities and must NOT depend on Swing or JDBC.
- Critical business validation must NOT reside exclusively in the UI.
- SQL queries must NOT be placed directly inside Swing components.
- Transaction boundaries are defined in Service layer; Repository methods participate in shared transactions.

---

## 3. Package Structure

Base package: `com.freshmart`

| Package | Purpose | Notes |
|---|---|---|
| `model` | Domain entities (K2639217_ prefix). | No Swing/JDBC dependencies. |
| `enums` | Product categories, stock statuses, order statuses, payment statuses, roles. | Pure Java enums. |
| `repository` | DAO interfaces and implementations. | JDBC, SQL, transaction coordination. |
| `service` | Business logic, use cases. | Calls Repository, enforces business rules. |
| `strategy` | Interchangeable policies (billing, discount). | Strategy Pattern for billing. |
| `validation` | Input validation, business rule validation. | Reusable methods, annotated validators. |
| `database` | Database configuration, connection utilities. | DataSource, connection pooling basics. |
| `session` | Authentication session management. | In-memory or token-based, BCrypt-aware. |
| `util` | Utility classes (BigDecimal helpers, formatters). | Spring-free utilities. |
| `ui` | Base UI abstractions, common components. | Base classes, layouts, constants. |
| `ui.admin` | Administrator-specific screens. | Product mgmt, order management, user reports. |
| `ui.customer` | Customer-specific screens. | Account, orders, invoices, profile. |
| `ui.guest` | Guest-facing screens. | Product browsing, temporary cart, login/register. |
| `ui.common` | Shared UI components, base forms. | Reusable forms, validation UI, message dialogs. |
| `K2639217_Main` | Application entry point. | Preserved from existing project. |

### Package Guidelines

- Avoid unnecessary empty packages; each package must have a justified responsibility.
- Duplicated responsibilities should be consolidated (e.g., validation logic in `validation` package, not duplicated in Controller).
- The **existing application entry point** `K2639217_Main` must be preserved.
- All coursework Java class names must start with `K2639217_`.
- Package `model` must not import `javax.swing.*` or `java.sql.*`.
- Package `repository` may import JDBC classes but must not contain business validation.

---

## 4. OOP Design

### Encapsulation

- **Rationale:** Protect invariants of business entities. For example, a `Product` entity ensures stock quantity cannot be negative and stock status is always consistent with quantity.
- **Example:** `K2639217_Product` has private `stockQuantity` with `getStockQuantity()` and `deductStock()` methods that validate and update status atomically.

### Inheritance

- **Rationale:** Capture "is-a" relationships in the domain model. Avoid deep hierarchies; favor composition where appropriate.
- **Example:** An abstract `K2639217_User` class with `K2639217_Administrator` and `K2639217_Customer` subclasses. The base class defines shared attributes (name, email, NIC) and common methods (`getFullName()`, `getContactNumber()`). Subclasses add role-specific behavior.

### Abstraction

- **Rationale:** Hide implementation details behind interfaces. The Service layer depends on Repository interfaces, not concrete implementations.
- **Example:** `K2639217_ProductRepository` interface defines `findById()`, `save()`, `findByCategory()`. The implementation class implements this contract.

### Polymorphism

- **Rationale:** Enable flexible, extensible code. Billing strategies, status transitions, and validation rules can vary by type.
- **Example:** `EnumMap<K OrderStatus, K List<K Order>>` for status-based grouping. Different cancellation eligibility rules for `CONFIRMED`, `PROCESSING`, `PACKED` statuses.

### Association

- **Rationale:** Model relationships between domain entities.
- **Example:** `K2639217_Order` **associates with** `K2639217_Customer` (one-to-one), `K2639217_Product` (one-to-many via OrderItem), `K2639217_Payment` (one-to-one).

### Aggregation

- **Rationale:** "Has-a" relationships where the child can exist independently.
- **Example:** `K2639217_Cart` **aggregates** `K2639217_CartItem` items. Cart items can exist temporarily before being added to an order.

### Composition

- **Rationale:** "Ownership" relationships where the child cannot exist without the parent.
- **Example:** `K2639217_Order` **composes** `K2639217_OrderItem` objects; an OrderItem cannot exist without its parent Order. When an order is cancelled, its items are removed.

### Proposed Class Hierarchy

```
K2639217_User (abstract)
├── K2639217_Administrator (extends User)
└── K2639217_Customer (extends User)

K2639217_Product (entity)
├── category: K2639217_Category

K2639217_Order (entity)
├── status: K2639217_OrderStatus
├── payment: K2639217_Payment (0..1)
├── cancellation: K2639217_OrderCancellation (0..1)
├── statusHistory: K2639217_OrderStatusHistory (1..1)
└── items: K2639217_OrderItem (1..*)

K2639217_Cart (entity)
├── items: K2639217_CartItem (1..*)
├── customer: K2639217_Customer
└── guest: boolean

K2639217_OrderItem (entity)
├── product: K2639217_Product
├── quantity
├── unitPriceAtPurchase
└── discountApplied
```

---

## 5. Design Patterns

### DAO Pattern

- **Purpose:** Abstract persistence logic from business logic.
- **Use case:** All Repository classes (`K2639217_ProductRepository`, `K2639217_CustomerRepository`, `K2639217_OrderRepository`) implement a common interface. SQL operations (INSERT, UPDATE, DELETE, SELECT) are encapsulated in DAO methods.
- **Benefit:** Swap database implementation without touching Service layer. Enable unit testing with mock Repositories.

### Strategy Pattern

- **Purpose:** Interchangeable billing policies.
- **Rationale:** The task warns against creating "four nearly identical billing strategy classes merely to demonstrate inheritance." Instead, use **configurable category rates** where the calculation algorithm is identical but rate values differ.
- **Use case:** `BillingService` uses a `DiscountStrategy` that applies category-specific discount rates (VEG 5%, FRT 5%, DRY 8%, HHE 10%) and tax rates. The strategy is configured via category metadata, not subclass proliferation.
- **Benefit:** Single `BillingStrategy` class reads rates from category metadata; no need for `VegetableDiscountStrategy`, `FruitDiscountStrategy`, etc.

### Singleton Pattern

- **Purpose:** Session management (if justified).
- **Use case:** A single `K2639217_SessionManager` instance manages the current user's authentication state, role, and session timeout. Because the application is a single-user-desktop-client, a Singleton Session Manager is acceptable.
- **Caution:** Do not use a globally shared mutable JDBC connection as a Singleton. Each business operation obtains its own connection from the DataSource; the transaction is shared, not the connection object.

### Factory Pattern

- **Purpose:** Create entity objects with proper initialization.
- **Use case:** `K2639217_ProductFactory` creates `K2639217_Product` instances with valid default values, generates product codes using category prefix + sequence, and ensures immutability where required.
- **Benefit:** Centralized object creation logic; validation at instantiation time.
- **When to use:** Only where Factory provides a meaningful benefit (e.g., product code generation with sequence coordination). Do not use Factory for trivial object creation that could be done inline.

### MVC Principles

- **Presentation** = View (Swing UI)
- **Controller** = Controller (mediates user input)
- **Model** = Domain Model (entities, business rules, Repository)
- The UI does not contain business logic; the Model does not know about Swing. The Controller binds them.

---

## 6. Preliminary Class Catalogue

Essential classes for all 13 modules. Priority: P0 (mandatory) first, then P1, P2.

| Class Name | Package | Responsibility | Main Attributes | Main Methods | Related Classes | Priority |
|---|---|---|---|---|---|---|
| K2639217_Main | com.freshmart | Application entry point. | – | main(), createApplication() | – | P0 |
| K2639217_User (abstract) | com.freshmart.model | Base user entity. | id, nic, email, fullName, contactNumber, role | getFullName(), getNIC(), isAdministrator(), isCustomer() | K2639217_Administrator, K2639217_Customer | P0 |
| K2639217_Administrator | com.freshmart.model | Administrator user. | – (extends User) | – | K2639217_User | P0 |
| K2639217_Customer | com.freshmart.model | Customer user. | – (extends User) | – | K2639217_User | P0 |
| K2639217_Category | com.freshmart.model | Product category. | prefix, name, deliveryFee, minimumOrder, discountRate, taxRate | getDiscountRate(), getTaxRate(), getDeliveryFee(), getMinimumOrder() | K2639217_Product | P0 |
| K2639217_Product | com.freshmart.model | Product entity. | code, name, category, unitPrice, stockQuantity, stockStatus, description, createTs, updateTs | getCode(), getName(), getCategory(), getUnitPrice(), getStockStatus(), isOrderable() | K2639217_Category, K2639217_StockMovement | P0 |
| K2639217_StockMovement | com.freshmart.model | Stock change record. | type, quantity, previousQuantity, newQuantity, responsibleUser, createTs | getType(), getQuantity(), getPreviousQuantity(), getNewQuantity() | K2639217_Product | P1 |
| K2639217_Customer (profile) | com.freshmart.model | Customer profile (extends User). | nic (unique), mobile, defaultDeliveryAddress, createTs | getNIC(), getMobile(), getDefaultDeliveryAddress() | K2639217_User, K2639217_Order | P0 |
| K2639217_Order | com.freshmart.model | Order entity. | code, customer, status, payment, cancellation, createTs, deliverTs | getCode(), getStatus(), isEligibleForCancellation(), getPayableAmount() | K2639217_Customer, K2639217_Product, K2639217_Invoice, K2639217_Payment | P0 |
| K2639217_OrderItem | com.freshmart.model | Order item. | product, quantity, unitPriceAtPurchase, discountApplied | getProduct(), getQuantity(), getUnitPriceAtPurchase() | K2639217_Order, K2639217_Product | P0 |
| K2639217_Cart | com.freshmart.model | Shopping cart. | customer, items, isGuest, lastAccessTs | getItems(), getTotal(), getDeliveryFee(), isGuest() | K2639217_Customer, K2639217_CartItem | P1 |
| K2639217_CartItem | com.freshmart.model | Cart item. | product, quantity | getProduct(), getQuantity(), getSubtotal() | K2639217_Cart, K2639217_Product | P1 |
| K2639217_Invoice | com.freshmart.model | Invoice record. | number, order, customer, products, subtotals, discounts, deliveryFees, taxes, finalAmount, createTs | getNumber(), getOrder(), getFinalAmount(), isCancelled() | K2639217_Order | P0 |
| K2639217_Payment | com.freshmart.model | Payment record. | amount, method, status, transactionTs, order | getAmount(), getMethod(), isPaid(), getTransactionTs() | K2639217_Order | P0 |
| K2639217_OrderStatus | com.freshmart.model | Order status enum. | value (CONFIRMED, PROCESSING, PACKED, OUT_FOR_DELIVERY, DELIVERED, CANCELLED) | valueOf(), isTerminal(), nextStatus() | – | P0 |
| K2639217_OrderCancellation | com.freshmart.model | Cancellation record. | reason, reasonCode, notes, responsibleUser, createTs, stockRestored | getReason(), getReasonCode(), isNotesRequired() | K2639217_Order | P0 |
| K2639217_InvoiceGenerationService | com.freshmart.service | Generate PDF invoices. | – | generatePdf(), print(), save() | K2639217_Invoice, PDFBox | P0 |
| K2639217_BillingService | com.freshmart.service | Calculate totals, discounts, tax. | – | calculateFinalPayable(), getCategoryBreakdown() | K2639217_Product, K2639217_Category, BigDecimal | P0 |
| K2639217_AuthService | com.freshmart.service | Authentication, session management. | – | login(), logout(), changePassword(), validateCredentials() | BCrypt, K2639217_User | P0 |
| K2639217_ProductRepository | com.freshmart.repository | Product persistence. | – | findAll(), findByCategory(), findByCode(), save(), softDelete(), restore() | K2639217_Product, JDBC | P0 |
| K2639217_CustomerRepository | com.freshmart.repository | Customer persistence. | – | findById(), findByNIC(), findByEmail(), save(), update() | K2639217_Customer, JDBC | P0 |
| K2639217_OrderRepository | com.freshmart.repository | Order persistence. | – | findById(), findByCustomer(), save(), update(), delete(), findEligibleForCancellation() | K2639217_Order, JDBC transactions | P0 |
| K2639217_UserRepository | com.freshmart.repository | User persistence. | – | findById(), findByUsername(), existsByNIC(), existsByEmail() | K2639217_User, JDBC | P0 |

**Total proposed classes:** ~35 (domain entities, enums, repositories, services, UI components).  
**Priority:** Mandatory (P0) classes are marked; P1 and P2 are for supporting/enhancement functionality.

---

## 6. Data Structures and Algorithms

| Data Structure | Use case | Rationale | Time Complexity |
|---|---|---|---|
| `ArrayList` | Ordered collections of products, order items, status history. | Preserves insertion order; indexed access. | O(1) index access, O(n) insertion/removal. |
| `HashMap` | Exact product code lookup (code → Product). | O(1) average-case lookup by key. | O(1) average, O(n) worst case. |
| `LinkedHashMap` | Cart items (order-preserving map) and category grouping. | Maintains insertion order + O(1) lookup. | O(1) get/put, iteration in insertion order. |
| `EnumMap` | Order status transition tracking. | Optimized for enum keys; type-safe. | O(1) get/put. |
| `EnumSet` | Valid status ranges for transitions. | Bit-set operations on enum ordinals. | O(1) add/remove/contains. |
| Linear search | Partial product name matching. | Simple; acceptable for catalogue sizes ≤ few thousand. | O(n) where n = catalogue size. |
| `Comparator` + `List.sort` | Sorting products by name, price, stock, creation date. | Flexible, reusable comparators. | O(n log n) for sorting. |
| `BigDecimal` | All financial calculations (subtotals, discounts, tax, payable). | Avoids floating-point precision errors; required by data integrity rules. | Operation complexity depends on operand size; acceptable for coursework scale. |
| SQL aggregate queries | Dashboard statistics (total revenue, order counts, low-stock alerts). | Database-offloading; avoids pulling entire tables to Java. | Depends on indexes and query plan. |

### Search Algorithm Notes

- **Partial name matching:** Linear search through product names (case-insensitive). For larger catalogues, consider adding a `LIKE` SQL query index.
- **Exact product code lookup:** `HashMap<String, K2639217_Product>` ensures O(1) retrieval.
- **Sorting:** Use `Comparator.comparing()` with `BigDecimal` for price-based sorting; `String.CASE_INSENSITIVE_ORDER` for name-based sorting.

---

## 7. Database Design

### Proposed Tables (MariaDB 10.4.32, InnoDB, utf8mb4)

| Table | Purpose | Columns (snake_case) | PK | FK | Unique Constraints | Nullability | Defaults | Check Constraints | Indexes |
|---|---|---|---|---|---|---|---|---|---|
| **users** | System users (admin credentials). | id, username, password_hash, role, create_ts | id (BIGINT) | – | username UNIQUE, role ENUM('ADMIN','CUSTOMER') | id NOT NULL, username NOT NULL, role NOT NULL | create_ts DEFAULT CURRENT_TIMESTAMP | idx_role (role) |
| **customers** | Customer profiles. | id, user_id, nic, mobile, default_delivery_address, create_ts | id (BIGINT) | user_id → users(id) UNIQUE | nic UNIQUE | id NOT NULL, user_id NOT NULL, nic NOT NULL | mobile DEFAULT NULL, create_ts DEFAULT CURRENT_TIMESTAMP | idx_user_id (user_id), idx_nic (nic) |
| **categories** | Product category definitions. | id, prefix, name, delivery_fee, minimum_order, discount_rate, tax_rate, create_ts | id (BIGINT) | – | prefix UNIQUE | id NOT NULL, prefix NOT NULL, name NOT NULL, create_ts DEFAULT CURRENT_TIMESTAMP | discount_rate DECIMAL(5,2) DEFAULT 0.00, tax_rate DECIMAL(5,2) DEFAULT 0.00, minimum_order DECIMAL(12,2) DEFAULT 0.00 | idx_prefix (prefix) |
| **products** | Product catalogue. | id, category_id, code, name, unit_price, stock_quantity, stock_status, description, create_ts, update_ts | id (BIGINT) | category_id → categories(id) | code UNIQUE within category | id NOT NULL, category_id NOT NULL, code NOT NULL, name NOT NULL, unit_price NOT NULL, stock_quantity NOT NULL | unit_price DECIMAL(12,2), stock_quantity INT UNSIGNED DEFAULT 0, stock_status ENUM('IN_STOCK','LOW_STOCK','OUT_OF_STOCK') DEFAULT 'OUT_OF_STOCK', create_ts UPDATE CURRENT_TIMESTAMP | fk_category, chk_stock_check (stock_quantity >= 0), idx_category (category_id), idx_code (code), idx_stock_status (stock_status) |
| **stock_movements** | Stock change audit log. | id, product_id, type, quantity, previous_quantity, new_quantity, responsible_user, create_ts | id (BIGINT) | product_id → products(id) | – | id NOT NULL, product_id NOT NULL, type NOT NULL, quantity INT UNSIGNED NOT NULL, previous_quantity INT UNSIGNED NOT NULL, new_quantity INT UNSIGNED NOT NULL | type ENUM('INITIAL_STOCK','STOCK_IN','STOCK_OUT','ADJUSTMENT','ORDER_DEDUCTION','ORDER_CANCELLATION'), create_ts DEFAULT CURRENT_TIMESTAMP | idx_product (product_id), idx_type (type) |
| **carts** | Customer carts (one per customer). | id, customer_id, is_guest, create_ts, update_ts | id (BIGINT) | customer_id → customers(id) UNIQUE | – | id NOT NULL, customer_id NOT NULL, is_guest DEFAULT FALSE, create_ts DEFAULT CURRENT_TIMESTAMP | idx_customer (customer_id) |
| **cart_items** | Cart items. | id, cart_id, product_id, quantity | id (BIGINT) | cart_id → carts(id), product_id → products(id) | cart_id + product_id UNIQUE | id NOT NULL, cart_id NOT NULL, product_id NOT NULL, quantity INT UNSIGNED NOT NULL | fk_cart, fk_product, idx_cart (cart_id), idx_product (product_id) |
| **delivery_time_slots** | Predefined delivery slots. | id, start_time, end_time, is_active | id (BIGINT) | – | – | id NOT NULL, start_time NOT NULL, end_time NOT NULL, is_active DEFAULT TRUE | idx_active (is_active) |
| **orders** | Order records. | id, customer_id, status, payment_status, code, total_product_value, total_discount, total_delivery_fee, total_tax, final_payable, order_date, delivery_date, delivery_slot, instructions, create_ts | id (BIGINT) | customer_id → customers(id) | code UNIQUE | id NOT NULL, customer_id NOT NULL, status ENUM('CONFIRMED','PROCESSING','PACKED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED') NOT NULL, payment_status ENUM('UNPAID','PAID','CANCELLED') DEFAULT 'UNPAID' NOT NULL, code NOT NULL, total_product_value DECIMAL(12,2) DEFAULT 0.00, total_discount DECIMAL(12,2) DEFAULT 0.00, total_delivery_fee DECIMAL(12,2) DEFAULT 0.00, total_tax DECIMAL(12,2) DEFAULT 0.00, final_payable DECIMAL(12,2) DEFAULT 0.00, order_date DATE DEFAULT CURRENT_DATE, delivery_date DATE, delivery_slot ENUM('08-11','11-14','14-17','17-20') NOT NULL, instructions TEXT DEFAULT NULL, create_ts DEFAULT CURRENT_TIMESTAMP | idx_customer (customer_id), idx_status (status), idx_code (code), idx_delivery_date (delivery_date) |
| **order_items** | Order items (line items). | id, order_id, product_id, quantity, unit_price, discount, create_ts | id (BIGINT) | order_id → orders(id), product_id → products(id) | – | id NOT NULL, order_id NOT NULL, product_id NOT NULL, quantity INT UNSIGNED NOT NULL, unit_price DECIMAL(12,2) NOT NULL, discount DECIMAL(12,2) DEFAULT 0.00 | fk_order, fk_product, idx_order (order_id), idx_product (product_id) |
| **order_category_summaries** | Denormalized category totals per order. | id, order_id, category_id, subtotal, discount, delivery_fee, tax, create_ts | id (BIGINT) | order_id → orders(id), category_id → categories(id) | order_id + category_id UNIQUE | id NOT NULL, order_id NOT NULL, category_id NOT NULL, subtotal DECIMAL(12,2) DEFAULT 0.00, discount DECIMAL(12,2) DEFAULT 0.00, delivery_fee DECIMAL(12,2) DEFAULT 0.00, tax DECIMAL(12,2) DEFAULT 0.00 | fk_order, fk_category, idx_order (order_id), idx_category (category_id) |
| **invoices** | Invoice records. | id, order_id, invoice_number, customer_id, create_ts, pdf_path | id (BIGINT) | order_id → orders(id) UNIQUE, customer_id → customers(id) | invoice_number UNIQUE | id NOT NULL, order_id NOT NULL UNIQUE, invoice_number NOT NULL UNIQUE, customer_id NOT NULL, create_ts DEFAULT CURRENT_TIMESTAMP, pdf_path VARCHAR(255) DEFAULT NULL | fk_order, idx_invoice_number (invoice_number) |
| **order_cancellations** | Cancellation records. | id, order_id, reason_code, notes, responsible_user, create_ts, stock_restored | id (BIGINT) | order_id → orders(id) UNIQUE | – | id NOT NULL, order_id NOT NULL UNIQUE, reason_code ENUM('CHANGED_MIND','WRONG_PRODUCTS','WRONG_ADDRESS','WRONG_SCHEDULE','DUPLICATE_ORDER','UNAVAILABLE','FINANCIAL_REASON','STOCK_ISSUE','DELIVERY_ISSUE','OTHER') NOT NULL, create_ts DEFAULT CURRENT_TIMESTAMP | idx_order (order_id) |
| **order_status_history** | Status change audit log. | id, order_id, from_status, to_status, changed_by, create_ts | id (BIGINT) | order_id → orders(id) | – | id NOT NULL, order_id NOT NULL, from_status ENUM('CONFIRMED','PROCESSING','PACKED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED') NOT NULL, to_status ENUM('CONFIRMED','PROCESSING','PACKED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED') NOT NULL, changed_by VARCHAR(100) NOT NULL | fk_order, idx_status_change (from_status, to_status) |
| **payments** | Payment records (COD only). | id, order_id, amount, paid_at, paid_by, status | id (BIGINT) | order_id → orders(id) UNIQUE | – | id NOT NULL, order_id NOT NULL UNIQUE, amount DECIMAL(12,2) NOT NULL, status ENUM('UNPAID','PAID','CANCELLED') DEFAULT 'UNPAID' NOT NULL, paid_at DATETIME DEFAULT NULL, paid_by VARCHAR(100) DEFAULT NULL | idx_order (order_id) |

### Key Design Decisions

- **Primary keys:** `BIGINT` generated by `AUTO_INCREMENT` (database-generated identifiers). Do NOT use `MAX(id) + 1` – this is neither safe nor concurrent-friendly. Use MariaDB's built-in auto-increment.
- **Immutable product, order, and invoice codes:** Generated using **category prefix + database sequence**. Example: `VEG0001`, `FRT0002`. The sequence is managed by the database; the application reads the current max sequence for the prefix and increments. A trigger or application-level DAO method ensures uniqueness.
- **Decimal precision:** `DECIMAL(12,2)` for unit prices. Order totals and payment amounts use `DECIMAL(12,2)` – matching the confirmed payable amount precision. Larger precision (e.g., `DECIMAL(15,2)`) available if needed.
- **Email fields:** `VARCHAR(254)` per RFC 5321 maximum length. Historical email snapshots stored separately if needed.
- **Separate contact snapshots:** `default_delivery_address` in `customers` table; order-specific address and contact stored as snapshots in `orders` (instructions field, or optional columns if needed).
- **Snake_case:** All table and column names in snake_case.
- **Historical preservation:** `create_ts` on all tables. `order_category_summaries` denormalizes category totals at order time. `order_status_history` and `stock_movements` audit all changes. Products use **soft deletion** (status/flag, not physical DELETE).
- **No unnecessary dashboard tables:** Dashboard calculations use existing operational tables (`orders`, `order_items`, `products`, `customers`).
- **One cart per customer:** `carts.customer_id UNIQUE` enforces one active cart per customer.
- **One invoice per order:** `invoices.order_id UNIQUE` enforces one invoice per order.
- **One cancellation record per order:** `order_cancellations.order_id UNIQUE` enforces one cancellation record per order.
- **At most one successful payment per order:** `payments.order_id UNIQUE` and `payments.status = 'PAID'` ensures only one successful payment.
- **Prevent negative inventory:** `CHECK (stock_quantity >= 0)` + application validation before deduction.
- **Soft deletion for products:** `stock_status ENUM` with `'IN_STOCK'`, `'LOW_STOCK'`, `'OUT_OF_STOCK'`. Products marked inactive (soft-deleted) still appear in history but are hidden from customer/guest catalogues.
- **Triggers for audit:** Consider MariaDB triggers on `orders`, `order_items`, `products` to automatically record `stock_movements`, `order_status_history`, and `order_cancellations` – but application-level handling is also acceptable for coursework scope.

### MariaDB-Compatible Code for Immutable Code Generation

```sql
-- Example: Generate product code VEG0001
-- Method: Application reads max existing code for prefix, increments numeric portion.

-- Step 1: Get current max numeric portion for VEG prefix
SELECT CAST(SUBSTRING(MAX(code), 4) AS UNSIGNED) AS max_num
FROM products
WHERE code LIKE 'VEG%';

-- Step 2: Increment and format
SET @new_num = IFNULL(max_num, 0) + 1;
SET @new_code = CONCAT('VEG', LPAD(@new_num, 6, '0')); -- VEG000001

-- Step 3: Insert with check
INSERT INTO products (code, ...) VALUES (@new_code, ...)
ON DUPLICATE KEY UPDATE code = @new_code; -- Rare race condition handled by unique constraint
```

### Preventing Duplicate Checkout Tokens

- Generate a UUID per checkout session; store in `orders.checkout_token UNIQUE`.
- Validate token before order confirmation; reject if already used.
- Use database `UNIQUE` constraint on `checkout_token` column.

### Enforcing Constraints

- **One cart per customer:** `UNIQUE (customer_id)` on `carts` table.
- **One invoice per order:** `UNIQUE (order_id)` on `invoices` table.
- **One cancellation per order:** `UNIQUE (order_id)` on `order_cancellations` table.
- **One successful payment per order:** `UNIQUE (order_id)` on `payments` table with `status = 'PAID'`.
- **Prevent negative inventory:** `CHECK (stock_quantity >= 0)` + application validation before deduction.

---

## 8. Database Relationships

| Relationship | Cardinality | Description |
|---|---|---|
| **User → Customer** | 1:1 (one user can have one customer profile) | `users.id → customers.user_id` (UNIQUE). Customer is optional if user exists without full profile, but typically 1:1. |
| **Category → Product** | 1:N (one category has many products) | `categories.id → products.category_id`. Products belong to exactly one category. |
| **Customer → Cart** | 1:1 (one customer has one cart) | `customers.id → carts.customer_id UNIQUE`. Enforced by DB constraint. |
| **Cart → CartItem** | 1:N (one cart has many items) | `carts.id → cart_items.cart_id`. Items can be removed/replaced. |
| **Customer → Order** | 1:N (one customer has many orders) | `customers.id → orders.customer_id`. Historical orders preserved. |
| **Order → OrderItem** | 1:N (one order has many items) | `orders.id → order_items.order_id`. Items cannot exist without order. |
| **Order → OrderCategorySummary** | 1:1 (one order has one category summary) | `orders.id → order_category_summaries.order_id UNIQUE`. Denormalized totals. |
| **Order → Invoice** | 1:1 (one order has one invoice) | `orders.id → invoices.order_id UNIQUE`. Generated after successful commit. |
| **Order → Payment** | 1:1 (one order has one payment) | `orders.id → payments.order_id UNIQUE`. COD: payment confirmed at delivery. |
| **Order → OrderCancellation** | 1:1 (one order has at most one cancellation) | `orders.id → order_cancellations.order_id UNIQUE`. Null if not cancelled. |
| **Order → OrderStatusHistory** | 1:N (one order has many status changes) | `orders.id → order_status_history.order_id`. Audit trail of all status transitions. |
| **Product → StockMovement** | 1:N (one product has many stock movements) | `products.id → stock_movements.product_id`. Full audit trail. |
| **DeliveryTimeSlot → Order** | N:M (many orders per slot, one slot used by many orders) | Junction table or simple reference; orders reference the slot they booked. |

### Preliminary Mermaid ER Diagram

```mermaid
erDiagram
    users ||--|| customers : has
    categories ||--|| products : has
    customers ||--|| orders : places
    customers ||--|| carts : owns
    carts ||--|| cart_items : contains
    products ||--|| order_items : contains
    products ||--|| stock_movements : triggers
    orders ||--|| order_items : contains
    orders ||--|| order_category_summaries : summarizes
    orders ||--|| invoices : generates
    orders ||--|| payments : pays
    orders ||--|| order_cancellations : cancels
    orders ||--|| order_status_history : history
    categories ||--|| products : categorizes
    orders ||--|| delivery_time_slots : books
    
    users {
        BIGINT id PK
        VARCHAR username
        VARCHAR password_hash
        ENUM role
        TIMESTAMP create_ts
    }
    categories {
        BIGINT id PK
        VARCHAR prefix
        VARCHAR name
        DECIMAL delivery_fee
        DECIMAL minimum_order
        DECIMAL discount_rate
        DECIMAL tax_rate
        TIMESTAMP create_ts
    }
    products {
        BIGINT id PK
        BIGINT category_id FK
        VARCHAR code UNIQUE
        VARCHAR name
        DECIMAL unit_price
        INT UNSIGNED stock_quantity
        ENUM stock_status
        TEXT description
        TIMESTAMP create_ts, update_ts
    }
    customers {
        BIGINT id PK
        BIGINT user_id FK UNIQUE
        VARCHAR NIC UNIQUE
        VARCHAR mobile
        TEXT default_delivery_address
        TIMESTAMP create_ts
    }
    orders {
        BIGINT id PK
        BIGINT customer_id FK
        ENUM status
        ENUM payment_status
        VARCHAR code UNIQUE
        DECIMAL total_product_value
        DECIMAL total_discount
        DECIMAL total_delivery_fee
        DECIMAL total_tax
        DECIMAL final_payable
        DATE order_date
        DATE delivery_date
        ENUM delivery_slot
        TEXT instructions
        TIMESTAMP create_ts
    }
    order_items {
        BIGINT id PK
        BIGINT order_id FK
        BIGINT product_id FK
        INT UNSIGNED quantity
        DECIMAL unit_price
        DECIMAL discount
    }
```

---

## 9. Transaction Design

### Customer Registration

- **Transaction boundary:** Single JDBC connection, no auto-commit during operation.
- **Steps:** 
  1. Validate NIC/email uniqueness (Repository checks DB).
  2. Hash password with BCrypt (work factor 12).
  3. Create `users` row, `customers` row (linked via `user_id`).
  4. Commit. Roll back on any failure.

### Product Creation

- **Transaction boundary:** Single JDBC connection.
- **Steps:**
  1. Validate category existence and financial rules.
  2. Generate product code (prefix + sequence, check uniqueness).
  3. Insert into `categories` if new, then insert `products` with soft-deletion flag.
  4. Commit. Roll back on failure.

### Inventory Adjustment

- **Transaction boundary:** Single JDBC connection; lock product row for update.
- **Steps:**
  1. `SELECT ... FOR UPDATE` on `products` row (lock in consistent ID order to reduce deadlock risk).
  2. Validate new quantity is non-negative.
  3. Update `stock_quantity` and `stock_status`.
  4. Insert `stock_movements` row (type, quantity, previous, new, user, timestamp).
  5. Commit. Roll back if any step fails.

### Order Confirmation

- **Transaction boundary:** Single JDBC connection; multiple Repository methods participate in same transaction.
- **Steps:**
  1. Validate customer ownership of cart.
  2. Validate cart and checkout token (unique, not used before).
  3. `LOCK` relevant records (`products` FOR UPDATE, `orders` if exists).
  4. Revalidate current prices, category rules, and stock.
  5. Validate delivery date and slot (not past, not same-day, within 14-day window).
  6. Calculate billing via `BillingService` (BigDecimal, category discounts, tax).
  7. Save `orders` row (status CONFIRMED, code, billing snapshots).
  8. Deduct stock from `products` (UPDATE + `stock_movements` INSERT).
  9. Record `order_category_summaries` INSERT (category subtotals, discounts, fees, tax).
  10. Create `invoices` INSERT (order_id UNIQUE, invoice_number, customer snapshots).
  11. Clear `cart_items` DELETE (cart preserved but empty).
  12. Commit atomically.
  13. **Roll back all changes** on any failure.

### Cancellation

- **Transaction boundary:** Single JDBC connection; lock order and products in consistent ID order.
- **Steps:**
  1. `LOCK` order row FOR UPDATE.
  2. Validate cancellation eligibility (status CONFIRMED/PROCESSING/PACKED only).
  3. Lock products in consistent ID order (`products` FOR UPDATE ordered by id).
  4. Restore full ordered quantities exactly once (`products.stock_quantity += order_item.quantity`).
  5. Insert `stock_movements` rows (type ORDER_CANCELLATION, quantities restored).
  6. Record `order_cancellations` INSERT (reason_code, notes, user, timestamp).
  7. Update `orders` status → CANCELLED, `payment_status` → CANCELLED.
  8. Insert `order_status_history` rows (from → to, user, timestamp).
  9. Commit atomically.
  10. **Roll back** if eligibility check fails or stock restore cannot be exactly once.

### Delivery Completion (COD Payment)

- **Transaction boundary:** Single JDBC connection.
- **Steps:**
  1. Validate current order status (must be OUT_FOR_DELIVERY or eligible state).
  2. Validate full COD payment confirmed (no partial payments).
  3. Insert `payments` row (amount = order final_payable, status PAID, paid_at = NOW, paid_by = delivery user).
  4. Update `orders` status → DELIVERED.
  5. Insert `order_status_history` row (from → DELIVERED).
  6. Commit atomically.
  11. **Roll back** if status validation fails or payment already recorded.

---

## 10. Security Design

### BCrypt Password Hashing

- **Work factor:** 12 (`BCrypt.hashpw(password, BCrypt.gensalt(12))`).
- **Minimum password length:** 8 characters.
- **Character requirements:** At least one uppercase, one lowercase, one numeric, one special character.
- **Input limit:** Reject passwords whose UTF-8 byte length exceeds 72 (BCrypt limit).
- **Never store plaintext passwords:** Always store `password_hash` column value.
- **Never store password confirmation values.**

### PreparedStatement

- **All SQL queries** use `PreparedStatement` with `?` placeholders.
- **Never concatenate** user input into SQL strings (prevents SQL injection).
- Example: `SELECT * FROM users WHERE username = ? AND password_hash = ?`.

### Least-Privilege Database User

- **Application account:** Created specifically for FreshMart, e.g., `freshmart_user`@`localhost`.
- **Permissions:** SELECT, INSERT, UPDATE on designated tables only. No ALTER, DROP, CREATE DATABASE, or GRANT privileges.
- **Root account:** Never used for normal application operations.
- **Credential storage:** External local configuration (`.env` file, system environment variables), **excluded from Git** via `.gitignore`.

### Role-Based Authorization

- **Enforced in Service layer:** never rely on hidden UI buttons for security.
- **Administrator:** Can manage products, users, orders, inventory.
- **Customer:** Can access only own profiles, carts, orders, invoices.
- **Guest:** Cannot place orders; cannot access protected data; limited product browsing.

### Customer Data Ownership

- Customers can access only their own records (NIC, email, phone, address, orders, invoices).
- Ownership verified via `customer_id` FK linking orders/invoices to customers.
- Administrative operations impersonate or require explicit authorization.

### Session Clearing

- After logout, clear in-memory session attributes.
- Invalidate any session tokens.
- Do not persist credentials beyond the session.

### Synthetic Test Data

- All test data uses synthetic records (e.g., test NIC: `12345678V`, test email: `test@example.com`).
- Real customer information never committed to Git or used in demonstrations.

### Secure Logging

- Logging statements do not include passwords, NIC numbers, or full credit-like details.
- Log levels configured (INFO for operational, ERROR for failures).
- Log files stored outside Git.

### Limitations of Direct Desktop-to-Database Connectivity

- The desktop application connects directly to a local MariaDB instance (XAMPP).
- **No network security perimeter** like a web application with an application server.
- **Credentials are stored locally** and must be protected via `.env` exclusion from Git.
- **Physical access** to the machine could expose database credentials.
- **Recommendation:** Use a dedicated least-privilege database user; never use root; keep `.env` and credential files out of source control.

---

## 11. GUI Architecture

### Interface Design

- **One main `JFrame`** (`K2639217_Main` or a container switching frames).
- **CardLayout** as the layout manager for the content panel; each card represents a screen (login, product catalogue, cart, order confirmation, dashboard).
- **Role-specific navigation:** Depending on login role (ADMIN/CUSTOMER/GUEST), different cards/menus are shown.
- **Reusable forms and panels:** Login form, product form, order form, profile update form, search form.
- **JTable** for administrative records (product list, order list, inventory report).
- **SwingWorker** for all database operations (never block the EDT).
- **EDT (Event Dispatch Thread):** UI updates (`revalidate()`, `repaint()`, field updates) performed only on EDT, typically via `SwingUtilities.invokeLater()` or `SwingWorker.done()`.
- **FlatLaf Light:** UI themes consistent with FreshMart visual identity.
- **FreshMart green and white theme:** Primary color `#16804B`, white `#FFFFFF`, secondary backgrounds `#F3F4F6`, text `#1F2937`, error `#DC2626`, warning `#D97706`.

### GUI Navigation Flow

1. **Login/Role Selection Screen** → based on role, navigate to:
2. **Customer Screen:** Product catalogue → Cart → Order Confirmation → Order History → Invoices
3. **Administrator Screen:** Product Management → Inventory → Orders → Dashboard → Reports
4. **Guest Screen:** Product catalogue → Temporary Cart → Login/Register

### Form Reusability

- Login form reused for admin and customer authentication.
- Product form shared by admin (create/update) and potentially customer (view details).
- Order confirmation form includes delivery date/slot selection, optional instructions.
- Validation messages displayed near the relevant field; error summary at top of form if multiple errors.

---

## 12. Preliminary UML Design

### Mermaid Class Diagram (essential domain classes)

```mermaid
classDiagram
    K2639217_Main *-- K2639217_User : launches
    K2639217_User <|-- K2639217_Administrator : extends
    K2639217_User <|-- K2639217_Customer : extends
    
    K2639217_Category *-- K2639217_Product : contains
    K2639217_Product "1" --* K2639217_StockMovement : has
    K2639217_Product "1" --* K2639217_OrderItem : contains
    
    K2639217_Customer "1" --* K2639217_Order : places
    K2639217_Order "1" --* K2639217_OrderItem : includes
    K2639217_Order "1" --|K2639217_Payment : has
    K2639217_Order "1" --|K2639217_Invoice : generates
    K2639217_Order "1" --|K2639217_OrderCancellation : may_cancel
    K2639217_Order "1" ||--o{ K2639217_OrderStatusHistory : has
    
    K2639217_Cart "1" --* K2639217_CartItem : contains
    K2639217_Customer "1" --|K2639217_Cart : owns
    
    K2639217_BillingService ..> K2639217_Product : uses rates from
    K2639217_BillingService ..> K2639217_Category : uses rates from
    
    class K2639217_Main {
        <<application entry point>>
    }
    class K2639217_User {
        <<abstract>>
        String nic
        String email
        String fullName
        String contactNumber
        Role role
    }
    class K2639217_Administrator {
        <<extends K2639217_User>>
    }
    class K2639217_Customer {
        <<extends K2639217_User>>
        String defaultDeliveryAddress
    }
    class K2639217_Category {
        String prefix
        String name
        BigDecimal deliveryFee
        BigDecimal minimumOrder
        BigDecimal discountRate
        BigDecimal taxRate
    }
    class K2639217_Product {
        String code
        String name
        BigDecimal unitPrice
        Integer stockQuantity
        ENUM stockStatus
        String description
    }
    class K2639217_Order {
        String code
        ENUM status
        ENUM paymentStatus
        BigDecimal finalPayable
    }
    class K2639217_OrderItem {
        K2639217_Product product
        Integer quantity
        BigDecimal unitPriceAtPurchase
    }
    class K2639217_Cart {
        Boolean isGuest
        List~K2639217_CartItem~ items
    }
    class K2639217_CartItem {
        K2639217_Product product
        Integer quantity
    }
    class K2639217_Invoice {
        String number
        K2639217_Order order
        BigDecimal finalAmount
    }
    class K2639217_Payment {
        ENUM status
        BigDecimal amount
        LocalDateTime paidAt
    }
    class K2639217_OrderStatus {
        ENUM value
    }
    class K2639217_OrderCancellation {
        String reasonCode
        String notes
    }
    class K2639217_BillingService {
        calculateFinalPayable()
    }
    class K2639217_AuthService {
        login()
        logout()
    }
    
    note for K2639217_User : abstract base class; Administrator and Customer inherit
    note for K2639217_OrderStatus : enum-based state machine
    note for all classes : all Java class names start with K2639217_
```

---

## 13. Unresolved Decisions

- Lecturer clarification of mixed-category billing assumptions.
- MariaDB-specific SQL compatibility.
- Exact late delivery timing rules.
- Allow processing and packing of overdue orders as a proposed policy, subject to approval.
- Failed delivery, returns and refunds are excluded.
- Final schema and class catalogue require student review.

Do not silently resolve conflicting requirements.

---

## 14. Implementation Sequence

Recommend the minimum practical development sequence:

1. Git baseline and build verification.
2. Database connection configuration.
3. Domain models and database schema.
4. Authentication and customer accounts.
5. Products and categories.
6. Inventory.
7. Product browsing and search.
8. Shopping cart.
9. Billing service.
10. Delivery order transaction.
11. Invoice generation.
12. Order history and cancellation.
13. Order status and COD payment.
14. GUI integration.
15. Mandatory regression testing.

Complete P0 and essential P1 functionality before optional enhancements.

---

## 15. Scope and Academic Constraints

- Mandatory assignment functionality takes priority.
- Quality targets must be realistic for a university coursework project.
- Optional enhancements must not delay mandatory functionality.
- Document actual system limitations.
- Maintain academic integrity.
- The student must understand and perform their own assessed work.
- Do not fabricate development evidence.

Do not include this section in any future final academic submission without review.

---