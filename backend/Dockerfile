# TRACE: US-S1-F01-010 AC-S1-F01-010-01 (research R15)
# Build:  docker build -t dms-backend backend
# Run:    docker run -p 8080:8080 -e DB_URL=... -e DB_USERNAME=... -e DB_PASSWORD=... dms-backend
# The image holds no secret and no settings file: every setting comes from the environment.

# --- Build stage: packaging only. Tests and the format check run in CI (job verify), not here
# (deployment.technical.md); a Windows working copy with CRLF line endings would fail Spotless. ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# Dependencies first, so source changes reuse the cached layer.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src/ src/
RUN ./mvnw -B -DskipTests -Dspotless.check.skip=true package \
    && cp target/dms-backend-*.jar /build/app.jar

# --- Runtime stage: JRE only, non-root. ---
FROM eclipse-temurin:21-jre
LABEL org.opencontainers.image.title="dms-backend" \
      org.opencontainers.image.description="HUST Dormitory Management System backend" \
      org.opencontainers.image.source="https://github.com/phucuwu/DM-HUST"
WORKDIR /app
COPY --from=build --chown=10001:10001 /build/app.jar /app/app.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-Duser.timezone=UTC", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
