# Backend

HUST Dormitory Management System backend: one Spring Boot 4 modular monolith on Java 21, with PostgreSQL and Liquibase. Architecture and rules: [`docs/architecture.md`](docs/architecture.md) and the project constitution (`.specify/memory/constitution.md`).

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

   To be able to sign in, also fill in `DMS_BOOTSTRAP_ADMIN_EMAIL`, `DMS_BOOTSTRAP_ADMIN_FULL_NAME` and `DMS_BOOTSTRAP_ADMIN_PASSWORD` (8 to 64 characters, not a common password). On a fresh database the first start creates that System Administrator, who must change the password at first sign-in. Without them the log says `Bootstrap skipped: DMS_BOOTSTRAP_ADMIN_EMAIL is not set.` and only self-registered students can sign in.

2. Start PostgreSQL. It listens on `127.0.0.1:5432` only.

   ```sh
   docker compose up -d
   ```

   If this fails with `ports are not available` or `bind: ... forbidden`, another PostgreSQL already uses 5432. Set `POSTGRES_PORT=5433` in `.env`, change `DB_URL` to `jdbc:postgresql://127.0.0.1:5433/dms`, and run the command again.

3. Start the service with the `local` profile. On first start the migrations create the schema.

   ```sh
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
   ```

4. Check readiness.

   ```sh
   curl -s http://localhost:8080/actuator/health/readiness
   # {"status":"UP"}
   ```

   `spring-boot:run` starts the service as a separate Java process. If the shell that ran `./mvnw` is killed (for example a background job stopped by a tool), that Java process keeps running and holds port 8080 (seen on Windows); stop the process listening on 8080.

The service reads its settings only from the environment or `backend/.env`. A missing or wrong secret stops startup with a message naming the variable, never its value.

For Heroku Postgres, the application also accepts Heroku's `DATABASE_URL` and derives the JDBC connection and credentials at startup, requiring TLS. Explicit `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` settings take precedence, so leave them unset when using Heroku's managed URL. Set `DMS_JWT_SIGNING_KEY` and, for a fresh database, the `DMS_BOOTSTRAP_ADMIN_*` settings described in `.env.example`. Start one web dyno initially so Liquibase can initialize the database.

## Build and test

```sh
./mvnw verify
```

This runs the format check (Spotless), unit tests (`*Test`), PostgreSQL integration tests (`*IT`), and static analysis (SpotBugs, configured with `backend/spotbugs-exclude.xml`). A run that finds no tests fails, and so does a run where Docker is unavailable. Run `./mvnw spotless:apply` to fix formatting.

Locally, `verify` also runs `ContainerImageIT`. It builds the deployed image from the root `Dockerfile` with the `docker` CLI (backend, built frontend and proxy; first build about a minute or more, cached after that, kept as `dms-image-it:local`) and checks it the same way CI does. CI runs that test in a separate job against the image it already built, so the CI main job is `./mvnw verify -Dit.test='*IT,!ContainerImageIT'`. Faster commands for one test class are in [`AGENTS.md`](AGENTS.md).

In CI (`.github/workflows/backend-ci.yml`), `image-smoke` builds and scans the root image with Trivy, then runs `ContainerImageIT` against it. The `backend-verify` check runs Maven verification, validates and lints `backend/target/openapi.json` with `@redocly/cli` (`--extends=minimal`, failing if missing), and scans backend dependencies for fixable `HIGH`/`CRITICAL` CVEs with Trivy. It combines its local JUnit reports with the smoke test report from the preceding job for strict traceability, then packages the application JAR on the runner. CI publishes no downloadable run artifacts.

`OpenApiContentIT` exports the live schema during integration verification. Housing and occupancy contract tests complement the existing identity and student checks. SpotBugs baseline exclusions name the existing classes and, for mutable references, individual fields; new findings require a fix or a documented review. See the [issue 15 vulnerability review](docs/security/issue-15-vulnerability-review.md) for the Spring MVC findings addressed by the Boot 4 migration. No CVE exceptions are enabled.

## Database migrations

See [`src/main/resources/db/changelog/README.md`](src/main/resources/db/changelog/README.md).

## Operations and runtime

### Request correlation and logs

Responses echo `X-Request-Id` and `X-Trace-Id`. Incoming IDs may contain ASCII letters, digits, dots, underscores and hyphens, up to 64 characters after trimming. Missing or invalid IDs receive UUIDs. The same IDs appear as `requestId` and `traceId` in log MDC and remain stable across async and error redispatches. The filter does not log request bodies, cookies, authorization headers or rejected ID values.

The `local` profile uses readable console logs. All other profiles use ECS JSON console logs with correlation fields.

### Prometheus metrics

Prometheus metrics are disabled when `management.server.port` is unset. Port `8080` serves only the readiness and liveness probes (and OpenAPI docs when `dms.docs.public=true`) and denies `/actuator/prometheus`.

To expose `/actuator/prometheus` on a separate internal listener, set `MANAGEMENT_SERVER_PORT` to a port other than `8080` (for example `9090`). The management listener binds to `127.0.0.1` by default (`MANAGEMENT_SERVER_ADDRESS`) and allows only `GET` and `HEAD` requests to `/actuator/health`, `/actuator/health/readiness`, `/actuator/health/liveness`, and `/actuator/prometheus`.

With a separate management listener, actuator health probes also move to that listener. Point deployment probes there. For a collector outside the container, explicitly bind `MANAGEMENT_SERVER_ADDRESS` to the internal container interface and restrict access with the deployment network policy. The image exposes only port `8080`; publish the management port only on an internal network.

### Graceful shutdown and database timeouts

`server.shutdown` is set to `graceful` with `DMS_SHUTDOWN_TIMEOUT` defaulting to `30s`.

HikariCP and PostgreSQL JDBC timeouts use explicit bounds in `application.yml`:

- `DMS_DB_POOL_MAX_SIZE` (default `10`) and `DMS_DB_POOL_MIN_IDLE` (default `2`)
- `DMS_DB_CONNECTION_TIMEOUT_MS` (default `5000`) and `DMS_DB_VALIDATION_TIMEOUT_MS` (default `3000`)
- `DMS_DB_IDLE_TIMEOUT_MS` (default `600000`) and `DMS_DB_MAX_LIFETIME_MS` (default `1800000`)
- `DMS_DB_LEAK_DETECTION_THRESHOLD_MS` (default `60000`)
- `DMS_DB_CONNECT_TIMEOUT_S` (default `5`), `DMS_DB_SOCKET_TIMEOUT_S` (default `30`), and `DMS_DB_PG_OPTIONS` (default `-c statement_timeout=30000 -c lock_timeout=5000`; keep both settings when overriding it; see the next section)

### Lock contention, timeouts and retries

One policy for every module (Sprint 2 decision L-12, `docs/reviews/sprint2/02-approval-record-s2-f14.md` on branch `docs/s2-f05-spec`; values from Q28 of 2.06, `specs/015-s2-metering-billing/engineering-resolutions.md` on branch `feat/s2-metering-billing`):

- Every connection runs with `lock_timeout=5000` and `statement_timeout=30000` (`DMS_DB_PG_OPTIONS`). A module that needs a shorter limit for one command sets it with `SET LOCAL` inside that transaction; it never raises the limits.
- Lock timeout (SQLSTATE `55P03`), deadlock (`40P01`) and serialization failure (`40001`) surface as Spring's `PessimisticLockingFailureException` family. For `JdbcTemplate`, this depends on `src/main/resources/sql-error-codes.xml`: since Spring 6 the SQL-state translation applies only when that file is at the classpath root. Without it, a lock timeout arrives as `UncategorizedSQLException`. `SqlErrorTranslationTest` checks this. An idempotent command that starts its own transaction may run through `platform.persistence.ContentionRetry`: at most two retries after a complete rollback, 100 ms and then 300 ms later. Each retry re-reads and re-authorizes. Never retry inside a caller-owned transaction, a non-idempotent command, or any other error.
- When the retries are exhausted, or the command does not retry, the web layer answers `409` with the single code `CONCURRENT_RETRY` (`GlobalExceptionHandler`). Nothing was written. The response never claims success.
- Concurrency tests that hold a lock on purpose release it well within the lock timeout: they detect the waiting transaction (for example through `pg_stat_activity`) instead of sleeping, and they never raise `lock_timeout` to pass.

### Shared rate limiting

`platform.ratelimit.RateLimiter` limits attempts per policy and key across every instance (S2-PLAT-RL; `specs/012-s2-account-administration/`, slice S3). Counted events live in `rate_limit_event`; a PostgreSQL advisory lock serializes each (policy, key) for the caller's transaction, and expired events of a key are deleted while deciding.

- `DMS_RATE_LIMIT_KEY`: Base64 of a random 256-bit key. Keys are HMAC-SHA-256 digests with it; no raw email, address or token is stored or logged. Rotating it restarts every counter.
- Required at startup with the web application since slice S5 (account recovery, 09 L-3); a value that is set but invalid also stops startup. The deployment notes in `docs/deployment.technical.md` are a locked source: an authorized person adds the variable there and re-locks it.
- A store failure, including a lock wait beyond `lock_timeout`, denies the attempt and leaves the caller's transaction usable; the log names the policy and SQL state only.

### Credential email

Temporary passwords (administrator reset; later staff creation and replacement) are emailed over SMTP with STARTTLS after the issuing transaction commits (`specs/012-s2-account-administration/`, slice S4).

- `DMS_MAIL_HOST`, `DMS_MAIL_PORT` (default `587`), `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD`, `DMS_MAIL_FROM`. The team reuses the SMTP provider of its Supabase project (09 L-1).
- A failed or unconfigured delivery never undoes the change: it is logged with the account id and error type only, and audited as `CREDENTIAL_MAIL_FAILED` without the password or the address. The owner recovers through account recovery.

### Google linking and sign-in

A signed-in owner links one personal Google identity; it can then sign in with Google under the eligibility rules of password sign-in (slice S10). The identity is the ID token's issuer and subject, never the email, and Google never creates an account.

- `DMS_GOOGLE_CLIENT_ID`, `DMS_GOOGLE_CLIENT_SECRET`, `DMS_GOOGLE_REDIRECT_URI` (for example `https://dms.example.edu/api/auth/google/callback`). Without a client id the feature is off and its start endpoints answer 409 `GOOGLE_NOT_CONFIGURED`. A client id without the other two stops startup. Setting up the Google client: `huong-dan-google-oauth-s2-f12.md` at the repository root.
- The endpoints default to Google's. `DMS_GOOGLE_AUTHORIZATION_URI`, `DMS_GOOGLE_TOKEN_URI` and `DMS_GOOGLE_JWKS_URI` exist for tests, which run a local identity provider; production leaves them unset.
- The callback redirects to `${DMS_FRONTEND_BASE_URL}/google/result?outcome=…`, without the code or the state.

### Account recovery links

Forgot password and temporary-password replacement email single-use links valid for one hour (slice S5): `${DMS_FRONTEND_BASE_URL}/reset-password?token=…` and `${DMS_FRONTEND_BASE_URL}/temporary-password/confirm?token=…`. Set `DMS_FRONTEND_BASE_URL` to the public frontend origin, for example `https://dms.example.edu`. Only the SHA-256 of a link secret is stored (`account_action_link`).

### Financial clearance jobs

After a checkout, two jobs keep the stay's financial clearance up to date with Finance (S2-F14 S5): a poll of Finance's readiness feed every minute and a sweep of PENDING clearances every ten minutes. Each runs on one instance at a time (`SingleRunJobs`) and asks Finance's real readiness query (C-10, `ReadStayFinancialReadinessHandler`).

- `dms.accommodation.clearance.enabled` (`true` in `application.yml`, record 33; the environment variable `DMS_ACCOMMODATION_CLEARANCE_ENABLED` overrides it). Set it to `false` to stop both jobs; clearances then stay as they are until it is on again. The automated tests turn it off and call the jobs themselves.
- A question Finance refuses (C-10 v1 §2) leaves the clearance PENDING as `FINANCE_INCOMPLETE`; the feed moves on and the sweep asks again an hour later. A failed event (for example a database error) is read again at the next poll.

### Finance HTTP routes

Each Finance HTTP route group has its own opt-in property, `dms.finance.<name>.enabled`, off in code unless set to `true`. `application.yml` switches on all of them, because each has complete tests: the route security matrix, behaviour tests on PostgreSQL and its OpenAPI document (record 31, `docs/reviews/sprint2/31-approval-record-s2-f15.md`). Set a property to `false` to take its routes out of the service and its OpenAPI document. All paths are under `/api/finance`.

| Property | Routes |
| --- | --- |
| `dms.finance.billing-batch-api.enabled` | `POST /billing-batches`, `GET /billing-batches/{batchId}`, `POST /billing-batches/{batchId}/issue` |
| `dms.finance.reading-correction-api.enabled` | `POST /readings/{readingId}/corrections` |
| `dms.finance.adjustment-write-api.enabled` | `POST /invoices/{invoiceId}/adjustments` |
| `dms.finance.result-reopen-api.enabled` | `POST /billing-results/{resultId}/reopen` |
| `dms.finance.reference-api.enabled` | `POST /balance-references` |
| `dms.finance.reference-api.enabled` and `dms.finance.adjustment-read-api.enabled` | `GET /invoices`, `GET /invoices/{invoiceId}`, `GET /invoices/{invoiceId}/adjustments` |
| `dms.finance.result-read-api.enabled` | `GET /billing-results/{resultId}` and `/history` |
| `dms.finance.evidence-api.enabled` | `POST /evidence`, `GET /evidence/{evidenceId}` and `/content` |
| `dms.finance.meter-read-api.enabled` | `GET /meters`, `POST /meters`, `GET /meters/{meterId}` and `/assignments` |
| `dms.finance.assignment-api.enabled` | `POST /meters/{meterId}/assignments` |
| `dms.finance.meter-replacement-api.enabled` | `POST /meter-replacements` |
| `dms.finance.import-read-api.enabled` | `POST /meter-imports`, `GET /meter-imports/{importId}` and `/rows`, `POST /meter-imports/{importId}/accept` and `/resubmissions` |
| `dms.finance.reading-read-api.enabled` | `GET /readings`, `GET /readings/{readingId}/history` |
| `dms.finance.tariff-read-api.enabled` | `GET /utility-tariffs`, `POST /utility-tariffs`, `GET /utility-tariffs/{tariffId}` and `/history`, `POST /utility-tariffs/{tariffId}/amendments` |

The correction, adjustment and reopen writes work as follows. The first two recalculate through the `MonthlyChargeAdmission` bean. A correction whose recalculation is incomplete is refused with `409 CORRECTION_CONFLICT` and changes nothing. Contract notes: `specs/015-s2-metering-billing/contracts/http-api.md`.

### Container runtime

The deployed image comes from the root `Dockerfile`: the backend plus the built frontend behind Caddy, running as non-root user `10001`. The backend runs with `-XX:MaxRAMPercentage=70.0` (override with `DMS_JAVA_MAX_RAM_PERCENTAGE`; staging sets 50), `-Duser.timezone=UTC`, and `-XX:+ExitOnOutOfMemoryError`. Hosting and deploys: [`docs/deployment.technical.md`](docs/deployment.technical.md).

The image build also starts the backend once, without a database, and stops it after the Spring context has loaded. That run writes `/app/app.jsa`, a class data sharing archive that later boots map instead of reading and checking every class again. The image build fails if that run fails. The archive fits only the JRE and the jars it was made with, so do not replace either in a finished image. If the archive is missing, damaged or does not fit, `java` starts without it, only slower. It logs a `[cds]` warning for a damaged or unfitting archive, and nothing for a missing one. A new required setting without a default must also get a placeholder in that `Dockerfile` step.

### Staging (Heroku)

The Heroku app `dm-hust` is the staging environment (WBS 3.05, S3-F23). Every tip-of-`main` commit is released by `.github/workflows/heroku-deploy.yml`, which scans the image, writes the smoke evidence and rolls a failed release back; demo data is loaded by hand with `.github/workflows/staging-seed.yml`. The image reports its commit at `/version.json` (build argument `DMS_BUILD_SHA`). Settings, limits, cost, restore and rebuild: [`../deploy/staging/README.md`](../deploy/staging/README.md).
