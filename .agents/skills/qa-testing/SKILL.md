---
name: qa-testing
description: Automated unit, integration, E2E, security, and performance verification across Java Spring Boot and Next.js.
---
# QA, Security & Verification Skill
1. Backend (`backend/`, `AISDOP Compiler/`): Verify with JUnit 5, MockMvc, slice tests, and `mvn test`. Cover happy paths, validation errors (`400`), unauthorized (`401`), forbidden (`403`), and token reuse/expiry.
2. Frontend (`frontend/`): Verify TypeScript compilation, `npm run lint`, `npm run build`, and auth/middleware redirect flows.
3. Security & Reliability: Check for hardcoded secrets, CORS misconfigurations, SQL injection/unvalidated DTOs, and Render-safe compiler memory/CPU/timeout guardrails.
4. Block sprint sign-off with a clear bug report if any test or security check fails; never silently skip failing tests.
