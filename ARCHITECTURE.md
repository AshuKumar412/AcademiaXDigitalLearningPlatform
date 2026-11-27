# AcademiaX – System Architecture

## Overview
AcademiaX is a higher-education course enrollment and tuition processing platform built on a 7-service Spring Boot 4.1.1 / Spring Cloud 2025.1.3 microservices architecture with a React + Vite + Tailwind CSS SPA frontend.

## Service Topology
- **React Frontend (`frontend/`)**: Single-page application communicating exclusively with `api-gateway` via `VITE_API_BASE_URL`.
- **API Gateway (`:8080`)**: Edge router, JWT signature verifier, forged-header sanitizer, and configurable CORS (`CORS_ALLOWED_ORIGINS`).
- **Eureka Server (`:8761`)**: Service discovery registry (`AUTH-SERVICE`, `USER-SERVICE`, `COURSE-SERVICE`, `ENROLLMENT-SERVICE`, `PAYMENT-SERVICE`).
- **Auth Service (`:8081`)**: Student/Instructor registration, Gmail SMTP 6-digit OTP verification, admin instructor approval, BCrypt hashing, and JWT issuance.
- **User Service (`:8082`)**: Student/Instructor profiles and identity resolution.
- **Course Service (`:8083`)**: Course catalog, instructor validation, atomic seat reservation/release, and search/filter/pagination.
- **Enrollment Service (`:8084`)**: Saga orchestrator, student dashboard aggregation, and persistent Notification Center.
- **Payment Service (`:8085`)**: Idempotent tuition processing, Saga confirmation, and OpenPDF fee receipt generation.
- **PostgreSQL (`academiax_db`)**: Persistent relational store (`auth_users`, `email_otps`, `users`, `courses`, `enrollments`, `notifications`, `payments`).
