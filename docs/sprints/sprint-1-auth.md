# Sprint 1: Auth Service & Core Platform

**Target Backend:** `backend/` (Spring Boot, Java 21, Port `8081`, DB: `kpr_pip_auth`)
**Target Frontend:** `frontend/modules/auth` & `frontend/app/`

## Shared API Contract (`/api/v1/auth`)
- `POST /api/v1/auth/register` -> `{ name, email, password, role, department }` -> `201 Created`
- `POST /api/v1/auth/login` -> `{ email, password }` -> `200 OK` `{ accessToken, refreshToken, user }`
- `POST /api/v1/auth/refresh` -> `{ refreshToken }` -> `200 OK` (rotates & revokes old token)
- `POST /api/v1/auth/logout` -> `{ refreshToken }` -> `204 No Content`
- `GET  /api/v1/auth/me` -> `200 OK` `{ id, name, email, role, department }`

---

## Execution Checklist (On-Demand Agent Pipeline)

### Stage 1: Backend Foundation (`backend/`)
- [ ] **`db-specialist`** — Configure PostgreSQL (`kpr_pip_auth`) and `server.port=8081` in `backend/src/main/resources/application.properties`; create `Role` enum (`STUDENT`, `STAFF`, `ADMIN`), `User` entity, `RefreshToken` entity, indexes, and JPA repositories.
- [ ] **`dto-developer`** — Create request/response Java `record` DTOs with `jakarta.validation` annotations and entity-to-DTO mappers inside `backend/src/main/java/com/kpr/pip/dto/`.

### Stage 2: Backend Logic, Security & API (`backend/`)
- [ ] **`business-logic-developer`** — Implement `AuthService` (registration, credential check, refresh token rotation/reuse detection, logout, current user) and `GlobalExceptionHandler` (`ProblemDetail`).
- [ ] **`auth-developer`** — Implement `JwtService`, `JwtAuthenticationFilter`, `CustomUserDetailsService`, BCrypt encoder, CORS (`http://localhost:3000`), and stateless `SecurityConfig`.
- [ ] **`controller-designer`** — Implement `AuthController` (`/api/v1/auth/**`) and JUnit 5 + MockMvc tests; verify `mvn test` passes in `backend/`.

### Stage 3: Frontend Auth Module (`frontend/`)
- [ ] **`middleware`** — Implement `frontend/middleware.ts` protecting `/dashboard/**` and redirecting authenticated users away from `/login` and `/register`.
- [ ] **`ux`** — Build `frontend/lib/apiClient.ts` (Bearer token + 401 refresh retry), `frontend/modules/auth/{types,services,hooks}/`, and `AuthProvider`.
- [ ] **`UI`** — Build brand-neutral `/login`, `/register`, and role-aware `/dashboard` shell; verify `npm run lint` passes in `frontend/`.

## Definition of Done
- [ ] `mvn test` passes in `backend/`
- [ ] `npm run lint` and `npm run build` pass in `frontend/`
- [ ] Architecture & learning notes reviewed before committing Sprint 1
