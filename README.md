# 💼 Expense Management and Reimbursement Platform

<p>
  <img src="https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Build-Maven-C71A36?logo=apachemaven&logoColor=white" alt="Maven" />
  <img src="https://img.shields.io/badge/Server-Core%20Java%20HttpServer-1f425f" alt="HttpServer" />
  <img src="https://img.shields.io/badge/Database-MySQL-4479A1?logo=mysql&logoColor=white" alt="MySQL" />
  <img src="https://img.shields.io/badge/Persistence-JDBC-4c1?logo=databricks&logoColor=white" alt="JDBC" />
  <img src="https://img.shields.io/badge/JSON-Jackson-000000?logo=json&logoColor=white" alt="Jackson" />
  <img src="https://img.shields.io/badge/Auth-JWT-000000?logo=jsonwebtokens&logoColor=white" alt="JWT" />
  <img src="https://img.shields.io/badge/Password%20Hashing-BCrypt-2E7D32" alt="BCrypt" />
  <img src="https://img.shields.io/badge/Logging-SLF4J%20%2B%20Logback-555555" alt="SLF4J + Logback" />
  <img src="https://img.shields.io/badge/Testing-JUnit%205-25A162?logo=junit5&logoColor=white" alt="JUnit 5" />
  <img src="https://img.shields.io/badge/Architecture-Layered%20Monolith-3A6EA5" alt="Layered Monolith" />
</p>

A complete end-to-end **Expense Management and Reimbursement Platform** built using **Core Java 21**, Java's built-in `HttpServer`, raw **JDBC + MySQL**, **JWT + BCrypt** security, **multithreaded background processing**, and **structured MDC request logging** — with **zero Spring Boot or Hibernate**.

This project was built to deeply master **backend engineering fundamentals**, clean **layered architecture**, **ACID transactions**, **role-based and department-scoped authorization**, **concurrency**, and **automated testing**.

---

## 🚀 Why This Project Exists

Many organizations still manage reimbursements through emails, spreadsheets, and manual approvals—leading to lost receipts, weak policy enforcement, delayed reviews, and missing audit trails.

This platform solves those problems using pure Core Java while practicing:
- Clean **layered architecture** (`Handler → Service → DAO → MySQL`)
- **Manual dependency injection** (explicit constructor wiring without reflection magic)
- **Authentication & Authorization** (BCrypt hashing, signed JWTs, RBAC, and strict **department + manager isolation**)
- **Atomic JDBC transactions** (`setAutoCommit(false)`, `commit()`, `rollback()`, `FOR UPDATE`, optimistic locking via `version`)
- **Java concurrency** (`Thread`, `Runnable`, `Callable`, `ExecutorService`, `Future`)
- **Secure binary receipt handling** (allowlist, size cap, magic-byte validation, UUID storage keys)
- **Structured logging** (SLF4J + Logback with per-request `MDC` correlation IDs and `X-Request-Id` response headers)

---

## 👥 User Roles & Capabilities

| Role | Core Capabilities | Strict Security Guardrails |
|------|-------------------|----------------------------|
| **Admin** | Create departments & user accounts, assign managers/departments, view all users, view async summary/department/category reports | Controls all onboarding (**no employee self-registration**); enforces same-department manager assignment |
| **Manager** | View pending expenses for **assigned employees only**, review receipts, approve claims, reject claims with a **mandatory comment**, receive async notifications | Cannot approve own expenses; **blocked (`403`) from accessing or approving another department/manager's employees** |
| **Employee** | Login, change initial temporary password, browse active categories, submit claims with receipts, view own history & notifications, withdraw `PENDING` claims | Cannot self-approve, access other employees' claims, exceed category policy limits (`422`), or call Admin APIs (`403`) |

---

## 🏛 Architecture Overview

```mermaid
flowchart TD
    classDef client fill:#555,stroke:#333,color:#fff;
    classDef web fill:#2b7ce9,stroke:#1b4c99,color:#fff;
    classDef app fill:#3A6EA5,stroke:#1b4c99,color:#fff;
    classDef async fill:#f29f05,stroke:#b36b00,color:#fff;
    classDef db fill:#4caf50,stroke:#2e7d32,color:#fff;

    CLIENT[Client / Postman]:::client
    FILTER[RequestLoggingFilter\nMDC requestId + X-Request-Id]:::web
    SERVER[Java Built-in HttpServer\nFixed ThreadPool - 10 threads]:::web

    HANDLERS[Handlers Layer\nAuth / Admin / Expense / Manager / Notification / Report]:::app
    SEC[Security Layer\nJwtService / PasswordHasher / AuthorizationService]:::app
    SERVICES[Service Layer\nAuth / Admin / Expense / Approval / Receipt / Notification / Report]:::app
    DAOS[DAO Layer\nRaw JDBC + PreparedStatement]:::app

    EXEC[ExecutorService Thread Pools\nRunnable Notifications + Callable/Future Reports]:::async
    DB[(MySQL Database\n9 Normalized Tables)]:::db
    FS[(Local receipt_storage/\nUUID Filenames)]:::db

    CLIENT -->|HTTP / JSON + JWT| SERVER
    SERVER --> FILTER
    FILTER --> HANDLERS
    HANDLERS --> SEC
    HANDLERS --> SERVICES
    SERVICES --> DAOS
    DAOS --> DB
    SERVICES -->|Post-Commit Async Tasks| EXEC
    EXEC --> DB
    SERVICES -->|Magic-Byte Verified Files| FS
```

---

## 🛠 Tech Stack

| Component | Technology / Implementation |
|-----------|-----------------------------|
| **Language & Build** | Java 21, Apache Maven |
| **HTTP Server** | `com.sun.net.httpserver.HttpServer` with `Executors.newFixedThreadPool(10)` |
| **Database** | MySQL (`expense_management_db`) — 9 normalized tables + indexes |
| **Persistence** | Raw JDBC (`PreparedStatement`, `ResultSet`, manual transactions, `FOR UPDATE`, optimistic locking) |
| **JSON Processing** | Jackson (`jackson-databind`) |
| **Authentication** | HMAC-SHA256 JWT (`jjwt 0.12.6`) + BCrypt (`jbcrypt 0.4`, cost factor 12) |
| **Authorization** | RBAC + resource-level ownership (`manager_id` & `department_id` matching) |
| **Concurrency** | `Thread` shutdown hook, `Runnable` post-commit notifications, `Callable` + `Future` reports, `ExecutorService` |
| **Receipt Storage** | Raw binary upload/download (PDF/PNG/JPG, max 5 MB, magic-byte validation, UUID keys) |
| **Configuration** | Profile-aware `DatabaseConfig` (`APP_ENV` + `application.properties` fallback + env var overrides) |
| **Logging** | SLF4J + Logback with `MDC` `requestId` correlation and `X-Request-Id` response header |
| **Testing** | JUnit 5 (unit + MySQL integration tests) & Postman end-to-end verification |

---

## 📁 Project Structure

```text
expense-management-system/
├── .gitignore
├── pom.xml
├── README.md
└── src/
    ├── main/
    │   ├── java/com/expensemanagement/
    │   │   ├── ExpenseManagementApplication.java   # Bootstrap, manual DI, server startup & shutdown hook
    │   │   ├── config/
    │   │   │   └── DatabaseConfig.java             # Profile-aware JDBC config loader
    │   │   ├── dao/
    │   │   │   ├── ApprovalHistoryDao.java
    │   │   │   ├── DepartmentDao.java
    │   │   │   ├── ExpenseCategoryDao.java
    │   │   │   ├── ExpenseDao.java                 # Includes JOINs, FOR UPDATE & optimistic locking
    │   │   │   ├── NotificationDao.java
    │   │   │   ├── PolicyDao.java
    │   │   │   ├── ReceiptDao.java
    │   │   │   └── UserDao.java
    │   │   ├── exception/                          # Custom exception hierarchy (AppException + 5 subclasses)
    │   │   ├── handler/
    │   │   │   ├── AdminHandler.java
    │   │   │   ├── AuthHandler.java
    │   │   │   ├── ExpenseHandler.java
    │   │   │   ├── ManagerHandler.java
    │   │   │   ├── NotificationHandler.java
    │   │   │   └── ReportHandler.java
    │   │   ├── model/                              # Domain entities & enums (Role, ExpenseStatus, etc.)
    │   │   ├── security/
    │   │   │   ├── AuthorizationService.java
    │   │   │   ├── JwtService.java
    │   │   │   ├── PasswordHasher.java
    │   │   │   └── RequestLoggingFilter.java       # MDC requestId + latency logging
    │   │   └── service/
    │   │       ├── AdminService.java
    │   │       ├── ApprovalService.java            # Atomic approve/reject + strict manager/dept isolation
    │   │       ├── AuthService.java
    │   │       ├── ExpenseService.java             # Policy validation + atomic submit/withdraw
    │   │       ├── NotificationService.java        # Async Runnable notifications
    │   │       ├── ReceiptService.java             # Secure file validation & UUID storage
    │   │       └── ReportService.java              # Async Callable/Future SQL reports
    │   └── resources/
    │       ├── application.properties.example      # Safe config template (real file gitignored)
    │       └── logback.xml
    └── test/
        └── java/com/expensemanagement/
            ├── AppTest.java
            ├── SecurityAndLifecycleTest.java       # 4 JUnit 5 unit tests
            └── DatabaseIntegrationTest.java        # 4 JUnit 5 MySQL integration + rollback tests
```

---

## 🗄 Database Design (MySQL — 9 Tables)

1. **`departments`** — Company departments (`name` unique)
2. **`users`** — Unified user table (`role` enum, self-referencing `manager_id`, `department_id`, `password_hash`, `must_change_password`)
3. **`expense_categories`** — 8 seeded business categories (`Business Travel`, `Accommodation`, `Business Travel Food`, `Transportation`, `Learning and Development`, `Software and Subscriptions`, `Office Supplies`, `Other Approved Business Expenses`)
4. **`reimbursement_policies`** — Per-category `max_amount` (`DECIMAL`), `receipt_required_above`, and `max_days_old`
5. **`expenses`** — Claims (`amount DECIMAL(12,2)`, `status` enum, `version` for optimistic locking)
6. **`receipts`** — Metadata + unique UUID `storage_key` (files stored outside public paths)
7. **`approval_history`** — Immutable audit trail of every status transition (`PENDING → APPROVED / REJECTED / WITHDRAWN`)
8. **`notifications`** — In-app notification inbox created asynchronously post-commit
9. **`audit_logs`** — Schema ready for admin/system change tracking

---

## 🌐 REST API Endpoints

### Auth (`/api/auth`)
| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| `POST` | `/api/auth/login` | Public | Verify BCrypt credentials & return signed JWT |
| `GET` | `/api/auth/me` | Authenticated | Return `userId`, `email`, and `role` from verified JWT |
| `POST` | `/api/auth/change-password` | Authenticated | Change password & clear `must_change_password` flag |

### Admin (`/api/admin`)
| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| `POST` | `/api/admin/departments` | `ADMIN` | Create a new department |
| `GET` | `/api/admin/departments` | `ADMIN` | List all departments |
| `POST` | `/api/admin/employees` | `ADMIN` | Create Employee/Manager (enforces same department as manager) |
| `GET` | `/api/admin/employees` | `ADMIN` | List all users (without `passwordHash`) |

### Expenses & Receipts (`/api/expenses`)
| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| `GET` | `/api/expenses/categories` | Authenticated | List active expense categories |
| `POST` | `/api/expenses` | Authenticated | Submit claim (policy-validated, atomic transaction, post-commit notification) |
| `GET` | `/api/expenses` | Authenticated | List logged-in user's own expenses |
| `GET` | `/api/expenses/{id}` | Owner / Assigned Mgr / Admin | View single expense details |
| `PUT` | `/api/expenses/{id}/withdraw` | Owner | Withdraw a `PENDING` expense |
| `GET` | `/api/expenses/{id}/history` | Owner / Assigned Mgr / Admin | View approval history timeline |
| `POST` | `/api/expenses/{id}/receipts` | Owner | Upload binary receipt (`Content-Type`, `X-Filename`, max 5 MB, magic bytes) |
| `GET` | `/api/expenses/{id}/receipts` | Owner / Assigned Mgr / Admin | List receipt metadata |
| `GET` | `/api/expenses/{id}/receipts/{receiptId}` | Owner / Assigned Mgr / Admin | Download receipt file |

### Manager (`/api/manager`)
| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| `GET` | `/api/manager/expenses/pending` | `MANAGER` / `ADMIN` | List pending claims strictly for assigned direct reports |
| `PUT` | `/api/manager/expenses/{id}/approve` | Assigned `MANAGER` | Approve claim (same dept only, no self-approval, atomic tx) |
| `PUT` | `/api/manager/expenses/{id}/reject` | Assigned `MANAGER` | Reject claim (**mandatory comment required**, atomic tx) |

### Notifications & Reports (`/api/notifications`, `/api/reports`)
| Method | Endpoint | Access | Description |
|--------|----------|--------|-------------|
| `GET` | `/api/notifications` | Authenticated | View personal in-app notifications |
| `PUT` | `/api/notifications/{id}/read` | Owner | Mark notification as read |
| `GET` | `/api/reports/expenses` | `ADMIN` | Async summary by status (`Callable` + `Future`) |
| `GET` | `/api/reports/departments` | `ADMIN` | Async department-wise totals (`JOIN`) |
| `GET` | `/api/reports/categories` | `ADMIN` | Async category-wise totals (`JOIN`) |

---

## 🧪 Testing & Verification

### Automated JUnit 5 Tests (`8/8` passing)
- **`SecurityAndLifecycleTest` (4 unit tests):** BCrypt hash/verify, JWT generation/verification & tampered-token rejection, RBAC role gating, and `ExpenseStatus` transition rules.
- **`DatabaseIntegrationTest` (4 integration tests):** Live MySQL connectivity, seeded admin lookup, seeded categories/policies read, and uncommitted `INSERT` + `rollback()` ACID verification.

### Manual Postman End-to-End Scenarios Verified
- Admin, Manager (IT), Employee (IT), and Manager (Sales) login & RBAC
- First-login password change
- Valid expense submission (`201`) & policy limit violation (`422`)
- Unauthorized role access (`403`) & cross-department manager approval/receipt download blocked (`403`)
- Rejection without comment blocked (`400`)
- Approval with comment (`200`), immutable `approval_history`, post-commit async notifications, and live async reports
- Binary receipt upload (`201`) & authorized download (`200`)
- Structured `MDC` `[reqId=...]` console logs matching `X-Request-Id` response headers

---

## ⚙️ How to Run Locally

1. Ensure **Java 21**, **Maven**, and **MySQL 8+** are installed.
2. Create the `expense_management_db` database and tables (using the SQL schema).
3. Copy `src/main/resources/application.properties.example` to `src/main/resources/application.properties` and enter your local MySQL credentials.
4. *(Optional)* Set environment variables: `APP_ENV`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `EMS_JWT_SECRET`.
5. Run `ExpenseManagementApplication.java` from Eclipse (or `mvn compile exec:java`).
6. Default seeded admin (created on first launch): `admin@company.com` / `Admin@123`.

---

## 🛣 Roadmap

- [x] Core Auth, JWT, BCrypt & RBAC with department/manager isolation
- [x] Expenses, Policies, Atomic Transactions & Approval History
- [x] Secure Binary Receipt Upload & Download
- [x] Async Notifications (`Runnable`) & Async Reports (`Callable` / `Future`)
- [x] Structured `MDC` Request-ID Logging & Profile Config
- [x] JUnit 5 Unit & MySQL Integration Tests
- [ ] Wire custom exception hierarchy directly into all services
- [ ] Add `PUT /api/expenses/{id}` (edit pending), Admin category/policy/user-update APIs & `audit_logs` writes
- [ ] Dockerize app + MySQL with Docker Compose
- [ ] Add SMTP email delivery & frontend dashboard

---

## 👨‍💻 Author

**Vedula Sriram**  
Java Backend Developer  
[GitHub](https://github.com/vedulasriram) | [LinkedIn](https://www.linkedin.com/in/vedulasriram/)