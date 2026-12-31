---
description: "Task list for S3-F23 — Deploy to the staging environment (Render + Neon)"
---

# Tasks: S3-F23 — Deploy to the staging environment (Render + Neon)

> **Superseded in part (2026-12-31, record S3-03, `backend/docs/reviews/sprint3/03-approval-record-s3.md`):** staging is the Heroku app `dm-hust`. Everything below about Render, Neon, GHCR, `render.yaml` and `staging-deploy.yml` is history. Current: `contracts/deployment-pipeline.md`, `contracts/deployment-configuration.md` and `deploy/staging/README.md`.

**Input**: `specs/023-s3-staging-deploy/` (`spec.md` rev. 2, `plan.md`, `research.md`, `data-model.md`, `contracts/`, `quickstart.md`)

**Status**: Ready. A's answers are recorded in S3-02 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`); all 19 ACs are `ready`. Tasks marked **(may start early)** are purely technical, change no business behaviour, and do not depend on a pending answer ([S3-01] "Purely technical parts that change no business behaviour may proceed"). Tasks marked **(manual, A)** are done by A in a dashboard; agents never create accounts or handle secret values.

**Tests**: The spec's ACs are verified by a JUnit assertion where the behaviour lives in the image (`ContainerImageIT`, `MigrationIT`), by Python unit tests for the seeding script, and by CD evidence (smoke summary, monitor report) for deployed behaviour (TRACEABILITY_CONTRACT rule 10; Q-12).

**Traceability**: every new file carries a `TRACE: US-S3-F23-… AC-S3-F23-…` comment; every new JUnit method a method-level `@Tag("AC-S3-F23-…")`. `docs/traceability/registry.json` is updated in the implementation PR from `registry.proposed-delta.json`, only after the S3 ID formats ([S3-01], branch `chore/s3-kickoff`) are on `main`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an incomplete task)
- **[USn]**: user story `US-S3-F23-00n` of `spec.md`

---

## Phase 1: Setup

- [x] T001 Confirm `chore/s3-kickoff` (record [S3-01], S3 ID formats) is merged to `main`, then rebase `docs/s3-f23-staging-deploy` and re-run `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` from the repository root
- [x] T002 Record A's answers to `ask-s3-f23.md` verbatim in the next free record under `backend/docs/reviews/sprint3/` (an authorized human commits it; the agent drafts only), then update `specs/023-s3-staging-deploy/spec.md` Clarifications from DRAFT to the recorded answers and adjust any AC the answers change
- [x] T003 [P] Create directories `deploy/render/` and `deploy/staging/seed/tests/` with a short `deploy/staging/seed/README.md` stating "synthetic demo data for staging only; never run against production" **(may start early)**

---

## Phase 2: Foundational (blocks every story)

- [x] T004 Measure the image under `docker run --memory=512m --cpus=0.5` through start-up and a short browse as in `specs/023-s3-staging-deploy/quickstart.md` §2; record peak memory and start-up time in `specs/023-s3-staging-deploy/research.md` R4 **(may start early)**
- [x] T005 Only if T004 peaks above about 470 MB: read `DMS_JAVA_MAX_RAM_PERCENTAGE` (default `70.0`, so Heroku and `ContainerImageIT` keep today's value) in `deploy/railway/entrypoint.sh`, document it in `backend/README.md` "Container runtime", and re-run `ContainerImageIT`; otherwise mark this task not needed with the T004 numbers
- [x] T006 **Not needed since S3-03.** ~~(manual, A) Provision the accounts that need no image: Neon project, database and role (Q-01, Q-11); Render workspace; GitHub environment `staging` with variable `STAGING_URL` (known once the Render service name is reserved, Q-06); uptime-monitor account (Q-09). The Render service itself, `RENDER_DEPLOY_HOOK_URL` and the GHCR package visibility follow in T014 after the first image push~~
- [x] T007 [P] Write `render.yaml` (Render Blueprint): one web service `dm-hust-staging`, `runtime: image`, image `ghcr.io/phucuwu/dm-hust:sha-<placeholder>` documented as replaced by the pipeline, plan and region as answered in Q-01/Q-11, `healthCheckPath: /actuator/health/readiness`, `numInstances: 1`, auto-deploy off, and every variable of `contracts/deployment-configuration.md` — secrets with `sync: false`, non-secrets with their fixed value (`SPRING_PROFILES_ACTIVE: shared-dev`, `DMS_DB_POOL_MAX_SIZE: "5"`, `DMS_TRUSTED_PROXIES: 127.0.0.1`, `DMS_REGISTRATION_RATE_LIMIT: "100"`) or `sync: false` where the value depends on the origin; a header comment forbidding `DATABASE_URL`; `# TRACE: US-S3-F23-001 US-S3-F23-002 AC-S3-F23-001-04 AC-S3-F23-001-05` **(Foundational: needed by T014; moved from US2 by analyze finding H1)**

---

## Phase 3: User Story 1 — Every merge to main reaches staging automatically, with evidence (P1) 🎯 MVP

**Goal**: tip-of-`main` → built, scanned, pushed, released, smoke-checked, with the evidence in the run summary.

**Independent test**: merge a trivial commit; the run is green within 20 minutes; the summary shows four PASS rows with the merge SHA (`quickstart.md` §3–§4).

- [x] T008 [P] [US1] In `Dockerfile` final stage add `ARG DMS_BUILD_SHA=unknown`, write `/app/site/version.json` as `{"commit":"<DMS_BUILD_SHA>"}` before `USER 10001:10001`, and add `LABEL org.opencontainers.image.revision=$DMS_BUILD_SHA`; keep the ARG after the cached build stages so layer caching is unchanged (`contracts/deployment-pipeline.md` `/version.json`) **(may start early)**
- [x] T009 [P] [US1] In `deploy/railway/Caddyfile` add `header /version.json Cache-Control "no-store"` inside the `@page` route, without changing any other route **(may start early)**
- [x] T010 [US1] In `backend/src/test/java/vn/edu/hust/dmhust/platform/ContainerImageIT.java` add a method tagged `@Tag("AC-S3-F23-001-02")` asserting `GET /version.json` returns 200, `Content-Type` JSON, `Cache-Control: no-store`, and a `commit` equal to the build argument the test passes (or `unknown` when it passes none); update the image build in the test and in `.github/workflows/backend-ci.yml` `image-smoke` to pass `--build-arg DMS_BUILD_SHA=${{ github.sha }}` without removing any step (depends on T008, T009) **(may start early)**
- [x] T011 [P] [US1] Write `deploy/staging/smoke.sh` exactly per `contracts/deployment-pipeline.md` §`deploy/staging/smoke.sh`: four checks (readiness 200 `UP`; `/v3/api-docs` 200 and `/swagger-ui/index.html` 200; unauthenticated `GET /api/rooms` 401; `/version.json` commit equals argument 2), `--max-time 10`, `PASS|FAIL` lines, summary table appended to `$GITHUB_STEP_SUMMARY` when set, exit 0/1/2; `set -euo pipefail`; no secret read **(may start early)**
- [x] T012 [US1] Write `.github/workflows/staging-deploy.yml` per `contracts/deployment-pipeline.md`: triggers `push: main` and `workflow_dispatch`; permissions `contents: read`, `packages: write`; concurrency group `staging`, `cancel-in-progress: false`; environment `staging` with `url: ${{ vars.STAGING_URL }}`; tip check (copy the query from `.github/workflows/heroku-deploy.yml`); `docker buildx build --platform linux/amd64 --build-arg DMS_BUILD_SHA=$GITHUB_SHA --load`; Trivy image scan with `aquasecurity/trivy-action@v0.36.0`, `severity: CRITICAL,HIGH`, `ignore-unfixed: true`, `exit-code: 1`; GHCR login with `GITHUB_TOKEN`; push `ghcr.io/phucuwu/dm-hust:sha-$GITHUB_SHA`; second tip check; deploy hook call with URL-encoded `imgURL`, hook never echoed; poll `/version.json` every 15 s up to 20 min; run `deploy/staging/smoke.sh`; `# TRACE: US-S3-F23-001 AC-S3-F23-001-01 AC-S3-F23-001-02 AC-S3-F23-001-03 AC-S3-F23-001-05` header (depends on T008, T011)
- [x] T013 [US1] Lint `.github/workflows/staging-deploy.yml` (and later `staging-seed.yml`, T022) with `actionlint` (or `npx --yes action-validator`) locally and fix findings; confirm `.github/workflows/heroku-deploy.yml` is byte-identical to `origin/main` (DRAFT Q-02)
- [x] T014 **Not needed since S3-03.** ~~[US1] (manual, A) After the first `staging-deploy.yml` run has pushed `ghcr.io/phucuwu/dm-hust:sha-<sha>` (it fails at the hook step until this task is done): set the GHCR package visibility (Q-08), create the Render service from `render.yaml` (Blueprint) with that tag, fill every `sync: false` value, copy the service's deploy hook into the `staging` environment secret `RENDER_DEPLOY_HOOK_URL`, then re-run the workflow (depends on T006, T012, T007)~~
- [ ] T015 [US1] After T014: copy the run link and summary into a redacted evidence note `specs/023-s3-staging-deploy/evidence/first-release.md` (commit, run URL, four results, UTC time; no log excerpts containing headers or cookies), plus the AC-S3-F23-001-04 checks of `quickstart.md` §7: `curl -sI http://<host>/` answers a redirect to `https://`, the certificate is valid, and the session cookie set by sign-in carries `Secure` and `HttpOnly` (cookie names only, never values)

**Checkpoint**: US1 delivers the staging URL and the CI/CD deployment log.

---

## Phase 4: User Story 2 — Schema changes are applied safely on deploy (P1)

**Goal**: releases migrate staging by themselves, completely or not at all.

**Independent test**: first release on an empty Neon database creates the schema and the administrator once; `MigrationIT` stays green (`quickstart.md` §3, §5).

- [x] T016 [P] [US2] Add method-level `@Tag("AC-S3-F23-002-01")`, `@Tag("AC-S3-F23-002-02")` and `@Tag("AC-S3-F23-002-03")` to the existing `MigrationIT` methods that already prove fresh-database creation, partial-failure rollback and `defaultMigrationsCreateNoSampleRows` in `backend/src/test/java/vn/edu/hust/dmhust/platform/persistence/MigrationIT.java`, and a bootstrap-once assertion tag where an existing test proves it (no new assertion invented; if none proves "administrator created once across restarts", add one); run `./mvnw spotless:apply` then the class
- [x] T017 [US2] Write the "Migrations on staging" section of `deploy/staging/README.md`: one instance; Liquibase at start-up; the zero-downtime overlap rule from research R6 (expand, release, contract); what a failed changeset looks like in the Render log and that the previous release keeps serving

**Checkpoint**: US1 + US2 = a self-migrating, automatically deployed staging.

---

## Phase 5: User Story 3 — Staging is pre-loaded with realistic, synthetic demo data (P2)

**Goal**: one manual run loads the data set of `data-model.md`; re-runs are no-ops; any non-staging target is refused.

**Independent test**: `quickstart.md` §6.

- [x] T018 [P] [US3] Read the current request rules for registration, student profile, building, room type, room, intake and application in `specs/*/contracts/` and the matching request DTOs under `backend/src/main/java/vn/edu/hust/dmhust/modules/*/api/`, and fix in `deploy/staging/seed/demo_dataset.json` synthetic values that pass them: invented Vietnamese names; emails `<given>.<family>.<n>@example.com`; "a visibly synthetic pattern (for example a `2099` year prefix, phone `0900 000 xxx`)"; counts exactly as `data-model.md` (30 students: 4 not submitted, 4 pending, 2 rejected, 20 approved; 2 buildings; 3 room types; 40 rooms incl. 1 UnderMaintenance; 1 intake; 16 applications: 8 approved, 4 pending, 2 rejected, 2 withdrawn; 8 assignments: 6 checked in, 2 reserved); no password field **(may start early)**
- [x] T019 [US3] Write `deploy/staging/seed/seed_staging.py` (Python 3.11 standard library only) per `contracts/seeding-cli.md`: arguments, the five guards before any write (exit 3), CSRF via `GET /api/auth/csrf`, sign-in of administrator (initial → final password change on first use), env-seeded staff and students, look-up-before-create on the idempotency keys of `data-model.md`, `exists|created|skipped` log lines, skip with reason when a route is off or missing, `--dry-run`, exit codes 0/1/2/3, never printing secrets or cookies; `# TRACE: US-S3-F23-003 AC-S3-F23-003-01 AC-S3-F23-003-02 AC-S3-F23-003-03 AC-S3-F23-003-04 AC-S3-F23-003-05` (depends on T018)
- [x] T020 [P] [US3] Write `deploy/staging/seed/tests/test_seed_staging.py` (`unittest`, local `http.server` fake): refuses mismatched `--expect-url`, `http://`, `localhost`/loopback/private hosts, readiness not `UP`, `/v3/api-docs` 403/404, missing secret (names only in output); second run against a fake that already holds every record issues no create request; no secret value appears in captured output **(may start early once T019's interface is fixed)**
- [x] T021 [US3] Decide with A where T020 runs in CI (Q-12 follow-up): a step `python3 -m unittest discover -s deploy/staging/seed/tests -p 'test_*.py'` added to `.github/workflows/staging-seed.yml` before the seeding step, and, if the lead agrees, to `backend-ci.yml`'s traceability job; adding a step never removes one
- [x] T022 [US3] Write `.github/workflows/staging-seed.yml` per `contracts/deployment-pipeline.md` §`staging-seed.yml`: `workflow_dispatch` with `dry_run` (default `true`), environment `staging`, `contents: read`, secrets passed as environment variables only to the seeding step, runs the unit tests first (T021) (depends on T019)
- [ ] T023 [US3] (manual, A) ~~Create the Finance Staff and Maintenance Staff demo accounts~~ (automated in T019: the administrator creates them through the API and the script sets `STAGING_DEMO_STAFF_PASSWORD`); run `staging-seed.yml` dry run, then real run; A hands demo credentials to the team out of band
- [ ] T024 [US3] Record the seeding evidence (run URL, `created`/`exists` counts, second-run all-`exists`) in `specs/023-s3-staging-deploy/evidence/seed.md` with no credential

---

## Phase 6: User Story 4 — Staging is reachable around the clock and recoverable (P2)

**Goal**: always-on staging with measured availability and a timed restore.

**Independent test**: `quickstart.md` §9–§10.

- [x] T025 [P] [US4] Write the "Availability" section of `deploy/staging/README.md`: chosen tier (Q-01), what "online 24/7" means for it, the monitor (Q-09) settings (URL `/actuator/health/readiness`, keyword `UP`, interval, alert to A), and how to export the 7-day report
- [x] T026 [P] [US4] Write the "Restore and rebuild" section of `deploy/staging/README.md`: Neon restore to a point inside the plan's window; rebuild via a new empty Neon branch → set `DB_URL` → redeploy → `staging-seed.yml`; target 30 minutes
- [ ] T027 [US4] (manual, A) Create the monitor; after 7 days export the report; time one rebuild; record both in `specs/023-s3-staging-deploy/evidence/availability.md` (percent, deploy windows excluded, cold-response time, rebuild minutes)

---

## Phase 7: User Story 5 — Email and Google sign-in work on staging (P3)

**Goal**: S2-F12 mail and Google flows work on the staging origin when configured.

**Independent test**: `quickstart.md` §11.

- [x] T028 [P] [US5] Write the "Email and Google" section of `deploy/staging/README.md`: Gmail app password on port 587 (needs the paid instance, research F3), `DMS_FRONTEND_BASE_URL`, the Google client's redirect URI `<origin>/api/auth/google/callback` and JavaScript origin, and the expected `409 GOOGLE_NOT_CONFIGURED` without them
- [ ] T029 [US5] (manual, A) Set `DMS_MAIL_*` and `DMS_GOOGLE_*`, register the redirect URI, then run the two checks of `quickstart.md` §11 and note the outcome (no message content, no address) in `specs/023-s3-staging-deploy/evidence/integrations.md`

---

## Phase 8: User Story 6 — The Operator can run staging from a runbook (P3)

**Goal**: A can rebuild staging from zero with the runbook alone.

**Independent test**: A follows `deploy/staging/README.md` on fresh accounts without asking an agent.

- [x] T030 [US6] Complete `deploy/staging/README.md` top sections: purpose and URL; the manual checklist (same items as `ask-s3-f23.md`, final answers applied); every setting by name from `contracts/deployment-configuration.md`; limits (sleep, compute and storage quotas, blocked ports, 512 MB, no disk, no shell); monthly cost table; secret rotation (JWT key rotation signs everyone out; use `DMS_JWT_PREVIOUS_SIGNING_KEY`); troubleshooting (`Missing required setting(s) <NAME>`, `DATABASE_URL` must stay unset, OOM)
- [x] T031 [P] [US6] Add a "Staging (Render + Neon)" pointer to `deploy/staging/README.md` under "Container runtime" in `backend/README.md`; do **not** edit `backend/docs/deployment.technical.md` (locked) — instead list the needed update (Render staging section; `DMS_RATE_LIMIT_KEY` in Host settings) in the PR description as a handoff for an authorized person

---

## Phase 9: Polish & cross-cutting

- [x] T032 Apply (stories and ACs applied on `docs/s3-f23-staging-deploy` with record S3-02; delivery and test links added on `feat/s3-f23-staging`) `specs/023-s3-staging-deploy/registry.proposed-delta.json` to `docs/traceability/registry.json` in the implementation PR (stories, ACs as recorded by T002, delivery and test links of files that now exist; `evidence_url` for CD runs per Q-12), and the `AC-S1-F01-010-02` change only if Q-13 is confirmed; run `trace.py validate --source-prefix backend/docs/ --strict`
- [ ] T033 Secret hygiene pass (AC-001-05): `git grep` for every secret *name* used in a value position, `docker history --no-trunc ghcr.io/phucuwu/dm-hust:sha-<sha>` free of `ENV`/`ARG` secrets, run logs reviewed by A for value prefixes; record "no hit" in `specs/023-s3-staging-deploy/evidence/secrets.md`
- [ ] T034 Run `./mvnw spotless:apply` and `./mvnw verify` in `backend/` (Docker; includes `ContainerImageIT`), `python3 -m unittest discover -s deploy/staging/seed/tests -p 'test_*.py'`, and the strict traceability validate; push and watch CI green
- [ ] T035 Run `quickstart.md` end to end on staging and tick each section in the PR description; open a follow-up issue for research R8's Caddy `trusted_proxies` fix (shared with Heroku) if Q-07 chose the interim setting

---

- [x] T036 [US1] Move staging to Heroku (S3-03): in `.github/workflows/heroku-deploy.yml` add the build SHA, the Trivy gate, the version wait, the smoke check and the automatic rollback; delete `.github/workflows/staging-deploy.yml` and `render.yaml`; move the smoke script and the runbook to `deploy/staging/`; point `.github/workflows/staging-seed.yml` at the Heroku URL; update `StagingDeploymentConfigTest`
- [ ] T037 [US1] After the first release with T036: check the smoke table, and exercise the rollback once on purpose (AC-S3-F23-001-03)
- [ ] T038 [US4] (manual, A) Read the dyno and Postgres plans on the app's Resources tab, add the missing Config Vars and the GitHub secrets (`deploy/staging/README.md` section 1)

## Dependencies & execution order

- Phase 1 → Phase 2 → stories. T002 (answers recorded) gates every task not marked "may start early".
- **US1** needs T008, T011 before T012; T014 needs T006, T012 (first image pushed) and T007; T015 needs T014.
- **US2** T016 is independent; T007 (`render.yaml`) moved to Phase 2 because T014 needs it.
- **US3** needs US1 live (seeding targets the running staging) and T018 → T019 → T022; T020 can be written against the fixed interface in parallel with T019.
- **US4**, **US5** need US1 live; their runbook sections ([P]) can be written any time.
- **US6** T030 after the other runbook sections; T031 any time.
- Polish after all stories.

Story order: US1 → US2 → US3 → (US4 ∥ US5) → US6.

## Parallel examples

- US1: T008, T009, T011 together; then T010 and T012.
- Phase 2: T004 ∥ T007. US2: T016 ∥ T017.
- US3: T018 ∥ T020 (interface from `contracts/seeding-cli.md`), then T019, T022.
- Runbook sections T017, T025, T026, T028 in parallel (one file: merge carefully, or write as separate drafts then join in T030).

## Implementation strategy

1. **Early, no decision needed**: T003, T004, T008–T011, T018, T020 (technical, no business behaviour; image remains backward compatible).
2. **MVP after A answers**: T002, T005, T006, T007, T012, T013, T014, T015, T016, T017 → staging URL + CI/CD deployment log (US1 + US2).
3. **Demo data**: US3.
4. **Operations**: US4–US6, then Polish.
