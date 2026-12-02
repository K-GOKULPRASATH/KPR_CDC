# KPR-PIP Architecture Decision Records (ADRs)

> **Status:** Proposed (Pending Gate 1 Approval)  
> **Authors:** `solution-architect`, `sde-agent`  
> **Scope:** Phase 0 Monorepo Audit (`AISDOP Compiler/`, `AI-MAT/`, `backend/`, `frontend/`) & Sprint 1 Foundation

---

## ADR-001: Auth Service & Monorepo Service Boundaries
- **Decision:** `backend/` (Spring Boot `4.2.0`, Java `21`, port `8081`, package `com.kpr.pip`) is the sole owner of user identity, RBAC (`STUDENT`, `STAFF`, `ADMIN`), password credentials, refresh tokens, and the `kpr_pip_auth` PostgreSQL database. `frontend/` (Next.js `16.4.6` App Router in `frontend/app/` and `frontend/modules/<domain>/`) is strictly a presentation/BFF layer with zero direct DB connections. Future services (`services/aptitude-service:8082`, `services/compiler-service:8083`, Analytics `:8084`) own separate logical databases and verify callers via Core Auth JWTs.
- **Trade-Off (Plain English):** Only one "ID office" (`backend/`) issues and revokes credentials. Downstream services inspect the cryptographic ID card (JWT) without sharing database tables. This isolates blast radius and lets services scale independently, at the cost of network hops and eventual consistency (up to the 15-minute access-token TTL) if a user's role or active status changes mid-session.

## ADR-002: JWT Signing & Cross-Service Trust Topology (`RS256` vs `HS256`)
- **Decision (Recommended):** Sign access JWTs in `backend/` using **asymmetric `RS256`** (2048-bit RSA keypair via `JWT_PRIVATE_KEY` / `JWT_PUBLIC_KEY`) with a `kid` header and expose `GET /.well-known/jwks.json`, abstracting signing behind `JwtService` so local development or Sprint 1 bootstrap can swap cleanly if needed.
- **Trade-Off (Plain English):** With symmetric `HS256`, every service that verifies tokens (`aptitude-service`, `compiler-service`) must hold the same `JWT_SECRET` — meaning a breach in the compiler service (which executes untrusted student code) could forge `ADMIN` tokens. With `RS256`, only `backend/` holds the private signing key; downstream services only receive the public verification key (`JWT_PUBLIC_KEY` / JWKS) and can verify tokens offline without being able to mint them.

## ADR-003: Token Transport for Next.js 16 App Router (`proxy.ts` / `middleware.ts` vs `apiClient`)
- **Decision (Pending Gate 1 Choice — BFF Cookie Bridge Recommended):**
  - Keep `backend/` stateless JSON (`Authorization: Bearer <accessToken>`, `{ accessToken, refreshToken, tokenType, expiresIn, user }`).
  - Keep `accessToken` in React memory inside `frontend/` (`apiClient.ts`) with a **single-flight refresh mutex** so concurrent `401` responses share one `/refresh` call instead of tripping server-side reuse detection.
  - **Recommended Transport:** Add Next.js Route Handlers (`/api/auth/login`, `/api/auth/register`, `/api/auth/refresh`, `/api/auth/logout`) on the `frontend/` origin to store `refreshToken` in a first-party **`HttpOnly; Secure; SameSite=Lax`** cookie (plus a session indicator cookie for Next.js `16.4.6` `proxy.ts` route gating).
  - **Alternative (Minimal Sprint 1 Baseline):** Store `refreshToken` in `localStorage` + set a lightweight `kpr_session=1` cookie for `proxy.ts` route gating, upgrading to the `HttpOnly` BFF cookie in Sprint 2/5.
- **Trade-Off (Plain English):** Server-side Next.js route guards (`proxy.ts` / `middleware.ts`) cannot read `localStorage`, and cross-domain cookies from `backend` (`onrender.com`) to `frontend` (`vercel.app`) are blocked as third-party cookies. First-party Next.js `HttpOnly` cookies both protect the 7-day refresh token from XSS scripts and allow server-side route protection, at the cost of 4 small Route Handler proxies in `frontend/app/api/auth/`.

## ADR-004: Render Hosting & PostgreSQL Topology
- **Decision:**
  - `backend/`: Render Docker Web Service (`PORT` env var fallback `8081`, healthcheck `GET /actuator/health`).
  - Database: Render Managed PostgreSQL (`kpr_pip_auth`, Hikari pool capped at `5` connections for Starter DB limits, `spring.jpa.open-in-view=false`).
  - `frontend/`: Vercel (recommended for Next.js 16 App Router) or Render Web Service, configured with `NEXT_PUBLIC_API_URL` and explicit `CORS_ALLOWED_ORIGINS` on `backend/`.
- **Trade-Off (Plain English):** Putting `backend/` and PostgreSQL in the same Render region keeps DB latency low (~1 ms). Render Free Web Services sleep after 15 minutes of inactivity (15–35s JVM cold start), and Free PostgreSQL expires after 90 days — plan for Starter tier ($7/mo) before student pilot cohorts.

## ADR-005: `AISDOP Compiler/` Render Optimization Plan (Sprint 3 Target)
- **Observed Gaps in `AISDOP Compiler/`:**
  1. `Dockerfile` sets `-XX:MaxRAMPercentage=70`, which leaves <65 MB on a 512 MB Render container for `javac`, `g++ -O2`, `node`, and `python3` -> cgroup OOM kills (`137`).
  2. `application.yml` hardcodes `server.port: 8080` instead of `${PORT:8080}`.
  3. `ProcessExecutor.java` runs `process.waitFor(...)` *before* draining `stdout`/`stderr` (deadlocks on >64 KB output), never clears `ProcessBuilder.environment()` (leaks `AISDOP_API_KEY` & host env vars to student code), and hits NPE if `ExecuteRequest.timeoutMs` is omitted.
  4. `aisdop.sandbox.*` properties in `application.yml` are unused (`JavaRunner`, `CppRunner`, `SandboxWorkspace` hardcode limits and `java.io.tmpdir`).
  5. `ulimit -v 262144` can block OpenJDK 21 / V8 virtual address space reservations unless child heap/code-cache flags are tuned.
  6. `docker-compose.yml` mounts `/tmp` with `noexec` (blocks compiled C++ binaries), `Dockerfile` copies `src` before caching Maven dependencies, and `ApiKeyFilter` uses `String.equals` instead of constant-time `MessageDigest.isEqual`.
- **Optimization Plan:**
  - **Container & JVM:** Multi-stage `maven:3.9.11-eclipse-temurin-21` (with `dependency:go-offline` layer) -> `eclipse-temurin:21-jre-jammy` (glibc + `python3`, `nodejs`, `g++` via `--no-install-recommends`), non-root `aisdop:aisdop` user, `JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=35.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"` (~250 MB JVM cap, preserving ~250 MB for child runners).
  - **Execution Guardrails (No DinD on Render):** Concurrency `Semaphore` (`1` on 512 MB Starter, `3` on 2 GB Standard, returning `429`/`503`), default `timeoutMs=3000` (max `5000`/case, max `20` cases, max `65536` chars source, total wall-clock budget `<= 25000` ms), async stream draining capped at 64 KB/stream, cleared `pb.environment()`, `SandboxProperties` wired into all runners, `@PostConstruct` orphan `/tmp/aisdop` cleanup, and `MessageDigest.isEqual` in `ApiKeyFilter`.
  - **Existing `k8s/` & `terraform/`:** Retain as archived reference (`infra-reference/` or documented as inactive) for future gVisor/OCI scaling; use root `render.yaml` for active Render deployment.

## ADR-006: `AI-MAT/` Integration & Hosting Model (Sprint 2 Target)
- **Observed Gaps in `AI-MAT/`:**
  - `package.json` runs Next.js `15.5.14` / React `18.3.1` with `firebase ^11.9.1`, `genkit ^1.14.1`, and TF.js (`@tensorflow/tfjs`, `coco-ssd`, `blazeface`), while `prisma` / `@prisma/client` are **missing** from `package.json` even though `prisma/schema.prisma` exists and runtime SQL actually hits Neon HTTP (`src/lib/server/neon.ts`).
  - `firestore.rules:65-67` allows any signed-in user to read/write `proctoringSessions`.
  - `next.config.ts` sets `typescript.ignoreBuildErrors: true` and `eslint.ignoreDuringBuilds: true`.
  - `/api/compile` sends `{ source_code, language, testcases }` without auth, incompatible with `AISDOP Compiler`'s `POST /api/v1/execute` (`{ language, sourceCode, testCases }` + `Bearer` key), and `/api/exam/submit` trusts client-supplied `testsPassed`.
- **Integration & Hosting Plan:**
  - **Sprint 1:** Keep `AI-MAT/` isolated as a standalone legacy reference (do not merge Firebase Auth/Firestore/Neon into `frontend/` or `backend/`). If preview-hosted separately before Sprint 2, patch `firestore.rules:66`, Prisma dependencies, and build error suppression first.
  - **Sprint 2 (Strangler-Fig Migration):** Create `services/aptitude-service` (Spring Boot `:8082` + Render Managed PostgreSQL `kpr_pip_aptitude` with `JSONB` proctoring logs) and `frontend/modules/aptitude` (migrating TF.js Web Worker `proctoring.worker.ts`, consent/room-scan/exam UX). Authenticate via Core Auth JWTs (retiring Firebase Auth + Firestore + Neon), and proxy coding questions server-to-server (`aptitude-service` -> `aisdop-compiler` over Render Private Network) so client submissions never forge `testsPassed` or see `AISDOP_API_KEY`.
