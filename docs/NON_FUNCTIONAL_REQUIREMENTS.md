# FreshMart Grocery Delivery System – Non-Functional Requirements Baseline

**Student:** K2639217  
**Module:** CI6115 Programming III  
**Assessment:** Coursework 2  
**Version:** 1.0.0  

> **Important:** This document is an internal development reference only. It does not represent the final academic report. The original planning catalogue contains 112 non-functional requirements across 12 categories. The following represents a condensed development baseline. All quality targets remain subject to actual implementation, measurement and testing.

All requirements are initially PLANNED unless existing implementation evidence supports another status (IMPLEMENTED, VERIFIED, FAILED, NOT TESTED).

---

## 1. Performance Requirements

Original category count: 10

- Application startup target: within 5 seconds.
- Login response target: within 3 seconds.
- Product search target: within 1 second.
- Product filtering and sorting target: within 1 second.
- Dashboard loading target: within 3 seconds.
- Shopping cart update target: within 500 milliseconds.
- Order confirmation target: within 5 seconds.
- Order cancellation target: within 5 seconds.
- Invoice PDF generation target: within 5 seconds.
- Database operations must not block the Swing Event Dispatch Thread.
- Use SwingWorker for potentially slow operations.
- Use appropriate database indexes.
- Use pagination with 20 records per page.
- Measure performance under documented test conditions.

Do not claim that performance targets have been achieved without measurements.

**Verification Status:** PLANNED  
**Verification Methods:** Code review, automated testing, performance measurement

---

## 2. Security Requirements

Original category count: 15

- Secure administrator and customer authentication.
- BCrypt password hashing using a work factor of 12.
- Minimum password length of 8 characters.
- Require uppercase, lowercase, numeric and special characters.
- Reject passwords exceeding BCrypt's 72-byte UTF-8 input limit.
- Never store plaintext passwords.
- Never store password confirmation values.
- Use PreparedStatement for parameterized SQL.
- Prevent SQL injection.
- Enforce role-based access control in the service layer.
- Enforce customer data ownership.
- Prevent unauthorized administrative operations.
- Maintain secure in-memory sessions.
- Clear session information after logout.
- Use a dedicated least-privilege MariaDB application account.
- Never use the database root account for normal application operations.
- Store database credentials outside source code and packaged resources.
- Exclude credentials from Git.
- Do not expose passwords or sensitive information in logs.
- Validate user input at appropriate application layers.

Document the security limitations of a local desktop application that connects directly to a database.

**Verification Status:** PLANNED  
**Verification Methods:** Code review, security review, automated testing

---

## 3. Usability Requirements

Original category count: 10

- Use English throughout the application.
- Use Java Swing with FlatLaf Light.
- Maintain a consistent FreshMart visual identity.
- Provide simple navigation.
- Use role-specific interfaces.
- Provide meaningful field labels.
- Display understandable validation messages.
- Confirm destructive operations.
- Provide loading, empty and error states.
- Maintain consistent buttons, forms and tables.
- Use consistent date, time and currency formatting.

UI colours:

- Primary green: #16804B
- White: #FFFFFF
- Secondary background: #F3F4F6
- Primary text: #1F2937
- Error: #DC2626
- Warning: #D97706

Typography:

- Segoe UI or suitable system sans-serif font.
- Normal text target: 14px.
- Main heading target: 24px.

Formatting:

- Currency: Rs. 1,000.00
- Date: dd MMM yyyy
- Time: hh:mm a
- Timezone: Asia/Colombo

Minimum supported screen resolution: 1366 x 768.

**Verification Status:** PLANNED  
**Verification Methods:** Manual GUI testing, code review

---

## 4. Reliability Requirements

Original category count: 10

- Handle database connection failures gracefully.
- Handle invalid user inputs.
- Handle unexpected application exceptions.
- Use JDBC transactions for critical operations.
- Roll back incomplete transactions.
- Prevent duplicate order submissions.
- Prevent duplicate stock restoration.
- Preserve shopping carts after failed checkout.
- Maintain consistent order and payment states.
- Preserve confirmed orders when PDF generation or printing fails.
- Use try-with-resources for JDBC resources.
- Display meaningful error messages.
- Use Java Util Logging for application diagnostics.

Never silently ignore critical errors.

**Verification Status:** PLANNED  
**Verification Methods:** Code review, manual testing, error handling verification

---

## 5. Data Integrity Requirements

Original category count: 12

- Use primary keys and foreign keys.
- Use appropriate unique constraints.
- Prevent duplicate customer NIC and email values.
- Prevent duplicate product codes.
- Prevent negative stock quantities.
- Validate positive order quantities.
- Use BigDecimal for financial calculations.
- Use DECIMAL database columns for monetary values.
- Use HALF_UP rounding to two decimal places.
- Preserve immutable historical order snapshots.
- Preserve historical product prices and category rates.
- Use JDBC transactions and row locking.
- Prevent invalid order status transitions.
- Maintain one invoice per order.
- Maintain at most one successful payment per order.
- Prevent duplicate cancellation records.

Use database constraints supported by MariaDB 10.4.32.

Do not rely on UI validation alone.

**Verification Status:** PLANNED  
**Verification Methods:** Code review, database integration testing, constraint verification

---

## 6. Maintainability Requirements

Original category count: 12

- Use a simple layered architecture.
- Maintain separation of concerns.
- Use meaningful Java class, method and variable names.
- Apply the K2639217_ prefix to coursework Java classes.
- Use the com.freshmart base package.
- Use snake_case database naming.
- Use UTF-8 encoding.
- Use four-space indentation.
- Avoid unnecessary duplicate code.
- Use reusable validation and calculation methods.
- Use DAO, Strategy, Factory, Singleton and MVC principles where justified.
- Demonstrate meaningful OOP concepts.
- Maintain Maven dependency management.
- Maintain README and setup instructions.
- Use meaningful Git commits.
- Keep code understandable for a university student.

Avoid unnecessary abstraction and overengineering.

**Verification Status:** PLANNED  
**Verification Methods:** Code review, developer onboarding, readability assessment

---

## 7. Scalability Requirements

Original category count: 6

Target test dataset:

- 1,000 products.
- 5,000 customers.
- 10,000 orders.
- 50,000 order items.
- Up to 5 concurrent application sessions.

Use:

- Appropriate database indexes.
- Pagination.
- Efficient search and sorting.
- Suitable Java collections.
- SQL aggregate queries for dashboard summaries.
- Efficient transaction management.

These are provisional testing targets, not verified production capacity.

Prioritize mandatory assignment functionality before extensive scalability testing.

**Verification Status:** PLANNED  
**Verification Methods:** Performance testing with test dataset, indexing verification

---

## 8. Compatibility Requirements

Original category count: 7

- Windows 10 and Windows 11.
- Java JDK 21 LTS development environment.
- Java 17 compiler target.
- Java Swing and FlatLaf.
- Apache Maven.
- MariaDB 10.4.32 through XAMPP.
- MariaDB Connector/J.
- Minimum screen resolution: 1366 x 768.
- Recommended screen resolution: 1920 x 1080.

Proposed minimum hardware:

- Dual-core processor.
- 4 GB RAM.
- 1 GB available storage.

Recommended hardware:

- Quad-core processor.
- 8 GB RAM.
- 5 GB available storage.

The local application must not require internet access during normal runtime.

Internet access may be required for Maven dependency downloads and GitHub operations.

Do not claim Java 17 runtime compatibility until it has been tested separately.

**Verification Status:** PLANNED  
**Verification Methods:** Platform testing, environment verification

---

## 9. Recoverability Requirements

Original category count: 6

- Daily manual database backups.
- Backup before database migrations.
- Retain the latest 7 daily backups.
- Store backups outside Git.
- Provide database restoration instructions.
- Verify backup restoration using a separate test environment.
- Recovery Point Objective target: 24 hours.
- Recovery Time Objective target: 30 minutes.

Recovery targets are provisional until backup and restoration tests are completed.

Never restore over unrelated databases.

**Verification Status:** PLANNED  
**Verification Methods:** Backup restoration testing, RPO/RTO measurement

---

## 10. Accessibility Requirements

Original category count: 7

- Support keyboard navigation.
- Maintain logical tab order.
- Use clear and descriptive labels.
- Provide visible keyboard focus.
- Maintain readable text sizes.
- Use sufficient colour contrast.
- Target a 4.5:1 contrast ratio for normal text.
- Do not communicate errors or stock status using colour alone.
- Provide text labels alongside important icons.
- Use accessible names for relevant Swing components.

Do not claim formal accessibility compliance without evaluation.

**Verification Status:** PLANNED  
**Verification Methods:** Accessibility evaluation, keyboard navigation testing

---

## 11. Testability Requirements

Original category count: 10

- Use JUnit 5 for automated testing.
- Use manual GUI testing.
- Use separate database integration testing.
- Use JaCoCo for code coverage.
- Business logic coverage target: 80%.
- Test normal inputs.
- Test boundary values.
- Test invalid inputs.
- Test authentication and authorization.
- Test financial calculations.
- Test inventory deduction and restoration.
- Test transaction rollback.
- Test order status transitions.
- Use synthetic test data.
- Keep test data separate from operational data.
- Perform regression testing after major changes.
- Record actual expected and observed results.

Never fabricate test results or code coverage reports.

**Verification Status:** PLANNED  
**Verification Methods:** JUnit 5 test execution, JaCoCo coverage reports, manual testing

---

## 12. Privacy Requirements

Original category count: 7

- Collect only necessary customer information.
- Restrict customers to their own records.
- Restrict administrative information to authorized users.
- Protect customer NIC, email, phone and address information.
- Never commit real customer information.
- Never include sensitive information in debugging logs.
- Use synthetic customer records in screenshots and tests.
- Do not expose private database backups.
- Keep the GitHub repository private until academic policy permits public visibility.
- Do not transmit customer information to unrelated external services.

**Verification Status:** PLANNED  
**Verification Methods:** Code review, privacy audit, synthetic data verification

---

## 13. Verification and Acceptance

For each quality requirement, use an appropriate verification method:

- Code review.
- Automated testing.
- Manual testing.
- Database integration testing.
- Performance measurement.
- Security review.
- Backup restoration testing.

Use these implementation statuses:

- PLANNED
- IMPLEMENTED
- VERIFIED
- FAILED
- NOT TESTED

All requirements must initially remain PLANNED unless existing evidence supports another status.

---

## 14. Scope and Academic Constraints

- Mandatory assignment functionality takes priority.
- Quality targets must be realistic for a university coursework project.
- Optional enhancements must not delay mandatory functionality.
- Document actual system limitations.
- Maintain academic integrity.
- The student must understand and perform their own assessed work.
- Do not fabricate development evidence.

---

## Document Control

- **Created:** OC04.3 task
- **Location:** `docs/NON_FUNCTIONAL_REQUIREMENTS.md`
- **Categories:** 12 (Performance, Security, Usability, Reliability, Data Integrity, Maintainability, Scalability, Compatibility, Recoverability, Accessibility, Testability, Privacy)
- **Total Original Requirements:** 112 (condensed baseline)
- **Initial Status:** All PLANNED
- **Verification Status:** All pending actual implementation and testing

### Cross-Document Consistency

| Document | Key Alignment |
|---|---|
| `AGENTS.md` | Technology stack, architecture, naming conventions, roles, modules, business rules |
| `REQUIREMENTS.md` | Functional requirements M01–M13 alignment; business rules and policies |
| `NON_FUNCTIONAL_REQUIREMENTS.md` | Quality targets, verification methods, implementation statuses; all categories documented |

No contradictions identified between the three documents.

---

## Strict Task Restrictions Checklist

- [x] Create docs/NON_FUNCTIONAL_REQUIREMENTS.md only
- [ ] Do not modify AGENTS.md
- [ ] Do not modify docs/REQUIREMENTS.md
- [ ] Do not modify pom.xml
- [ ] Do not create Java classes
- [ ] Do not execute Maven commands
- [ ] Do not execute SQL
- [ ] Do not connect to any database
- [ ] Do not initialize Git
- [ ] Do not create commits
- [ ] Do not push to GitHub
- [ ] Do not install dependencies
- [ ] Do not delete temporary files
