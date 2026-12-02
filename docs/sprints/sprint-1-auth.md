# Sprint 1: Auth Service & Core Platform

**Target Backend:** `backend/` (Spring Boot `4.2.0`, Java `21`, Port `${PORT:8081}`, Package `com.kpr.pip`, DB: `kpr_pip_auth`)  
**Target Frontend:** `frontend/modules/auth/`, `frontend/lib/`, `frontend/app/` (Next.js `16.4.6`, React `19.3.0`, Tailwind `4.3.3`)  
**Architecture Decisions:** See [docs/ADRs.md](../ADRs.md) (`ADR-001` through `ADR-006`)

---

## 1. Baseline Gap Analysis (Observed)
- **`backend/` (`pom.xml`):** Includes `spring-boot-starter-parent` `4.2.0`, `actuator`, `data-jpa`, `security`, `validation`, `webmvc`, `postgresql` (runtime), and matching `*-test` starters. **Missing:** JWT library (`jjwt` `0.12.6` or Nimbus/OAuth2 resource server), `com.h2database:h2` (`test` scope) + `application-test.properties` for `@SpringBootTest`, datasource/JPA/CORS/JWT properties in `application.properties`, and all auth domain packages.
- **`frontend/` (`package.json`):** Includes `next` `16.4.6`, `react` `19.3.0`, `tailwindcss` `4.3.3`, `eslint` `9`. **Next.js 16 Notes:** `middleware.ts` is deprecated in favor of `proxy.ts` (`export function proxy`), and `next.config.ts` enables `cacheComponents: true` + `partialPrefetching: true` (auth UI must be Client Components or wrap dynamic reads in `<Suspense>`, and clear sensitive state on logout).

---

## 2. PostgreSQL Schema (`kpr_pip_auth`)

All entities use UUID primary keys (`@GeneratedValue(strategy = GenerationType.UUID)`), `Instant` UTC timestamps (`TIMESTAMPTZ`), explicit `@Column` / `@Index` annotations, and no HTTP/JSON serialization logic.

### 2.1 `Role` Enum (`com.kpr.pip.entity.Role`)
- Values: `STUDENT`, `STAFF`, `ADMIN` (persisted as `VARCHAR(20)` via `@Enumerated(EnumType.STRING)`).

### 2.2 `users` Table (`com.kpr.pip.entity.User`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL`, `updatable=false` | JPA UUID |
| `name` | `VARCHAR(120)` | `NOT NULL` | Trimmed display name |
| `email` | `VARCHAR(255)` | `NOT NULL`, `UNIQUE` (`uk_users_email`) | Lowercased & trimmed before persist/query |
| `password_hash` | `VARCHAR(255)` | `NOT NULL` | BCrypt hash (cost `12`) |
| `role` | `VARCHAR(20)` | `NOT NULL` | `STUDENT \| STAFF \| ADMIN` |
| `department` | `VARCHAR(100)` | `NOT NULL` | E.g., `CSE`, `ECE`, `IT`, `Placement` |
| `is_active` | `BOOLEAN` | `NOT NULL`, default `true` | Supports account suspension |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, `updatable=false` | Set in `@PrePersist` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | Set in `@PrePersist` & `@PreUpdate` |

- **Indexes:** `uk_users_email` on `(email)`, `idx_users_role_department` on `(role, department)`.

### 2.3 `refresh_tokens` Table (`com.kpr.pip.entity.RefreshToken`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL`, `updatable=false` | JPA UUID |
| `user_id` | `UUID` | `NOT NULL`, `FK -> users(id) ON DELETE CASCADE` | `@ManyToOne(fetch = FetchType.LAZY)` |
| `token_hash` | `VARCHAR(64)` | `NOT NULL`, `UNIQUE` (`uk_refresh_tokens_token_hash`) | SHA-256 hex digest of raw opaque token |
| `family_id` | `UUID` | `NOT NULL` | Identifies rotation chain for reuse detection |
| `replaced_by_token_id` | `UUID` | `NULL` | Successor token ID on rotation |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL` | `now + 7 days` |
| `revoked` | `BOOLEAN` | `NOT NULL`, default `false` | Set `true` on rotation, logout, or reuse revoke |
| `revoked_at` | `TIMESTAMPTZ` | `NULL` | Revocation timestamp |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL`, `updatable=false` | Set in `@PrePersist` |

- **Indexes:** `uk_refresh_tokens_token_hash` on `(token_hash)`, `idx_refresh_tokens_user_id` on `(user_id)`, `idx_refresh_tokens_family_id` on `(family_id)`, `idx_refresh_tokens_expires_at` on `(expires_at)`.

---

## 3. JWT & Refresh Token Contract

### 3.1 Access Token (JWT)
- **Signing:** `RS256` (recommended per `ADR-002`, with `GET /.well-known/jwks.json` or `HS256` fallback if selected at Gate 1 — abstracted behind `JwtService`).
- **TTL:** `15 minutes` (`900` seconds, `${JWT_ACCESS_EXPIRATION_MS:900000}`).
- **Claims:** `iss` (`"kpr-pip-auth"`), `sub` (`user.id` UUID), `email`, `role` (`STUDENT|STAFF|ADMIN`), `department`, `jti` (UUID), `iat`, `exp`.
- **Stateless Auth:** `JwtAuthenticationFilter` populates `SecurityContextHolder` with `ROLE_<role>` under `SessionCreationPolicy.STATELESS`.

### 3.2 Refresh Token Rotation & Reuse Detection
- **Format:** 32 random bytes (`SecureRandom`) Base64URL-encoded (43 chars) returned to client; **only SHA-256 hex hash** persisted in `refresh_tokens.token_hash`.
- **TTL:** `7 days` (`604800` seconds, `${JWT_REFRESH_EXPIRATION_MS:604800000}`).
- **Rotation Flow (`POST /api/v1/auth/refresh`):**
  1. Hash incoming token and query `refresh_tokens` by `token_hash`. Missing -> `401 TOKEN_INVALID`.
  2. **Reuse Detection (`revoked == true`):** Bulk-revoke all active tokens sharing `family_id` (`revoked = true, revoked_at = now`). **Must commit revocation** via `@Transactional(noRollbackFor = TokenReuseDetectedException.class)` or `Propagation.REQUIRES_NEW`, then return `401 TOKEN_REUSED`.
  3. **Expired (`expiresAt <= now`):** Mark `revoked = true` (committed), return `401 TOKEN_EXPIRED`.
  4. **Inactive user (`!user.isActive`):** Revoke `family_id`, return `403 ACCOUNT_DISABLED`.
  5. **Valid:** Issue new token in same `family_id`, mark old token `revoked = true` with `replacedByTokenId = newToken.id`, mint new 15m Access JWT, return `AuthResponse`.
- **Frontend Single-Flight Mutex:** `frontend/lib/apiClient.ts` MUST share a single in-flight `refreshPromise` across concurrent `401` responses so parallel dashboard calls do not trigger false refresh-token reuse detection.

---

## 4. Shared REST & RFC 7807 `ProblemDetail` API Contract (`/api/v1/auth`)

- `POST /api/v1/auth/register` -> `RegisterRequest { name, email, password (8..72), role, department }` -> `201 Created` `AuthResponse { accessToken, refreshToken, tokenType: "Bearer", expiresIn: 900, user }`
  - *Policy:* Public `ADMIN` self-registration restricted via `app.auth.allow-admin-registration=${ALLOW_ADMIN_REGISTRATION:false}` (`403 ROLE_REGISTRATION_RESTRICTED`) unless overridden.
- `POST /api/v1/auth/login` -> `LoginRequest { email, password }` -> `200 OK` `AuthResponse` (unknown email & bad password both return `401 INVALID_CREDENTIALS`).
- `POST /api/v1/auth/refresh` -> `RefreshTokenRequest { refreshToken }` -> `200 OK` `AuthResponse`.
- `POST /api/v1/auth/logout` -> `LogoutRequest { refreshToken }` -> `204 No Content` (idempotent).
- `GET /api/v1/auth/me` -> Bearer JWT required -> `200 OK` `UserResponse { id, name, email, role, department, createdAt }`.

### Error Contract (`application/problem+json` via `GlobalExceptionHandler` + Security Handlers)
Every error returns RFC 7807 `ProblemDetail` (`type`, `title`, `status`, `detail`, `instance`, `timestamp`, `errorCode`, plus `fieldErrors` on `400`):
- `400`: `VALIDATION_FAILED`, `MALFORMED_REQUEST`
- `401`: `INVALID_CREDENTIALS`, `TOKEN_INVALID`, `TOKEN_EXPIRED`, `TOKEN_REUSED`, `UNAUTHORIZED`
- `403`: `ACCESS_DENIED`, `ACCOUNT_DISABLED`, `ROLE_REGISTRATION_RESTRICTED`
- `409`: `EMAIL_ALREADY_EXISTS` (pre-check + `DataIntegrityViolationException` handler)
- `500`: `INTERNAL_ERROR` (no stack trace or SQL details leaked)

---

## 5. Gate 1 Approved Decisions
1. **Next.js 16 Route Guard Convention:** `frontend/proxy.ts` (`export function proxy`, Node runtime) per Next.js `16.4.6`.
2. **JWT Signing Algorithm:** `RS256` (`JWT_PRIVATE_KEY` / `JWT_PUBLIC_KEY` + `GET /.well-known/jwks.json`, `ADR-002`).
3. **Frontend Refresh Token Storage:** First-party `HttpOnly` cookie via Next.js `/api/auth/*` BFF Route Handlers (`ADR-003`) + in-memory `accessToken` + `kpr_session` routing cookie.
4. **Public `ADMIN` Registration:** Restricted by default (`ALLOW_ADMIN_REGISTRATION=false` -> `403 ROLE_REGISTRATION_RESTRICTED`).
5. **Schema Migrations:** Flyway (`V1__init_auth_schema.sql` + `ddl-auto=validate`).

---

## 6. Execution Checklist (Stage-Gate Pipeline)

### Gate 1: Planning
- [x] `solution-architect` — Audited `AISDOP Compiler/`, `AI-MAT/`, `backend/`, `frontend/` and authored `docs/ADRs.md`.
- [x] `sde-agent` — Finalized PostgreSQL schema, JWT/Refresh contract, REST/ProblemDetail spec, testing criteria, and Render readiness checklist.
- [x] **Developer Approval:** Approved Gate 1 (adopting all 5 recommended architectural defaults above).

### Gate 2: Development (Strict Layer Order)
- [x] **`db-specialist`** — Update `backend/pom.xml` (JWT + `h2` test scope [+ optional Flyway]); configure `application.properties` & `application-test.properties`; implement `Role`, `User`, `RefreshToken`, `UserRepository`, `RefreshTokenRepository`.
- [x] **`dto-developer`** — Create immutable `record` DTOs (`RegisterRequest`, `LoginRequest`, `RefreshTokenRequest`, `LogoutRequest`, `UserResponse`, `AuthResponse`) with `jakarta.validation` annotations under `com.kpr.pip.dto.*`.
- [x] **`business-logic-developer`** — Implement `GlobalExceptionHandler` (`ProblemDetail`), auth domain exceptions, `RefreshTokenService` (rotation + `noRollbackFor` family reuse revocation), and `AuthService`.
- [x] **`auth-developer`** — Implement `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, `UserPrincipal`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, BCrypt (`12`), CORS (`CORS_ALLOWED_ORIGINS`), and stateless `SecurityConfig`.
- [x] **`controller-designer`** — Implement `AuthController` (`/api/v1/auth/**`) and JUnit 5 + MockMvc tests (`JwtServiceTest`, `AuthServiceTest`, `AuthControllerIntegrationTest`); verify `./mvnw test` passes.
- [x] **`middleware`** — Implement `frontend/lib/auth/routeConfig.ts` and `frontend/proxy.ts` (or `middleware.ts`) protecting `/dashboard/**` and redirecting authenticated users away from `/login` & `/register`.
- [x] **`ux`** — Build `frontend/modules/auth/types/auth.types.ts`, `frontend/lib/apiClient.ts` (Bearer + single-flight `401` refresh mutex + `ProblemDetail` parser), `authService.ts`, and `AuthProvider` / form hooks.
- [x] **`UI`** — Wire `AuthProvider` in `frontend/app/layout.tsx`; build brand-neutral `/login`, `/register`, and role-aware `/dashboard` components; verify `npm run lint` and `npx tsc --noEmit` pass.

### Gate 3: Testing Criteria
- [x] **`backend-qa-engineer`** — Verify `./mvnw test` passes 100%: registration (`201`/`409`/`400`/`403`), login (`200`/`401` non-enumerable), refresh rotation + reuse family revocation (`401`), logout idempotency (`204`), `/me` (`200`/`401` `ProblemDetail`), `/actuator/health` (`200`).
- [x] **`frontend-e2e-tester`** — Verify `npx tsc --noEmit`, `npm run lint`, `npm run build` (Next 16 `cacheComponents` clean), auth redirects, inline `ProblemDetail` errors, role-aware dashboard rendering, and single-flight `401` refresh.
- [x] **`security-load-auditor`** — Audit secret hygiene, JWT key strength (`>=256-bit` / `2048-bit RSA`), BCrypt cost (`12`), SHA-256 hashed refresh storage, strict `CORS_ALLOWED_ORIGINS`, `open-in-view=false`, and safe `500` responses.

### Gate 4: Deployment & Render Readiness
- [x] **`render-devops-engineer`** — Create `backend/Dockerfile` (multi-stage Maven + `eclipse-temurin:21-jre-alpine`, non-root user, `-XX:MaxRAMPercentage=75.0`), `backend/.dockerignore`, and root `render.yaml` (`healthCheckPath: /actuator/health`, Hikari max pool `5`).
- [x] **`cloud-release-manager`** — Create `backend/.env.example` (`PORT`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_*`, `BCRYPT_STRENGTH`, `CORS_ALLOWED_ORIGINS`, `ALLOW_ADMIN_REGISTRATION`) and `frontend/.env.example` (`NEXT_PUBLIC_API_URL`), plus post-deploy smoke test commands.

## Definition of Done
- [x] `./mvnw test` passes in `backend/`
- [x] `npx tsc --noEmit`, `npm run lint`, and `npm run build` pass in `frontend/`
- [x] Security audit green (`security-load-auditor`)
- [x] Render deployment artifacts (`Dockerfile`, `render.yaml`, `.env.example`) verified
- [x] Architecture & learning notes reviewed before committing Sprint 1
