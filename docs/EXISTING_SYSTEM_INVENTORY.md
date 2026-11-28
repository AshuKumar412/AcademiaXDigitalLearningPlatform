# AcademiaX – Existing System Inventory (Baseline Audit)

**Inspected at:** 2026-11-28  
**Architecture:** Spring Boot 4.1.1 / Spring Cloud 2025.1.3 Microservices + PostgreSQL 18 (`academiax_db`) + React 19 / Vite 8 / Tailwind CSS 4

---

## 1. Microservices & Ports

| Service | Port | Responsibility | DB Tables Owned |
|---|---|---|---|
| `eureka-server` | `8761` | Netflix Eureka Service Discovery | None |
| `api-gateway` | `8080` | Spring Cloud Gateway MVC, CORS, JWT validation, header sanitization (`X-User-Id`, `X-User-Role`) | None |
| `auth-service` | `8081` | Registration, Email OTP, Login, JWT issuance, Instructor approval | `auth_users`, `email_otps` |
| `user-service` | `8082` | Academic user profiles | `users` |
| `course-service` | `8083` | Course catalog, search/filter, seat count management | `courses` |
| `enrollment-service` | `8084` | Enrollments, Saga orchestration, Student Dashboard, Notifications | `enrollments`, `notifications` |
| `payment-service` | `8085` | Payments, OpenPDF fee receipts | `payments` |
| `frontend` | `5173` (dev) | React SPA communicating via `VITE_API_BASE_URL` (`http://localhost:8080`) | `localStorage` (`token`, `user`) |

---

## 2. Entities, Relations & Statuses

- **`AuthUser` (`auth_users`)**: `id`, `username`, `email`, `password` (BCrypt), `role` (`STUDENT`, `INSTRUCTOR`, `ADMIN`), `fullName`, `studentId`, `instructorId`, `department`, `enabled`, `accountStatus` (`PENDING_VERIFICATION`, `PENDING_APPROVAL`, `ACTIVE`, `REJECTED`).
- **`EmailOtp` (`email_otps`)**: `id`, `email`, `otpHash` (SHA-256 salted), `purpose` (`REGISTRATION`), `expiresAt` (5 min), `attempts` (max 5), `invalidated`, `verifiedAt`, `createdAt`.
- **`User` (`users`)**: `id`, `userId`, `name`, `email` (unique), `phone`, `role`, `department`, `studentId`, `instructorId`. *No automatic sync from `auth-service` on OTP registration.*
- **`Course` (`courses`)**: `id`, `title`, `instructor`, `instructorId`, `capacity`, `enrolledCount`, `status` (`OPEN` / `CLOSED`), `enrollmentDeadline`, `category`. *Missing: `description`, `price`, `syllabus`, `duration`, `thumbnail`, `featured`, `approvalStatus` (`DRAFT`/`SUBMITTED`/`APPROVED`/`PUBLISHED`/`REJECTED`), `rejectionReason`, `availableSeats` column/versioning.*
- **`Enrollment` (`enrollments`)**: `id`, `studentId` (String), `courseId` (Long), `status` (`PENDING_PAYMENT`, `ENROLLED`, `PAYMENT_FAILED`, `CANCELLED`, `COMPLETED`), `seatReserved`, `idempotencyKey`, `failureReason`, `createdAt`, `updatedAt`.
- **`Notification` (`notifications`)**: `id`, `recipientId`, `title`, `message`, `type`, `eventKey` (unique dedup), `isRead`, `createdAt`.
- **`Payment` (`payments`)**: `id`, `enrollmentId`, `amount`, `paymentStatus`, `idempotencyKey`, `transactionId`, `paymentMethod` (`CARD` default), `receiptNumber`, `createdAt`, `updatedAt`. *Currently simulated; no `MANUAL_UPI` proof/verification or `RAZORPAY` provider abstraction.*

---

## 3. Payment Provider & Email Setup

- **Payment Provider:** Currently no provider abstraction (`PaymentProvider` missing); `PaymentService` simulates payment outcomes (`SUCCESS`/`FAILED` via `testScenario`). No `MANUAL_UPI`, no `PaymentProof`, no `PaymentVerification`, no `PlatformSettings`.
- **Email Setup:** `auth-service` uses `spring-boot-starter-mail` with Gmail SMTP (`smtp.gmail.com:587`, `MAIL_USERNAME`, `MAIL_PASSWORD` env var). Currently sends registration OTP emails only.

---

## 4. Known Bugs & Gaps Identified Before Changes

1. **CRITICAL — "Students can only enroll themselves" (Phase 1):**
   - `frontend/src/pages/CourseCatalogPage.jsx` line 154 sends `studentId: profile?.studentId || profile?.userId || user?.username` in `POST /enrollments`.
   - `auth-service` issues JWT with `subject = username` (which is normalized email for OTP users) and `userId = username` (when `generateToken(username, role)` is called without numeric `id`), NOT `profile.studentId`.
   - `EnrollmentService.createEnrollment()` compares `request.getStudentId()` against `auth.getName()` / `claims.get("userId")` / `claims.get("id")` → mismatch throws `AccessDeniedException("Students can only enroll themselves")` (403).
   - Additionally, OTP-registered students in `auth_users` do not have a row in `users` (`user-service`), so `userClient.existsById(studentId)` returns `false` and blocks enrollment.
2. **Gateway & Security Gaps:**
   - Downstream services (`8081`–`8085`) accept direct calls if someone bypasses `8080` (no `X-Internal-*` shared secret/service-to-service enforcement).
   - No `GET /courses` public access without login (`SecurityConfig` in Gateway & `course-service` require JWT for `/courses/**`).
   - JWT access tokens currently have 7-day expiration (`604800000 ms`), no refresh token rotation, and `accountStatus` is not re-checked on protected requests after token issuance.
   - `EnrollmentController.updateEnrollment` / `PaymentController` / `CourseController` lack `@PreAuthorize` + strict object-level ownership on several endpoints.
3. **Marketplace & Feature Gaps:**
   - No public marketplace browsing without login (`DRAFT`/`PUBLISHED` lifecycle missing).
   - No Shopping Cart (guest or persisted).
   - No `MANUAL_UPI` payment proof/UTR verification queue, `SeatReservation` with expiry, `Waitlist`, or `RAZORPAY` provider behind config flag.
   - No Course Content Access Control / lesson completion.
   - No `AuditLog`, `PlatformSettings`, `OutboxEvent`, or manual refund workflow.
