# Contract: staging settings (names only)

Status: CONFIRMED by A on 2026-12-30 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`); platform changed to Heroku on 2026-12-31 (`backend/docs/reviews/sprint3/03-approval-record-s3.md`). Values are never written here or anywhere in Git. "Secret" means: set only in the named dashboard, never printed, rotated by A. `<origin>` is `https://dm-hust-fef89ae08599.herokuapp.com`.

## Heroku app `dm-hust` (Config Vars)

| Name | Secret | Value rule | Source of the rule |
| --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | no | `shared-dev` | [DEPLOY-T] `## Profile` |
| `DATABASE_URL` | yes | set by Heroku Postgres, never by hand | [DEPLOY-T] `## Host settings` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | — | leave unset on Heroku: they win over `DATABASE_URL` | [DEPLOY-T] `## Host settings` |
| `DMS_DB_POOL_MAX_SIZE` | no | `5` | R5 |
| `DMS_JWT_SIGNING_KEY` | yes | Base64 of 256 random bits | `backend/.env.example` |
| `DMS_RATE_LIMIT_KEY` | yes | Base64 of 256 random bits | `backend/README.md` Shared rate limiting |
| `DMS_CORS_ALLOWED_ORIGINS` | no | `<origin>` | CORS-1 |
| `DMS_FRONTEND_BASE_URL` | no | `<origin>` | `backend/README.md` Account recovery links |
| `DMS_TRUSTED_PROXIES` | no | `127.0.0.1` | R8, confirmed Q-07 |
| `DMS_JAVA_MAX_RAM_PERCENTAGE` | no | `50` on a 512 MB dyno | research R4 |
| `DMS_REGISTRATION_RATE_LIMIT` | no | `100` on staging | R8, confirmed Q-07 |
| `DMS_BOOTSTRAP_ADMIN_EMAIL` | yes | team-controlled address | constitution §III Bootstrap |
| `DMS_BOOTSTRAP_ADMIN_FULL_NAME` | no | fictional or team name | idem |
| `DMS_BOOTSTRAP_ADMIN_PASSWORD` | yes | temporary, changed at first sign-in | idem |
| `DMS_SEED_HOUSING_MANAGER_EMAIL`, `_FULL_NAME`, `_PASSWORD` | email, password yes | demo staff | `StaffSeedRunner`, AR-3 |
| `DMS_SEED_ACCOMMODATION_STAFF_EMAIL`, `_FULL_NAME`, `_PASSWORD` | email, password yes | demo staff | idem |
| `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD`, `DMS_MAIL_FROM` | password yes | Gmail SMTP, port `587`, app password | team decision (Gmail, not Supabase) |
| `DMS_GOOGLE_CLIENT_ID`, `DMS_GOOGLE_CLIENT_SECRET`, `DMS_GOOGLE_REDIRECT_URI` | secret yes | redirect `<origin>/api/auth/google/callback` | `backend/README.md` Google linking |

Not set on staging (defaults apply): `DMS_COOKIE_SECURE` (default `true`), `DMS_COOKIE_DOMAIN` (host-only), `DMS_BUSINESS_TIMEZONE`, `MANAGEMENT_SERVER_PORT`, all `DMS_GOOGLE_*_URI` test overrides, every `dms.finance.*.enabled` (off, confirmed Q-05; A may switch one on for a demo with its relaxed-binding name, for example `DMS_FINANCE_ADJUSTMENT_WRITE_API_ENABLED=true`). `PORT` is set by Heroku.

One web dyno. Plan: Basic, with Heroku Postgres Essential-0 (read 2026-12-31, S3-03 Open points).

## GitHub

| Where | Name | Kind | Used by |
| --- | --- | --- | --- |
| repository | `HEROKU_API_KEY` | secret | `heroku-deploy.yml` |
| environment `heroku` | `STAGING_ADMIN_EMAIL`, `STAGING_ADMIN_INITIAL_PASSWORD`, `STAGING_ADMIN_PASSWORD` | secrets | `staging-seed.yml` |
| environment `heroku` | `STAGING_HM_EMAIL`, `STAGING_HM_PASSWORD`, `STAGING_AS_EMAIL`, `STAGING_AS_PASSWORD` | secrets | `staging-seed.yml` |
| environment `heroku` | `STAGING_DEMO_STAFF_PASSWORD`, `STAGING_DEMO_STUDENT_PASSWORD`, `STAGING_DEMO_MAILBOX` (optional) | secrets | `staging-seed.yml` |
