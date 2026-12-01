---
name: spring-boot-auth
description: Build Spring Boot DTOs, transactional services, JWT/RBAC security, REST controllers, RFC 7807 error handling, and MockMvc tests.
---
# Spring Boot Auth & API Skill
1. Use immutable Java `record` DTOs with `jakarta.validation` annotations; never leak JPA entities into controllers.
2. Enforce stateless JWT security (`SessionCreationPolicy.STATELESS`), BCrypt password hashing, and Refresh Token rotation (revoke old token on refresh; detect reuse).
3. Centralize errors in `GlobalExceptionHandler` (`@RestControllerAdvice`) returning RFC 7807 `ProblemDetail`.
4. Output a concise **Architecture & Trade-off Note** before coding, and verify with `mvn test`.
