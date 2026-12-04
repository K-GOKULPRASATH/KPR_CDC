# KPR-PIP Product Roadmap

## Architecture Overview
Monorepo with a modular Next.js frontend (`frontend/`) and Spring Boot backend (`backend/` for Sprint 1 Core Auth, with dedicated isolated services added per module in later sprints).

| Sprint | Target Path | Port | Core Deliverables | Status |
| :--- | :--- | :--- | :--- | :--- |
| **Sprint 1** | `backend/` + `frontend/modules/auth` | `8081` | PostgreSQL User/Role/RefreshToken schema, JWT + RBAC (`STUDENT`, `STAFF`, `ADMIN`), `/login`, `/register`, protected `/dashboard`. | Completed (Ready for Release) |
| **Sprint 2** | `services/aptitude-service` + `frontend/modules/aptitude` | `8082` | Migrate partial AI-Monitored Aptitude Test; question bank, timed test engine, NoSQL proctoring event logs, auto-scoring. | Completed (Ready for Release) |
| **Sprint 3** | `services/compiler-service` + `frontend/modules/compiler` | `8083` | Migrate partial AISDOP Compiler; isolated execution queue, hidden test-case grading, verdict persistence. | Completed (Ready for Release) |
| **Sprint 4** | `services/analytics-service` + `frontend/modules/analytics` | `8084` | Student readiness dashboards, combined aptitude + coding scores, batch management, placement drives & DDE-safe CSV exports. | Completed (Ready for Release) |
| **Sprint 5** | `frontend/` + `backend/` + `services/*` + `tools/load-test/` | — | KPRIET brand identity UI, in-house per-service token-bucket rate limiting (429 ProblemDetail), reproducible JDK load testing, hardened Dockerfiles & sprint-5-ci.yml. | Completed (Ready for Release) |
