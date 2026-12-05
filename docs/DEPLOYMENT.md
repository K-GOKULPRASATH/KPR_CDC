# KPR-PIP Deployment Guide (Render + Neon Serverless PostgreSQL + Vercel)

This guide covers deploying the **KPR-PIP Platform (Sprint 6)**:
- **Backend Microservices (`backend/`, `services/aptitude-service/`, `services/compiler-service/`, `services/analytics-service/`)**: 4 Spring Boot `4.2.0` (Java `21`) Docker Web Services on **Render**
- **Databases (Neon Serverless PostgreSQL)**: `1` Neon project hosting `4` isolated databases (`kpr_pip_auth`, `kpr_pip_aptitude`, `kpr_pip_compiler`, `kpr_pip_analytics`)
- **Frontend (`frontend/`)**: Next.js `16.4.6` App Router on **Vercel** (omitted from `render.yaml`)

> **Scope Isolation:** `AI-MAT/` and `AISDOP Compiler/` remain untouched reference directories and are **not** deployed in this blueprint. Per [ADRs.md](./ADRs.md) (`ADR-005`–`ADR-023`), KPR-PIP runs as 4 dedicated Spring Boot services backed by Neon Serverless PostgreSQL and a Next.js Vercel frontend.

---

## 1. Gate 4 Pre-Deploy Security & Config Checklist

Verify every item below before marking a production release ready:

| # | Requirement | Required Value / Format | Verification Source |
| :--- | :--- | :--- | :--- |
| 1 | Disable ephemeral JWT keys | `JWT_ALLOW_EPHEMERAL_KEYPAIR=false` | `render.yaml` / Render Dashboard |
| 2 | Production RSA-2048 keypair | `JWT_PRIVATE_KEY` (PKCS#8) & `JWT_PUBLIC_KEY` (X.509), `>= 2048`-bit | Render Dashboard (`sync: false`) |
| 3 | Neon direct-endpoint JDBC URL | `DB_URL=jdbc:postgresql://<neon-direct-host>/<db_name>?sslmode=require` (no `-pooler`) | Render Dashboard (`sync: false`) |
| 4 | Bounded serverless DB pool | `DB_POOL_MAX=5`, `DB_POOL_MIN=0`, `DB_IDLE_TIMEOUT_MS=240000`, `DB_MAX_LIFETIME_MS=1800000`, `DB_KEEPALIVE_MS=300000` (`open-in-view=false`, `JPA_DDL_AUTO=validate`, `FLYWAY_ENABLED=true`) | `render.yaml` / `application.properties` |
| 5 | Strong password hashing | `BCRYPT_STRENGTH=12` | `render.yaml` |
| 6 | Block public admin signup | `ALLOW_ADMIN_REGISTRATION=false` | `render.yaml` |
| 7 | Explicit HTTPS CORS origins | `CORS_ALLOWED_ORIGINS=https://<your-frontend>.vercel.app` (no `*`) | Render Dashboard (`sync: false`) |

---

## 2. Generating RSA-2048 Keys (`JWT_PRIVATE_KEY` & `JWT_PUBLIC_KEY`)

`JwtService` signs `RS256` tokens using a **PKCS#8** RSA private key and verifies/publishes **X.509** RSA public keys (`/.well-known/jwks.json`). Never use `openssl genrsa` alone without converting to PKCS#8 (`BEGIN PRIVATE KEY`), because Java's `PKCS8EncodedKeySpec` rejects PKCS#1 (`BEGIN RSA PRIVATE KEY`).

### Generate PEM files locally (never commit `*.pem` files)
```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt_private_pkcs8.pem
openssl rsa -pubout -in jwt_private_pkcs8.pem -out jwt_public_x509.pem
```

### Extract single-line Base64 DER values for Render Dashboard
**Bash (Linux/macOS/Git Bash):**
```bash
grep -v "BEGIN\|END" jwt_private_pkcs8.pem | tr -d '\n'
echo ""
grep -v "BEGIN\|END" jwt_public_x509.pem | tr -d '\n'
echo ""
```

**PowerShell (Windows):**
```powershell
(Get-Content jwt_private_pkcs8.pem | Where-Object { $_ -notmatch 'BEGIN|END' }) -join ''
(Get-Content jwt_public_x509.pem  | Where-Object { $_ -notmatch 'BEGIN|END' }) -join ''
```

Delete the local `.pem` files after pasting the values into Render's secret environment variables (or move them outside the repository).

---

## 3. Neon Serverless PostgreSQL Setup (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`)

All four backend microservices connect to **Neon Serverless PostgreSQL** (`ADR-023`) instead of Render Managed PostgreSQL. Create **one Neon project** (recommended region: AWS Asia Pacific Singapore `aws-ap-southeast-1` to match Render `singapore`) and create **four isolated databases** inside it:
- `kpr_pip_auth` (`kpr-pip-backend`)
- `kpr_pip_aptitude` (`kpr-pip-aptitude-service`)
- `kpr_pip_compiler` (`kpr-pip-compiler-service`)
- `kpr_pip_analytics` (`kpr-pip-analytics-service`)

### Why Use Neon's Direct Endpoint (Not `-pooler`)
Neon exposes both a **direct** endpoint (`ep-xxxx.ap-southeast-1.aws.neon.tech`) and a PgBouncer transaction-pooled endpoint (`ep-xxxx-pooler...`).
- **Always use the direct endpoint in `DB_URL`** because Flyway acquires PostgreSQL session-level advisory locks during startup schema migrations (`pg_advisory_lock`), which can fail or behave unpredictably under PgBouncer transaction pooling.
- Each Spring Boot service already caps its own HikariCP pool (`DB_POOL_MAX=5`, `DB_POOL_MIN=0`, `DB_IDLE_TIMEOUT_MS=240000`, `DB_MAX_LIFETIME_MS=1800000`, `DB_KEEPALIVE_MS=300000`).

### Configure Secrets in the Render Dashboard
`render.yaml` sets `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` to `sync: false` on all four services (no `databases:` blocks or `fromDatabase:` entries). For each service, copy the **direct** connection details from Neon -> **Connection Details** and set:
- `DB_URL`: `jdbc:postgresql://<neon-direct-host>/<db_name>?sslmode=require` (replace `<db_name>` with `kpr_pip_auth`, `kpr_pip_aptitude`, `kpr_pip_compiler`, or `kpr_pip_analytics`)
- `DB_USERNAME`: Your Neon role/username
- `DB_PASSWORD`: Your Neon role password (never commit credentials into `render.yaml` or `.env`)

---

## 4. Cross-Cloud Environment Variable Matrix (Render + Vercel)

### A. Render (`kpr-pip-backend` Web Service)
| Variable | Source | Production Value |
| :--- | :--- | :--- |
| `PORT` | Render runtime | Injected automatically (`8081` fallback locally) |
| `DB_URL` | Render Dashboard (`sync: false`) | `jdbc:postgresql://<neon-direct-host>/kpr_pip_auth?sslmode=require` |
| `DB_USERNAME` | Render Dashboard (`sync: false`) | Neon database role username |
| `DB_PASSWORD` | Render Dashboard (`sync: false`) | Neon database role password |
| `DB_POOL_MAX` | `render.yaml` | `5` |
| `DB_POOL_MIN` | `render.yaml` | `0` |
| `DB_IDLE_TIMEOUT_MS` | `render.yaml` | `240000` |
| `DB_MAX_LIFETIME_MS` | `render.yaml` | `1800000` |
| `DB_KEEPALIVE_MS` | `render.yaml` | `300000` |
| `JPA_DDL_AUTO` | `render.yaml` | `validate` |
| `FLYWAY_ENABLED` | `render.yaml` | `true` |
| `JWT_ALLOW_EPHEMERAL_KEYPAIR` | `render.yaml` | `false` |
| `JWT_ISSUER` | `render.yaml` | `kpr-pip-auth` |
| `JWT_ACCESS_EXPIRATION_MS` | `render.yaml` | `900000` (15 minutes) |
| `JWT_REFRESH_EXPIRATION_MS` | `render.yaml` | `604800000` (7 days) |
| `JWT_PRIVATE_KEY` | Render Dashboard (`sync: false`) | Single-line Base64 PKCS#8 RSA-2048 private key |
| `JWT_PUBLIC_KEY` | Render Dashboard (`sync: false`) | Single-line Base64 X.509 RSA-2048 public key |
| `BCRYPT_STRENGTH` | `render.yaml` | `12` |
| `ALLOW_ADMIN_REGISTRATION` | `render.yaml` | `false` |
| `CORS_ALLOWED_ORIGINS` | Render Dashboard (`sync: false`) | `https://<your-vercel-domain>.vercel.app` (comma-separated if multiple) |

### B. Vercel (`frontend/` Project — Root Directory: `frontend`)
| Variable | Visibility | Production Value |
| :--- | :--- | :--- |
| `NEXT_PUBLIC_API_URL` | Browser + Server | `https://<your-render-backend>.onrender.com` |
| `BACKEND_API_URL` | Server-only (BFF) | `https://<your-render-backend>.onrender.com` |

---

## 5. Cross-Origin Vercel / Render Cookie & CORS Wiring (Plain English)

In production, your frontend lives on **Vercel** (`https://kpr-pip.vercel.app`) and your backend lives on **Render** (`https://kpr-pip-backend.onrender.com`). Because those are two different domains:

1. **Why we use Next.js `/api/auth/*` BFF cookies (`ADR-003`):**
   - Modern browsers block or drop cookies sent directly from `onrender.com` when the user is visiting `vercel.app` (third-party cookie restrictions). Also, Next.js server-side route guards (`frontend/proxy.ts`) cannot read `localStorage`.
   - Instead, when a user logs in, registers, refreshes, or logs out, the browser calls **its own Vercel origin** (`/api/auth/login`, `/api/auth/register`, `/api/auth/refresh`, `/api/auth/logout`).
   - Next.js server handlers (`frontend/app/api/auth/_backend.ts`) call Render (`BACKEND_API_URL`), strip `refreshToken` from the JSON returned to JavaScript, and store `refreshToken` in a **first-party** cookie (`kpr_refresh_token`) with `HttpOnly; SameSite=Lax; Secure` (when `NODE_ENV === "production"`).
   - That keeps the 7-day refresh token invisible to browser XSS scripts while letting `frontend/proxy.ts` check session presence on `/dashboard/**`, `/aptitude/**`, and `/compiler/**`.

2. **Why CORS is still required on Render (`CORS_ALLOWED_ORIGINS`):**
   - Once logged in, the 15-minute `accessToken` is kept in React memory (`frontend/lib/apiClient.ts`), and browser pages call Render directly (for example `GET https://<render-backend>/api/v1/auth/me`) with `Authorization: Bearer <accessToken>`.
   - Because that request crosses from `https://<vercel-app>` to `https://<render-backend>`, Spring Security checks `CORS_ALLOWED_ORIGINS`. If the exact Vercel origin (scheme + domain, no trailing slash) is missing, the browser blocks the response.
   - Because `frontend/app/api/auth/_backend.ts` enforces `Secure: true` in production, Vercel **must** be accessed over `https://` so browsers send `kpr_refresh_token` back to `/api/auth/refresh` and `/api/auth/logout`.

3. **Render & Neon Serverless Cold-Start Note:**
   - Render Free Web Services sleep after 15 minutes of inactivity (~15–35s JVM cold start). Neon Serverless compute also auto-suspends after 5 minutes of inactivity (~1–3s DB resume); `DB_POOL_MIN=0` and `DB_IDLE_TIMEOUT_MS=240000` allow idle Hikari connections to drain cleanly before keepalive probes (`300000` ms) wake Neon unnecessarily. Upgrade Render services to Starter tier before live student cohorts.

---

## 6. Post-Deploy Smoke Tests

Replace `BACKEND_URL` with your Render service URL (e.g. `https://kpr-pip-backend.onrender.com`) or `http://localhost:8081` locally. Use a fresh test email on each run (`smoke-<timestamp>@kpr.edu`).

### Option A: Bash (`curl` + `jq`)
```bash
set -euo pipefail
BACKEND_URL="https://kpr-pip-backend.onrender.com"
TEST_EMAIL="smoke-$(date +%s)@kpr.edu"
TEST_PASS="SmokeTest#2026"

echo "1) Health check..."
curl -fsS "$BACKEND_URL/actuator/health"
echo ""

echo "2) JWKS public key check..."
curl -fsS "$BACKEND_URL/.well-known/jwks.json" | jq '{key_count: (.keys | length), alg: .keys[0].alg, kid: .keys[0].kid}'

echo "3) Register STUDENT..."
REG_JSON=$(curl -fsS -X POST "$BACKEND_URL/api/v1/auth/register" \
  -H "Content-Type: application/json" \
  -d "{\"name\":\"Smoke Student\",\"email\":\"$TEST_EMAIL\",\"password\":\"$TEST_PASS\",\"role\":\"STUDENT\",\"department\":\"CSE\"}")
echo "$REG_JSON" | jq '{user: .user.email, role: .user.role, expiresIn: .expiresIn}'

echo "4) Login..."
LOGIN_JSON=$(curl -fsS -X POST "$BACKEND_URL/api/v1/auth/login" \
  -H "Content-Type: application/json" \
  -d "{\"email\":\"$TEST_EMAIL\",\"password\":\"$TEST_PASS\"}")
ACCESS_TOKEN=$(echo "$LOGIN_JSON" | jq -r '.accessToken')
REFRESH_TOKEN=$(echo "$LOGIN_JSON" | jq -r '.refreshToken')
echo "Login OK (accessToken length: ${#ACCESS_TOKEN})"

echo "5) Authenticated /me check..."
curl -fsS "$BACKEND_URL/api/v1/auth/me" \
  -H "Authorization: Bearer $ACCESS_TOKEN" | jq '{id, email, role, department}'

echo "6) Refresh token rotation..."
REFRESH_JSON=$(curl -fsS -X POST "$BACKEND_URL/api/v1/auth/refresh" \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\":\"$REFRESH_TOKEN\"}")
NEW_REFRESH_TOKEN=$(echo "$REFRESH_JSON" | jq -r '.refreshToken')
echo "Refresh OK (rotated token differs: $([ "$REFRESH_TOKEN" != "$NEW_REFRESH_TOKEN" ] && echo yes || echo no))"

echo "7) Logout (expects HTTP 204)..."
LOGOUT_STATUS=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$BACKEND_URL/api/v1/auth/logout" \
  -H "Content-Type: application/json" \
  -d "{\"refreshToken\":\"$NEW_REFRESH_TOKEN\"}")
echo "Logout HTTP status: $LOGOUT_STATUS"
test "$LOGOUT_STATUS" = "204"
echo "All Sprint 1 backend smoke checks passed."
```

### Option B: PowerShell (`Invoke-RestMethod`)
```powershell
$ErrorActionPreference = "Stop"
$BackendUrl = "https://kpr-pip-backend.onrender.com"
$TestEmail = "smoke-$([DateTimeOffset]::UtcNow.ToUnixTimeSeconds())@kpr.edu"
$TestPass = "SmokeTest#2026"

Write-Host "1) Health check..."
$health = Invoke-RestMethod -Method Get -Uri "$BackendUrl/actuator/health"
$health | ConvertTo-Json -Compress

Write-Host "2) JWKS public key check..."
$jwks = Invoke-RestMethod -Method Get -Uri "$BackendUrl/.well-known/jwks.json"
Write-Host "JWKS keys: $($jwks.keys.Count), alg: $($jwks.keys[0].alg), kid: $($jwks.keys[0].kid)"

Write-Host "3) Register STUDENT..."
$regBody = @{
    name       = "Smoke Student"
    email      = $TestEmail
    password   = $TestPass
    role       = "STUDENT"
    department = "CSE"
} | ConvertTo-Json
$reg = Invoke-RestMethod -Method Post -Uri "$BackendUrl/api/v1/auth/register" -ContentType "application/json" -Body $regBody
Write-Host "Registered: $($reg.user.email) ($($reg.user.role))"

Write-Host "4) Login..."
$loginBody = @{
    email    = $TestEmail
    password = $TestPass
} | ConvertTo-Json
$login = Invoke-RestMethod -Method Post -Uri "$BackendUrl/api/v1/auth/login" -ContentType "application/json" -Body $loginBody
$accessToken = $login.accessToken
$refreshToken = $login.refreshToken

Write-Host "5) Authenticated /me check..."
$me = Invoke-RestMethod -Method Get -Uri "$BackendUrl/api/v1/auth/me" -Headers @{ Authorization = "Bearer $accessToken" }
Write-Host "Current user: $($me.email) | role=$($me.role) | dept=$($me.department)"

Write-Host "6) Refresh token rotation..."
$refreshBody = @{ refreshToken = $refreshToken } | ConvertTo-Json
$refreshed = Invoke-RestMethod -Method Post -Uri "$BackendUrl/api/v1/auth/refresh" -ContentType "application/json" -Body $refreshBody
$newRefreshToken = $refreshed.refreshToken
Write-Host "Rotated refresh token differs: $($refreshToken -ne $newRefreshToken)"

Write-Host "7) Logout (expects HTTP 204)..."
$logoutBody = @{ refreshToken = $newRefreshToken } | ConvertTo-Json
$logoutResp = Invoke-WebRequest -Method Post -Uri "$BackendUrl/api/v1/auth/logout" -ContentType "application/json" -Body $logoutBody
Write-Host "Logout HTTP status: $($logoutResp.StatusCode)"
if ($logoutResp.StatusCode -ne 204) {
    throw "Expected 204 No Content from /logout, got $($logoutResp.StatusCode)"
}
Write-Host "All Sprint 1 backend smoke checks passed."
```

---

## 7. Sprint 2 Deployment (`services/aptitude-service` + `frontend/`)

### Environment Variables (`kpr-pip-aptitude-service` on Render)
| Variable | Source | Production Value |
| :--- | :--- | :--- |
| `PORT` | Render runtime | Injected automatically (`8082` fallback locally) |
| `DB_URL` | Render Dashboard (`sync: false`) | `jdbc:postgresql://<neon-direct-host>/kpr_pip_aptitude?sslmode=require` |
| `DB_USERNAME` | Render Dashboard (`sync: false`) | Neon database role username |
| `DB_PASSWORD` | Render Dashboard (`sync: false`) | Neon database role password |
| `DB_POOL_MAX` | `render.yaml` | `5` |
| `DB_POOL_MIN` | `render.yaml` | `0` |
| `DB_IDLE_TIMEOUT_MS` | `render.yaml` | `240000` |
| `DB_MAX_LIFETIME_MS` | `render.yaml` | `1800000` |
| `DB_KEEPALIVE_MS` | `render.yaml` | `300000` |
| `JPA_DDL_AUTO` | `render.yaml` | `validate` |
| `FLYWAY_ENABLED` | `render.yaml` | `true` |
| `JWT_ISSUER` | `render.yaml` | `kpr-pip-auth` |
| `JWT_PUBLIC_KEY` | Render Dashboard (`sync: false`) | Same Base64 X.509 RSA-2048 public key as `kpr-pip-backend` (**never** set `JWT_PRIVATE_KEY`) |
| `JWKS_URI` | Render Dashboard (`sync: false`) | Optional fallback `https://kpr-pip-backend.onrender.com/.well-known/jwks.json` |
| `CORS_ALLOWED_ORIGINS` | Render Dashboard (`sync: false`) | `https://<your-vercel-domain>.vercel.app` |

### Vercel (`frontend/`) Addition
- Set `NEXT_PUBLIC_APTITUDE_API_URL=https://kpr-pip-aptitude-service.onrender.com` alongside `NEXT_PUBLIC_API_URL` and `BACKEND_API_URL`.

### Post-Deploy Smoke Tests (Aptitude Service)
```bash
APTITUDE_URL="https://kpr-pip-aptitude-service.onrender.com"
curl -fsS "$APTITUDE_URL/actuator/health"
# Unauthenticated call must return 401 RFC 7807 ProblemDetail:
curl -s -o /dev/null -w "%{http_code}\n" "$APTITUDE_URL/api/v1/aptitude/tests"
```

---

## 8. Sprint 3 — Compiler & Sandbox Service (`kpr-pip-compiler-service`)

### Render Environment Matrix (`services/compiler-service` -> Port `8083`)
| Variable | Source | Purpose |
| --- | --- | --- |
| `DB_URL` | Render Dashboard (`sync: false`) | Neon direct-endpoint JDBC URL (`jdbc:postgresql://<neon-direct-host>/kpr_pip_compiler?sslmode=require`) |
| `DB_USERNAME` / `DB_PASSWORD` | Render Dashboard (`sync: false`) | Neon database credentials |
| `DB_POOL_MAX` / `DB_POOL_MIN` | `render.yaml` | `5` / `0` (Render + Neon serverless pool cap) |
| `DB_IDLE_TIMEOUT_MS` / `DB_MAX_LIFETIME_MS` / `DB_KEEPALIVE_MS` | `render.yaml` | `240000` / `1800000` / `300000` |
| `JPA_DDL_AUTO` / `FLYWAY_ENABLED` | `render.yaml` | `validate` / `true` |
| `JWT_ISSUER` | `render.yaml` | `kpr-pip-auth` |
| `JWT_PUBLIC_KEY` / `JWKS_URI` | Render Dashboard (`sync: false`) | Public key or JWKS discovery URL (**never** set `JWT_PRIVATE_KEY`) |
| `CORS_ALLOWED_ORIGINS` | Render Dashboard (`sync: false`) | Exact Vercel origin (`https://<your-vercel-domain>.vercel.app`) |
| `INTERNAL_API_KEY` | Render Dashboard (`sync: false`) | High-entropy secret for `POST /api/v1/compiler/internal/execute` (blank disables internal endpoint with `503`) |
| `SANDBOX_MAX_CONCURRENCY` | `render.yaml` | `1` (Render 512 MB safe semaphore limit) |

### Vercel (`frontend/`) Addition
- Set `NEXT_PUBLIC_COMPILER_API_URL=https://kpr-pip-compiler-service.onrender.com` alongside `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_APTITUDE_API_URL`, and `BACKEND_API_URL`.

### Post-Deploy Smoke Tests (Compiler Service)
```bash
COMPILER_URL="https://kpr-pip-compiler-service.onrender.com"
curl -fsS "$COMPILER_URL/actuator/health"
# Unauthenticated problem catalog call must return HTTP 401 RFC 7807 ProblemDetail:
curl -s -o /dev/null -w "%{http_code}\n" "$COMPILER_URL/api/v1/compiler/problems"
# Missing internal secret must return HTTP 401 (or 503 if INTERNAL_API_KEY is unset):
curl -s -o /dev/null -w "%{http_code}\n" -X POST "$COMPILER_URL/api/v1/compiler/internal/execute"
```

---

## 9. Sprint 4 — Analytics & Placement Workflows (`kpr-pip-analytics-service`)

### Render Environment Matrix (`services/analytics-service` -> Port `8084`)
| Variable | Source | Purpose |
| --- | --- | --- |
| `DB_URL` | Render Dashboard (`sync: false`) | Neon direct-endpoint JDBC URL (`jdbc:postgresql://<neon-direct-host>/kpr_pip_analytics?sslmode=require`) |
| `DB_USERNAME` / `DB_PASSWORD` | Render Dashboard (`sync: false`) | Neon database credentials |
| `DB_POOL_MAX` / `DB_POOL_MIN` | `render.yaml` | `5` / `0` (Render + Neon serverless pool cap) |
| `DB_IDLE_TIMEOUT_MS` / `DB_MAX_LIFETIME_MS` / `DB_KEEPALIVE_MS` | `render.yaml` | `240000` / `1800000` / `300000` |
| `JPA_DDL_AUTO` / `FLYWAY_ENABLED` | `render.yaml` | `validate` / `true` |
| `JWT_ISSUER` | `render.yaml` | `kpr-pip-auth` |
| `JWT_PUBLIC_KEY` / `JWKS_URI` | Render Dashboard (`sync: false`) | Public key or JWKS discovery URL (**never** set `JWT_PRIVATE_KEY`) |
| `CORS_ALLOWED_ORIGINS` | Render Dashboard (`sync: false`) | Exact Vercel origin (`https://<your-vercel-domain>.vercel.app`) |
| `INTERNAL_API_KEY` | Render Dashboard (`sync: false`) | Shared high-entropy secret matching `kpr-pip-backend`, `kpr-pip-aptitude-service`, and `kpr-pip-compiler-service` |
| `AUTH_SERVICE_URL` / `APTITUDE_SERVICE_URL` / `COMPILER_SERVICE_URL` | Render Dashboard (`sync: false`) | Upstream base URLs for incremental pull syncs |
| `ANALYTICS_SYNC_COOLDOWN_SECONDS` | `render.yaml` | `60` (single-flight sync cooldown) |
| `ANALYTICS_MAX_EXPORT_ROWS` | `render.yaml` | `10000` (streaming CSV cap) |

### Vercel (`frontend/`) Addition
- Set `NEXT_PUBLIC_ANALYTICS_API_URL=https://kpr-pip-analytics-service.onrender.com` alongside `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_APTITUDE_API_URL`, `NEXT_PUBLIC_COMPILER_API_URL`, and `BACKEND_API_URL`.

### Post-Deploy Smoke Tests (Analytics Service)
```bash
ANALYTICS_URL="https://kpr-pip-analytics-service.onrender.com"
curl -fsS "$ANALYTICS_URL/actuator/health"
# Unauthenticated overview call must return HTTP 401 RFC 7807 ProblemDetail:
curl -s -o /dev/null -w "%{http_code}\n" "$ANALYTICS_URL/api/v1/analytics/overview"
```

---

## 10. Sprint 5 — KPRIET Brand UI, Rate Limiting, Load Testing & Container Hardening

### 10.1 Brand Deployment & Frontend Container Option (`frontend/Dockerfile`)
- **Primary Hosting (Vercel):** Root directory `frontend/`, with `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_APTITUDE_API_URL`, `NEXT_PUBLIC_COMPILER_API_URL`, `NEXT_PUBLIC_ANALYTICS_API_URL`, and `BACKEND_API_URL` configured over HTTPS. Confirm KPRIET brand metadata (`KPRIET Coimbatore` tab title, `/brand/KPRIET Logo.png` favicon with `app/icon.svg` removed, `KPRIET Logo White Full Name.png` / `KPRIET Logo Dark Full Name.png` lockups, and `Barlow` / `Barlow Semi Condensed` / `Geist Mono` fonts) renders cleanly on `/` and `/login`.
- **Optional Container Deployment (`frontend/Dockerfile`):**
  - Multi-stage `node:20-alpine` image (`deps` -> `builder` -> `runner`) running as non-root `nextjs:nodejs` on `${PORT:-3000}` (`0.0.0.0`).
  - Pass `NEXT_PUBLIC_*` build arguments at image build time:
    ```bash
    docker build -f frontend/Dockerfile \
      --build-arg NEXT_PUBLIC_API_URL=https://kpr-pip-backend.onrender.com \
      --build-arg NEXT_PUBLIC_APTITUDE_API_URL=https://kpr-pip-aptitude-service.onrender.com \
      --build-arg NEXT_PUBLIC_COMPILER_API_URL=https://kpr-pip-compiler-service.onrender.com \
      --build-arg NEXT_PUBLIC_ANALYTICS_API_URL=https://kpr-pip-analytics-service.onrender.com \
      --build-arg BACKEND_API_URL=https://kpr-pip-backend.onrender.com \
      -t kpr-pip-frontend:latest frontend/
    ```
  - Container `HEALTHCHECK` uses built-in Node `fetch` against `http://127.0.0.1:${PORT:-3000}/` (no `curl` needed on Alpine).

### 10.2 Rate-Limiting Environment Matrix (`RATE_LIMIT_*`)
All four Spring Boot services enforce in-house thread-safe token-bucket rate limiting (`ADR-021`) bounded to `10,000` buckets (`300s` TTL) for Render 512 MB safety:

| Variable | `backend` (`:8081`) | `aptitude-service` (`:8082`) | `compiler-service` (`:8083`) | `analytics-service` (`:8084`) | Notes |
| :--- | :---: | :---: | :---: | :---: | :--- |
| `RATE_LIMIT_ENABLED` | `true` | `true` | `true` | `true` | Master toggle (`false` in `@ActiveProfiles("test")`) |
| `RATE_LIMIT_TRUST_FORWARDED_HEADERS` | `false` | `false` | `false` | `false` | Keep `false` by default; set `true` ONLY behind a single trusted reverse proxy |
| `RATE_LIMIT_MAX_BUCKETS` | `10000` | `10000` | `10000` | `10000` | Bounded `ConcurrentHashMap` ceiling |
| `RATE_LIMIT_BUCKET_TTL_SECONDS` | `300` | `300` | `300` | `300` | Idle bucket eviction TTL |
| `RATE_LIMIT_STANDARD_CAPACITY` | `120` | `120` | `120` | `120` | Standard route capacity |
| `RATE_LIMIT_STANDARD_REFILL_SECONDS` | `60` | `60` | `60` | `60` | Standard refill period |
| `RATE_LIMIT_STRICT_CAPACITY` | `20` | `30` | `15` | `10` | Strict tier cap per route policy |
| `RATE_LIMIT_STRICT_REFILL_SECONDS` | `60` | `60` | `60` | `60` | Strict refill period |

> **Security Note (`RATE_LIMIT_TRUST_FORWARDED_HEADERS`):** Leave `false` unless requests always traverse a single trusted proxy (such as Render's edge router) that appends the real client IP on the rightmost `X-Forwarded-For` token; otherwise unauthenticated callers can spoof `X-Forwarded-For` headers.

### 10.3 Hardened JVM & Docker Structural Checklist
Before pushing or triggering `.github/workflows/sprint-5-ci.yml`, verify:
1. `backend/Dockerfile`, `services/aptitude-service/Dockerfile`, and `services/analytics-service/Dockerfile` use `JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=50.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"`.
2. `services/compiler-service/Dockerfile` keeps `-XX:MaxRAMPercentage=35.0` alongside `-XX:InitialRAMPercentage=20.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError` so ~250+ MB stays reserved for sandbox child processes.
3. All 4 backend `.dockerignore` files exclude `target/`, `.mvn/wrapper/maven-wrapper.jar`, `.env` / `.env.*` (`!.env.example`), `*.pem`, `*.key`, `*.log`, and `*.md`.
4. `frontend/.dockerignore` excludes `node_modules/`, `.next/`, `.env` / `.env.*` (`!.env.example`), `*.log`, and `tsconfig.tsbuildinfo`.
5. `render.yaml` parses cleanly as valid YAML with zero duplicate mapping keys and zero duplicate `envVars[].key` entries per service.

### 10.4 Reproducible Load Testing (`tools/load-test/LoadTestRunner.java`)
Run the standalone Java 21 CLI from the repository root (`E:\Projects\KPR-PIP`) against booted local services (`:8081`–`:8084`) or staging targets:
```bash
# Health baseline (bypass tier)
java tools/load-test/LoadTestRunner.java \
  --url http://localhost:8081/actuator/health \
  --method GET --requests 200 --concurrency 20 --warmup 10 \
  --max-p95-ms 500 --max-5xx 0

# Strict rate-limit burst verification (expects HTTP 429 rejections and 0 5xx)
java tools/load-test/LoadTestRunner.java \
  --url http://localhost:8081/api/v1/auth/login \
  --method POST --requests 60 --concurrency 15 --warmup 0 \
  --header "Content-Type: application/json" \
  --body '{"email":"load@kpr.edu","password":"wrong"}' \
  --min-429 38 --max-5xx 0 \
  --out docs/load-test-report.md
```
In CI (`.github/workflows/sprint-5-ci.yml`), `load-test-verify` compiles `tools/load-test/LoadTestRunner.java` into `/tmp/load-test-classes` and executes `./mvnw -B -Dtest=*Load* test` across all four backend modules.

---

## 11. Sprint 6 — Neon Serverless PostgreSQL & Brand PNG Verification

1. **Neon Database Provisioning & Blueprint Sync:**
   - Verify `kpr_pip_auth`, `kpr_pip_aptitude`, `kpr_pip_compiler`, and `kpr_pip_analytics` exist in the Neon project and use Neon's **direct** endpoint (`?sslmode=require`, no `-pooler`) in `DB_URL`.
   - Confirm `render.yaml` has zero `databases:` blocks, uses `sync: false` for `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` on all four backend services, omits `frontend/`, and passes YAML + duplicate-key validation.
2. **HikariCP Serverless Pool Verification:**
   - Confirm all four services inject `DB_POOL_MAX=5`, `DB_POOL_MIN=0`, `DB_IDLE_TIMEOUT_MS=240000`, `DB_MAX_LIFETIME_MS=1800000`, and `DB_KEEPALIVE_MS=300000` (while `application-test.properties` keeps `minimum-idle=1` for H2 unit/integration tests).
3. **Frontend Brand PNG Verification (Vercel):**
   - Confirm `frontend/app/icon.svg` is absent and zero references to `/brand/*.svg` remain in `frontend/`.
   - Verify HTTP `200` on `/`, `/login`, `/brand/KPRIET%20Logo.png`, `/brand/KPRIET%20Logo%20White%20Full%20Name.png`, and `/brand/KPRIET%20Logo%20Dark%20Full%20Name.png`, and confirm full-name lockups render unclipped with clear space in `BrandHeader`.
