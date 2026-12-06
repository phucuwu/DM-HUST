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
| `application/<resource>` | Command and query handlers, with their result records |
| `domain` | Business rules, values and policies |
| `application/port/read` | Read repositories and their row records |
| `domain/repository/write` | Write repositories for state changes and invariant checks |
| `infrastructure/persistence` | Constraint translators and persistence support |
| `infrastructure/persistence/adapter` | Implementations of read and write repositories |
| `infrastructure/persistence/entity` | JPA entities |
| `infrastructure/persistence/jpa` | Spring Data repository interfaces |
| `infrastructure` | Module infrastructure, including security and configuration |

Controllers inject command/query handlers directly. There is no command bus. Application handlers depend on repository contracts rather than infrastructure implementations. Read and write interfaces share the existing datasource and transaction manager. A module only introduces packages for responsibilities it implements; accommodation has no HTTP endpoints.

Identity controllers use `api.port` interfaces for credential cookie delivery and request throttling. Infrastructure may implement these HTTP-facing interfaces, but cannot depend on controllers or request/response DTOs. Application and domain code do not depend on HTTP ports. Identity's HTTP layer cannot depend directly on infrastructure classes.

A module may depend on identity only through `identity.contract`; the same rule applies to every module's `contract` package. Platform code must not depend on business modules. Platform retains technical packages for shared security, audit, pagination, persistence support and time. Application/domain errors use the framework-free `platform.error.DomainException` contract. `platform.web.GlobalExceptionHandler` chooses HTTP statuses and serializes the shared error envelope. Return DTOs, never JPA entities.

ArchUnit checks platform isolation, domain dependencies, cross-module imports, and module cycles. Application code cannot depend on HTTP, JDBC, JPA or infrastructure implementations. The canonical layout keeps domains framework-free and places JPA mappings in `infrastructure.persistence.entity`. Domain types and repository contracts expose no infrastructure types. Behavioral and PostgreSQL concurrency tests verify the implemented workflows.

## Per-resource layout

Use the resource name to find its controllers, handlers and repositories. A resource only needs files for the operations it supports.

| Module | Resources |
| --- | --- |
| Identity | `Account`, `Session` |
| Student | `Student` for staff directory and corrections, `StudentProfile`, `CorrectionRequest`, `Home` |
| Housing | `Building`, `Room`, `RoomType` |
| Occupancy | `Occupancy` for the dashboard and rent and capacity history |
| Accommodation | `RoomAssignment` |

Use one controller per resource and audience in `api`. REST controller names end in `Controller`. Use the `Me` prefix for controllers serving a student's own data under `/api/me/...`. Put request records in `api/request` and `*Response` records in `api/response`, one record per file.

Use one `Manage<Resource>Handler` for commands and one `Read<Resource>Handler` for queries per resource. Put both directly in `application/<resource>` alongside any `*Result` records they return. Commands use `TransactionTemplate` and queries use `@Transactional(readOnly = true)`. Read handlers cannot depend on write repositories. Administrator bootstrap and staff seeding have their own handlers in `application/startup` and are exempt from resource handler naming.

Put contracts that change state in `domain/repository/write` as `<Resource>WriteRepository`. Put read-only contracts in `application/port/read` as `<Resource>ReadRepository`, alongside the `*Row` records they return. Give each row and result record its own file. Ports for other responsibilities, such as password hashing and the interfaces in `api/port`, keep their own names.

Give each repository interface a dedicated implementation in `infrastructure/persistence/adapter` named `<Interface>Adapter`. A prefix can identify an implementation such as `SyntheticOccupancyReadRepositoryAdapter`. An adapter implements read or write repositories exclusively. Name Spring Data interfaces `<Entity>JpaRepository` in `infrastructure/persistence/jpa`.

The ArchUnit naming rules enforce this layout across all business modules without exceptions.

## Persistence and concurrency

Hibernate validates schema and never creates it. Append immutable changesets to `src/main/resources/db/changelog/db.changelog-master.xml`. Identity, student, housing and accommodation migrations are already present. The module refactor preserves these migrations and uses one datasource and transaction manager for both read and write contracts.

Use cases own transactions. Capacity-critical operations must acquire the agreed database room-row lock and check all overlapping capacity-reserving assignments before writing. Every competing path, including allocation, room changes, and checkout, must follow the same locking protocol. Design deterministic lock ordering before multi-room operations. Tests must demonstrate the last bed cannot be double allocated.

Room number uniqueness is per building under BR-RM-03. Room-level capacity and rent overrides are forbidden under BR-RM-39. Room-type capacity versions and effective-dated prices are distinct. Preserve generated payment obligations when scheduling changes. See the source specification for the complete rules.

### Lock contention, timeouts and retries

One policy for every module (Sprint 2 decision L-12, `backend/docs/reviews/sprint2/02-approval-record-s2-f14.md` on branch `docs/s2-f05-spec`; values from Q28 of 2.06, `specs/015-s2-metering-billing/engineering-resolutions.md` on branch `feat/s2-metering-billing`):

- Every connection runs with `lock_timeout=5000` and `statement_timeout=30000` (`DMS_DB_PG_OPTIONS`). A module that needs a shorter limit for one command sets it with `SET LOCAL` inside that transaction; it never raises the limits.
- Lock timeout (SQLSTATE `55P03`), deadlock (`40P01`) and serialization failure (`40001`) surface as Spring's `PessimisticLockingFailureException` family. An idempotent command that starts its own transaction may run through `platform.persistence.ContentionRetry`: at most two retries after a complete rollback, 100 ms and then 300 ms later. Each retry re-reads and re-authorizes. Never retry inside a caller-owned transaction, a non-idempotent command, or any other error.
- When the retries are exhausted, or the command does not retry, the web layer answers `409` with the single code `CONCURRENT_RETRY` (`GlobalExceptionHandler`). Nothing was written. The response never claims success.
- Concurrency tests that hold a lock on purpose keep the hold shorter than the lock timeout, or set a longer `SET LOCAL lock_timeout` in the waiting transaction.

## HTTP and security

Use `/api` without a version prefix. Published Java contracts live in `contract`; `api` contains HTTP controllers. The BA API specification owns response and pagination policy. The envelope fields, `error.details` and the pagination names were agreed with the frontend (SD-06; `reviews/sprint1/05-approval-record.md` item 8); freeze each endpoint's DTOs with the frontend before shipping it.

Security permits GET health probes and documentation GETs when configured. Identity contributes public CSRF, registration, login and refresh routes. Other business routes require authentication and operation-specific authorization. Form login and HTTP Basic remain disabled. DMS issues access JWTs and rotating refresh credentials in HttpOnly cookies; database sessions support immediate revocation and inactivity expiry. Denials use the agreed JSON error envelope: 401 `AUTH_REQUIRED`, 403 `FORBIDDEN`, or 403 `CSRF_INVALID` for a missing or invalid CSRF token (SD-06).

CSRF is enabled for every unsafe method: the browser reads the `XSRF-TOKEN` cookie and sends it in `X-XSRF-TOKEN`. CORS allows only the origins in `DMS_CORS_ALLOWED_ORIGINS`; an empty list sends no CORS headers and a wildcard stops startup (SD-05). Sign-in is by email and password with DMS-issued credentials (Auth v0.4; BQ-25 to BQ-30); a personal Google account can be linked from Sprint 2 and never creates or links an account by itself. Never infer staff roles from arbitrary provider claims. Token delivery, logout, revocation and the inactivity timeout are decided in SD-03 to SD-06 (`reviews/sprint1/01-ba-decisions.md` §2.6).

Student directory search decodes HTTP parameter names, repeated values, comma-separated filters, sort direction and numeric pagination in `api.StudentSearchQueryParser`. It passes a typed `SearchStudentsQuery` to the application handler. The handler checks identity and search permission before reporting transport or business validation errors, and preserves field ordering in error details. The domain validates typed filter values, lengths, sort keys and page bounds, applies defaults, and derives the filtered fields. The handler rejects filters on fields hidden from the caller before querying persistence.

## Operational scope

Compose runs PostgreSQL only, bound to localhost. Required database settings have no application credential defaults. Health details are hidden; readiness checks the database. Secrets enter the process through its environment.

The build targets Java 21 on Spring Boot 4, with whole-repository Java formatting because this is a new repository. CI validates, packages, and smoke-tests the container image. The root `Dockerfile` builds one image, the Java 21 backend plus the built frontend behind a Caddy proxy, that runs as a non-root user. Every merge to `main` deploys it to Railway and Heroku under the `shared-dev` profile; see [deployment setup](deployment.technical.md). Hosting accounts, secrets, and repository connection require owner setup. CI runs SpotBugs, lints the exported OpenAPI schema, and scans dependencies and the built container image for fixable high and critical vulnerabilities. Immutable image publishing remains future work.
