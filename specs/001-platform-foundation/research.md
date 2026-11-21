# Research: S1-F01 platform foundation

**Feature**: [spec.md](spec.md) | **Plan**: [plan.md](plan.md) | **Date**: 2026-11-21

**Labels.** Every decision here is `[ENG]` policy (Constitution IV and VII) unless it cites an owner or BA decision.

**Verification.**

- **UNVERIFIED** marks library behavior taken from the planner's knowledge. The implementer must confirm it against the documentation of the exact versions resolved by the Spring Boot 3.5 BOM before relying on it.
- Facts checked on 2026-11-20 and 2026-11-21 are in `01-ba-decisions.md` §3 (R-1 to R-11).

**Decisions made since the spec was written that change S1-F01:**

| Decision | Effect here |
| --- | --- |
| BQ-22e (A-5 confirmed) | Design-gate condition (a) is met: the `audit_event` changeset may be written |
| SD-05 (owner, 2026-11-21) | The CSRF and CORS **mechanism** is fixed. S1-F01 installs it in `platform`; S1-F02 adds the sign-in routes. Spec OI-2 is resolved. |
| SD-06 (owner and frontend lead) | Envelope fields `success`, `data`, `message` (nullable), `error.code` and `error.message` are agreed, and so are the security error codes. Spec OI-3 (the 401 and 403 body) is resolved. Still provisional: the shape of `error.details`, and the pagination metadata names. |

## R1. Build layout

- **Decision.**
  - One Maven project in `backend/`, with the Maven Wrapper and the Spring Boot 3.5.x parent. The exact patch version is pinned at implementation time.
  - Java 21 through `maven.compiler.release=21`.
  - Surefire runs `*Test` and Failsafe runs `*IT`. Both are configured to fail when no tests are found (UNVERIFIED parameter names in Surefire and Failsafe 3.x: `failIfNoTests`, `failIfNoSpecifiedTests`).
  - Spotless with google-java-format; `spotless:check` is bound to the `validate` phase, so `test` and `verify` both check formatting (`development.md`).
- **Rationale.** `architecture.md` and `development.md` describe this layout. Binding to `validate` makes a formatting failure stop the build before anything compiles.
- **Alternatives considered.** Gradle: not in the conventions. A multi-module Maven build per business module: premature, because modules are packages inside one deployable (ARCHOV).

## R2. Migrations

- **Decision.**
  - Liquibase with `src/main/resources/db/changelog/db.changelog-master.xml` (the path from `architecture.md`), which includes one file per changeset group.
  - S1-F01 ships exactly one business-neutral changeset, `platform-001-audit-event`.
  - Hibernate runs with `ddl-auto=validate`.
  - Sample data, if ever needed, lives under the Liquibase context `sample` and is never enabled by the default profile.
  - Test-only fixture tables use a separate test changelog that includes the master changelog plus test changesets, so they are never packaged.
- **Rationale.**
  - Validate-only mapping proves AC-S1-F01-007-04.
  - Liquibase's own checksum and lock tables give AC-007-03 and the concurrent-start edge case without custom code.
  - Contexts give AC-007-05.
- **Alternatives considered.** Flyway: not the chosen tool (ARCHOV). Running sample data from application code: hard to keep out of production.

## R3. Profiles and configuration

- **Decision.**

| Profile | Purpose | Documentation | CORS default | Cookie `Secure` |
| --- | --- | --- | --- | --- |
| (none) / `default` | Production-like | denied | none | true |
| `local` | Developer machine (BQ-14) | public | `http://localhost:5173` | false |
| `shared-dev` | Deferred hosting | public | none unless set | true |
| `test` | Automated tests only | per test | none | false |

  - An unknown profile name activates no profile-specific settings, so the default rules apply.
  - Configuration comes only from environment variables. Locally they are loaded from a git-ignored `.env` file through `spring.config.import=optional:file:.env[.properties]` (UNVERIFIED that the `[.properties]` extension hint accepts a dotenv-style `KEY=VALUE` file; if not, use the `docker compose` env file and a run script).
  - Secrets have **no defaults**. A missing value fails on an unresolved placeholder.
  - The full catalogue is [contracts/configuration.md](contracts/configuration.md).
- **Rationale.** These are the `architecture.md` and `deployment.technical.md` profile names. Deny-by-default stays safe even when a profile is misspelled.
- **Alternatives considered.** Spring Cloud Config or Vault: no hosting exists yet (BQ-14).

## R4. Security baseline (platform)

- **Decision.** One `SecurityFilterChain` in `platform.security`:
  - Permits `GET /actuator/health/readiness` and `/actuator/health/liveness`.
  - Permits documentation GETs only when `dms.docs.public=true`, which only `local` and `shared-dev` set.
  - Denies everything else. Every `/api/**` route requires authentication; S1-F02 adds the authentication itself.
  - No form login, no HTTP Basic. The default user from `UserDetailsServiceAutoConfiguration` is disabled, so no generated password is ever logged (AC-S1-F01-003-05; UNVERIFIED exact exclusion class for Boot 3.5).
  - 401 goes through an entry point that writes the error envelope with `AUTH_REQUIRED`. 403 goes through an access-denied handler that writes `FORBIDDEN`, or `CSRF_INVALID` for a CSRF failure (SD-06).
  - **CSRF (SD-05).** Cookie token repository with a readable `XSRF-TOKEN`, the SPA request handler (Spring Security 6.5 has no `csrf.spa()`, DEC R-4), and the header `X-XSRF-TOKEN`. CSRF is enabled for every unsafe method.
  - **CORS (SD-05).** Allowlist from `DMS_CORS_ALLOWED_ORIGINS`, credentials allowed. Methods: GET, POST, PUT, PATCH, DELETE, OPTIONS. Headers: `Content-Type`, `X-XSRF-TOKEN`, `X-Background-Request`. Empty means no CORS headers at all. A wildcard is rejected at startup.
- **Rationale.**
  - Deny-by-default meets AC-003-05, 008-02, 008-04, 008-05 and 008-06 before any business code exists.
  - Installing SD-05's mechanism once in `platform` avoids each module configuring it.
- **Ownership split.** S1-F01 proves only the negative cases (AC-008-05: an arbitrary origin gets no headers; AC-008-06: a missing CSRF token is refused). The positive allowlist and CSRF round trip are S1-F02's AC-S1-F02-003-07 and 003-08.

## R5. Envelope, errors and pagination (platform.web)

- **Decision.**
  - **Envelope** per [contracts/platform-http.md](contracts/platform-http.md): `ApiResponse` and `ApiError` types, and one `@RestControllerAdvice` mapping:
    - unreadable body, binding, validation and type errors → 400 `VALIDATION_FAILED`;
    - no handler or resource → 404 `NOT_FOUND`;
    - module-declared conflict → 409 with the module's code;
    - anything else → 500 `INTERNAL_ERROR`, with only a generic message; the stack trace goes to the log, never to the body.
  - **Exempt from the envelope** (APISPEC §4.3): redirects, 204, binary and streamed responses.
  - **Pagination.** A platform argument resolver: `page` ≥ 0, default 0; `size` 1–100, default 20; anything else → 400. Each endpoint declares its own whitelist of sort keys, and the resolver appends the entity's unique id as the final tie-breaker. The paginated envelope follows APISPEC §4.4, and its metadata names stay `PROVISIONAL`.
  - **405 and 415.** Spring's 405 (method not allowed) and 415 (unsupported media type) keep their standard statuses inside the envelope, with codes `METHOD_NOT_ALLOWED` and `UNSUPPORTED_MEDIA_TYPE`. These statuses are **not in APISPEC §5**, so the plan records them as a deviation for the architect to approve (decision D-4). The alternative is to map both to 400.
- **Rationale.** One mapping point means no module can leak a stack trace (AC-003-02, 003-03, 003-04).

## R6. OpenAPI

- **Decision.**
  - springdoc-openapi (webmvc starter, a version compatible with Boot 3.5, UNVERIFIED).
  - The envelope schemas carry `description` text that marks the unfrozen fields `PROVISIONAL` (AC-003-07).
  - Exposed only where `dms.docs.public=true`.
  - The packaged application contains no controllers, so `/v3/api-docs` has an empty `paths` object (AC-003-06).
- **Test approach.** Fixture controllers live only in test sources and are registered by a test configuration. The OpenAPI emptiness test boots **without** that configuration.

## R7. Architecture rules (ArchUnit)

- **Decision.** The rules live in `src/test/java/.../architecture/`. Each rule has two tests:
  1. against the production classes, using `allowEmptyShould(true)`, because no business module exists yet;
  2. against a deliberately violating fixture package, `vn.edu.hust.dmhust.archfixture`, compiled only in test sources, asserting that the rule **fails**.
- **The rules.**
  - Modules access each other only through `..modules.<x>.api..` (AC-002-01).
  - `..platform..` must not depend on `..modules..` (AC-002-02).
  - Module slices are free of cycles (AC-002-03).
  - `..domain..` must not depend on `org.springframework..`, `jakarta.persistence..`, `jakarta.servlet..` or `org.hibernate..` (AC-002-04).
  - Public methods of `..infrastructure.web..` classes must not return or accept `@Entity` types (AC-002-05).
  - Soft-delete rules: R8.
- **Rationale.** The fixture-violation test is what stops a rule from passing vacuously (spec edge case).

## R8. Soft delete (platform.persistence.softdelete)

- **Decision.** The design is DEC §4.8 as written:
  - `SoftDeletableEntity` (`@MappedSuperclass`) with `markDeleted`;
  - one `@FilterDef(autoEnabled = true, applyToLoadByKey = true)` (DEC R-9, verified for Hibernate 6.6);
  - an explicit `@Filter` on each entity;
  - `SoftDeleteBypass.includingDeleted(Supplier)` that re-enables the filter in `finally`, in its own read-only transaction;
  - `SoftDeleteRepository<T, ID> extends Repository<T, ID>`, which exposes only the find and save methods.
- **ArchUnit rules** (AC-004-03):
  - every subclass of `SoftDeletableEntity` carries `@Filter(name = "softDelete")`;
  - no repository whose type parameter is a `SoftDeletableEntity` extends `CrudRepository` or `JpaRepository`, or declares a method named `delete*`.
- **Design-gate condition (b).** Whether `@Filter` is inherited from `@MappedSuperclass` stays UNVERIFIED, so the explicit annotation plus the rule is used, as the gate requires.
- **Fixture.** A test-only entity `ArchiveItem` with its table in the test changelog.

## R9. Audit (platform.audit)

- **Decision.**
  - **Table.** `audit_event` exactly as ERD1 §6 and §7 define it; column lengths per A-5. See [data-model.md](data-model.md).
  - **API.** `AuditRecorder.record(AuditEntry)` runs with `Propagation.MANDATORY`: it joins the business transaction, so a success is atomic with the change (AC-005-01).
  - **Rejections** go through `AuditedOperations.run(operation, rejectionMapper)`:
    1. it runs the operation in a `TransactionTemplate`;
    2. if the operation throws a declared rejection, the template rolls back;
    3. **after** the rollback, a second `TransactionTemplate` inserts the REJECTED row, and the exception is re-thrown.
  - This is the "after rollback, not nested" rule of ERD1 §1 and FND-39, which avoids holding two pooled connections (AC-005-02).
  - `actor_type` is one of `USER`, `SYSTEM`, `SEED`, `BOOTSTRAP`; a CHECK ties `actor_account_id` to `USER` (AC-005-03; FND-32).
- **Alternative considered.** `REQUIRES_NEW` inside the failing transaction: it needs a second connection while the first is still open (ERD1 revision 2.1, N4).

## R10. Business calendar (platform.time)

- **Decision.**
  - The `Clock` bean is `Clock.systemUTC()`.
  - `BusinessCalendar.today()` returns `LocalDate.now(clock.withZone(zone))`.
  - The zone comes from `DMS_BUSINESS_TIMEZONE`, default `Asia/Ho_Chi_Minh` (Q-17). An invalid zone ID fails startup.
  - Tests use a fixed `Clock` (AC-006-01).

## R11. Actuator

- **Decision.**
  - Only `health` is exposed over the web.
  - `show-details` and `show-components` are `never`.
  - Probes are enabled. The readiness group includes the database; liveness does not.
  - Readiness returns 503 when DOWN (Spring Boot default status mapping for DOWN, UNVERIFIED for the readiness group).
  - Every other actuator path is refused by both the exposure settings and the security chain (AC-008-03, 008-04).

## R12. Secrets, logs and repository hygiene

- **Decision.**
  - Database settings come from `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`, the names in `deployment.technical.md`.
  - Wrong credentials fail at startup, because Liquibase connects first, so the process exits non-zero (AC-009-02).
  - `RepositoryHygieneTest` (a JUnit test, so it runs on every build and in CI) fails when any of these holds (AC-009-03):
    - `git ls-files` lists any `.env` file;
    - `.env.example` holds a value that is not of the form `<…>` or empty;
    - an `application*.yml` file gives a listed secret a `${NAME:default}` default;
    - the Compose file publishes a port on anything other than `127.0.0.1` (AC-001-03).
  - Sentinel test (AC-009-04): run the app with sentinel secrets, exercise success and failure paths, and scan the captured logs and bodies.
- **Alternative considered.** A shell step in CI only: developers would not see the failure locally.

## R13. Local database (Compose)

- **Decision.**
  - `backend/compose.yaml` runs one `postgres:17` service.
  - Port `127.0.0.1:5432:5432`; environment from `.env`; a named volume.
  - Version 17 matches the Neon setup in `deployment.technical.md`; Testcontainers uses the same image tag.
- **Rationale.** `architecture.md`: "Compose runs PostgreSQL only, bound to localhost."

## R14. CI (GitHub Actions)

- **Decision.** One workflow, `.github/workflows/backend-ci.yml`:

| Job | Trigger | Steps | AC |
| --- | --- | --- | --- |
| `verify` | `pull_request`; push to `main` (and `develop` once it exists) | Set up Temurin 21 with the Maven cache; `./mvnw -B verify` in `backend/`. Upload the Surefire and Failsafe XML as artifact `junit-${{ github.sha }}` with `if: always()`. Upload the JAR as `app-${{ github.sha }}` only on success. Run `trace.py --source-prefix backend/docs/ validate`. | 001-01, 001-02, 001-04, 001-06 |
| `docker-unavailable` | `pull_request` | Run one `*IT` with `DOCKER_HOST` pointing at a closed port; the job passes only if Maven exits non-zero | 001-05 |
| `image-smoke` | after `verify` succeeds | `docker build`; run the container next to a PostgreSQL service container; assert readiness `UP`, `/api/anything` returns 401, and `id -u` is not 0 | 010-01 |

- **Rationale.** Each AC gets an executable signal. A failing check is never reported as skipped (AC-001-02).
- **Owner setting.** Making `verify` a required check is a repository setting the owner applies.

## R15. Container image

- **Decision.**
  - `backend/Dockerfile`, multi-stage:
    - `eclipse-temurin:21-jdk` builds with `./mvnw -B -DskipTests package`; tests run in CI, as `deployment.technical.md` says;
    - `eclipse-temurin:21-jre` runs the JAR as user `10001:10001`.
  - No secrets in the image. `EXPOSE 8080`.
  - `render.yaml` is **not** created, because hosting is deferred (BQ-14; AC-010-02 deferred).

## R16. Dependencies and supply chain

All versions come from the Spring Boot 3.5 BOM where it manages them:

- Spring Web, Security, Data JPA, Validation, Actuator;
- Liquibase; the PostgreSQL driver; Testcontainers (`postgresql`, `junit-jupiter`).

Pinned explicitly at implementation:

- ArchUnit (`archunit-junit5`);
- Spotless Maven plugin with google-java-format;
- springdoc-openapi.

No dependency may be added without a licence check.

## Unknowns resolved

| Technical Context item | Resolution |
| --- | --- |
| Formatting and test runners | R1 |
| Schema ownership and seeds | R2 |
| Profiles, `.env` loading | R3 (one UNVERIFIED fallback noted) |
| 401 and 403 bodies, CSRF, CORS | R4, from SD-05 and SD-06 |
| Status codes outside APISPEC §5 | R5, a deviation for D-4 |
| Vacuous architecture rules | R7 |
| Rejection audit without nested transactions | R9 |
| CI evidence for each AC | R14 |

No `NEEDS CLARIFICATION` remains.
