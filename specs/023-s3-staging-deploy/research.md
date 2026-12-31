# Research: S3-F23 staging deployment

> **Superseded in part (2026-12-31, record S3-03, `backend/docs/reviews/sprint3/03-approval-record-s3.md`):** staging is the Heroku app `dm-hust`. Everything below about Render, Neon, GHCR, `render.yaml` and `staging-deploy.yml` is history. Current: `contracts/deployment-pipeline.md`, `contracts/deployment-configuration.md` and `deploy/staging/README.md`.

Date 2026-12-30. Provider facts were read from the providers' documentation on this date (`render.com/docs/free`, `render.com/pricing`, `render.com/docs/deploy-hooks`, `neon.com/docs/introduction/plans`) and must be re-checked when A provisions. Repository facts cite files on `origin/main` at `dd1c2590`.

Each entry: **Decision**, **Rationale**, **Alternatives considered**. Entries once marked "DRAFT" and the questions Q-01 to Q-14 are CONFIRMED by A on 2026-12-30 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`): every recommended option applies.

## Facts that shape the design

| # | Fact | Source |
| --- | --- | --- |
| F1 | Nine `@Scheduled` jobs (30 s to 10 min, plus two cron jobs) query the database whenever the application runs. | `ClearanceJobs`, `InitialRankingJob`, `ReviewDeadlineJob`, `DeliveryJobs`, `NoticeFeedJobs`, `NoticeCleanupJobs`, `ReminderJobs` |
| F2 | Neon Free: 100 CU-hours per project per month (400 h at 0.25 CU), 1 GB storage, scale to zero after 5 min (cannot be disabled), 6 h restore window; when compute runs out the project is suspended until the next month. Launch: USD 0.106 per CU-hour, USD 0.35 per GB-month, no minimum. | Neon plans page |
| F3 | Render Free web service: spins down after 15 min without inbound traffic, about 1 min to wake, 750 free instance hours per workspace per month, 0.1 CPU / 512 MB, no persistent disk, no shell, outbound ports 25, 465 and 587 blocked. Paid instance "0.5c-512mb" USD 7/month; Hobby workspace fee USD 0. | Render free and pricing pages |
| F4 | Render deploy hooks accept `imgURL` (deploy a given tag or digest of the service's image) and `ref` (commit, Git-backed services only). | Render deploy-hooks page |
| F5 | The image listens on `$PORT` (Caddy) and keeps the backend on `127.0.0.1:8090`; one origin, so no CORS preflight. | `deploy/railway/entrypoint.sh`, `Caddyfile` |
| F6 | `DATABASE_URL` is accepted only without query parameters and forces `sslmode=require`; explicit `DB_URL`/`DB_USERNAME`/`DB_PASSWORD` win. Neon's connection strings carry `?sslmode=require&channel_binding=require`. | `DatabaseUrlEnvironmentPostProcessor` |
| F7 | Liquibase runs every changeset when no context is given; no changeset has a context today, and no profile sets `spring.liquibase.contexts`. `MigrationIT#defaultMigrationsCreateNoSampleRows` passes because no sample changeset exists, not because a context filter exists. | `application.yml`, `MigrationIT`, [MIG] |
| F8 | The backend runs with `-XX:MaxRAMPercentage=70.0` hard-coded on the command line (overrides `JAVA_TOOL_OPTIONS`). | `entrypoint.sh` |
| F9 | Caddy forwards to the backend without a `trusted_proxies` setting, so `X-Forwarded-For` reaching the backend is the address of the hosting platform's proxy, not the browser. | `Caddyfile`; Caddy's default |
| F10 | The repository is public (`phucuwu/DM-HUST`). | GitHub |
| F11 | Staff accounts created by an administrator get a temporary password by email only (`StaffAccountController`, S2-F12 S4). The env-driven staff seed creates Housing Manager and Accommodation Staff only. | `StaffSeedRunner`, `backend/README.md` |
| F12 | Heroku already deploys every tip-of-`main` commit (`heroku-deploy.yml`, environment `heroku`). | workflow |

## R1 Pipeline shape

**Decision**: A new workflow `staging-deploy.yml` on `push` to `main` (and `workflow_dispatch`) builds the root image in GitHub Actions, Trivy-scans it with the same settings as `image-smoke`, pushes it to `ghcr.io/phucuwu/dm-hust:sha-<sha>`, and calls the Render deploy hook with `imgURL` set to that tag. Render runs an *image-backed* service.

**Rationale**: The image that runs is the image that was scanned, built on a 4-CPU runner rather than on Render's builder; the deploy hook pins the exact tag, so a late run cannot release a newer or older image by accident; the tip-of-`main` checks reuse the proven Heroku pattern.

**Alternatives considered**: Render Git-backed Docker service with auto-deploy (Render builds the Dockerfile itself; slower, no Trivy gate before release, builds every push including superseded ones); Render auto-deploy of a moving `:staging` tag (no per-commit pin, harder to prove which commit runs); Render API with an API key (more power than needed; the hook is scoped to one service).

## R2 Proving which commit runs

**Decision**: `Dockerfile` takes `ARG DMS_BUILD_SHA` in the final stage and writes `/app/site/version.json` = `{"commit":"<sha>"}`, plus the OCI label `org.opencontainers.image.revision`. Caddy serves it as a static file with `Cache-Control: no-store`. `ContainerImageIT` asserts it.

**Rationale**: No backend, security or actuator change (actuator exposes `health` only by design); works the same on Heroku; testable in JUnit.

**Alternatives considered**: expose `/actuator/info` (changes the bootstrap security policy and `HealthProbeIT` expectations); a response header set by the backend (code change in platform web); Render's `RENDER_GIT_COMMIT` (exists only for Git-backed services).

## R3 Failed releases

**Decision**: Render health check path `/actuator/health/readiness`. The workflow polls `/version.json` every 15 s for up to 20 min; if the new SHA never appears, or any smoke check fails, the run fails and prints which check failed. The old release keeps serving because Render switches traffic only after the new instance passes its health check.

**Rationale**: Meets AC-001-03 without a Render API key.

**Alternatives considered**: query the Render deploy status API (needs an API key with account-wide rights; deferred unless A wants faster failure detection).

## R4 Memory on a 512 MB instance

**Decision**: Before the first staging release, measure the image under `docker run --memory=512m --cpus=0.5` through start-up, seeding and a short browse. If peak memory exceeds about 470 MB, make the heap share configurable in `entrypoint.sh` (`DMS_JAVA_MAX_RAM_PERCENTAGE`, default 70, so Heroku and `ContainerImageIT` are unchanged) and set it lower on staging, or ask A for the 2 GB tier.

**Rationale**: F8: 70% of 512 MB is about 358 MB of heap, before metaspace, thread stacks, code cache and Caddy. Render stops a container that exceeds its memory.

**Alternatives considered**: lower the default for everyone (changes Heroku and the tested image without evidence); pick the 2 GB tier up front (USD 25/month, decided by A only if needed; Q-01 option D).

**Measurement (T004, 2026-12-30)**: image `dms-image-it:local` from this branch, `docker run --memory=512m --cpus=0.5`, profile `shared-dev`, PostgreSQL 17 on an empty database, on a developer machine shared with other builds (so times are pessimistic). After readiness and about 60 page, docs and denied-API requests:

| Heap share | Start-up (Spring "Started … in") | Ready after | java RSS | caddy RSS | cgroup anon | cgroup peak | OOM |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 70 (image default) | 158 s | 196 s | 459 MiB | 52 MiB | 445 MiB | 464 MiB | no |
| 50 (`DMS_JAVA_MAX_RAM_PERCENTAGE`) | 280 s | 312 s | 457 MiB | 48 MiB | 446 MiB | 503 MiB | no |

Reading: the service starts and serves inside 512 MB, but with almost no headroom; the heap share barely changes the resident size at this load, so most of it is non-heap (metaspace, code cache, threads) plus Caddy. T005 was done anyway (configurable heap share, staging 50) because a smaller heap bounds growth under load. **Risk left open for A:** under real UAT load the instance may be restarted for memory. If Render's metrics or events show an out-of-memory restart, move to the 2 GB instance (about USD 25 instead of 7; Q-01 option D). Start-up on 0.5 CPU takes 3 to 5 minutes; the deploy workflow waits up to 20 minutes.

## R5 Database connection

**Decision**: Neon direct (non-pooled) endpoint; `DB_URL=jdbc:postgresql://<host>/<db>?sslmode=require`; `DMS_DB_POOL_MAX_SIZE=5`; `DATABASE_URL` unset. Region Singapore for both providers (Q-11).

**Rationale**: F6 rules out Neon's URL in `DATABASE_URL`. One instance with 5 connections is far below Neon's limit, so the pooler adds nothing and the direct endpoint avoids any doubt about Liquibase locking and session settings (`DMS_DB_PG_OPTIONS`, advisory locks).

**Alternatives considered**: pooled endpoint (fine for transaction-scoped locks, but a PgBouncer pool in transaction mode may refuse or not apply the `options=-c …` start-up parameter that carries the lock and statement timeouts; UNVERIFIED for Neon, so not worth the risk for one instance); widen the `DATABASE_URL` parser (backend change, not needed).

## R6 Migrations on deploy

**Decision**: Keep Liquibase at start-up. One staging instance. Runbook rule: during the zero-downtime switch the previous release runs for a short time against the migrated schema, so a changeset that drops or renames something the previous release still uses must be split (expand, release, then contract) or accepted as a short staging error window. On an empty database the first release creates the schema and the bootstrap administrator (`AC-002-01`).

**Rationale**: [MIG] and `MigrationIT` already prove one-changeset-per-transaction and checksum safety; staging adds only the overlap window.

**Alternatives considered**: a separate pre-deploy migration job (Render pre-deploy commands are not available on the free tier and add a second start path); disabling zero-downtime (Render does not offer it for web services).

**Finding (for 3.01, not this feature)**: F7 means the README's "no profile enables that context by default" is protective only while no `sample` changeset exists. If one is ever added, set `spring.liquibase.contexts` explicitly first. S3-F23 adds no `sample` changeset (R7).

## R7 Demo data loading — confirmed Q-03

**Decision**: `deploy/staging/seed/seed_staging.py` (Python standard library), started by `staging-seed.yml` (`workflow_dispatch`, environment `staging`). It signs in as the bootstrap administrator (changing the temporary password on first use), as the env-seeded Housing Manager and Accommodation Staff, and as each demo student after self-registration, and creates the data set of `data-model.md` through the public API, handling CSRF as the browser does. Each step looks up before it creates, so a re-run creates nothing new. Guards in `contracts/seeding-cli.md`.

**Rationale**: Records pass validation, authorization, hashing and audit; no table coupling; nothing enters the immutable migration history; production cannot be seeded by a migration setting (F7).

**Alternatives considered**: Liquibase `sample` context (F7 hazard; bypasses domain rules and audit; corrections need new changesets); SQL via `psql` (bypasses rules and audit; breaks with schema changes; password hashes computed outside the app).

**Open sub-points**: Finance Staff and Maintenance Staff demo accounts (F11) — Q-10; registration rate limit during seeding (R8) — Q-07.

## R8 Client address behind two proxies — Q-07

**Decision (confirmed, S3-02)**: Set `DMS_TRUSTED_PROXIES=127.0.0.1` on staging and raise `DMS_REGISTRATION_RATE_LIMIT` to 100 per hour on staging only, until Caddy is configured to trust the platform proxy's forwarded address. Verifying Render's proxy addresses and adding `trusted_proxies` to the Caddyfile is a separate, gated task because the Heroku image shares that file.

**Rationale**: F9: every browser appears to come from the platform proxy, so per-address limits (registration, BQ-35, AR-7) are shared by all users — 10 registrations per hour for the whole of staging, which blocks seeding about 30 students and any UAT session.

**Alternatives considered**: leave the default (blocks seeding and UAT); trust every forwarded address (lets a client choose its own address and defeats the limit).

## R9 "Online 24/7" — confirmed Q-01, Q-04

**Decision (confirmed, S3-02)**: Always-on paid Render instance + Neon Launch, about USD 27/month (7 + about 19.4 compute for 730 h × 0.25 CU + under 0.4 storage). Availability evidence from an external monitor (Q-09).

**Rationale**: F1 + F2 + F3: an awake application keeps the database awake (F1), so an always-on free database runs out around day 16 (F2); Render Free sleeps, wakes slowly on 0.1 CPU and blocks Gmail SMTP (F3).

**Alternatives considered**: A free/free with sleep accepted (USD 0; 24/7 recorded as not met; no email; cold start about 1–2 min); C free/free with keep-alive (not viable: database suspended mid-month, still no email); D like B with the 2 GB instance (about USD 45/month) if R4 shows 512 MB is not enough or 3.04 load tests run on staging.

## R10 Availability monitor — Q-09

**Decision (confirmed, S3-02)**: A free external uptime monitor (for example UptimeRobot or Better Stack; A picks) on `/actuator/health/readiness`, keyword `UP`, every 5 minutes, with email alerts to A; its 7-day report is the evidence for AC-004-01.

**Rationale**: GitHub scheduled workflows run on a best-effort schedule (delays and dropped runs are documented) and store nothing across runs without artifacts, which CI does not publish.

**Alternatives considered**: GitHub cron probe (unreliable cadence, no history); Render's own metrics (no availability percentage on this tier).

## R11 Backups and restore

**Decision**: Rely on Neon's built-in restore window (Launch plan; length to re-check at provisioning, Free is 6 h) plus the rebuild path (empty database → first release migrates → seeding) timed against the 30-minute target. No extra backup job.

**Rationale**: Staging holds only synthetic, re-creatable data.

**Alternatives considered**: nightly `pg_dump` to an external store (needs storage and secrets for no business value).

## R12 Email and Google on staging

**Decision**: SMTP via Gmail app password on port 587 (team decision; `DMS_MAIL_*`), which needs the paid Render instance (F3). Google: A adds `https://<staging-origin>/api/auth/google/callback` as an authorized redirect URI and the origin as an authorized JavaScript origin in the existing Google client, then sets `DMS_GOOGLE_*`. Without them the endpoints answer `409 GOOGLE_NOT_CONFIGURED` (unchanged behaviour).

**Alternatives considered**: an HTTP mail API (code change); a separate Google client for staging (A may choose it; same settings).

## R13 Image registry visibility — Q-08

**Decision (confirmed, S3-02)**: Public GHCR package. The repository is public (F10) and the image holds no secret, so Render pulls without registry credentials.

**Alternatives considered**: private package plus a Render registry credential (a GitHub token with `read:packages` that A must create, store and rotate).

## R14 Staging URL — Q-06

**Decision (confirmed, S3-02)**: The default `https://<service-name>.onrender.com` address, with service name `dm-hust-staging`. A custom domain (BQ-03's shared parent domain) stays deferred with production.

**Rationale**: Free managed TLS; no DNS dependency; the single-origin image makes the subdomain split of BQ-03 unnecessary for staging.

## Questions raised by the plan (for the ask sheet)

| ID | Question | Draft answer |
| --- | --- | --- |
| Q-06 | Staging address | `dm-hust-staging.onrender.com`, no custom domain |
| Q-07 | Rate limit behind the proxy | `DMS_TRUSTED_PROXIES=127.0.0.1`, registration limit 100/h on staging; Caddy fix as a gated task |
| Q-08 | GHCR package visibility | public |
| Q-09 | Uptime monitor | free external monitor, 5-minute checks, alerts to A |
| Q-10 | Finance and Maintenance demo accounts | admin creates them through the API with plus-addresses of a team mailbox; A sets their demo passwords once by hand |
| Q-11 | Region | Singapore for Render and Neon |
| Q-12 | Evidence for deploy-only ACs under §IX | link the workflow run in `delivery_links` with `evidence_url`; the AC stays `in_progress` until the checker learns CD evidence (a `tools/` change for the lead) |
| Q-13 | `AC-S1-F01-010-02` (deferred) and AC-S3-F23-001-02 say the same thing on Render | mark the old AC `superseded` by the new one (needs PO/BA confirmation; proposed in `registry.proposed-delta.json`, not applied) |
