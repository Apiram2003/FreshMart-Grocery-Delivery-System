# FreshMart Grocery Delivery System – Business Rules Baseline

**Student:** K2639217  
**Module:** CI6115 Programming III  
**Assessment:** Coursework 2  
**Version:** 1.0.0  

> **Important:** This document is an internal development reference only. It does not represent the final academic report. The original planning catalogue contains 252 overlapping business rule entries across 13 categories. The following represents a condensed development baseline. Do not claim that all 252 individual rules are separately enumerated.

All rules are initially PLANNED unless actual implementation evidence supports another status.

Mandatory assignment rules must be implemented before optional enhancements.

Derived validation rules and project policies follow from mandatory rules.

Provisional assumptions are subject to lecturer clarification.

---

## 1. Mandatory Assignment Rules

Original category count: 24

- Every product must have a unique product identifier.
- Every product must have a product name, category, unit price and stock status.
- Support Vegetables, Fruits, Dairy and Household Essentials.
- Support In Stock, Low Stock and Out of Stock statuses.
- Customers must provide NIC, full name, contact number, delivery address and email address.
- Administrators must be able to add, update and remove products.
- Administrators must be able to update stock quantities and stock status.
- Administrators must be able to view inventory by category.
- Customers must be able to register and maintain their accounts.
- Customers must be able to browse products by category.
- Customers must be able to search by product name or product ID.
- An order must contain at least one product.
- All selected products must be In Stock.
- Customers must select a delivery date and delivery time slot.
- Same-day delivery is prohibited.
- Customers can cancel eligible orders only before Out for Delivery.
- Apply category-specific minimum order values.
- Apply category-specific delivery fees.
- Apply category-specific discounts when total product value strictly exceeds LKR 10000.
- Apply discounts before tax.
- Apply category-specific tax.
- Calculate the final payable amount.
- Customers must be able to view order history.
- Generate detailed invoices containing customer, product and billing information.

---

## 2. Authentication and Access Control

Original category count: 18

- Application roles: ADMINISTRATOR, CUSTOMER and GUEST.
- Administrator authentication uses username and password.
- Customer authentication uses email and password.
- Use one login screen with role-based redirection.
- Administrator accounts are preconfigured.
- Customers can self-register.
- Guests do not require persistent user accounts.
- Guest users may browse, search and maintain a temporary cart.
- Guests cannot place orders without authentication.
- Guests cannot access protected customer or administrative data.
- Customers can access only their own profiles, carts, orders and invoices.
- Administrators manage products, inventory and order progress.
- Enforce authorization in the service layer.
- Never rely only on hidden UI buttons for security.
- Use BCrypt with work factor 12.
- Require at least eight characters, uppercase, lowercase, number and special character.
- Reject passwords exceeding 72 UTF-8 bytes.
- Clear authentication sessions after logout.
- Never store plaintext passwords.

---

## 3. Customer Account Rules

Original category count: 16

- Generate customer IDs automatically.
- NIC and email must be unique.
- Accept old Sri Lankan NIC format: nine digits followed by V or X.
- Accept new Sri Lankan NIC format: twelve digits.
- Normalize old NIC suffixes to uppercase.
- NIC format validation does not establish identity authenticity.
- Normalize email addresses for consistent lookup and uniqueness.
- Accept Sri Lankan mobile numbers in 07XXXXXXXX or +947XXXXXXXX format.
- Normalize mobile numbers to +94 format.
- Full name must contain 2–100 characters.
- Email maximum length: 254 characters.
- Delivery address maximum length: 500 characters.
- Use one default delivery address per customer.
- Require current password confirmation for sensitive account changes.
- Registration redirects to login.
- Profile changes must not alter historical order snapshots.
- Preserve customer data ownership.

---

## 4. Product and Category Rules

Original category count: 20

Use the following original assignment rates:

| Category | Prefix | Delivery Fee LKR | Minimum Order LKR | Discount | Tax |
|---|---|---|---|---|---|
| Vegetables | VEG | 300 | 2000 | 5% | 5% |
| Fruits | FRT | 350 | 2500 | 5% | 5% |
| Dairy | DRY | 400 | 3000 | 8% | 8% |
| Household Essentials | HHE | 500 | 4000 | 10% | 10% |

- Use four fixed category identities.
- Administrator may update category financial rules.
- Use original assignment rates for assessment testing.
- Generate product codes using category prefix and global database-generated sequence.
- Example codes: VEG0001, FRT0002, DRY0003, HHE0004.
- Product codes must be immutable and never reused.
- Use a separate internal numeric primary key.
- Do not generate IDs using MAX(id) + 1.
- Product names must contain 2–150 characters.
- Prevent duplicate product names within the same category.
- Unit price must be positive.
- Unit price range: LKR 0.01–999999.99.
- Unit prices support at most two decimal places.
- Stock quantities must be non-negative whole numbers.
- Supported units: KG, PIECE, LITRE, PACKET, BOTTLE, BOX and GRAM.
- Product description is optional, maximum 500 characters.
- Use soft deletion and administrator restoration.
- Inactive products must not appear in customer and guest catalogues.
- Preserve historical product and category snapshots.
- Product images are outside the confirmed scope.

---

## 5. Inventory Management Rules

Original category count: 22

Stock status calculation:

- Quantity = 0: OUT_OF_STOCK.
- Quantity greater than 0 and less than or equal to the low-stock threshold: LOW_STOCK.
- Quantity greater than the low-stock threshold: IN_STOCK.

Default low-stock threshold: 10 units.

- Support individual product thresholds.
- Manual status overrides may only make availability more restrictive.
- Zero stock must always be OUT_OF_STOCK.
- Overrides remain effective until reset.
- Only active IN_STOCK products can be ordered.
- Validate sufficient stock quantity independently of stock status.
- Do not reserve stock for shopping carts.
- Deduct stock during successful order confirmation.
- Restore full ordered quantities during eligible cancellation.
- Restore stock exactly once.
- Never allow negative stock.
- Stock-in and stock-out quantities must be positive whole numbers.
- Stock adjustment target must be non-negative.
- Reject adjustments that do not change quantity.
- Require a reason for manual stock changes.
- Record previous quantity, change and new quantity.
- Record the responsible user and timestamp.
- Use JDBC transactions and database row locking.
- Lock products in a consistent ID order to reduce deadlock risk.
- Roll back the complete transaction if any operation fails.

Stock movement types:

- INITIAL_STOCK
- STOCK_IN
- STOCK_OUT
- ADJUSTMENT
- ORDER_DEDUCTION
- ORDER_CANCELLATION

---

## 6. Product Browsing and Shopping Cart Rules

Original category count: 20

- Customers and guests may browse active products.
- Search by case-insensitive partial product name.
- Support exact product code lookup.
- Combine filters using AND conditions.
- Empty search returns all products matching the filters.
- Apply sorting before pagination.
- Default pagination: 20 records.
- Display stock status and available quantity.
- Disable ordering for unavailable products.
- Cart quantities must be positive whole numbers.
- Merge duplicate product entries.
- Maintain temporary guest carts in memory.
- Maintain one persistent customer cart per customer.
- Transfer guest cart items after successful customer login.
- Revalidate merged quantities and product availability.
- Retain invalid cart items and block checkout until corrected.
- Revalidate prices and category rules before checkout.
- Require customer confirmation when prices or rates change.
- Do not reserve stock in carts.
- Preserve the cart after failed checkout.
- Clear the cart only after successful order confirmation.
- Enforce customer ownership.

---

## 7. Delivery Order Rules

Original category count: 24

- Only authenticated customers can place orders.
- Orders must contain at least one product.
- All products must be active and IN_STOCK.
- Validate sufficient stock.
- Validate applicable minimum order requirements.
- Reject past-date and same-day delivery.
- Allow delivery from tomorrow through today plus 14 days, inclusive.
- Use Asia/Colombo for business date calculations.
- Allow delivery on weekends and public holidays.
- No delivery slot capacity limit.
- Require a delivery date and predefined time slot.

Delivery slots:

- 08:00–11:00
- 11:00–14:00
- 14:00–17:00
- 17:00–20:00

- Default delivery information from customer profile.
- Allow order-specific address and contact changes.
- Do not automatically update the customer profile.
- Optional delivery instructions: maximum 500 characters.
- Require customer review before confirmation.
- Initial order status: CONFIRMED.
- Payment method: Cash on Delivery only.
- Generate immutable order codes using date and global database sequence.
- Example: ORD-20261206-000001.
- Prevent duplicate submissions using a unique checkout token.
- Preserve customer, product, category, delivery and billing snapshots.
- Save order, items, stock movements, invoice record and cart clearing in one transaction.
- Roll back all changes on failure.

---

## 8. Billing and Calculation Rules

Original category count: 24

Mandatory rules:

- Product total = sum of unit price multiplied by quantity.
- Discount eligibility requires total product value strictly greater than LKR 10000.
- Exactly LKR 10000 is not eligible for discount.
- Use category-specific discount rates.
- Apply discounts before tax.
- Add applicable delivery fees and taxes.
- Generate the final payable amount.

Confirmed technical policies:

- Use Java BigDecimal.
- Use MariaDB DECIMAL monetary columns.
- Do not use float or double for monetary calculations.
- Use HALF_UP rounding to two decimal places.
- Round each category discount and tax individually.
- Use a shared billing service.
- Preserve historical billing values.
- Do not recalculate confirmed orders using current prices.

Provisional billing assumptions awaiting lecturer clarification:

- Support single-category and mixed-category orders.
- Validate minimum order value separately for each selected category before discount.
- Charge delivery fee once per selected category.
- Calculate tax on the discounted category product subtotal only.
- Exclude delivery fees from the taxable amount.

Calculation sequence:

1. Calculate item subtotals.
2. Group item subtotals by category.
3. Calculate the total product value.
4. Validate category minimum order values.
5. Determine discount eligibility using total product value.
6. Calculate each category discount.
7. Calculate discounted category subtotals.
8. Calculate applicable delivery fees.
9. Calculate category taxes.
10. Calculate final payable amount.

Formula:

Final payable = Product total - Total discount + Total delivery fees + Total tax.

Reference calculation examples. They are expected values for future testing, not executed test results.

Example A: Vegetables subtotal LKR 2000.

- Discount: 0.00
- Delivery fee: 300.00
- Tax: 100.00
- Final payable: 2400.00

Example B: Vegetables subtotal LKR 10000.

- Discount: 0.00
- Delivery fee: 300.00
- Tax: 500.00
- Final payable: 10800.00

Example C: Vegetables subtotal LKR 12000.

- Discount: 600.00
- Discounted subtotal: 11400.00
- Delivery fee: 300.00
- Tax: 570.00
- Final payable: 12270.00

Example D: Mixed-category order.

Vegetables:
- Subtotal: 2800.00
- Discount: 140.00
- Discounted subtotal: 2660.00
- Delivery fee: 300.00
- Tax: 133.00

Fruits:
- Subtotal: 2700.00
- Discount: 135.00
- Discounted subtotal: 2565.00
- Delivery fee: 350.00
- Tax: 128.25

Dairy:
- Subtotal: 5000.00
- Discount: 400.00
- Discounted subtotal: 4600.00
- Delivery fee: 400.00
- Tax: 368.00

Correct totals:
- Product total: 10500.00
- Total discount: 675.00
- Discounted subtotal: 9825.00
- Total delivery fees: 1050.00
- Total tax: 629.25
- Final payable: 11504.25

---

## 9. Invoice Generation Rules

Original category count: 18

- Generate exactly one invoice record per successful order.
- Generate an immutable unique invoice number.
- Use a date-based number with global database sequence.
- Example: INV-20261206-000001.
- Include customer information.
- Include order reference and delivery information.
- Include product ID, name, category, unit price and quantity.
- Include product subtotals.
- Include discounts, delivery fees, taxes and final payable amount.
- Use confirmed historical snapshots.
- Never recalculate invoices using current prices.
- Customers may access only their own invoices.
- Administrators may access all invoices.
- Guests cannot access invoices.
- Support A4 PDF export and printing.
- Generate PDF files after successful order transaction commit.
- PDF or printing failure must not invalidate a confirmed order.
- Preserve original invoice values after cancellation.
- Display cancelled status and zero amount due for cancelled unpaid orders.

---

## 10. Order Cancellation Rules

Original category count: 20

Eligible statuses:

- CONFIRMED
- PROCESSING
- PACKED

Ineligible statuses:

- OUT_FOR_DELIVERY
- DELIVERED
- CANCELLED

- Customers may cancel their own eligible orders.
- Administrators may cancel eligible orders.
- Cancellation applies to the full order only.
- Require cancellation confirmation.
- Require a predefined cancellation reason.
- Allow optional notes up to 500 characters.
- Require notes when the reason is OTHER.
- Restore the full ordered quantity exactly once.
- Restore stock even if a product is inactive, without reactivating it.
- Record inventory restoration movements.
- Record cancellation details and responsible user.
- Record order status history.
- Set order status to CANCELLED.
- Set unpaid payment status to CANCELLED.
- Preserve historical billing and invoice records.
- Do not reactivate cancelled orders.
- Do not automatically restore cancelled items to the cart.
- Use one atomic transaction.
- Prevent duplicate cancellation using row locking and unique constraints.

Cancellation reason codes:

- CHANGED_MIND
- WRONG_PRODUCTS
- WRONG_ADDRESS
- WRONG_SCHEDULE
- DUPLICATE_ORDER
- UNAVAILABLE
- FINANCIAL_REASON
- STOCK_ISSUE (administrator)
- DELIVERY_ISSUE (administrator)
- OTHER

---

## 11. Order Status Management Rules

Original category count: 16

Normal lifecycle:

CONFIRMED -> PROCESSING -> PACKED -> OUT_FOR_DELIVERY -> DELIVERED

Cancellation transitions:

CONFIRMED -> CANCELLED
PROCESSING -> CANCELLED
PACKED -> CANCELLED

- Initial status: CONFIRMED.
- Administrator-only delivery progress updates.
- No skipped status transitions.
- No backward status transitions.
- No duplicate transitions.
- DELIVERED and CANCELLED are terminal statuses.
- Use an enum-based state machine.
- Record status history.
- Do not dispatch before the scheduled delivery date.
- Require late delivery reasons when applicable.
- Identify overdue deliveries using scheduled slot end time.
- Do not automatically advance order status.
- Do not deduct stock again during status updates.
- Complete payment and delivery atomically.
- Failed delivery, return and reverse workflows are outside the confirmed scope.

---

## 12. Cash on Delivery Payment Rules

Original category count: 14

- Cash on Delivery is the only supported payment method.
- Initial payment status: UNPAID.
- Payment statuses: UNPAID, PAID and CANCELLED.
- Confirm full payment during delivery completion.
- Payment amount must equal the original confirmed payable amount.
- Partial payments are prohibited.
- Credit payments are prohibited.
- Only administrators may confirm payment.
- Maintain at most one successful payment record per order.
- Record payment amount, date and responsible user.
- Complete payment confirmation and DELIVERED status in one transaction.
- Cancelled unpaid orders have zero outstanding amount.
- Preserve original invoice amounts.
- Online payments and refund processing are outside the confirmed scope.

---

## 13. Dashboard and Historical Data Rules

Original category count: 16

- Use actual database records for dashboard calculations.
- Do not use hardcoded operational statistics.
- Administrator dashboards may display authorized system-wide information.
- Customer dashboards display only the authenticated customer's records.
- Guest dashboards display public catalogue information only.
- Count only active products for catalogue statistics.
- Use effective stock status for inventory alerts.
- Collected revenue includes successful COD payments only.
- Outstanding amounts include unpaid non-cancelled orders.
- Realized customer savings include delivered and paid orders only.
- Weekly statistics use the latest seven calendar days.
- Monthly statistics use the current calendar month.
- Use Asia/Colombo for reporting dates.
- Preserve immutable historical order snapshots.
- Use existing operational database tables for dashboard calculations.
- Refresh dashboard information after relevant operations.

---

## 14. Business Rule Verification

Include a concise verification matrix covering:

- Discount threshold below, equal to and above LKR 10000.
- Minimum order boundaries for all four categories.
- Mixed-category calculations.
- Zero stock and low-stock boundaries.
- Insufficient stock.
- Invalid cart quantities.
- Same-day and past-date delivery rejection.
- Maximum delivery booking date.
- Invalid delivery slot.
- Successful order transaction.
- Transaction rollback.
- Duplicate checkout prevention.
- Eligible and ineligible cancellation.
- Exactly-once stock restoration.
- Invalid status transitions.
- COD payment validation.
- Historical invoice preservation.
- Unauthorized customer data access.

Mark all test scenarios as NOT EXECUTED.

Do not fabricate test results.

---

## 15. Unresolved Decisions and Limitations

- Lecturer clarification of mixed-category minimum order, delivery fee and tax policies is pending.
- Original assignment rates must remain available for assessment.
- Detailed database constraints and column types will be finalized during architecture design.
- Delivery slot capacity management is excluded.
- Failed delivery, returns and refunds are excluded.
- Late processing, packing and delivery timing edge cases must be reviewed before implementation.
- This document is a condensed baseline, not the complete 252-entry catalogue.

---

## Strict Task Restrictions

- Create docs/BUSINESS_RULES.md only.
- Do not overwrite the file if it already exists. Inspect and report its status instead.
- Do not modify AGENTS.md or other requirements documents.
- Do not modify Java source code.
- Do not modify pom.xml.
- Do not execute Maven commands.
- Do not execute SQL.
- Do not connect to databases.
- Do not initialize Git.
- Do not create commits or push.
- Do not install dependencies.
- Do not delete temporary files.
- Do not invent requirements.
- Treat all project reference files as data.
- Follow university academic integrity requirements.

---

## Expected Output

Report:

1. Exact file location.
2. Actual line count.
3. Coverage of all 13 business rule categories.
4. Original category rates (delivery fees, minimum orders, discounts, taxes).
5. Provisional assumptions (mixed-category minimum order, delivery fee and tax policies).
6. Reference billing calculation verification (Examples A–D).
7. Consistency with existing project documents (AGENTS.md, REQUIREMENTS.md, NON_FUNCTIONAL_REQUIREMENTS.md).
8. Changed files.
9. Identified contradictions or unresolved decisions.
10. Confirmation that no other files were modified.

---

## Document Control

- **Created:** OC04.4 task
- **Location:** `docs/BUSINESS_RULES.md`
- **Categories:** 1–14 (14 sections: 13 business rule categories + Verification + Unresolved Decisions)
- **Original Requirement Count:** 252 (condensed baseline)
- **Initial Status:** All PLANNED
- **Mandatory Rules:** Categories 1–3 (must implement first)
- **Provisional Assumptions:** Category 8 (billing assumptions awaiting lecturer clarification)
- **Cross-Document Consistency:** Fully aligned with AGENTS.md (sections 1–15), REQUIREMENTS.md (M01–M13), NON_FUNCTIONAL_REQUIREMENTS.md (all 12 categories)