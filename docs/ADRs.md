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

---

## Sprint 2 Architecture Decisions (`services/aptitude-service` + `frontend/modules/aptitude/`)
> **Status:** Proposed (Pending Sprint 2 Gate 1 Approval)  
> **Authors:** `solution-architect`, `sde-agent`

## ADR-007: Aptitude Service Boundary & PostgreSQL (`kpr_pip_aptitude` + `JSONB`) vs. Firebase/Neon
- **Decision:**
  - Create `services/aptitude-service/` (Spring Boot `4.2.0`, Java `21`, port `${PORT:8082}`, package `com.kpr.pip.aptitude`) mirroring `backend/` conventions (`Flyway` migrations + `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`, Hikari `maximum-pool-size=5`, RFC 7807 `ProblemDetail`).
  - Own a dedicated PostgreSQL database `kpr_pip_aptitude` (`kpr-pip-aptitude-db` in `render.yaml`), retiring Firebase Auth, Firestore, Neon HTTP, and Genkit/Gemini from KPR-PIP.
  - Store normalized relational tables (`questions`, `tests`, `test_questions`, `test_assignments`, `test_attempts`, `attempt_answers`) using `UUID` PKs and `TIMESTAMPTZ` UTC timestamps, referencing Core Auth users solely by `UUID` (`sub` claim) + immutable snapshot fields (`student_email`, `student_department`) — zero cross-database FKs to `kpr_pip_auth`.
  - Store proctoring telemetry in an **append-only `proctoring_events` table** (`id`, `attempt_id`, `client_event_id UUID` unique per attempt, `event_type`, `severity`, `strike_number`, `detail`, `metadata JSONB`, `occurred_at`) plus a compact `proctoring_summary JSONB` column and atomic `strike_count` on `test_attempts` (no raw base64 image blobs in PostgreSQL).
- **Trade-Off (Plain English):** Consolidating Firestore + Neon into `kpr_pip_aptitude` eliminates two external data silos and fixes `AI-MAT/firestore.rules` authorization leaks. Using an append-only `proctoring_events` table with a `JSONB` `metadata` column gives NoSQL flexibility for browser sensor payloads without rewriting a growing JSON array row on every strike, while keeping scores, timers, and strike limits ACID-transactional.

## ADR-008: Cross-Service `RS256` JWT Verification & Frontend Multi-Service API Routing
- **Decision:**
  - `services/aptitude-service` acts strictly as a **stateless JWT verifier** (never holding `JWT_PRIVATE_KEY`, never issuing tokens, and owning no `users`/`refresh_tokens` tables).
  - Verify `RS256` Bearer tokens issued by `backend/` (`iss="kpr-pip-auth"`, `sub=UUID`, `email`, `role`, `designation`, `department`, optional `passingYear`, `jti`, `exp`) using `JWT_PUBLIC_KEY` (with optional `JWKS_URI` fallback pointing to `backend/`'s `GET /.well-known/jwks.json`).
  - Map `role` (`STUDENT`, `STAFF`, `ADMIN`) to `ROLE_<role>` authorities via `@EnableMethodSecurity` and enforce cohort/designation scoping from JWT claims:
    - **Student Cohort Grouping (`STUDENT`):** Regular (`23cb001@kpriet.ac.in` -> `2023+4=2027`) and Lateral (`24cbl03@kpriet.ac.in` -> `2024+3=2027`) students are grouped and authorized by `(department, passingYear)` so both entry paths share identical batch access.
    - **Department Staff (`DEPARTMENT_COORDINATOR` via `name.initial@kpriet.ac.in`) & Department Office (`DEPARTMENT_OFFICE` via `aids@kpriet.ac.in`, `cse@kpriet.ac.in`):** Scoped strictly to their `department` for test authoring, assignments, and department oversight/performance reports.
    - **Placement Staff (`PLACEMENT_OFFICER` / `TECHNICAL_TRAINER` via `name.initial@kpriet.ac.in` + `Placement`) & Director of Placement (`DIRECTOR_OF_PLACEMENT` via `placement@kpriet.ac.in`):** Authorized for cross-department Placement activities (`PLACEMENT_OFFICER` for placement drives/eligibility, `TECHNICAL_TRAINER` for technical training/assessments, `DIRECTOR_OF_PLACEMENT` for overall placement oversight).
  - Extend `frontend/lib/apiClient.ts` (`shouldAttachBearerToken`) to trust `NEXT_PUBLIC_APTITUDE_API_URL` (`http://localhost:8082`) alongside `NEXT_PUBLIC_API_URL` so `frontend/modules/aptitude/` shares the exact same in-memory `accessToken` + single-flight `401` refresh mutex against `/api/auth/refresh`.
- **Trade-Off (Plain English):** Verifying `JWT_PUBLIC_KEY` locally lets `aptitude-service` authenticate students in `< 1 ms` even when `backend/` (`kpr-pip-backend`) is asleep on Render Free tier (avoiding 15–35s JVM cold-start timeouts on JWKS fetches), while keeping `backend/` as the sole credential issuer (`ADR-001`, `ADR-002`).

## ADR-009: Timed Aptitude Test Engine, Answer-Leak Prevention & Server-Authoritative Auto-Scoring
- **Decision:**
  - **Strict DTO Separation:** `STAFF`/`ADMIN` endpoints return `AdminQuestionResponse` (`correctOptionIndex`, `explanation`), whereas `STUDENT` endpoints return `StudentQuestionDto` (omitting `correctOptionIndex` and `explanation`) only after verifying test eligibility and an active `IN_PROGRESS` `TestAttempt`.
  - **Server-Authoritative Timer & Autosave:** `POST /api/v1/aptitude/tests/{testId}/attempts/start` sets `started_at = now()` and `expires_at = started_at + duration_minutes`. Client autosaves answers (`PUT /api/v1/aptitude/attempts/{attemptId}/answers`) so reloads or proctoring eliminations never lose progress.
  - **Idempotent & Authoritative Submission:** `POST /api/v1/aptitude/attempts/{attemptId}/submit` runs inside `@Transactional` (with row lock / optimistic version check), accepts late arrivals within `grace_window_seconds` (`30s` default), transitions post-grace submissions to `TIMED_OUT` (ignoring late answer payloads), and computes `raw_score`, `max_score`, `percentage`, and `passed` exclusively on the server from `questions.correct_option_index`.
  - **Coding Section Deferral:** Sprint 2 supports `MCQ` categories (`QUANTITATIVE`, `LOGICAL`, `VERBAL`, `TECHNICAL_MCQ`), deferring `CODING` execution and grading completely to Sprint 3 (`services/compiler-service:8083`).
- **Trade-Off (Plain English):** Server-owned timers, autosaved answers, and server-side grading eliminate `AI-MAT`'s client-side answer leakage (`/result` Firestore query), unanswered timer expirations, and forged scores, at the cost of periodic `PUT /answers` writes and a 30-second network grace buffer.

## ADR-010: Client-Side TF.js Proctoring Migration, Next.js 16 Compatibility & Render 512 MB Guardrails
- **Decision:**
  - **Single-Instance Lazy Web Worker:** Migrate `proctoring.worker.ts` to `frontend/modules/aptitude/workers/proctoring.worker.ts` and load `@tensorflow/tfjs`, `@tensorflow-models/coco-ssd`, and `@tensorflow-models/blazeface` **only inside the Worker** on exam/precheck routes (removing `AI-MAT`'s duplicate main-thread model load and keeping `frontend/app/layout.tsx` free of TF.js).
  - **Next.js `16.4.6` (`cacheComponents: true`) & Accessibility Fixes:** Wrap all `/aptitude/**` Client Components in `<Suspense>`, replace `AI-MAT`'s global `keydown` `e.preventDefault()` bug with targeted shortcut/visibility/fullscreen monitors so keyboard navigation works, and fix `IdentityCapture` timer leaks.
  - **Local TF.js Room-Scan Replacement:** Replace `AI-MAT`'s external Genkit/Gemini `roomScanValidation` flow with deterministic local TF.js Worker frame checks (live feed + `1` person, `0` phones over the scan window), eliminating external AI API keys/quotas.
  - **Compact Telemetry Ingestion (Render 512 MB Safe):** Keep all video/CV inference in the browser and send only compact JSON events (`<= 8 KB`, no `data:image/*` base64 blobs) to `POST /api/v1/aptitude/attempts/{attemptId}/proctoring-events`, deduplicated by `clientEventId` and auto-transitioning to `ELIMINATED` when `strike_count >= test.max_strikes`.
- **Trade-Off (Plain English):** Running TF.js strictly inside one browser Web Worker and persisting only ~300-byte JSON strike events keeps `aptitude-service` well within Render's 512 MB RAM cap while removing paid Gemini dependencies. Client CV serves as a deterrent, while server-side timers, strike elimination, and grading provide hard enforcement.

---

## Sprint 3 Architecture Decisions (`services/compiler-service` + `frontend/modules/compiler/`)
> **Status:** Proposed (Pending Sprint 3 Gate 1 Approval)  
> **Authors:** `solution-architect`, `sde-agent`

## ADR-011: Compiler Service Boundary, PostgreSQL (`kpr_pip_compiler`) & Hidden Test-Case Protection
- **Decision:**
  - Create `services/compiler-service/` (Spring Boot `4.2.0`, Java `21`, port `${PORT:8083}`, package `com.kpr.pip.compiler`) mirroring `services/aptitude-service/` conventions (`Flyway` migrations + `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`, Hikari `maximum-pool-size=5`, Actuator `/actuator/health`, RFC 7807 `ProblemDetail`).
  - Own a dedicated PostgreSQL database `kpr_pip_compiler` (`kpr-pip-compiler-db` in `render.yaml`) storing `coding_problems`, `coding_test_cases` (`is_sample` flag separating visible samples from hidden grading cases), `coding_submissions` (immutable student cohort snapshots `student_email`, `student_department`, `student_passing_year`, `student_designation`), and `submission_case_results`.
  - **Strict Hidden Test-Case Isolation:** Student problem DTOs omit `is_sample = false` test cases (returning only `hiddenTestCaseCount`). On `POST /api/v1/compiler/problems/{problemId}/submit`, sample and hidden cases execute server-side, while student responses strip `input`, `expectedOutput`, `actualStdout`, and `stderr` from all hidden case results.
  - Retain `AISDOP Compiler/k8s/` and `terraform/` strictly as inactive OCI/gVisor reference (`ADR-005`).
- **Trade-Off (Plain English):** Storing coding problems, hidden test cases, and verdicts in `kpr_pip_compiler` prevents browser-side tampering and hidden-test leakage while keeping `kpr_pip_auth` and `kpr_pip_aptitude` decoupled, at the cost of a third isolated Postgres database.

## ADR-012: Render 512 MB Container & Process Sandbox Hardening
- **Decision:**
  - **Container Image (`services/compiler-service/Dockerfile`):** Multi-stage `maven:3.9.11-eclipse-temurin-21-alpine` (`mvn -B dependency:go-offline` cached layer) -> **`eclipse-temurin:21-jdk-jammy`** (JDK required because `javac` is missing in `jre-jammy`!) + `python3`, `nodejs`, `g++` via `--no-install-recommends`, non-root `aisdop:aisdop` user.
  - **JVM Memory Ceiling:** `JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=35.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"` (~180–250 MB JVM cap on 512 MB Render containers, leaving ~250+ MB for child compilers/runners).
  - **Concurrency Guard (`Semaphore`):** Bound concurrent executions via `app.sandbox.max-concurrent-executions` (`SANDBOX_MAX_CONCURRENCY=1` on 512 MB Free/Starter, `3` on 2 GB Standard) with a `2000ms` acquire timeout returning `429 EXECUTION_QUEUE_BUSY` (`Retry-After: 2`).
  - **Hardened `ProcessExecutor` & `SandboxProperties`:** Clear `pb.environment()` (only `PATH`, `HOME`, `LANG=C.UTF-8`), drain `stdout`/`stderr` in bounded `64 KB` reader threads **before** `process.waitFor(...)` (preventing 64 KB pipe deadlocks), enforce `25,000ms` total suite wall-clock cap and `500..5000ms` per-case timeouts, apply explicit `-Xmx128m` / `--max-old-space-size=128` for Java/Node alongside `ulimit -t/-u/-f/-n` (avoiding `ulimit -v` aborts on JVM/V8), and sweep orphaned `/tmp/kpr-compiler` directories on `@PostConstruct`.
- **Trade-Off (Plain English):** Serializing execution (`Semaphore(1)`) on 512 MB containers prevents cgroup `137` OOM kills during `javac`/`g++` spikes and scales cleanly via `SANDBOX_MAX_CONCURRENCY` when upgraded to 2 GB Standard instances.

## ADR-013: Dual Authentication Topology (`RS256` User JWT + `X-Internal-Api-Key` Service Seam)
- **Decision:**
  - Verify Core Auth `RS256` Bearer tokens locally via `JWT_PUBLIC_KEY` (with optional `JWKS_URI` fallback, never holding `JWT_PRIVATE_KEY`):
    - `STUDENT` accesses published problems matching `(department == ALL || department == jwt.department) && (targetPassingYear == null || targetPassingYear == jwt.passingYear)` and owns their submissions.
    - `STAFF` (`DEPARTMENT_COORDINATOR` / `DEPARTMENT_OFFICE` scoped to their `department`; `PLACEMENT_OFFICER`, `TECHNICAL_TRAINER`, `DIRECTOR_OF_PLACEMENT` scoped across departments) & `ADMIN` author problems, manage hidden test cases, and inspect submissions.
  - Expose `/api/v1/compiler/internal/execute` exclusively behind `X-Internal-Api-Key` verified via constant-time `MessageDigest.isEqual` (fail-closed `503` when `INTERNAL_API_KEY` is blank) for future server-to-server `aptitude-service` coding rounds (`ADR-006`). User-facing endpoints never accept `X-Internal-Api-Key`.
- **Trade-Off (Plain English):** Local `JWT_PUBLIC_KEY` verification avoids `kpr-pip-backend` cold-start failures while enforcing department/cohort RBAC directly in `compiler-service`, and keeping internal execution separated prevents browser callers from bypassing problem/submission authorization.

## ADR-014: Frontend `/compiler` Module, Multi-Service Routing & Next.js 16 Compatibility
- **Decision:**
  - Add `getCompilerApiBaseUrl()` (`NEXT_PUBLIC_COMPILER_API_URL`, fallback `http://localhost:8083`) and register its origin in `frontend/lib/apiClient.ts` (`shouldAttachBearerToken`), sharing the in-memory `accessToken` and single-flight `401` refresh mutex.
  - Build `frontend/modules/compiler/` and App Router routes `/compiler`, `/compiler/[problemId]`, and `/compiler/manage` wrapped in `<Suspense>` for Next.js `16.4.6` (`cacheComponents: true`), protected by existing `/compiler/:path*` matchers in `frontend/proxy.ts`.
  - Use a brand-neutral, keyboard-accessible enhanced `<textarea>` code editor (optional `Tab` indent toggle + `Esc` focus release), separate stateless **"Run (Sample / Custom Input)"** from persisted **"Submit Solution"**, and wire links in `DashboardShell.tsx`.
- **Trade-Off (Plain English):** An accessible `<textarea>` editor avoids ~2+ MB Monaco/Turbopack bundle overhead on Sprint 3 while keeping WCAG keyboard navigation and Next 16 `cacheComponents` fast.

---

## Sprint 4 Architecture Decisions (`services/analytics-service` + `frontend/modules/analytics/`)
> **Status:** Approved (Sprint 4 Gate 1)
> **Authors:** `solution-architect`, `sde-agent`

## ADR-015: Analytics Service Boundary, Isolated DB (`kpr_pip_analytics`) & Pull/Snapshot Cross-Service Aggregation
- **Decision:**
  - Create `services/analytics-service/` (Spring Boot `4.2.0`, Java `21`, port `${PORT:8084}`, package `com.kpr.pip.analytics`) following monorepo standards (`Flyway` migrations + `spring.jpa.hibernate.ddl-auto=validate`, `spring.jpa.open-in-view=false`, Hikari `maximum-pool-size=5`, Actuator `/actuator/health`, RFC 7807 `ProblemDetail` with `https://kpr-pip.local/problems/` and `fieldErrors`).
  - Own a dedicated PostgreSQL database `kpr_pip_analytics` (`kpr-pip-analytics-db` in `render.yaml`) with **zero cross-database foreign keys** (`ADR-001`), never connecting directly to `kpr_pip_auth`, `kpr_pip_aptitude`, or `kpr_pip_compiler`.
  - **Snapshot / Read-Model Aggregation (No Live Fan-Out on User Reads):** Add small, paginated, read-only internal endpoints on upstream services (`GET /api/v1/auth/internal/users`, `GET /api/v1/aptitude/internal/summary/attempts`, `GET /api/v1/compiler/internal/summary/submissions`) secured by `X-Internal-Api-Key`. `analytics-service` pulls changes incrementally using cursor/timestamp checkpoints (`sync_checkpoints`) into local snapshot tables (`synced_students`, `synced_aptitude_attempts`, `synced_coding_submissions`, `student_readiness_snapshots`), keeping JDBC transactions strictly separated from HTTP fetches.
  - **Render Free-Tier Cold-Start & Partial-Availability Resilience:**
    - Configure `RestClient` with `connectTimeout=5s` and `readTimeout=15s` per page pull, keeping each source (`AUTH`, `APTITUDE`, `COMPILER`) in an isolated fault domain so one sleeping upstream service never rolls back healthy sources.
    - Guard `POST /api/v1/analytics/sync` with an in-process single-flight lock + `60s` cooldown (`429 SYNC_COOLDOWN_ACTIVE` + `Retry-After`) so concurrent clicks never stampede sleeping Free-tier JVMs.
    - Keep background scheduled sync opt-in (`ANALYTICS_SCHEDULED_SYNC_ENABLED=false` by default on Free tier) so idle Render instances are not kept awake unnecessarily.
    - Surface `dataFreshness` (`lastSyncedAt`, `stale`, `staleThresholdMinutes`, `sources[]`) on dashboard and readiness responses so partial upstream outages degrade gracefully to cached snapshots instead of returning `502`/`504`.
  - **Unified Cohort Key:** Normalize `department` and `passingYear` so `REGULAR_STUDENT` (`23cb001@kpriet.ac.in` -> `2027`) and `LATERAL_STUDENT` (`24cbl03@kpriet.ac.in` -> `2027`) aggregate into the same `(department, passingYear)` batch (`ADR-008`).
- **Trade-Off (Plain English):** Querying three Render Free-tier services live on every dashboard load or CSV export would regularly hit 15–35s JVM cold starts and risk HTTP timeouts or OOM spikes. Maintaining local incremental snapshots in `kpr_pip_analytics` makes readiness queries, drive shortlisting, and exports fast (`< 20 ms`) and resilient when an upstream service is sleeping, at the cost of eventual consistency (bounded by manual/scheduled sync intervals) and small internal read endpoints on the three upstream services.

## ADR-016: Sprint 4 Domain Model — Readiness Scoring, Cohort/Batch Management, Placement Drives & Audit Trail
- **Decision:**
  - **Configurable Combined Readiness Score (`readiness_configs` & `student_readiness_snapshots`):**
    - Store institutional (`department = "ALL"`, `target_passing_year = NULL`) and optional department/batch scoring profiles: `aptitude_weight` (default `45.00`), `coding_weight` (default `45.00`), `consistency_weight` (default `10.00`, constraint `aptitude_weight + coding_weight + consistency_weight = 100.00`), benchmark targets (`min_aptitude_tests = 2`, `min_coding_solved = 5`), and readiness band thresholds (`READY >= 70.00`, `DEVELOPING >= 40.00`, `AT_RISK < 40.00`).
    - Precompute and persist per-student `student_readiness_snapshots` (aptitude attempts/pass/strikes/eliminations, coding solved-by-difficulty/avg-score, consistency score, `overall_readiness_score`, and `readiness_band`) so ranking, cohort averages, and shortlist filtering run via indexed PostgreSQL queries.
  - **Cohort / Batch Management (`cohorts`, `cohort_members`):**
    - Support both `DYNAMIC` rule-based cohorts (`filter_criteria JSONB`, automatically unifying regular and lateral entry students) and `CURATED` training/prep cohorts backed by `cohort_members` referencing `synced_students(student_id)`.
  - **Placement Drives & Eligibility Shortlisting (`placement_drives`, `drive_shortlists`):**
    - Model drives (`company_name`, `role_title`, `drive_date`, `eligible_departments JSONB`, `target_passing_year`, `min_readiness_score`, `min_aptitude_percentage`, `min_coding_solved`, `max_proctoring_strikes`, `exclude_eliminated`, `cohort_id`, `status` [`DRAFT`, `OPEN`, `SHORTLISTING`, `CLOSED`, `ARCHIVED`]).
    - Persist generated candidate evaluations in `drive_shortlists` (`drive_id`, `student_id`, `eligibility_matched`, `stage` [`ELIGIBLE`, `SHORTLISTED`, `INTERVIEWING`, `SELECTED`, `REJECTED`, `WITHDRAWN`], `readiness_score_at_eval`, `aptitude_avg_at_eval`, `coding_solved_at_eval`, `reviewer_notes`, `updated_by`) so shortlists remain auditable even as future scores evolve.
  - **Append-Only Audit Log (`analytics_audit_logs`):**
    - Record `actor_id`, `actor_email`, `actor_designation`, `action`, `resource_type`, `resource_id`, `metadata JSONB`, and `occurred_at` for sync triggers, config updates, cohort changes, shortlist mutations, and CSV exports.
- **Trade-Off (Plain English):** Materializing `student_readiness_snapshots` and `drive_shortlists` instead of calculating composite scores ad hoc in Java keeps pagination, sorting, and eligibility shortlisting fast and historically auditable after placement drives close, at the cost of a quick recalculation pass whenever a sync finishes or a scoring config changes.

## ADR-017: Cross-Service Auth (`RS256` + `X-Internal-Api-Key`) & Designation-Level Analytics RBAC
- **Decision:**
  - **Stateless `RS256` JWT Verification (`analytics-service`):** Verify Core Auth tokens locally using `JWT_PUBLIC_KEY` (with optional `JWKS_URI` fallback, `iss="kpr-pip-auth"`), never holding `JWT_PRIVATE_KEY` (`ADR-002`, `ADR-008`, `ADR-013`).
  - **Uniform Fail-Closed `X-Internal-Api-Key` Across Upstream Seams:**
    - Replicate `compiler-service`'s `InternalApiKeyFilter` (`MessageDigest.isEqual`, fail-closed `503 INTERNAL_API_DISABLED` when `INTERNAL_API_KEY` is blank, granting `ROLE_INTERNAL` only on `/**/internal/**`) into `backend/` (`/api/v1/auth/internal/**`) and `services/aptitude-service/` (`/api/v1/aptitude/internal/**`), disabling duplicate servlet filter registration via `FilterRegistrationBean.setEnabled(false)`.
    - `analytics-service` sends `X-Internal-Api-Key` exclusively on server-to-server pull requests (never accepting `X-Internal-Api-Key` from external user endpoints).
  - **Designation-Level RBAC (`AnalyticsUserPrincipal` + `@PreAuthorize`):**
    - **`STUDENT` (`REGULAR_STUDENT`, `LATERAL_STUDENT`):** Strictly self-only (`/api/v1/analytics/me/**`). May inspect only their own readiness breakdown, anonymized batch benchmarks for their `(department, passingYear)` cohort, and eligible/shortlisted drives. Peer PII, leaderboards, and bulk exports return `403`.
    - **`STAFF` — Department-Scoped (`DEPARTMENT_COORDINATOR`, `DEPARTMENT_OFFICE`):** Strictly scoped to `jwt.department` across cohort dashboards, readiness lists, cohort management, drive candidate stage reviews (`SHORTLISTED`/`ELIGIBLE`), and exports (`403` on cross-department queries or `"ALL"`). Cannot create drives or modify global (`"ALL"`) scoring configs.
    - **`STAFF` — Cross-Department Placement (`PLACEMENT_OFFICER`, `TECHNICAL_TRAINER`, `DIRECTOR_OF_PLACEMENT`):** Full cross-department read visibility (`"ALL"` or specific department filters). Action scoping: `PLACEMENT_OFFICER` and `DIRECTOR_OF_PLACEMENT` manage placement drives, shortlists, and bulk placement exports; `TECHNICAL_TRAINER` manages training cohorts, sync triggers, and readiness/assessment analytics (read-only on drives); `DIRECTOR_OF_PLACEMENT` additionally governs institutional readiness configs and audit logs.
    - **`ADMIN` (`PLATFORM_ADMIN`):** Full cross-department analytics, sync triggers, scoring configs, drives, exports, and audit log access.
- **Trade-Off (Plain English):** Checking `role` (`STUDENT`/`STAFF`/`ADMIN`) is not granular enough when `DEPARTMENT_OFFICE` must be confined to one department while `PLACEMENT_OFFICER` and `DIRECTOR_OF_PLACEMENT` operate institution-wide. Enforcing `designation`-aware scoping directly inside `AnalyticsUserPrincipal` and service guards keeps authorization consistent with `aptitude-service` and `compiler-service` while protecting student PII.

## ADR-018: Render 512 MB Container Guardrails & Export Security (Streaming CSV, Formula Neutralization, No Headless PDF)
- **Decision:**
  - **Container & JVM Ceiling (`services/analytics-service/Dockerfile`):** Multi-stage `maven:3.9.11-eclipse-temurin-21-alpine` (`mvn -B dependency:go-offline`) -> `eclipse-temurin:21-jre-alpine`, non-root `appuser:appgroup`, `JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=50.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"` (~256 MB max heap on 512 MB Render containers, leaving ~256 MB for Metaspace, HTTP sync buffers, and streaming exports).
  - **Bounded DB & Upstream Sync Pools:** Hikari `maximum-pool-size: ${DB_POOL_MAX:5}`, `minimum-idle: 1`, `spring.jpa.open-in-view: false`, and explicit `TransactionTemplate` batches after HTTP pulls close so slow upstream cold starts never pin DB connections.
  - **Streaming & Formula-Safe CSV Exports:**
    - Stream CSV exports via `StreamingResponseBody` in chunked pages (`size=250`, hard cap `maxExportRows=10000`) rather than building full lists/strings in heap.
    - **CSV Formula-Injection (DDE) Neutralization:** Prefix any cell whose raw value or trimmed value starts with `=`, `+`, `-`, `@`, `\t` (`0x09`), or `\r` (`0x0D`) with a single quote `'` before RFC 4180 quoting; sanitize newlines; respond with `Content-Type: text/csv; charset=utf-8`, sanitized `Content-Disposition: attachment`, `Cache-Control: no-store`, and `X-Content-Type-Options: nosniff`.
  - **No Server-Side Headless-Browser PDF Generation:** Prohibit Playwright/Puppeteer/Chromium or heavy PDF engines inside `analytics-service` on 512 MB Render containers (Chromium alone exceeds 300–500 MB RAM and triggers cgroup `137` OOM kills). Visual printable reports use browser-native `@media print` stylesheets in Next.js, paired with streaming CSV exports for placement spreadsheets.
- **Trade-Off (Plain English):** Streaming CSV row-by-row with a 10,000-row guardrail and delegating visual PDF printing to the user's browser (`@media print`) keeps `analytics-service` comfortably under Render's 512 MB ceiling while neutralizing spreadsheet formula-injection attacks (`=CMD(...)`) in Excel/Sheets exports.

## ADR-019: Frontend `/analytics` Architecture, Multi-Service Routing & Next.js 16 (`cacheComponents: true`) Compatibility
- **Decision:**
  - **Multi-Service Routing (`frontend/lib/apiClient.ts`):** Add `getAnalyticsApiBaseUrl()` (`NEXT_PUBLIC_ANALYTICS_API_URL`, fallback `http://localhost:8084`) and register `analyticsOrigin` in `shouldAttachBearerToken(...)` so `frontend/modules/analytics/` shares the in-memory `accessToken` and single-flight `401` refresh mutex (`ADR-003`, `ADR-008`, `ADR-014`).
  - **Authenticated Blob Download for CSV Exports:** Fetch CSV exports via `fetch` with the in-memory `Authorization: Bearer` header (reusing `refreshSessionSingleFlight()` on `401`) and trigger download via `URL.createObjectURL(blob)` + immediate `revokeObjectURL`, never placing JWTs in URL query parameters.
  - **Next.js `16.4.6` Route Protection & `<Suspense>` Boundaries:**
    - Add `"/analytics"` to `PROTECTED_PREFIXES` in `frontend/lib/auth/routeConfig.ts` and static literal `"/analytics/:path*"` to `config.matcher` in `frontend/proxy.ts`.
    - Wrap `/analytics/**` Client Components (`/analytics`, `/analytics/cohorts`, `/analytics/drives`, `/analytics/reports`) in `<Suspense>` inside Server Component `page.tsx` files (`cacheComponents: true`), gated by `RoleGuard`.
  - **Lightweight Accessible UI & `DashboardShell.tsx` Wiring:** Render readiness gauges, distribution bars, and sortable tables with semantic HTML, WCAG keyboard/screen-reader support, and `@media print` styles (avoiding multi-MB chart bundles), and wire the existing `"Sprint 4 Analytics"` cards in `frontend/modules/auth/components/DashboardShell.tsx` (for `STUDENT`, `STAFF`, plus an `ADMIN` analytics card) to `/analytics`.
- **Trade-Off (Plain English):** Using `fetch` + `Blob` URLs for CSV downloads preserves the XSS-resistant in-memory Bearer token model without query-string token leaks, and lightweight semantic HTML/SVG components avoid bloating the Next.js 16 Turbopack bundle while giving clean browser print-to-PDF reports.

---

## Sprint 5 Architecture Decisions (`frontend/` + `backend/` + `services/*` + `tools/load-test/`)
> **Status:** Approved (Sprint 5 Gate 1)  
> **Authors:** `solution-architect`, `sde-agent`

## ADR-020: KPRIET Visual Brand System & Accessible Tailwind v4 Design Tokens (`frontend/`)
- **Decision:**
  - Adopt KPRIET Visual Identity Standards v1.3 (`KPRIET_Brand_Guidelines.pdf`) using CSS custom properties and Tailwind v4 `@theme inline` tokens in `frontend/app/globals.css`, replacing the OS `prefers-color-scheme: dark` inversion and legacy `Arial, Helvetica, sans-serif` body rule so light/Navy KPRIET surfaces remain consistent.
  - Configure Google Fonts `Barlow` (`300`, `400`, `500`, `700`), `Barlow_Semi_Condensed` (`700`), and `Geist_Mono` via `next/font/google` in `frontend/app/layout.tsx`, update browser tab metadata to `"KPRIET Coimbatore"` (`template: "%s | KPRIET Coimbatore"`), replace `favicon.ico` with a Navy-backdrop symbol-only `frontend/app/icon.svg` (mirrored at `frontend/public/brand/kpriet-favicon.svg`), and remove unused Next.js boilerplate SVGs (`file.svg`, `globe.svg`, `next.svg`, `vercel.svg`, `window.svg`).
  - Create clean SVG brand assets in `frontend/public/brand/` (`kpriet-symbol-navy.svg`, `kpriet-symbol-white.svg`, `kpriet-favicon.svg`, `infinite-flower-white.svg`) and shared reusable UI components in `frontend/components/brand/` (`KprietSymbol.tsx`, `KprietLogo.tsx`, `InfiniteFlowerBackdrop.tsx`, `BrandHeader.tsx`, `BrandFooter.tsx`).
  - Enforce WCAG AA/AAA contrast pairings and explicit prohibitions across all App Router pages and module components (`auth`, `aptitude`, `compiler`, `analytics`): no White text on Mint (`#89BB93`), Sage Teal (`#75A8A6`), or `15%`/`30%`/`60%` tints; no Navy text on solid KPR Maroon (`#7B2D3C`); no Earth Brown (`#92765C`) on small `text-xs`/`text-sm` chips (`>= 18pt` / `24px` regular or `>= 14pt` / `18.67px` bold only); omit merchandise-only Cream Sand (`#F6E6CC`) from web UI; no palette-to-palette gradients; max 3 accent colors per view; uncropped single Infinite Flower on Navy (`#1E2843`) at `10–20%` opacity; and preserve `@media print` and `<Suspense>` boundaries (`cacheComponents: true`).
- **Trade-Off (Plain English):** Centralizing brand tokens in Tailwind `@theme` and shared components avoids visual drift across 4 feature modules and keeps Next.js 16 Turbopack builds lightweight without third-party UI kits.

## ADR-021: In-House Thread-Safe Token-Bucket Rate Limiting & RFC 7807 `429` Enforcement Across All Four Spring Boot Services
- **Decision:**
  - Implement a zero-dependency, original Java 21 token-bucket rate limiter (`RateLimitTier`, `RateLimitDecision`, `RateLimitProperties`, `TokenBucketRateLimiter`, `RateLimitFilter extends OncePerRequestFilter`) across all 4 Spring Boot microservices (`backend/`, `services/aptitude-service/`, `services/compiler-service/`, `services/analytics-service/`), using no third-party rate-limiting frameworks (no Bucket4j, Resilience4j, Guava, or Spring Cloud Gateway).
  - Register `RateLimitFilter` via `FilterRegistrationBean.setEnabled(false)` in each service's `SecurityConfig` (also explicitly adding `FilterRegistrationBean.setEnabled(false)` for `JwtAuthenticationFilter` and `InternalApiKeyFilter` in `services/compiler-service/`) and place `.addFilterAfter(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)` inside `SecurityFilterChain` so `CorsFilter`, `InternalApiKeyFilter`, and `JwtAuthenticationFilter` run first.
  - Match routes by both `HttpMethod` and `PathPatternParser` to distinguish `STRICT` mutation/execution/export endpoints from `STANDARD` endpoints; partition keys by authenticated principal (`user:<principalId>`) or client IP (`ip:<resolvedIp>`, with `trustForwardedHeaders=false` by default; when enabled behind a single trusted reverse proxy, extract the rightmost valid IP token); and exempt (`BYPASS`) `/actuator/health/**`, `/actuator/info`, `/.well-known/jwks.json`, `/error`, `OPTIONS` preflight, and `ROLE_INTERNAL` service-to-service sync requests.
  - Enforce bounded bucket capacity (`maxBuckets=10000`, `bucketTtlSeconds=300`) with periodic TTL + oldest-accessed eviction to protect Render 512 MB RAM, emit `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset` (and `Retry-After` on `429`) exposed via CORS, and return RFC 7807 `429 Too Many Requests` (`application/problem+json`, `type: "https://kpr-pip.local/problems/rate-limit-exceeded"`, `errorCode: "RATE_LIMIT_EXCEEDED"`).
- **Trade-Off (Plain English):** An in-process `ConcurrentHashMap` token bucket avoids Redis infrastructure cost and network latency on Render Free/Starter tiers and keeps all 4 services self-contained, at the trade-off of per-instance rate counters (appropriate for single-instance Render deployments) and requiring bounded TTL/size eviction to prevent memory growth.

## ADR-022: Reproducible In-House JDK `HttpClient` Load-Test Runner & Render 512 MB Multi-Service Hardening
- **Decision:**
  - Build an original `java.net.http.HttpClient` load-test CLI (`tools/load-test/LoadTestRunner.java`) paired with live embedded-server `@SpringBootTest(webEnvironment = RANDOM_PORT)` verification tests across all 4 services (`:8081`–`:8084`) to measure p50/p95/p99 latency, throughput (`req/s`), HTTP 2xx/401/429 counts, and zero unexpected 5xx bursts without external binaries (`k6`/`artillery`/`locust`/`gatling`/`jmeter`), persisting reproducible results in `docs/load-test-report.md` from repository root.
  - Standardize Render 512 MB JVM flags (`-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=50.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError` on `backend/`, `aptitude-service/`, `analytics-service/`, and `-XX:MaxRAMPercentage=35.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC` on `compiler-service/`) alongside standardized `.dockerignore` files, add `frontend/Dockerfile` (`node:20-alpine`, non-root `nextjs`, Node `fetch` `HEALTHCHECK`) and `frontend/.dockerignore`, remove the duplicate `INTERNAL_API_KEY` entry on `kpr-pip-compiler-service` in `render.yaml`, propagate `RATE_LIMIT_*` env vars across `render.yaml` and `.env.example` files, update `docs/DEPLOYMENT.md`, and enforce all build, test, lint, load-test, and container/blueprint checks in `.github/workflows/sprint-5-ci.yml`.
- **Trade-Off (Plain English):** A pure JDK 21 load runner executes identically in local Windows shells, JUnit CI, and Linux runners without Node/Python/Go binary installs, ensuring deterministic regression gating against defined latency and 5xx thresholds.

---

## Sprint 6 Architecture Decisions (`backend/` + `services/*` + `render.yaml` + `frontend/`)
> **Status:** Approved (Sprint 6)  
> **Authors:** `solution-architect`, `sde-agent`

## ADR-023: Neon Serverless PostgreSQL Migration, Direct-Endpoint Database Isolation & HikariCP Serverless Pool Tuning
- **Decision:**
  - **Database Topology (`1` Neon Project, `4` Isolated Databases):** Migrate all four Spring Boot microservices (`backend/`, `services/aptitude-service/`, `services/compiler-service/`, `services/analytics-service/`) from Render Managed PostgreSQL (`90`-day Free-tier expiry) to **Neon Serverless PostgreSQL**, provisioning four isolated databases (`kpr_pip_auth`, `kpr_pip_aptitude`, `kpr_pip_compiler`, `kpr_pip_analytics`) inside one Neon project (preserving `ADR-001` zero cross-database foreign keys and per-service Flyway schema isolation).
  - **Direct Endpoint vs. `-pooler`:** Configure production `DB_URL` using Neon's **direct** endpoint (`jdbc:postgresql://<neon-direct-host>/<db_name>?sslmode=require`) rather than Neon's PgBouncer transaction-pooling (`-pooler`) endpoint, because Flyway relies on PostgreSQL session-level advisory locks during startup migrations (`ADR-007`, `ADR-011`, `ADR-015`) and HikariCP (`DB_POOL_MAX=5`) already bounds connection count per service. Keep `jdbc:postgresql://localhost:5432/<db_name>` fallbacks and H2 `application-test.properties` (`spring.datasource.hikari.minimum-idle=1`) intact for local dev and automated tests.
  - **HikariCP Serverless Pool Tuning:** Set `spring.datasource.hikari.maximum-pool-size=${DB_POOL_MAX:5}`, `minimum-idle=${DB_POOL_MIN:0}`, `idle-timeout=${DB_IDLE_TIMEOUT_MS:240000}`, `max-lifetime=${DB_MAX_LIFETIME_MS:1800000}`, and `keepalive-time=${DB_KEEPALIVE_MS:300000}` across all four services. Because `minimum-idle=0` permits full pool drain and `idle-timeout=240000` (4 minutes) is shorter than both `keepalive-time` (5 minutes) and Neon's 5-minute compute auto-suspend window, idle connections retire cleanly before keepalive probes wake suspended Neon compute, while active connections recycle before the 30-minute `max-lifetime`.
  - **Render Blueprint & Secrets (`render.yaml`):** Remove all four `databases:` blocks from `render.yaml`, change `DB_USERNAME` and `DB_PASSWORD` across all four backend services from `fromDatabase:` to `sync: false` alongside `DB_URL` (`sync: false`), standardize HikariCP/Flyway/JPA env vars, and keep `frontend/` hosted separately on Vercel (omitted from `render.yaml`).
  - **Frontend Brand PNG Migration & Favicon Contrast Trade-Off:** Replace deleted `/brand/*.svg` assets and delete `frontend/app/icon.svg` (which otherwise takes precedence over `metadata.icons` in Next.js `16.4.6`), wiring `KPRIET Logo White Full Name.png` (dark/navy surfaces), `KPRIET Logo Dark Full Name.png` (light surfaces), and `KPRIET Logo.png` (`KprietSymbol` and `layout.tsx` favicon) via `next/image`.
- **Trade-Off (Plain English):** Consolidating four isolated databases into a single Neon project eliminates Render's 90-day Free PostgreSQL expiration and lets Neon auto-suspend compute when idle, at the cost of a brief (~1–3s) Neon cold-resume latency on the first query after inactivity. Using the direct Neon endpoint rather than `-pooler` guarantees reliable Flyway advisory locks with bounded HikariCP pools (`max=5`). On the frontend, using `KPRIET Logo.png` directly as the browser favicon removes the conflicting `app/icon.svg` override, with the visual trade-off that `KPRIET Logo.png` is a dark-navy emblem on a transparent background and therefore has lower contrast on dark-mode browser tabs than the removed navy-backed `icon.svg`.
