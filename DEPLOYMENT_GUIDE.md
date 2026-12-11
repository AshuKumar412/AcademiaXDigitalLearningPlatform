# AcademiaX Deployment Guide (Render + Vercel)

## 1. Prerequisites
- GitHub Repository: `https://github.com/AshuKumar412/AcademiaXDigitalLearningPlatform.git` (`main` branch)
- Render account with the **existing** Render PostgreSQL database `academiax` (Region: Oregon)
- Vercel account (for React + Vite frontend)

---

## 2. Existing Render PostgreSQL Database (`academiax`)

> **Important:** Use the already-created `academiax` Render PostgreSQL database. Do **not** create a second database or reset/drop existing tables.

- **Internal Database URL (for Render Spring Boot services in Oregon):**
  `DB_URL=jdbc:postgresql://dpg-dcdclunlot8c73ahfigg-a:5432/academiax_db`
- **External Database URL (for local pgAdmin 4 administration only):**
  Host `dpg-dcdclunlot8c73ahfigg-a.oregon-postgres.render.com`, Port `5432`, Database `academiax_db`, SSL Mode `Require`
- **Flyway Migrations:** `course-service` runs Flyway (`V0__init_courses_table.sql`, `V1__course_marketplace_columns.sql`, `V2__course_reviews.sql`) with `ddl-auto=validate`. Other JPA services use `ddl-auto=update`.

---

## 3. Backend Deployment on Render

### Step A: Deploy Services in Dependency Order
A `render.yaml` Blueprint is included at the repository root (without a `databases:` block so it connects to your existing `academiax` database). Deploy via **New → Blueprint** or create 7 **Docker Web Services** in this order:

1. **academiax-eureka** (`rootDir: eureka-server`, health check `/actuator/health`)
2. **academiax-gateway** (`rootDir: api-gateway`, health check `/actuator/health`, public entry point)
3. **academiax-auth** (`rootDir: auth-service`, health check `/actuator/health`)
4. **academiax-user** (`rootDir: user-service`, health check `/actuator/health`)
5. **academiax-course** (`rootDir: course-service`, health check `/actuator/health`)
6. **academiax-enrollment** (`rootDir: enrollment-service`, health check `/actuator/health`)
7. **academiax-payment** (`rootDir: payment-service`, health check `/actuator/health`)

Each service automatically binds to Render's injected `PORT` via `server.port=${PORT:${SERVER_PORT:<default>}}`.

### Step B: Required Environment Variables
Set the following in Render Dashboard (never commit secrets to Git):

**Database (all DB-backed services: auth, user, course, enrollment, payment):**
- `DB_URL`: `jdbc:postgresql://<INTERNAL_HOST>:5432/academiax`
- `DB_USERNAME`: Render Postgres username
- `DB_PASSWORD`: Render Postgres password

**Service Discovery (gateway, auth, user, course, enrollment, payment):**
- `EUREKA_SERVER_URL`: `https://<eureka-service>.onrender.com/eureka/`
- `EUREKA_PREFER_IP`: `false`
- `EUREKA_INSTANCE_HOSTNAME`: `<this-service>.onrender.com`
- `EUREKA_NON_SECURE_PORT_ENABLED`: `false`
- `EUREKA_SECURE_PORT_ENABLED`: `true`
- `EUREKA_SECURE_PORT`: `443`

**Auth -> User internal URL (auth-service):**
- `USER_SERVICE_URL`: `https://<user-service>.onrender.com`

**Security (gateway, auth, user, course, enrollment, payment):**
- `JWT_SECRET`: Identical strong 32+ character secret across all 6 services.
- `INTERNAL_SERVICE_SECRET`: Identical strong secret across all 6 services.

**Gmail SMTP (auth-service):**
- `MAIL_HOST=smtp.gmail.com`
- `MAIL_PORT=587`
- `MAIL_USERNAME=shrivastava.ashukumar2005@gmail.com`
- `MAIL_PASSWORD`: Gmail App Password (stored privately in Render)
- `MAIL_SMTP_AUTH=true`
- `MAIL_SMTP_STARTTLS_ENABLE=true`

**CORS (api-gateway):**
- `CORS_ALLOWED_ORIGINS`: Exact Vercel production URL (e.g., `https://your-app.vercel.app`) — no `localhost` or wildcard `*` in production.

> **Render Free-Tier Limitations:**
> Render free web services provide 512 MB RAM and spin down after 15 minutes of inactivity. Running 7 Java 25 Spring Boot JVMs on free instances may cause cold-start delays or Eureka registration timeouts. Starter/Standard plans are recommended for production.

---

## 4. Frontend Deployment on Vercel

1. Import `https://github.com/AshuKumar412/AcademiaXDigitalLearningPlatform` in **Vercel** (`main` branch).
2. Configure Build Settings:
   - **Root Directory**: `frontend`
   - **Framework Preset**: `Vite`
   - **Install Command**: `npm install`
   - **Build Command**: `npm run build`
   - **Output Directory**: `dist`
3. Add Environment Variable:
   - `VITE_API_BASE_URL=https://<your-render-api-gateway>.onrender.com`
4. SPA routing fallback is configured in `frontend/vercel.json`.
5. After Vercel deploys, copy the exact production Vercel URL and set `CORS_ALLOWED_ORIGINS` on `academiax-gateway` in Render.
