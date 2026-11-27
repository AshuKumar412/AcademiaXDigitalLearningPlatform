# AcademiaX Deployment Guide (Render + Vercel)

## 1. Prerequisites
- GitHub Repository: `https://github.com/AshuKumar412/AcademiaXDigitalLearningPlatform.git`
- Render account (for PostgreSQL + 7 Spring Boot Docker services)
- Vercel account (for React + Vite frontend)

---

## 2. Backend Deployment on Render

### Step A: PostgreSQL Database
1. In Render Dashboard, create a **PostgreSQL** instance (`academiax-db`).
2. Copy the **Internal Database URL** host/port/database and credentials.
3. Construct the JDBC URL for all services:
   `jdbc:postgresql://<INTERNAL_HOST>:5432/<DATABASE_NAME>`

### Step B: Deploy Services in Dependency Order
A `render.yaml` Blueprint is included at the repository root. You can either use **New → Blueprint** or deploy services individually as **Docker Web Services**:

1. **eureka-server** (`rootDir: eureka-server`, port `8761`, health check `/actuator/health`)
2. **auth-service** (`rootDir: auth-service`, port `8081`)
3. **user-service** (`rootDir: user-service`, port `8082`)
4. **course-service** (`rootDir: course-service`, port `8083`)
5. **enrollment-service** (`rootDir: enrollment-service`, port `8084`)
6. **payment-service** (`rootDir: payment-service`, port `8085`)
7. **api-gateway** (`rootDir: api-gateway`, port `8080`, public entry point)

### Step C: Required Environment Variables
Set the following across the Spring Boot services:
- `DB_URL`: `jdbc:postgresql://<RENDER_PG_HOST>:5432/academiax_db`
- `DB_USERNAME`: Render Postgres username
- `DB_PASSWORD`: Render Postgres password
- `EUREKA_SERVER_URL`: `http://academiax-eureka:8761/eureka/` (or your Eureka Render private/public URL)
- `JWT_SECRET`: Identical 32+ character secret across `api-gateway`, `auth-service`, `user-service`, `course-service`, `enrollment-service`, and `payment-service`.
- `CORS_ALLOWED_ORIGINS` (on `api-gateway`): `https://your-vercel-app.vercel.app,http://localhost:5173`

> **Render Free-Tier Limitations:**
> Render free web services provide 512 MB RAM and spin down after 15 minutes of inactivity. Running 7 Java 25 Spring Boot JVMs on free instances may cause slow cold-starts or Eureka registration delays. For reliable production operation, use Render Starter/Standard instances or deploy the included `docker-compose.yml` on a single cloud VM (e.g., 4 GB+ RAM).

---

## 3. Frontend Deployment on Vercel

1. Import `https://github.com/AshuKumar412/AcademiaXDigitalLearningPlatform` in **Vercel**.
2. Configure Build Settings:
   - **Root Directory**: `frontend`
   - **Framework Preset**: `Vite`
   - **Install Command**: `npm install`
   - **Build Command**: `npm run build`
   - **Output Directory**: `dist`
3. Add Environment Variable:
   - `VITE_API_BASE_URL=https://YOUR-RENDER-API-GATEWAY-URL.onrender.com`
4. SPA routing fallback is pre-configured in `frontend/vercel.json`.
5. After Vercel assigns your production URL, add it to `CORS_ALLOWED_ORIGINS` on `academiax-gateway` in Render.
