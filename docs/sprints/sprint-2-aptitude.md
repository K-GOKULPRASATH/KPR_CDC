# Sprint 2: Aptitude & AI-Proctoring Engine

**Target Backend:** `services/aptitude-service/` (Spring Boot `4.2.0`, Java `21`, Port `${PORT:8082}`, Package `com.kpr.pip.aptitude`, DB: `kpr_pip_aptitude`)  
**Target Frontend:** `frontend/modules/aptitude/`, `frontend/lib/`, `frontend/app/aptitude/` (Next.js `16.4.6`, React `19.3.0`, Tailwind `4.3.3`)  
**Architecture Decisions:** See [docs/ADRs.md](../ADRs.md) (`ADR-001`, `ADR-002`, `ADR-004`, `ADR-006`, `ADR-007`–`ADR-010`)  
**Reference Baseline:** [docs/sprints/sprint-1-auth.md](./sprint-1-auth.md)

---

## 1. Baseline Gap Analysis (Observed)

### 1.1 Greenfield `services/aptitude-service/` vs. Sprint 1 `backend/`
- **Current State:** `services/aptitude-service/` does not exist yet (referenced as a Sprint 2 target in [ROADMAP.md](../ROADMAP.md)).
- **Reusable Patterns from `backend/`:**
  - `backend/pom.xml`: Spring Boot `4.2.0`, Java `21`, `actuator`, `data-jpa`, `flyway` + `flyway-database-postgresql`, `security`, `validation`, `webmvc`, `jjwt` `0.12.6`, `postgresql` (`runtime`), and `h2` (`test`).
  - `ProblemDetailFactory`, `GlobalExceptionHandler`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, and stateless `SecurityConfig` (`@EnableMethodSecurity`).
  - `application.properties`: `spring.jpa.open-in-view=false`, `spring.jpa.hibernate.ddl-auto=${JPA_DDL_AUTO:validate}`, Hikari pool capped at `DB_POOL_MAX:5` for Render PostgreSQL limits.
- **Key Deltas in `services/aptitude-service/`:**
  - **No local identity/credential tables:** Does not store `users` or `refresh_tokens`, has no `PasswordEncoder`, and **must not** receive `JWT_PRIVATE_KEY` (`ADR-001`, `ADR-002`). Verifies incoming `RS256` tokens via `JWT_PUBLIC_KEY` (with optional `JWKS_URI` fallback).
  - **JSONB Mapping & H2 Test Compatibility:** `questions.options_json`, `test_attempts.proctoring_summary`, and `proctoring_events.metadata` use PostgreSQL `JSONB`. Avoid PostgreSQL-only DDL clauses such as `USING GIN (...)` in `V1__init_aptitude_schema.sql` so H2 `MODE=PostgreSQL` (`application-test.properties`) can execute the exact same Flyway script during unit/MockMvc tests.

### 1.2 Migration from `AI-MAT/` vs. Deferred to Sprint 3
- **Audited `AI-MAT/` Issues Fixed in Sprint 2:**
  1. `AI-MAT/firestore.rules:65-67` allowed any signed-in user to read/write `proctoringSessions/{sessionId}`; `AI-MAT/src/app/result/page.tsx` queried Firestore directly with `isCorrect` exposed and scored client-side; `POST /api/exam/submit` trusted client-supplied `testsPassed`.
  2. `AI-MAT/next.config.ts` suppressed `typescript.ignoreBuildErrors` and `eslint.ignoreDuringBuilds`; `prisma`/`@prisma/client` were missing from `AI-MAT/package.json` while runtime SQL hit Neon HTTP directly (`neon.ts`).
  3. `Timer` hardcoded `30 * 60` client-side and failed to submit answers on timeout; `ExamClientPage` blocked all `keydown` events globally; `ProctoringProvider` loaded TF.js models twice (main thread + worker) and synced base64 JPEGs into Firestore; `IdentityCapturePage` had an uncancelled `2s` auto-submit timer.
- **Migrated & Hardened in Sprint 2:**
  - Normalized PostgreSQL question bank, tests, candidate assignments, server-enforced attempts/timers, server-side MCQ grading, and append-only `JSONB` proctoring telemetry (no raw image blobs in PostgreSQL).
  - Pre-exam consent, system check (camera/mic, `displaySurface: "monitor"`, `screen.isExtended`, fullscreen), local TF.js room scan (replacing Genkit/Gemini `roomScanValidation`), single-instance TF.js Web Worker (`@tensorflow/tfjs`, `@tensorflow-models/coco-ssd`, `@tensorflow-models/blazeface`), Web Audio noise monitor, and DOM focus/fullscreen monitors.
- **Retired from `AI-MAT/`:** `firebase`, `genkit`, `@genkit-ai/googleai`, Neon HTTP `sqlQuery`, HMAC exam link tokens (`createExamLinkToken`), and build-error suppression.
- **Deferred to Sprint 3 (`services/compiler-service:8083`):** Coding question type (`CODING`), `CodingSubmission`, `/api/compile`, and server-to-server execution via `AISDOP Compiler/` (`ADR-005`, `ADR-006`).

### 1.3 Observed `frontend/` Integration Gap (Critical)
- In `frontend/lib/apiClient.ts`, `shouldAttachBearerToken(resolvedUrl)` only attaches `Authorization: Bearer` when `targetUrl.origin` matches `NEXT_PUBLIC_API_URL` (`http://localhost:8081`) or `window.location.origin`. Sprint 2 must add `NEXT_PUBLIC_APTITUDE_API_URL` (`http://localhost:8082`) and allowlist it in `shouldAttachBearerToken` so `frontend/modules/aptitude/` shares the in-memory `accessToken` and single-flight `401` refresh mutex.
- `frontend/proxy.ts` and `frontend/lib/auth/routeConfig.ts` already protect `/aptitude/:path*` via `kpr_refresh_token`.
- `frontend/next.config.ts` enables `cacheComponents: true` and `partialPrefetching: true` — all `/aptitude/**` routes must wrap dynamic Client Components in `<Suspense>`.

---

## 2. PostgreSQL Schema (`kpr_pip_aptitude` / `V1__init_aptitude_schema.sql`)

All entities use UUID primary keys (`GenerationType.UUID`), `Instant` UTC timestamps (`TIMESTAMPTZ`), explicit constraints, and `spring.jpa.open-in-view=false`.

### 2.1 `questions` Table (`com.kpr.pip.aptitude.entity.Question`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `title` | `VARCHAR(200)` | `NOT NULL` | Short question title |
| `prompt` | `TEXT` | `NOT NULL` | Full MCQ question stem |
| `category` | `VARCHAR(40)` | `NOT NULL`, `CHECK` | `QUANTITATIVE \| LOGICAL \| VERBAL \| TECHNICAL_MCQ` |
| `difficulty` | `VARCHAR(20)` | `NOT NULL`, `CHECK` | `EASY \| MEDIUM \| HARD` |
| `options_json` | `JSONB` | `NOT NULL` | Array of 2..6 objects: `[{"index":0,"text":"..."}, ...]` |
| `correct_option_index` | `INTEGER` | `NOT NULL`, `CHECK (>= 0)` | 0-based index into `options_json`; never sent to students |
| `explanation` | `TEXT` | `NULL` | Shown only to staff/admin |
| `marks` | `INTEGER` | `NOT NULL`, default `1`, `CHECK (> 0)` | Positive marks |
| `negative_marks` | `NUMERIC(5,2)` | `NOT NULL`, default `0.00`, `CHECK (>= 0)` | Deducted on wrong answer |
| `is_active` | `BOOLEAN` | `NOT NULL`, default `true` | Soft-delete flag when referenced by historical attempts |
| `created_by` | `UUID` | `NOT NULL` | Core Auth JWT `sub` (logical ref, no cross-DB FK) |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Indexes:** `idx_questions_category_difficulty` on `(category, difficulty, is_active)`, `idx_questions_created_by` on `(created_by)`.

### 2.2 `tests` Table (`com.kpr.pip.aptitude.entity.TestAssessment`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `title` | `VARCHAR(200)` | `NOT NULL` | Assessment name |
| `description` | `TEXT` | `NULL` | Instructions/summary |
| `department` | `VARCHAR(100)` | `NOT NULL` | Target department (`CSE`, `CSBS`, `AI & DS`, `ALL`, etc.) |
| `target_passing_year` | `INTEGER` | `NULL` | Optional cohort passing year (e.g., `2027` matching `23cb001` & `24cbl03`; `NULL` = all batches) |
| `assignment_mode` | `VARCHAR(20)` | `NOT NULL`, default `'DEPARTMENT'`, `CHECK` | `DEPARTMENT \| ASSIGNED_ONLY` |
| `duration_minutes` | `INTEGER` | `NOT NULL`, `CHECK (1..240)` | Server-enforced exam timer |
| `grace_window_seconds` | `INTEGER` | `NOT NULL`, default `30`, `CHECK (0..300)` | Late-submit network/clock-skew buffer |
| `max_strikes` | `INTEGER` | `NOT NULL`, default `3`, `CHECK (1..10)` | Proctoring strike auto-elimination threshold |
| `pass_percentage` | `NUMERIC(5,2)` | `NOT NULL`, default `50.00`, `CHECK (0..100)` | Passing threshold |
| `shuffle_questions` | `BOOLEAN` | `NOT NULL`, default `false` | Deterministic or shuffled order |
| `proctoring_required` | `BOOLEAN` | `NOT NULL`, default `true` | Enables camera/screen/worker enforcement |
| `status` | `VARCHAR(20)` | `NOT NULL`, default `'DRAFT'`, `CHECK` | `DRAFT \| PUBLISHED \| ARCHIVED` |
| `starts_at` | `TIMESTAMPTZ` | `NULL` | Optional window open |
| `ends_at` | `TIMESTAMPTZ` | `NULL`, `CHECK (ends_at IS NULL OR starts_at IS NULL OR ends_at > starts_at)` | Optional window close |
| `created_by` | `UUID` | `NOT NULL` | Core Auth JWT `sub` |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Indexes:** `idx_tests_status_department` on `(status, department)`, `idx_tests_window` on `(starts_at, ends_at)`, `idx_tests_created_by` on `(created_by)`.

### 2.3 `test_questions` Table (`com.kpr.pip.aptitude.entity.TestQuestion`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `test_id` | `UUID` | `NOT NULL`, `FK -> tests(id) ON DELETE CASCADE` | Composite PK part 1 |
| `question_id` | `UUID` | `NOT NULL`, `FK -> questions(id) ON DELETE RESTRICT` | Composite PK part 2 |
| `display_order` | `INTEGER` | `NOT NULL`, `CHECK (>= 0)` | `UNIQUE (test_id, display_order)` (`uk_test_questions_order`) |
| `marks_override` | `INTEGER` | `NULL`, `CHECK (marks_override IS NULL OR marks_override > 0)` | Optional per-test mark override |

- **Constraints & Indexes:** `PRIMARY KEY (test_id, question_id)`, `uk_test_questions_order (test_id, display_order)`, `idx_test_questions_question_id (question_id)`.

### 2.4 `test_assignments` Table (`com.kpr.pip.aptitude.entity.TestAssignment`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `test_id` | `UUID` | `NOT NULL`, `FK -> tests(id) ON DELETE CASCADE` | Target test |
| `student_email` | `VARCHAR(255)` | `NOT NULL` | Lowercased & trimmed |
| `assigned_by` | `UUID` | `NOT NULL` | Staff/Admin JWT `sub` |
| `assigned_at` | `TIMESTAMPTZ` | `NOT NULL` | `@PrePersist` |

- **Constraints & Indexes:** `uk_test_assignments_test_email UNIQUE (test_id, student_email)`, `idx_test_assignments_email (student_email)`.

### 2.5 `test_attempts` Table (`com.kpr.pip.aptitude.entity.TestAttempt`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `test_id` | `UUID` | `NOT NULL`, `FK -> tests(id) ON DELETE RESTRICT` | Target test |
| `student_id` | `UUID` | `NOT NULL` | Core Auth JWT `sub` |
| `student_email` | `VARCHAR(255)` | `NOT NULL` | Snapshot from JWT `email` |
| `student_department` | `VARCHAR(100)` | `NOT NULL` | Snapshot from JWT `department` |
| `student_passing_year` | `INTEGER` | `NULL` | Snapshot from JWT `passingYear` (e.g., `2027`) |
| `student_designation` | `VARCHAR(40)` | `NOT NULL` | Snapshot from JWT `designation` (`REGULAR_STUDENT \| LATERAL_STUDENT`) |
| `status` | `VARCHAR(25)` | `NOT NULL`, `CHECK` | `IN_PROGRESS \| SUBMITTED \| TIMED_OUT \| ELIMINATED` |
| `consent_accepted_at` | `TIMESTAMPTZ` | `NOT NULL` | Pre-exam consent timestamp |
| `system_check_passed` | `BOOLEAN` | `NOT NULL`, default `false` | Cam/mic/screen check gate |
| `room_scan_passed` | `BOOLEAN` | `NOT NULL`, default `false` | Local TF.js room scan gate |
| `started_at` | `TIMESTAMPTZ` | `NOT NULL` | Server start UTC timestamp |
| `expires_at` | `TIMESTAMPTZ` | `NOT NULL` | `started_at + duration_minutes` |
| `submitted_at` | `TIMESTAMPTZ` | `NULL` | Finalization timestamp |
| `strike_count` | `INTEGER` | `NOT NULL`, default `0`, `CHECK (>= 0)` | Authoritative server strike count |
| `raw_score` | `NUMERIC(8,2)` | `NOT NULL`, default `0.00` | Server-computed score (floored at `0.00`) |
| `max_score` | `NUMERIC(8,2)` | `NOT NULL`, default `0.00` | Sum of effective question marks |
| `percentage` | `NUMERIC(5,2)` | `NOT NULL`, default `0.00` | `round((raw_score / max_score) * 100, 2)` |
| `passed` | `BOOLEAN` | `NOT NULL`, default `false` | `false` if `ELIMINATED` or `< pass_percentage` |
| `correct_count` | `INTEGER` | `NOT NULL`, default `0` | Graded correct count |
| `wrong_count` | `INTEGER` | `NOT NULL`, default `0` | Graded wrong count |
| `unanswered_count` | `INTEGER` | `NOT NULL`, default `0` | Unanswered count |
| `proctoring_summary` | `JSONB` | `NOT NULL` | Aggregate summary JSON (see §2.8) |
| `version` | `BIGINT` | `NOT NULL`, default `0` | `@Version` optimistic lock |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | `@PrePersist` |
| `updated_at` | `TIMESTAMPTZ` | `NOT NULL` | `@PrePersist` / `@PreUpdate` |

- **Constraints & Indexes:** `uk_test_attempts_test_student UNIQUE (test_id, student_id)`, `idx_test_attempts_student_started (student_id, started_at DESC)`, `idx_test_attempts_test_status (test_id, status)`.

### 2.6 `attempt_answers` Table (`com.kpr.pip.aptitude.entity.AttemptAnswer`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `attempt_id` | `UUID` | `NOT NULL`, `FK -> test_attempts(id) ON DELETE CASCADE` | Parent attempt |
| `question_id` | `UUID` | `NOT NULL`, `FK -> questions(id) ON DELETE RESTRICT` | Answered question |
| `selected_option_index` | `INTEGER` | `NULL`, `CHECK (selected_option_index IS NULL OR selected_option_index >= 0)` | `NULL` if cleared |
| `is_correct` | `BOOLEAN` | `NULL` | `NULL` while `IN_PROGRESS`; populated on finalize |
| `marks_awarded` | `NUMERIC(6,2)` | `NULL` | `NULL` while `IN_PROGRESS`; populated on finalize |
| `answered_at` | `TIMESTAMPTZ` | `NOT NULL` | Last saved server UTC timestamp |

- **Constraints & Indexes:** `uk_attempt_answers_attempt_question UNIQUE (attempt_id, question_id)`, `idx_attempt_answers_attempt_id (attempt_id)`.

### 2.7 `proctoring_events` Table (`com.kpr.pip.aptitude.entity.ProctoringEvent`)
| Column | SQL Type | Constraints | Notes |
| :--- | :--- | :--- | :--- |
| `id` | `UUID` | `PRIMARY KEY`, `NOT NULL` | JPA UUID |
| `attempt_id` | `UUID` | `NOT NULL`, `FK -> test_attempts(id) ON DELETE CASCADE` | Parent attempt |
| `client_event_id` | `UUID` | `NOT NULL` | Client-generated UUID for retry idempotency |
| `event_type` | `VARCHAR(50)` | `NOT NULL`, `CHECK` | `FACE_ABSENT \| MULTIPLE_PEOPLE \| MOBILE_PHONE_DETECTED \| HEAD_MOVEMENT \| NOISE_DETECTED \| VISIBILITY_CHANGE \| FULLSCREEN_EXIT \| KEYBOARD_DETECTED \| DEVICE_SHAKE \| SCREEN_SHARE_ENDED \| SYSTEM_EVENT` |
| `severity` | `VARCHAR(20)` | `NOT NULL`, `CHECK` | `INFO \| WARNING \| STRIKE` |
| `strike_number` | `INTEGER` | `NULL` | `1..max_strikes` when `severity = 'STRIKE'` |
| `detail` | `VARCHAR(500)` | `NOT NULL` | Human-readable violation description |
| `metadata` | `JSONB` | `NOT NULL` | NoSQL telemetry payload (see §2.8) |
| `occurred_at` | `TIMESTAMPTZ` | `NOT NULL` | Server receipt UTC timestamp |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL` | `@PrePersist` |

- **Constraints & Indexes:** `uk_proctoring_events_attempt_client_event UNIQUE (attempt_id, client_event_id)`, `idx_proctoring_events_attempt_occurred (attempt_id, occurred_at ASC)`, `idx_proctoring_events_attempt_severity (attempt_id, severity)`.

### 2.8 `JSONB` Proctoring Log Schema
- **`proctoring_events.metadata` (`JSONB`, max serialized size 8 KB, no raw `data:image/*` base64 strings):**
```json
{
  "source": "tfjs-worker | audio-analyser | dom-guard | system",
  "clientTimestamp": "2026-12-02T10:14:22.410Z",
  "personCount": 2,
  "confidence": 0.91,
  "audioAverageLevel": 34.5,
  "keyPressed": "Control",
  "fullscreenActive": false,
  "visibilityState": "hidden"
}
```
- **`test_attempts.proctoring_summary` (`JSONB`):**
```json
{
  "strikeBreakdown": {
    "FACE_ABSENT": 1,
    "VISIBILITY_CHANGE": 1
  },
  "totalWarnings": 2,
  "submittedWithinGrace": false,
  "terminatedReason": null,
  "lastEventAt": "2026-12-02T10:21:05.120Z"
}
```

---

## 3. JWT Verification & RBAC Contract

### 3.1 Cross-Service RS256 Verification (`services/aptitude-service`)
- **Upstream Issuer:** Core Auth `backend/` signs 15-minute `RS256` access tokens with `kid`, `iss = "kpr-pip-auth"`, `sub = <user-uuid>`, `jti`, `iat`, `exp`, `email`, `role`, `designation`, `department`, and optional `passingYear` (for students: admission+4 regular, admission+3 lateral).
- **Verification Modes (`JwtVerificationService`):**
  1. **Static Public Key (`JWT_PUBLIC_KEY` / `app.jwt.public-key`):** Parses X.509 PEM or Base64 DER RSA public key (`< 1 ms` offline verification, no cold-start dependency on `backend/`).
  2. **JWKS Discovery (`JWKS_URI` / `app.jwt.jwks-uri`, optional fallback):** Fetches `/.well-known/jwks.json` when `JWT_PUBLIC_KEY` is blank and caches keys by `kid` for 5 minutes (30s cooldown on unknown `kid`).
  - Startup fails fast if neither `JWT_PUBLIC_KEY` nor `JWKS_URI` is configured (unless test profile overrides).
- **Filter & Principal:** `JwtAuthenticationFilter` (`OncePerRequestFilter`) validates `RS256` signature, `iss == app.jwt.issuer`, `exp > now`, and required claims (`sub` UUID, `email`, `role` in `STUDENT|STAFF|ADMIN`, `designation`, `department`, `jti`), setting `AptitudeUserPrincipal(UUID userId, String email, Role role, String designation, String department, Integer passingYear)` with `ROLE_<role>` under `SessionCreationPolicy.STATELESS`.

### 3.2 RBAC & Ownership Rules
| Route Pattern | Allowed Roles | Additional Ownership / Policy Checks |
| :--- | :--- | :--- |
| `GET /actuator/health`, `GET /actuator/health/**` | `permitAll` | Health probes (`show-details=never`) |
| `/api/v1/aptitude/admin/**` | `STAFF`, `ADMIN` | Enforced via `SecurityConfig` + `@PreAuthorize("hasAnyRole('STAFF','ADMIN')")`; `DEPARTMENT_COORDINATOR` & `DEPARTMENT_OFFICE` scoped to `jwt.department` only; `PLACEMENT_OFFICER`, `TECHNICAL_TRAINER`, `DIRECTOR_OF_PLACEMENT` scoped to Placement / cross-department drives; `ADMIN` unrestricted |
| `/api/v1/aptitude/tests/**` | `STUDENT` | `PUBLISHED` tests matching `(department == ALL || department == jwt.department) AND (targetPassingYear == null || targetPassingYear == jwt.passingYear)` or `test_assignments.student_email` |
| `/api/v1/aptitude/attempts/**` | `STUDENT` | Enforced ownership: `attempt.studentId.equals(principal.userId())` (`403 ACCESS_DENIED` otherwise) |

---

## 4. REST API & RFC 7807 `ProblemDetail` Contract (`/api/v1/aptitude/**`)

### 4.1 Staff / Admin Endpoints (`/api/v1/aptitude/admin`)
1. `POST /api/v1/aptitude/admin/questions` -> `CreateQuestionRequest` -> `201 Created` `AdminQuestionResponse`
2. `GET /api/v1/aptitude/admin/questions` (`category`, `difficulty`, `active`, `page`, `size <= 100`) -> `200 OK` `PagedResponse<AdminQuestionResponse>`
3. `PUT /api/v1/aptitude/admin/questions/{questionId}` -> `UpdateQuestionRequest` -> `200 OK` `AdminQuestionResponse`
4. `DELETE /api/v1/aptitude/admin/questions/{questionId}` -> soft-deactivates if referenced, hard-deletes otherwise -> `204 No Content`
5. `POST /api/v1/aptitude/admin/questions/bulk` (`1..100` validated questions) -> `201 Created` `BulkImportResponse`
6. `POST /api/v1/aptitude/admin/tests` -> `CreateTestRequest` -> `201 Created` `AdminTestDetailResponse`
7. `GET /api/v1/aptitude/admin/tests` (`status`, `department`, `page`, `size`) -> `200 OK` `PagedResponse<AdminTestSummaryResponse>`
8. `GET /api/v1/aptitude/admin/tests/{testId}` -> `200 OK` `AdminTestDetailResponse`
9. `PUT /api/v1/aptitude/admin/tests/{testId}` -> `UpdateTestRequest` (`409 TEST_HAS_ATTEMPTS` if attempts already exist and structure/duration changes) -> `200 OK` `AdminTestDetailResponse`
10. `POST /api/v1/aptitude/admin/tests/{testId}/publish` -> requires `>= 1` active question -> `200 OK` `AdminTestDetailResponse`
11. `POST /api/v1/aptitude/admin/tests/{testId}/archive` -> `200 OK` `AdminTestDetailResponse`
12. `POST /api/v1/aptitude/admin/tests/{testId}/assignments` (`1..500` normalized emails) -> `200 OK` `TestAssignmentResponse`
13. `GET /api/v1/aptitude/admin/tests/{testId}/attempts` (`status`, `page`, `size`) -> `200 OK` `PagedResponse<AdminAttemptSummaryResponse>`
14. `GET /api/v1/aptitude/admin/attempts/{attemptId}/report` -> `200 OK` `AdminProctoringReportResponse`

### 4.2 Student Endpoints (`/api/v1/aptitude`)
1. `GET /api/v1/aptitude/tests` -> `200 OK` `List<StudentTestListItemResponse>`
2. `GET /api/v1/aptitude/tests/{testId}` -> `200 OK` `StudentTestDetailResponse` (metadata only; no questions)
3. `POST /api/v1/aptitude/tests/{testId}/attempts/start` -> `StartAttemptRequest { consentAccepted, systemCheckPassed, roomScanPassed }` -> `201 Created` (new) or `200 OK` (idempotent resume while active) `AttemptSessionResponse` (`StudentQuestionDto` omits `correctOptionIndex` and `explanation`)
4. `PUT /api/v1/aptitude/attempts/{attemptId}/answers` -> `SaveAnswerRequest { questionId, selectedOptionIndex }` -> `200 OK` `SaveAnswerResponse` (`409 ATTEMPT_EXPIRED` if past `expiresAt + graceWindowSeconds`)
5. `POST /api/v1/aptitude/attempts/{attemptId}/proctoring-events` -> `LogProctoringEventRequest { clientEventId, eventType, severity, detail, clientTimestamp, metadata }` -> deduplicated by `(attempt_id, client_event_id)`; rejects `> 8192` bytes or `data:image/`; increments `strike_count` on `STRIKE` and auto-finalizes as `ELIMINATED` + auto-scores if `strike_count >= max_strikes` -> `201 Created` (or `200 OK` on idempotent replay) `ProctoringEventResponse`
6. `POST /api/v1/aptitude/attempts/{attemptId}/submit` -> `SubmitAttemptRequest { finalAnswers }` -> idempotent if already finalized; grades `finalAnswers` if within `expiresAt + graceWindowSeconds`, else marks `TIMED_OUT` and grades pre-deadline autosaved answers; floors `rawScore` at `0.00` -> `200 OK` `AttemptResultResponse`
7. `GET /api/v1/aptitude/attempts/{attemptId}/result` -> `200 OK` `AttemptResultResponse` (`409 ATTEMPT_NOT_FINALIZED` if still `IN_PROGRESS`)
8. `GET /api/v1/aptitude/attempts/me` -> `200 OK` `List<StudentAttemptSummaryResponse>`

### 4.3 RFC 7807 `ProblemDetail` Error Contract (`application/problem+json`)
Every error returns `ProblemDetail` (`type: "https://kpr-pip.local/problems/<suffix>"`, `title`, `status`, `detail`, `instance`, `timestamp`, `errorCode`, plus `fieldErrors` on `400`):
- **`400`:** `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `INVALID_UUID`
- **`401`:** `UNAUTHORIZED`, `TOKEN_INVALID`, `TOKEN_EXPIRED`
- **`403`:** `ACCESS_DENIED`, `TEST_NOT_ASSIGNED`
- **`404`:** `QUESTION_NOT_FOUND`, `TEST_NOT_FOUND`, `ATTEMPT_NOT_FOUND`
- **`409`:** `ATTEMPT_ALREADY_FINALIZED`, `ATTEMPT_NOT_IN_PROGRESS`, `ATTEMPT_EXPIRED`, `ATTEMPT_NOT_FINALIZED`, `TEST_HAS_ATTEMPTS`, `DATA_INTEGRITY_CONFLICT`
- **`422`:** `TEST_NOT_ACTIVE`, `TEST_NOT_PUBLISHABLE`, `PROCTORING_PRECHECK_INCOMPLETE`, `INVALID_OPTION_INDEX`
- **`500`:** `INTERNAL_ERROR`

---

## 5. Frontend Architecture (`frontend/modules/aptitude/` & `frontend/app/aptitude/`)

- **Multi-Service Bearer Routing (`frontend/lib/apiClient.ts`):** Update `shouldAttachBearerToken` to allow `NEXT_PUBLIC_API_URL` (`:8081`) and `NEXT_PUBLIC_APTITUDE_API_URL` (`:8082`) while keeping third-party URLs token-free, reusing the single-flight `401` refresh mutex against `/api/auth/refresh`.
- **Routes (`frontend/app/aptitude/`):** `/aptitude` (Student Hub), `/aptitude/[testId]` (Pre-exam wizard + live proctored exam), `/aptitude/[testId]/result` (Score & strike breakdown), `/aptitude/manage` (Staff/Admin Question Bank, Test Builder, Candidate Assignment, Proctoring Reports). All pages wrap Client Components in `<Suspense>` for Next 16 `cacheComponents`.
- **Module (`frontend/modules/aptitude/`):** `types/aptitude.types.ts`, `services/aptitudeService.ts`, `workers/proctoring.worker.ts` (single-instance TF.js COCO-SSD + BlazeFace worker), `hooks/` (`useWebcamProctoring`, `useExamBrowserGuard`, `useExamTimer`, `useAptitudeAttempt`), and brand-neutral Tailwind `components/`.
- **Navigation Wiring:** Update `frontend/modules/auth/components/DashboardShell.tsx` to link `STUDENT` -> `/aptitude` and `STAFF`/`ADMIN` -> `/aptitude/manage`.

---

## 6. Gate 1 Open Choices for Developer Approval

1. **Cross-Service JWT Verification (`ADR-008`):** Static `JWT_PUBLIC_KEY` env var (recommended — `< 1 ms` offline verification even if `kpr-pip-backend` is sleeping on Render Free tier) vs. live `JWKS_URI` fetch only (alternative — supports zero-redeploy key rotation, risks cold-start timeouts).
2. **PostgreSQL Isolation on Render (`ADR-007`):** Separate `kpr-pip-aptitude-db` (`kpr_pip_aptitude`) in `render.yaml` with `DB_POOL_MAX=5` (recommended — clean Flyway/blast-radius isolation) vs. shared DB instance with separate schema/user.
3. **Frontend-to-`aptitude-service` Transport (`ADR-008`):** Direct browser calls using `NEXT_PUBLIC_APTITUDE_API_URL` + `apiClient.ts` Bearer allowlist + CORS (recommended — avoids Vercel serverless hop latency during timed exams) vs. Next.js `/api/aptitude/*` proxy Route Handlers.
4. **TF.js Model Weight Hosting & CSP (`ADR-010`):** Self-host downloaded COCO-SSD/BlazeFace model weights under `frontend/public/models/` (recommended — works behind campus firewalls with strict `connect-src 'self'`) vs. remote TFHub/jsDelivr CDN URLs.
5. **Per-Test Proctoring Mode & Coding Deferral (`ADR-009`, `ADR-010`):** Support `MCQ` assessments with configurable `proctoringRequired` (`true` | `false`) and `maxStrikes` (`3` default), deferring `CODING` execution to Sprint 3 (`services/compiler-service:8083`) (recommended) vs. forcing proctoring on all drills or adding ungraded coding textareas.

---

## 7. Execution Checklist (Stage-Gate Pipeline)

### Gate 1: Planning
- [x] `solution-architect` — Audited `AI-MAT/`, `backend/`, and `frontend/`; authored `ADR-007`–`ADR-010` in [docs/ADRs.md](../ADRs.md).
- [x] `sde-agent` — Finalized `kpr_pip_aptitude` schema, RS256 verification/RBAC contract, REST/ProblemDetail spec, frontend module architecture, and Stage-Gate checklist.
- [x] **Developer Approval:** Approved Gate 1 specification & the 5 architectural defaults (`JWT_PUBLIC_KEY` offline verification, dedicated `kpr_pip_aptitude` DB, direct `NEXT_PUBLIC_APTITUDE_API_URL` calls, self-hosted/worker TF.js weights, and configurable `proctoringRequired` with Sprint 3 `CODING` deferral).

### Gate 2: Development (Strict Layer Order)
- [ ] **`db-specialist`** — Bootstrap `services/aptitude-service/` (`pom.xml` with Spring Boot `4.2.0`, Java `21`, `data-jpa`, `flyway`, `security`, `validation`, `webmvc`, `actuator`, `jjwt` `0.12.6`, `postgresql`, `h2` test); configure `application.properties` (`PORT:8082`, `DB_POOL_MAX:5`, `open-in-view=false`, `ddl-auto=validate`) & `application-test.properties`; write `V1__init_aptitude_schema.sql`; implement JPA entities (`Question`, `TestAssessment`, `TestQuestion`, `TestAssignment`, `TestAttempt`, `AttemptAnswer`, `ProctoringEvent`), enums, JSONB mappings, and Spring Data repositories.
- [ ] **`dto-developer`** — Create immutable Java `record` DTOs with `jakarta.validation` annotations under `com.kpr.pip.aptitude.dto.*` for admin question/test/assignment/report endpoints and student test/attempt/proctoring/result endpoints.
- [ ] **`business-logic-developer`** — Implement `ProblemDetailFactory`, `GlobalExceptionHandler` (`400`/`401`/`403`/`404`/`409`/`422`/`500`), domain exceptions, `QuestionBankService`, `TestManagementService`, `AttemptLifecycleService` (idempotent start/resume, grace-window submit, server-side auto-scoring), and `ProctoringService` (JSONB telemetry, `clientEventId` deduplication, atomic strike increment, auto-elimination).
- [ ] **`auth-developer`** — Implement `JwtVerificationService` (supporting static `JWT_PUBLIC_KEY` and optional `JWKS_URI` caching without any private key), `JwtAuthenticationFilter`, `AptitudeUserPrincipal`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`, CORS (`CORS_ALLOWED_ORIGINS`), and `SecurityConfig` (`@EnableMethodSecurity`).
- [ ] **`controller-designer`** — Implement `AdminQuestionController`, `AdminTestController`, `StudentTestController`, and `StudentAttemptController` under `/api/v1/aptitude/**` plus JUnit 5 + MockMvc tests (`JwtVerificationServiceTest`, `ScoringAndTimerServiceTest`, `ProctoringEliminationTest`, `AptitudeControllerIntegrationTest`); verify `./mvnw test` passes.
- [ ] **`middleware`** — Verify `frontend/proxy.ts` & `frontend/lib/auth/routeConfig.ts` guard `/aptitude/**`, and update `frontend/lib/apiClient.ts` (`shouldAttachBearerToken` allowlisting `NEXT_PUBLIC_APTITUDE_API_URL` + `getAptitudeApiBaseUrl()`).
- [ ] **`ux`** — Install TF.js browser packages in `frontend/package.json` (and self-hosted weights if approved); build `frontend/modules/aptitude/types/aptitude.types.ts`, `services/aptitudeService.ts`, `workers/proctoring.worker.ts`, `hooks/useWebcamProctoring.ts`, `hooks/useExamBrowserGuard.ts`, `hooks/useExamTimer.ts`, and `hooks/useAptitudeAttempt.ts`.
- [ ] **`UI`** — Build App Router pages (`/aptitude`, `/aptitude/[testId]`, `/aptitude/[testId]/result`, `/aptitude/manage`) wrapped in `<Suspense>` for Next 16 `cacheComponents`, all `frontend/modules/aptitude/components/**`, and wire links in `DashboardShell.tsx`; verify `npx tsc --noEmit`, `npm run lint`, and `npm run build` pass.

### Gate 3: Testing Criteria
- [ ] **`backend-qa-engineer`** — Verify `./mvnw test` passes 100% in `services/aptitude-service/`: RS256 verification (valid, expired, tampered, wrong issuer -> `401`), RBAC (`STUDENT` blocked from `/admin/**` -> `403`, cross-student attempt access -> `403`), question/test lifecycle (`201`/`200`/`204`/`409`/`422`), student DTO strips `correctOptionIndex`, idempotent resume & submit, grace-window vs post-deadline `TIMED_OUT`, server-side scoring + negative marking, `clientEventId` idempotency, strike auto-elimination (`ELIMINATED`), and `/actuator/health` (`200`).
- [ ] **`frontend-e2e-tester`** — Verify `npx tsc --noEmit`, `npm run lint`, `npm run build` (Next 16 `cacheComponents` + Web Worker bundling clean), Bearer header attachment to `:8082` + single-flight `401` refresh retry, pre-exam consent/system-check/room-scan state transitions, live timer sync, and `RoleGuard` enforcement on `/aptitude/manage`.
- [ ] **`security-load-auditor`** — Audit zero `JWT_PRIVATE_KEY` in `aptitude-service`, no answer-key leakage in student payloads, strict `8 KB` / no-base64 `JSONB` metadata guardrails, `CORS_ALLOWED_ORIGINS` enforcement, `open-in-view=false`, Hikari pool `<= 5`, and safe `500` `ProblemDetail` responses.

### Gate 4: Deployment & Render Readiness
- [ ] **`render-devops-engineer`** — Create `services/aptitude-service/Dockerfile` (multi-stage Maven + `eclipse-temurin:21-jre-alpine`, non-root user, `-XX:MaxRAMPercentage=75.0`), `.dockerignore`, and update root `render.yaml` with `kpr-pip-aptitude-db` (`kpr_pip_aptitude`) and `kpr-pip-aptitude-service` (`healthCheckPath: /actuator/health`, `DB_POOL_MAX: 5`).
- [ ] **`cloud-release-manager`** — Create `services/aptitude-service/.env.example` (`PORT=8082`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_PUBLIC_KEY`, `JWKS_URI`, `JWT_ISSUER`, `CORS_ALLOWED_ORIGINS`), update `frontend/.env.example` with `NEXT_PUBLIC_APTITUDE_API_URL`, and document post-deploy smoke tests.

## Definition of Done
- [ ] `./mvnw test` passes in `services/aptitude-service/`
- [ ] `npx tsc --noEmit`, `npm run lint`, and `npm run build` pass in `frontend/`
- [ ] Security audit green (`security-load-auditor`)
- [ ] Render deployment artifacts (`Dockerfile`, `render.yaml`, `.env.example`) verified
- [ ] Architecture & learning notes reviewed before committing Sprint 2
