# AcademiaX – Project API Mapping

> Auto-generated from source code inspection. All endpoints verified against actual controllers.

## Architecture Overview

| Component | Service Name | Port | Eureka ID | Technology |
|-----------|-------------|------|-----------|------------|
| Service Registry | eureka-server | 8761 | — | Spring Cloud Netflix Eureka |
| API Gateway | api-gateway | 8080 | API-GATEWAY | Spring Cloud Gateway Server MVC |
| Auth Service | auth-service | 8081 | AUTH-SERVICE | Spring Boot 4.1.1, Spring Security 7 |
| User Service | user-service | 8082 | USER-SERVICE | Spring Boot 4.1.1, JPA/Hibernate |
| Course Service | course-service | 8083 | COURSE-SERVICE | Spring Boot 4.1.1, OpenFeign |
| Enrollment Service | enrollment-service | 8084 | ENROLLMENT-SERVICE | Spring Boot 4.1.1, OpenFeign, Saga |
| Payment Service | payment-service | 8085 | PAYMENT-SERVICE | Spring Boot 4.1.1, OpenFeign |

**Stack:** Java 25, Spring Boot 4.1.1, Spring Security 7, Spring Cloud 2025.x, PostgreSQL, JWT (HMAC-SHA), Eureka, OpenFeign

**Database:** Single PostgreSQL database `academiax_db` shared across services (tables: `auth_users`, `users`, `courses`, `enrollments`, `payments`)

---

## 1. Auth Service (port 8081)

| Endpoint | Method | Auth | Role | Request Body | Response Body |
|----------|--------|------|------|-------------|---------------|
| `/auth/register` | POST | ❌ Public | — | `{ username, email, password, role? }` | `{ success, message, userId, username, role }` |
| `/auth/register/student` | POST | ❌ Public | — | `{ fullName, email, password, confirmPassword, studentId?, department? }` | `OtpInitiationResponse` |
| `/auth/register/instructor` | POST | ❌ Public | — | `{ fullName, email, password, confirmPassword, instructorId?, department? }` | `OtpInitiationResponse` |
| `/auth/verify-otp` | POST | ❌ Public | — | `{ email, otp }` | `RegisterResponse` |
| `/auth/resend-otp` | POST | ❌ Public | — | `{ email }` | `OtpInitiationResponse` |
| `/auth/login` | POST | ❌ Public | — | `{ username, password }` | `{ token, username, role }` |
| `/auth/admin/pending-instructors` | GET | ✅ JWT | ADMIN | — | `PendingInstructorResponse[]` |
| `/auth/admin/instructors/{id}/approve` | POST | ✅ JWT | ADMIN | — | `PendingInstructorResponse` |
| `/auth/admin/instructors/{id}/reject` | POST | ✅ JWT | ADMIN | — | `PendingInstructorResponse` |

**Entity: `AuthUser`** → `auth_users` table
- `id` (Long, PK auto), `username`, `email`, `password` (bcrypt), `role`

**Notes:**
- Public registration restricted to STUDENT role only
- Login supports username or email as identifier
- JWT token: 7-day expiration, claims: `sub` (username), `role`, `userId`, `username`, `roles`

---

## 2. User Service (port 8082)

| Endpoint | Method | Auth | Role | Request Body | Response Body |
|----------|--------|------|------|-------------|---------------|
| `/users` | POST | ✅ JWT | ADMIN | `{ userId, name, email, phone, role, department, studentId?, instructorId? }` | `UserResponse` |
| `/users` | GET | ✅ JWT | Any | — | `UserResponse[]` |
| `/users/{userId}` | GET | ✅ JWT | Any | — | `UserResponse` |
| `/users/{userId}/exists` | GET | ✅ JWT | Any | — | `boolean` |
| `/users/{userId}` | PUT | ✅ JWT | Any | `{ name?, email?, phone?, department? }` | `UserResponse` |
| `/users/{userId}` | DELETE | ✅ JWT | Any | — | `"User deleted successfully"` |

**Entity: `User`** → `users` table
- `id` (Long, PK auto), `userId`, `name`, `email` (unique), `phone`, `role`, `department`, `studentId`, `instructorId`

**UserResponse:** `{ id, userId, name, email, phone, role, department, studentId, instructorId }`

---

## 3. Course Service (port 8083)

| Endpoint | Method | Auth | Role | Request Body | Response Body |
|----------|--------|------|------|-------------|---------------|
| `/courses` | POST | ✅ JWT | ADMIN | `{ title, instructor?, instructorId, capacity, status?, enrollmentDeadline? }` | `CourseResponse` |
| `/courses` | GET | ✅ JWT | Any | — | `CourseResponse[]` |
| `/courses/search` | GET | ✅ JWT | Any | Query: `q, instructor, category, availableOnly, sortBy, sortDir, page, size` | `CourseSearchResponse` |
| `/courses/categories` | GET | ✅ JWT | Any | — | `String[]` |
| `/courses/{id}` | GET | ✅ JWT | Any | — | `CourseResponse` |
| `/courses/by-instructor/{instructorId}` | GET | ✅ JWT | Any | — | `CourseResponse[]` |
| `/courses/{id}/reserve-seat` | POST | ✅ JWT | Internal | — | `boolean` |
| `/courses/{id}/release-seat` | POST | ✅ JWT | Internal | — | `boolean` |
| `/courses/{id}` | PUT | ✅ JWT | ADMIN | `CourseRequest` | `CourseResponse` |
| `/courses/{id}` | DELETE | ✅ JWT | ADMIN | — | `"Course deleted successfully"` |

**Entity: `Course`** → `courses` table
- `id` (Long, PK auto), `title`, `instructor` (name), `instructorId`, `capacity`, `enrolledCount` (default 0), `status` (OPEN/CLOSED), `enrollmentDeadline`

**CourseResponse:** `{ id, title, instructor, instructorId, capacity, enrolledCount, availableSeats, status, enrollmentDeadline }`

**Notes:**
- `instructorId` validated against User Service (must have INSTRUCTOR role)
- `availableSeats` = capacity - enrolledCount (computed in response)
- No `fee` or `description` fields exist

---

## 4. Enrollment Service (port 8084)

| Endpoint | Method | Auth | Role | Request Body | Response Body |
|----------|--------|------|------|-------------|---------------|
| `/enrollments` | POST | ✅ JWT | STUDENT/ADMIN | `{ studentId?, courseId, status?, idempotencyKey?, testScenario?, autoPay? }` | `EnrollmentResponse` |
| `/enrollments` | GET | ✅ JWT | Any | — | `EnrollmentResponse[]` (students see own only) |
| `/enrollments/dashboard` | GET | ✅ JWT | STUDENT/ADMIN | — | `StudentDashboardResponse` |
| `/notifications` | GET | ✅ JWT | Any | — | `Notification[]` |
| `/notifications/unread-count` | GET | ✅ JWT | Any | — | `{ unreadCount }` |
| `/notifications/{id}/read` | POST | ✅ JWT | Any | — | `Notification` |
| `/notifications/read-all` | POST | ✅ JWT | Any | — | `{ updated }` |
| `/enrollments/{id}` | GET | ✅ JWT | Any | — | `EnrollmentResponse` (ownership enforced) |
| `/enrollments/by-student/{studentId}` | GET | ✅ JWT | Any | — | `EnrollmentResponse[]` (ownership enforced) |
| `/enrollments/{id}/reconcile` | POST | ✅ JWT | ADMIN | — | `EnrollmentResponse` |
| `/enrollments/{id}/cancel` | POST | ✅ JWT | STUDENT/ADMIN | `?reason=...` | `EnrollmentResponse` |
| `/enrollments/{id}/confirm-payment` | POST | ✅ JWT | Internal | `?paymentStatus=SUCCESS` | `EnrollmentResponse` |
| `/enrollments/{id}/exists` | GET | ✅ JWT | Internal | — | `boolean` |
| `/enrollments/{id}` | PUT | ✅ JWT | ADMIN | `EnrollmentRequest` | `EnrollmentResponse` |
| `/enrollments/{id}` | DELETE | ✅ JWT | ADMIN | — | `"Enrollment deleted successfully"` |

**Entity: `Enrollment`** → `enrollments` table
- `id` (Long, PK auto), `studentId`, `courseId`, `status`, `seatReserved` (boolean), `idempotencyKey`, `failureReason`, `createdAt`, `updatedAt`

**EnrollmentResponse:** `{ id, studentId, courseId, status, seatReserved, idempotencyKey, failureReason, createdAt, updatedAt }`

**Statuses:** PENDING_PAYMENT, ENROLLED, PAYMENT_FAILED, CANCELLED, COMPLETED

**Saga Flow:**
1. Validate student (User Service) → Validate course (Course Service)
2. Check duplicate enrollment → Reserve seat (Course Service)
3. Set status = PENDING_PAYMENT
4. If `autoPay=true`: call Payment Service → update status based on result
5. Scheduled recovery worker runs every 60s for stale PENDING_PAYMENT enrollments

---

## 5. Payment Service (port 8085)

| Endpoint | Method | Auth | Role | Request Body | Response Body |
|----------|--------|------|------|-------------|---------------|
| `/payments` | POST | ✅ JWT | STUDENT/ADMIN | `{ enrollmentId, amount, paymentStatus?, idempotencyKey?, paymentMethod?, testScenario? }` | `PaymentResponse` |
| `/payments` | GET | ✅ JWT | ADMIN | — | `PaymentResponse[]` |
| `/payments/{id}` | GET | ✅ JWT | Any | — | `PaymentResponse` (ownership enforced) |
| `/payments/{id}/receipt` | GET | ✅ JWT | Any | — | `application/pdf` (SUCCESS/PAID only) |
| `/payments/by-enrollment/{enrollmentId}` | GET | ✅ JWT | Any | — | `PaymentResponse` (ownership enforced) |
| `/payments/by-idempotency/{idempotencyKey}` | GET | ✅ JWT | Any | — | `PaymentResponse` |
| `/payments/reconcile/{enrollmentId}` | POST | ✅ JWT | ADMIN | — | `PaymentResponse` |
| `/payments/{id}` | PUT | ✅ JWT | ADMIN | `PaymentRequest` | `PaymentResponse` |
| `/payments/{id}` | DELETE | ✅ JWT | ADMIN | — | `"Payment deleted successfully"` |

**Entity: `Payment`** → `payments` table
- `id` (Long, PK auto), `enrollmentId`, `amount` (BigDecimal), `paymentStatus`, `idempotencyKey` (unique), `transactionId`, `paymentMethod` (default CARD), `createdAt`, `updatedAt`

**PaymentResponse:** `{ id, enrollmentId, amount, paymentStatus, idempotencyKey, transactionId, paymentMethod, createdAt, updatedAt }`

**Statuses:** PENDING, SUCCESS, FAILED, UNKNOWN

**Notes:**
- Payment creation validates enrollment exists and is in PENDING_PAYMENT status
- Student ownership enforced by cross-checking enrollment's studentId
- Admin-only: status updates, reconciliation, delete
- After payment created, notifies Enrollment Service via `/enrollments/{id}/confirm-payment`

---

## API Gateway Routing (port 8080)

| Path Prefix | Target Service | Eureka ID |
|-------------|---------------|-----------|
| `/auth/**` | auth-service | AUTH-SERVICE |
| `/users/**` | user-service | USER-SERVICE |
| `/courses/**` | course-service | COURSE-SERVICE |
| `/enrollments/**` | enrollment-service | ENROLLMENT-SERVICE |
| `/payments/**` | payment-service | PAYMENT-SERVICE |

**Public Endpoints (no JWT required):**
- `/auth/**`
- `/actuator/**`
- `/gateway/**`
- `OPTIONS` requests (CORS preflight)

**All other endpoints require a valid JWT Bearer token.**

---

## Inter-Service Communication (Feign Clients)

| Source Service | Target Service | Feign Client Methods |
|---------------|---------------|---------------------|
| Course Service | User Service | `getUserById(userId)` |
| Enrollment Service | User Service | `existsById(studentId)` |
| Enrollment Service | Course Service | `getCourseById(id)`, `reserveSeat(id)`, `releaseSeat(id)` |
| Enrollment Service | Payment Service | `createPayment(request)`, `reconcilePayment(enrollmentId)` |
| Payment Service | Enrollment Service | `getEnrollmentById(id)`, `existsById(id)`, `confirmPayment(id, status)` |

All Feign clients propagate `Authorization`, `X-User-Id`, `X-User-Role` headers via `FeignClientConfig`.

---

## Database Records (Current State)

| Table | Records |
|-------|---------|
| auth_users | 1 (ADMIN: ashukumar2005) |
| users | 3 (2 STUDENT, 1 INSTRUCTOR) |
| courses | 1 (Distributed Systems, capacity 30, enrolled 1) |
| enrollments | 1 (ENROLLED, seat reserved) |
| payments | 1 (SUCCESS, ₹500.00) |

---

## Known Limitations

1. **No `fee` field on Course entity** — tuition amount is hardcoded as `tuition.default-amount=500.00` in enrollment-service
2. **No `description` field on Course entity**
3. **No academic fields** (`specialization`, `program`, `academicYear`, `semester`, `batch`) on User entity
4. **No user_id stored on Payment** — payment ownership is verified by cross-referencing enrollment's studentId
5. **Course listing requires JWT** — no public course catalog endpoint
6. **No password change or profile update** in auth-service
