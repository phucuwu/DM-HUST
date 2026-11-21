# Backend

HUST Dormitory Management System backend: one Spring Boot 3.5 modular monolith on Java 21, with PostgreSQL and Liquibase. Architecture and rules: [`docs/architecture.md`](docs/architecture.md) and the project constitution (`.specify/memory/constitution.md`).

## Prerequisites

- JDK 21 or newer. The build compiles with `--release 21`.
- Docker, for the local database and for the integration tests (Testcontainers).

Maven is provided by the wrapper (`./mvnw`); no separate installation is needed.

## Run locally

1. Create your local settings. `backend/.env` is git-ignored; never commit it.

   ```sh
   cd backend
   cp .env.example .env
   # edit .env: set POSTGRES_USER and POSTGRES_PASSWORD, and the same values in DB_USERNAME and DB_PASSWORD
   # set DMS_JWT_SIGNING_KEY to a fresh key, for example the output of: openssl rand -base64 32
   ```

   The service does not start without `DMS_JWT_SIGNING_KEY` (at least 256 bits, Base64).

2. Start PostgreSQL. It listens on `127.0.0.1:5432` only.

   ```sh
   docker compose up -d
   ```

3. Start the service with the `local` profile. On first start the migrations create the schema.

   ```sh
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```

4. Check readiness.

   ```sh
   curl -s http://localhost:8080/actuator/health/readiness
   # {"status":"UP"}
   ```

The service reads its settings only from the environment or `backend/.env`. A missing or wrong secret stops startup with a message naming the variable, never its value.

## Build and test

```sh
./mvnw verify
```

This runs the format check (Spotless), unit tests (`*Test`) and PostgreSQL integration tests (`*IT`). A run that finds no tests fails, and so does a run where Docker is unavailable. Run `./mvnw spotless:apply` to fix formatting.

## Database migrations

See [`src/main/resources/db/changelog/README.md`](src/main/resources/db/changelog/README.md).
