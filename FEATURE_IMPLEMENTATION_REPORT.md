# AcademiaX – Feature Implementation Report

**Project:** AcademiaX – Higher Education Course Enrollment & Tuition Processing System  
**Tagline:** *Your Future. Your Courses. Your Success.*  
**Repository:** https://github.com/AshuKumar412/AcademiaXDigitalLearningPlatform.git

---

## 1. AcademiaX Branding & UI/UX Redesign
- Created scalable vector logo ([AcademiaXLogo.jsx](./frontend/src/components/AcademiaXLogo.jsx)) and updated [favicon.svg](./frontend/public/favicon.svg).
- Applied navy (`slate-900`), indigo (`indigo-600`), and clean white surfaces across Login, Registration, OTP Verification, Sidebar, Topbar, and Dashboards.
- Enforced real-data-only policy: zero fabricated students, courses, payments, or prefilled forms; loading skeletons and clean empty states throughout.

## 2. Feature 1 – Smart Course Search & Filter
- **Backend (`course-service`)**:
  - Added `category` field to `Course`, `CourseRequest`, `CourseResponse`.
  - Added JPQL `CourseRepository.searchCourses(...)` supporting case-insensitive title/instructor search, instructor filter, category filter, `availableOnly` filter, sorting (`title`, `instructor`, `capacity`, `enrolledCount`, `category`), and Spring Data `Pageable`.
  - Exposed `GET /courses/search` and `GET /courses/categories` in `CourseController`.
- **Frontend (`CourseCatalogPage.jsx`)**:
  - Connected search bar, instructor dropdown, category dropdown, sort selector, `availableOnly` toggle, clear filters, and pagination directly to `/courses/search`.

## 3. Feature 2 – Persistent Notification Center
- **Backend (`enrollment-service` + `api-gateway`)**:
  - Created `Notification` entity (`notifications` table), `NotificationRepository`, `NotificationService`, and `NotificationController` (`/notifications`, `/notifications/unread-count`, `/notifications/{id}/read`, `/notifications/read-all`).
  - Added `/notifications/**` route in `api-gateway` (`GatewayConfig`).
  - Integrated deduplicated notifications (via `referenceKey`) into `EnrollmentService` for enrollment initiation, payment confirmation, payment failure, and cancellation.
  - Enforced JWT identity ownership so users can only view/mark their own notifications.
- **Frontend (`Layout.jsx`, `NotificationsPage.jsx`)**:
  - Added navbar notification bell with live unread badge and dropdown, plus dedicated `/notifications` page.

## 4. Feature 3 – Student Dashboard with Progress Tracking
- **Backend (`enrollment-service`)**:
  - Added `StudentDashboardResponse` DTO and `GET /enrollments/dashboard` endpoint.
  - Aggregates real enrollments, active enrollments, `COMPLETED` count (never fabricated from `ENROLLED`), pending payments, and recent activity with graceful fallback if `course-service` is unreachable.
- **Frontend (`StudentDashboard.jsx`)**:
  - Displays authenticated student's name, current date, summary stat cards, Recharts status breakdown, recent notifications, quick actions, and course-wise enrollment status.

## 5. Feature 4 – Downloadable PDF Fee Receipt
- **Backend (`payment-service`)**:
  - Added OpenPDF (`com.github.librepdf:openpdf:2.0.3`), `receiptNumber` column on `payments`, `ReceiptPdfGenerator`, and `GET /payments/{id}/receipt`.
  - Enforces payment existence (404), student ownership (403), and `SUCCESS`/`PAID` status requirement (400 `InvalidReceiptRequestException` for `PENDING`/`FAILED`).
- **Frontend (`PaymentsPage.jsx`)**:
  - Added `Download Receipt` action for `SUCCESS`/`PAID` payments that downloads the verified PDF binary from `/payments/{id}/receipt`.

## 6. Secure Email OTP Registration & Instructor Approval
- **Backend (`auth-service` + `api-gateway`)**:
  - Added `spring-boot-starter-mail`, `EmailOtp` entity (`email_otps` table), `OtpEmailService` (responsive HTML template), and `AuthUser` fields (`fullName`, `studentId`, `instructorId`, `department`, `enabled`, `accountStatus`).
  - Endpoints: `POST /auth/register/student`, `POST /auth/register/instructor`, `POST /auth/verify-otp`, `POST /auth/resend-otp`, `GET /auth/admin/pending-instructors`, `POST /auth/admin/instructors/{id}/approve`, `POST /auth/admin/instructors/{id}/reject`.
  - Security: `SecureRandom` 6-digit OTP, SHA-256 salted hashing, 5-minute expiry, single-use invalidation, max 5 failed attempts lockout, 60-second resend cooldown, unverified/unapproved login blocking (`403`), and `ADMIN`-only instructor approval enforced at both Gateway and Auth Service.
- **Frontend (`LoginPage.jsx`, `AdminUsersPage.jsx`)**:
  - Dedicated Student Sign Up and Instructor Sign Up tabs, 6-box accessible OTP input with paste & keyboard navigation, countdown timer, resend cooldown, and Admin Pending Instructor Approvals panel.
