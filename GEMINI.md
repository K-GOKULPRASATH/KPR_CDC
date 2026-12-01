# KPR-PIP Engineering Rules

## Architecture & Stack
- Frontend: Next.js (App Router, TypeScript, Tailwind CSS) in `/frontend`
- Backend: Spring Boot (Java 21, Maven, Spring Security, JPA) in `/backend`
- Databases: PostgreSQL (relational core) + NoSQL/Redis (sessions, proctoring logs, compiler jobs)

## Production Standards
- Never skip input validation, DTOs, or global exception handling.
- Every new Spring Boot service method must include JUnit 5 unit tests.
- Run `mvn test` (backend) and `npm run lint` (frontend) before marking any task complete.

## Learning & Review Rules
- Before writing code for a new module, output a brief architecture explanation (data flow, table schema, trade-offs).
- Leave concise comments explaining non-obvious security, concurrency, or state-management logic.