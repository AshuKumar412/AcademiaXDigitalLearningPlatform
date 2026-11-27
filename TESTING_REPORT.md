# AcademiaX – Testing Report

## 1. Backend Automated Test Suite (JUnit 5 + Mockito)

All 7 microservices compiled and passed with **0 failures, 0 errors, and 0 skipped tests** using mocked repositories/Feign clients (no production database writes during test runs):

| Microservice | Tests Run | Passed | Failures | Errors | Highlights |
|---|---|---|---|---|---|
| `eureka-server` | 1 | 1 | 0 | 0 | Context & registry health |
| `api-gateway` | 7 | 7 | 0 | 0 | JWT validation, header sanitization, public vs protected routes |
| `auth-service` | 26 | 26 | 0 | 0 | Student/Instructor registration, OTP expiry/attempts/cooldown/reuse, unverified login block, instructor approval, SMTP config failure |
| `user-service` | 16 | 16 | 0 | 0 | Identity PK uniqueness, profile ownership RBAC |
| `course-service` | 32 | 32 | 0 | 0 | Instructor validation, atomic seat reservation, search/filter/sort/pagination |
| `enrollment-service` | 23 | 23 | 0 | 0 | Saga orchestration/rollback, notifications, deduplication, ownership, student dashboard aggregation |
| `payment-service` | 21 | 21 | 0 | 0 | Idempotency, ownership, OpenPDF receipt generation & failed/pending rejection |
| **Total** | **126** | **126** | **0** | **0** | **100% Pass Rate** |

## 2. Frontend Production Build
- Command: `npm run build` (`vite build`) in `frontend/`
- Result: **Succeeded** (`2838 modules transformed`, `dist/index.html`, `dist/assets/*.css`, `dist/assets/*.js` built in `1.35s`, exit code 0).

## 3. Real Gmail SMTP Delivery Verification
- Tested STARTTLS authentication and actual email dispatch via `smtp.gmail.com:587` using `shrivastava.ashukumar2005@gmail.com` and the App Password supplied in the session environment (`MAIL_PASSWORD` passed in-memory only, never written to tracked files).
- Result: **Succeeded** (`SMTP_TEST_SUCCESS`).
