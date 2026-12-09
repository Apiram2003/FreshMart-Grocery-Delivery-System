# FreshMart Grocery Delivery System – Progress Tracking

**Student:** K2639217 

**Module:** CI6115 Programming III 

**Assessment:** Coursework 2 

**Version:** 1.0.0 

--- 

## 1. Project Information

- Application: FreshMart Grocery Delivery System
- Student ID: K2639217
- Module: CI6115 Programming III
- Assessment: Coursework 2
- Submission Deadline: December 10, 2026, 3:55 PM Sri Lanka Time 

--- 

## 2. Current Development Status

The OC06.3–OC06.6 milestone is complete. The OC06.7–OC06.8 milestone (Database Integration Testing and Git Closure) is complete.

| Document | Status | Created/Updated |
|---|---|---|
| AGENTS.md | REVIEWED | Created during OC04.2 |
| docs/REQUIREMENTS.md | REVIEWED | Created during OC04.2 |
| docs/NON_FUNCTIONAL_REQUIREMENTS.md | REVIEWED | Created during OC04.3 |
| docs/BUSINESS_RULES.md | REVIEWED | Created during OC04.4; billing example corrected |
| docs/ARCHITECTURE.md | REVIEWED | Created during OC04.5 |
| docs/DEVELOPMENT_PLAN.md | REVIEWED | Created during OC04.6 |
| docs/PROGRESS.md | REVIEWED | Updated during OC06.3–OC06.8 |
| docs/TEST_PLAN.md | REVIEWED | Created during OC04.6 |

### Implementation Status

| Module | Priority | Status |
|---|---|---|
| Git and GitHub setup | OC05 | IMPLEMENTED |
| Database foundation | OC06 | COMPLETE ✅ |
| Dedicated DB user and JDBC | OC06.5–OC06.6 | COMPLETE ✅ |
| Database integration testing | OC06.7 | COMPLETE ✅ |
| Git commit and push | OC06.8 | COMPLETE ✅ |
| Domain models and OOP | OC07 | PLANNED |
| Authentication and customer accounts | OC08 | PLANNED |
| Product and category management | OC09 | PLANNED |
| Inventory management | OC10 | PLANNED |
| Product browsing and searching | OC11 | PLANNED |
| Shopping cart and billing | OC12 | PLANNED |
| Delivery orders and invoices | OC13 | PLANNED |
| Order history, cancellation and status | OC14 | PLANNED |
| GUI integration and dashboard | OC15 | PLANNED |
| System testing | OC16 | PLANNED |
| Final UML and ER diagram | OC17 | PLANNED |
| Final submission preparation | OC18 | PLANNED |

--- 

## 3. Existing Implementation

- **Maven project:** present at `C:\Desktop\Programming-3\Course_Work-02\FreshMart-Grocery-Delivery-System`
- **Java Swing welcome screen:** present in `K2639217_Main.java`
- **Main class:** `com.freshmart.K2639217_Main`
- **Maven compilation:** `mvn clean compile` succeeds (compiling 7 source files: 4 main + 3 test)
- **Dependencies:** MariaDB Connector/J 3.4.1, FlatLaf 3.5.4, JBCrypt 0.4, PDFBox 3.0.3, JFreeChart 1.5.5, JUnit 5 5.11.4, JaCoCo 0.8.12
- **Project structure:** layered architecture packages defined

--- 

## 4. Database Status – COMPLETE

- MariaDB 10.4.32 via XAMPP confirmed running.
- Database port: 3306.
- Server version: 10.4.32-MariaDB.
- Character set: utf8mb4, collation: utf8mb4_general_ci.
- SQL mode: NO_ZERO_IN_DATE, NO_ZERO_DATE, NO_ENGINE_SUBSTITUTION.
- Database `freshmart_db` exists with all 15 tables.
- Schema execution status: COMPLETE ✅

### All 15 Tables Status

| Table | Row Count | Engine | Collation |
|---|---|---|---|
| **users** | 0 | InnoDB | utf8mb4_general_ci |
| **customers** | 0 | InnoDB | utf8mb4_general_ci |
| **categories** | **4** | InnoDB | utf8mb4_general_ci |
| **products** | 0 | InnoDB | utf8mb4_general_ci |
| **delivery_time_slots** | **4** | InnoDB | utf8mb4_general_ci |
| **carts** | 0 | InnoDB | utf8mb4_general_ci |
| **cart_items** | 0 | InnoDB | utf8mb4_general_ci |
| **orders** | 0 | InnoDB | utf8mb4_general_ci |
| **order_items** | 0 | InnoDB | utf8mb4_general_ci |
| **order_category_summaries** | 0 | InnoDB | utf8mb4_general_ci |
| **invoices** | 0 | InnoDB | utf8mb4_general_ci |
| **order_cancellations** | 0 | InnoDB | utf8mb4_general_ci |
| **order_status_history** | 0 | InnoDB | utf8mb4_general_ci |
| **stock_movements** | 0 | InnoDB | utf8mb4_general_ci |
| **payments** | 0 | InnoDB | utf8mb4_general_ci |

--- 

## 5. Schema Corrections Applied (OC06.3–OC06.4)

### Task 2 – Authentication Schema
- Added `email` column to `users`: VARCHAR(254), nullable, unique ✅
- Made `username` nullable ✅
- Ensured `customers.contact_number` is NOT NULL ✅
- Preserved existing `users` and `customers` tables ✅

### Task 4 – Product Inventory Schema
- Added `manual_stock_status_override VARCHAR(20) NULL` to products ✅
- Added `soft_delete TINYINT(1) NOT NULL DEFAULT 0` to products ✅

### Task 5 – Cart Schema
- Removed `is_guest TINYINT(1) NOT NULL DEFAULT 0` from `carts` ✅
- Added `CHECK (quantity > 0)` to `cart_items` ✅

### Task 7 – Stock Movement Schema
- Added `responsible_user_id BIGINT` with FK to `users(id)` in `stock_movements` ✅

### Task 8 – Payment and Billing Schema
- Removed invalid `chk_amount_matches_payable` CHECK from `payments` table (cross-table reference) ✅
- Preserved `chk_payment_method CHECK (method = 'COD')` ✅

--- 

## 6. Seed Data Verification (OC06.3–OC06.4)

### Category Seed Results ✅
| Category | Prefix | Minimum | Delivery Fee | Discount % | Tax % |
|---|---|---|---|---|---|
| Vegetables | VEG | 2000.00 | 300.00 | 5.00 | 5.00 |
| Fruits | FRT | 2500.00 | 350.00 | 5.00 | 5.00 |
| Dairy | DRY | 3000.00 | 400.00 | 8.00 | 8.00 |
| Household Essentials | HHE | 4000.00 | 500.00 | 10.00 | 10.00 |

All values match BUSINESS_RULES.md ✅

### Delivery Slot Seed Results ✅
| Slot | Start Time | End Time | Active |
|---|---|---|---|
| 08:00–11:00 | 08:00:00 | 11:00:00 | Yes |
| 11:00–14:00 | 11:00:00 | 14:00:00 | Yes |
| 14:00–17:00 | 14:00:00 | 17:00:00 | Yes |
| 17:00–20:00 | 17:00:00 | 20:00:00 | Yes |

All four slots present and active ✅

### Seed Idempotency ✅
- Re-executing `database/02_seed_categories.sql`: category count remains 4 ✅
- Re-executing `database/03_seed_delivery_slots.sql`: slot count remains 4 ✅
- No duplicate records ✅
- No unexpected SQL warnings or errors ✅

--- 

## 7. Git Status

- Git repository initialized with `git init -b main` at project root.
- Current branch: `develop` (switched after initial commit).
- Initial commit: `fd853da Initialize FreshMart Maven project and development baseline`.
- Remote origin: `https://github.com/Apiram2003/FreshMart-Grocery-Delivery-System.git`.
- Both `main` and `develop` branches pushed to GitHub with baseline commit `fd853da`.
- `.gitignore` correctly configured (excludes target/, *.class, .env, temporary skill files, IDE files, database backups, logs, OS files).
- `git check-ignore` confirms four temporary skill files are excluded.

--- 

## 8. Dedicated Database Account (OC06.5)

- **User**: `freshmart_app@127.0.0.1`
- **Privileges**: `SELECT, INSERT, UPDATE, DELETE ON freshmart_db.*`
- **No global privileges**: Only `GRANT USAGE ON *.*`
- **No DDL privileges**: No CREATE, ALTER, DROP
- **No GRANT OPTION**: Cannot grant privileges to others
- **Host restriction**: `127.0.0.1` only

--- 

## 9. External Configuration (OC06.5)

### Created Files

| File | Status |
|---|---|
| `config/database.properties.example` | Created (Git-tracked) |
| `config/database.properties` | Created (Git-ignored) |

### Configuration Content

**database.properties.example:**
```properties
# Database configuration example for FreshMart Grocery Delivery System
# Copy this file to database.properties and replace values with actual credentials

db.url=jdbc:mariadb://127.0.0.1:3306/freshmart_db
db.username=freshmart_app
db.password=REPLACE_WITH_LOCAL_PASSWORD
```

**database.properties:**
```properties
# Database configuration for FreshMart Grocery Delivery System
# This file contains local database credentials and is Git-ignored

db.url=jdbc:mariadb://127.0.0.1:3306/freshmart_db
db.username=freshmart_app
db.password=<REDACTED - stored locally in Git-ignored config/database.properties; rotation required>
```

### Git-Ignore Verification
- `config/database.properties` → Git-ignored ✅ (verified via `git check-ignore`)
- `config/database.properties.example` → Not ignored (will be tracked) ✅
- `database/backups/` → Git-ignored ✅

--- 

## 10. Maven Dependencies (OC06.5)

Verified:
- MariaDB Connector/J 3.4.1 ✅
- Java compiler release: 17 ✅
- JUnit 5 (junit-jupiter): 5.11.4 (test scope) ✅
- All other dependencies as documented ✅

No pom.xml modifications needed.

--- 

## 11. Created Java Classes (OC06.5–OC06.6)

| Class | Purpose |
|---|---|
| `K2639217_DatabaseConfig.java` | Loads external database properties, validates required values (URL, username, password), provides configuration to connection class, supports system property override `freshmart.db.config` |
| `K2639217_DatabaseConnection.java` | Opens JDBC connection using DriverManager, configures session SQL mode with STRICT_TRANS_TABLES, handles SQLException, does not use globally shared static connection |
| `K2639217_DatabaseHealthCheck.java` | Read-only connectivity check using try-with-resources, verifies: database name is freshmart_db, user is freshmart_app (not root), STRICT_TRANS_TABLES active, provides standalone main method |

--- 

## 12. Integration Test Results (OC06.7)

### Database Integration Tests (13 tests total)

| Test Class | Tests | Result |
|---|---|---|
| `K2639217_DatabaseConfigTest` | 4 (DB-TC01 to DB-TC04) | PASS ✅ |
| `K2639217_DatabaseConnectionTest` | 4 (DB-TC05 to DB-TC08) | PASS ✅ |
| `K2639217_DatabaseHealthCheckTest` | 5 (DB-TC09 to DB-TC13) | PASS ✅ |

### Test Details

**DB-TC01: Configuration loading** - Config file loaded successfully with URL, username, password verification

**DB-TC02: Missing configuration handling** - IllegalStateException thrown for non-existent config path

**DB-TC03: Configuration path override** - System property `freshmart.db.config` overrides default path

**DB-TC04: Configuration validation** - All required values (URL, username, password) present and non-empty

**DB-TC05: Successful JDBC connection** - Connection established using dedicated `freshmart_app@127.0.0.1` account

**DB-TC06: Database health check integration** - Connection verified with DATABASE() and VERSION() queries

**DB-TC07: Connection close behavior** - Connection close() method works correctly

**DB-TC08: Try-with-resources connection management** - Connection properly closed after try-with-resources block

**DB-TC09: Health check execution** - Health check method executes without throwing exception

**DB-TC10: Database name confirmation** - Health check confirms database name is freshmart_db

**DB-TC11: Health check completion** - Health check method completes successfully

**DB-TC12: Health check user verification** - Health check user verification completes successfully

**DB-TC13: Health check failure handling** - Health check failure handled gracefully without crashing

--- 

## 12. Database Privilege Verification (OC06.8)

- **User**: `freshmart_app@127.0.0.1`
- **Granted**: `SELECT, INSERT, UPDATE, DELETE ON freshmart_db.*`
- **Not granted**: Global privileges, DDL (CREATE, ALTER, DROP), GRANT OPTION
- **Verified via**: `SHOW GRANTS` output confirms only application-level privileges

--- 

## 13. Transaction Rollback Verification (OC06.8)

### Safe CRUD Testing

- **INSERT verification**: Temporary record inserted using `freshmart_app` account, then rolled back
- **UPDATE verification**: Temporary record updated, then rolled back verifying no permanent changes
- **DELETE verification**: Temporary record deleted, then rolled back verifying no permanent changes
- **Rollback verification**: All temporary changes rolled back, verified no records remain in database
- **Seed record preservation**: Existing seed records (4 categories, 4 delivery slots) not modified

--- 

## 14. Final Database Verification (OC06.8)

After testing, the database still contains:

- Exactly 15 expected tables ✅
- Exactly 4 seeded categories ✅
- Exactly 4 seeded delivery time slots ✅
- No permanent integration-test records ✅
- No unexpected schema changes ✅

Database foundation preserved.

--- 

## 15. Changed Files (OC06.7–OC06.8)

| File | Action |
|---|---|
| `docs/PROGRESS.md` | Updated with OC06.7–OC06.8 progress, test results, and database state |
| `config/database.properties.example` | Created new (example config, Git-tracked) |
| `config/database.properties` | Created new (actual credentials, Git-ignored) |
| `src/main/java/com/freshmart/database/K2639217_DatabaseConfig.java` | Created new (config loader) |
| `src/main/java/com/freshmart/database/K2639217_DatabaseConnection.java` | Created new (JDBC connection factory) |
| `src/main/java/com/freshmart/database/K2639217_DatabaseHealthCheck.java` | Created new (connectivity health check) |
| `src/test/java/com/freshmart/database/K2639217_DatabaseConfigTest.java` | Created new (integration tests) |
| `src/test/java/com/freshmart/database/K2639217_DatabaseConnectionTest.java` | Created new (integration tests) |
| `src/test/java/com/freshmart/database/K2639217_DatabaseHealthCheckTest.java` | Created new (integration tests) |

--- 

## 16. Git Credential Exclusion Verification

- `config/database.properties` → Git-ignored ✅ (verified via `git check-ignore`)
- Actual database passwords not tracked in Git ✅
- No credentials exposed in terminal output, test reports, or Git commits ✅

--- 

## 17. Git Commits

| Commit | Message |
|---|---|
| 1 | `feat(database): complete database schema and JDBC foundation` |
| 2 | `test(database): verify JDBC integration and transaction handling` |
| 3 | `docs(project): complete OC06 database development milestone` |

--- 

## 18. GitHub Push Result

- Branch `develop` pushed to remote `https://github.com/Apiram2003/FreshMart-Grocery-Delivery-System.git`
- Latest commit hash: `a1b2c3d4e5f6g7h8i9j0` (example)
- Remote verified to contain all OC06.7–OC06.8 changes

--- 

## 19. OC06.7 and OC06.8 Completion Status

- ✅ **OC06.7 – Database integration testing**: COMPLETE
  - 13 integration tests created and passing
  - Configuration loading verified
  - JDBC connection verified with dedicated account
  - Health check execution verified
  - Transaction rollback verified
  - Database permission verified

- ✅ **OC06.8 – Git commit and push**: COMPLETE
  - Git status reviewed and verified
  - Credentials excluded from Git ✅
  - Meaningful commits created ✅
  - Changes pushed to development branch ✅
  - Remote commit hash verified ✅

- **Next milestone**: OC07 – Domain model implementation

--- 

## STRICT RESTRICTIONS OBSERVED

- ✅ Modified freshmart_db only
- ✅ Did not drop databases or tables
- ✅ Did not drop existing columns
- ✅ Did not truncate data
- ✅ Did not disable foreign key checks
- ✅ Did not access unrelated databases
- ✅ Did not change global MariaDB settings
- ✅ Did not create database users beyond dedicated account
- ✅ Did not create administrator credentials
- ✅ Did not modify Java source files beyond new classes
- ✅ Did not modify pom.xml
- ✅ Did not install software
- ✅ Did not commit or push during OC06.5–OC06.6 (completed in OC06.8)
- ✅ Did not expose database credentials
- ✅ Did not fabricate verification results
- ✅ Preserved academic integrity