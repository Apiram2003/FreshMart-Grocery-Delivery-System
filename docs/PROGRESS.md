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

The planning phase is complete. The following reference documents have been created and reviewed:

| Document | Status | Created |
|---|---|---|
| AGENTS.md | REVIEWED | Created during OC04.2 |
| docs/REQUIREMENTS.md | REVIEWED | Created during OC04.2 |
| docs/NON_FUNCTIONAL_REQUIREMENTS.md | REVIEWED | Created during OC04.3 |
| docs/BUSINESS_RULES.md | REVIEWED | Created during OC04.4; billing example corrected |
| docs/ARCHITECTURE.md | REVIEWED | Created during OC04.5 |
| docs/DEVELOPMENT_PLAN.md | REVIEWED | Created during OC04.6 |
| docs/PROGRESS.md | REVIEWED | Created during OC04.6 |
| docs/TEST_PLAN.md | REVIEWED | Created during OC04.6 |

All business modules remain PLANNED unless actual source code and evidence support another status.
Planning documents are considered complete after review; they constitute the development baseline but not implemented functionality.
Database schema and application connectivity remain unverified until OC06 is executed.

---

## 3. Completed Planning Milestones

- OC01–OC03: Project analysis completed
- OC04.1–OC04.5: All planning documents created (AGENTS.md, REQUIREMENTS.md, NON_FUNCTIONAL_REQUIREMENTS.md, BUSINESS_RULES.md, ARCHITECTURE.md)
- OC04.6: DEVELOPMENT_PLAN.md, PROGRESS.md, TEST_PLAN.md created
- Temporary skill files preserved (temp_frontend_design_*, temp_prisma_*) and documented as not relevant to the Java/Swing/JDBC project

---

## 3. Existing Implementation

- **Maven project:** present at `C:\Desktop\Programming-3\Course_Work-02\FreshMart-Grocery-Delivery-System`
- **Java Swing welcome screen:** present in `K2639217_Main.java`
- **Main class:** `com.freshmart.K2639217_Main`
- **Maven compilation:** `mvn clean compile` succeeds (compiling 1 source file)
- **Dependencies:** MariaDB Connector/J 3.4.1, FlatLaf 3.5.4, JBCrypt 0.4, PDFBox 3.0.3, JFreeChart 1.5.5, JUnit 5 5.11.4, JaCoCo 0.8.12
- **Project structure:** layered architecture packages defined but empty (`controller/`, `repository/`, `service/`, `model/`, etc.)
- **Temporary files:** `temp_frontend_design_license.txt`, `temp_frontend_design_skill.md`, `temp_prisma_database_skill.md`, `temp_prisma_orm_skill.md` present in project root but documented as not relevant

---

## 4. Pending Implementation

All functional modules remain to be implemented:

| Module | Priority | Status |
|---|---|---|
| Git and GitHub setup | OC05 | PLANNED |
| Database foundation | OC06 | PLANNED |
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

## 5. Git Status

- Git has not been initialized in the project directory.
- `.gitignore` file is present and correctly configured for a Java/Maven project (excludes `target/`, `*.class`, IDE files, `.env`, database credentials, logs, backups).
- No commits, branches, or remote repository configuration exists.
- Git initialization and GitHub connection are pending.

---

## 6. Database Status

- MariaDB 10.4.32 via XAMPP is the confirmed database server.
- Database name: `freshmart_db`
- No connection code, JDBC URL, or schema scripts exist yet.
- A dedicated least-privilege database user configuration is pending.
- External local credential configuration (`.env` excluded from Git) is pending.
- JDBC connectivity has not been implemented.

---

## 7. Test Status

- No test files exist in the project.
- JUnit 5 is configured in `pom.xml` but no test classes have been created.
- All test cases in the TEST_PLAN.md are initially set to Status: NOT EXECUTED and Actual Result: NOT EXECUTED.
- Test coverage targets: 80% business logic coverage (subject to actual measurement).

---

## 8. Known Blockers

- Git not initialized; no version control history.
- No database connection configured; schema not created.
- No Java business logic implemented beyond the main application entry point.
- No JUnit test cases written.
- Planning documents are complete but system functionality is zero.
- Temporary skill files in project root are not part of the coursework scope.

---

## 9. Development Activity Log

| Date | Activity | Status |
|---|---|---|
| Planning phase | All 8 planning files created (AGENTS.md, REQUIREMENTS.md, NON_FUNCTIONAL_REQUIREMENTS.md, BUSINESS_RULES.md, ARCHITECTURE.md, DEVELOPMENT_PLAN.md, PROGRESS.md, TEST_PLAN.md) | Complete |
| Business rule correction | Example D in BUSINESS_RULES.md corrected with per-category discounts | Complete |
| Architecture design | ARCHITECTURE.md created with 15 sections | Complete |
| Development plan | DEVELOPMENT_PLAN.md created with 18 milestones | Complete |
| Progress tracking | PROGRESS.md created with current state | Complete |
| Test planning | TEST_PLAN.md created with test case format and coverage | Complete |

---

## 10. Next Approved Action

**OC05 – Git and GitHub Setup:**

- Initialize Git repository in the project directory.
- Add and commit the current project state (source files, documentation, .gitignore).
- Configure the authorized private GitHub repository.
- Establish `main` and `develop` branches.
- Verify Git status and remote configuration.
- Ensure .gitignore excludes credentials and unrelated temporary files.

Upon approval, proceed with OC05 and then OC06 (Database Foundation).

---

## Status Legend

- **PLANNED** – Milestone planned but not started.
- **IN_PROGRESS** – Work currently in progress.
- **IMPLEMENTED** – Code written and compiling.
- **VERIFIED** – Tests passing.
- **BLOCKED** – Cannot proceed without external input.
- **DEFERRED** – Planned for later phase.

All current statuses are PLANNED unless documented evidence supports another status.
