# ===========================================
# Zorvyn Cross-Border Validator Dockerfile
# Multi-stage build for production
# ===========================================

# Stage 1: Build
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /app

# Copy maven wrapper and pom.xml
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .

# Download dependencies (cached layer)
RUN chmod +x ./mvnw && ./mvnw dependency:go-offline -B

# Copy source code
COPY src ./src

# Build application
RUN ./mvnw clean package -DskipTests -B

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine

LABEL maintainer="Bhanu Teja <bhanuteja@zorvyn.com>"
LABEL description="Zorvyn Cross-Border Payment Validator"
LABEL version="1.0.0"

# Security: Run as non-root user
RUN addgroup -g 1001 -S zorvyn && \
    adduser -u 1001 -S zorvyn -G zorvyn

WORKDIR /app

# Copy built artifact
COPY --from=builder /app/target/*.jar app.jar

# Set ownership
RUN chown -R zorvyn:zorvyn /app

# Switch to non-root user
USER zorvyn

# Expose port
EXPOSE 8080

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD wget -q --spider http://localhost:8080/actuator/health || exit 1

# JVM options for containers
ENV JAVA_OPTS="-XX:+UseContainerSupport \
    -XX:MaxRAMPercentage=75.0 \
    -XX:InitialRAMPercentage=50.0 \
    -XX:+UseG1GC \
    -XX:+UseStringDeduplication \
    -Djava.security.egd=file:/dev/./urandom \
    -Dspring.profiles.active=docker"

# Run application
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
