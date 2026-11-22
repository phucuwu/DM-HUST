# Backend architecture

## Identity rework (owner decisions, 2026-11-22)

Identity now follows the layout described in [identity architecture](auth/README.md): `api` owns HTTP, `contract` owns cross-module interfaces, application handlers depend on domain repository contracts, and infrastructure supplies persistence adapters. Identity domain entities use JPA annotations. Commands are invoked directly without a command bus. Read and write contracts use the same datasource and transaction manager. Other modules still use their existing package layout.

These explicit owner decisions supersede the older identity package restrictions below. ArchUnit checks the new application/domain dependencies and prevents other modules from importing identity's HTTP API.

## Approved structure

The backend is one Spring Boot modular monolith with PostgreSQL and Liquibase. The implementation root is `vn.edu.hust.dmhust`. Identity, student and housing contain implemented workflows; accommodation supplies reservation persistence and a housing adapter.

Identity uses the owner-approved layout above. Other modules retain these package meanings:

- `api`: published Java contracts for other modules.
- `application`: use cases, repository ports, and transaction boundaries.
- `domain`: business rules and types, independent of Spring, HTTP, and persistence.
- `infrastructure`: adapters, JPA persistence, and HTTP controllers/DTOs in `infrastructure.web`.

A module may depend on identity only through `identity.contract`; other modules publish their Java contracts through `api`. Platform code must not depend on business modules. Platform owns the shared security chain, audit facilities and an injectable UTC `Clock`. Application/domain errors carry business meaning; HTTP handlers choose HTTP statuses. Return DTOs, never JPA entities.

ArchUnit checks platform isolation, domain dependencies, cross-module imports, and module cycles. Identity application code cannot depend on HTTP, JDBC, JPA or infrastructure implementations. JPA mappings are permitted in `identity.domain.entity`; its domain policies and repository contracts remain independent of frameworks. Behavioral and PostgreSQL concurrency tests verify the implemented workflows.

## Persistence and concurrency

Hibernate validates schema and never creates it. Append immutable changesets to `src/main/resources/db/changelog/db.changelog-master.xml`. Identity, student, housing and accommodation migrations are already present. The identity refactor preserves these migrations and uses one datasource and transaction manager for both read and write contracts.

Use cases own transactions. Capacity-critical operations must acquire the agreed database room-row lock and check all overlapping capacity-reserving assignments before writing. Every competing path, including allocation, room changes, and checkout, must follow the same locking protocol. Design deterministic lock ordering before multi-room operations. Tests must demonstrate the last bed cannot be double allocated.

Room number uniqueness is per building under BR-RM-03. Room-level capacity and rent overrides are forbidden under BR-RM-39. Room-type capacity versions and effective-dated prices are distinct. Preserve generated payment obligations when scheduling changes. See the source specification for the complete rules.

## HTTP and security

Use `/api` without a version prefix. Published Java `api` contracts are not controllers. The BA API specification owns response and pagination policy. The envelope fields, `error.details` and the pagination names were agreed with the frontend (SD-06; `reviews/sprint1/05-approval-record.md` item 8); freeze each endpoint's DTOs with the frontend before shipping it.

Security permits GET health probes and documentation GETs when configured. Identity contributes public CSRF, registration, login and refresh routes. Other business routes require authentication and operation-specific authorization. Form login and HTTP Basic remain disabled. DMS issues access JWTs and rotating refresh credentials in HttpOnly cookies; database sessions support immediate revocation and inactivity expiry. Denials use the agreed JSON error envelope: 401 `AUTH_REQUIRED`, 403 `FORBIDDEN`, or 403 `CSRF_INVALID` for a missing or invalid CSRF token (SD-06).

CSRF is enabled for every unsafe method: the browser reads the `XSRF-TOKEN` cookie and sends it in `X-XSRF-TOKEN`. CORS allows only the origins in `DMS_CORS_ALLOWED_ORIGINS`; an empty list sends no CORS headers and a wildcard stops startup (SD-05). Sign-in is by email and password with DMS-issued credentials (Auth v0.4; BQ-25 to BQ-30); a personal Google account can be linked from Sprint 2 and never creates or links an account by itself. Never infer staff roles from arbitrary provider claims. Token delivery, logout, revocation and the inactivity timeout are decided in SD-03 to SD-06 (`reviews/sprint1/01-ba-decisions.md` §2.6).

## Operational scope

Compose runs PostgreSQL only, bound to localhost. Required database settings have no application credential defaults. Health details are hidden; readiness checks the database. Secrets enter the process through its environment.

The initial build targets Java 21 on Spring Boot 3.5, with whole-repository Java formatting because this is a new repository. CI validates, packages, and smoke-tests the container image. A Java 21 Dockerfile (`backend/Dockerfile`) builds an image that runs as a non-root user. Shared development hosting on Render Free with Neon Free PostgreSQL is deferred (BQ-14), so no Render Blueprint exists yet; see [deployment setup](deployment.technical.md). Hosting accounts, secrets, and repository connection require owner setup. Immutable image publishing and security scanning services remain future work.
