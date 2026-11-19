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

Use `/api` without a version prefix. Published Java `api` contracts are not controllers. The BA API specification owns response and pagination policy. Its envelope examples have open field semantics; freeze the actual DTO contract with the frontend before shipping endpoints.

Bootstrap security permits GET health probes, permits documentation GETs under `local` or `shared-dev`, and denies other requests. Form login, HTTP Basic, account provisioning, and JWT issuance are absent. The temporary denial responses use Spring Security's HTTP status behavior. Replace this with the agreed JSON security envelope as part of the authentication contract.

CSRF remains enabled while browser credential transport is undecided. No permissive CORS policy is installed. The confirmed Google OIDC plus DMS JWT choice establishes external identity through Google; DMS must resolve a pre-provisioned account and issue its own credentials. Never infer staff roles from arbitrary provider claims. Resolve token delivery, logout, revocation, timeout, and provider identity verification before coding sign-in.

## Operational scope

Compose runs PostgreSQL only, bound to localhost. Required database settings have no application credential defaults. Health details are hidden; readiness checks the database. Secrets enter the process through its environment.

The initial build targets Java 21 on Spring Boot 3.5, with whole-repository Java formatting because this is a new repository. CI validates and packages. A Java 21 Dockerfile and Render Free Blueprint support shared development hosting with Neon Free PostgreSQL; see [deployment setup](deployment.technical.md). Hosting accounts, secrets, and repository connection require owner setup. Immutable image publishing and security scanning services remain future work.
