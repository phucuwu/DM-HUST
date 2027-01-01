# Staging on Heroku (runbook)

<!-- TRACE: US-S3-F23-002 US-S3-F23-004 US-S3-F23-005 US-S3-F23-006 AC-S3-F23-004-03 AC-S3-F23-006-01 -->

Staging is the public HTTPS copy of the latest `main`, with synthetic demo data, for the team, the lecturer and UAT (WBS 3.05, feature S3-F23). It is the Heroku app `dm-hust`. Decision: record S3-03 (`backend/docs/reviews/sprint3/03-approval-record-s3.md`), which replaces Render + Neon. Design: `specs/023-s3-staging-deploy/`.

- **URL:** `https://dm-hust-fef89ae08599.herokuapp.com`
- **What runs:** the root `Dockerfile` image (backend + built frontend + Caddy), profile `shared-dev`, one Basic web dyno (read 2026-12-31).
- **Database:** Heroku Postgres Essential-0, through the `DATABASE_URL` that Heroku sets.
- **Deploys:** every commit that becomes the tip of `main` (`.github/workflows/heroku-deploy.yml`).
- **Demo data:** loaded by hand (`.github/workflows/staging-seed.yml`).

Never put a secret value in Git, an issue, a PR, a chat or a log. Never enter real people's data on staging.

## 1. Manual steps

Only A (or someone A delegates) types secrets. The app already runs, so for the current app only steps 2 to 7 are needed.

1. **From zero only.** Heroku → create an app, add Heroku Postgres, set the Config Vars of section 2. Then put the app name and URL in `heroku-deploy.yml` (`APP_NAME`, `APP_URL`, environment `url`) and `staging-seed.yml` (`STAGING_URL`, environment `url`), and an API key of the app's owner in the GitHub secret `HEROKU_API_KEY`.
2. **Plans.** Heroku → app → **Resources**: keep the web dyno on Basic or higher. An Eco dyno sleeps (section 5).
3. **Config Vars.** Heroku → app → **Settings** → **Reveal Config Vars**: compare the names with section 2 and add what is missing. Each change restarts the app.
4. **GitHub secrets for the demo data.** Repository → Settings → Environments → `heroku` → add:
   `STAGING_ADMIN_EMAIL`, `STAGING_ADMIN_INITIAL_PASSWORD`, `STAGING_ADMIN_PASSWORD`, `STAGING_HM_EMAIL`, `STAGING_HM_PASSWORD`, `STAGING_AS_EMAIL`, `STAGING_AS_PASSWORD`, `STAGING_DEMO_STAFF_PASSWORD`, `STAGING_DEMO_STUDENT_PASSWORD`, and optionally `STAGING_DEMO_MAILBOX` (a team mailbox; demo staff then get plus-addresses of it).
   - The admin, Housing Manager and Accommodation Staff values must be the ones that sign in on Heroku today. On a fresh database they equal the matching Config Vars.
   - `STAGING_ADMIN_INITIAL_PASSWORD` equals `DMS_BOOTSTRAP_ADMIN_PASSWORD`. `STAGING_ADMIN_PASSWORD` is the administrator's current password, or the one the seeding sets on first use.
   - Every password has 8 to 64 characters and is not a common one.
5. **Google (optional).** Google Cloud Console → the OAuth client: add the redirect URI `<URL>/api/auth/google/callback` and the JavaScript origin `<URL>`.
6. **Uptime monitor.** UptimeRobot or Better Stack (free): `<URL>/actuator/health/readiness`, keyword `UP`, every 5 minutes, alerts by email to A.
7. **Demo data.** Actions → **Seed staging demo data** → `dry_run` ticked → read the plan; then run again with `dry_run` unticked (about 15 minutes: it waits for the demo intake windows). Hand the demo credentials to the team privately.

## 2. Settings (Heroku Config Vars)

Rules for each value: `specs/023-s3-staging-deploy/contracts/deployment-configuration.md`.

| Name | Needed for |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `shared-dev` |
| `DATABASE_URL` | set by Heroku Postgres; leave `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` unset |
| `DMS_JWT_SIGNING_KEY`, `DMS_RATE_LIMIT_KEY` | two different values, each from `openssl rand -base64 32` |
| `DMS_CORS_ALLOWED_ORIGINS`, `DMS_FRONTEND_BASE_URL` | the staging URL |
| `DMS_BOOTSTRAP_ADMIN_EMAIL`, `_FULL_NAME`, `_PASSWORD` | first administrator, fresh database only |
| `DMS_SEED_HOUSING_MANAGER_EMAIL`, `_FULL_NAME`, `_PASSWORD` | demo Housing Manager |
| `DMS_SEED_ACCOMMODATION_STAFF_EMAIL`, `_FULL_NAME`, `_PASSWORD` | demo Accommodation Staff |
| `DMS_MAIL_HOST`, `DMS_MAIL_PORT` (`587`), `DMS_MAIL_USERNAME`, `DMS_MAIL_PASSWORD`, `DMS_MAIL_FROM` | email (Gmail app password) |
| `DMS_GOOGLE_CLIENT_ID`, `DMS_GOOGLE_CLIENT_SECRET`, `DMS_GOOGLE_REDIRECT_URI` | Google sign-in; leave the client id empty to keep it off |
| `DMS_DB_POOL_MAX_SIZE` | `5` |
| `DMS_TRUSTED_PROXIES`, `DMS_REGISTRATION_RATE_LIMIT` | `127.0.0.1` and `100`: every browser reaches the backend through the proxy |
| `DMS_JAVA_MAX_RAM_PERCENTAGE` | `50` on a 512 MB dyno |

Leave `DMS_PASSWORD_MAX_CONCURRENT_HASHES` unset. The application then picks how many password hashes run at once from its heap, which is one at a time on this dyno. With more, many sign-ins at once slow everybody down and requests fail while waiting for a database connection.

Optional features follow `main`'s `application.yml`. A Finance route can be switched on for a demo with its environment name, for example `DMS_FINANCE_ADJUSTMENT_WRITE_API_ENABLED=true`.

**Rotating a secret:** change it in Config Vars (the app restarts). Rotating `DMS_JWT_SIGNING_KEY` signs everyone out unless the old value is kept in `DMS_JWT_PREVIOUS_SIGNING_KEY` for a while. If a staging password changes, change the matching GitHub secret too.

## 3. Deployments

`heroku-deploy.yml` runs on every push to `main`:

1. skips a commit that is no longer the tip of `main`;
2. builds the root image with `DMS_BUILD_SHA=<commit>` and scans it with Trivy (fixable HIGH/CRITICAL fail the run);
3. pushes the image to Heroku's registry, checks again that the commit is the tip, and releases it;
4. waits until `/version.json` reports the commit and readiness is `UP`;
5. runs `deploy/staging/smoke.sh`: readiness, API docs, unauthenticated `/api/rooms` = 401, deployed commit. The table in the run summary is the deployment evidence;
6. if step 4 or 5 fails, rolls Heroku back to the release that served before. The run still ends as failed.

**Interruption.** Eco and Basic dynos have no preboot: Heroku stops the old release when it starts the new one. Every release therefore interrupts staging while the application starts, and a failed one lasts until the rollback is ready.

**If the automatic rollback fails:** Heroku → app → **Activity** → choose the last good release → **Roll back to here**. A rollback is temporary: fix `main` next. Read the app's log for the cause (most common: `Missing required setting(s) <NAME>`, a Liquibase failure, `OutOfMemoryError`).

Check by hand any time: `bash deploy/staging/smoke.sh https://dm-hust-fef89ae08599.herokuapp.com <commit>` (needs `curl` and `jq`).

## 4. Migrations on staging

Liquibase runs at start-up, before the application reports ready. Keep one web dyno, so there is no concurrent first start.

A changeset that fails rolls back on its own (one change per changeset); the application never becomes ready and the pipeline rolls the release back. **The database is not rolled back:** the previous release then runs on every changeset that did succeed. A changeset that drops or renames something the previous release uses must be split over two releases. Fix forward with a new changeset; never edit an applied one.

## 5. Availability

Target: at least 99% of the monitor's checks `UP` over 7 days, deploy windows excluded; the sign-in page usable within 10 seconds after an hour without traffic.

- **Basic dyno (current):** does not sleep.
- **Eco dyno:** sleeps after 30 minutes without web traffic, and the next visitor waits for a full application start. The 5-minute monitor of step 6 is web traffic, so it keeps the dyno awake, using about 730 of the account's 1,000 Eco hours a month. Other Eco apps on the same account share those hours.

Evidence: export the monitor's 7-day report and keep it with the S3-F23 evidence.

## 6. Restore and rebuild (target: 30 minutes)

Staging holds only synthetic data. Both paths **replace everything in the database**; check the app name twice.

- **Restore a backup:** `heroku pg:backups --app dm-hust` lists them, `heroku pg:backups:capture --app dm-hust` takes one, `heroku pg:backups:restore <backup> DATABASE_URL --app dm-hust` restores one. The Essential plans have no point-in-time rollback. Restart the app afterwards.
- **Rebuild:** `heroku pg:reset DATABASE_URL --app dm-hust`, then `heroku restart --app dm-hust` (the application migrates the schema and creates the bootstrap administrator), then run **Seed staging demo data**. The administrator starts with `DMS_BOOTSTRAP_ADMIN_PASSWORD` again; the seeding changes it to `STAGING_ADMIN_PASSWORD`.

Time one rebuild and record it with the availability evidence.

## 7. Email, Google and demo data

- Mail goes through Gmail SMTP on port 587 with STARTTLS. A failed mail is audited (`CREDENTIAL_MAIL_FAILED`) and never undoes the action. Links in mails use `DMS_FRONTEND_BASE_URL`.
- Without `DMS_GOOGLE_CLIENT_ID` the Google endpoints answer `409 GOOGLE_NOT_CONFIGURED`.
- Demo data: `deploy/staging/seed/seed_staging.py`, data in `demo_dataset.json`, contract `specs/023-s3-staging-deploy/contracts/seeding-cli.md`. Every person is fictional: example.com addresses, student numbers starting with `2099`, phones `0900000xxx`.
- The script uses only the public API as the real actors, so every record is validated and audited. Running it again creates nothing new. It refuses any target other than the staging URL.
- The first demo intake has a short window (opens at the run, closes 6 minutes later, allocation until 12 minutes). If a first run stops after that window, rebuild (section 6) rather than re-running.

## 8. Limits and cost

Prices read from Heroku's pages on 2026-12-31; check them again before paying. No free dyno plan was listed.

| Item | Limit | Monthly cost |
| --- | --- | --- |
| Web dyno, Eco | 512 MB, sleeps after 30 minutes idle, 1,000 hours shared by the account | USD 5 |
| Web dyno, Basic | 512 MB, does not sleep, no preboot | USD 7 |
| Heroku Postgres Essential-0 | 1 GB, 20 connections, daily backups kept 7 days, no point-in-time rollback | USD 5 |
| GitHub Actions, uptime monitor | free plans | 0 |
| **Total** | | **USD 12 (current: Basic + Essential-0)** |

Heroku's student page offers USD 13 of platform credit a month for 24 months; whether the app's account has it is for A to check.

**Memory:** measured under a 512 MB / 0.5 CPU limit (`specs/023-s3-staging-deploy/research.md` R4) the service peaks around 500 MiB, so there is little headroom. If Heroku logs memory errors (`R14`, `R15`), lower the load or move to a larger dyno.
