# Contract: staging settings (names only)

Status: CONFIRMED by A on 2026-12-30 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`). Values are never written here or anywhere in Git. "Secret" means: set only in the named dashboard, never printed, rotated by A. `<origin>` is the staging origin, for example `https://dm-hust-staging.onrender.com` (Q-06).

## Render web service `dm-hust-staging` (environment variables)

| Name | Secret | Value rule | Source of the rule |
| --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | no | `shared-dev` | [DEPLOY-T] `## Profile` |
| `DB_URL` | no (host only) | `jdbc:postgresql://<neon-direct-host>/<db>?sslmode=require` | research R5 |
| `DB_USERNAME` | yes | Neon role | R5 |
| `DB_PASSWORD` | yes | Neon role password | R5 |
| `DATABASE_URL` | — | **must stay unset** | research F6 |
| `DMS_DB_POOL_MAX_SIZE` | no | `5` | R5 |
| `DMS_JWT_SIGNING_KEY` | yes | Base64 of 256 random bits | `backend/.env.example` |
| `DMS_RATE_LIMIT_KEY` | yes | Base64 of 256 random bits | `backend/README.md` Shared rate limiting |
| `DMS_CORS_ALLOWED_ORIGINS` | no | `<origin>` | CORS-1 |
| `DMS_FRONTEND_BASE_URL` | no | `<origin>` | `backend/README.md` Account recovery links |
| `DMS_TRUSTED_PROXIES` | no | `127.0.0.1` | R8, confirmed Q-07 |
| `DMS_REGISTRATION_RATE_LIMIT` | no | `100` on staging | R8, confirmed Q-07 |
| `DMS_BOOTSTRAP_ADMIN_EMAIL` | yes | team-controlled address | constitution §III Bootstrap |
| `DMS_BOOTSTRAP_ADMIN_FULL_NAME` | no | fictional or team name | idem |
| `DMS_BOOTSTRAP_ADMIN_PASSWORD` | yes | temporary, changed at first sign-in | idem |
| `DMS_SEED_HOUSING_MANAGER_EMAIL`, `_FULL_NAME`, `_PASSWORD` | email, password yes | demo staff | `StaffSeedRunner`, AR-3 |
| `DMS_SEED_ACCOMMODATION_STAFF_EMAIL`, `_FULL_NAME`, `_PASSWORD` | email, password yes | demo staff | idem |
| `DMS_MAIL_HOST`, `DMS_MAIL_PORT`, `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD`, `DMS_MAIL_FROM` | password yes | Gmail SMTP, port `587`, app password | team decision (Gmail, not Supabase) |
| `DMS_GOOGLE_CLIENT_ID`, `DMS_GOOGLE_CLIENT_SECRET`, `DMS_GOOGLE_REDIRECT_URI` | secret yes | redirect `<origin>/api/auth/google/callback` | `backend/README.md` Google linking |

Not set on staging (defaults apply): `DMS_COOKIE_SECURE` (default `true`), `DMS_COOKIE_DOMAIN` (host-only), `DMS_BUSINESS_TIMEZONE`, `MANAGEMENT_SERVER_PORT`, all `DMS_GOOGLE_*_URI` test overrides, every `dms.finance.*.enabled` (off, confirmed Q-05; A may switch one on for a demo with its relaxed-binding name, for example `DMS_FINANCE_ADJUSTMENT_WRITE_API_ENABLED=true`). `PORT` is set by Render.

Render service settings: runtime image `ghcr.io/phucuwu/dm-hust:<tag>`; plan per Q-01; region per Q-11; health check path `/actuator/health/readiness`; one instance; auto-deploy off (the pipeline deploys through the hook).

## Neon project `dm-hust-staging`

One project, one branch `main`, one database `dms`, one role for the application. Region per Q-11. Plan per Q-01. Compute 0.25 CU fixed (no autoscaling needed). Connection: direct endpoint.

## GitHub

| Where | Name | Kind | Used by |
| --- | --- | --- | --- |
| environment `staging` | `RENDER_DEPLOY_HOOK_URL` | secret | `staging-deploy.yml` |
| environment `staging` | `STAGING_URL` | variable | `staging-deploy.yml`, `staging-seed.yml` |
| environment `staging` | `STAGING_ADMIN_EMAIL`, `STAGING_ADMIN_INITIAL_PASSWORD`, `STAGING_ADMIN_PASSWORD` | secrets | `staging-seed.yml` |
| environment `staging` | `STAGING_HM_EMAIL`, `STAGING_HM_PASSWORD`, `STAGING_AS_EMAIL`, `STAGING_AS_PASSWORD` | secrets | `staging-seed.yml` |
| environment `staging` | `STAGING_DEMO_STAFF_PASSWORD`, `STAGING_DEMO_STUDENT_PASSWORD`, `STAGING_DEMO_MAILBOX` (optional) | secrets | `staging-seed.yml` |
| package `dm-hust` (GHCR) | visibility | setting | public (confirmed Q-08) |

The workflow pushes with the built-in `GITHUB_TOKEN` (`packages: write`); no personal token is stored.
