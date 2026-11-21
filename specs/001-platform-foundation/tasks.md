---
description: "Task list for S1-F01: backend foundation, reliable database bootstrap, shared API/security foundations and CI"
---

# Tasks: S1-F01 Backend foundation, reliable database bootstrap, shared API/security foundations and CI

**Input**: `specs/001-platform-foundation/`:

- [spec.md](spec.md) (all 41 ACs `ready`);
- [plan.md](plan.md);
- [research.md](research.md) R1–R16;
- [data-model.md](data-model.md);
- [contracts/platform-http.md](contracts/platform-http.md) and [contracts/configuration.md](contracts/configuration.md);
- [quickstart.md](quickstart.md).

**Tests**: Required and written first (Constitution VII; user request).

- Every test **method** carries `@Tag("AC-S1-F01-…")`. AC-S1-F01-005-01 and 005-02 also carry their `@Tag("BR-…")` tags.
- A class-wide tag never claims coverage.
- A test task is done only when the test has run and **failed** for the right reason before its implementation task.

**Organization**: `[USn]` is the story number in the spec: `[US1]` is US-S1-F01-001, `[US7]` is US-S1-F01-007, and so on. Phases follow priority (P1, P2, P3), and dependency order within each priority.

## Entry gate

- [X] T001 Confirm the gates in `backend/docs/reviews/sprint1/04-design-gate.md` and `docs/traceability/registry.json`:
  - S1-F01 is OPEN;
  - all 41 S1-F01 ACs are `ready` with an `approval_ref`;
  - this `tasks.md` has a `/speckit.analyze` report (Constitution VII; gate G5).

  If any is missing, stop and report BLOCKED. Never edit `status` or `approval_ref`.

**Not covered by any task, on purpose:** AC-S1-F01-010-02 (shared-dev deployment, `deferred` under BQ-14). No `render.yaml` is created.

## Path conventions

| Short form | Repository path |
| --- | --- |
| Main code | `backend/src/main/java/vn/edu/hust/dmhust/…` |
| Tests | `backend/src/test/java/vn/edu/hust/dmhust/…` |
| Main resources | `backend/src/main/resources/…` |
| Test resources | `backend/src/test/resources/…` |

- Unit and web tests end in `Test` (Surefire); integration tests end in `IT` (Failsafe, Testcontainers PostgreSQL 17).
- Every class created in `platform` carries a `// TRACE: US-… AC-…` marker on its public entry point.

---

## Phase 1: Setup

**Purpose**: An empty, formatted, buildable Maven project (research R1, R16).

- [X] T002 Create `backend/pom.xml`:
  - parent Spring Boot 3.5.x (pin the patch version);
  - `maven.compiler.release=21`;
  - dependencies: `spring-boot-starter-web`, `-security`, `-data-jpa`, `-validation` and `-actuator`; `liquibase-core`; `org.postgresql:postgresql`; springdoc-openapi webmvc UI (pinned, compatible with Boot 3.5);
  - test dependencies: `spring-boot-starter-test`, `spring-security-test`, `org.testcontainers:postgresql` and `junit-jupiter`, `com.tngtech.archunit:archunit-junit5` (pinned).

  Record each pinned version and licence in the PR description.
- [X] T003 Add the Maven Wrapper (`backend/mvnw`, `backend/mvnw.cmd`, `backend/.mvn/wrapper/maven-wrapper.properties`), pinned to a Maven 3.9.x release.
- [X] T004 Configure the plugins in `backend/pom.xml`:
  - Spotless with google-java-format, `check` bound to `validate`;
  - Surefire for `**/*Test.java`;
  - Failsafe for `**/*IT.java` with `integration-test` and `verify` goals;
  - both set to fail when no tests run (verify the exact parameter names for the resolved 3.x versions; research R1).
- [X] T005 [P] Create `backend/src/main/java/vn/edu/hust/dmhust/DmsApplication.java` (Spring Boot entry point), and `package-info.java` files describing `vn.edu.hust.dmhust.platform` and `vn.edu.hust.dmhust.modules`.
- [X] T006 [P] Create `backend/.gitignore` (at least `target/`, `.env`, IDE folders) and add `backend/.env` to the repository-root `.gitignore`.

---

## Phase 2: Foundational

**Purpose**: Profiles, a test database base class and an empty changelog, so every story can boot the application.

- [X] T007 Write `backend/src/test/java/vn/edu/hust/dmhust/support/PostgresIT.java`:
  - an abstract base for integration tests;
  - one shared `PostgreSQLContainer` with the `postgres:17` image;
  - `@DynamicPropertySource` for `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`;
  - active profile `test`.

  It must **not** catch or skip on Docker failure.
- [X] T008 Write `backend/src/test/java/vn/edu/hust/dmhust/ApplicationContextIT.java`, extending `PostgresIT`: the context starts. This is the first test, and it fails until T009–T011 exist.
- [X] T009 Create `backend/src/main/resources/application.yml` with:
  - `spring.datasource.url: ${DB_URL}`, `username: ${DB_USERNAME}`, `password: ${DB_PASSWORD}` (no defaults);
  - `spring.jpa.hibernate.ddl-auto: validate`; `spring.jpa.open-in-view: false`;
  - `spring.liquibase.change-log: classpath:db/changelog/db.changelog-master.xml`;
  - `dms.docs.public: false`;
  - `dms.business-timezone: ${DMS_BUSINESS_TIMEZONE:Asia/Ho_Chi_Minh}`;
  - `dms.cors.allowed-origins: ${DMS_CORS_ALLOWED_ORIGINS:}`;
  - `management.endpoints.web.exposure.include: health`;
  - `management.endpoint.health.show-details: never` and `show-components: never`;
  - `management.endpoint.health.probes.enabled: true`;
  - `management.endpoint.health.group.readiness.include: readinessState,db`;
  - `spring.config.import: optional:file:.env[.properties]` (research R3; if this extension hint fails, document the fallback in quickstart).
- [X] T010 [P] Create the profile files:
  - `backend/src/main/resources/application-local.yml`: `dms.docs.public: true`, CORS default `http://localhost:5173`, `dms.cookie.secure: false`;
  - `backend/src/main/resources/application-shared-dev.yml`: `dms.docs.public: true`;
  - `backend/src/test/resources/application-test.yml`.

  None of these files may contain a secret value.
- [X] T011 Create `backend/src/main/resources/db/changelog/db.changelog-master.xml`, including `platform/` changesets in order (empty until T050), and `backend/src/test/resources/db/changelog/test-fixtures.xml`, which includes the master changelog plus the test-only changesets (data-model.md).

- [X] T012 [P] Create the shared HTTP test fixtures (test sources only), used by US9, US3 and US5:
  - `backend/src/test/java/vn/edu/hust/dmhust/fixture/FixtureItemController.java`, under `/api/fixtures/items`: GET paginated, GET by id, POST with validation, POST conflict, GET that throws;
  - `FixtureItem.java` entity;
  - the `fixture_item` changeset (`id`, `name`, `version`) in `backend/src/test/resources/db/changelog/test-fixtures.xml`;
  - `FixtureSecurityConfig.java`, providing a test-only authenticated principal.

**Checkpoint**: `./mvnw verify` passes with T008 green.

> **Implementation notes (2026-11-21).**
> - The host JVM zone `Asia/Saigon` is rejected by PostgreSQL 17, so the JVM runs in UTC: test `argLine`, `spring-boot:run` arguments and `DmsApplication.main` (Constitution V).
> - T012: the test principal is `FixtureSecurity.testUser()` (a MockMvc post-processor), not a security configuration. The fixtures live in `vn.edu.hust.fixtures`, outside the scanned `vn.edu.hust.dmhust` package, and a test loads them with `@Import(FixtureConfig.class)`. Contexts that do not import them (the OpenAPI emptiness test T038, every non-test profile) never see the fixture entity or controller. The `fixture_item` table comes from the test-only changelog `src/test/resources/db/changelog/test-fixtures.xml`.
> - Verified: Surefire fails the build when no unit test exists (`No tests were executed!`).

---

## Phase 3: User Story 1 — Buildable, testable skeleton with CI (P1) 🎯 MVP

**Goal**: One command builds and tests; CI runs on every pull request, keeps evidence, and cannot pass a broken build (US-S1-F01-001).

**Independent test**: Run `./mvnw verify` on a clean checkout; open a pull request with a deliberately failing test.

### Tests

- [X] T013 [P] [US1] Write `backend/src/test/java/vn/edu/hust/dmhust/hygiene/BuildConfigurationTest.java`. It parses `backend/pom.xml` and asserts:
  - Spotless `check` is bound to `validate` [AC-S1-F01-001-01];
  - Surefire and Failsafe are configured to fail on zero tests [AC-S1-F01-001-01].
- [X] T014 [P] [US1] Write `backend/src/test/java/vn/edu/hust/dmhust/hygiene/CiWorkflowTest.java`. It parses `.github/workflows/backend-ci.yml` and asserts:
  - triggers are `pull_request`, `push` to `main` and to `develop` [AC-S1-F01-001-02];
  - the `verify` job runs `./mvnw -B verify` [AC-S1-F01-001-02];
  - JUnit XML is uploaded with `if: always()` and a name containing `${{ github.sha }}`, and the JAR only on success [AC-S1-F01-001-04, 001-06];
  - a `docker-unavailable` job exists [AC-S1-F01-001-05];
  - no step uses `continue-on-error: true` on a test step [AC-S1-F01-001-02].
- [X] T015 [P] [US1] Write `backend/src/test/java/vn/edu/hust/dmhust/hygiene/ComposeBindingTest.java`. In `backend/compose.yaml`, every published port is bound to `127.0.0.1`. Tags: AC-S1-F01-001-03.

### Implementation

- [X] T016 [US1] Create `.github/workflows/backend-ci.yml` (research R14):
  - job `verify`: Temurin 21 with the Maven cache; `working-directory: backend`; `./mvnw -B verify`; upload `backend/target/surefire-reports` and `failsafe-reports` as `junit-${{ github.sha }}` with `if: always()`; upload the JAR as `app-${{ github.sha }}` only on success; run `python tools/traceability/traceability/trace.py --source-prefix backend/docs/ validate`;
  - job `docker-unavailable`: run `./mvnw -B -Dit.test=ApplicationContextIT failsafe:integration-test failsafe:verify` with `DOCKER_HOST=tcp://127.0.0.1:1`; the job succeeds **only if** Maven exits non-zero.
- [X] T017 [P] [US1] Create `backend/compose.yaml`: one `postgres:17` service; port `127.0.0.1:5432:5432`; `POSTGRES_DB`, `POSTGRES_USER` and `POSTGRES_PASSWORD` from `.env`; a named volume (research R13).
- [X] T018 [US1] Prove AC-S1-F01-001-04 once on a throwaway branch with `.github/workflows/backend-ci.yml`: add a test asserting `false`, open a pull request, and confirm `verify` fails, names the test, and uploads no `app-` artifact. Record the run URL in the PR description, then delete the branch. Never merge it.

**Checkpoint**: CI is green on the feature branch and red on the throwaway branch.

> **Implementation notes (2026-11-21).**
> - A local run showed that setting `DOCKER_HOST` to a closed port does **not** make Docker unavailable: Testcontainers falls back to the default socket or pipe, and the test passed. The `docker-unavailable` job therefore stops the Docker daemon and checks that `docker info` fails before running the tests.
> - **T018 is BLOCKED for the agent:** it needs a pull request, which the repository owner opens. CI runs only on pull requests and on pushes to `main` or `develop`, so none of the CI evidence (AC-S1-F01-001-02, 001-04, 001-05, 001-06) exists until a pull request is opened.

---

## Phase 4: User Story 7 — Schema created from zero by versioned migrations (P1) 🎯 MVP

**Goal**: Liquibase is the only schema writer; restarts apply nothing; tampering is detected; no sample data (US-S1-F01-007).

**Independent test**: Start against an empty database; restart; tamper with an applied changeset; start with a mapping the schema lacks.

### Tests

- [X] T019 [P] [US7] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/persistence/MigrationIT.java`:
  - on an empty database every changeset is applied once, in order, and recorded in `databasechangelog`; readiness reports UP [AC-S1-F01-007-01];
  - a second context start applies zero changesets [AC-S1-F01-007-02];
  - after an applied changeset's content is edited (a copied changelog in a temporary directory), startup fails with a checksum error naming it, and the schema is unchanged [AC-S1-F01-007-03];
  - two contexts started in parallel against one empty database apply each changeset exactly once (spec edge case);
  - with the default profile, no table holds sample rows [AC-S1-F01-007-05];
  - a test-only changeset that fails halfway (valid DDL, then an invalid statement, in a copied changelog) makes startup fail; that changeset is **not** recorded in `databasechangelog`, and no partial table from it remains, because PostgreSQL DDL is transactional (spec edge case).
- [X] T020 [P] [US7] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/persistence/SchemaValidationIT.java`: a test-only `@Entity` mapped to a table that no changeset creates makes startup fail with a schema-validation error; afterwards the database has no new table. Tags: AC-S1-F01-007-04.

### Implementation

- [X] T021 [US7] Make `ddl-auto: validate` impossible to override: no profile file may set `spring.jpa.hibernate.ddl-auto` to anything else, and `backend/src/test/java/vn/edu/hust/dmhust/hygiene/RepositoryHygieneTest.java` (created in T023) checks it. Document the Liquibase context `sample` (never enabled by default) in `backend/src/main/resources/db/changelog/README.md`.

---

> **Implementation notes, US7 (2026-11-21).**
> - **Concurrent first start.** Two instances starting together on an empty database can fail one instance: both create Liquibase's lock table. No changeset is applied twice, and a retry starts normally. The test asserts that, not that both start (documented in `db/changelog/README.md`).
> - **The tests first passed for the wrong reasons** and were corrected:
>   - properties given as builder defaults were overridden by `application-test.yml`, so they are now passed as command-line arguments;
>   - the temporary changelogs lacked the XML schema declaration and failed at parsing, so they now declare it, and the assertions require `ValidationFailedException` or the failing SQL text.
> - T021: the `ddl-auto` check itself is in `RepositoryHygieneTest` (T023).

---

## Phase 5: User Story 9 — Configuration and secret safety (P1) 🎯 MVP

**Goal**: Configuration comes only from the environment; wrong or missing secrets fail fast; nothing secret is committed, defaulted or logged (US-S1-F01-009).

**Independent test**: Clean-clone setup; start with a wrong password; run with sentinel secrets.

### Tests

- [X] T022 [P] [US9] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/config/StartupFailureIT.java`:
  - wrong `DB_PASSWORD` makes the context fail to start with a database connection error, and the password value appears in no captured log line [AC-S1-F01-009-02];
  - unset `DB_PASSWORD` makes it fail on an unresolved placeholder that names the variable [AC-S1-F01-009-02].
- [X] T023 [P] [US9] Write `backend/src/test/java/vn/edu/hust/dmhust/hygiene/RepositoryHygieneTest.java`. It fails when:
  - `git ls-files` lists any `.env` file;
  - `backend/.env.example` has a value that is neither empty nor of the form `<…>`;
  - any `application*.yml` gives `DB_PASSWORD`, `DB_USERNAME` or a `DMS_*` secret a `${NAME:default}` default;
  - any profile sets `ddl-auto` other than `validate`.

  Tags: AC-S1-F01-009-03.
- [X] T024 [P] [US9] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/config/SecretLeakIT.java`:
  - with sentinel values for `DB_USERNAME` and `DB_PASSWORD` (the secrets S1-F01 actually reads), start the app, call a fixture success endpoint and a fixture endpoint that throws, and capture logs at DEBUG for `org.springframework`, `org.hibernate` and `vn.edu.hust`;
  - assert no sentinel appears in any log line or response body.

  Tags: AC-S1-F01-009-04.
- [X] T025 [P] [US9] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/config/CleanSetupIT.java`:
  - parse `backend/.env.example`; build the environment from it, replacing placeholders with the Testcontainers database values;
  - start the application with profile `local` and only that environment; readiness reports UP;
  - stop it, start a second time with the same environment; readiness again reports UP and zero changesets are applied;
  - fail if `.env.example` lacks a variable the application requires (any unresolved placeholder).

  Tags: AC-S1-F01-009-01.

### Implementation

- [X] T026 [US9] Create `backend/.env.example` with every variable in `contracts/configuration.md`. Secrets get an empty value or `<placeholder>`; non-secrets get their documented default.
- [X] T027 [US9] Write the developer setup section in `backend/README.md`: copy `.env.example`, start Compose, run with `SPRING_PROFILES_ACTIVE=local`, and check readiness. These are the exact quickstart §2 steps 1–4 (AC-S1-F01-009-01).

> **Implementation notes (US9)**
>
> - T022: Spring resolves an unset `${DB_PASSWORD}` to the literal text, so startup failed with a generic authentication error that did not name the variable. `platform/config/RequiredSettingsCheck` (a `BeanFactoryPostProcessor`, run before any datasource bean) now stops startup with `Missing required setting(s) DB_PASSWORD…`. It names variables, never values. An `EnvironmentPostProcessor` was tried first and rejected: it runs before `@DynamicPropertySource` values exist, so it broke every `@SpringBootTest`.
> - T024: the first run failed honestly. At DEBUG, `com.zaxxer.hikari.HikariConfig`, `liquibase.database` and `liquibase.configuration` print the database user name, which `contracts/configuration.md` classifies as a secret. `application.yml` now pins those three loggers at INFO, so a global DEBUG level cannot leak it. The test runs with `logging.level.root=DEBUG`, stricter than the packages the task lists. Residual risk: an operator who sets one of those three loggers to DEBUG by name will see the user name; the password was never logged.
> - T024: fixtures moved out of the scanned package (see the T012 note); before the move the fixture entity broke `ddl-auto: validate` in non-test profiles.

---

## Phase 6: User Story 8 — Safe exposure of health and API documentation (P1) 🎯 MVP

**Goal**: Readiness works without credentials and reveals nothing; documentation is public only in `local` and `shared-dev`; no other management endpoint; no permissive CORS; CSRF on (US-S1-F01-008).

**Independent test**: Probe documentation, readiness and management paths under each profile, with the database up and down.

### Tests

- [X] T028 [P] [US8] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/security/DocumentationExposureIT.java`:
  - under the `local` profile, GET `/v3/api-docs` and `/swagger-ui/index.html` return 200 [AC-S1-F01-008-01];
  - under no profile and under an unknown profile name, both are denied with no documentation content [AC-S1-F01-008-02].
- [X] T029 [P] [US8] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/security/HealthProbeIT.java`:
  - GET `/actuator/health/readiness` without credentials returns 200 with a body of exactly `{"status":"UP"}`;
  - after **this test's own** PostgreSQL container is paused, it returns 503 with exactly `{"status":"DOWN"}`. The class uses a dedicated container, never the shared one from `PostgresIT`, so other tests are not disturbed;
  - neither body contains a host, version, exception or `components` [AC-S1-F01-008-03];
  - GET `/actuator/env`, `/actuator/beans`, `/actuator/configprops`, `/actuator/metrics` and `/actuator/loggers` are denied or 404 with no content [AC-S1-F01-008-04].
- [X] T030 [P] [US8] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/security/CorsCsrfBaselineTest.java` (MockMvc):
  - a request with `Origin: https://evil.example` to `/api/anything` or `/v3/api-docs` gets no `Access-Control-Allow-Origin` header [AC-S1-F01-008-05];
  - POST, PUT, PATCH and DELETE to `/api/anything` without a CSRF token get 401 or 403 and no handler runs [AC-S1-F01-008-06];
  - startup fails when `DMS_CORS_ALLOWED_ORIGINS` contains `*`.

### Implementation

- [X] T031 [US8] Implement `backend/src/main/java/vn/edu/hust/dmhust/platform/security/PlatformSecurityConfig.java` (research R4):
  - one `SecurityFilterChain`;
  - permit GET `/actuator/health/readiness` and `/actuator/health/liveness`;
  - permit documentation GETs only when `dms.docs.public=true`;
  - deny every other request; `/api/**` is authenticated;
  - form login and HTTP Basic disabled; exclude the auto-configured `UserDetailsService`, so no generated password is logged;
  - CSRF through a cookie repository (readable `XSRF-TOKEN`) with the SPA request handler and the `X-XSRF-TOKEN` header;
  - CORS from `dms.cors.allowed-origins`: no headers when empty; `*` rejected at startup; credentials allowed; methods and headers as listed in research R4.
- [X] T032 [US8] Implement `backend/src/main/java/vn/edu/hust/dmhust/platform/security/EnvelopeAuthenticationEntryPoint.java` (401 `AUTH_REQUIRED`) and `EnvelopeAccessDeniedHandler.java` (403 `FORBIDDEN`; `CSRF_INVALID` for a CSRF failure), both writing the error envelope of `contracts/platform-http.md`.

> **Implementation notes (US8)**
>
> - Before T031, readiness and liveness already passed: Boot's own management security permits the health endpoints. The documentation (T028) and management-path (T029) tests failed as expected.
> - T028 and T029 start the real web server (`AppRunner.startWeb`) and call it over HTTP without credentials, under `local`, `shared-dev`, no profile and an unknown profile name.
> - T029 pauses its own container. The JDBC URL used there bounds network waits (`socketTimeout=3`, `connectTimeout=2`) and Hikari's `connection-timeout` is 1 s, so a paused database turns readiness DOWN within seconds. Production uses the driver defaults, so a database that stops answering can hold the probe until the orchestrator's probe timeout. Bounding it in production is a deployment decision (BQ-14), not made here.
> - T031: the CSRF cookie's `Secure` attribute follows `dms.cookie.secure` (`DMS_COOKIE_SECURE`, default `true`, `false` in `local`). The CORS allowlist applies to `/api/**` only. The default user is removed with `spring.autoconfigure.exclude` (Boot 3.5 class `UserDetailsServiceAutoConfiguration`), so it holds in test slices too. Logout and the request cache are disabled: a denied request creates no session.
> - T031: `ERROR` dispatches are permitted, so an exception from a handler that was already authorized renders as an error rather than a second 401 or 403. A direct request to `/error` is still denied.
> - T032 needed the error envelope, so `platform/web/ApiError` (with `details`) and `ApiErrorResponse` were created here. T039 adds `ApiResponse` and checks both against T034.
> - T030: `MockHttpServletRequestBuilder.with()` changes the builder in place; the first draft of the CSRF loop therefore never sent the unauthenticated request. Each request now gets its own builder, and the test proves the probe handler is reachable at all.

---

## Phase 7: User Story 3 — Shared HTTP conventions (P2)

**Goal**: `/api` routes, one envelope, a fixed status mapping, standard pagination, and OpenAPI listing only what exists (US-S1-F01-003).

**Independent test**: Test-only fixture endpoints, plus the generated OpenAPI document of the packaged service.

### Tests

- [X] T033 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/web/RoutingConventionTest.java`: every `@RequestMapping` path in production and fixture controllers starts with `/api/` and has no `/api/v<digit>` segment. Tags: AC-S1-F01-003-01.
- [X] T034 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/web/EnvelopeIT.java`:
  - success bodies have `success: true`, `data` and `message`;
  - errors have `success: false`, `data: null`, `error.code` and `error.message`, and validation errors have `error.details` entries with `field`, `code` and `message`;
  - the 500 body never contains `Exception`, `at vn.`, `SELECT`, `Bearer` or a sentinel password.

  Tags: AC-S1-F01-003-02.
- [X] T035 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/web/StatusMappingIT.java`:
  - malformed JSON gives 400 `VALIDATION_FAILED`; unauthenticated 401; forbidden 403; missing 404 `NOT_FOUND`; conflict 409; no response is ever 422 [AC-S1-F01-003-03];
  - wrong method gives 405 `METHOD_NOT_ALLOWED` and wrong content type gives 415 `UNSUPPORTED_MEDIA_TYPE` (approved deviation D-4).
- [X] T036 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/web/PaginationIT.java`:
  - omitted parameters give page 0, size 20;
  - size 100 is accepted; size 101, `-1` or `abc` give 400;
  - a sort key outside the whitelist gives 400;
  - rows with equal sort keys come back in `id` order across pages;
  - a page beyond the last returns empty `items` with correct `totalElements` and `totalPages`.

  Tags: AC-S1-F01-003-04.
- [X] T037 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/security/NoBuiltInLoginIT.java`:
  - every method on `/api/anything` without credentials, with `Authorization: Basic …`, and a form POST to `/login`, gives 401 or a non-2xx;
  - no `/login` page exists;
  - no "Using generated security password" line is logged.

  Tags: AC-S1-F01-003-05.
- [X] T038 [P] [US3] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/web/OpenApiContentIT.java`:
  - booted **without** the fixture configuration, `/v3/api-docs` (local profile) has an empty `paths` object;
  - with the test principal, GET `/api/anything` returns 404 in the error envelope [AC-S1-F01-003-06];
  - no schema description contains `PROVISIONAL`, because every field was agreed (contract note) [AC-S1-F01-003-07].

### Implementation

- [X] T039 [US3] Implement `ApiResponse.java` and `ApiError.java` (with `List<FieldError> details`) in `backend/src/main/java/vn/edu/hust/dmhust/platform/web/`, with the exact field names in `contracts/platform-http.md`.
- [X] T040 [US3] Implement `backend/src/main/java/vn/edu/hust/dmhust/platform/web/GlobalExceptionHandler.java` (`@RestControllerAdvice`), mapping exactly as in the contract:
  - unreadable, binding, validation and type errors → 400 `VALIDATION_FAILED` with details;
  - missing handler or resource → 404 `NOT_FOUND`;
  - 405 and 415;
  - a module conflict exception → 409 with its code;
  - anything else → 500 `INTERNAL_ERROR` with a generic message, and the stack trace logged only.

  Also set `spring.mvc.throw-exception-if-no-handler-found` (or the Boot 3.5 equivalent) so unmapped paths reach the handler.
- [X] T041 [US3] Implement `backend/src/main/java/vn/edu/hust/dmhust/platform/web/PageRequestResolver.java` and `PageResponse.java`:
  - `page` ≥ 0, default 0; `size` 1–100, default 20;
  - an endpoint-declared sort whitelist;
  - the unique-id tie-breaker appended last;
  - response fields `items`, `page`, `size`, `totalElements`, `totalPages`.
- [X] T042 [US3] Implement `backend/src/main/java/vn/edu/hust/dmhust/platform/web/OpenApiConfig.java`: springdoc enabled only when `dms.docs.public=true`; the envelope schemas documented with the agreed field descriptions.

> **Implementation notes (US3)**
>
> - Before T039–T042, RoutingConventionTest, NoBuiltInLoginIT and the empty-`paths` check already passed (US8 had built the security chain; production has no controller). The envelope, status, pagination, 404 and schema tests failed as expected.
> - Controllers return `ApiResponse` or `ApiErrorResponse` explicitly; nothing wraps bodies automatically. Added beside the listed files: `ConflictException` (409 with the module's code), `InvalidRequestException` (400 with details), `PageQuery` and `@Sortable` (the endpoint's sort whitelist and tie-breaker), and `PlatformWebConfig` (registers the resolver).
> - T040: Spring MVC's own exceptions keep their standard status and headers (for example `Allow` on 405), and only the body is replaced. Spring 6.2 raises `NoResourceFoundException` for an unmapped path, so the deprecated `spring.mvc.throw-exception-if-no-handler-found` is not needed. A 422 from anywhere becomes 400 `VALIDATION_FAILED`. An `AccessDeniedException` thrown by a handler gives 401 for an anonymous caller and 403 otherwise.
> - T040 `[ENG]`: a status outside the contract table (for example 406) uses its standard name as `error.code` and its reason phrase as message. The contract does not define these codes, so this rule needs confirmation if the frontend relies on them.
> - T041: the direction is required (`field,asc` or `field,desc`, as the contract states); a bare `field` gives 400. An empty `page` or `size` counts as omitted.
> - T042: the envelope schemas are added to `components` by an `OpenApiCustomizer`, so they are documented while no operation exists. OpenApiContentIT checks that they survive springdoc's removal of unreferenced schemas.
> - T037 — **open point for review, spec not edited**: AC-S1-F01-003-05 says an unauthenticated call with any method gets 401. An unsafe method without a CSRF token gets 403 `CSRF_INVALID` instead, as AC-S1-F01-008-06 allows and S1-F02 requires for its own login. The test asserts 401 for safe methods, 403 `CSRF_INVALID` for unsafe methods without a token, and 401 for unsafe methods with a valid token. The wording of AC-003-05 should say "401, or 403 `CSRF_INVALID` for an unsafe method without a token".
> - Test fixtures: the CSRF probe controller moved from a nested class in CorsCsrfBaselineTest to `vn.edu.hust.probe`. Applications started by `AppRunner` have no test-type filter, so a nested `@RestController` in a scanned test package would have been served by them.

---

## Phase 8: User Story 2 — Module boundaries are enforced (P2)

**Goal**: The architecture rules fail the build on any boundary violation and are proven non-vacuous (US-S1-F01-002).

**Independent test**: The rule suite against production classes and against a deliberately violating fixture package.

### Tests

- [X] T043 [P] [US2] Create the violating fixtures in `backend/src/test/java/vn/edu/hust/dmhust/archfixture/` (test sources only; package names mimic modules):
  - `modules/alpha/application/UsesBetaInternal.java`, importing `modules.beta.infrastructure`;
  - `platform/UsesModule.java`, importing a module class;
  - a cycle: `modules/gamma/api` ↔ `modules/delta/api`;
  - `modules/alpha/domain/SpringInDomain.java`, using a Spring annotation;
  - `modules/alpha/infrastructure/web/LeaksEntity.java`, returning an `@Entity`.
- [X] T044 [US2] Write `backend/src/test/java/vn/edu/hust/dmhust/architecture/ArchitectureRulesTest.java`. Each rule has two methods:
  - one checking the production packages, with `allowEmptyShould(true)`;
  - one asserting the rule **fails** on the matching fixture.

  The rules (research R7):
  - modules only through `..api..` [AC-S1-F01-002-01];
  - `platform` never imports `..modules..` [AC-S1-F01-002-02];
  - module slices free of cycles, with the failure naming the cycle [AC-S1-F01-002-03];
  - `..domain..` free of `org.springframework..`, `jakarta.persistence..`, `jakarta.servlet..` and `org.hibernate..` [AC-S1-F01-002-04];
  - `..infrastructure.web..` public methods never take or return `@Entity` types [AC-S1-F01-002-05].

### Implementation

- [X] T045 [US2] Exclude `vn.edu.hust.dmhust.archfixture` from the production rule scans with an `ImportOption` in `ArchitectureRulesTest.java`, and document in `backend/src/test/java/vn/edu/hust/dmhust/archfixture/package-info.java` that these classes are deliberately wrong and test-only.

> **Implementation notes (US2)**
>
> - T043/T045 — **location changed**: the fixtures live in `vn.edu.hust.archfixture`, not `vn.edu.hust.dmhust.archfixture`. Inside the application package, the fixture's `@Component` and `@Entity` would be picked up by component and entity scanning in every context started by `AppRunner`, and `ddl-auto: validate` would fail on the entity's missing table (the same problem as the HTTP fixtures in US9). The production scan uses `DO_NOT_INCLUDE_TESTS` plus an `ImportOption` excluding `/vn/edu/hust/archfixture/`, and a test checks that no fixture or test class reaches it. `package-info.java` marks the classes as deliberately wrong.
> - T043: besides the violations, the fixtures contain allowed counterparts (`UsesBetaApi`, `PureDomain`, a private helper and a view-returning method in `LeaksEntity`). The failing tests assert that only the violating classes are reported.
> - T044: the rules are functions of a root package, so the production and fixture tests run the same rule. The entity rule also catches an entity inside a generic type (`List<AlphaEntity>`). The cycle report must name both slices (`module gamma`, `module delta`).
> - T044: all 11 tests passed on their first run, so the production half was checked by mutation. Six temporary classes were added under `src/main` (a domain class with `@Component`, a web method returning an entity, an x↔y api cycle, an api using another module's internals, and a platform class using a module). All five production rules failed. The classes were then removed.

---

## Phase 9: User Story 6 — Single business calendar (P3)

**Goal**: One UTC `Clock` and one business timezone for every business date (US-S1-F01-006).

**Independent test**: A unit test with a fixed clock.

- [X] T046 [P] [US6] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/time/BusinessCalendarTest.java`:
  - with `Clock.fixed(2026-12-31T17:30Z)` and no zone set, `today()` is 2027-01-01;
  - with zone `UTC`, it is 2026-12-31;
  - an invalid zone id fails at construction.

  Tags: AC-S1-F01-006-01.
- [X] T047 [US6] Implement `backend/src/main/java/vn/edu/hust/dmhust/platform/time/TimeConfig.java` (a `Clock` bean, `Clock.systemUTC()`) and `BusinessCalendar.java`: `today()` returns `LocalDate.now(clock.withZone(zone))`, with the zone from `dms.business-timezone`, validated at startup.

> **Implementation notes (US6)**
>
> - The test and the implementation were written together, so the test was checked by mutation: with `today()` changed to `LocalDate.now(clock)`, which ignores the business zone, two of the five tests failed. The change was then reverted.
> - Besides `today()`, `BusinessCalendar` has `dateOf(Instant)`, so stored UTC instants are read back in the same zone (the "reading" half of AC-S1-F01-006-01), and `zone()`.
> - A blank `DMS_BUSINESS_TIMEZONE` fails startup like an invalid one, with a message saying to unset it to get the default. The message names the variable and the rejected zone ID; a zone ID is not a secret.
> - Nothing yet prevents business code from calling `LocalDate.now()` directly. An ArchUnit rule for that can be added when the first module exists; it is not in this task list.

---

## Phase 10: User Story 5 — Audit trail (P3)

**Goal**: An atomic audit for successes, a surviving REJECTED row after rollback, and explicit non-account actors (US-S1-F01-005).

**Independent test**: A test-only audited operation that commits, and one that is rejected and rolled back.

### Tests

- [X] T048 [P] [US5] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/audit/AuditIT.java`, using a test-only audited fixture service:
  - a success writes exactly one `audit_event` with actor, `occurred_at`, target, `old_values` and `new_values`, in the same transaction; a forced rollback after the audit call leaves zero rows [AC-S1-F01-005-01; BR-RM-38, BR-RT-10, BR-AUTH-40, BR-AUTH-47, BR-AUTH-96];
  - a declared rejection rolls the business change back and still leaves one REJECTED row with a `reason`; the pool shows no second connection held during the rollback [AC-S1-F01-005-02; BR-RT-10, BR-AUTH-86];
  - actor types SYSTEM, SEED and BOOTSTRAP store a null `actor_account_id`; USER requires it; a direct insert that breaks the CHECK fails [AC-S1-F01-005-03].
- [X] T049 [P] [US5] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/audit/AuditSchemaIT.java`: the `audit_event` columns, types and lengths match data-model.md, including the two indexes and the two CHECKs.

### Implementation

- [X] T050 [US5] Create the changeset `platform-001-audit-event` in `backend/src/main/resources/db/changelog/platform/001-audit-event.xml`:
  - `id` uuid PK;
  - `occurred_at` timestamptz NOT NULL;
  - `actor_type` varchar(20) NOT NULL, "CHECK IN ('USER','SYSTEM','SEED','BOOTSTRAP')";
  - `actor_account_id` uuid with no FK, and "CHECK `(actor_type = 'USER') = (actor_account_id IS NOT NULL)`";
  - `event_type` varchar(100) NOT NULL; `target_type` varchar(50) NOT NULL; `target_id` varchar(100) NOT NULL;
  - `outcome` varchar(20) NOT NULL, "CHECK IN ('SUCCESS','REJECTED')";
  - `reason` text; `old_values` jsonb; `new_values` jsonb;
  - indexes (`target_type`, `target_id`, `occurred_at`) and (`actor_account_id`, `occurred_at`).

  Include it in `db.changelog-master.xml`.
- [X] T051 [US5] Implement `AuditEntry.java`, `ActorType.java`, `AuditEventEntity.java` (no setters after creation) and `AuditRecorder.java` (`record(AuditEntry)` with `Propagation.MANDATORY`) in `backend/src/main/java/vn/edu/hust/dmhust/platform/audit/`.
- [X] T052 [US5] Implement `backend/src/main/java/vn/edu/hust/dmhust/platform/audit/AuditedOperations.java`: run the operation in a `TransactionTemplate`; on a declared rejection, let it roll back, then write the REJECTED row in a **new** `TransactionTemplate` **after** the rollback, then rethrow. Never nest (research R9, FND-39).

> **Implementation notes (US5)**
>
> - T048 runs with a pool of **one** connection. Writing the REJECTED row while the rejected transaction still held its connection would therefore block and fail. The test also records the pool's active connections at the moment the platform decides on the REJECTED row, and requires zero. Checked by mutation: with the REJECTED row written through `REQUIRES_NEW` inside the failing transaction, the test failed (one active connection, then a 2 s connection timeout). The change was then reverted.
> - T048: `AuditRecorder.record` outside a transaction throws `IllegalTransactionStateException` (`MANDATORY`). `AuditedOperations.run` inside an existing transaction is refused, because the REJECTED row could then only be written nested. A failure that is not a declared rejection leaves no row. If the REJECTED insert itself fails, the error is logged and attached as suppressed, and the original exception is rethrown.
> - T049 checks **three** CHECK constraints, not the two the task names: data-model.md defines three (actor type values, the actor/account rule, outcome values), and so does T050. They are named `ck_audit_event_actor_type`, `ck_audit_event_actor_account` and `ck_audit_event_outcome`.
> - T050 `[ENG]`, still awaiting confirmation: the lengths of `event_type` (100), `target_type` (50) and `target_id` (100) are the values in data-model.md. `AuditEntry` enforces the same limits. The master changelog already includes `platform/` with `includeAll`, so no edit was needed there.
> - T051: rows are written with `EntityManager.persist`; the entity is `@Immutable` and has no setter. There is no repository, so no update or delete path exists. `occurred_at` comes from the injected UTC `Clock`.
> - The test-only audited service is `vn.edu.hust.fixtures.AuditedFixtureService`, outside the scanned package like the other fixtures.

---

## Phase 11: User Story 4 — Soft-delete filter with explicit bypass (P3)

**Goal**: Soft-deleted rows vanish from normal queries; an explicit, scoped bypass exists; hard deletes are impossible (US-S1-F01-004).

**Independent test**: A PostgreSQL test with a test-only soft-deletable entity.

### Tests

- [X] T053 [P] [US4] Create the fixture `ArchiveItem.java` (extends `SoftDeletableEntity`, carries `@Filter(name = "softDelete")`) and `ArchiveItemRepository.java` (extends `SoftDeleteRepository`) in `backend/src/test/java/vn/edu/hust/dmhust/fixture/`. Add the `archive_item` changeset (`id`, `name`, `is_deleted` NOT NULL DEFAULT false, `deleted_at`, `deleted_by`, "CHECK `NOT is_deleted OR deleted_at IS NOT NULL`") to `backend/src/test/resources/db/changelog/test-fixtures.xml`.
- [X] T054 [P] [US4] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/persistence/softdelete/SoftDeleteIT.java`:
  - after `markDeleted`, the row is absent from a JPQL list, a derived query and `findById` [AC-S1-F01-004-01];
  - `SoftDeleteBypass.includingDeleted` returns it [AC-S1-F01-004-02];
  - when the bypassed supplier throws, the next query in the session filters again [AC-S1-F01-004-02].
- [X] T055 [US4] Add the soft-delete rules to `backend/src/test/java/vn/edu/hust/dmhust/architecture/ArchitectureRulesTest.java`, each also proven against a fixture in `archfixture`:
  - every `SoftDeletableEntity` subclass has `@Filter(name = "softDelete")`;
  - no repository of such an entity extends `CrudRepository` or `JpaRepository`, or declares `delete*`.

  Tags: AC-S1-F01-004-03.

### Implementation

- [X] T056 [US4] Implement in `backend/src/main/java/vn/edu/hust/dmhust/platform/persistence/softdelete/` (DEC §4.8, research R8):

> **Implementation notes (US4)**
>
> - T053 — **location changed**: `ArchiveItem` and `ArchiveItemRepository` are in `vn.edu.hust.fixtures`, not `vn.edu.hust.dmhust.fixture`, for the same reason as the other fixtures (US9, US2). The `archive_item` changeset is `test-fixture-002-archive-item`.
> - T054: all five tests passed on their first run, so they were checked by three mutations, each reverted afterwards:
>   - `applyToLoadByKey = false` made two tests fail (load by id);
>   - re-enabling the filter only after a success, without `finally`, made the exception test fail;
>   - a bypass that shares the caller's transaction (`REQUIRED` instead of `REQUIRES_NEW`) made the persistence-context test fail.
> - T054: because the bypass has its own session, "the next query in the session filters again" is trivially true through the public API. The test therefore also exercises the filter toggle (`withFilterDisabled`) on one shared session, so that the `finally` block is what is tested.
> - T056: following DEC §4.8, the bypass runs in its own read-only transaction (`REQUIRES_NEW`). Called inside another transaction it holds a second pooled connection until it returns. This is documented on the class; it differs from the audit rule (FND-39), which forbids nesting for writes.
> - T056: `markDeleted` refuses a second deletion, so the first `deleted_at` and `deleted_by` are kept. `SoftDeleteRepository` exposes `findById`, `existsById`, `findAll` (plain, sorted and paged), `count` and `save`.
> - T055: the repository rule finds the managed entity from the repository's generic base types. It rejects `CrudRepository` (and so `JpaRepository`) and any `delete*` or `remove*` method. The correct test fixture (`vn.edu.hust.fixtures`) is checked to pass both rules, and the violating fixtures to fail.
  - `SoftDeletableEntity.java`: `@MappedSuperclass`; `is_deleted`, `deleted_at`, `deleted_by`; `markDeleted(UUID actorId, Instant at)`; no undelete;
  - `package-info.java` carrying `@FilterDef(name = "softDelete", defaultCondition = "is_deleted = false", autoEnabled = true, applyToLoadByKey = true)`;
  - `SoftDeleteRepository.java` (extends `Repository`; only find and save methods);
  - `SoftDeleteBypass.java`: `includingDeleted(Supplier<T>)` in its own read-only transaction; disable the filter, run, and re-enable it in `finally`.

---

## Phase 12: User Story 10 — Deployable container image (P3)

**Goal**: A non-root image that starts against a database supplied through the environment (US-S1-F01-010; AC-S1-F01-010-02 deferred).

**Independent test**: Build and run the image locally next to PostgreSQL.

- [X] T057 [P] [US10] Write `backend/src/test/java/vn/edu/hust/dmhust/platform/ContainerImageIT.java`:
  - build `backend/Dockerfile` with Testcontainers `ImageFromDockerfile`;
  - run it on a shared network with a `postgres:17` container, passing only `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`;
  - assert `id -u` inside the container is not `0`, `/actuator/health/readiness` returns `{"status":"UP"}`, and `/api/anything` returns 401;
  - the build and run happen in JUnit, so the result is in the JUnit XML, not only in the CI job.

  Tags: AC-S1-F01-010-01.
- [X] T058 [P] [US10] Add job `image-smoke` to `.github/workflows/backend-ci.yml`, running after `verify` succeeds:
  - `docker build -t dms-backend:${{ github.sha }} backend`;
  - start a `postgres:17` service container, then run the image with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`;
  - assert readiness returns `{"status":"UP"}`, `/api/anything` returns 401, and `docker exec … id -u` is not `0`.

  Extend `CiWorkflowTest` (T014) to assert the job exists. Tags: AC-S1-F01-010-01.
- [X] T059 [US10] Create `backend/Dockerfile` (research R15):
  - stage 1 `eclipse-temurin:21-jdk` runs `./mvnw -B -DskipTests package` (tests run in CI);
  - stage 2 `eclipse-temurin:21-jre` copies the JAR and runs as `USER 10001:10001`;
  - `EXPOSE 8080`; no secrets; `ENTRYPOINT ["java","-jar","/app/app.jar"]`.

  Add `backend/.dockerignore` (`target/`, `.env`).

> **Implementation notes (US10)**
>
> - Local evidence only so far: `ContainerImageIT` passed on the developer machine (build plus run: about 6 minutes cold, about 70 s with cached layers). The process ran as uid 10001. The `image-smoke` shell steps were also run locally against the built image and passed. AC-S1-F01-010-01 stays unproven in CI until a real CI run (T018).
> - T058 — **deviation**: PostgreSQL is started with `docker run`, not as a `services:` container. It gets a password generated for that run (`openssl rand`, masked in the log), so the workflow commits no credential. Readiness of PostgreSQL is checked over TCP: during initialization the image runs a temporary server on the Unix socket only.
> - T059: the build stage also passes `-Dspotless.check.skip=true`. It only packages; tests and the format check run in the `verify` job. On a Windows working copy with CRLF line endings, Spotless inside the Linux build reported every file. The runtime stage copies the JAR owned by `10001:10001`. `.dockerignore` also excludes `.env.*` (except `.env.example`), logs, IDE files and `docs/`.
> - `render.yaml` is not created: hosting is deferred (BQ-14; AC-S1-F01-010-02 deferred).

---

## Phase 13: Polish and cross-cutting

- [X] T060 Run `./mvnw spotless:apply`, then `./mvnw -B verify` from a clean checkout. Record the result and the commit SHA in the PR description.
- [X] T061 Update `docs/traceability/registry.json`:
  - `code_links` (path and `Class#method` with its `TRACE:` marker), `test_links` (`Class#method` with its method-level `@Tag`s), `db_links` (`platform-001-audit-event`), and `delivery_links` (`.github/workflows/backend-ci.yml`, `backend/Dockerfile`, `backend/compose.yaml`, the profile files);
  - move an AC to `implemented` only when its tests passed in a real CI run;
  - run `python tools/traceability/traceability/trace.py --source-prefix backend/docs/ --strict validate` and `… --strict evidence --reports backend/target/surefire-reports backend/target/failsafe-reports`.
- [X] T062 Regenerate `docs/traceability/TRACEABILITY.md` with `trace.py … matrix --out docs/traceability`, and confirm that `matrix --check` passes.
- [X] T063 Correct the repository-state statements that are now true or still false:
  - `backend/docs/architecture.md` and `backend/docs/conventions/development.md`: build, tests, Compose, CI, Dockerfile;
  - `backend/README.md`: replace "Temporary placeholder".

  Never edit BA files.
- [X] T064 Run `specs/001-platform-foundation/quickstart.md` §2–§4 by hand. Record each step as PASS, BLOCKED or NOT TESTED in the PR description, together with the SC-001 elapsed time.
- [X] T065 Append an S1-F01 implementation entry (commit SHA, CI run URL, ACs moved to `implemented`) to the change log of `backend/docs/reviews/sprint1/04-design-gate.md`.

> **Implementation notes (Polish)**
>
> - **T060**: `./mvnw -B clean verify` on a fresh `git clone` of commit `6a0180b`: 43 unit and 59 integration tests passed, BUILD SUCCESS, 170 s with cached Maven and Docker layers. The PR description draft carries this result; the user opens the PR.
> - **T061**: the registry now has 99 test links (one per method carrying an `AC-S1-F01-*` `@Tag`), 32 code links (one per method-level `TRACE:` marker), 1 db link and 7 delivery links. **No AC status was changed**: `implemented` requires a passing real CI run (T018). `trace.py validate` (non-strict, as CI runs it) passes. `--strict validate` and `--strict evidence` fail with 86 pre-existing problems, exactly as before the links were added: 83 for the specs of S1-F03 to S1-F05, which do not exist yet, and 3 SOURCE_DRIFT entries for the files awaiting a human review reference. On the local JUnit XML, `trace.py evidence` reports all 99 S1-F01 test links PASSED.
> - **T061 open point**: 21 ACs have tests but no code link, because what implements them is configuration, the CI workflow, the changelog or test-side rules (for example AC-S1-F01-002-*, 007-*, 001-02 to 001-06). Moving them to `implemented` will need either code links into those files or a contract decision that delivery or db links suffice.
> - **T062**: `TRACEABILITY.md` regenerated; `matrix --check` passes.
> - **T063 — done after the decision of 06-approval-record.md Q4b (see "Decisions after implementation")**. Originally not done: `backend/docs/architecture.md` and `backend/docs/conventions/development.md` are in the source lock and are source documents of several ACs, so they were not edited. Statements now outdated:
>   - architecture.md §HTTP and security: "The temporary denial responses use Spring Security's HTTP status behavior" (401/403 now use the agreed envelope); "CSRF remains enabled while browser credential transport is undecided. No permissive CORS policy is installed" (the SD-05 cookie CSRF and the allowlist CORS are now installed).
>   - architecture.md §Operational scope: "A Java 21 Dockerfile and Render Free Blueprint support shared development hosting" (the Dockerfile exists; no Render Blueprint exists, hosting is deferred, BQ-14).
>   - development.md: "The billing timezone itself remains an open project decision" (Q-17: `DMS_BUSINESS_TIMEZONE`, default Asia/Ho_Chi_Minh); the optional hook `.githooks/pre-commit` does not exist; "Use the PR template" (no PR template exists).
>
>   `backend/README.md` no longer says "Temporary placeholder" (rewritten in T027).
> - **T064**, run by hand on a fresh clone of `6a0180b`:
>   - Adaptation 1: a PostgreSQL installed natively on this machine holds port 5432, so Compose ran with a local override mapping `127.0.0.1:55432` (`ports: !override`); `DB_URL` used that port. `compose.yaml` itself was not changed.
>   - Adaptation 2 (§3): the image ran on the Compose network instead of `--network host`, which behaves differently on Docker Desktop for Windows.
>   - §1: `verify` PASS (T060); `--strict validate` and `--strict evidence` FAIL on the pre-existing problems above.
>   - §2 steps 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11 and 12: PASS. Repeating steps 1–4 from a removed volume: PASS (one changeset applied, UP after 12 s).
>   - **SC-001: 37 s** from `git clone` to readiness UP. Maven dependencies and Docker images were already cached, so this is not a cold-machine time.
>   - §3: PASS (readiness UP, `/api/anything` 401, uid 10001).
>   - §4: NOT TESTED (needs a pull request and real CI runs).
> - **T064 findings**:
>   - Step 11: readiness took **31 s** to answer 503 after the database stopped: Hikari's default `connection-timeout` is 30 s. This confirms the US8 note; bounding it in production is a deployment decision (BQ-14).
>   - Step 12: no log line contained the wrong password, but PostgreSQL's own error message names the database user (`password authentication failed for user "…"`), and it is logged. `contracts/configuration.md` classifies `DB_USERNAME` as a secret, so a failed start reveals it. SecretLeakIT does not cover a failed start. Needs a decision: reclassify `DB_USERNAME`, or accept the leak on failure only.
>   - Step 10: an origin outside the allowlist gets 403 with Spring's plain-text body "Invalid CORS request", not the error envelope. AC-S1-F01-008-05 (no `Access-Control-Allow-Origin`) holds.
>   - Step 8: the `SPRING_PROFILES_ACTIVE=local` line in `.env` does **not** activate the profile; the default profile was active. `.env.example` now says so; the profile must come from the shell or container environment.
> - **T065**: change-log entries added to `backend/docs/reviews/sprint1/04-design-gate.md` (not source-locked): the implementation status, with no CI run URL and no AC moved to `implemented`. A G6 re-check of `audit_event` against ERD v1 §6–§7 is also recorded, late: G6 required it before the changeset was written. No mismatch was found.

> **CI evidence (2026-11-21)**
>
> - T018: PR #3 (`test/s1-f01-ci-must-fail`, commit `a050ffe`) ran https://github.com/phucuwu/DM-HUST/actions/runs/44881074365: `verify` failed and named `CiMustFailProbeTest#deliberatelyFailingTestMustFailTheCiRun`; only the `junit-` artifact was uploaded, no `app-` artifact; `image-smoke` was skipped. The PR was closed unmerged and the branch deleted.
> - The first run on PR #2 failed on a test defect (Liquibase scope shared by two in-process instances), fixed in `4f12086`. The run on `f18ac2e`, https://github.com/phucuwu/DM-HUST/actions/runs/44882132281, succeeded: `verify`, `docker-unavailable` and `image-smoke`. Its JUnit XML (102 cases) gives all 99 S1-F01 test links PASSED.
> - All 41 non-deferred S1-F01 ACs moved to `implemented`, with the runs above as delivery links (C3 for AC-S1-F01-001-04 and 001-05). AC-S1-F01-010-02 stays `deferred`.
> - AC-S1-F01-001-06 note: on a pull request, GitHub builds a merge commit, so `github.sha` (the artifact label) is that merge commit's SHA, the commit actually built, not the branch head.

> **Decisions after implementation** (`backend/docs/reviews/sprint1/06-approval-record.md`, verbatim answers to `ask7.md`, 2026-11-21)
>
> - Q1 A: `DB_USERNAME` is not a secret. The contract, `RepositoryHygieneTest` and `SecretLeakIT` were changed (only the password is checked in logs), and the logger pins were removed. Resolves the T064 step 12 finding.
> - Q2: AC-S1-F01-003-05 reworded in the spec and the registry: 401, or 403 `CSRF_INVALID` for a state-changing request without a CSRF token. The sentence "The JSON body of this 401 is OPEN until the authentication contract" is now outdated too (SD-06 approved the envelope), but it was not part of Q2 and is left unchanged.
> - Q3: the `audit_event` lengths are confirmed; no longer `[ENG]`.
> - Q4a: review reference 211126 given for the Charter, the BA README, `01-ba-decisions.md` and Auth v0.4. The registry moved to v0.4 wherever v0.4 keeps the cited text (314 references); 59 rules are marked `retired` as v0.4 §14.1 lists them; 43 references of S1-F02 and S1-F03 stay on v0.3 until those specs are re-mapped. The source lock was rewritten with 211126.
> - Q4b A: `architecture.md` and `development.md` corrected (closes T063's content). Both are in the source lock, so `check-lock` now reports drift on them until a review reference is given.
> - Q5: C3 approved. AC-S1-F01-001-04 and 001-05 become `implemented` with the passing `CiWorkflowTest` plus a delivery link to a real failing CI run (T018 and the `docker-unavailable` job).
> - Q6 A: `trace.py` accepts a delivery or db link instead of a code link for a non-BR AC; four self-tests added. Links were added so that all 41 non-deferred S1-F01 ACs have an implementation link and a test. A dry run with all 41 set to `implemented` passed `validate` and local `evidence`; the registry keeps them `ready` until CI evidence exists.
> - Q7: the production readiness timeout is a deployment task (BQ-14).
> - Q8: the seven engineering rules are confirmed, including the late G6 entry. Rule 6 (an ArchUnit ban on `LocalDate.now()` in business code) is to be added with the first business module.
> - Q9: FND-28 and FND-29 reviewed and confirmed by the PO; closed in the design gate.
> - T018: the throwaway branch `test/s1-f01-ci-must-fail` (this branch plus one commit adding `CiMustFailProbeTest`) is pushed. Opening a pull request from it, recording the run URL and closing it unmerged is the user's step.
> - Incident: while these decisions were applied, another session switched the shared working tree to `docs/s1-f03-spec`, so four commits first landed there. They were re-applied here: the registry changes were regenerated, not merged. `docs/s1-f03-spec` still contains the first copies.

---

## Dependencies and execution order

- **T001** gates everything.
- **Phase 1** (T002–T006), then **Phase 2** (T007–T011), which blocks every story.
- **P1 stories, in order:** US1 (CI), then US7 (migrations), US9 (configuration) and US8 (health and docs).
  - US8 needs T009 and T010.
  - US9's leak test (T024) uses the shared fixtures created in Phase 2 (T012).
- **P2:** US3 needs US8's security classes (T031, T032) for the 401 and 403 envelopes. US2 is independent after Phase 2.
- **P3:** US6 is independent. US5 needs T011 and the `Clock` from US6 (T047). US4 is independent. US10 needs US1's workflow (T016).
- **Phase 13** comes after all the stories.

## Parallel opportunities

- Phase 1: T005 and T006.
- Every story's test tasks are [P] with each other: T013–T015; T019–T020; T022–T024 and T025; T028–T030; T033–T038; T046, T048–T049; T053–T054.
- After Phase 2, US2, US6 and US4 can proceed in parallel with the P1 chain.

### Parallel example: User Story 3

```text
Task: "T033 RoutingConventionTest in backend/src/test/java/vn/edu/hust/dmhust/platform/web/RoutingConventionTest.java"
Task: "T034 EnvelopeIT in backend/src/test/java/vn/edu/hust/dmhust/platform/web/EnvelopeIT.java"
Task: "T035 StatusMappingIT in backend/src/test/java/vn/edu/hust/dmhust/platform/web/StatusMappingIT.java"
Task: "T036 PaginationIT in backend/src/test/java/vn/edu/hust/dmhust/platform/web/PaginationIT.java"
Task: "T037 NoBuiltInLoginIT in backend/src/test/java/vn/edu/hust/dmhust/platform/security/NoBuiltInLoginIT.java"
Task: "T038 OpenApiContentIT in backend/src/test/java/vn/edu/hust/dmhust/platform/web/OpenApiContentIT.java"
```

## Implementation strategy

1. **MVP** (unblocks S1-F02):
   - T001, then Phase 1 and Phase 2;
   - US1 (CI), US7 (migrations), US9 (configuration), US8 (security baseline).

   Stop and validate with quickstart §2 steps 1–12.
2. **Next:** US3 (envelope and error mapping, which S1-F02 needs for its error codes), US2 (architecture rules), US6 and US5 (calendar and audit, which S1-F02 needs for its audit events).
3. **Then:** US4 (soft delete, first used by S1-F04) and US10 (image).
4. **Finally:** Phase 13.

## Notes

- Never skip, disable or weaken a test or a security setting to make CI pass. Never commit `.env`. Never claim a deployment (AC-S1-F01-010-02 stays `deferred`).
- Commit after each task or logical group, with a Conventional Commit subject that cites the AC IDs.
