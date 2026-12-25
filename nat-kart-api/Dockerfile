# Multi-stage Dockerfile for Tournament API (Spring Boot 4 / Java 25)
FROM eclipse-temurin:25-jdk AS builder
WORKDIR /build

# Copy Maven wrapper & pom.xml first for efficient dependency caching
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# A Windows checkout may hold CRLF line endings, which sh refuses
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw dependency:go-offline -B

# Copy source code and build production jar
COPY src/ ./src/
RUN ./mvnw clean package -DskipTests -B

# Runtime Image
FROM eclipse-temurin:25-jre AS runner
WORKDIR /app

RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

# Non-root user for security. It owns the folders it writes to before the volumes are mounted:
# a named volume created on a folder that does not exist belongs to root.
RUN groupadd -r spring && useradd -r -g spring spring \
  && mkdir -p /app/data /app/logs /images \
  && chown -R spring:spring /app /images
USER spring:spring

# Expose default Spring Boot port and UDP discovery port
EXPOSE 8081 45454/udp

# Environment variables with sensible defaults (H2 by default, or postgres profile)
ENV SPRING_PROFILES_ACTIVE=default \
    SERVER_PORT=8081

COPY --from=builder /build/target/*.jar app.jar

# The public ranking answers only if the API and its database are alive
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD curl -fsS -o /dev/null http://localhost:8081/api/ranks || exit 1

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
