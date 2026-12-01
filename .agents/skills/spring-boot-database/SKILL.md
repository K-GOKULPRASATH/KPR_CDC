---
name: spring-boot-database
description: Design PostgreSQL JPA entities, enums, indexes, Spring Data repositories, and datasource configs.
---
# Spring Boot Database Skill
1. Use UUID primary keys (`@GeneratedValue(strategy = GenerationType.UUID)`), `Instant` timestamps (`createdAt`, `updatedAt`), and explicit `@Column` constraints + `@Index` annotations.
2. Keep entities persistence-focused; never add HTTP or JSON serialization logic to entities.
3. Configure `application.properties` with environment-variable fallbacks (`${DB_URL:jdbc:postgresql://localhost:5432/kpr_pip_auth}`).
4. Explain table relationships, constraints, and indexes before writing files.
