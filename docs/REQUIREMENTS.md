# FreshMart Grocery Delivery System – Functional Requirements Baseline

**Student:** K2639217  
**Module:** CI6115 Programming III  
**Assessment:** Coursework 2  
**Version:** 1.0.0  

> **Important:** This document is an internal development reference only. It does not represent the final academic report. The confirmed planning catalogue contains 612 functional requirements across 13 application modules. This baseline condenses the key development priorities. Do not invent additional requirements or claim that this document contains all 612 individual requirement entries.

---

## Requirements Status

All requirements are planned unless actual implementation and testing evidence exists.

Do not mark requirements as completed based only on this document.

Detailed validation rules, architecture decisions and test cases will be supplied in subsequent milestones.

Business rules and policies subject to lecturer clarification are marked as provisional.

---

## M01 – Authentication

Priority: P1

- Single login screen.
- Administrator login using username and password.
- Customer login using email and password.
- Customer self-registration.
- Preconfigured administrator account.
- Continue as Guest.
- Automatic role detection and dashboard redirection.
- Password visibility toggle.
- Remember login identifier only.
- Required field validation.
- Email validation.
- Strong password validation.
- Password confirmation.
- Duplicate NIC and email prevention.
- BCrypt password hashing.
- Invalid credential error handling.
- In-memory session management.
- Role-based access control.
- Change password.
- Logout confirmation.
- Session clearing after logout.
- Guest access restrictions.
- Guest cart transfer after successful customer login.
- Database connection error handling.

---

## M02 – Customer Account Management

Priority: P0

- Customer registration.
- Automatically generated customer ID.
- Unique Sri Lankan NIC.
- Full name.
- Contact number.
- Delivery address.
- Unique email address.
- Password and confirmation validation.
- Support old and new NIC formats.
- Validate Sri Lankan mobile numbers.
- View own customer profile.
- Update personal information.
- Change email with password confirmation.
- Change NIC with password confirmation.
- Change password.
- View customer ID and registration date.
- Confirm or cancel profile updates.
- Persist customer information in MariaDB.
- Restrict customers to their own information.
- Preserve historical customer details in confirmed orders.
- Use a single default delivery address.
- Handle validation and database errors.

---

## M03 – Product Management

Priority: P0

- Administrator product creation.
- Automatically generated unique product code.
- Product name.
- Product category.
- Unit price.
- Stock quantity.
- Effective stock status.
- Unit of measurement.
- Optional product description.
- View all products.
- View individual product details.
- Update product information.
- Soft-delete products.
- Restore inactive products.
- Search by product name or product code.
- Filter by category and stock status.
- Sort products.
- Validate product information.
- Prevent duplicate product names within the same category.
- Use BigDecimal for prices.
- Confirm updates and removals.
- Preserve historical order product information.
- Restrict management operations to administrators.
- Hide inactive products from customers and guests.
- Use whole-number quantities.
- Maintain creation and update timestamps.

---

## M04 – Product Category Management

Priority: P0

Support four fixed product categories:

**Vegetables:**

- Prefix: VEG
- Delivery fee: LKR 300
- Minimum order: LKR 2000
- Discount: 5%
- Tax: 5%

**Fruits:**

- Prefix: FRT
- Delivery fee: LKR 350
- Minimum order: LKR 2500
- Discount: 5%
- Tax: 5%

**Dairy:**

- Prefix: DRY
- Delivery fee: LKR 400
- Minimum order: LKR 3000
- Discount: 8%
- Tax: 8%

**Household Essentials:**

- Prefix: HHE
- Delivery fee: LKR 500
- Minimum order: LKR 4000
- Discount: 10%
- Tax: 10%

Additional requirements:

- View categories and category rules.
- Administrator category rate management.
- Protect category identities.
- Validate category financial rules.
- Preserve historical category rules in confirmed orders.
- Use original assignment rates during assessment testing.
- Generate product codes using category prefixes and a global database sequence.
- Product codes must remain immutable and must never be reused.

---

## M05 – Inventory Management

Priority: P0

- View inventory by category.
- View stock quantities.
- Update stock quantities.
- Stock-in operations.
- Stock-out operations.
- Stock adjustments.
- Prevent negative stock.
- Individual low-stock thresholds.
- Default low-stock threshold of 10 units.
- Automatic stock status calculation.
- Restrictive administrator stock status overrides.
- Reset manual overrides.
- Mandatory reasons for manual stock changes.
- Stock movement history.
- Low-stock and out-of-stock alerts.
- Stock deduction during successful order confirmation.
- Stock restoration during eligible cancellation.
- Prevent duplicate stock restoration.
- Use JDBC transactions and row locking.
- Do not reserve stock in shopping carts.
- Administrator CSV stock history export as an enhancement.

Stock statuses:

- IN_STOCK
- LOW_STOCK
- OUT_OF_STOCK

Only IN_STOCK products may be ordered.

---

## M06 – Product Browsing and Searching

Priority: P0

- Customer and guest product catalogue.
- Browse all active products.
- Browse by category.
- Search by product name.
- Search by exact product code.
- Case-insensitive partial name searching.
- Combined category, stock status and price filters.
- Sort by name, price, stock quantity and creation date.
- Product details.
- Display unit price and stock availability.
- Disable ordering for unavailable products.
- Grid and table views.
- Pagination with 20 products per page.
- Manual refresh.
- Empty results and error handling.
- Linear search for partial names.
- HashMap lookup for exact product codes.
- Comparator-based sorting.
- Use SwingWorker for database operations.

---

## M07 – Shopping Cart

Priority: P1

- Add products to cart.
- View cart items.
- Update quantities.
- Remove items.
- Clear cart with confirmation.
- Merge duplicate product entries.
- Positive whole-number quantity validation.
- Validate current stock availability.
- Validate available stock quantity.
- Group items by category.
- Display billing estimates.
- Validate minimum order requirements before checkout.
- Temporary in-memory guest cart.
- Persistent customer cart in MariaDB.
- Transfer guest cart after successful customer login.
- Revalidate transferred products.
- Retain invalid items and block checkout until corrected.
- Revalidate current product prices.
- Require confirmation when prices or billing rules change.
- Require authentication before checkout.
- Preserve cart after failed order placement.
- Clear cart only after successful order confirmation.
- Do not reserve inventory for cart items.

---

## M08 – Delivery Order Management

Priority: P0

- Customer delivery order placement.
- Unique date-based order code with a global database sequence.
- At least one product per order.
- Validate all products are IN_STOCK.
- Validate sufficient stock quantities.
- Validate category minimum order values.
- Select delivery date.
- Select delivery time slot.
- Reject same-day and past-date delivery.
- Allow delivery from tomorrow through the next 14 days.
- Allow delivery on all days.
- Default delivery address and contact from customer profile.
- Allow delivery-specific address and contact changes.
- Optional delivery instructions.
- Order review before confirmation.
- Initial order status: CONFIRMED.
- Cash on Delivery only.
- Prevent duplicate order submissions.
- Preserve customer, product, category and billing snapshots.
- Atomically save order, deduct stock, record stock movements, generate invoice record and clear customer cart.
- Roll back all related changes if the transaction fails.

Delivery time slots:

- 08:00 to 11:00
- 11:00 to 14:00
- 14:00 to 17:00
- 17:00 to 20:00

---

## M09 – Billing and Calculation

Priority: P0

- Calculate item subtotal as unit price multiplied by quantity.
- Calculate category subtotals.
- Calculate total product value.
- Apply category-specific discounts only when total product value strictly exceeds LKR 10000.
- Apply discounts before tax.
- Calculate delivery fees.
- Calculate category-specific tax.
- Calculate final payable amount.
- Display detailed billing breakdown.
- Use BigDecimal and database DECIMAL columns.
- Use HALF_UP rounding to two decimal places.
- Round category discount and tax individually.
- Use a shared billing service.
- Use a justified Strategy Pattern for billing.
- Preserve confirmed financial values.

Provisional billing assumptions:

- Single and mixed-category orders.
- Minimum order validation separately for each selected category before discount.
- Delivery fee once per selected category.
- Tax on discounted category product subtotal only.

These assumptions remain subject to lecturer clarification. Do not present them as explicit assignment rules.

---

## M10 – Invoice Generation

Priority: P0

- Generate one invoice record per successful order.
- Unique date-based invoice number with global database sequence.
- Customer information.
- Product ID, name, category, unit price and quantity.
- Product subtotals.
- Category discount breakdown.
- Delivery fee.
- Tax breakdown.
- Final payable amount.
- Invoice date.
- Order reference.
- Invoice preview.
- Customer access to own invoices.
- Administrator access to all invoices.
- Generate A4 PDF invoices using Apache PDFBox.
- Print invoices.
- Preserve original invoice information.
- Display cancelled status for cancelled orders.
- Display zero amount due for cancelled unpaid orders.
- Never recalculate historical invoices using current prices.

---

## M11 – Order History and Cancellation

Priority: P0

- Customer access to own order history.
- Administrator access to all orders.
- View order details.
- Search by order code.
- Filter by date and status.
- Newest orders first.
- Pagination with 20 orders per page.
- View order invoices.
- Customer and administrator cancellation of eligible orders.
- Full-order cancellation only.
- Mandatory cancellation reason.
- Cancellation confirmation.
- Allow cancellation only from CONFIRMED, PROCESSING and PACKED.
- Prevent cancellation from OUT_FOR_DELIVERY, DELIVERED and CANCELLED.
- Restore ordered stock exactly once.
- Record stock restoration movements.
- Preserve historical order and invoice details.
- Prevent reactivation of cancelled orders.
- Use a single atomic JDBC transaction.
- Prevent unauthorized access.

---

## M12 – Order Status Management

Priority: P0/P1

Order statuses:

- CONFIRMED
- PROCESSING
- PACKED
- OUT_FOR_DELIVERY
- DELIVERED
- CANCELLED

Requirements:

- Initial status is CONFIRMED.
- Strict sequential delivery status transitions.
- Administrator-only delivery progress updates.
- No skipped or backward transitions.
- Cancellation through the existing cancellation service.
- DELIVERED and CANCELLED are terminal statuses.
- Record status history.
- Display customer order tracking timeline.
- Validate dispatch date.
- Do not dispatch before the scheduled delivery date.
- Record late delivery reasons where required.
- Cash on Delivery payment confirmation during delivery completion.
- Full payment amount only.
- One successful payment record per order.
- Payment statuses: UNPAID, PAID and CANCELLED.
- Atomically record payment and delivery completion.
- No additional stock deduction during status updates.
- Preserve original billing values.

---

## M13 – Dashboard

Priority: P2

**Administrator dashboard:**

- Total active products.
- Category counts.
- Customer counts.
- Order counts.
- Orders by status.
- Low-stock alerts.
- Out-of-stock alerts.
- Today's orders and deliveries.
- Overdue deliveries.
- Recent orders.
- Collected COD revenue.
- Outstanding unpaid orders.
- Recent inventory movements.
- Order status and revenue charts.
- Quick navigation.

**Customer dashboard:**

- Own active orders.
- Delivered and cancelled orders.
- Upcoming delivery.
- Latest order status.
- Shopping cart summary.
- Recent orders and invoices.
- Paid spending.
- Outstanding amount.
- Realized savings.
- Product categories.
- Quick navigation.

**Guest dashboard:**

- Welcome information.
- Public product categories.
- Recent active products.
- Product browsing and searching.
- Temporary shopping cart.
- Login and registration options.
- No protected customer or administrative data.

Use existing database tables for dashboard calculations. Do not create unnecessary dashboard tables.

---

## Implementation Priority

P0: Mandatory assignment functionality.
P1: Essential supporting functionality.
P2: Recommended enhancements.
P3: UI refinements.

Complete and verify mandatory functionality before optional enhancements.

---

## Strict Task Restrictions

- Create docs/REQUIREMENTS.md only.
- Preserve AGENTS.md and all existing files.
- Do not implement Java classes.
- Do not modify pom.xml.
- Do not execute SQL.
- Do not connect to any database.
- Do not initialize Git.
- Do not commit or push.
- Do not install dependencies.
- Do not delete temporary files.
- Do not invent missing requirements.

---

## Document Control

- **Created:** As specified for OC04.2 task
- **Location:** `docs/REQUIREMENTS.md`
- **Modules Covered:** M01–M13 (all 13 confirmed application modules)
- **Requirement Count:** Condensed baseline; full planning catalogue contains 612 entries
- **AGENTS.md Consistency:** Fully consistent with AGENTS.md sections 1–15
- **Provisional Markers:** Requirements marked as provisional where lecturer clarification is noted (sections 8, 9 provisional assumptions; all statuses "planned" until implementation evidence exists)
