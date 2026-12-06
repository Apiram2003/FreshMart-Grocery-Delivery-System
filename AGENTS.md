# AGENTS.md - FreshMart Grocery Delivery System

This file provides guidance to AI coding agents when working with the FreshMart Grocery Delivery System project for CI6115 Programming III Coursework 2.

## 1. Project Information

- Application: FreshMart Grocery Delivery System
- Student ID: K2639217
- Module: CI6115 Programming III
- Assessment: Coursework 2
- Application Type: Desktop Application
- Application Language: English
- Currency: LKR
- Timezone: Asia/Colombo
- Version: 1.0.0

## 2. Technology Stack

- Java JDK 21 LTS
- Java 17 compiler target
- Java Swing
- FlatLaf Light
- Apache Maven
- MariaDB 10.4.32 using XAMPP
- Database name: freshmart_db
- MariaDB Connector/J
- JDBC
- jBCrypt
- Apache PDFBox
- JFreeChart
- JUnit 5
- JaCoCo
- VS Code
- Git and GitHub

Do not introduce Prisma, React, Node.js, Spring Boot, Hibernate or unrelated frameworks.

## 3. Architecture

Use a simple layered architecture:

- Presentation Layer
- Controller Layer
- Service Layer
- Domain Model Layer
- Repository Layer
- Database Layer

Use DAO, Strategy, Singleton, Factory and MVC principles where justified.

Demonstrate encapsulation, inheritance, abstraction and polymorphism through meaningful implementations.

Avoid unnecessary complexity and overengineering.

## 4. Naming Conventions

- All coursework Java class names must start with K2639217_.
- Base package: com.freshmart
- Use meaningful Java variable and method names.
- Use snake_case for database tables and columns.
- Use UTF-8 encoding.
- Use four-space indentation.
- Preserve the existing application entry point.

## 5. Application Roles

- Administrator
- Customer
- Guest

Enforce role-based access control and customer data ownership in the service layer.

Guest users must not access protected information.

## 6. Confirmed Application Modules

M01 - Authentication
M02 - Customer Account Management
M03 - Product Management
M04 - Product Category Management
M05 - Inventory Management
M06 - Product Browsing and Searching
M07 - Shopping Cart
M08 - Delivery Order Management
M09 - Billing and Calculation
M10 - Invoice Generation
M11 - Order History and Cancellation
M12 - Order Status Management
M13 - Dashboard

The planning phase contains 612 functional requirements, 112 non-functional requirements and 252 overlapping business rule entries.

Detailed requirements will be supplied separately. Do not invent missing requirements or claim that they have been implemented.

## 7. Mandatory Business Rules

Product categories:

- Vegetables: delivery fee 300 LKR, minimum order 2000 LKR, discount 5%, tax 5%.
- Fruits: delivery fee 350 LKR, minimum order 2500 LKR, discount 5%, tax 5%.
- Dairy: delivery fee 400 LKR, minimum order 3000 LKR, discount 8%, tax 8%.
- Household Essentials: delivery fee 500 LKR, minimum order 4000 LKR, discount 10%, tax 10%.

Product stock statuses:

- In Stock
- Low Stock
- Out of Stock

Only In Stock products can be ordered.

Orders must contain at least one product.

Same-day and past-date delivery orders are prohibited.

Customers must select a delivery date and time slot.

Discount eligibility requires the total product value to be strictly greater than LKR 10000.

Apply category-specific discounts before tax.

Use BigDecimal for financial calculations and DECIMAL for database financial columns.

Use HALF_UP rounding to two decimal places for each category discount and tax.

## 8. Provisional Billing Assumptions

The following assumptions are accepted for planning but remain subject to lecturer clarification:

- Single and mixed-category orders are supported.
- Minimum order value is validated separately for each selected category before discount.
- Delivery fee is charged once per selected category.
- Tax applies to the discounted category product subtotal only.
- Original assignment rates must be used for assessment testing.

Keep these policies configurable and document them separately from mandatory assignment rules.

## 9. Order and Inventory Policies

Order lifecycle:

Confirmed -> Processing -> Packed -> Out for Delivery -> Delivered

Cancellation is permitted from Confirmed, Processing and Packed only.

Cancelled and Delivered are terminal statuses.

Initial order status: Confirmed.

Payment method: Cash on Delivery only.

Delivery booking: Tomorrow through the next 14 days.

Delivery slots:

- 08:00 AM to 11:00 AM
- 11:00 AM to 02:00 PM
- 02:00 PM to 05:00 PM
- 05:00 PM to 08:00 PM

Default low-stock threshold: 10 units, configurable per product.

Stock status overrides must only make availability more restrictive.

Do not reserve stock when adding products to a cart.

Deduct stock only after successful order confirmation.

Restore stock exactly once after successful eligible cancellation.

Use JDBC transactions and database row locking for critical operations.

Maintain immutable historical order and billing snapshots.

Generate one invoice per successful order.

## 10. Database Security

- Use only the existing freshmart_db database.
- Never create or modify unrelated databases.
- Do not use the root account as the application runtime account.
- Use a dedicated least-privilege database user.
- Use PreparedStatement for parameterized SQL.
- Store password hashes using BCrypt.
- Never hardcode credentials.
- Keep local credentials outside packaged application resources and Git.
- Never commit database backups or real customer information.
- Use synthetic test data only.
- Obtain approval before executing database schema changes.

## 11. User Interface

- Java Swing and FlatLaf Light.
- FreshMart green: #16804B.
- White primary background.
- Simple, consistent and understandable desktop UI.
- Minimum supported screen resolution: 1366 x 768.
- Use SwingWorker for database operations.
- Perform Swing UI updates on the Event Dispatch Thread.
- Include validation messages and error handling.
- Avoid unnecessary animations and decorative complexity.

## 12. Git Workflow

Repository: FreshMart-Grocery-Delivery-System

Repository visibility: Private initially.

Branches:

- main: stable version
- develop: active development

For each approved milestone:

1. Review existing code.
2. Propose the implementation.
3. Obtain approval where required.
4. Make only approved changes.
5. Compile and test.
6. Review Git status and diff.
7. Create a meaningful commit after verification.
8. Push the verified commit to develop when authorized.

Never fabricate commit history.

Never force-push or merge without approval.

## 13. Testing

- Incremental testing.
- JUnit 5 automated tests.
- Manual GUI testing.
- Separate database integration testing.
- Normal, boundary and invalid test cases.
- Business logic coverage target: 80%, subject to actual measurement.
- Report actual test results.
- Never claim unexecuted tests passed.

## 14. Academic Integrity

Act as a software engineering mentor.

Explain implementation approaches and technical decisions clearly.

Assist only within the university's permitted AI usage rules.

The student must understand and perform their own assessed work.

Do not fabricate screenshots, test results, references, development evidence or academic declarations.

## 15. Development Priorities

P0 - Mandatory assignment requirements
P1 - Essential supporting functionality
P2 - Recommended enhancements
P3 - UI enhancements

Complete mandatory functionality before optional enhancements.
