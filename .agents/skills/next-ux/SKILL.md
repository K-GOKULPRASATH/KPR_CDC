---
name: next-ux
description: Build Next.js App Router TypeScript types, typed fetch clients with token refresh retry, React state/context hooks, and edge middleware.
---
# Next.js UX, State & Middleware Skill
1. App Router lives directly in `frontend/app/` (no `src/` directory).
2. Mirror backend DTOs strictly in TypeScript (`no any`).
3. Build a typed `apiClient` that attaches `Authorization: Bearer <token>`, retries once on `401` using refresh tokens, and parses backend `ProblemDetail` errors.
4. Keep visual styling out of hooks, services, and `middleware.ts`. Explain token & state flow before coding.
