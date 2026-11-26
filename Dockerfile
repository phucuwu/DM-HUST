FROM node:22-bookworm-slim AS frontend
WORKDIR /build
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build && rm -f dist/mockServiceWorker.js

FROM eclipse-temurin:21-jdk AS backend
WORKDIR /build
COPY backend/.mvn/ .mvn/
COPY backend/mvnw backend/pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY backend/src/ src/
RUN ./mvnw -B -DskipTests -Dspotless.check.skip=true package \
    && cp target/dms-backend-*.jar /build/app.jar

FROM caddy:2-alpine AS proxy

FROM eclipse-temurin:21-jre
LABEL org.opencontainers.image.source="https://github.com/phucuwu/DM-HUST"
WORKDIR /app
COPY --from=backend /build/app.jar /app/app.jar
COPY --from=frontend /build/dist/ /app/site/
COPY --from=proxy /usr/bin/caddy /usr/local/bin/caddy
COPY --chmod=755 deploy/railway/entrypoint.sh /app/entrypoint.sh
COPY deploy/railway/Caddyfile /app/Caddyfile
ENV XDG_CONFIG_HOME=/tmp XDG_DATA_HOME=/tmp
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["/app/entrypoint.sh"]
