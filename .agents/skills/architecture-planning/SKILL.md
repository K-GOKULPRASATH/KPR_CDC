---
name: architecture-planning
description: Pre-sprint system design, repo auditing, API contract definition, and task breakdown.
---
# Architecture & Sprint Planning Skill
1. Always inspect existing code (`backend/`, `frontend/`, `AISDOP Compiler/`, `AI-MAT/`) before designing.
2. Document Architecture Decision Records (ADRs) explaining trade-offs (Render container limits, JWT sharing across services, Prisma/Firebase vs. PostgreSQL boundaries) so the developer learns the reasoning.
3. Produce exact REST/JSON contracts, database schemas, and stage-by-stage checklists in `docs/sprints/sprint-<N>-*.md`.
4. Never write feature implementation code during the planning phase.
