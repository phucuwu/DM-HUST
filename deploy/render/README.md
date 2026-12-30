# Staging on Render + Neon (runbook)

<!-- TRACE: US-S3-F23-002 US-S3-F23-004 US-S3-F23-005 US-S3-F23-006 AC-S3-F23-004-03 AC-S3-F23-006-01 -->

Staging is the public HTTPS copy of the latest `main`, with synthetic demo data, for the team, the lecturer and UAT (WBS 3.05, feature S3-F23). Decisions: record S3-02 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`). Design: `specs/023-s3-staging-deploy/`.

- **URL:** `https://dm-hust-staging.onrender.com` (the Render service name decides it).
- **What runs:** the root `Dockerfile` image (backend + built frontend + Caddy), profile `shared-dev`, one always-on instance.
- **Database:** Neon PostgreSQL 17, direct endpoint, TLS.
- **Deploys:** every commit that becomes the tip of `main` (`.github/workflows/staging-deploy.yml`).
- **Demo data:** loaded by hand (`.github/workflows/staging-seed.yml`).
- **Heroku** (`heroku-deploy.yml`, app `dm-hust`) keeps running in Sprint 3 as a separate environment. Dropping it is decided after staging has run for 7 days.

Never put a secret value in Git, an issue, a PR, a chat or a log. Settings are named here and set in the dashboards.

## 1. Build staging from zero

Do the steps in this order. Only A (or someone A delegates) creates accounts and types secrets.

**Neon**

1. Create a Neon account on the Launch plan (pay as you go; a card is needed).
2. Create the project `dm-hust-staging`: region AWS Singapore (`aws-ap-southeast-1`), PostgreSQL 17.
3. Create the database `dms` and one application role. Note the **direct** (not pooled) host, the role and its password.
4. Set the compute to a fixed 0.25 CU (no autoscaling). Scale to zero may stay on: the application's jobs keep it awake anyway.

**GitHub** (repository Settings → Environments)

5. Create the environment `staging`. Add the **variable** `STAGING_URL` = `https://dm-hust-staging.onrender.com`.
6. Add these **secrets** to `staging` (used only by the seeding workflow):
   `STAGING_ADMIN_EMAIL`, `STAGING_ADMIN_INITIAL_PASSWORD`, `STAGING_ADMIN_PASSWORD`, `STAGING_HM_EMAIL`, `STAGING_HM_PASSWORD`, `STAGING_AS_EMAIL`, `STAGING_AS_PASSWORD`, `STAGING_DEMO_STAFF_PASSWORD`, `STAGING_DEMO_STUDENT_PASSWORD`, and optionally `STAGING_DEMO_MAILBOX` (a team mailbox; demo staff then get plus-addresses of it).
   The admin, Housing Manager and Accommodation Staff emails and passwords must equal the Render settings of step 10. `STAGING_ADMIN_INITIAL_PASSWORD` equals `DMS_BOOTSTRAP_ADMIN_PASSWORD`; `STAGING_ADMIN_PASSWORD` is the password the seeding sets on first use. Every password must be 8 to 64 characters and not a common one.
7. Merge something to `main` (or run **Deploy to staging** by hand). Until step 12 the run builds, scans and pushes `ghcr.io/phucuwu/dm-hust:sha-<commit>` and `:main`, then warns "Staging is not provisioned yet" and stops.
8. In the repository's **Packages**, open `dm-hust` → Package settings → set visibility **Public** (the image holds no secret; Render then needs no registry credential).

**Render**

9. Create a Render account (Hobby workspace) and add a card. **New → Blueprint**, pick this repository; Render reads `render.yaml`: service `dm-hust-staging`, plan `starter` (0.5 CPU / 512 MB, always on), region Singapore, health check `/actuator/health/readiness`, image `ghcr.io/phucuwu/dm-hust:main`.
10. Render asks for every `sync: false` variable. Fill in:
    - `DB_URL` = `jdbc:postgresql://<neon-direct-host>/dms?sslmode=require`, `DB_USERNAME`, `DB_PASSWORD`.
    - `DMS_JWT_SIGNING_KEY`, `DMS_RATE_LIMIT_KEY`: two different values, each from `openssl rand -base64 32`.
    - `DMS_CORS_ALLOWED_ORIGINS`, `DMS_FRONTEND_BASE_URL` = the staging URL; `DMS_GOOGLE_REDIRECT_URI` = staging URL + `/api/auth/google/callback`.
    - `DMS_BOOTSTRAP_ADMIN_EMAIL`, `DMS_BOOTSTRAP_ADMIN_FULL_NAME`, `DMS_BOOTSTRAP_ADMIN_PASSWORD`.
    - `DMS_SEED_HOUSING_MANAGER_EMAIL`, `_FULL_NAME`, `_PASSWORD`; `DMS_SEED_ACCOMMODATION_STAFF_EMAIL`, `_FULL_NAME`, `_PASSWORD`.
    - `DMS_MAIL_HOST` (`smtp.gmail.com`), `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD` (Gmail app password), `DMS_MAIL_FROM`.
    - `DMS_GOOGLE_CLIENT_ID`, `DMS_GOOGLE_CLIENT_SECRET` (leave the client id empty to keep Google off).
    - **Never add `DATABASE_URL`**: Neon's connection string has query parameters that the application rejects in that variable.
    Fixed values (`SPRING_PROFILES_ACTIVE=shared-dev`, `DMS_DB_POOL_MAX_SIZE=5`, `DMS_TRUSTED_PROXIES=127.0.0.1`, `DMS_REGISTRATION_RATE_LIMIT=100`, `DMS_MAIL_PORT=587`) come from `render.yaml`.
11. Wait for the first deploy: the log shows Liquibase creating the schema and the bootstrap administrator being created; the health check turns green.
12. Service → Settings → **Deploy Hook**: copy the URL into the GitHub `staging` secret `RENDER_DEPLOY_HOOK_URL`. Re-run **Deploy to staging**: it now releases the commit, waits until `/version.json` reports it, and writes the smoke table to the run summary.

**Google, mail, monitor, data**

13. Google Cloud Console → the OAuth client (`huong-dan-google-oauth-s2-f12.md`): add the redirect URI `https://dm-hust-staging.onrender.com/api/auth/google/callback` and the JavaScript origin `https://dm-hust-staging.onrender.com`.
14. Gmail: create (or reuse) the app password used as `DMS_MAIL_PASSWORD`.
15. Create an uptime monitor (UptimeRobot or Better Stack, free): URL `https://dm-hust-staging.onrender.com/actuator/health/readiness`, keyword `UP`, every 5 minutes, alerts by email to A.
16. Actions → **Seed staging demo data** → `dry_run` ticked → read the plan; then run again with `dry_run` unticked (about 15 minutes: it waits for the demo intake windows). Hand the demo credentials to the team privately.

## 2. Settings

Every name, who sets it and why: `specs/023-s3-staging-deploy/contracts/deployment-configuration.md`. Optional features follow `main`'s `application.yml`. A Finance route can be switched on for a demo with its environment name, for example `DMS_FINANCE_ADJUSTMENT_WRITE_API_ENABLED=true` (Render restarts the service).

**Rotating a secret:** change it in Render (the service restarts). Rotating `DMS_JWT_SIGNING_KEY` signs everyone out unless the old value is kept in `DMS_JWT_PREVIOUS_SIGNING_KEY` for a while. Rotating `DMS_RATE_LIMIT_KEY` restarts every rate-limit counter. If a staging password changes, change the matching GitHub secret too.

## 3. Deployments

`staging-deploy.yml` runs on every push to `main`:

1. skips a commit that is no longer the tip of `main`;
2. builds the root image with `DMS_BUILD_SHA=<commit>` and scans it with Trivy (fixable HIGH/CRITICAL fail the run);
3. pushes `ghcr.io/phucuwu/dm-hust:sha-<commit>` and `:main`;
4. checks again that the commit is the tip, then calls the deploy hook with `imgURL` = that exact tag;
5. waits (up to 20 minutes) until `GET /version.json` reports the commit;
6. runs `deploy/render/smoke.sh`: readiness `UP`, API docs reachable, unauthenticated `/api/rooms` = 401, deployed commit. The table in the run summary is the deployment evidence.

**When a release fails** Render keeps the previous instance serving until the new one passes its health check, so a failed release leaves staging on the previous commit. The run names the failing step. Read the Render deploy log (the most common messages: `Missing required setting(s) <NAME>`, a Liquibase failure, `OutOfMemoryError`).

Check by hand any time: `bash deploy/render/smoke.sh https://dm-hust-staging.onrender.com <commit>` (needs `curl` and `jq`).

## 4. Migrations on staging

Liquibase runs at start-up, before the instance reports ready. One instance only, so there is no concurrent first start.

During a release Render starts the new instance while the old one still serves. For a short time **the previous release runs against the already-migrated schema**. A changeset that drops or renames something the previous release still uses must be split: add the new structure, release, then remove the old one in a later release. Otherwise accept a short window of errors on staging. A changeset that fails rolls back on its own (one change per changeset); the new instance never becomes healthy, so the previous release keeps serving. Fix forward with a new changeset; never edit an applied one.

## 5. Availability

"Online 24/7" means one always-on paid instance (no sleep) and a Neon compute that is never suspended for quota (Launch plan). Target: at least 99% of the monitor's checks `UP` over 7 days, deploy windows excluded; the sign-in page usable within 10 seconds after an hour without traffic.

Evidence: export the monitor's 7-day report and keep it with the S3-F23 evidence. Deploy windows are the times between "Render accepted the release" and the smoke table of each `staging-deploy.yml` run.

## 6. Restore and rebuild (target: 30 minutes)

Staging holds only synthetic data, so either path is fine:

- **Restore:** Neon console → the project → Restore (point in time, inside the plan's history window) of branch `main`. Then restart the Render service.
- **Rebuild:** create an empty Neon branch (or database), point `DB_URL` at it, redeploy (the release migrates the schema and creates the bootstrap administrator), then run **Seed staging demo data**. Note: after a rebuild the administrator starts with `DMS_BOOTSTRAP_ADMIN_PASSWORD` again; the seeding changes it to `STAGING_ADMIN_PASSWORD`.

Time one rebuild and record it with the availability evidence.

## 7. Email and Google

- Mail goes through Gmail SMTP on port 587 with STARTTLS. Render's free tier blocks that port; the paid instance does not. A failed mail is audited (`CREDENTIAL_MAIL_FAILED`) and never undoes the action.
- Recovery and temporary-password links use `DMS_FRONTEND_BASE_URL`, so they point to staging.
- Google sign-in needs the staging redirect URI and origin registered in the Google client (step 13). Without `DMS_GOOGLE_CLIENT_ID` the Google endpoints answer `409 GOOGLE_NOT_CONFIGURED`.

## 8. Demo data

`deploy/staging/seed/seed_staging.py`, data in `deploy/staging/seed/demo_dataset.json`, contract `specs/023-s3-staging-deploy/contracts/seeding-cli.md`.

- Every person is fictional: example.com addresses, student numbers starting with `2099`, phones `0900000xxx`.
- The script uses only the public API as the real actors, so every record is validated and audited. It creates the demo Accommodation Staff 2, Finance Staff and Maintenance Staff accounts through the administrator, then sets their password to `STAGING_DEMO_STAFF_PASSWORD`.
- Running it again creates nothing new (`exists` lines).
- It refuses any target other than `STAGING_URL`, plain HTTP, local or private addresses, and any service that does not publish the API documentation (only `shared-dev` and `local` do).
- The first demo intake has a short window (opens at the run, closes 6 minutes later, allocation until 12 minutes). If a first run stops after that window, rebuild (section 6) rather than re-running.
- Unit tests: `python3 -m unittest discover -s deploy/staging/seed/tests -p 'test_*.py'`.

## 9. Limits and cost

| Item | Limit | Monthly cost (read 2026-12-30; re-check) |
| --- | --- | --- |
| Render web service `starter` | 0.5 CPU, 512 MB RAM, no disk, no shell, one instance | about USD 7 |
| Neon Launch, 0.25 CU always on | about 730 h × 0.25 CU = about 183 CU-hours at USD 0.106 | about USD 19.4 |
| Neon storage | USD 0.35 per GB-month; staging uses well under 1 GB | under USD 0.4 |
| GitHub Actions, GHCR | public repository: free | 0 |
| Uptime monitor | free plan | 0 |
| **Total** | | **about USD 27** |

**Memory:** staging sets `DMS_JAVA_MAX_RAM_PERCENTAGE=50` (the image default is 70). Measured locally under a 512 MB / 0.5 CPU limit (`specs/023-s3-staging-deploy/research.md` R4) the service runs but peaks around 500 MiB, so there is little headroom; start-up takes 3 to 5 minutes. Watch Render's metrics during the first UAT sessions. If Render reports an out-of-memory restart, move to the 2 GB instance (about USD 25 instead of 7).

**Free tiers are not used.** Render Free sleeps after 15 minutes and blocks SMTP. Neon Free has 100 CU-hours a month, and the application's scheduled jobs keep the database awake, so it would be suspended mid-month.
