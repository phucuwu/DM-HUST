# Implementation Plan: S1-F01 Backend foundation, reliable database bootstrap, shared API/security foundations and CI

**Branch**: `docs/sprint1-preflight` (the setup script reported `001-platform-foundation`, the spec directory name; no branch was created) | **Date**: 2026-11-21 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/001-platform-foundation/spec.md`

**Status: plan only.** Implementation starts only when the gates in §Constitution Check marked BLOCKED are cleared. S1-F01 has the lightest gate of Sprint 1: the design gate is OPEN WITH CONDITIONS and no P0 or P1 finding affects it.

## Summary

S1-F01 creates the backend from nothing (the repository has only `backend/README.md` and `backend/docs/`). It delivers:

- a Maven and Spring Boot 3.5 project on Java 21 that builds and tests with one command;
- Liquibase as the only schema writer, with Hibernate validating;
- `platform` packages:
  - a deny-by-default security baseline with the SD-05 CSRF and CORS mechanism;
  - the agreed envelope, error mapping and pagination;
  - soft delete with bypass;
  - audit, with the after-rollback REJECTED write;
  - the business calendar;
- ArchUnit rules proven against violating fixtures;
- profile-based exposure of health and documentation;
- secret hygiene;
- local Compose PostgreSQL;
- GitHub Actions CI;
- a non-root container image.

No business module or table is created. The technical approach is in [research.md](research.md) R1–R16.

## Technical Context

**Language/Version**: Java 21 (Constitution IV, `[ENG]`)

**Primary Dependencies** (versions from the Spring Boot 3.5 BOM; explicit pins research R16):

- Spring Boot 3.5: Web, Security, Data JPA, Validation, Actuator;
- Liquibase; PostgreSQL JDBC driver;
- springdoc-openapi (webmvc);
- tests: Testcontainers (`postgresql`, `junit-jupiter`), ArchUnit (`archunit-junit5`), Spring Security test;
- build: Spotless with google-java-format; Maven Surefire and Failsafe.

**Storage**: PostgreSQL 17 (Compose locally; the same image in Testcontainers). S1-F01's only table is `audit_event` ([data-model.md](data-model.md)).

**Testing**: JUnit 5 unit tests (`*Test`); Testcontainers integration tests (`*IT`); ArchUnit with violating fixtures; MockMvc for security and envelope behavior; a sentinel-secret leak test; a repository hygiene test; CI jobs for Docker being unavailable and for the image smoke check.

**Target Platform**: Linux container (Temurin 21 JRE) and developer machines; localhost only in Sprint 1 (BQ-14).

**Project Type**: Web service (REST JSON API), modular monolith.

**Performance Goals**: no business throughput target. Clean clone to readiness UP in 15 minutes or less (SC-001). The CI `verify` job should finish in under 15 minutes on hosted runners (planning target).

**Constraints**:

- no business tables or endpoints;
- no secret defaults;
- no permissive CORS;
- CSRF on;
- documentation public only in `local` and `shared-dev`;
- readiness reveals nothing but the status;
- applied migrations are immutable.

**Scale/Scope**: 10 stories and 42 ACs (41 `draft`, 1 `deferred`); about 12 platform types; 1 changeset; 3 CI jobs.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

Constitution 2.0.1 (2.0.0 accepted by the owner on 2026-11-21; the 2.0.1 wording fixes await approval in the same PR). S1-F01 is not affected by the identity changes of 2.0.x.

### Gates G1–G9

| Gate | Result | Evidence or blocker |
| --- | --- | --- |
| G1 Source inventory and conflicts | **PASS** | `00-source-inventory.md`; `01-ba-decisions.md` rounds 1–8 |
| G2 Design gate | **PASS (OPEN WITH CONDITIONS)** | `04-design-gate.md` S1-F01. (a) A-5 confirmed (BQ-22e), so the `audit_event` changeset may be written. (b) Explicit `@Filter` plus an ArchUnit rule are planned (research R8). (c) FND-32 and FND-39 (P2) are designed as ERD1 states (research R9). |
| G3 Registry validates | **PASS** | `trace.py --source-prefix backend/docs/ validate` passed on 2026-11-21 |
| G4 ACs `ready` with `approval_ref` | **BLOCKED** | No AC is `ready` (spec D-1). Only a human may set it. |
| G5 Plan, checklist, tasks, analyze | **PARTIAL** | Plan and checklist exist; `tasks.md` and the analyze report are pending |
| G6 Schema re-check before the first changeset | **PENDING** | A gate entry re-checking `audit_event` against ERD1 §6–§7 and the sources is required before the changeset (tasks will include it) |
| G7 Build and tests green | **NOT TESTED** | No code yet |
| G8 Strict trace evidence | **NOT TESTED** | — |
| G9 Human review | **NOT TESTED** | — |

### Principles

| Principle | Check | Result |
| --- | --- | --- |
| I Provenance | Decisions labelled `[ENG]` unless they cite an owner or BA decision (research header) | PASS |
| II Diagram skepticism | Uses ERD1 §6 for `audit_event`; context and architecture diagrams were re-checked in the spec (no new finding) | PASS |
| III Security | Deny by default; no form login, HTTP Basic or generated user; SD-05 CSRF and CORS; no secret defaults; sentinel leak test | PASS |
| IV Modular monolith | Only `platform`; no business module; ArchUnit rules with violating fixtures; `platform` imports no module | PASS |
| V Data integrity | Liquibase only; `ddl-auto=validate`; append-only changesets; audit after rollback, not nested; UTC `Clock` and business calendar | PASS |
| VI HTTP | `/api` without a version; agreed envelope with `PROVISIONAL` markers; APISPEC §5 statuses plus 429 (SD-06). **405 and 415** are outside APISPEC §5. | **JUSTIFIED DEVIATION** pending architect approval (D-4), see Complexity Tracking |
| VII Quality | Every required test layer planned; Testcontainers, never H2; zero tests means failure; a Docker failure fails the build | PASS |
| VIII Scope | No business behavior; shared-dev deployment deferred (BQ-14); no `render.yaml` | PASS |
| IX Traceability | Method-level `@Tag("AC-S1-F01-…")`; CI runs `trace.py validate`; JUnit XML kept per SHA | PASS |

**Gate decision:** the plan is complete. Implementation of an AC may start once that AC is `ready` (G4) and, for the `audit_event` changeset, once the G6 entry exists.

### Post-design re-check (after Phase 1)

- [contracts/platform-http.md](contracts/platform-http.md) and [contracts/configuration.md](contracts/configuration.md) introduce no business route and no secret default.
- The data model adds only `audit_event`.
- Fixture tables live only in a test changelog.
- No new violation beyond the 405 and 415 deviation.

## Project Structure

### Documentation (this feature)

```text
specs/001-platform-foundation/
├── spec.md
├── plan.md                    # this file
├── research.md                # Phase 0: R1–R16
├── data-model.md              # Phase 1: audit_event, Liquibase tables, test fixtures
├── quickstart.md              # Phase 1: validation guide (not runnable yet)
├── contracts/
│   ├── platform-http.md       # envelope, status mapping, pagination, unauthenticated surface
│   └── configuration.md       # environment variables, profiles
├── checklists/requirements.md
└── tasks.md                   # Phase 2 (/speckit.tasks), not created here
```

### Source Code (repository root)

```text
.github/workflows/backend-ci.yml        # verify, docker-unavailable, image-smoke (research R14)
backend/
├── pom.xml  mvnw  mvnw.cmd  .mvn/
├── .env.example                        # placeholders only
├── compose.yaml                        # postgres:17 on 127.0.0.1 only
├── Dockerfile                          # multi-stage; runtime user 10001
├── src/main/java/vn/edu/hust/dmhust/
│   ├── DmsApplication.java
│   └── platform/
│       ├── security/                   # SecurityFilterChain, entry point and denied handler (envelope), CSRF, CORS
│       ├── web/                        # ApiResponse, ApiError, GlobalExceptionHandler, PageRequest resolver, OpenAPI config
│       ├── persistence/softdelete/     # SoftDeletableEntity, @FilterDef, SoftDeleteBypass, SoftDeleteRepository
│       ├── audit/                      # AuditEntry, AuditRecorder, AuditedOperations, AuditEventEntity
│       └── time/                       # Clock bean, BusinessCalendar
├── src/main/resources/
│   ├── application.yml  application-local.yml  application-shared-dev.yml
│   └── db/changelog/db.changelog-master.xml, platform/001-audit-event.xml
└── src/test/
    ├── java/vn/edu/hust/dmhust/
    │   ├── architecture/                # ArchUnit rules
    │   ├── archfixture/                 # deliberately violating classes (test only)
    │   ├── platform/…                   # unit, web and *IT tests per package
    │   ├── fixture/                     # test-only controllers and entities (FixtureItem, ArchiveItem)
    │   └── hygiene/RepositoryHygieneTest.java
    └── resources/db/changelog/test-fixtures.xml
```

**Structure Decision.** One Maven project in `backend/` (ARCHOV: one deployable). Business modules (`modules.identity`, `modules.student` and others) are added by later features under `vn.edu.hust.dmhust.modules`.

## Decisions requested

| ID | Decision | Owner | Status |
| --- | --- | --- | --- |
| D-1 | Approve each AC with an `approval_ref` | PO / BA, architect | Open |
| D-2 | Freeze the envelope with the frontend | Backend and frontend leads | **Mostly resolved** by SD-06 (core fields agreed). Still open: `error.details` shape and pagination metadata names (`PROVISIONAL`). |
| D-4 | Accept the engineering choices (research R1–R16), including the 405 and 415 deviation | Architect | Open |
| D-5 | Review the `trace.py --source-prefix` change | Architect | Open |
| D-6 | Hosting (BQ-14) | Owner | Deferred |

Spec open items OI-2 (CORS and CSRF delivery) and OI-3 (401 and 403 bodies) are resolved by SD-05 and SD-06 (research header).

## Complexity Tracking

| Violation | Why needed | Simpler alternative rejected because |
| --- | --- | --- |
| 405 `METHOD_NOT_ALLOWED` and 415 `UNSUPPORTED_MEDIA_TYPE` are outside APISPEC §5 (Constitution VI); pending D-4 | They are the standard, accurate answers that Spring already produces; clients and proxies understand them | Mapping both to 400 hides the real cause from frontend developers; acceptable only if the architect prefers strict APISPEC conformance |
