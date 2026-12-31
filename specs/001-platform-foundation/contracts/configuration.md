# Contract: configuration and secrets (S1-F01)

Configuration comes only from environment variables. Locally, they are loaded from a git-ignored `backend/.env` copied from the committed placeholder file `backend/.env.example` (research.md R3, R12).

**Rules** (AC-S1-F01-009-01 to 009-04):

- A **secret** has no default anywhere in committed configuration. A missing secret stops startup with a message that names the variable, never its value.
- `.env.example` holds only empty values or `<placeholder>` values.
- No secret value ever appears in a log line or a response body.

## Variables used by S1-F01

| Variable | Secret | Required | Default | Used for |
| --- | --- | --- | --- | --- |
| `DB_URL` | no | yes | none | JDBC URL (`deployment.technical.md`) |
| `DB_USERNAME` | no (decided 2026-11-21) | yes | none | Database role. Not a secret (`backend/docs/reviews/sprint1/06-approval-record.md` Q1): it may appear in logs, for example in PostgreSQL's authentication error. Still required, with no default. |
| `DB_PASSWORD` | yes | yes | none | Database password |
| `DMS_DB_STARTUP_TIMEOUT_MS` | no | no | `120000` | How long startup waits for a database that is down before it fails; wrong credentials fail at once (AC-S1-F01-009-02) |
| `SPRING_PROFILES_ACTIVE` | no | no | none (default rules) | `local`, `shared-dev` or `test`; an unknown name activates no profile settings |
| `DMS_BUSINESS_TIMEZONE` | no | no | `Asia/Ho_Chi_Minh` | Business calendar (Q-17); an invalid zone fails startup |
| `DMS_CORS_ALLOWED_ORIGINS` | no | no | empty, or `http://localhost:5173` in `local` only | CORS allowlist (SD-05); `*` is rejected at startup |
| `DMS_COOKIE_SECURE` | no | no | `true`; `false` in `local` | Cookie attribute used from S1-F02 on (SD-05) |
| `DMS_COOKIE_DOMAIN` | no | no | unset (host-only) | Shared parent domain, once hosting exists (BQ-14) |

S1-F02 adds its own variables (`DMS_JWT_SIGNING_KEY`, bootstrap, seed and rate-limit settings) in its tasks.

## Compose (local PostgreSQL only)

| Variable | Used by |
| --- | --- |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | `backend/compose.yaml`; the port is published only on `127.0.0.1` (AC-S1-F01-001-03) |

## Profile properties (committed, no secrets)

| Property | `default` | `local` | `shared-dev` | `test` |
| --- | --- | --- | --- | --- |
| `dms.docs.public` | false | true | true | per test |
| `spring.jpa.hibernate.ddl-auto` | validate | validate | validate | validate |
| `spring.liquibase.contexts` | (none) | (none) | (none) | test fixtures via the test changelog |
| `management.endpoints.web.exposure.include` | health | health | health | health |
| `management.endpoint.health.show-details` | never | never | never | never |
