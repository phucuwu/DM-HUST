# Configuration reference

Feature: S3-F21 (WBS 3.03) · Status: draft

Every setting the DMS reads from the environment (or from `backend/.env` locally; never committed). A secret is never written here, in an example file or in a log; its default is always empty. `backend/src/test/java/vn/edu/hust/dmhust/docs/ConfigurationReferenceTest.java` fails when the code or `.env.example` names a variable that this table does not list, when the table lists one nothing reads, or when a secret row shows a default (AC-S3-F21-007-01).

Startup stops with a message naming a missing or invalid required setting, never its value ([`backend/README.md`](../../backend/README.md#run-locally)).

## Backend variables

| Variable | Purpose | Required | Default | Secret |
| --- | --- | --- | --- | --- |
| `DB_URL` | JDBC URL of the PostgreSQL database | yes, unless `DATABASE_URL` is set | — | no |
| `DB_USERNAME` | Database user | yes, unless `DATABASE_URL` is set | — | no |
| `DB_PASSWORD` | Database password | yes, unless `DATABASE_URL` is set | — | yes |
| `DATABASE_URL` | Heroku-style `postgres://user:password@host/db`; the service derives the JDBC settings and requires TLS. `DB_*` win when set | no | — | yes |
| `POSTGRES_DB` | Database name for the local `docker compose` database only | local only | — | no |
| `POSTGRES_USER` | User of the local `docker compose` database only | local only | — | no |
| `POSTGRES_PASSWORD` | Password of the local `docker compose` database only | local only | — | yes |
| `DMS_JWT_SIGNING_KEY` | Base64 key (at least 256 bits) that signs access tokens | yes | — | yes |
| `DMS_JWT_PREVIOUS_SIGNING_KEY` | Previous key, still accepted during a key rotation | no | — | yes |
| `DMS_RATE_LIMIT_KEY` | Base64 256-bit HMAC key for the shared rate limiter; rotating it restarts every counter | yes | — | yes |
| `DMS_BUSINESS_TIMEZONE` | Timezone of business dates | no | `Asia/Ho_Chi_Minh` | no |
| `DMS_CORS_ALLOWED_ORIGINS` | Comma-separated origins allowed to call the API with cookies | yes outside `local` | `http://localhost:5173` under `local`, empty otherwise | no |
| `DMS_COOKIE_SECURE` | Mark session cookies `Secure` | no | `true` (`false` under `local`) | no |
| `DMS_COOKIE_DOMAIN` | Cookie domain, when the frontend and API share a parent domain | no | empty | no |
| `DMS_FRONTEND_BASE_URL` | Public origin of the frontend, used in recovery links and the Google redirect | yes for recovery and Google | empty | no |
| `DMS_TRUSTED_PROXIES` | Proxy addresses whose `X-Forwarded-For` is trusted when the registration rate limit identifies the client | no | empty | no |
| `DMS_REGISTRATION_RATE_LIMIT` | Registrations accepted per address per window | no | `10` | no |
| `DMS_REGISTRATION_RATE_WINDOW` | Length of that window (ISO-8601 duration) | no | `PT1H` | no |
| `DMS_MAIL_HOST` | SMTP host for credential and notice email (STARTTLS) | for email | empty | no |
| `DMS_MAIL_PORT` | SMTP port | no | `587` | no |
| `DMS_MAIL_USERNAME` | SMTP user | for email | empty | no |
| `DMS_MAIL_PASSWORD` | SMTP password (for Gmail, an app password) | for email | — | yes |
| `DMS_MAIL_FROM` | Sender address | for email | empty | no |
| `DMS_GOOGLE_CLIENT_ID` | Google OAuth client; empty turns Google linking and sign-in off (`409 GOOGLE_NOT_CONFIGURED`) | no | empty | no |
| `DMS_GOOGLE_CLIENT_SECRET` | Google OAuth client secret; required when the client id is set | with the client id | — | yes |
| `DMS_GOOGLE_REDIRECT_URI` | Callback URL registered with Google, ending in `/api/auth/google/callback` | with the client id | empty | no |
| `DMS_GOOGLE_AUTHORIZATION_URI` | Google endpoint override, for tests only | no | Google's | no |
| `DMS_GOOGLE_TOKEN_URI` | Google endpoint override, for tests only | no | Google's | no |
| `DMS_GOOGLE_JWKS_URI` | Google endpoint override, for tests only | no | Google's | no |
| `DMS_BOOTSTRAP_ADMIN_EMAIL` | Email of the first System Administrator, created once on an empty database | first start | — | no |
| `DMS_BOOTSTRAP_ADMIN_FULL_NAME` | Name of that administrator | first start | — | no |
| `DMS_BOOTSTRAP_ADMIN_PASSWORD` | Initial password (8 to 64 characters); must be changed at first sign-in | first start | — | yes |
| `DMS_SEED_HOUSING_MANAGER_EMAIL`, `DMS_SEED_HOUSING_MANAGER_FULL_NAME` | Development seed account (`local`, `shared-dev` only) | no | — | no |
| `DMS_SEED_HOUSING_MANAGER_PASSWORD` | Its password | no | — | yes |
| `DMS_SEED_ACCOMMODATION_STAFF_EMAIL`, `DMS_SEED_ACCOMMODATION_STAFF_FULL_NAME` | Development seed account (`local`, `shared-dev` only) | no | — | no |
| `DMS_SEED_ACCOMMODATION_STAFF_PASSWORD` | Its password | no | — | yes |
| `DMS_SHUTDOWN_TIMEOUT` | Graceful shutdown limit | no | `30s` | no |
| `DMS_DB_POOL_MAX_SIZE` | Connection pool size | no | `10` | no |
| `DMS_DB_POOL_MIN_IDLE` | Idle connections kept | no | `2` | no |
| `DMS_DB_CONNECTION_TIMEOUT_MS` | Wait for a pooled connection | no | `5000` | no |
| `DMS_DB_VALIDATION_TIMEOUT_MS` | Connection validation limit | no | `3000` | no |
| `DMS_DB_IDLE_TIMEOUT_MS` | Idle connection lifetime | no | `600000` | no |
| `DMS_DB_MAX_LIFETIME_MS` | Connection lifetime | no | `1800000` | no |
| `DMS_DB_LEAK_DETECTION_THRESHOLD_MS` | Log a connection held longer than this | no | `60000` | no |
| `DMS_DB_CONNECT_TIMEOUT_S` | JDBC connect timeout | no | `5` | no |
| `DMS_DB_SOCKET_TIMEOUT_S` | JDBC socket timeout | no | `30` | no |
| `DMS_DB_PG_OPTIONS` | Session options; keep both limits when overriding | no | `-c statement_timeout=30000 -c lock_timeout=5000` | no |

## Spring properties set through the environment

Spring Boot binds any property from an environment variable (`dms.docs.public` from `DMS_DOCS_PUBLIC`, and so on). These are the ones operators set:

| Property (environment variable) | Purpose | Default |
| --- | --- | --- |
| `dms.docs.public` (`DMS_DOCS_PUBLIC`) | Serve `/v3/api-docs` and Swagger UI. On under `local` and `shared-dev`; on in staging, off in production (S3-F21 decision D-07) | `false` |
| `dms.password.max-concurrent-hashes` (`DMS_PASSWORD_MAX_CONCURRENT_HASHES`) | Password hashes that run at once; further sign-ins wait their turn. Each hash takes 19 MiB of heap and one processor. `0` means the default | one per processor, but no more than fit in a sixteenth of the Java heap, and at least one. Examples: 1 on a 512 MB dyno, 3 with a 1 GB heap, 8 with 8 processors and a 4 GB heap |
| `dms.finance.*.enabled` (`DMS_FINANCE_…_ENABLED`) | One switch per S2-F15 Finance route group. The names are in the API reference (`x-dms-opt-in`) and in [`backend/README.md`](../../backend/README.md#finance-http-routes). The S2-F16 payment routes have no switch | `true` in `application.yml`; off in code when unset |
| `management.server.port` (`MANAGEMENT_SERVER_PORT`) | Separate internal listener for `/actuator/prometheus` | unset (metrics off) |
| `management.server.address` (`MANAGEMENT_SERVER_ADDRESS`) | Address of that listener | `127.0.0.1` |
| `spring.profiles.active` (`SPRING_PROFILES_ACTIVE`) | `local`, `shared-dev` or none (production) | none |

## Frontend variables

| Variable | Purpose | Default |
| --- | --- | --- |
| `VITE_USE_MOCKS` | `true` serves the MSW mock API in development; never on in a production build | `false` |
