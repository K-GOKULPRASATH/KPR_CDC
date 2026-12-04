# syntax=docker/dockerfile:1

# =============================================================================
# Stage 1: Maven Build (Java 21)
# Uses maven:3.9.11-eclipse-temurin-21-alpine so Maven is pre-baked and
# dependency layers cache cleanly before copying application source code.
# =============================================================================
FROM maven:3.9.11-eclipse-temurin-21-alpine AS builder

WORKDIR /build

# Copy Maven wrapper/build descriptor first to leverage Docker layer caching
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# Pre-fetch dependencies (best-effort offline cache; pom.xml changes bust only this layer)
RUN mvn -B dependency:go-offline

# Copy application source & Flyway migrations, then package bootable fat JAR
COPY src/ src/
RUN mvn -B clean package -DskipTests \
    && cp target/*.jar /build/app.jar

# =============================================================================
# Stage 2: Minimal JRE Runtime (Java 21 Alpine, non-root)
# =============================================================================
FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

# Create dedicated unprivileged user/group
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Copy packaged Spring Boot JAR from builder stage
COPY --from=builder --chown=appuser:appgroup /build/app.jar /app/app.jar

USER appuser

# Spring Boot binds to ${PORT:8081} (Render injects PORT dynamically)
EXPOSE 8081

# Bounded container-aware JVM flags for Render 512 MB Starter/Free memory limits:
# - 50% max heap cap (~256 MB on 512 MB) + 96m Metaspace + SerialGC leaves headroom for thread stacks and OS buffers.
# - ExitOnOutOfMemoryError lets Render restart a wedged JVM instead of limping in GC thrashing.
ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=50.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"

# Local Docker healthcheck (Render itself uses healthCheckPath: /actuator/health in render.yaml)
HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
    CMD wget -qO- "http://127.0.0.1:${PORT:-8081}/actuator/health" > /dev/null || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
