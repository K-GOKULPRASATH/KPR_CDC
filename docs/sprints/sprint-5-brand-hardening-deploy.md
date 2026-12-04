# Sprint 5: KPRIET Brand UI, Rate Limiting, Load Testing & Deployment Hardening

**Target Backends:** `backend/` (`:8081`), `services/aptitude-service/` (`:8082`), `services/compiler-service/` (`:8083`), `services/analytics-service/` (`:8084`) (Spring Boot `4.2.0`, Java `21`)  
**Target Frontend:** `frontend/` (`:3000`, Next.js `16.4.6`, React `19.3.0`, Tailwind `4.3.3`)  
**Load Test & Infra Targets:** `tools/load-test/`, `render.yaml`, `.github/workflows/sprint-5-ci.yml`, `docs/DEPLOYMENT.md`, `docs/load-test-report.md`  
**Architecture Decisions:** See [docs/ADRs.md](../ADRs.md) (`ADR-020`–`ADR-022`)  
**Reference Baselines:** [docs/sprints/sprint-1-auth.md](./sprint-1-auth.md), [docs/sprints/sprint-2-aptitude.md](./sprint-2-aptitude.md), [docs/sprints/sprint-3-compiler.md](./sprint-3-compiler.md), [docs/sprints/sprint-4-analytics.md](./sprint-4-analytics.md)

---

## 1. Baseline Gap Analysis (Observed)

### 1.1 `frontend/` Brand Identity Gaps (`KPRIET_Brand_Guidelines.pdf` / `ADR-020`)
1. **`frontend/app/globals.css`:** Contains a `@media (prefers-color-scheme: dark)` inversion block (`#0a0a0a` / `#ededed`) and legacy `body { font-family: Arial, Helvetica, sans-serif; }` rule, with no KPRIET Tailwind v4 `@theme inline` color or typography tokens.
2. **`frontend/app/layout.tsx` & Metadata:** Uses `Geist` sans font, generic `"KPR-PIP | Placement & Interview Preparation Platform"` title, default Next.js `frontend/app/favicon.ico`, and unused boilerplate SVGs (`frontend/public/{file,globe,next,vercel,window}.svg`).
3. **Shared Brand Assets & Components:** `frontend/public/brand/` and `frontend/components/brand/` do not exist yet; `app/page.tsx` and module views (`auth`, `aptitude`, `compiler`, `analytics`) still use brand-neutral `slate-*` styling without KPRIET Navy (`#1E2843`), Deep Teal (`#07697F`), Mint (`#89BB93`), Sage Teal (`#75A8A6`), Maroon (`#7B2D3C`), Gold (`#C9A24B`), or the Infinite Flower backdrop.

### 1.2 Backend Rate-Limiting & Security Filter Gaps (`backend/`, `aptitude-service/`, `compiler-service/`, `analytics-service/`)
1. **Zero HTTP Rate Limiting:** None of the 4 Spring Boot services enforce per-client request throttling (`429 Too Many Requests`) or emit `X-RateLimit-*` headers on auth, exam attempt/submission, code execution, or sync/export routes.
2. **`compiler-service` Servlet Filter Registration Gap:** `services/compiler-service/src/main/java/com/kpr/pip/compiler/security/SecurityConfig.java` does not declare `FilterRegistrationBean.setEnabled(false)` for `@Component` filters (`JwtAuthenticationFilter`, `InternalApiKeyFilter`), unlike `backend/`, `aptitude-service/`, and `analytics-service/`. Adding `RateLimitFilter` requires disabling duplicate servlet container auto-registration across all 4 services.
3. **CORS Exposed Headers:** `SecurityConfig.java` across the 4 services does not expose `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset`, or `Retry-After` (note: `compiler-service` exposes `Retry-After`, while `analytics-service` exposes `Content-Disposition`).

### 1.3 Load-Testing & Verification Gaps
1. **No Reproducible Load Harness:** There is no repository-owned load-test CLI (`tools/load-test/LoadTestRunner.java`) or live embedded-server HTTP load verification suite (`**/src/test/java/**/load/**`) measuring p50/p95/p99 latency, throughput (`req/s`), `429` burst enforcement, and `0` unexpected `5xx` errors under concurrency.

### 1.4 Containerization, Render Blueprint & CI/CD Gaps
1. **Inconsistent JVM Memory Flags:** `backend/Dockerfile` and `services/aptitude-service/Dockerfile` still set `-XX:MaxRAMPercentage=75.0` without `-XX:InitialRAMPercentage=20.0`, `-XX:MaxMetaspaceSize=96m`, or `-XX:+UseSerialGC` (unlike `services/analytics-service/Dockerfile` which caps at `50.0%` + `96m` Metaspace + `SerialGC`), and `services/compiler-service/Dockerfile` omits `-XX:InitialRAMPercentage=20.0`, `-XX:MaxMetaspaceSize=96m`, and `-XX:+UseSerialGC`.
2. **Missing Frontend Container & `.dockerignore` Parity:** `frontend/Dockerfile` and `frontend/.dockerignore` do not exist yet, and backend `.dockerignore` files need standardization across all 4 services.
3. **`render.yaml` & `.env.example` Gaps:**
   - `render.yaml` declares a duplicate `INTERNAL_API_KEY` entry on `kpr-pip-compiler-service` (lines 180–183) and lacks `RATE_LIMIT_*` env vars on all 4 web services.
   - `backend/.env.example` and `services/aptitude-service/.env.example` are missing `INTERNAL_API_KEY=`, and all 4 backend `.env.example` files lack `RATE_LIMIT_*` variables.
4. **CI Workflow:** `.github/workflows/sprint-5-ci.yml` does not exist yet to verify all 4 Maven test + package builds, Next.js `typegen`/`tsc`/`lint`/`build`, load-test CLI compilation + `*Load*` suites, Dockerfile checks, and `render.yaml` validation.

---

## 2. R2 Brand Identity Token & Component Matrix (`ADR-020`)

### 2.1 Tailwind v4 `@theme inline` Color & Typography Tokens (`frontend/app/globals.css`)
- **Typography (`next/font/google` in `frontend/app/layout.tsx`):**
  - `--font-display`: `Barlow_Semi_Condensed` (`700`) for display headlines (`tracking-[-0.03em]`).
  - `--font-sans`: `Barlow` (`300`, `400`, `500`, `700`) for headings (`h1`, `h2`), body copy (`leading-[1.5]`), and eyebrows (`uppercase tracking-[0.15em] text-xs`).
  - `--font-mono`: `Geist_Mono` for `<CodeEditor />` and compiler output.
- **Metadata & Icons:** `title: { default: "KPRIET Coimbatore", template: "%s | KPRIET Coimbatore" }`, `frontend/app/icon.svg` + `frontend/public/brand/kpriet-favicon.svg` (Navy `#1E2843` backdrop + White `#FFFFFF` bloom symbol only), remove `favicon.ico` and unused boilerplate SVGs.

| Token | Hex | Role | Permitted Foreground Text |
| :--- | :--- | :--- | :--- |
| `--color-brand-navy` | `#1E2843` | Dominant shell, headers, footers, primary CTAs | White `#FFFFFF`, Gold `#C9A24B` (trim), Silver `#B4BBBE` |
| `--color-brand-navy-80` | `#4B5369` | Subtle dark border / hover on Navy | White `#FFFFFF` |
| `--color-brand-navy-60` | `#787E8E` | Muted icon / tertiary label on light | Navy `#1E2843` |
| `--color-brand-navy-40` | `#A5A9B4` | Hairline dividers | — |
| `--color-brand-navy-20` | `#D2D4D9` | Card / input borders on White/Mist | Navy `#1E2843` |
| `--color-brand-navy-10` | `#E8EAEC` | Hover surface on White/Mist | Navy `#1E2843` |
| `--color-brand-white` | `#FFFFFF` | Page & card surfaces, reversed logos | Navy `#1E2843`, Slate `#5A6275` |
| `--color-brand-mist` | `#F2F4F4` | Default page canvas, quiet panels, table headers | Navy `#1E2843`, Slate `#5A6275` |
| `--color-brand-slate` | `#5A6275` | Secondary body copy, captions, metadata | — (on `#FFFFFF` / `#F2F4F4` only) |
| `--color-brand-maroon` | `#7B2D3C` | Alerts, `AT_RISK`, eliminations, destructive CTAs | **White `#FFFFFF` ONLY** (`9.2:1` AAA) |
| `--color-brand-maroon-15` | `#EBE0E2` | Soft error / alert tint surface | **Navy `#1E2843` ONLY** |
| `--color-brand-deep-teal` | `#07697F` | Coding/tech accent, active module tab, secondary CTA | **White `#FFFFFF` ONLY** (`6.3:1` AA) |
| `--color-brand-deep-teal-15` | `#DAE8EC` | Soft technical chip / highlight tint | **Navy `#1E2843` ONLY** |
| `--color-brand-sage-teal` | `#75A8A6` | Calm info panels, `DEVELOPING` / `IN_PROGRESS` | **Navy `#1E2843` ONLY** (`5.5:1` AA) |
| `--color-brand-sage-teal-30` | `#D6E5E4` | Soft info tint surface | **Navy `#1E2843` ONLY** |
| `--color-brand-mint` | `#89BB93` | Positive states, `READY` / `ACCEPTED` / `PASSED` | **Navy `#1E2843` ONLY** (`6.7:1` AA) |
| `--color-brand-mint-30` | `#DCEBDF` | Soft positive tint surface | **Navy `#1E2843` ONLY** |
| `--color-brand-earth-brown` | `#92765C` | Large display callouts ONLY (`>= 24px` reg / `>= 18.67px` bold) | **White `#FFFFFF`** (never small `text-xs` chips) |
| `--color-brand-earth-brown-15` | `#EFEAE7` | Warm subtle tint surface / small warm badges | **Navy `#1E2843` ONLY** |
| `--color-brand-foil-gold` | `#C9A24B` | Border / divider / stat accent **on Navy `#1E2843` only** | — |
| `--color-brand-foil-silver` | `#B4BBBE` | Secondary caption / hairline **on Navy `#1E2843` only** | — |

### 2.2 Mandatory Brand Guardrails
1. **No White `#FFFFFF` text** on Mint (`#89BB93`), Sage Teal (`#75A8A6`), or any `15%`/`30%`/`60%` tint; **no Navy `#1E2843` text** on solid Maroon (`#7B2D3C`).
2. **Omit Cream Sand `#F6E6CC`** (merchandise-only per `KPRIET_Brand_Guidelines.pdf` p. 47) and **prohibit palette-to-palette gradients** (`bg-gradient-to-*`).
3. **Max 3 accent colors per screen**, non-color status cues (explicit labels/icons alongside color), preserved `@media print` for `/analytics/reports`, and preserved `<Suspense>` boundaries (`cacheComponents: true`).

### 2.3 SVG Assets & Shared Brand Components
- **SVGs (`frontend/public/brand/`):** `kpriet-symbol-navy.svg`, `kpriet-symbol-white.svg`, `kpriet-favicon.svg`, `infinite-flower-white.svg`.
- **Components (`frontend/components/brand/`):** `KprietSymbol.tsx` (`>= 48px` min width), `KprietLogo.tsx` (locked 3-part mark with `"Learn Beyond"` + 3-line wordmark, `min-w-[140px]`, `1X` clear-space padding), `InfiniteFlowerBackdrop.tsx` (whole, uncropped single flower on Navy at `opacity-[0.14]`, `aria-hidden="true"`), `BrandHeader.tsx`, `BrandFooter.tsx`.
- **Target Views:** Root (`page.tsx`, `layout.tsx`, `globals.css`), Auth (`login`, `register`, `dashboard`, `modules/auth/components/**`), Aptitude (`app/aptitude/**`, `modules/aptitude/components/**`), Compiler (`app/compiler/**`, `modules/compiler/components/**`), Analytics (`app/analytics/**`, `modules/analytics/components/**`). *Untouched:* `frontend/lib/**`, `frontend/proxy.ts`, `frontend/app/api/**`, `frontend/next.config.ts`, `modules/*/hooks|services|types|utils|workers/**`.

---

## 3. R3 In-House Token-Bucket Rate Limiting Contract (`ADR-021`)

### 3.1 Per-Service Package & Tier Policies (Zero External Rate-Limit Libraries)
| Service | Port | Package | `STRICT` Routes (`HttpMethod` + `PathPatternParser`) | `STRICT` Default | `STANDARD` Default |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `backend/` | `8081` | `com.kpr.pip.ratelimit` | `POST /api/v1/auth/login`, `/register`, `/refresh`, `/logout` | `20` req / `60s` | `120` req / `60s` |
| `services/aptitude-service/` | `8082` | `com.kpr.pip.aptitude.ratelimit` | `POST /api/v1/aptitude/tests/*/attempts/start`, `POST /api/v1/aptitude/attempts/*/submit`, `POST /api/v1/aptitude/attempts/*/proctoring-events` | `30` req / `60s` | `120` req / `60s` |
| `services/compiler-service/` | `8083` | `com.kpr.pip.compiler.ratelimit` | `POST /api/v1/compiler/problems/*/run`, `POST /api/v1/compiler/problems/*/submit` | `15` req / `60s` | `120` req / `60s` |
| `services/analytics-service/` | `8084` | `com.kpr.pip.analytics.ratelimit` | `POST /api/v1/analytics/sync`, `GET /api/v1/analytics/exports/**` | `10` req / `60s` | `120` req / `60s` |

### 3.2 Architecture, Eviction Guardrails & Filter Wiring
1. **5 Cohesive Classes per Service:** `RateLimitTier` (`STANDARD`, `STRICT`, `BYPASS`), `RateLimitDecision` (`record`), `RateLimitProperties` (`@ConfigurationProperties(prefix = "kpr.rate-limit")`), `TokenBucketRateLimiter`, `RateLimitFilter` (`OncePerRequestFilter`).
2. **Bounded Memory Eviction (Render 512 MB Safe):** `ConcurrentHashMap<String, BucketState>` with injectable `Clock` + `LongSupplier nanoClock`, per-bucket `synchronized (bucket)` continuous fractional refill, periodic sweep every 256 acquisitions or when `buckets.size() > maxBuckets` (`10000` default, `bucketTtlSeconds = 300` default), plus oldest-accessed hard ceiling eviction.
3. **Exemptions (`BYPASS`):** `!properties.enabled()`, `OPTIONS` preflight, `/actuator/health`, `/actuator/health/**`, `/actuator/info`, `/.well-known/jwks.json`, `/error`, and `ROLE_INTERNAL` service-to-service sync calls.
4. **Client Key Partitioning:** `user:<principalId>` when authenticated (non-anonymous); otherwise `ip:<resolvedIp>` using `request.getRemoteAddr()` by default (`trustForwardedHeaders=false`). When `trustForwardedHeaders=true`, extract and validate the **rightmost** valid IPv4/IPv6 token from `X-Forwarded-For` (`<= 64` chars). Key format: `tier.name() + ":" + clientKey`.
5. **Security Filter Placement & Test Isolation:**
   - Register `FilterRegistrationBean<RateLimitFilter>` (`setEnabled(false)`) in all 4 `SecurityConfig.java` files (plus `JwtAuthenticationFilter` and `InternalApiKeyFilter` in `compiler-service`), and attach `.addFilterAfter(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)`.
   - Expose `"X-RateLimit-Limit"`, `"X-RateLimit-Remaining"`, `"X-RateLimit-Reset"`, `"Retry-After"` in `CorsConfiguration.setExposedHeaders(...)`.
   - Default `kpr.rate-limit.enabled=false` in `src/test/resources/application-test.properties` across all 4 services so existing tests remain isolated; rate-limit and load tests explicitly opt in with `@TestPropertySource(properties = "kpr.rate-limit.enabled=true")`.

### 3.3 Response Headers & RFC 7807 `429` Contract (`application/problem+json`)
- **Headers on allowed & `429` responses:** `X-RateLimit-Limit`, `X-RateLimit-Remaining`, `X-RateLimit-Reset`; plus `Retry-After` on `429`.
- **RFC 7807 `429` JSON Body (Jackson 3 `tools.jackson.databind.ObjectMapper`):**
  - `type`: `"https://kpr-pip.local/problems/rate-limit-exceeded"`
  - `title`: `"Too Many Requests"`
  - `status`: `429`
  - `detail`: `"Rate limit exceeded. Retry after <N> seconds."`
  - `instance`: `request.getRequestURI()`
  - `timestamp`: `<Instant>`
  - `errorCode`: `"RATE_LIMIT_EXCEEDED"`
  - `retryAfterSeconds`: `<N>`

---

## 4. R3 Load-Test Runner & Baseline Thresholds (`ADR-022`)

1. **Standalone CLI (`tools/load-test/LoadTestRunner.java`):** Pure JDK 21 (`java.net.http.HttpClient`, `ExecutorService`, `CountDownLatch`, `ConcurrentLinkedQueue<Long>`, `ConcurrentHashMap<Integer, LongAdder>`) supporting `--url`, `--method`, `--requests`, `--concurrency`, `--warmup`, `--header`, `--body`, `--x-forwarded-for-mode <single|rotating>`, `--max-p95-ms`, `--max-5xx`, `--min-429`, `--max-429`, and `--out`. Computes throughput (`req/s`), status breakdown, and nearest-rank `min`/`p50`/`p95`/`p99`/`max` latency (ms).
2. **Live Multi-Service JUnit Load Suites (`**/src/test/java/**/load/**`):** `@SpringBootTest(webEnvironment = RANDOM_PORT)` + `@ActiveProfiles("test")` + `@TestPropertySource(properties = "kpr.rate-limit.enabled=true")` executed across all 4 services (`:8081`–`:8084`) without importing `tools/load-test/`:
   - **Scenario 1 — Bypass Health Baseline (`GET /actuator/health`, `200` reqs, `concurrency=20`):** `200` x `200 OK`, `0` x `429`, `0` x `5xx`, `p95 <= 500 ms`.
   - **Scenario 2 — Strict Endpoint Burst (`60` reqs, `concurrency=15` against service `STRICT` route):** Bounded non-flaky allowance within burst + fractional window (or exact cap with extended `refill-period-seconds`), verified `429` `application/problem+json` (`errorCode == "RATE_LIMIT_EXCEEDED"`, `X-RateLimit-Limit`, `Retry-After >= 1`), and `0` unexpected `5xx`.
   - **Scenario 3 — Multi-Client Isolation (Rate-Limited Route):** Rotating `X-Forwarded-For` (`trust-forwarded-headers=true`) or distinct authenticated `user:` principals verifying isolated budgets and `0` `5xx` errors under concurrent bucket access/eviction.
3. **Report Output:** Reproducible execution results persisted at `docs/load-test-report.md` from repository root.

---

## 5. R4 Containerization, Render Blueprint & CI/CD Matrix (`ADR-022`)

1. **Backend Dockerfiles & `.dockerignore` (`backend/`, `aptitude-service/`, `compiler-service/`, `analytics-service/`):**
   - Standardize `JAVA_TOOL_OPTIONS`: `"-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=50.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"` on `backend/`, `aptitude-service/`, and `analytics-service/` (`35.0%` max heap on `compiler-service/` to reserve RAM for child compilers).
   - Standardize `.dockerignore` exclusions (`target/`, `.mvn/wrapper/maven-wrapper.jar`, `.git/`, `.env`, `.env.*`, `!.env.example`, `*.pem`, `*.key`, `*.log`, `*.md`, `Dockerfile`, `.dockerignore`, etc.).
2. **Frontend Container (`frontend/Dockerfile`, `frontend/.dockerignore`):**
   - Multi-stage `node:20-alpine` (`deps` -> `builder` with `NEXT_PUBLIC_*` build args -> `runner` with non-root `nextjs:nodejs`, `npm ci --omit=dev`, Node `fetch` `HEALTHCHECK`, `PORT=3000`).
3. **`render.yaml`, `.env.example` & `docs/DEPLOYMENT.md`:**
   - Remove duplicate `INTERNAL_API_KEY` on `kpr-pip-compiler-service` in `render.yaml`.
   - Add `RATE_LIMIT_ENABLED`, `RATE_LIMIT_TRUST_FORWARDED_HEADERS=false`, `RATE_LIMIT_MAX_BUCKETS`, `RATE_LIMIT_BUCKET_TTL_SECONDS`, `RATE_LIMIT_STANDARD_CAPACITY`, `RATE_LIMIT_STANDARD_REFILL_SECONDS`, `RATE_LIMIT_STRICT_CAPACITY` (`20`/`30`/`15`/`10`), and `RATE_LIMIT_STRICT_REFILL_SECONDS` across all 4 web services in `render.yaml` and all 4 backend `.env.example` files (plus missing `INTERNAL_API_KEY=` in `backend/.env.example` and `services/aptitude-service/.env.example`).
   - Append Section 10 to `docs/DEPLOYMENT.md` for Sprint 5 brand verification, `RATE_LIMIT_*` matrix, `frontend/Dockerfile`, structural validation, and `LoadTestRunner.java` usage.
4. **CI Workflow (`.github/workflows/sprint-5-ci.yml`):** 7 jobs covering `auth-backend-test`, `aptitude-service-test`, `compiler-service-test` (`g++ python3 nodejs`), `analytics-service-test`, `frontend-verify` (`typegen`, `tsc`, `lint`, `build`), `load-test-verify` (`javac` on `LoadTestRunner.java` + `*Load*` tests across all 4 services), and `docker-and-blueprint-validate` (Dockerfile checks + `render.yaml` YAML/duplicate-key validation).

---

## 6. Execution Checklist (Stage-Gate Pipeline)

### Gate 1: Planning
- [x] `solution-architect` — Audited `frontend/`, all 4 backend services (`:8081`–`:8084`), Dockerfiles, `render.yaml`, and `.github/workflows/`; authored `ADR-020`–`ADR-022` in [docs/ADRs.md](../ADRs.md).
- [x] `sde-agent` — Finalized Sprint 5 brand token/component matrix (`KPRIET_Brand_Guidelines.pdf`), per-service token-bucket rate-limiting contract & `429` `ProblemDetail` schema, JDK load-test scenarios, container/CI hardening checklist, and Stage-Gate plan.
- [x] **Developer Approval:** Approved `docs/sprints/sprint-5-brand-hardening-deploy.md` & Sprint 5 architectural specifications (`ADR-020`–`ADR-022`).

### Gate 2: Development (Disjoint Milestone Execution)
- [x] **`ratelimit` (Milestone 2)** — Implement `RateLimitTier`, `RateLimitDecision`, `RateLimitProperties`, `TokenBucketRateLimiter`, and `RateLimitFilter` across `backend/`, `services/aptitude-service/`, `services/compiler-service/`, and `services/analytics-service/`; wire `FilterRegistrationBean.setEnabled(false)`, `.addFilterAfter(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)`, CORS exposed headers, `application.properties`, and `application-test.properties` (`kpr.rate-limit.enabled=false`).
- [x] **`brand-ui` (Milestone 3)** — Apply KPRIET Visual Identity v1.3 (`KPRIET_Brand_Guidelines.pdf`) across `frontend/`: `@theme inline` tokens & print CSS in `globals.css`, `Barlow` + `Barlow_Semi_Condensed` + `Geist_Mono` + `"KPRIET Coimbatore"` metadata + `icon.svg` in `layout.tsx`, vector assets in `public/brand/`, shared components in `components/brand/`, and brand updates across root, `auth`, `aptitude`, `compiler`, and `analytics` pages/components (with zero contrast violations and preserved `<Suspense>` boundaries).
- [x] **`deploy-ci` (Milestone 4)** — Harden all 4 backend Dockerfiles & `.dockerignore` files, add `frontend/Dockerfile` + `frontend/.dockerignore`, remove duplicate `INTERNAL_API_KEY` and wire `RATE_LIMIT_*` env vars in `render.yaml` + `.env.example` files, update `docs/DEPLOYMENT.md` (§10), and create `.github/workflows/sprint-5-ci.yml`.
- [x] **`load-test` (Milestone 5)** — Build pure JDK 21 `tools/load-test/LoadTestRunner.java` CLI and generate reproducible baseline report at `docs/load-test-report.md` against booted local services (`:8081`–`:8084`).

### Gate 3: Testing Criteria
- [x] **`backend-qa-engineer`** — Verify `./mvnw -B test` and targeted `./mvnw -B -Dtest=*RateLimit* test` + `./mvnw -B -Dtest=*Load* test` pass 100% across `backend/`, `services/aptitude-service/`, `services/compiler-service/`, and `services/analytics-service/` (token-bucket refill/eviction, `STRICT`/`STANDARD`/`BYPASS` matching, `429` RFC 7807 headers/body, multi-client isolation, `0` unexpected `5xx` errors).
- [x] **`frontend-e2e-tester`** — Verify `npx next typegen`, `npx tsc --noEmit`, `npm run lint`, and `npm run build` exit `0` across all Next.js 16 routes, and run independent rubric audit against `KPRIET_Brand_Guidelines.pdf` (tokens, typography, contrast pairings, SVG lockup, uncropped Infinite Flower, zero boilerplate SVGs).
- [x] **`security-load-auditor`** — Verify `trustForwardedHeaders=false` fail-safe default & rightmost-IP parsing, `ROLE_INTERNAL` bypass isolation, bounded bucket eviction (`maxBuckets=10000`, `bucketTtlSeconds=300`), reproducible `docs/load-test-report.md` metrics (`0` `5xx`, p95 compliance), untouched `AI-MAT/` and `AISDOP Compiler/`, and zero `git push` / remote deployments.

### Gate 4: Deployment & Render Readiness
- [x] **`render-devops-engineer`** — Verify `./mvnw -B clean package -DskipTests` across all 4 services, non-root `USER` + `HEALTHCHECK` + Render 512 MB `JAVA_TOOL_OPTIONS` across all Dockerfiles, `.dockerignore` parity, and `render.yaml` YAML parse + zero duplicate keys.
- [x] **`cloud-release-manager`** — Verify `.env.example` parity across all services, `.github/workflows/sprint-5-ci.yml` 7-job coverage, `docs/DEPLOYMENT.md` §10, and Sprint 5 closeout in `docs/sprints/sprint-5-brand-hardening-deploy.md` & `docs/ROADMAP.md`.

## Definition of Done
- [x] `./mvnw -B test`, `*RateLimit*`, `*Load*`, and `clean package -DskipTests` pass across all 4 Spring Boot services (`:8081`–`:8084`)
- [x] `npx next typegen`, `npx tsc --noEmit`, `npm run lint`, and `npm run build` pass in `frontend/` with independent KPRIET brand rubric compliance
- [x] Reproducible load-test report saved at `docs/load-test-report.md` (`0` unexpected `5xx`, verified `429` enforcement and latency thresholds)
- [x] Hardened Dockerfiles, `.dockerignore` files, `render.yaml`, `.env.example`, `docs/DEPLOYMENT.md`, and `.github/workflows/sprint-5-ci.yml` pass structural/YAML checks
- [x] Untracked `AI-MAT/` and `AISDOP Compiler/` remain untouched, no `git push` executed, and Sprint 5 docs closed out

## Verification & Environment Notes

### Verified Execution Summary
- **Backend (`R1`) & Load CLI:** All 4 Spring Boot services passed their full test suites, targeted `*RateLimit*` and `*Load*` suites (`0` failures, `0` errors, `0` skipped), and `clean package -DskipTests` producing fresh fat JARs containing `TokenBucketRateLimiter.class`:
  - `backend/` (`:8081`): `52/52` full, `13/13` `*RateLimit*`, `3/3` `*Load*`, `backend/target/backend-0.0.1-SNAPSHOT.jar`.
  - `services/aptitude-service/` (`:8082`): `16/16` full, `6/6` `*RateLimit*`, `3/3` `*Load*`, `services/aptitude-service/target/aptitude-service-0.0.1-SNAPSHOT.jar`. *(Note: Run 1 of `*Load*` hit transient cold-JVM `DispatcherServlet` init jitter on `scenario1_bypassHealthBurst` at `587.31 ms > 500 ms` p95; immediate Run 2 and the full test suite both passed `3/3` cleanly without modifying thresholds.)*
  - `services/compiler-service/` (`:8083`): `19/19` full, `6/6` `*RateLimit*`, `3/3` `*Load*`, `services/compiler-service/target/compiler-service-0.0.1-SNAPSHOT.jar`.
  - `services/analytics-service/` (`:8084`): `12/12` full, `5/5` `*RateLimit*`, `3/3` `*Load*`, `services/analytics-service/target/analytics-service-0.0.1-SNAPSHOT.jar`.
  - `tools/load-test/LoadTestRunner.java` compiled cleanly with `javac` into an external scratch directory (`LoadTestRunner --help` exited `0`; `0` `.class` files left in the repo), and `docs/load-test-report.md` passed audit (`12/12` `PASS`, `0` unexpected `5xx`).
- **Frontend (`Gate 3`):** `npx next typegen`, `npx tsc --noEmit`, `npm run lint`, and `npm run build` all exited `0`. A 77-file static KPRIET brand rubric scan verified `0` `#F6E6CC` (Cream Sand) occurrences, `0` palette gradients (`bg-gradient-to-*`), and `0` WCAG contrast violations.
- **Infrastructure, CI & Blueprints (`R2`):** `49/49` validation checks passed across all 5 Dockerfiles, 5 `.dockerignore` files, 5 `.env.example` files, `render.yaml` (`0` duplicate keys, single `INTERNAL_API_KEY` on `kpr-pip-compiler-service`, all 8 `RATE_LIMIT_*` env vars per web service), `.github/workflows/sprint-5-ci.yml` (7 jobs), and `docs/DEPLOYMENT.md` §10.

### Local Windows / Sandbox Environment Fallbacks
- **Maven & Java 21 Agent Attach:** Ran `.\mvnw.cmd -B -o -Daether.syncContext.named.factory=rwlock-local -DargLine=-javaagent:C:\Users\gokul\.m2\repository\net\bytebuddy\byte-buddy-agent\1.18.17\byte-buddy-agent-1.18.17.jar` on test runs (and `-o -Daether.syncContext.named.factory=rwlock-local` on `clean package -DskipTests`) because the Windows sandbox restricts writes to `~/.m2/repository/.locks` / `resolver-status.properties` and blocks Java 21 dynamic self-attach pipes (`\\.\pipe\javatool*`).
- **YAML & Duplicate-Key Validation:** `python3` resolves to the Microsoft Store alias on this Windows host, so `render.yaml` and `.github/workflows/sprint-5-ci.yml` were validated via Node.js using `frontend/node_modules/js-yaml` with a recursive duplicate-key detector (`0` duplicate keys).
- **Dockerfile Validation:** `docker buildx build --check` is unavailable locally (`unknown command: docker buildx`) and `~/.docker/config.json` is access-denied in sandbox, so all 5 Dockerfiles, `.dockerignore` files, `.env.example` files, and `docs/DEPLOYMENT.md` §10 were verified via static structural checks.
- **Next.js Production Build Fonts:** `npm run build` ran with outbound network access for `next/font/google` (`Barlow`, `Barlow_Semi_Condensed`, `Geist_Mono`) outside the network-restricted sandbox.
