# FreshMart Grocery Delivery System – Test Plan

**Student:** K2639217  
**Module:** CI6115 Programming III  
**Assessment:** Coursework 2  
**Version:** 1.0.0  

---

## Testing Objectives

Verify mandatory assignment requirements and essential supporting functionality.

Use:

- JUnit 5.
- Manual GUI testing.
- Database integration testing.
- Regression testing.
- JaCoCo coverage measurement.

---

## Test Case Format

Each test case should contain:

- Test Case ID.
- Module.
- Requirement or business rule reference.
- Test objective.
- Preconditions.
- Test data.
- Test steps.
- Expected result.
- Actual result.
- Status.
- Evidence reference.

Initially set Actual Result to NOT EXECUTED.

Initially set Status to NOT EXECUTED.

---

## Required Test Coverage

### Authentication and Authorization

- Valid administrator login.
- Valid customer login.
- Invalid credentials.
- Duplicate customer registration.
- Invalid email.
- Invalid NIC.
- Invalid mobile number.
- Invalid password.
- Unauthorized administrative access.
- Customer data ownership.
- Logout and session clearing.

### Product and Category Management

- Valid product creation.
- Product update.
- Product removal.
- Product restoration.
- Duplicate product name.
- Unique product code generation.
- Invalid unit price.
- Invalid stock quantity.
- Category browsing.

### Inventory

- Zero stock.
- Stock quantity 1.
- Stock quantity equal to low-stock threshold.
- Stock quantity above low-stock threshold.
- Valid stock increase.
- Valid stock decrease.
- Invalid negative stock.
- Restrictive manual override.
- Stock movement recording.

### Browsing and Shopping Cart

- Product name search.
- Product ID search.
- Case-insensitive search.
- Category filtering.
- Empty search result.
- Valid cart addition.
- Invalid cart quantity.
- Insufficient stock.
- Unavailable product rejection.
- Cart preservation after failed checkout.

### Billing

Test minimum order values for all four categories.

For each category, test:

- Below minimum.
- Exactly minimum.
- Above minimum.

Test discount eligibility:

- LKR 9999.99: no discount.
- LKR 10000.00: no discount.
- LKR 10000.01: eligible for category-specific discount.

Use otherwise valid orders for these boundary tests.

Test the four reference billing examples in BUSINESS_RULES.md.

Expected mixed-category result:

- Product total: 10500.00.
- Discount: 675.00.
- Delivery fees: 1050.00.
- Tax: 629.25.
- Final payable: 11504.25.

Mark mixed-category minimum, delivery fee and taxable subtotal assumptions as provisional pending lecturer clarification.

### Delivery Orders

- Valid future delivery.
- Same-day delivery rejection.
- Past-date delivery rejection.
- Maximum permitted delivery date.
- Delivery date beyond permitted range.
- Missing delivery slot.
- Empty order.
- Low-stock product rejection.
- Out-of-stock product rejection.
- Insufficient stock rejection.
- Successful order confirmation.
- Stock deduction.
- Duplicate checkout prevention.
- Transaction rollback.

### Invoice

- Unique invoice generation.
- Correct customer details.
- Correct product details.
- Correct billing breakdown.
- Historical price preservation.
- Unauthorized invoice access.
- Cancelled invoice display.
- PDF generation failure handling.

### Cancellation

- Cancel CONFIRMED order.
- Cancel PROCESSING order.
- Cancel PACKED order.
- Reject OUT_FOR_DELIVERY cancellation.
- Reject DELIVERED cancellation.
- Reject duplicate cancellation.
- Restore stock exactly once.
- Preserve historical invoice values.
- Cancellation transaction rollback.

### Order Status and Payment

- Valid sequential transitions.
- Invalid skipped transitions.
- Invalid backward transitions.
- Terminal status protection.
- Early dispatch rejection.
- Full COD payment.
- Invalid payment amount.
- Duplicate payment prevention.
- Atomic delivery and payment confirmation.

### GUI and Non-Functional Testing

- Application launch.
- Role-specific navigation.
- Required field validation.
- Error messages.
- Keyboard navigation.
- Minimum supported screen resolution.
- Database connection failure.
- Responsive UI during database operations.
- Performance measurements where practical.

---

## Testing Priorities

P0:
- Mandatory assignment functionality.
- Billing accuracy.
- Stock consistency.
- Order confirmation.
- Cancellation.
- Invoice correctness.

P1:
- Authentication.
- Authorization.
- Essential validation.
- Transaction integrity.

P2:
- Optional enhancements.
- Extensive performance and scalability testing.
- Advanced UI features.

Do not claim that tests have been executed.

Use synthetic data only.

---

## Test Case Table (Template)

| Test Case ID | Module | Requirement Reference | Test Objective | Preconditions | Test Data | Test Steps | Expected Result | Actual Result | Status | Evidence Reference |
|---|---|---|---|---|---|---|---|---|---|---|
| TC01 | Authentication | M01 – Auth | Valid administrator login | System running, DB accessible | Admin credentials (preconfigured) | Launch app, enter admin credentials, click login | Login succeeds, redirected to admin dashboard | NOT EXECUTED |  |
| TC02 | Authentication | M01 – Auth | Valid customer login | System running, DB accessible | Customer credentials | Launch app, enter customer credentials, click login | Login succeeds, redirected to customer dashboard | NOT EXECUTED |  |

---

## Test Coverage Summary

| Category | Test Cases Planned | Priority | Status |
|---|---|---|---|
| Authentication and Authorization | ~15 | P0 | NOT EXECUTED |
| Product and Category Management | ~12 | P0 | NOT EXECUTED |
| Inventory | ~12 | P0 | NOT EXECUTED |
| Browsing and Shopping Cart | ~12 | P0 | NOT EXECUTED |
| Billing | ~20 | P0 | NOT EXECUTED |
| Delivery Orders | ~15 | P0 | NOT EXECUTED |
| Invoice | ~10 | P0 | NOT EXECUTED |
| Cancellation | ~10 | P0 | NOT EXECUTED |
| Order Status and Payment | ~12 | P0 | NOT EXECUTED |
| GUI and Non-Functional | ~12 | P1 | NOT EXECUTED |
| **Total** | **128** | | **ALL NOT EXECUTED** |
