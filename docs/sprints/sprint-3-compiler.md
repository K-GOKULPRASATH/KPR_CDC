# Sprint 3: AISDOP Coding Practice & Compiler Service

**Target Backend:** `services/compiler-service/` (Spring Boot `4.2.0`, Java `21`, Port `${PORT:8083}`, Package `com.kpr.pip.compiler`, DB: `kpr_pip_compiler`)  
**Target Frontend:** `frontend/modules/compiler/`, `frontend/lib/`, `frontend/app/compiler/` (Next.js `16.4.6`, React `19.3.0`, Tailwind `4.3.3`)  
**Architecture Decisions:** See [docs/ADRs.md](../ADRs.md) (`ADR-001`, `ADR-002`, `ADR-004`, `ADR-005`, `ADR-011`–`ADR-014`)  
**Reference Baselines:** [docs/sprints/sprint-1-auth.md](./sprint-1-auth.md), [docs/sprints/sprint-2-aptitude.md](./sprint-2-aptitude.md), `services/aptitude-service/`

---

## 1. Baseline Gap Analysis (Observed)

### 1.1 `AISDOP Compiler/` -> `services/compiler-service/` Migration Gaps
1. **Spring Boot & Stack Alignment (`AISDOP Compiler/pom.xml` vs. `services/aptitude-service/pom.xml`):**
   - `AISDOP Compiler/pom.xml` runs Spring Boot `3.5.6` (`com.aisdop:aisdop-compiler`) with only `web`, `validation`, and `test`.
   - `services/compiler-service/` aligns with `services/aptitude-service/pom.xml`: Spring Boot `4.2.0`, Java `21`, `actuator`, `data-jpa`, `flyway` + `flyway-database-postgresql`, `security`, `validation`, `webmvc`, `jjwt` (`0.12.6`), `postgresql` (`runtime`), and `h2` (`test`). (Spring Boot 4.2 uses Jackson 3 `tools.jackson.databind.*`.)
2. **Configuration, Port & Persistence Gaps (`AISDOP Compiler/application.yml`):**
   - Hardcodes `server.port: 8080` instead of `${PORT:8083}`.
   - Has no PostgreSQL datasource, Hikari cap (`DB_POOL_MAX:5`), JPA (`open-in-view=false`, `ddl-auto=${JPA_DDL_AUTO:validate}`), Flyway, or Actuator `/actuator/health` (`show-details=never`).
   - Defines `aisdop.sandbox.*` properties, but **no `@ConfigurationProperties` class reads them**.
   - **H2 + PostgreSQL Portability:** `V1__init_compiler_schema.sql` must avoid PostgreSQL-only clauses (e.g., `USING GIN`) so H2 `MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH` validates JPA entities against the exact production migration.
3. **Sandbox Execution & Process Safety Bugs (`AISDOP Compiler/src/`):**
   - **`ProcessExecutor.java` Pipe Deadlock & Env Leak:** Calls `process.waitFor(...)` *before* draining `stdout`/`stderr` (`1 MB` cap), deadlocking on `> 64 KB` output; never calls `pb.environment().clear()`, leaking env secrets to student code.
   - **NullPointerException on `timeoutMs`:** Nullable `Integer timeoutMs` in `ExecuteRequest` unboxes to `long` in runners.
   - **Hardcoded Limits & `ulimit -v` JVM/V8 Failure:** `ulimit -v 262144` breaks OpenJDK 21 / Node V8 virtual address space reservations; use explicit `-Xmx128m` / `--max-old-space-size=128` alongside `ulimit -t/-u/-f/-n`.
   - **`SandboxWorkspace.java` & `ExecutionService.java`:** No configurable `app.sandbox.root`, no `@PostConstruct` orphan cleanup, no concurrency `Semaphore`, no `sourceCode` (`<= 65536`) or `testCases` (`<= 20`) caps, and no aggregate `25000 ms` wall-clock cap.
4. **Security & Container Gaps (`ApiKeyFilter.java`, `Dockerfile`, `docker-compose.yml`):**
   - `ApiKeyFilter` uses non-constant-time `String.equals` and raw JSON errors instead of `MessageDigest.isEqual` + RFC 7807 `ProblemDetail`.
   - `AISDOP Compiler/Dockerfile` uses `eclipse-temurin:21-jre-jammy` (**missing `javac`**!), copies `src/` before `mvn dependency:go-offline`, and sets `-XX:MaxRAMPercentage=70` (too high for 512 MB Render containers with child compilers).
   - `docker-compose.yml` mounts `/tmp` with `noexec`, blocking compiled C++ binaries.

### 1.2 Observed `frontend/` Integration Gaps
1. `frontend/lib/apiClient.ts` (`shouldAttachBearerToken`) allowlists only `NEXT_PUBLIC_API_URL` (`:8081`) and `NEXT_PUBLIC_APTITUDE_API_URL` (`:8082`). Must add `getCompilerApiBaseUrl()` (`NEXT_PUBLIC_COMPILER_API_URL`, fallback `http://localhost:8083`) and allowlist `compilerOrigin`.
2. `frontend/.env.example` needs `NEXT_PUBLIC_COMPILER_API_URL=http://localhost:8083`.
3. `frontend/proxy.ts` and `frontend/lib/auth/routeConfig.ts` already guard `/compiler/:path*`.
4. `frontend/next.config.ts` enables `cacheComponents: true` — wrap all `/compiler/**` Client Components in `<Suspense>`.
5. `frontend/modules/auth/components/DashboardShell.tsx`: wire `"Coding Practice Compiler"` (`STUDENT` -> `/compiler`) and add `"Coding Practice Console"` (`STAFF` -> `/compiler/manage`).

---

## 2. PostgreSQL Schema (`kpr_pip_compiler` / `V1__init_compiler_schema.sql`)

All entities use UUID primary keys (`GenerationType.UUID`), `Instant` UTC timestamps (`TIMESTAMP WITH TIME ZONE`), `spring.jpa.open-in-view=false`, and zero cross-DB FKs.

### 2.1 `coding_problems` Table (`com.kpr.pip.compiler.entity.CodingProblem`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `slug` | `VARCHAR(120)` | `NOT NULL`, `UNIQUE (uk_coding_problems_slug)` | Lowercase kebab-case |
| `title` | `VARCHAR(200)` | `NOT NULL` | Problem title |
| `statement` | `TEXT` | `NOT NULL` | Markdown problem description & constraints |
| `difficulty` | `VARCHAR(20)` | `NOT NULL`, `CHECK` | `EASY \| MEDIUM \| HARD` |
| `department` | `VARCHAR(100)` | `NOT NULL` | Target department (`CSE`, `CSBS`, `AI & DS`, `ALL`, etc.) |
| `target_passing_year` | `INTEGER` | `NULL`, `CHECK (2000..2100)` | Optional cohort passing year (groups regular + lateral) |
| `allowed_languages` | `JSONB` | `NOT NULL` | Non-empty array of `JAVA \| CPP \| PYTHON \| JAVASCRIPT` |
| `starter_code_json` | `JSONB` | `NOT NULL` | Map of `language -> starterCode` |
| `time_limit_ms` | `INTEGER` | `NOT NULL`, default `3000`, `CHECK (500..5000)` | Per-test-case timeout |
| `memory_limit_mb` | `INTEGER` | `NOT NULL`, default `256`, `CHECK (64..512)` | Per-test-case memory cap |
| `status` | `VARCHAR(20)` | `NOT NULL`, default `'DRAFT'`, `CHECK` | `DRAFT \| PUBLISHED \| ARCHIVED` |
| `is_active` | `BOOLEAN` | `NOT NULL`, default `TRUE` | Soft-delete flag |
| `created_by` | `UUID` | `NOT NULL` | Core Auth JWT `sub` |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Indexes:** `idx_coding_problems_status_dept (status, department, target_passing_year, is_active)`, `idx_coding_problems_difficulty (difficulty, status, is_active)`, `idx_coding_problems_created_by (created_by)`.

### 2.2 `coding_test_cases` Table (`com.kpr.pip.compiler.entity.CodingTestCase`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `problem_id` | `UUID` | `NOT NULL`, `FK -> coding_problems(id) ON DELETE CASCADE` | Parent problem |
| `display_order` | `INTEGER` | `NOT NULL`, `CHECK (>= 0)` | `UNIQUE (problem_id, display_order)` |
| `stdin_input` | `TEXT` | `NOT NULL` | Input (`<= 65536` chars) |
| `expected_output` | `TEXT` | `NOT NULL` | Expected output (`<= 65536` chars) |
| `is_sample` | `BOOLEAN` | `NOT NULL`, default `FALSE` | `TRUE` visible to students; `FALSE` hidden |
| `explanation` | `VARCHAR(500)` | `NULL` | Visible only when `is_sample = TRUE` |
| `weight` | `INTEGER` | `NOT NULL`, default `1`, `CHECK (> 0)` | Weighted score multiplier |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Constraints & Indexes:** `uk_coding_test_cases_problem_order UNIQUE (problem_id, display_order)`, `idx_coding_test_cases_problem_sample (problem_id, is_sample, display_order)`.

### 2.3 `coding_submissions` Table (`com.kpr.pip.compiler.entity.CodingSubmission`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `problem_id` | `UUID` | `NOT NULL`, `FK -> coding_problems(id) ON DELETE RESTRICT` | Target problem |
| `student_id` | `UUID` | `NOT NULL` | Core Auth JWT `sub` |
| `student_email` | `VARCHAR(255)` | `NOT NULL` | Snapshot from JWT `email` |
| `student_department` | `VARCHAR(100)` | `NOT NULL` | Snapshot from JWT `department` |
| `student_passing_year` | `INTEGER` | `NULL` | Snapshot from JWT `passingYear` |
| `student_designation` | `VARCHAR(40)` | `NOT NULL` | Snapshot from JWT `designation` |
| `language` | `VARCHAR(20)` | `NOT NULL`, `CHECK` | `JAVA \| CPP \| PYTHON \| JAVASCRIPT` |
| `source_code` | `TEXT` | `NOT NULL` | Submitted source (`<= 65536` chars) |
| `verdict` | `VARCHAR(30)` | `NOT NULL`, `CHECK` | `ACCEPTED \| WRONG_ANSWER \| TIME_LIMIT_EXCEEDED \| COMPILATION_ERROR \| RUNTIME_ERROR` |
| `passed_cases` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Passed count across sample + hidden |
| `total_cases` | `INTEGER` | `NOT NULL`, `CHECK (> 0)` | Total graded cases |
| `score_percentage` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Weighted percentage |
| `execution_time_ms` | `BIGINT` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Aggregate execution time |
| `compiler_stderr` | `TEXT` | `NULL` | Compile diagnostics (`<= 65536` chars) |
| `submitted_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | UTC timestamp |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |

- **Indexes:** `idx_coding_submissions_student_time (student_id, submitted_at DESC)`, `idx_coding_submissions_problem_student (problem_id, student_id, submitted_at DESC)`, `idx_coding_submissions_problem_verdict (problem_id, verdict)`.

### 2.4 `submission_case_results` Table (`com.kpr.pip.compiler.entity.SubmissionCaseResult`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `submission_id` | `UUID` | `NOT NULL`, `FK -> coding_submissions(id) ON DELETE CASCADE` | Parent submission |
| `test_case_id` | `UUID` | `NULL`, `FK -> coding_test_cases(id) ON DELETE SET NULL` | Snapshot-safe FK |
| `case_order` | `INTEGER` | `NOT NULL`, `CHECK (>= 0)` | `UNIQUE (submission_id, case_order)` |
| `is_sample` | `BOOLEAN` | `NOT NULL` | Snapshot at submission time |
| `passed` | `BOOLEAN` | `NOT NULL` | Pass boolean |
| `case_verdict` | `VARCHAR(30)` | `NOT NULL`, `CHECK` | `ACCEPTED \| WRONG_ANSWER \| TIME_LIMIT_EXCEEDED \| COMPILATION_ERROR \| RUNTIME_ERROR` |
| `execution_time_ms` | `BIGINT` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Case runtime |
| `actual_stdout` | `TEXT` | `NULL` | Truncated to 16 KB; **never returned to students when `is_sample = FALSE`** |
| `stderr` | `TEXT` | `NULL` | Truncated to 16 KB; **never returned to students when `is_sample = FALSE`** |

---

## 3. Auth, RBAC & Sandbox Guardrails

### 3.1 Dual Auth (`RS256` JWT + `X-Internal-Api-Key`)
- **JWT Verification (`JwtVerificationService`):** Stateless verification via `JWT_PUBLIC_KEY` (with optional `JWKS_URI` fallback), populating `CompilerUserPrincipal(id, email, role, designation, department, passingYear)`.
- **RBAC Matrix:**
  - `GET /actuator/health/**` -> `permitAll`
  - `POST /api/v1/compiler/internal/execute` -> `InternalApiKeyFilter` (`X-Internal-Api-Key` compared with `MessageDigest.isEqual`; fail-closed `503` if `INTERNAL_API_KEY` blank). Ignored on user-facing routes.
  - `/api/v1/compiler/admin/**` -> `STAFF`, `ADMIN` (`DEPARTMENT_COORDINATOR` & `DEPARTMENT_OFFICE` scoped to `jwt.department`; Placement team & `ADMIN` manage `"ALL"` and any department).
  - `/api/v1/compiler/problems/**` & `/api/v1/compiler/submissions/**` -> `STUDENT` (problem `PUBLISHED` & `is_active`, matching `(department == ALL || department == jwt.department) && (targetPassingYear == null || targetPassingYear == jwt.passingYear)`; submissions strictly owner-checked).

### 3.2 Sandbox Guardrails (`app.sandbox.*`)
- **Concurrency:** `Semaphore` (`max-concurrent-executions=${SANDBOX_MAX_CONCURRENCY:1}`, `queue-acquire-timeout-ms=2000`) -> `429 EXECUTION_QUEUE_BUSY` (`Retry-After: 2`) when saturated.
- **Limits:** `sourceCode <= 65536` chars, `testCases <= 20`, per-case timeout `500..5000ms` (default `3000ms`), compile timeout `10000ms`, aggregate wall-clock cap `25000ms`, stream output cap `65536` bytes/stream.
- **ProcessExecutor:** `pb.environment().clear()` (only `PATH`, `HOME`, `LANG=C.UTF-8`), concurrent `stdout`/`stderr` reader threads started **before** `waitFor`, descendant tree forcible kill on timeout, `@PostConstruct` sweep of `app.sandbox.root` (`/tmp/kpr-compiler`), and `-Xmx128m` / `--max-old-space-size=128` for Java/Node (no `ulimit -v` on JVM/V8).

---

## 4. REST API & RFC 7807 `ProblemDetail` Contract (`/api/v1/compiler/**`)

### 4.1 Staff / Admin Endpoints (`/api/v1/compiler/admin`)
1. `POST /api/v1/compiler/admin/problems` -> `CreateCodingProblemRequest` -> `201 Created` `AdminCodingProblemDetailResponse`
2. `GET /api/v1/compiler/admin/problems` (`status`, `difficulty`, `department`, `active`, `page`, `size <= 100`) -> `200 OK` `PagedResponse<AdminCodingProblemSummaryResponse>`
3. `GET /api/v1/compiler/admin/problems/{problemId}` -> `200 OK` `AdminCodingProblemDetailResponse`
4. `PUT /api/v1/compiler/admin/problems/{problemId}` -> `UpdateCodingProblemRequest` (`409 PROBLEM_HAS_SUBMISSIONS` if testCases/languages change after submissions exist) -> `200 OK` `AdminCodingProblemDetailResponse`
5. `DELETE /api/v1/compiler/admin/problems/{problemId}` -> soft-deactivates if submissions exist, hard-deletes otherwise -> `204 No Content`
6. `POST /api/v1/compiler/admin/problems/{problemId}/test-cases` -> `UpsertTestCaseRequest` -> `201 Created` `AdminTestCaseResponse`
7. `PUT /api/v1/compiler/admin/problems/{problemId}/test-cases/{testCaseId}` -> `200 OK` `AdminTestCaseResponse`
8. `DELETE /api/v1/compiler/admin/problems/{problemId}/test-cases/{testCaseId}` -> `204 No Content`
9. `POST /api/v1/compiler/admin/problems/{problemId}/publish` (requires `>= 1` sample + `>= 1` hidden case) -> `200 OK` `AdminCodingProblemDetailResponse`
10. `POST /api/v1/compiler/admin/problems/{problemId}/archive` -> `200 OK` `AdminCodingProblemDetailResponse`
11. `GET /api/v1/compiler/admin/problems/{problemId}/submissions` (`verdict`, `language`, `department`, `passingYear`, `page`, `size`) -> `200 OK` `PagedResponse<AdminSubmissionSummaryResponse>`
12. `GET /api/v1/compiler/admin/submissions/{submissionId}` -> `200 OK` `AdminSubmissionDetailResponse`

### 4.2 Student Endpoints (`/api/v1/compiler`)
1. `GET /api/v1/compiler/problems` (`difficulty`, `search`, `page`, `size`) -> `200 OK` `PagedResponse<StudentCodingProblemSummaryResponse>`
2. `GET /api/v1/compiler/problems/{problemId}` -> `200 OK` `StudentCodingProblemDetailResponse` (sample cases only + `hiddenTestCaseCount`)
3. `POST /api/v1/compiler/problems/{problemId}/run` -> `RunCodeRequest(language, sourceCode, customStdin?)` -> `200 OK` `RunCodeResponse` (stateless, no DB persistence)
4. `POST /api/v1/compiler/problems/{problemId}/submit` -> `SubmitCodeRequest(language, sourceCode)` -> grades sample + hidden cases, persists `CodingSubmission` + `SubmissionCaseResult`, returns `201 Created` `StudentSubmissionDetailResponse` (hidden-case IO masked to `null`)
5. `GET /api/v1/compiler/submissions/me` (`problemId`, `page`, `size`) -> `200 OK` `PagedResponse<StudentSubmissionSummaryResponse>`
6. `GET /api/v1/compiler/submissions/{submissionId}` -> `200 OK` `StudentSubmissionDetailResponse` (owner-checked, hidden-case IO masked)

### 4.3 Internal Endpoint (`/api/v1/compiler/internal`)
- `POST /api/v1/compiler/internal/execute` -> `InternalExecuteRequest` -> `200 OK` `InternalExecuteResponse` (`X-Internal-Api-Key` only)

### 4.4 RFC 7807 `ProblemDetail` Error Codes (`application/problem+json`)
- **`400`:** `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `INVALID_UUID`, `UNSUPPORTED_LANGUAGE`, `PAYLOAD_TOO_LARGE`
- **`401`:** `UNAUTHORIZED`, `TOKEN_INVALID`, `TOKEN_EXPIRED`, `INTERNAL_API_KEY_INVALID`
- **`403`:** `ACCESS_DENIED`, `PROBLEM_NOT_ASSIGNED`
- **`404`:** `PROBLEM_NOT_FOUND`, `TEST_CASE_NOT_FOUND`, `SUBMISSION_NOT_FOUND`
- **`409`:** `PROBLEM_SLUG_EXISTS`, `PROBLEM_HAS_SUBMISSIONS`, `DATA_INTEGRITY_CONFLICT`
- **`422`:** `PROBLEM_NOT_ACTIVE`, `PROBLEM_NOT_PUBLISHABLE`, `LANGUAGE_NOT_ALLOWED`, `INVALID_TEST_CASE_STATE`
- **`429`:** `EXECUTION_QUEUE_BUSY` (`Retry-After: 2`)
- **`500`:** `INTERNAL_ERROR`
- **`503`:** `SANDBOX_UNAVAILABLE`, `INTERNAL_EXECUTION_DISABLED`

---

## 5. Gate 1 Open Choices for Developer Approval

1. **Public vs. Internal Execution Boundary (`ADR-013`):** Expose student/staff coding routes directly on `services/compiler-service` (`:8083`) via `RS256` JWT + CORS, while reserving `/api/v1/compiler/internal/execute` for server-to-server `X-Internal-Api-Key` calls (**recommended**) vs. proxying all browser calls through `aptitude-service`.
2. **PostgreSQL Isolation on Render (`ADR-011`):** Dedicated `kpr-pip-compiler-db` (`kpr_pip_compiler`) in `render.yaml` with `DB_POOL_MAX=5` (**recommended**) vs. sharing `kpr_pip_aptitude`.
3. **Render 512 MB Concurrency & Memory Guard (`ADR-012`):** `SANDBOX_MAX_CONCURRENCY=1` returning `429` when busy + runtime `-Xmx128m` / `--max-old-space-size=128` (avoiding `ulimit -v` on Java/Node) (**recommended**) vs. higher concurrency (`2..3`, requiring 2 GB Standard Render plan).
4. **Code Editor Component (`ADR-014`):** Accessible enhanced `<textarea>` with Tab-indent toggle (`Esc` focus escape) and line numbers (**recommended** — zero extra bundle weight, WCAG keyboard safe) vs. Monaco/CodeMirror (~2 MB bundle).
5. **Sample + Hidden Publish Guardrail:** Require `>= 1` sample AND `>= 1` hidden test case before publishing a problem (**recommended**) vs. allowing sample-only problems.

---

## 6. Execution Checklist (Stage-Gate Pipeline)

### Gate 1: Planning
- [x] `solution-architect` — Audited `AISDOP Compiler/`, `services/aptitude-service/`, and `frontend/`; authored `ADR-011`–`ADR-014` in [docs/ADRs.md](../ADRs.md).
- [x] `sde-agent` — Finalized `kpr_pip_compiler` Flyway schema, dual-auth contract, sandbox `Semaphore`/stream-draining guardrails, REST/`ProblemDetail` spec, frontend module layout, and Stage-Gate checklist.
- [x] **Developer Approval:** Approved `docs/sprints/sprint-3-compiler.md` & the 5 Gate 1 defaults (direct `RS256` + internal `X-Internal-Api-Key`, dedicated `kpr_pip_compiler` DB, `SANDBOX_MAX_CONCURRENCY=1`, accessible `<textarea>` editor, and sample+hidden publish guardrail).

### Gate 2: Development (Strict Layer Order)
- [x] **`db-specialist`** — Bootstrap `services/compiler-service/` (`pom.xml`, `mvnw`, `application.properties`, `application-test.properties`, `V1__init_compiler_schema.sql`, JPA entities `CodingProblem`, `CodingTestCase`, `CodingSubmission`, `SubmissionCaseResult`, enums, JSONB mappings, and repositories).
- [x] **`dto-developer`** — Create immutable Java `record` DTOs with `jakarta.validation` constraints under `com.kpr.pip.compiler.dto.*`, enforcing hidden test-case IO omission/masking in all student DTOs.
- [x] **`business-logic-developer`** — Implement `ProblemDetailFactory`, `GlobalExceptionHandler`, `SandboxProperties`, `SandboxWorkspace` (`@PostConstruct` orphan sweep), deadlock-free `ProcessExecutor` (`pb.environment().clear()`, async 64 KB stream drainers, descendant cleanup), runners (`JavaRunner`, `CppRunner`, `PythonRunner`, `JavaScriptRunner`), `SandboxExecutionService` (`Semaphore` + 25s budget), `ProblemManagementService`, and `CodingSubmissionService`.
- [x] **`auth-developer`** — Implement `JwtVerificationService` (static `JWT_PUBLIC_KEY` + optional `JWKS_URI`), `JwtAuthenticationFilter`, `CompilerUserPrincipal`, `InternalApiKeyFilter` (`MessageDigest.isEqual`, fail-closed when blank), RFC 7807 handlers, CORS, and `SecurityConfig`.
- [x] **`controller-designer`** — Implement `AdminProblemController`, `StudentProblemController`, `StudentSubmissionController`, `InternalExecutionController`, plus unit/integration tests (`JwtVerificationServiceTest`, `ProcessExecutorTest`, `CompilerControllerIntegrationTest`).
- [x] **`middleware`** — Verify `frontend/proxy.ts` & `routeConfig.ts` guard `/compiler/:path*`, and update `frontend/lib/apiClient.ts` (`getCompilerApiBaseUrl()` + `shouldAttachBearerToken` allowlist).
- [x] **`ux`** — Build `frontend/modules/compiler/types/compiler.types.ts`, `services/compilerService.ts`, and hooks (`useCodingProblems`, `useCodeWorkspace`, `useCompilerManage`).
- [x] **`UI`** — Build App Router pages (`/compiler`, `/compiler/[problemId]`, `/compiler/manage` wrapped in `<Suspense>`), `frontend/modules/compiler/components/**`, and wire links in `DashboardShell.tsx`.

### Gate 3: Testing Criteria
- [x] **`backend-qa-engineer`** — Verify `./mvnw test` passes 100% in `services/compiler-service/` (Flyway H2+Postgres validation, RS256 + cohort/department RBAC, hidden test-case IO masking, stateless `run` vs. persisted `submit`, verdict precedence, `Semaphore` `429`, >64 KB output truncation without deadlock, `X-Internal-Api-Key` constant-time auth & fail-closed, `/actuator/health`).
- [x] **`frontend-e2e-tester`** — Verify `npx tsc --noEmit`, `npm run lint`, and `npm run build` pass across all routes including `/compiler`, `/compiler/[problemId]`, and `/compiler/manage`.
- [x] **`security-load-auditor`** — Audit zero `JWT_PRIVATE_KEY` in `compiler-service`, zero env var leakage (`pb.environment().clear()`), hidden test-case masking, `MessageDigest.isEqual` + fail-closed `INTERNAL_API_KEY`, `Semaphore` & 25s wall-clock cap, explicit CORS, `open-in-view=false`, and Hikari pool `<= 5`.

### Gate 4: Deployment & Render Readiness
- [x] **`render-devops-engineer`** — Create hardened `services/compiler-service/Dockerfile` (multi-stage `dependency:go-offline`, `eclipse-temurin:21-jdk-jammy` + `python3 nodejs g++`, non-root user, `-XX:MaxRAMPercentage=35.0`), `.dockerignore`, and add `kpr-pip-compiler-db` + `kpr-pip-compiler-service` to root `render.yaml` (`healthCheckPath: /actuator/health`, `DB_POOL_MAX: 5`, `SANDBOX_MAX_CONCURRENCY: 1`).
- [x] **`cloud-release-manager`** — Create `services/compiler-service/.env.example`, update `frontend/.env.example` with `NEXT_PUBLIC_COMPILER_API_URL`, add `.github/workflows/sprint-3-ci.yml`, and document post-deploy smoke tests in `docs/DEPLOYMENT.md`.

## Definition of Done
- [x] `./mvnw test` passes in `services/compiler-service/`
- [x] `npx tsc --noEmit`, `npm run lint`, and `npm run build` pass in `frontend/`
- [x] Security & sandbox load audit green (`security-load-auditor`)
- [x] Render deployment artifacts (`Dockerfile`, `render.yaml`, `.env.example`) verified
- [x] Architecture & learning notes reviewed before committing Sprint 3
