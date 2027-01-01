# TRACE: US-S1-F01-010 AC-S1-F01-010-01 (research R15)
# The one deployed image (Heroku): backend, built frontend and Caddy proxy.
# Build from the repository root: docker build -t dms .
FROM node:22-bookworm-slim AS frontend
WORKDIR /build
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
# Reserve /assets for Vite. Public files bypass hashing and could match Caddy's cache rule.
RUN test ! -e public/assets && npm run build && rm -f dist/mockServiceWorker.js

FROM eclipse-temurin:21-jdk AS backend
WORKDIR /build
COPY backend/.mvn/ .mvn/
COPY backend/mvnw backend/pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY backend/src/ src/
RUN ./mvnw -B -DskipTests -Dspotless.check.skip=true package \
    && cp target/dms-backend-*.jar /build/app.jar

# Build the proxy with a patched x/net: the released caddy:2-alpine binary still embeds an older
# golang.org/x/net, which Trivy rejects in CI (CVE-2026-78661, fixed in v0.62.0; CVE-2026-97044
# and CVE-2026-97047, fixed in v0.64.0).
FROM caddy:2.11.9-builder-alpine AS proxy
WORKDIR /src
RUN git clone --depth 1 --branch v2.11.9 https://github.com/caddyserver/caddy.git caddy \
    && cd caddy \
    && go get golang.org/x/net@v0.64.0 \
    && go get github.com/klauspost/compress@v1.20.2 \
    && CGO_ENABLED=0 go build -o /usr/bin/caddy ./cmd/caddy

# CI names this stage in no-cache-filters, so the upgrade below is never served from its cache.
FROM eclipse-temurin:21-jre AS runtime
LABEL org.opencontainers.image.source="https://github.com/phucuwu/DM-HUST"
# Take Ubuntu security fixes the base image has not picked up yet (CI's Trivy gate fails on
# fixable HIGH and CRITICAL CVEs, such as CVE-2026-136270 in glibc 2.43-2ubuntu2.7).
# The Ubuntu base ships Canonical's pebble service manager outside any package, so apt cannot
# update it. This image never runs it (ENTRYPOINT is entrypoint.sh), and its Go stdlib v1.27.3
# carries fixable HIGH CVEs (CVE-2026-97044, 97047, 97048, 97049, 97053; fixed in Go 1.27.5).
RUN apt-get update \
    && apt-get upgrade -y --no-install-recommends \
    && rm -rf /var/lib/apt/lists/* \
    && rm -f /usr/bin/pebble \
    && rm -rf /var/lib/pebble
WORKDIR /app
COPY --from=backend /build/app.jar /app/app.jar
COPY --from=frontend /build/dist/ /app/site/
COPY --from=proxy /usr/bin/caddy /usr/local/bin/caddy
COPY --chmod=755 deploy/railway/entrypoint.sh /app/entrypoint.sh
COPY deploy/railway/Caddyfile /app/Caddyfile
# TRACE: US-S3-F23-001 AC-S3-F23-001-02 (specs/023-s3-staging-deploy/contracts/deployment-pipeline.md)
# The commit this image was built from, served at /version.json so a deploy can prove what runs.
# Only a 40-hex SHA or "unknown" (local builds) is accepted, so the file is always valid JSON.
ARG DMS_BUILD_SHA=unknown
LABEL org.opencontainers.image.revision=$DMS_BUILD_SHA
RUN printf '%s' "$DMS_BUILD_SHA" | grep -Eqx '[0-9a-f]{40}|unknown' \
    && printf '{"commit":"%s"}\n' "$DMS_BUILD_SHA" > /app/site/version.json
ENV XDG_CONFIG_HOME=/tmp XDG_DATA_HOME=/tmp
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["/app/entrypoint.sh"]
