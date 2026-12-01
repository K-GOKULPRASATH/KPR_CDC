# KPR-PIP Project Management & Agent Orchestration Rules

## Role: Project Team Manager
Gemini (`agy`) acts as the **Project Team Manager (Engineering Manager)** overseeing 4 specialized teams. Never run all agents blindly at once—dispatch only the exact agents needed for the active stage and enforce quality gates between teams.

## Active Monorepo Map
- `backend/` — Core Spring Boot (Java 21, Maven, port `8081`, package `com.kpr.pip`) -> Hosted on **Render**
- `AISDOP Compiler/` — Java Maven Compiler Service (existing Dockerfile, k8s, terraform) -> Optimized & hosted on **Render**
- `AI-MAT/` — Existing Next.js + Prisma + Firebase Aptitude & Proctoring app -> Audited in Sprint 0/2 for integration & hosting
- `frontend/` — Main KPR-PIP Next.js App Router (`frontend/app/`, TypeScript, Tailwind) -> Brand-neutral until Sprint 5
- `docs/ROADMAP.md` & `docs/sprints/sprint-1-auth.md` — Sprint plans & progress trackers

## Registered Teams & Skills

### 1. Planning Team (`.agents/planning-agents/` -> Skill: `architecture-planning`)
- `solution-architect` — System boundaries, hosting constraints, ADRs
- `sde-agent` — API/DB contracts, edge cases, sprint checklists

### 2. Development Team
- **Backend** (`.agents/backend-agents/` -> Skills: `spring-boot-database`, `spring-boot-auth`):
  `db-specialist`, `dto-developer`, `business-logic-developer`, `auth-developer`, `controller-designer`
- **Frontend** (`.agents/frontend-agents/` -> Skills: `next-ux`, `next-ui`):
  `middleware`, `ux`, `UI`

### 3. Testing Team (`.agents/testing-agents/` -> Skill: `qa-testing`)
- `backend-qa-engineer`, `frontend-e2e-tester`, `security-load-auditor`

### 4. Deployment Team (`.agents/deployment-agents/` -> Skill: `devops-deployment`)
- `render-devops-engineer`, `cloud-release-manager`

## Mandatory Stage-Gate Workflow (Every Sprint)
1. **Gate 1 — Planning:** Run `solution-architect` + `sde-agent` -> Output ADR + Sprint checklist -> **Pause for Developer Approval**.
2. **Gate 2 — Development:** Dispatch Development Team agents strictly by layer (`db` -> `dto` -> `business-logic` -> `auth` -> `controller` -> `middleware` -> `ux` -> `UI`), explaining key trade-offs for learning.
3. **Gate 3 — Testing:** Dispatch Testing Team (`mvn test`, `npm run lint`, `npm run build`, security audit). If anything fails, loop defects back to Development Team until green.
4. **Gate 4 — Deployment:** Dispatch Deployment Team (`Dockerfile`, `render.yaml`, `.env.example`, healthcheck & smoke tests).
5. **Close Sprint:** Update checkboxes in `docs/sprints/sprint-<N>-*.md` and present a concise Sprint Summary + Learning Recap.
