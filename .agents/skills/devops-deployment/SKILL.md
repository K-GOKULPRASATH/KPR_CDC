---
name: devops-deployment
description: Production Dockerization, Render blueprints, environment management, and CI/CD release verification.
---
# DevOps & Deployment Skill
1. Target Hosting Split:
   - `backend/` (Spring Boot Java 21): Multi-stage Maven + Temurin 21 JRE Alpine/Distroless Dockerfile deployed to **Render** (`render.yaml`).
   - `AISDOP Compiler/` (Java Maven): Optimize existing Dockerfile for **Render** unprivileged containers (no Docker-in-Docker, non-root user, bounded heap `-Xmx`, strict process timeouts).
   - `frontend/` (Next.js): Vercel or Render Web Service with `NEXT_PUBLIC_API_URL` configured.
   - `AI-MAT/` (Next.js + Prisma + Firebase): Audit `apphosting.yaml`, `firebase.json`, and `prisma/` before deciding whether to merge into `frontend/` or deploy separately.
2. Never commit real secrets (`.env`, API keys, DB passwords); maintain `.env.example` files and document every Render environment variable.
3. Include healthcheck endpoints (`/actuator/health`) and post-deploy smoke test commands.
