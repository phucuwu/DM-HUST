# Backend architecture

## Approved structure

The supplied architecture overview specifies one Spring Boot modular monolith, one PostgreSQL schema, Liquibase migrations, and four packages within each business module. The final module inventory is still preliminary.

The implementation root is `vn.edu.hust.dmhust`. Business modules live under `modules.<name>`. The requested Auth scaffolding now lives in `modules.auth`; its [skeleton index](auth/README.md) records the unfinished processes. Add further modules when their use cases require them. Each module may contain:

- `api`: published Java contracts for other modules.
- `application`: use cases, repository ports, and transaction boundaries.
- `domain`: business rules and types, independent of Spring, HTTP, and persistence.
- `infrastructure`: adapters, JPA persistence, and HTTP controllers/DTOs in `infrastructure.web`.

A module may depend on another module only through that module's `api`. Platform code must not depend on business modules. Platform currently owns bootstrap security and an injectable UTC `Clock`. Domain exceptions carry business meaning; HTTP handlers choose HTTP statuses. Return DTOs, never JPA entities.

ArchUnit checks platform isolation, domain dependencies, cross-module imports, and module cycles. Module rules allow empty selections for packages that have not been introduced. Auth currently contains unregistered skeleton classes and domain enums, with no implemented business processes. Add behavioral tests with the first module; a passing architecture check alone says nothing about business correctness.

## Persistence and concurrency

Hibernate validates schema and never creates it. Append immutable changesets to `src/main/resources/db/changelog/db.changelog-master.xml`. The empty master is intentional until a business schema is implemented. Do not generate tables from preliminary ERD images without reconciling current process rules.

Use cases own transactions. Capacity-critical operations must acquire the agreed database room-row lock and check all overlapping capacity-reserving assignments before writing. Every competing path, including allocation, room changes, and checkout, must follow the same locking protocol. Design deterministic lock ordering before multi-room operations. Tests must demonstrate the last bed cannot be double allocated.

Room number uniqueness is per building under BR-RM-03. Room-level capacity and rent overrides are forbidden under BR-RM-39. Room-type capacity versions and effective-dated prices are distinct. Preserve generated payment obligations when scheduling changes. See the source specification for the complete rules.

## HTTP and security

Use `/api` without a version prefix. Published Java `api` contracts are not controllers. The BA API specification owns response and pagination policy. The envelope fields, `error.details` and the pagination names were agreed with the frontend (SD-06; `reviews/sprint1/05-approval-record.md` item 8); freeze each endpoint's DTOs with the frontend before shipping it.

Bootstrap security permits GET health probes, permits documentation GETs under `local` or `shared-dev`, and denies other requests. Form login, HTTP Basic, account provisioning, and JWT issuance are absent. Denials use the agreed JSON error envelope: 401 `AUTH_REQUIRED`, 403 `FORBIDDEN`, or 403 `CSRF_INVALID` for a missing or invalid CSRF token (SD-06).

CSRF is enabled for every unsafe method: the browser reads the `XSRF-TOKEN` cookie and sends it in `X-XSRF-TOKEN`. CORS allows only the origins in `DMS_CORS_ALLOWED_ORIGINS`; an empty list sends no CORS headers and a wildcard stops startup (SD-05). Sign-in is by email and password with DMS-issued credentials (Auth v0.4; BQ-25 to BQ-30); a personal Google account can be linked from Sprint 2 and never creates or links an account by itself. Never infer staff roles from arbitrary provider claims. Token delivery, logout, revocation and the inactivity timeout are decided in SD-03 to SD-06 (`reviews/sprint1/01-ba-decisions.md` §2.6).

## Operational scope

Compose runs PostgreSQL only, bound to localhost. Required database settings have no application credential defaults. Health details are hidden; readiness checks the database. Secrets enter the process through its environment.

The initial build targets Java 21 on Spring Boot 3.5, with whole-repository Java formatting because this is a new repository. CI validates, packages, and smoke-tests the container image. A Java 21 Dockerfile (`backend/Dockerfile`) builds an image that runs as a non-root user. Shared development hosting on Render Free with Neon Free PostgreSQL is deferred (BQ-14), so no Render Blueprint exists yet; see [deployment setup](deployment.technical.md). Hosting accounts, secrets, and repository connection require owner setup. Immutable image publishing and security scanning services remain future work.
