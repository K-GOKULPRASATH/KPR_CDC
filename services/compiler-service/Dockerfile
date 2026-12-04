# syntax=docker/dockerfile:1

FROM maven:3.9.11-eclipse-temurin-21 AS builder

WORKDIR /build

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B dependency:go-offline || mvn -B dependency:go-offline

COPY src/ src/
RUN mvn -B clean package -DskipTests \
    && cp target/*.jar /build/app.jar

# Use JDK (not JRE) on Ubuntu Jammy so javac, g++, python3, and node execute cleanly in one image
FROM eclipse-temurin:21-jdk-jammy AS runtime

WORKDIR /app

RUN apt-get update \
    && apt-get install -y --no-install-recommends g++ python3 nodejs curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd -r aisdop \
    && useradd -r -g aisdop -d /app -s /sbin/nologin aisdop \
    && mkdir -p /tmp/kpr-compiler-workspaces \
    && chown -R aisdop:aisdop /app /tmp/kpr-compiler-workspaces

COPY --from=builder --chown=aisdop:aisdop /build/app.jar /app/app.jar

USER aisdop

EXPOSE 8083

ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:InitialRAMPercentage=20.0 -XX:MaxRAMPercentage=35.0 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"
ENV SANDBOX_ROOT="/tmp/kpr-compiler-workspaces"

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
    CMD curl -fsS "http://127.0.0.1:${PORT:-8083}/actuator/health" > /dev/null || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
