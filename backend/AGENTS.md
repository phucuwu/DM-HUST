# Backend agent guide

Java 21, Spring Boot 4 modular monolith, PostgreSQL, Liquibase. Run commands from `backend/`. Setup and operations: `README.md`. Package layout and naming: `docs/architecture.md`.

## Commands

| Task | Command |
| --- | --- |
| Fix formatting | `./mvnw spotless:apply` |
| Unit tests only (`*Test`, no Docker) | `./mvnw test` |
| One test class | `./mvnw test -Dtest=ClassName` (unit) or `./mvnw verify -Dit.test=ClassNameIT` (integration) |
| Full CI-equivalent check | `./mvnw verify` (format, unit, PostgreSQL integration tests, SpotBugs) |
| Run locally | `docker compose up -d`, then `./mvnw spring-boot:run -Dspring-boot.run.profiles=local` |

`./mvnw verify` needs Docker. A run that finds no tests also fails.

## Things that are easy to get wrong

- Module layout is enforced by ArchUnit: one controller per resource and audience, `Manage<Resource>Handler` and `Read<Resource>Handler`, read and write repositories with `<Interface>Adapter` implementations, JPA entities only in `infrastructure/persistence/entity`. Read `docs/architecture.md` before adding a class.
- Modules talk to each other only through their `contract` package. Platform code never depends on business modules.
- Schema changes are new Liquibase changesets, one change per changeset, never edits to applied ones. See `src/main/resources/db/changelog/README.md`.
- An HTTP change can affect the exported OpenAPI schema (`OpenApiContentIT`, linted in CI), the agreed contracts in `../specs/*/contracts/`, and the frontend. Do not change an agreed field, enum or error code without updating the owning spec.
- Traced code carries `// TRACE: US-… AC-… BR-…` markers and test methods carry method-level `@Tag("AC-…")`. Keep the registry in step; see the `traceability` skill.
- New SpotBugs findings need a fix or a documented review, not a new exclusion.
