# Backend architecture

## Module layout (owner decisions, 2026-11-24 and 2026-11-25)

All business modules follow the layout established by the [identity rework](auth/README.md). The owner extended these decisions to the entire backend on 2026-11-24 and retained technical packages for the shared platform.

For issue #15 on 2026-11-25, the owner explicitly selected "Move entities into infrastructure" and "Migrate to Spring Boot 4". This supersedes the earlier allowance for JPA in `domain.entity`. Java 21, business behavior, schema, HTTP contracts and security boundaries are preserved. Vulnerability scans remain enabled without CVE exceptions.

## Approved structure

The backend is one Spring Boot modular monolith with PostgreSQL and Liquibase. The implementation root is `vn.edu.hust.dmhust`. Identity, student, housing and occupancy contain implemented workflows; accommodation supplies reservation persistence and a housing adapter. Occupancy retains its optional synthetic read source and scoped reporting behavior after the merge from main.

| Package | Responsibility |
| --- | --- |
| `api` | HTTP controllers and request/response DTOs |
| `api/port` | Narrow HTTP-facing interfaces, where needed, implemented by infrastructure adapters |
| `contract` | Published Java interfaces and types used by other modules |
| `application/<feature>/command` | State-changing use-case handlers and transaction boundaries |
| `application/<feature>/query` | Read use-case handlers |
| `domain` | Business rules, values and policies |
| `application/port/read` | Read-only query ports and projections |
| `domain/repository/write` | Domain-state persistence and invariant checks |
| `infrastructure/persistence` | JPA entities and persistence adapters |
| `infrastructure` | Persistence adapters, SQL/JPA repositories, security and configuration |

Controllers inject command/query handlers directly. There is no command bus. Application handlers depend on repository contracts rather than infrastructure implementations. Read and write interfaces share the existing datasource and transaction manager. A module only introduces packages for responsibilities it implements; accommodation has no HTTP endpoints.

Identity controllers use `api.port` interfaces for credential cookie delivery and request throttling. Infrastructure may implement these HTTP-facing interfaces, but cannot depend on controllers or request/response DTOs. Application and domain code do not depend on HTTP ports. Identity's HTTP layer cannot depend directly on infrastructure classes.

A module may depend on identity only through `identity.contract`; the same rule applies to every module's `contract` package. Platform code must not depend on business modules. Platform retains technical packages for shared security, audit, pagination, persistence support and time. Application/domain errors use the framework-free `platform.error.DomainException` contract. `platform.web.GlobalExceptionHandler` chooses HTTP statuses and serializes the shared error envelope. Return DTOs, never JPA entities.

ArchUnit checks platform isolation, domain dependencies, cross-module imports, and module cycles. Application code cannot depend on HTTP, JDBC, JPA or infrastructure implementations. The canonical layout keeps domains framework-free and places JPA mappings in `infrastructure.persistence`. Domain types and repository contracts expose no infrastructure types. Identity read-only ports live in `application.port.read`. Behavioral and PostgreSQL concurrency tests verify the implemented workflows.

## Persistence and concurrency

Hibernate validates schema and never creates it. Append immutable changesets to `src/main/resources/db/changelog/db.changelog-master.xml`. Identity, student, housing and accommodation migrations are already present. The module refactor preserves these migrations and uses one datasource and transaction manager for both read and write contracts.

Use cases own transactions. Capacity-critical operations must acquire the agreed database room-row lock and check all overlapping capacity-reserving assignments before writing. Every competing path, including allocation, room changes, and checkout, must follow the same locking protocol. Design deterministic lock ordering before multi-room operations. Tests must demonstrate the last bed cannot be double allocated.

Room number uniqueness is per building under BR-RM-03. Room-level capacity and rent overrides are forbidden under BR-RM-39. Room-type capacity versions and effective-dated prices are distinct. Preserve generated payment obligations when scheduling changes. See the source specification for the complete rules.

## HTTP and security

Use `/api` without a version prefix. Published Java contracts live in `contract`; `api` contains HTTP controllers. The BA API specification owns response and pagination policy. The envelope fields, `error.details` and the pagination names were agreed with the frontend (SD-06; `reviews/sprint1/05-approval-record.md` item 8); freeze each endpoint's DTOs with the frontend before shipping it.

Security permits GET health probes and documentation GETs when configured. Identity contributes public CSRF, registration, login and refresh routes. Other business routes require authentication and operation-specific authorization. Form login and HTTP Basic remain disabled. DMS issues access JWTs and rotating refresh credentials in HttpOnly cookies; database sessions support immediate revocation and inactivity expiry. Denials use the agreed JSON error envelope: 401 `AUTH_REQUIRED`, 403 `FORBIDDEN`, or 403 `CSRF_INVALID` for a missing or invalid CSRF token (SD-06).

CSRF is enabled for every unsafe method: the browser reads the `XSRF-TOKEN` cookie and sends it in `X-XSRF-TOKEN`. CORS allows only the origins in `DMS_CORS_ALLOWED_ORIGINS`; an empty list sends no CORS headers and a wildcard stops startup (SD-05). Sign-in is by email and password with DMS-issued credentials (Auth v0.4; BQ-25 to BQ-30); a personal Google account can be linked from Sprint 2 and never creates or links an account by itself. Never infer staff roles from arbitrary provider claims. Token delivery, logout, revocation and the inactivity timeout are decided in SD-03 to SD-06 (`reviews/sprint1/01-ba-decisions.md` §2.6).

Student directory search decodes HTTP parameter names, repeated values, comma-separated filters, sort direction and numeric pagination in `api.StudentSearchQueryParser`. It passes a typed `SearchStudentsQuery` to the application handler. The handler checks identity and search permission before reporting transport or business validation errors, and preserves field ordering in error details. The domain validates typed filter values, lengths, sort keys and page bounds, applies defaults, and derives the filtered fields. The handler rejects filters on fields hidden from the caller before querying persistence.

## Operational scope

Compose runs PostgreSQL only, bound to localhost. Required database settings have no application credential defaults. Health details are hidden; readiness checks the database. Secrets enter the process through its environment.

The build targets Java 21 on Spring Boot 4, with whole-repository Java formatting because this is a new repository. CI validates, packages, and smoke-tests the container image. A Java 21 Dockerfile (`backend/Dockerfile`) builds an image that runs as a non-root user. Shared development hosting on Render Free with Neon Free PostgreSQL is deferred (BQ-14), so no Render Blueprint exists yet; see [deployment setup](deployment.technical.md). Hosting accounts, secrets, and repository connection require owner setup. CI runs SpotBugs, lints the exported OpenAPI schema, and scans dependencies and the built container image for fixable high and critical vulnerabilities. Immutable image publishing remains future work.
