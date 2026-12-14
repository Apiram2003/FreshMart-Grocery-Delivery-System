# FreshMart Grocery Delivery System

## 1. Project Overview

- **Project Name:** FreshMart Grocery Delivery System
- **Student ID:** K2639217
- **Module:** CI6115 – Programming III (Coursework 2)
- **Version:** 1.0.0

FreshMart is a terminal-based (CLI) Java application backed by MariaDB via JDBC for managing grocery products, inventory, customer accounts, shopping carts, category-based billing, delivery orders, cancellations, and PDF invoices.

---

## 2. User Roles

- **Administrator:** Authenticates with username and password to manage products, view fixed categories, manage stock and movement history (including CSV export), manage order status progression, view/export invoices, and view the administrator dashboard.
- **Customer:** Registers and authenticates with email and password to browse/search products, manage a persistent shopping cart, place Cash on Delivery (COD) orders, view order history, cancel eligible orders, view/export invoices, manage profile/password, and view the customer dashboard.
- **Guest:** Browses/searches active products and manages a temporary in-memory shopping cart (transferred to a customer account upon sign-in or registration).

---

## 3. Functional Modules

- **M01:** Authentication & Session Management
- **M02:** Customer Account & Profile Management
- **M03:** Product Management (Add, Update, Soft-Delete, Restore, Search)
- **M04:** Category Management (Read-Only Fixed Coursework Rules)
- **M05:** Inventory Management, Stock Movements & CSV Export
- **M06:** Product Browsing, Search, Filtering & Sorting
- **M07:** Shopping Cart & Guest Cart Transfer
- **M08:** Delivery Order Management & Scheduling
- **M09:** Category-Based Billing & Discount Calculation
- **M10:** Invoice Generation & PDF Export
- **M11:** Order History & Eligible Cancellation with Stock Restoration
- **M12:** Order Status Progression & COD Payment Confirmation
- **M13:** Role-Based Terminal Dashboards & Persistent Customer Notifications

---

## 3.1 Implemented Design Patterns (GoF)

1. **Builder Pattern:** `K2639217_OrderBuilder`, `K2639217_DeliveryOrderBuilder` — step-by-step construction and validation of immutable-snapshot `K2639217_Order` aggregates prior to persistence.
2. **Observer Pattern:** `K2639217_OrderStatusSubject`, `K2639217_OrderStatusPublisher`, `K2639217_OrderStatusObserver`, `K2639217_CustomerNotificationObserver` — transactional publishing of `K2639217_OrderStatusEvent` notifications persisted in `customer_notifications`.
3. **Strategy Pattern:** `K2639217_BillingStrategy`, `K2639217_CategoryBasedBillingStrategy`, `K2639217_CategoryStrategyRegistry`, `K2639217_CategoryBillingStrategy`, `K2639217_AbstractCategoryBillingStrategy`, and concrete category strategies (`Vegetable`, `Fruit`, `Dairy`, `Household`, `Default`).
4. **State Pattern:** `K2639217_OrderState`, `K2639217_OrderStateFactory`, and concrete lifecycle states (`Confirmed`, `Processing`, `Packed`, `OutForDelivery`, `Delivered`, `Cancelled`) enforcing permitted transitions and cancellation rules.
5. **Decorator Pattern:** `K2639217_BillComponent`, `K2639217_BaseBill`, `K2639217_BillDecorator`, `K2639217_DiscountDecorator`, `K2639217_DeliveryFeeDecorator`, `K2639217_TaxDecorator` — layered per-category `BigDecimal` (`HALF_UP`, scale 2) calculation with delivery fee applied once per category and tax calculated on the discounted product subtotal only.

---

## 4. Technology Stack & Architecture

- **Language & Compiler:** Java (compiler release `17`; tested on OpenJDK Temurin `21.0.13 LTS`)
- **Build & Test:** Apache Maven (`3.9.16`), JUnit Jupiter (`5.11.4`), JaCoCo (`0.8.12`), Exec Maven Plugin (`3.5.0`)
- **Database:** MariaDB (`10.4.32-MariaDB`) with `mariadb-java-client` (`3.4.1`) and `slf4j-nop` (`2.0.7`)
- **Security:** `jbcrypt` (`0.4`) for BCrypt password hashing
- **PDF Generation:** Apache PDFBox (`3.0.3`)
- **Architecture:** Layered architecture separated into `cli` (presentation), `service` (business rules & transactions), `repository` (JDBC DAOs), `model` (domain entities & enums), `database` (configuration & connection management), and `session` (singleton session state).

---

## 5. System Prerequisites

- **Java JDK:** JDK 17 or newer (tested with OpenJDK Temurin `21.0.13 LTS`)
- **Apache Maven:** Maven 3.9+ (tested with `3.9.16`)
- **MariaDB:** MariaDB `10.4.32` (e.g., via XAMPP)

---

## 6. Database Setup

`database/01_schema.sql` creates the 16 application tables inside the active database, so create `freshmart_db` first and grant privileges to a dedicated least-privilege application user (do not use `root` at runtime):

```sql
CREATE DATABASE IF NOT EXISTS freshmart_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'freshmart_app'@'localhost' IDENTIFIED BY '<LOCAL_PASSWORD>';
GRANT SELECT, INSERT, UPDATE, DELETE ON freshmart_db.* TO 'freshmart_app'@'localhost';
FLUSH PRIVILEGES;
```

Execute the SQL scripts in order against `freshmart_db`:

1. `database/01_schema.sql` (creates all 16 tables, primary keys, foreign keys, and unique constraints)
2. `database/02_seed_categories.sql` (seeds the 4 fixed coursework categories)
3. `database/03_seed_delivery_slots.sql` (seeds the 4 delivery time slots)
4. *(Upgrade only)* `database/04_migration_customer_notifications.sql` (adds `customer_notifications` to existing 15-table databases; idempotent)

---

## 7. Database Configuration

Copy the example configuration file and enter your local MariaDB credentials:

```powershell
Copy-Item config\database.properties.example config\database.properties
```

Property keys in `config/database.properties`:

```properties
db.url=jdbc:mariadb://127.0.0.1:3306/freshmart_db
db.username=freshmart_app
db.password=REPLACE_WITH_LOCAL_PASSWORD
```

`config/database.properties` is listed in `.gitignore` and must never be committed.

---

## 8. Administrator Initialization

On a fresh database with no existing administrator account, run the standalone one-time setup utility:

```powershell
mvn compile exec:java "-Dexec.mainClass=com.freshmart.cli.K2639217_AdminSetup"
```

- **Prerequisites:** `freshmart_db` created, SQL scripts executed (`01_schema.sql` .. `03_seed_delivery_slots.sql`), and `config/database.properties` configured.
- **One-Time Guard:** Setup rejects execution if any `ADMIN` row already exists in `freshmart_db.users`.
- **Password Requirements:** 8–72 UTF-8 bytes including uppercase, lowercase, digit, and special character (stored as BCrypt hash).
- **Masked Input:** `K2639217_AdminSetup` requires masked `System.console()` password input; run it from an interactive system terminal (for example PowerShell or Command Prompt) rather than a piped/non-interactive runner.
- **Limitation:** Live first-administrator creation (interactive masked input and concurrent `GET_LOCK` serialization) has been verified against an isolated fresh installation database (`freshmart_installation_test`), and existing-admin refusal is verified against `freshmart_db`.

Customer accounts can be created directly through `[2] Customer Registration` in the CLI main menu.

---

## 9. Build, Test & Execution Commands

- **Build and run the full automated test + JaCoCo verification suite (`195` JUnit 5 tests across `35` test classes):**
  Database integration tests enforce **fail-closed isolation** and require an explicit isolated test configuration (never falling back to `config/database.properties`):
  ```powershell
  mvn clean verify "-Dfreshmart.db.config=<PATH_TO_ISOLATED_TEST_PROPERTIES>" "-Dfreshmart.schema.test.config=<PATH_TO_ISOLATED_TEST_PROPERTIES>"
  ```
  Generates `target/freshmart-1.0.0.jar` and JaCoCo coverage reports in `target/site/jacoco/`.
- **Compile and start the CLI application:**
  ```powershell
  mvn clean compile exec:java
  ```
  *(Note: Standalone `java -jar` execution is not configured because runtime dependencies are resolved via Maven `exec:java`.)*
- **Sign-in procedures:**
  - **Administrator:** Select `[1] Sign In` and enter your administrator **username** and password.
  - **Customer:** Select `[1] Sign In` and enter your registered **email address** and password (or `[2] Customer Registration` to create an account).
  - **Guest:** Select `[3] Continue as Guest` to browse/search products and use a temporary in-memory cart.
- **Exit cleanly:** Choose `[0] Exit Application` from the main menu (or `[0] Logout` / `[0] Exit Guest Mode` first when signed in).

---

## 10. Project Structure

```text
FreshMart-Grocery-Delivery-System/
├── config/
│   └── database.properties.example   # Template DB configuration
├── database/
│   ├── 01_schema.sql                         # 16-table MariaDB schema
│   ├── 02_seed_categories.sql                # Fixed Table 1 categories
│   ├── 03_seed_delivery_slots.sql            # 4 delivery time slots
│   └── 04_migration_customer_notifications.sql # Legacy 15->16 table migration
├── src/
│   ├── main/java/com/freshmart/              # 99 production Java files (cli, database, model, repository, service, session)
│   └── test/java/com/freshmart/              # 36 test source files (35 JUnit 5 test classes + 1 isolation helper)
├── .gitignore
├── pom.xml
└── README.md
```

---

## 11. Known Limitations

- Initial administrator creation on an empty database is performed using the standalone `K2639217_AdminSetup` utility (with `System.console()` masked input) rather than from the public CLI menu.
- Clean installation from `database/01_schema.sql` .. `03_seed_delivery_slots.sql` and full end-to-end smoke/boundary/concurrency workflows were verified on an isolated test database (`freshmart_installation_test`) on the same MariaDB `10.4.32` instance.
- Live committed `Out for Delivery -> Delivered` and COD payment collection for future-dated orders are enforced by the delivery-date rule (`delivery_date <= current_date` in `Asia/Colombo`) and were verified via automated tests rather than live future-dated commits.
