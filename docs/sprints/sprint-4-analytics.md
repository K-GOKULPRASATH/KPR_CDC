# Sprint 4: Placement Readiness Analytics, Cohort Governance & Drive Shortlisting

**Target Backend:** `services/analytics-service/` (Spring Boot `4.2.0`, Java `21`, Port `${PORT:8084}`, Package `com.kpr.pip.analytics`, DB: `kpr_pip_analytics`)  
**Upstream Internal Feeds:** `backend/` (`:8081`), `services/aptitude-service/` (`:8082`), `services/compiler-service/` (`:8083`)  
**Target Frontend:** `frontend/modules/analytics/`, `frontend/lib/`, `frontend/app/analytics/` (Next.js `16.4.6`, React `19.3.0`, Tailwind `4.3.3`)  
**Architecture Decisions:** See [docs/ADRs.md](../ADRs.md) (`ADR-001`, `ADR-002`, `ADR-004`, `ADR-015`–`ADR-019`)  
**Reference Baselines:** [docs/sprints/sprint-1-auth.md](./sprint-1-auth.md), [docs/sprints/sprint-2-aptitude.md](./sprint-2-aptitude.md), [docs/sprints/sprint-3-compiler.md](./sprint-3-compiler.md)

---

## 1. Baseline Gap Analysis (Observed)

### 1.1 Upstream Service Internal Feed Gaps (`backend/`, `aptitude-service/`, `compiler-service/`)
1. **`backend/` (`:8081`, `com.kpr.pip`):**
   - `SecurityConfig.java` only exposes public `/api/v1/auth/{register,login,refresh,logout}`, `GET /.well-known/jwks.json`, `GET /actuator/health/**`, `GET /api/v1/auth/me`, and `ADMIN`-scoped `/api/v1/auth/admin/**`.
   - **Missing:** `InternalApiKeyFilter` (constant-time `MessageDigest.isEqual`, fail-closed `503` when `INTERNAL_API_KEY` is blank), `app.internal.api-key=${INTERNAL_API_KEY:}` in `application.properties`, `.requestMatchers("/api/v1/auth/internal/**").hasRole("INTERNAL")` in `SecurityConfig`, and `InternalUserDirectoryController` (`GET /api/v1/auth/internal/users`) returning safe user/cohort snapshots (`id`, `name`, `email`, `role`, `designation`, `department`, `passingYear`, `active`, `createdAt`, `updatedAt` — never `passwordHash`).
2. **`services/aptitude-service/` (`:8082`, `com.kpr.pip.aptitude`):**
   - `SecurityConfig.java` protects `/api/v1/aptitude/**` exclusively via `RS256` user JWTs (`JwtAuthenticationFilter`), with no `X-Internal-Api-Key` seam.
   - **Missing:** `InternalApiKeyFilter`, `app.internal.api-key=${INTERNAL_API_KEY:}` in `application.properties`, `.requestMatchers("/api/v1/aptitude/internal/**").hasRole("INTERNAL")` in `SecurityConfig`, and `InternalSummaryController` (`GET /api/v1/aptitude/internal/summary/attempts`) returning incremental `test_attempts` + `tests` metadata (`updatedSince`, paginated).
3. **`services/compiler-service/` (`:8083`, `com.kpr.pip.compiler`):**
   - Already implements `InternalApiKeyFilter`, `app.internal.api-key=${INTERNAL_API_KEY:}`, `SecurityConfig` `.requestMatchers("/api/v1/compiler/internal/**").hasRole("INTERNAL")`, and `InternalExecutionController` (`POST /api/v1/compiler/internal/execute`).
   - **Missing:** `GET /api/v1/compiler/internal/summary/submissions` returning incremental `coding_submissions` + `coding_problems` summary records (`submittedSince`, paginated). *Note:* `V1__init_compiler_schema.sql` `coding_submissions` is immutable after grading and has `submitted_at` / `created_at` (no `updated_at`), so incremental sync must filter by `submittedAt >= since`.
   - **Observed Filter & `ProblemDetail` Alignment Notes:**
     - `compiler-service`'s `SecurityConfig` does not declare `FilterRegistrationBean.setEnabled(false)` for `@Component` servlet filters (unlike `backend/` and `aptitude-service/`). `analytics-service` and new internal filters should explicitly disable duplicate servlet registration via `FilterRegistrationBean`.
     - `compiler-service`'s `ProblemDetailFactory` emits `"errors"` for field validation maps and `https://kpr-pip.edu.in/errors/`, whereas `backend/`, `aptitude-service/`, and `frontend/lib/apiClient.ts` (`extractFieldErrors(record.fieldErrors)`) use `"fieldErrors"` and `https://kpr-pip.local/problems/`. `analytics-service` must use `"fieldErrors"` and `https://kpr-pip.local/problems/` so `apiClient.ts` parses validation errors consistently.

### 1.2 Greenfield `services/analytics-service/` Requirements (`ADR-015`–`ADR-018`)
1. **Stack Parity:** Align `pom.xml` with `services/compiler-service/pom.xml` & `services/aptitude-service/pom.xml`: Spring Boot `4.2.0`, Java `21`, `actuator`, `data-jpa`, `flyway` + `flyway-database-postgresql`, `security`, `validation`, `webmvc`, `jjwt` (`0.12.6`), `postgresql` (`runtime`), and `h2` (`test`), using Jackson 3 (`tools.jackson.databind.*`).
2. **Stateless Identity Boundary (`ADR-001`, `ADR-002`, `ADR-017`):** Owns no `users` or `refresh_tokens` tables and never holds `JWT_PRIVATE_KEY`. Verifies `RS256` tokens offline via `JWT_PUBLIC_KEY` (with optional `JWKS_URI` fallback).
3. **H2 + PostgreSQL Flyway Portability:** `V1__init_analytics_schema.sql` must avoid PostgreSQL-only DDL clauses (e.g., `USING GIN`, partial `WHERE` indexes, native `CREATE TYPE ... AS ENUM`) so H2 `MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH` executes the exact production migration under `ddl-auto=validate`.

### 1.3 Observed `frontend/` Integration Gaps (`ADR-019`)
1. `frontend/lib/apiClient.ts` (`shouldAttachBearerToken`) only allowlists `NEXT_PUBLIC_API_URL` (`:8081`), `NEXT_PUBLIC_APTITUDE_API_URL` (`:8082`), and `NEXT_PUBLIC_COMPILER_API_URL` (`:8083`). Must add `getAnalyticsApiBaseUrl()` (`NEXT_PUBLIC_ANALYTICS_API_URL`, fallback `http://localhost:8084`) and allowlist `analyticsOrigin`.
2. `apiClient.ts` (`parseSuccessResponse`) only handles JSON payloads; authenticated streaming CSV downloads require a Blob download helper reusing `getAccessToken()`, `shouldAttachBearerToken()`, single-flight `401` refresh (`refreshSessionSingleFlight()`), and `parseApiError()` for `ProblemDetail` failures.
3. `frontend/lib/auth/routeConfig.ts` (`PROTECTED_PREFIXES`) and `frontend/proxy.ts` (`config.matcher`) omit `"/analytics"` and `"/analytics/:path*"`.
4. `frontend/next.config.ts` enables `cacheComponents: true` and `partialPrefetching: true` — all `/analytics/**` Client Components must be wrapped in `<Suspense>`.
5. `frontend/modules/auth/components/DashboardShell.tsx`:
   - `STUDENT` `"Placement Readiness"` card (currently static `"Sprint 4 Analytics"` badge, no `href`) -> link to `/analytics` (`"Open Readiness Hub"`).
   - `STAFF` `"Student Reports"` card (currently static `"Sprint 4 Analytics"` badge, no `href`) -> link to `/analytics` (`"Open Analytics Console"`).
   - `ADMIN` section lacks an analytics entry -> add `"Placement Analytics"` (`href: "/analytics"`, `"Open Analytics Console"`).
6. `frontend/.env.example` needs `NEXT_PUBLIC_ANALYTICS_API_URL=http://localhost:8084`.

### 1.4 Observed Render & Blueprint Gaps (`render.yaml`, `ADR-015`, `ADR-018`)
1. `render.yaml` defines `kpr-pip-auth-db`, `kpr-pip-aptitude-db`, `kpr-pip-compiler-db`, `kpr-pip-backend`, `kpr-pip-aptitude-service`, and `kpr-pip-compiler-service`, but lacks `kpr-pip-analytics-db` (`kpr_pip_analytics`) and `kpr-pip-analytics-service` (`PORT: 8084`, `DB_POOL_MAX: 5`).
2. `render.yaml` `kpr-pip-backend` and `kpr-pip-aptitude-service` currently lack `INTERNAL_API_KEY` (`sync: false`) required for service-to-service sync authentication.

---

## 2. PostgreSQL Schema (`kpr_pip_analytics` / `V1__init_analytics_schema.sql`)

All entities use UUID primary keys (`GenerationType.UUID`) except `sync_checkpoints` (natural enum PK `source_name`), `Instant` UTC timestamps (`TIMESTAMP WITH TIME ZONE`), `spring.jpa.open-in-view=false`, and zero cross-DB foreign keys.

### 2.1 `sync_checkpoints` Table (`com.kpr.pip.analytics.entity.SyncCheckpoint`)
Tracks incremental pull watermarks, cooldowns, and partial-failure state per upstream service (`ADR-015`).

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `source_name` | `VARCHAR(30)` | `PRIMARY KEY`, `NOT NULL`, `CHECK` | `AUTH \| APTITUDE \| COMPILER` |
| `last_cursor_at` | `TIMESTAMP WITH TIME ZONE` | `NULL` | High-water mark from upstream records; `NULL` before initial sync |
| `last_sync_started_at` | `TIMESTAMP WITH TIME ZONE` | `NULL` | UTC timestamp of latest run start |
| `last_sync_completed_at` | `TIMESTAMP WITH TIME ZONE` | `NULL` | UTC timestamp of latest successful/partial completion |
| `last_sync_status` | `VARCHAR(20)` | `NOT NULL`, default `'NEVER_RUN'`, `CHECK` | `NEVER_RUN \| RUNNING \| SUCCEEDED \| PARTIAL \| FAILED` |
| `records_synced_last_run` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Upserted rows in latest run |
| `total_records_synced` | `BIGINT` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Cumulative synced count |
| `last_error_message` | `VARCHAR(500)` | `NULL` | Sanitized error diagnostic on failure |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

### 2.2 `synced_students` Table (`com.kpr.pip.analytics.entity.SyncedStudent`)
Local read-only mirror of student accounts pulled from `backend/` (`/api/v1/auth/internal/users`).

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `student_id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | Core Auth `users.id` |
| `name` | `VARCHAR(120)` | `NOT NULL` | Display name |
| `email` | `VARCHAR(255)` | `NOT NULL`, `UNIQUE (uk_synced_students_email)` | Lowercased & trimmed |
| `department` | `VARCHAR(100)` | `NOT NULL` | Department code (`CSE`, `CSBS`, `AI & DS`, etc.) |
| `passing_year` | `INTEGER` | `NULL`, `CHECK (2000..2100)` | Cohort passing year (groups regular + lateral) |
| `designation` | `VARCHAR(40)` | `NOT NULL`, `CHECK` | `REGULAR_STUDENT \| LATERAL_STUDENT` |
| `is_active` | `BOOLEAN` | `NOT NULL`, default `TRUE` | Active account flag from Core Auth |
| `source_created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Upstream `createdAt` |
| `source_updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Upstream `updatedAt` |
| `synced_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Latest upsert timestamp |

- **Indexes:** `uk_synced_students_email` on `(email)`, `idx_synced_students_dept_year_active` on `(department, passing_year, is_active)`, `idx_synced_students_source_updated` on `(source_updated_at)`.

### 2.3 `synced_aptitude_attempts` Table (`com.kpr.pip.analytics.entity.SyncedAptitudeAttempt`)
Idempotent mirror of aptitude attempts pulled from `services/aptitude-service/`.

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `attempt_id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | Upstream `test_attempts.id` |
| `test_id` | `UUID` | `NOT NULL` | Upstream `tests.id` |
| `test_title` | `VARCHAR(200)` | `NOT NULL` | Test title snapshot |
| `test_department` | `VARCHAR(100)` | `NOT NULL` | Test target department |
| `student_id` | `UUID` | `NOT NULL` | Core Auth `sub` |
| `student_email` | `VARCHAR(255)` | `NOT NULL` | Snapshot email |
| `student_department` | `VARCHAR(100)` | `NOT NULL` | Snapshot department |
| `student_passing_year` | `INTEGER` | `NULL`, `CHECK (2000..2100)` | Snapshot passing year |
| `status` | `VARCHAR(25)` | `NOT NULL`, `CHECK` | `IN_PROGRESS \| SUBMITTED \| TIMED_OUT \| ELIMINATED` |
| `raw_score` | `NUMERIC(8, 2)` | `NOT NULL`, default `0.00` | Graded score |
| `max_score` | `NUMERIC(8, 2)` | `NOT NULL`, default `0.00`, `CHECK (>= 0)` | Maximum possible score |
| `percentage` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Percentage score |
| `passed` | `BOOLEAN` | `NOT NULL`, default `FALSE` | Pass flag (`FALSE` when `ELIMINATED`) |
| `strike_count` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Proctoring strikes |
| `started_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Attempt start UTC timestamp |
| `submitted_at` | `TIMESTAMP WITH TIME ZONE` | `NULL` | Finalization UTC timestamp |
| `source_updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Upstream `updatedAt` |
| `synced_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Latest upsert timestamp |

- **Indexes:** `idx_synced_apt_student_status` on `(student_id, status, submitted_at DESC)`, `idx_synced_apt_dept_year` on `(student_department, student_passing_year, status)`, `idx_synced_apt_test_status` on `(test_id, status)`.

### 2.4 `synced_coding_submissions` Table (`com.kpr.pip.analytics.entity.SyncedCodingSubmission`)
Idempotent mirror of coding submissions pulled from `services/compiler-service/` (no `source_code` or IO blobs stored).

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `submission_id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | Upstream `coding_submissions.id` |
| `problem_id` | `UUID` | `NOT NULL` | Upstream `coding_problems.id` |
| `problem_slug` | `VARCHAR(120)` | `NOT NULL` | Problem slug |
| `problem_title` | `VARCHAR(200)` | `NOT NULL` | Problem title |
| `difficulty` | `VARCHAR(20)` | `NOT NULL`, `CHECK` | `EASY \| MEDIUM \| HARD` |
| `student_id` | `UUID` | `NOT NULL` | Core Auth `sub` |
| `student_email` | `VARCHAR(255)` | `NOT NULL` | Snapshot email |
| `student_department` | `VARCHAR(100)` | `NOT NULL` | Snapshot department |
| `student_passing_year` | `INTEGER` | `NULL`, `CHECK (2000..2100)` | Snapshot passing year |
| `language` | `VARCHAR(20)` | `NOT NULL`, `CHECK` | `JAVA \| CPP \| PYTHON \| JAVASCRIPT` |
| `verdict` | `VARCHAR(30)` | `NOT NULL`, `CHECK` | `ACCEPTED \| WRONG_ANSWER \| TIME_LIMIT_EXCEEDED \| COMPILATION_ERROR \| RUNTIME_ERROR` |
| `passed_cases` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Passed test cases |
| `total_cases` | `INTEGER` | `NOT NULL`, `CHECK (> 0)` | Total graded test cases |
| `score_percentage` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Weighted score percentage |
| `execution_time_ms` | `BIGINT` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Aggregate execution time |
| `submitted_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Upstream `submittedAt` |
| `synced_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Latest upsert timestamp |

- **Indexes:** `idx_synced_code_student_prob` on `(student_id, problem_id, verdict)`, `idx_synced_code_student_time` on `(student_id, submitted_at DESC)`, `idx_synced_code_dept_year` on `(student_department, student_passing_year, verdict)`.

### 2.5 `readiness_configs` Table (`com.kpr.pip.analytics.entity.ReadinessConfig`)
Configurable readiness scoring weights and band thresholds (`ADR-016`).

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `name` | `VARCHAR(120)` | `NOT NULL` | Config profile name (e.g., `"Default Placement Readiness"`) |
| `department` | `VARCHAR(100)` | `NOT NULL`, default `'ALL'` | `'ALL'` for global default or specific department |
| `target_passing_year` | `INTEGER` | `NULL`, `CHECK (2000..2100)` | `NULL` for all passing years |
| `aptitude_weight` | `NUMERIC(5, 2)` | `NOT NULL`, default `45.00`, `CHECK (0..100)` | Weight % for aptitude avg percentage |
| `coding_weight` | `NUMERIC(5, 2)` | `NOT NULL`, default `45.00`, `CHECK (0..100)` | Weight % for coding proficiency score |
| `consistency_weight` | `NUMERIC(5, 2)` | `NOT NULL`, default `10.00`, `CHECK (0..100)` | Weight % for completion/integrity consistency |
| `min_aptitude_tests` | `INTEGER` | `NOT NULL`, default `2`, `CHECK (>= 0)` | Benchmark finalized tests for 100% consistency credit |
| `min_coding_solved` | `INTEGER` | `NOT NULL`, default `5`, `CHECK (>= 0)` | Benchmark solved problems for 100% coding/consistency |
| `ready_threshold_score` | `NUMERIC(5, 2)` | `NOT NULL`, default `70.00`, `CHECK (0..100)` | Lower bound for `READY` band |
| `developing_threshold_score` | `NUMERIC(5, 2)` | `NOT NULL`, default `40.00`, `CHECK (0..100)` | Lower bound for `DEVELOPING` band |
| `is_active` | `BOOLEAN` | `NOT NULL`, default `TRUE` | Active rule flag |
| `created_by` | `UUID` | `NOT NULL` | Staff/Admin JWT `sub` |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Constraints & Indexes:**
  - `chk_readiness_configs_weight_sum CHECK (aptitude_weight + coding_weight + consistency_weight = 100.00)`
  - `chk_readiness_configs_thresholds CHECK (developing_threshold_score >= 0 AND developing_threshold_score < ready_threshold_score AND ready_threshold_score <= 100)`
  - `idx_readiness_configs_scope` on `(department, target_passing_year, is_active)`.

### 2.6 `student_readiness_snapshots` Table (`com.kpr.pip.analytics.entity.StudentReadinessSnapshot`)
Materialized per-student placement readiness metrics computed during sync/recalculation (`ADR-016`).

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `student_id` | `UUID` | `PRIMARY KEY`, `NOT NULL`, `FK -> synced_students(student_id) ON DELETE CASCADE` | 1:1 with `synced_students` |
| `student_name` | `VARCHAR(120)` | `NOT NULL` | Snapshot display name |
| `student_email` | `VARCHAR(255)` | `NOT NULL` | Snapshot email |
| `department` | `VARCHAR(100)` | `NOT NULL` | Snapshot department |
| `passing_year` | `INTEGER` | `NULL`, `CHECK (2000..2100)` | Snapshot cohort passing year |
| `designation` | `VARCHAR(40)` | `NOT NULL` | `REGULAR_STUDENT \| LATERAL_STUDENT` |
| `is_active` | `BOOLEAN` | `NOT NULL`, default `TRUE` | Mirrors `synced_students.is_active` |
| `readiness_config_id` | `UUID` | `NULL`, `FK -> readiness_configs(id) ON DELETE SET NULL` | Config used in calculation |
| `aptitude_attempts_count` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Finalized attempts (`SUBMITTED \| TIMED_OUT \| ELIMINATED`) |
| `aptitude_passed_count` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Passed finalized attempts |
| `aptitude_avg_percentage` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Mean finalized aptitude percentage |
| `aptitude_best_percentage` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Best finalized aptitude percentage |
| `aptitude_total_strikes` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Sum of proctoring strikes across attempts |
| `aptitude_eliminated_count` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Count of `ELIMINATED` attempts |
| `coding_submissions_count` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Total graded coding submissions |
| `coding_accepted_submissions` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Submissions with `ACCEPTED` verdict |
| `coding_problems_attempted` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Distinct `problem_id` attempted |
| `coding_problems_solved` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Distinct `problem_id` with `>= 1` `ACCEPTED` |
| `coding_easy_solved` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Distinct `EASY` problems solved |
| `coding_medium_solved` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Distinct `MEDIUM` problems solved |
| `coding_hard_solved` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Distinct `HARD` problems solved |
| `coding_avg_score` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Mean best score across attempted/benchmark problems |
| `consistency_score` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Completion vs. benchmark minus elimination penalty |
| `overall_readiness_score` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Weighted composite score |
| `readiness_band` | `VARCHAR(20)` | `NOT NULL`, default `'AT_RISK'`, `CHECK` | `READY \| DEVELOPING \| AT_RISK` |
| `last_activity_at` | `TIMESTAMP WITH TIME ZONE` | `NULL` | Latest aptitude or coding activity timestamp |
| `computed_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | Latest snapshot calculation UTC timestamp |

- **Indexes:** `idx_readiness_dept_year_band` on `(department, passing_year, readiness_band, overall_readiness_score DESC)`, `idx_readiness_score` on `(overall_readiness_score DESC)`, `idx_readiness_email` on `(student_email)`.

### 2.7 `cohorts` & `cohort_members` Tables (`ADR-016`)
- **`cohorts` (`com.kpr.pip.analytics.entity.Cohort`):**

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `name` | `VARCHAR(150)` | `NOT NULL`, `UNIQUE (uk_cohorts_name)` | Unique cohort title |
| `description` | `VARCHAR(500)` | `NULL` | Optional summary |
| `cohort_type` | `VARCHAR(20)` | `NOT NULL`, `CHECK` | `DYNAMIC \| CURATED` |
| `department` | `VARCHAR(100)` | `NOT NULL` | Owning department or `'ALL'` (Placement/Admin) |
| `target_passing_year` | `INTEGER` | `NULL`, `CHECK (2000..2100)` | Optional cohort passing year |
| `filter_criteria` | `JSONB` | `NOT NULL` | Dynamic rule JSON (e.g. `minReadinessScore`, `readinessBands`, `departments`, `passingYears`) |
| `is_archived` | `BOOLEAN` | `NOT NULL`, default `FALSE` | Archive flag |
| `created_by` | `UUID` | `NOT NULL` | Core Auth JWT `sub` |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Indexes:** `idx_cohorts_dept_year_archived` on `(department, target_passing_year, is_archived)`, `idx_cohorts_type` on `(cohort_type, is_archived)`.

- **`cohort_members` (`com.kpr.pip.analytics.entity.CohortMember`):**

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `cohort_id` | `UUID` | `NOT NULL`, `FK -> cohorts(id) ON DELETE CASCADE` | Parent `CURATED` cohort |
| `student_id` | `UUID` | `NOT NULL`, `FK -> synced_students(student_id) ON DELETE CASCADE` | Member student |
| `added_by` | `UUID` | `NOT NULL` | Staff/Admin JWT `sub` |
| `notes` | `VARCHAR(300)` | `NULL` | Optional mentor/batch note |
| `added_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |

- **Constraints & Indexes:** `uk_cohort_members_cohort_student UNIQUE (cohort_id, student_id)`, `idx_cohort_members_student` on `(student_id)`.

### 2.8 `placement_drives` & `drive_shortlists` Tables (`ADR-016`)
- **`placement_drives` (`com.kpr.pip.analytics.entity.PlacementDrive`):**

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `company_name` | `VARCHAR(150)` | `NOT NULL` | Recruiting company name |
| `role_title` | `VARCHAR(150)` | `NOT NULL` | Target job profile |
| `description` | `TEXT` | `NULL` | Drive eligibility notes |
| `drive_date` | `TIMESTAMP WITH TIME ZONE` | `NULL` | Scheduled drive date |
| `eligible_departments` | `JSONB` | `NOT NULL` | Array of department names or `["ALL"]` |
| `target_passing_year` | `INTEGER` | `NOT NULL`, `CHECK (2000..2100)` | Target graduating batch |
| `min_readiness_score` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Minimum composite readiness score |
| `min_aptitude_percentage` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Minimum aptitude avg percentage |
| `min_coding_solved` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Minimum distinct solved coding problems |
| `max_proctoring_strikes` | `INTEGER` | `NOT NULL`, default `3`, `CHECK (>= 0)` | Max cumulative proctoring strikes allowed |
| `exclude_eliminated` | `BOOLEAN` | `NOT NULL`, default `TRUE` | Exclude students with `aptitude_eliminated_count > 0` |
| `cohort_id` | `UUID` | `NULL`, `FK -> cohorts(id) ON DELETE SET NULL` | Optional cohort restriction |
| `status` | `VARCHAR(20)` | `NOT NULL`, default `'DRAFT'`, `CHECK` | `DRAFT \| OPEN \| SHORTLISTING \| CLOSED \| ARCHIVED` |
| `created_by` | `UUID` | `NOT NULL` | Core Auth JWT `sub` |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Indexes:** `idx_placement_drives_status_year` on `(status, target_passing_year)`, `idx_placement_drives_created_by` on `(created_by)`.

- **`drive_shortlists` (`com.kpr.pip.analytics.entity.DriveShortlist`):**

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `drive_id` | `UUID` | `NOT NULL`, `FK -> placement_drives(id) ON DELETE CASCADE` | Parent drive |
| `student_id` | `UUID` | `NOT NULL`, `FK -> synced_students(student_id) ON DELETE CASCADE` | Candidate student |
| `eligibility_matched` | `BOOLEAN` | `NOT NULL`, default `TRUE` | Whether snapshot matched drive thresholds |
| `stage` | `VARCHAR(30)` | `NOT NULL`, default `'ELIGIBLE'`, `CHECK` | `ELIGIBLE \| SHORTLISTED \| INTERVIEWING \| SELECTED \| REJECTED \| WITHDRAWN` |
| `readiness_score_at_eval` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Snapshot score at evaluation |
| `aptitude_avg_at_eval` | `NUMERIC(5, 2)` | `NOT NULL`, default `0.00`, `CHECK (0..100)` | Aptitude avg at evaluation |
| `coding_solved_at_eval` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Solved problems at evaluation |
| `reviewer_notes` | `VARCHAR(500)` | `NULL` | Staff placement remarks |
| `updated_by` | `UUID` | `NOT NULL` | Core Auth JWT `sub` |
| `created_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Constraints & Indexes:** `uk_drive_shortlists_drive_student UNIQUE (drive_id, student_id)`, `idx_drive_shortlists_drive_stage` on `(drive_id, stage)`, `idx_drive_shortlists_student` on `(student_id)`.

### 2.9 `analytics_audit_logs` Table (`com.kpr.pip.analytics.entity.AnalyticsAuditLog`)
Append-only audit trail for sync runs, readiness config edits, cohort mutations, drive shortlisting, and CSV exports (`ADR-016`).

| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `actor_id` | `UUID` | `NOT NULL` | JWT `sub` |
| `actor_email` | `VARCHAR(255)` | `NOT NULL` | JWT `email` |
| `actor_designation` | `VARCHAR(40)` | `NOT NULL` | JWT `designation` |
| `action` | `VARCHAR(60)` | `NOT NULL`, `CHECK` | `SYNC_TRIGGERED \| READINESS_CONFIG_UPDATED \| COHORT_CREATED \| COHORT_UPDATED \| COHORT_MEMBERS_UPDATED \| DRIVE_CREATED \| DRIVE_UPDATED \| DRIVE_SHORTLIST_GENERATED \| DRIVE_SHORTLIST_STAGE_UPDATED \| CSV_EXPORTED` |
| `resource_type` | `VARCHAR(40)` | `NOT NULL`, `CHECK` | `SYNC \| READINESS_CONFIG \| COHORT \| PLACEMENT_DRIVE \| EXPORT` |
| `resource_id` | `VARCHAR(120)` | `NULL` | Target entity UUID or export key |
| `metadata` | `JSONB` | `NOT NULL` | Compact structured audit context |
| `occurred_at` | `TIMESTAMP WITH TIME ZONE` | `NOT NULL` | `@PrePersist` |

- **Indexes:** `idx_audit_logs_occurred` on `(occurred_at DESC)`, `idx_audit_logs_actor` on `(actor_id, occurred_at DESC)`, `idx_audit_logs_action` on `(action, occurred_at DESC)`.

*(Seed Note: Flyway `V1__init_analytics_schema.sql` inserts the 3 initial `sync_checkpoints` rows (`AUTH`, `APTITUDE`, `COMPILER` with `last_sync_status = 'NEVER_RUN'`) and 1 default global `readiness_configs` row (`department = 'ALL'`, `aptitude_weight = 45.00`, `coding_weight = 45.00`, `consistency_weight = 10.00`, `ready_threshold_score = 70.00`, `developing_threshold_score = 40.00`, `is_active = TRUE`) with deterministic UUIDs so fresh boots work immediately.)*

---

## 3. Auth, Designation RBAC, Sync Resilience & CSV Export Guardrails

### 3.1 Dual Authentication (`RS256` JWT + Fail-Closed `X-Internal-Api-Key`)
- **Inbound User Auth (`services/analytics-service/`):**
  - `JwtVerificationService` verifies `RS256` Bearer tokens offline using `JWT_PUBLIC_KEY` (with optional `JWKS_URI` fallback, never holding `JWT_PRIVATE_KEY`), populating `AnalyticsUserPrincipal(id, email, role, designation, department, passingYear)`.
  - `FilterRegistrationBean<JwtAuthenticationFilter>` sets `enabled = false` so the filter executes strictly inside `SecurityFilterChain`.
- **Service-to-Service Internal Auth (`backend/`, `aptitude-service/`, `compiler-service/`):**
  - `InternalApiKeyFilter` guards `/api/v1/{auth,aptitude,compiler}/internal/**` using `MessageDigest.isEqual` on UTF-8 bytes of `X-Internal-Api-Key`.
  - **Fail-Closed:** Returns `503 SERVICE_UNAVAILABLE` (`INTERNAL_API_DISABLED`) whenever `app.internal.api-key` is blank, and `401 UNAUTHORIZED` (`INVALID_INTERNAL_API_KEY`) on missing/mismatched header. Ignored on user-facing routes.
  - `analytics-service` outbound `RestClient` (`connectTimeout=5s`, `readTimeout=15s`) sends `X-Internal-Api-Key` only when `app.internal.api-key` is non-blank.

### 3.2 Designation-Level RBAC Matrix (`ADR-017`)
| Capability / Endpoint Group | `STUDENT` (`REGULAR_STUDENT`, `LATERAL_STUDENT`) | `DEPARTMENT_COORDINATOR`, `DEPARTMENT_OFFICE` | `TECHNICAL_TRAINER` | `PLACEMENT_OFFICER`, `DIRECTOR_OF_PLACEMENT` | `ADMIN` (`PLATFORM_ADMIN`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `/actuator/health/**`, `/actuator/info` | `permitAll` | `permitAll` | `permitAll` | `permitAll` | `permitAll` |
| `/api/v1/analytics/me/**` | Self-only + anonymized `(dept, passingYear)` benchmarks (no peer PII) | `403` | `403` | `403` | `403` |
| `/overview`, `/students/**` | `403` | Scoped to `jwt.department` only (`403` on cross-dept filter/student) | Cross-department read | Cross-department read | Cross-department read |
| `/cohorts/**` | `403` | Create/manage cohorts in `jwt.department` only | Create/manage cross-dept cohorts | Create/manage cross-dept cohorts | Full access |
| `/drives` (Create/Update/Shortlist Gen) | `403` | `403` (cannot create/mutate drives) | Read-only | Full CRUD + shortlist generation | Full CRUD + shortlist generation |
| `/drives/{id}/shortlists/{studentId}` (`PATCH` stage) | `403` | Scoped to `jwt.department` students (`SHORTLISTED`/`ELIGIBLE` review only; `SELECTED`/`REJECTED` reserved for Placement/Admin) | Read-only | Full stage transitions | Full stage transitions |
| `/exports/*.csv` | `403` | Scoped to `jwt.department` only | Cross-department export | Cross-department export | Cross-department export |
| `POST /api/v1/analytics/sync` | `403` | `403` | Allowed (cooldown enforced) | Allowed (cooldown enforced) | Allowed (cooldown enforced) |
| `PUT /config/readiness` & `GET /audit-logs` | `403` | `403` | `403` | `DIRECTOR_OF_PLACEMENT` only (`403` for `PLACEMENT_OFFICER`) | Allowed |

### 3.3 Pull/Snapshot Sync Resilience & `dataFreshness` (`ADR-015`)
1. **Single-Flight + Cooldown:** `SyncOrchestrationService` holds an in-memory single-flight lock and enforces `analytics.sync.cooldown-seconds=${ANALYTICS_SYNC_COOLDOWN_SECONDS:60}` across manual sync triggers (`429 SYNC_COOLDOWN_ACTIVE` + `Retry-After` header).
2. **Incremental Watermark + Overlap:** Pulls pages (`size=200`) starting from `last_cursor_at - 5s` (clock-skew overlap buffer) using `updatedSince` (`backend/`, `aptitude-service/`) and `submittedSince` (`compiler-service/`). Upserts idempotently by upstream UUID and advances `last_cursor_at` only after page loop completion.
3. **Partial Failure Isolation:** Each upstream source (`AUTH`, `APTITUDE`, `COMPILER`) runs in an isolated try/catch unit. If one Render Free service is cold-starting or returns `5xx`/timeout, its `sync_checkpoints` row records `PARTIAL`/`FAILED` with truncated `last_error_message` (`<= 500` chars) while healthy sources persist and `ReadinessCalculationService` recomputes `student_readiness_snapshots` from local mirrors.
4. **Freshness Metadata:** `AnalyticsOverviewResponse`, `StudentSelfReadinessResponse`, and `SyncStatusResponse` include `DataFreshnessDto(Instant lastSyncedAt, boolean stale, int staleThresholdMinutes, List<SourceSyncStatusDto> sources)`. `stale = true` when `lastSyncedAt` is `null` or older than `analytics.sync.stale-after-minutes` (default `30`).
5. **Recomputing Readiness (`ReadinessCalculationService`):**
   - Resolves the active `readiness_configs` row matching `(department, passingYear)` -> `(department, null)` -> `('ALL', null)`.
   - `aptitudeAvgPercentage`: mean `percentage` across finalized attempts (`SUBMITTED | TIMED_OUT | ELIMINATED`).
   - `codingScore`: weighted blend of distinct problems solved vs. `minCodingSolved` (`70%` weight) and mean `score_percentage` of best submissions per attempted problem (`30%` weight), capped at `100.00`.
   - `consistencyScore`: `min(100, (finalizedAttempts / max(1, minAptitudeTests)) * 50 + (codingProblemsSolved / max(1, minCodingSolved)) * 50)` minus `min(30, aptitudeEliminatedCount * 15)`, clamped `[0.00, 100.00]`.
   - `overallReadinessScore`: `round((aptitudeAvg * aptitudeWeight + codingScore * codingWeight + consistencyScore * consistencyWeight) / 100, 2)`.
   - `readinessBand`: `READY` (`>= readyThresholdScore`), `DEVELOPING` (`>= developingThresholdScore`), else `AT_RISK`.

### 3.4 Render 512 MB & Streaming CSV Export Guardrails (`ADR-018`)
- **Container & Pool Guardrails:**
  - `JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=50.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"`.
  - Hikari `maximum-pool-size=${DB_POOL_MAX:5}`, `spring.jpa.open-in-view=false`.
  - Zero headless PDF libraries (Chromium/Puppeteer/Flying Saucer/iText prohibited); printable views use browser Print CSS.
- **Streaming CSV Export (`CsvExportService`):**
  - Pre-checks filtered row count; if `> analytics.export.max-rows` (`${ANALYTICS_MAX_EXPORT_ROWS:10000}`), aborts before streaming with `422 EXPORT_ROW_LIMIT_EXCEEDED`.
  - Streams via Spring MVC `StreamingResponseBody` in paged chunks (`size = 250`), flushing directly to `UTF-8` `OutputStreamWriter` (`Content-Type: text/csv; charset=utf-8`, `Content-Disposition: attachment; filename="..."`, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`).
  - **DDE Formula Injection Neutralization (`CsvSanitizer`):** Any non-null cell value whose raw value (or value after trimming leading ASCII spaces) begins with `=`, `+`, `-`, `@`, `\t` (`0x09`), or `\r` (`0x0D`) is prefixed with `'` before RFC 4180 double-quote escaping.

---

## 4. REST API & RFC 7807 `ProblemDetail` Contract

### 4.1 Upstream Internal Feed Endpoints (`X-Internal-Api-Key` Only)
All 3 endpoints use `PagedResponse<T>` (`content`, `page`, `size`, `totalElements`, `totalPages`), cap `size` at `500` (default `200`), order deterministically by timestamp ASC + UUID ASC, and return `401 INVALID_INTERNAL_API_KEY` or `503 INTERNAL_API_DISABLED` on auth misconfiguration.

1. **`backend/` (`:8081`) — `GET /api/v1/auth/internal/users`**
   - Query params: `updatedSince` (optional ISO-8601 `Instant`), `role` (optional `STUDENT | STAFF | ADMIN`), `page` (`0`), `size` (`200`, max `500`).
   - Response `200 OK`: `PagedResponse<InternalUserSnapshotResponse(UUID id, String name, String email, Role role, Designation designation, String department, Integer passingYear, boolean active, Instant createdAt, Instant updatedAt)>`.
2. **`services/aptitude-service/` (`:8082`) — `GET /api/v1/aptitude/internal/summary/attempts`**
   - Query params: `updatedSince` (optional ISO-8601 `Instant`), `page` (`0`), `size` (`200`, max `500`).
   - Response `200 OK`: `PagedResponse<InternalAttemptSummaryResponse(UUID attemptId, UUID testId, String testTitle, String testDepartment, UUID studentId, String studentEmail, String studentDepartment, Integer studentPassingYear, Designation studentDesignation, AttemptStatus status, BigDecimal rawScore, BigDecimal maxScore, BigDecimal percentage, boolean passed, Integer strikeCount, Instant startedAt, Instant submittedAt, Instant updatedAt)>`.
3. **`services/compiler-service/` (`:8083`) — `GET /api/v1/compiler/internal/summary/submissions`**
   - Query params: `submittedSince` (optional ISO-8601 `Instant`), `page` (`0`), `size` (`200`, max `500`).
   - Response `200 OK`: `PagedResponse<InternalSubmissionSummaryResponse(UUID submissionId, UUID problemId, String problemSlug, String problemTitle, ProblemDifficulty difficulty, UUID studentId, String studentEmail, String studentDepartment, Integer studentPassingYear, Designation studentDesignation, ProgrammingLanguage language, SubmissionVerdict verdict, Integer passedCases, Integer totalCases, BigDecimal scorePercentage, Long executionTimeMs, Instant submittedAt)>`.

### 4.2 Analytics Service Endpoints (`/api/v1/analytics/**`, `:8084`)

#### A. Student Self-Service (`/api/v1/analytics/me`) — `ROLE_STUDENT`
1. `GET /api/v1/analytics/me/readiness` -> `200 OK` `StudentSelfReadinessResponse` (`studentProfile`, personal readiness/aptitude/coding breakdown, `cohortBenchmarks` with anonymized `(department, passingYear)` mean, percentile, and band distribution — **zero peer PII**, `activeConfigSummary`, `dataFreshness`)
2. `GET /api/v1/analytics/me/drives` (`page`, `size <= 50`) -> `200 OK` `PagedResponse<StudentDriveStatusResponse>` (open/shortlisting drives matching student cohort or having an explicit `drive_shortlists` entry for `principal.id`)

#### B. Overview & Student Readiness (`/api/v1/analytics`) — `STAFF`, `ADMIN` (Designation-Scoped)
3. `GET /api/v1/analytics/overview` (`department?`, `passingYear?`) -> `200 OK` `AnalyticsOverviewResponse` (`totalStudents`, `activeStudents`, `readyCount`, `developingCount`, `atRiskCount`, `avgReadinessScore`, `avgAptitudePercentage`, `avgCodingSolved`, `departmentBreakdown`, `bandDistribution`, `dataFreshness`)
4. `GET /api/v1/analytics/students` (`department?`, `passingYear?`, `readinessBand?`, `minScore?`, `maxScore?`, `search?`, `sortBy?`, `sortDir?`, `page`, `size <= 100`) -> `200 OK` `PagedResponse<StudentReadinessSummaryResponse>`
5. `GET /api/v1/analytics/students/{studentId}` -> `200 OK` `StudentReadinessDetailResponse` (snapshot + recent aptitude attempts + recent coding submissions + cohorts + drive shortlists)

#### C. Cohorts (`/api/v1/analytics/cohorts`) — `STAFF`, `ADMIN` (Department-Scoped for Dept Staff)
6. `POST /api/v1/analytics/cohorts` -> `CreateCohortRequest` -> `201 Created` `CohortDetailResponse`
7. `GET /api/v1/analytics/cohorts` (`department?`, `passingYear?`, `cohortType?`, `archived?`, `page`, `size <= 100`) -> `200 OK` `PagedResponse<CohortSummaryResponse>`
8. `GET /api/v1/analytics/cohorts/{cohortId}` -> `200 OK` `CohortDetailResponse`
9. `PUT /api/v1/analytics/cohorts/{cohortId}` -> `UpdateCohortRequest` -> `200 OK` `CohortDetailResponse`
10. `POST /api/v1/analytics/cohorts/{cohortId}/members` -> `UpdateCohortMembersRequest { addStudentIds, removeStudentIds, notes? }` -> `200 OK` `CohortDetailResponse`
11. `GET /api/v1/analytics/cohorts/{cohortId}/members` (`page`, `size <= 100`) -> `200 OK` `PagedResponse<StudentReadinessSummaryResponse>`

#### D. Placement Drives & Shortlists (`/api/v1/analytics/drives`)
12. `POST /api/v1/analytics/drives` -> `CreatePlacementDriveRequest` -> `201 Created` `PlacementDriveDetailResponse`
13. `GET /api/v1/analytics/drives` (`status?`, `targetPassingYear?`, `department?`, `page`, `size <= 100`) -> `200 OK` `PagedResponse<PlacementDriveSummaryResponse>`
14. `GET /api/v1/analytics/drives/{driveId}` -> `200 OK` `PlacementDriveDetailResponse`
15. `PUT /api/v1/analytics/drives/{driveId}` -> `UpdatePlacementDriveRequest` -> `200 OK` `PlacementDriveDetailResponse`
16. `POST /api/v1/analytics/drives/{driveId}/shortlists/generate` -> `200 OK` `DriveShortlistGenerationResponse` (idempotently inserts `ELIGIBLE` rows for newly matching candidates while preserving existing manual stage decisions)
17. `GET /api/v1/analytics/drives/{driveId}/shortlists` (`stage?`, `department?`, `page`, `size <= 100`) -> `200 OK` `PagedResponse<DriveShortlistEntryResponse>`
18. `PATCH /api/v1/analytics/drives/{driveId}/shortlists/{studentId}` -> `UpdateShortlistStageRequest { stage, reviewerNotes? }` -> `200 OK` `DriveShortlistEntryResponse`

#### E. Config, Sync, Streaming Exports & Audit (`/api/v1/analytics`)
19. `GET /api/v1/analytics/config/readiness` -> `200 OK` `List<ReadinessConfigResponse>`
20. `PUT /api/v1/analytics/config/readiness` -> `UpsertReadinessConfigRequest` -> `200 OK` `ReadinessConfigResponse` (`DIRECTOR_OF_PLACEMENT`, `ADMIN`)
21. `GET /api/v1/analytics/sync/status` -> `200 OK` `SyncStatusResponse`
22. `POST /api/v1/analytics/sync` (`force?`) -> `200 OK` `SyncStatusResponse` (or `429 SYNC_COOLDOWN_ACTIVE` with `Retry-After`)
23. `GET /api/v1/analytics/exports/readiness.csv` (`department?`, `passingYear?`, `readinessBand?`, `cohortId?`) -> `200 OK` `text/csv; charset=utf-8` stream
24. `GET /api/v1/analytics/exports/drives/{driveId}/shortlist.csv` (`stage?`, `department?`) -> `200 OK` `text/csv; charset=utf-8` stream
25. `GET /api/v1/analytics/audit-logs` (`action?`, `page`, `size <= 100`) -> `200 OK` `PagedResponse<AnalyticsAuditLogResponse>` (`DIRECTOR_OF_PLACEMENT`, `ADMIN`)

### 4.3 RFC 7807 `ProblemDetail` Error Contract (`application/problem+json`)
Every error returns `ProblemDetail` (`type: "https://kpr-pip.local/problems/<suffix>"`, `title`, `status`, `detail`, `instance`, `timestamp`, `errorCode`, plus `fieldErrors` on `400`):
- **`400`:** `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `INVALID_UUID`, `INVALID_FILTER_RANGE`
- **`401`:** `UNAUTHORIZED`, `TOKEN_INVALID`, `TOKEN_EXPIRED`, `INVALID_INTERNAL_API_KEY`
- **`403`:** `ACCESS_DENIED`, `DEPARTMENT_SCOPE_VIOLATION`
- **`404`:** `STUDENT_NOT_FOUND`, `COHORT_NOT_FOUND`, `DRIVE_NOT_FOUND`, `SHORTLIST_ENTRY_NOT_FOUND`, `READINESS_CONFIG_NOT_FOUND`
- **`409`:** `COHORT_NAME_EXISTS`, `COHORT_TYPE_IMMUTABLE`, `DRIVE_NOT_OPEN_FOR_SHORTLIST`, `DATA_INTEGRITY_CONFLICT`
- **`422`:** `INVALID_WEIGHT_SUM`, `EXPORT_ROW_LIMIT_EXCEEDED`, `INVALID_SHORTLIST_TRANSITION`, `COHORT_NOT_CURATED`
- **`429`:** `SYNC_COOLDOWN_ACTIVE` (`Retry-After`)
- **`500`:** `INTERNAL_ERROR`
- **`503`:** `INTERNAL_API_DISABLED`, `UPSTREAM_SYNC_UNAVAILABLE`

---

## 5. Gate 1 Open Choices for Developer Approval

1. **Pull/Snapshot Mirroring vs. Live Fan-Out Aggregation (`ADR-015`):** Persist local mirrors (`synced_students`, `synced_aptitude_attempts`, `synced_coding_submissions`, `student_readiness_snapshots`) in `kpr_pip_analytics` via incremental `X-Internal-Api-Key` syncs and expose `dataFreshness` (**recommended** — prevents Render Free cold-start cascading timeouts and keeps queries `< 20 ms`) vs. live fan-out HTTP queries on every dashboard request.
2. **Configurable Readiness Formula (`ADR-016`):** Support `readiness_configs` (`45%` aptitude + `45%` coding + `10%` consistency default, `READY >= 70`, `DEVELOPING >= 40`, editable by `DIRECTOR_OF_PLACEMENT` & `ADMIN`) (**recommended** — transparent & adaptable across placement cycles) vs. hardcoded `50/50` scoring.
3. **Sync Trigger Policy & Cooldown (`ADR-015`, `ADR-017`):** Restrict manual `POST /api/v1/analytics/sync` to `PLACEMENT_OFFICER`, `TECHNICAL_TRAINER`, `DIRECTOR_OF_PLACEMENT`, and `ADMIN` with a `60s` single-flight cooldown + optional scheduled sync (**recommended** — avoids stampeding sleeping upstream Render containers) vs. triggering upstream syncs on every `GET /overview`.
4. **CSV Streaming vs. Server-Side PDF (`ADR-018`):** Stream DDE-sanitized UTF-8 CSV exports via `StreamingResponseBody` (`<= 10000` rows) + browser `@media print` summaries (**recommended** — fits 512 MB Render memory safely without headless Chromium/PDF bloat) vs. bundling server-side PDF rendering.
5. **Frontend Analytics Route Layout (`ADR-019`):** Dedicated routes `/analytics` (role-aware Student Readiness Hub / Staff Overview), `/analytics/cohorts`, `/analytics/drives`, and `/analytics/reports`, all wrapped in `<Suspense>` and guarded by `proxy.ts` (**recommended**) vs. embedding all tables into `/dashboard`.

---

## 6. Execution Checklist (Stage-Gate Pipeline)

### Gate 1: Planning
- [x] `solution-architect` — Audited Sprint 3 baseline (`backend/`, `aptitude-service/`, `compiler-service/`, `frontend/`, `render.yaml`); authored `ADR-015`–`ADR-019` in [docs/ADRs.md](../ADRs.md).
- [x] `sde-agent` — Finalized `kpr_pip_analytics` Flyway schema, upstream internal feed contracts, designation-level RBAC matrix, sync resilience & CSV DDE-sanitization guardrails, REST/`ProblemDetail` spec, frontend module layout, and Stage-Gate checklist.
- [x] **Developer Approval:** Approved `docs/sprints/sprint-4-analytics.md` & the 5 Gate 1 defaults before Gate 2 begins.

### Gate 2: Development (Strict Layer Order)
- [x] **`db-specialist`** — Bootstrap `services/analytics-service/` (`pom.xml`, `mvnw`, `application.properties`, `application-test.properties`, `V1__init_analytics_schema.sql`, JPA entities `SyncCheckpoint`, `SyncedStudent`, `SyncedAptitudeAttempt`, `SyncedCodingSubmission`, `ReadinessConfig`, `StudentReadinessSnapshot`, `Cohort`, `CohortMember`, `PlacementDrive`, `DriveShortlist`, `AnalyticsAuditLog`, enums, JSONB mappings, and repositories).
- [x] **`dto-developer`** — Create immutable Java `record` DTOs with `jakarta.validation` constraints under `com.kpr.pip.analytics.dto.*` (ensuring zero peer PII in `StudentSelfReadinessResponse`), plus internal feed response DTOs in `backend/`, `services/aptitude-service/`, and `services/compiler-service/`.
- [x] **`business-logic-developer`** — Implement `ProblemDetailFactory` (`https://kpr-pip.local/problems/`, `fieldErrors`), `GlobalExceptionHandler`, `UpstreamSyncClient` (`RestClient` with `X-Internal-Api-Key` + bounded timeouts), `SyncOrchestrationService` (single-flight lock, `60s` cooldown, incremental checkpoints, partial-failure isolation), `ReadinessCalculationService`, `CohortService`, `PlacementDriveService`, `CsvSanitizer` + streaming `CsvExportService` (`maxExportRows=10000`), and `AuditLogService`.
- [x] **`auth-developer`** — Implement `JwtVerificationService` (static `JWT_PUBLIC_KEY` + optional `JWKS_URI`), `JwtAuthenticationFilter`, `AnalyticsUserPrincipal` (designation-level department/action scoping), `FilterRegistrationBean.setEnabled(false)`, RFC 7807 handlers, CORS, and `SecurityConfig` in `analytics-service`; plus add fail-closed `InternalApiKeyFilter` (`MessageDigest.isEqual`) & `/internal/**` rules to `backend/` and `services/aptitude-service/`.
- [x] **`controller-designer`** — Implement `StudentAnalyticsController`, `OverviewAnalyticsController`, `CohortController`, `PlacementDriveController`, `ReadinessConfigController`, `SyncController`, `ExportController`, and `AuditLogController` in `analytics-service`; implement `InternalUserDirectoryController` (`backend/`), `InternalSummaryController` (`aptitude-service/`), and `GET /api/v1/compiler/internal/summary/submissions` (`compiler-service/`); add unit & MockMvc integration tests (`JwtVerificationServiceTest`, `SyncOrchestrationServiceTest`, `CsvSanitizerTest`, `AnalyticsControllerIntegrationTest`, and upstream internal feed tests).
- [x] **`middleware`** — Update `frontend/lib/auth/routeConfig.ts` & `frontend/proxy.ts` to protect `/analytics/:path*`; update `frontend/lib/apiClient.ts` (`getAnalyticsApiBaseUrl()`, `shouldAttachBearerToken` allowlist, and authenticated Blob CSV download helper with single-flight `401` refresh).
- [x] **`ux`** — Build `frontend/modules/analytics/types/analytics.types.ts`, `services/analyticsService.ts` (including Blob CSV export downloads), and hooks (`useStudentReadiness`, `useAnalyticsOverview`, `useCohorts`, `usePlacementDrives`, `useSyncStatus`).
- [x] **`UI`** — Build App Router pages (`/analytics`, `/analytics/cohorts`, `/analytics/drives`, `/analytics/reports` wrapped in `<Suspense>`), `frontend/modules/analytics/components/**` (role-aware student & staff/admin views, `dataFreshness` banner, printable & CSV export controls), and wire navigation links in `DashboardShell.tsx` for `STUDENT`, `STAFF`, and `ADMIN`.

### Gate 3: Testing Criteria
- [x] **`backend-qa-engineer`** — Verify `./mvnw test` passes 100% across `backend/`, `services/aptitude-service/`, `services/compiler-service/`, and `services/analytics-service/` (Flyway H2+Postgres validation, `X-Internal-Api-Key` constant-time & fail-closed `503`, incremental sync checkpoints & partial failure resilience, cooldown `429`, designation RBAC & department scoping, student anonymized benchmarks, cohort/drive shortlist transitions, streaming CSV DDE neutralization & `10000`-row cap, `/actuator/health`).
- [x] **`frontend-e2e-tester`** — Verify `npx tsc --noEmit`, `npm run lint`, and `npm run build` pass across all routes including `/analytics`, `/analytics/cohorts`, `/analytics/drives`, and `/analytics/reports`, plus `proxy.ts` protection and authenticated CSV Blob download handling.
- [x] **`security-load-auditor`** — Audit zero `JWT_PRIVATE_KEY` in `analytics-service`, fail-closed `INTERNAL_API_KEY` across all 4 services, zero peer PII leakage to `STUDENT` role, department isolation for `DEPARTMENT_COORDINATOR`/`DEPARTMENT_OFFICE`, CSV formula neutralization (`=`, `+`, `-`, `@`, `\t`, `\r`), explicit CORS, `open-in-view=false`, and Hikari pool `<= 5`.

### Gate 4: Deployment & Render Readiness
- [x] **`render-devops-engineer`** — Create hardened `services/analytics-service/Dockerfile` (multi-stage `dependency:go-offline`, `eclipse-temurin:21-jre-alpine`, non-root user, `-XX:MaxRAMPercentage=50.0`), `.dockerignore`, and update root `render.yaml` (`kpr-pip-analytics-db`, `kpr-pip-analytics-service` with `healthCheckPath: /actuator/health`, `DB_POOL_MAX: 5`, `AUTH_SERVICE_URL`, `APTITUDE_SERVICE_URL`, `COMPILER_SERVICE_URL`, plus `INTERNAL_API_KEY` on `kpr-pip-backend` and `kpr-pip-aptitude-service`).
- [x] **`cloud-release-manager`** — Create `services/analytics-service/.env.example`, update `frontend/.env.example` with `NEXT_PUBLIC_ANALYTICS_API_URL`, add `.github/workflows/sprint-4-ci.yml`, update `docs/ROADMAP.md`, and document post-deploy smoke tests in `docs/DEPLOYMENT.md`.

## Definition of Done
- [x] `./mvnw test` passes across `backend/`, `services/aptitude-service/`, `services/compiler-service/`, and `services/analytics-service/`
- [x] `npx tsc --noEmit`, `npm run lint`, and `npm run build` pass in `frontend/`
- [x] Security & export audit green (`security-load-auditor`)
- [x] Render deployment artifacts (`Dockerfile`, `render.yaml`, `.env.example`, `sprint-4-ci.yml`) verified
- [x] Architecture & learning notes reviewed before committing Sprint 4
