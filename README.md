# CampuSphere — Centralized Campus Event Registration & Participation Management Platform

**Institution:** Bengal College of Engineering and Technology (BCET)  
**Tagline:** *One Campus. A World of Experiences.*  
**Technology Stack:** Java 21 LTS, Spring Boot 3.5, Spring MVC, Spring Security, Spring Data JPA (Hibernate), Thymeleaf, MySQL 8.x, Flyway, Apache POI, OpenPDF, Apache Maven

---

## 1. Project Overview

CampuSphere is a full-stack, institutional event registration, club governance, participant management, attendance tracking, and reporting platform built exclusively for **Bengal College of Engineering and Technology (BCET)**. It replaces manual forms and spreadsheets with a concurrency-safe, role-governed Java web application backed by MySQL 8.x and styled with the **Soft Heritage: Refined Edition** design system.

---

## 2. Core Features

- **Public Institutional Portal:** Responsive homepage (*"Where Campus Connects."*) with live database-backed metrics, featured upcoming events, event search & category/club/status filtering, club directory, upcoming timeline, and public club onboarding.
- **Role-Based Portals (3 Roles):**
  - **Super Admin:** Platform-wide KPIs, club onboarding approval/rejection, direct club configuration, coordinator access control, student management, event oversight, registration monitoring, audit logs, configurable platform settings, and platform/club/event PDF, Excel (`.xlsx`), and CSV exports.
  - **Club Chief Coordinator (SCO Dashboard):** Strictly scoped to their own assigned club at the service and database query level. Manage club profile & logo, create/draft/publish/edit/cancel events, manage registration capacity & deadlines, filter/paginate/export participants, mark single/bulk attendance, and generate Before/During/After event & club reports.
  - **Student:** Verified registration (with Super Admin-configurable email domains/whitelist), browse & search events, concurrency-safe one-click registration with unique reference ID (`CS-YYYY-EVT-XXXXXX`), registration pass, cancellation when permitted, participation & attendance history, and in-app/email notifications.
- **Streamlined Club Onboarding & Direct Password Setup:** Clubs applying through `/clubs/register` set their Chief Coordinator login password directly during registration (`V2__club_onboarding_password.sql`), activating SCO Dashboard login immediately upon Super Admin approval. Admin-created clubs and legacy pending accounts retain secure token activation via `/auth/activate-coordinator`.
- **Concurrency-Safe Registration Engine:** Uses `@Lock(LockModeType.PESSIMISTIC_WRITE)` row-level database locking on the target `Event` inside `READ_COMMITTED` transactions plus database unique and check constraints to guarantee zero overbooking and zero duplicate registrations.
- **Automated Event Lifecycle Scheduler:** Automatically transitions published events when registration windows open/close, marks ongoing/completed events, and sends 24-hour reminders.
- **Security Hardening:** BCrypt (strength 12) password hashing, CSRF protection, failed-login account lockout, server-side input sanitization, CSV formula-injection neutralization, image MIME/extension/binary validation, IDOR enforcement, and immutable audit logging.

---

## 3. Technology Stack

| Layer | Technology |
| :--- | :--- |
| Language & Runtime | Java 21 LTS (`--release 21`) |
| Backend Framework | Spring Boot 3.5.x, Spring MVC, Spring Security 6, Spring Data JPA, Hibernate ORM, Bean Validation |
| Presentation | Thymeleaf, HTML5, CSS3 (**Soft Heritage** design system: Plus Jakarta Sans & Inter), Vanilla JavaScript (zero Node.js build chain) |
| Database & Migrations | MySQL 8.x (with H2 `MODE=MySQL` local profile), HikariCP, Flyway (`V1__init_schema.sql`, `V2__club_onboarding_password.sql`) |
| Email | Spring Boot Mail (SMTP configurable; safe dev fallback when disabled) |
| Reporting & Exports | Apache POI 5.3.0 (`.xlsx`), OpenPDF 2.0.3 (`.pdf`), RFC-4180 CSV |
| Testing | JUnit 5, Spring Boot Test, MockMvc, Spring Security Test, H2 (`MODE=MySQL`) |
| Build & Packaging | Apache Maven & Maven Wrapper (`./mvnw`) |

---

## 4. Application Architecture

```mermaid
flowchart TB
    Browser["Browser (HTML5 / CSS3 / Vanilla JS)"] --> Filter["Spring Security Filter Chain (CSRF, RBAC, Session Fixation)"]
    Filter --> Controllers["Spring MVC Controllers (Public, Auth, Student, Coordinator, Admin, Uploads)"]
    Controllers --> Services["Transactional Service Layer (Auth, Club, Event, Registration, Attendance, Report, Audit)"]
    Services --> Repositories["Spring Data JPA Repositories (Pessimistic Locking & Scoped Queries)"]
    Repositories --> MySQL[("MySQL 8.x Database + Flyway")]
    Services --> Reporting["ReportExportService (OpenPDF / Apache POI / CSV)"]
    Services --> Storage["FileStorageService (Validated Image Storage)"]
    Services --> Mail["EmailService (Spring Mail / Dev Logger)"]
    Scheduler["EventLifecycleScheduler"] --> Services
```

### Package Structure

```text
com.campussphere
├── config          # SecurityConfig, SuperAdminBootstrapRunner
├── controller      # Public, Auth, Student, Coordinator, Admin, Notification, Upload
├── dto             # Validated form DTOs and read-only report records
├── entity          # 11 normalized JPA entities
├── enums           # Roles, statuses, categories, report stages
├── exception       # Custom domain exceptions & GlobalExceptionHandler
├── mapper          # Entity-to-DTO mappers
├── notification    # EmailService
├── reporting       # ReportExportService (PDF, Excel, CSV)
├── repository      # Spring Data JPA repositories
├── scheduler       # EventLifecycleScheduler
├── security        # CustomUserDetails, LoginAttemptService, handlers, SecurityUtils
├── service         # Service interfaces
├── service.impl    # Transactional business logic & authorization checks
└── util            # InputSanitizer, SlugUtil, RequestIpUtil
```

---

## 5. Database Design & ER Diagram

```mermaid
erDiagram
    USERS ||--o| STUDENT_PROFILES : has
    USERS ||--o| CLUBS : coordinates
    USERS ||--o{ EMAIL_VERIFICATION_TOKENS : owns
    USERS ||--o{ NOTIFICATIONS : receives
    USERS ||--o{ AUDIT_LOGS : triggers
    CLUB_ONBOARDING_REQUESTS }o--o| CLUBS : creates
    CLUBS ||--o{ EVENTS : organizes
    EVENTS ||--o{ EVENT_REGISTRATIONS : receives
    USERS ||--o{ EVENT_REGISTRATIONS : submits
    EVENT_REGISTRATIONS ||--o| ATTENDANCES : tracks
    USERS ||--o{ ATTENDANCES : marks
    USERS ||--o{ PLATFORM_SETTINGS : updates
```

Schema migrations are managed by Flyway in `src/main/resources/db/migration/V1__init_schema.sql` and `src/main/resources/db/migration/V2__club_onboarding_password.sql`.

---

## 6. Role & Permission Matrix

| Capability | Public | Student | Club Coordinator | Super Admin |
| :--- | :---: | :---: | :---: | :---: |
| Browse published events & active clubs | Yes | Yes | Yes | Yes |
| Submit club onboarding request | Yes | Yes | No | No |
| Register / cancel own event registration | No | Yes | No | No |
| View own participation & attendance | No | Yes | No | No |
| Edit club profile & create/publish events | No | No | Own Club Only | Oversight |
| View participants & mark attendance | No | No | Own Club Only | All Events |
| Export event / club reports (PDF/XLSX/CSV) | No | No | Own Club Only | All |
| Approve/reject clubs & toggle club/user status | No | No | No | Yes |
| Platform reports, audit logs & settings | No | No | No | Yes |

---

## 7. Route & Endpoint Summary

- **Public:** `GET /`, `GET /events`, `GET /events/{id}`, `GET /clubs`, `GET /clubs/{slug}`, `GET/POST /clubs/register`, `GET /about`, `GET /contact`
- **Authentication:** `GET/POST /auth/login`, `GET/POST /auth/register`, `GET /auth/verify-email`, `POST /auth/resend-verification`, `GET/POST /auth/activate-coordinator`, `POST /auth/logout`
- **Student (`/student/**`):** `GET /student/dashboard`, `POST /student/events/{id}/register`, `GET /student/registrations`, `GET /student/registrations/{id}`, `POST /student/registrations/{id}/cancel`, `GET/POST /student/profile`, `POST /student/password`
- **Coordinator (`/coordinator/**`):** `GET /coordinator/dashboard`, `GET/POST /coordinator/club`, `GET /coordinator/events`, `GET/POST /coordinator/events/new`, `GET/POST /coordinator/events/{id}/edit`, `POST /coordinator/events/{id}/publish|close-registration|reopen-registration|cancel`, `GET /coordinator/events/{id}/participants`, `POST /coordinator/events/{id}/attendance`, `POST /coordinator/events/{id}/attendance/bulk`, `GET /coordinator/events/{id}/participants/export`, `GET /coordinator/reports`, `GET /coordinator/reports/club/export`, `GET /coordinator/reports/event/{id}/export`, `GET/POST /coordinator/settings`
- **Super Admin (`/admin/**`):** `GET /admin/dashboard`, `GET/POST /admin/clubs`, `GET /admin/onboarding`, `POST /admin/onboarding/{id}/approve|reject`, `GET /admin/students`, `GET /admin/events`, `GET /admin/registrations`, `GET /admin/reports`, `GET /admin/reports/export`, `GET /admin/audit-logs`, `GET/POST /admin/settings`
- **Health Check:** `GET /actuator/health`

---

## 8. Prerequisites

- Java 21 LTS (or newer JDK targeting Java 21)
- MySQL 8.x (local installation or Docker via `docker-compose.yml`)
- Maven Wrapper (`./mvnw` included in repository)

---

## 9. MySQL Configuration

Using Docker Compose:

```bash
docker compose up -d mysql
```

Or using an existing MySQL 8.x server:

```sql
CREATE DATABASE campussphere CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'campussphere'@'localhost' IDENTIFIED BY 'your_secure_password';
GRANT ALL PRIVILEGES ON campussphere.* TO 'campussphere'@'localhost';
FLUSH PRIVILEGES;
```

Flyway runs `V1__init_schema.sql` automatically on startup (`spring.jpa.hibernate.ddl-auto=validate`).

---

## 10. Environment Variables

Copy `.env.example` to `.env` (never commit `.env`) and configure:

| Variable | Description | Example |
| :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Active profile (`local`, `dev`, or `prod`) | `dev` |
| `SERVER_PORT` | HTTP port | `8080` |
| `APP_BASE_URL` | Public base URL for verification links | `http://localhost:8080` |
| `DB_HOST`, `DB_PORT`, `DB_NAME` | MySQL host, port, database | `localhost`, `3306`, `campussphere` |
| `DB_USERNAME`, `DB_PASSWORD` | MySQL credentials | `campussphere`, `...` |
| `SUPER_ADMIN_EMAIL` | Initial Super Admin email (bootstrapped once) | `admin@bcet.example.edu` |
| `SUPER_ADMIN_PASSWORD` | Initial Super Admin password (never hardcoded) | `StrongPass#2026!` |
| `SUPER_ADMIN_NAME` | Initial Super Admin display name | `BCET Platform Administrator` |
| `APP_UPLOAD_DIR` | Local directory for logos & posters | `./uploads` |
| `APP_MAIL_ENABLED` | Enable SMTP email delivery (`false` logs links safely) | `false` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP server details when enabled | `smtp.example.com` |
| `SESSION_COOKIE_SECURE` | Set `true` behind HTTPS in production | `true` |

---

## 11. Running the Application & Initial Super Admin Setup

### Option A: Quick Local Preview (`local` profile — no MySQL required)

Uses a local file-backed H2 database (`./data/campussphere-local` in MySQL compatibility mode) on port `8081` with email disabled (`[AUTH-LINK]` and `[MAIL-DEV-LOG]` printed safely in logs/UI):

```bash
SPRING_PROFILES_ACTIVE=local \
SUPER_ADMIN_EMAIL=admin@bcet.local \
SUPER_ADMIN_PASSWORD='YourStrongPassword#2026!' \
SUPER_ADMIN_NAME="BCET Super Admin" \
./mvnw spring-boot:run
```

Then open `http://localhost:8081`.

### Option B: Standard MySQL Mode (`dev` / `prod`)

1. Export or source your `.env` variables:
   ```bash
   set -a; source .env; set +a
   ```
2. Start the application:
   ```bash
   ./mvnw spring-boot:run
   ```
3. On first startup, `SuperAdminBootstrapRunner` checks if any `SUPER_ADMIN` exists; if none exists and `SUPER_ADMIN_EMAIL` / `SUPER_ADMIN_PASSWORD` are set, it securely creates the initial Super Admin using BCrypt.
4. Log in at `/auth/login`, open `/admin/settings` to configure `allowed_email_domains` (or keep open/whitelist specific addresses), and approve or configure official BCET clubs dynamically via `/admin/onboarding` or `/admin/clubs/new`.

---

## 12. Testing Instructions

Automated tests (10 tests across `SecurityAndMvcTests` and `CampuSphereIntegrationTests`) run against an isolated H2 MySQL-mode database (`src/test/resources/application-test.yml`) with Flyway migrations enabled:

```bash
./mvnw test
```

If building offline with cached dependencies:

```bash
./mvnw -o -Daether.syncContext.named.factory=noop clean package
```

Test suites verify:
- Student registration, duplicate email/student ID prevention, and email verification tokens.
- Club onboarding submission (including direct coordinator password setup), Super Admin approval/rejection, and coordinator token activation fallback.
- IDOR prevention (Coordinator B cannot read, edit, cancel, or inspect participants of Club A's events).
- Draft event invisibility, event publication, cancellation, registration cancellation, and attendance marking.
- Multi-threaded concurrent registration under capacity limits (10 concurrent requests for 3 seats -> exactly 3 confirmed, 7 rejected, zero overbooking).
- PDF, Excel (`.xlsx`), and CSV report generation.
- Spring Security RBAC and login/logout flows via `MockMvc`.

---

## 13. Production Build & Deployment

Build the executable JAR:

```bash
./mvnw clean package
```

Run in production (`prod` profile):

```bash
java -jar target/campussphere-1.0.0.jar --spring.profiles.active=prod
```

Production checklist:
- **Database:** Provision MySQL 8.x (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `DB_USE_SSL=true`); Flyway applies all migrations automatically on startup.
- **HTTPS & Cookies:** Terminate TLS at Nginx/Caddy or your load balancer and keep `SESSION_COOKIE_SECURE=true` (default in `application-prod.yml`). Match reverse-proxy body limits (e.g., `client_max_body_size 10m;`) to Spring's `5MB`/`6MB` upload limits.
- **Persistent File Storage:** Mount persistent disk/volume storage at `APP_UPLOAD_DIR` so uploaded club logos and event posters survive container restarts or redeployments.
- **Base URL & Mail:** Set `APP_BASE_URL` to your public HTTPS URL and configure SMTP (`APP_MAIL_ENABLED=true`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`).
- **Health Probe:** Wire `GET /actuator/health` to your readiness/liveness probe.

---

## 14. Important Institutional Assumptions

- Because the names, logos, social links, and coordinators of the five BCET clubs are to be supplied separately, **no club names or coordinator details are hardcoded or invented**. All clubs are configured dynamically by the Super Admin or onboarded via `/clubs/register`.
- `allowed_email_domains` defaults to unrestricted in `V1__init_schema.sql` so no unconfirmed college domain is assumed; the Super Admin can restrict allowed domains or whitelist addresses anytime under `/admin/settings`.
