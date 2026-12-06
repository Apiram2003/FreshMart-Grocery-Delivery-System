# FreshMart Grocery Delivery System – Development Plan

**Student:** K2639217  
**Module:** CI6115 Programming III  
**Assessment:** Coursework 2  
**Version:** 1.0.0  
**Submission Deadline:** December 10, 2026, 3:55 PM Sri Lanka time  

---

## Development Strategy

- Prioritize mandatory assignment requirements.
- Complete essential supporting functionality.
- Defer optional enhancements if time is insufficient.
- Use simple and understandable Java code.
- Avoid unnecessary abstractions and overengineering.
- Follow incremental development and testing.
- Maintain authentic Git development history.
- Preserve academic integrity.
- The student must understand and perform their own assessed work.

---

## Development Milestones

### OC05 – Git and GitHub Setup

- Review project files.
- Verify .gitignore.
- Exclude unrelated temporary skill files from commits without deleting them.
- Initialize Git.
- Verify the initial application build.
- Review staged files for credentials and unrelated content.
- Create the initial commit.
- Configure the authorized private GitHub repository.
- Establish main and develop branches.
- Verify Git status and remote configuration.

### OC06 – Database Foundation

- Review the proposed relational database design.
- Verify MariaDB compatibility.
- Prepare database schema scripts.
- Prepare category and delivery slot seed data.
- Configure a dedicated application database user.
- Configure external local database credentials.
- Implement and verify JDBC connectivity.
- Obtain approval before executing database changes.
- Use only freshmart_db and separately approved test databases.
- Never modify unrelated databases.

### OC07 – Domain Models and OOP

- Implement essential domain entities.
- Implement necessary enums.
- Apply K2639217_ class naming.
- Demonstrate meaningful OOP concepts.
- Implement appropriate validation.
- Verify compilation and unit tests.

### OC08 – Authentication and Customer Accounts

- Administrator login.
- Customer registration and login.
- Password hashing.
- Session management.
- Role-based authorization.
- Customer profile management.
- Guest access restrictions.

### OC09 – Product and Category Management

- Product creation.
- Product updates.
- Product removal through soft deletion.
- Product restoration.
- Category management.
- Unique product codes.
- Product validation.
- Administrator interfaces.

### OC10 – Inventory Management

- Stock quantity management.
- Automatic stock status calculation.
- Restrictive stock status overrides.
- Inventory browsing by category.
- Stock movement history.
- Transactional stock updates.

### OC11 – Product Browsing and Searching

- Customer and guest catalogue.
- Category browsing.
- Product name and product ID searching.
- Filtering and sorting.
- Product availability.
- Appropriate Java data structures and algorithms.

### OC12 – Shopping Cart and Billing

- Add, update and remove cart items.
- Customer cart persistence.
- Temporary guest cart.
- Stock and quantity validation.
- Category minimum order validation.
- Discount eligibility.
- Delivery fee calculation.
- Tax calculation.
- BigDecimal financial calculations.
- Billing unit tests.

### OC13 – Delivery Orders and Invoices

- Delivery date and time slot selection.
- Order review and confirmation.
- Transactional order placement.
- Inventory deduction.
- Historical snapshots.
- Invoice record generation.
- Invoice preview.
- PDF generation and printing where time permits.

### OC14 – Order History, Cancellation and Status

- Customer order history.
- Administrator order management.
- Eligible order cancellation.
- Exactly-once inventory restoration.
- Order status transitions.
- Cash on Delivery payment confirmation.
- Transaction and authorization tests.

### OC15 – GUI Integration and Dashboard

- Role-specific navigation.
- Administrator interface.
- Customer interface.
- Guest interface.
- Consistent Swing and FlatLaf styling.
- Loading, empty and error states.
- Essential dashboard summaries.
- Optional charts only after mandatory functionality passes.

### OC16 – System Testing

- Automated unit tests.
- Database integration tests.
- Manual GUI tests.
- Normal, boundary and invalid inputs.
- Regression testing.
- Security and authorization checks.
- Actual test result recording.
- Code coverage measurement where practical.

### OC17 – Final UML and ER Diagram

- Update UML to match actual Java classes.
- Update ER diagram to match actual database schema.
- Verify class names and relationships.
- Document meaningful OOP concepts.
- Document implemented design patterns.
- Document implemented data structures and algorithms.

### OC18 – Final Submission Preparation

- Prepare evidence for the student's report.
- Verify source code and database setup instructions.
- Collect genuine screenshots and test results.
- Verify application launch.
- Verify compressed project contents.
- Remove secrets from submission artifacts.
- Document actual limitations.
- Support the student's own report preparation within permitted AI usage.
- Include the required academic integrity and AI contribution declarations according to the assignment brief.

---

## Revised Proposed Schedule

**December 6:**
- Complete planning.
- Git setup.
- Database foundation.

**December 7:**
- Domain models.
- Authentication.
- Customer management.
- Product and category management.
- Inventory.

**December 8:**
- Browsing and searching.
- Cart.
- Billing.
- Orders.
- Invoices.
- Cancellation.

**December 9:**
- Order status and payment.
- GUI integration.
- Mandatory regression testing.
- Final UML and ER diagram.
- Student report preparation.

**December 10:**
- Final verification.
- Report completion.
- Project packaging.
- Internal submission target: 12:00 PM.
- Official deadline: 3:55 PM.

Treat this schedule as provisional and intensive, not guaranteed.

---

## Milestone Acceptance Criteria

Each implementation milestone must include:

- Approved scope.
- Actual changed files.
- Successful compilation where applicable.
- Relevant executed tests.
- Git status and diff review.
- Meaningful commit after verification.
- Push to authorized remote when approved.
- Documented limitations.
- Student review and understanding.

Never mark a milestone complete without evidence.

---

## Implementation Priorities

| Priority | Focus |
|---|---|
| P0 | Mandatory assignment requirements |
| P1 | Essential supporting functionality |
| P2 | Recommended enhancements |
| P3 | UI enhancements |

Complete P0 functionality before P1, and P1 before P2.
