# S3-F23 — Deploy to the staging environment (Heroku)

**Feature branch** `docs/s3-f23-staging-deploy` · **Created** 2026-12-30 · **Feature directory** `specs/023-s3-staging-deploy/` · **Status** ACCEPTED (revision 4, 2026-12-31): A replaced Render + Neon by the existing Heroku app ([S3-03]). All 19 ACs stay `ready` ([S3-02] `## Effect`); only AC-S3-F23-006-01 is reworded.

**Input**: WBS 3.05, "Deploy to staging environment" (`backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, row `2,3.05,`). Deliverable: "Staging URL (HTTPS); CI/CD deployment log; DB seed data". Acceptance: "Automated CI/CD deployment; Server online 24/7; Pre-loaded demo data".

**Owner** A, by delegation ([S3-01] Sprint 3 assignment, 2026-12-30). Platform: the Heroku app `dm-hust` under the `shared-dev` profile ([S3-03], which replaces "Render + Neon (Recommended)" of [S3-01]). Agents write configuration and workflows; A sets the secrets in the dashboards ([S3-01] `## Sprint 3 features`).

The team, the lecturer and UAT testers need one stable, public HTTPS address where the latest merged DMS can be tried with realistic demo data, without building anything locally. Every merge to `main` should reach that address automatically, and the team should be able to show from a log which commit is running and that it passed basic checks.

## Approval status

| Approval | Status | Evidence |
| --- | --- | --- |
| Assignment of 3.05 to A as S3-F23 | RELAYED DECISION (user, 2026-12-30) | [S3-01] |
| Hosting platform: Render + Neon, A provisions accounts and secrets | SUPERSEDED on 2026-12-31 | [S3-01], [S3-03] |
| Hosting platform: the Heroku app `dm-hust` only; it holds no real people's data | RELAYED DECISION (user, 2026-12-31: "1. đồng ý 2. ko 3. gói free mặc định") | [S3-03] |
| Hosting deferred in Sprint 1 | CONFIRMED DECISION, now lifted for staging by [S3-01] | [BA1] `| BQ-14 |` |
| Every deployment environment sets `DMS_CORS_ALLOWED_ORIGINS` | RELAYED DECISION ("Đúng") | `ask-s2-f15.md` CORS-1 (root, untracked); to be recorded |
| Answers to `ask-s3-f23.md` (Q-01 to Q-14): every recommended option | RELAYED DECISION (user, 2026-12-30: "tôi đồng ý tất cả phương án đề xuất trong các file md này") | [S3-02] |
| Approval of this specification: all 19 ACs `ready` (G4 PASS); G2 not applicable; early tasks allowed | RELAYED DECISION (user, 2026-12-30: "Tất cả AC (Recommended)") | [S3-02] `## Effect` |

Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification; that decision is [S3-02] `## Effect`.

## Clarifications

The agent could not ask the user, so each answer below was first adopted as a draft. **A confirmed every one of them on 2026-12-30** ([S3-02]: "tôi đồng ý tất cả phương án đề xuất"). The questions are quoted verbatim in [S3-02] `### Sheet S3-F23`.

### Session 2026-12-31

- Q: Why build a separate staging when every merge already deploys to Heroku? → A ([S3-03]): **Heroku is the staging environment; Render and Neon are dropped.** This replaces the answers to Q-01 (platform and cost) and Q-02 below, and the plan-level Q-06 (address), Q-08 (image registry) and Q-11 (region). The availability target of Q-04 is unchanged.
- Q: Does the Heroku app hold real people's data? → A: no, so demo data may be loaded there.
- Q: Which dyno plan? → A: "gói free mặc định" (the default free plan). The app actually runs one Basic dyno, which does not sleep, and Postgres Essential-0, about USD 12 a month in total (read with the Heroku CLI on 2026-12-31, [S3-03] Open points).

### Session 2026-12-30 (Q-01 and Q-02 superseded by the session above)

- Q: Which hosting tier should staging use, and therefore what does "Server online 24/7" mean? (Q-01) → A (CONFIRMED by A, [S3-02]): **Option B — an always-on paid Render instance (0.5 CPU, 512 MB, about USD 7/month) with Neon on the pay-as-you-go Launch plan (about USD 20/month for a 0.25 CU compute running all month), about USD 27/month in total.** Reason: the application's scheduled jobs query the database every 30 to 60 seconds whenever it runs, so an always-on application keeps the database compute awake about 730 hours a month; Neon Free allows 100 CU-hours a month (400 hours at 0.25 CU) and then suspends the database until the next month. Render Free sleeps after 15 minutes without inbound traffic, takes about a minute to wake, has 0.1 CPU, and blocks outbound ports 25, 465 and 587 (Gmail SMTP). Alternatives: A — Render Free + Neon Free, USD 0, sleep accepted and recorded as a deviation from "24/7", no email; C — free tiers with a keep-alive ping, not viable (Neon quota runs out mid-month, Render's 750 free hours are almost all used, still no email). Prices and limits were read from the providers' pages on 2026-12-30 and must be re-checked when provisioning.
- Q: What happens to the Heroku deployment that already runs on every merge to `main`? (Q-02) → A (CONFIRMED by A, [S3-02]): **Option A — leave it untouched in Sprint 3.** Staging on Render is a separate environment with its own workflow, its own concurrency group and its own GitHub environment `staging`. Retiring Heroku (and editing the locked [DEPLOY-T]) is a later decision for A once staging has passed its first 7-day probe window.
- Q: How should the demo data be loaded into staging? (Q-03) → A (CONFIRMED by A, [S3-02]): **Option A — an idempotent seeding script that drives the public HTTP API as the real actors (bootstrap administrator, seeded staff, self-registering students), started by hand from a pipeline job that targets only the staging URL.** Reason: every record passes the same validation, authorization, password hashing and audit as real use; nothing is coupled to table layouts; nothing is added to the immutable migration history; and a migration can never seed production by accident. Rejected: B — Liquibase `context="sample"` changesets (Liquibase runs every changeset when no context is given, so one wrong setting seeds any environment; rows bypass domain rules and audit; corrections need new changesets forever); C — a SQL script run with `psql` (bypasses domain rules and audit, breaks on schema changes).
- Q: What availability target and first-response bound should staging meet? (Q-04) → A (CONFIRMED by A, [S3-02]): **99% of 10-minute readiness probes `UP` over 7 days, excluding announced deploy windows; sign-in page usable within 10 seconds after an hour without traffic.** Under Option A of Q-01 the bound would become 120 seconds and the 24/7 criterion would be recorded as not met.
- Q: Which optional features are switched on in staging? (Q-05) → A (CONFIRMED by A, [S3-02]): **Staging uses the same settings as `main`'s `application.yml`** (clearance and notification consumers on; the three Finance correction write routes off). Email and Google sign-in are on when A has set their settings. A can switch a Finance route on for a demo through its environment setting, without a code change.

## Source references

| Tag | Path | Note |
| --- | --- | --- |
| [CSV] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` | row `2,3.05,` |
| [S3-01] | `backend/docs/reviews/sprint3/01-approval-record-s3.md` | Sprint 3 assignment |
| [S3-02] | `backend/docs/reviews/sprint3/02-approval-record-s3.md` | A's answers to the Sprint 3 question sheets; G4 for S3-F23 |
| [S3-03] | `backend/docs/reviews/sprint3/03-approval-record-s3.md` | Heroku replaces Render + Neon |
| [BA1] | `backend/docs/reviews/sprint1/01-ba-decisions.md` | BQ-03, BQ-10, BQ-14, §3.2, §3.3, AR-3 |
| [DEPLOY-T] | `backend/docs/deployment.technical.md` | locked source; describes the Heroku `shared-dev` deploy that runs today |
| [DEPLOY-B] | `backend/docs/deployment.business.md` | locked source; "Use synthetic test data" |
| [REG] | `docs/traceability/registry.json` | `US-S1-F01-010`, `AC-S1-F01-010-01` (implemented), `AC-S1-F01-010-02` (deferred, BQ-14) |
| [CONST] | `.specify/memory/constitution.md` | §III Bootstrap and seeds; §V; §IX |
| [MIG] | `backend/src/main/resources/db/changelog/README.md` | append-only; `context="sample"`; single first instance |

## Current state (grounded, 2026-12-30)

- One image, built from the root `Dockerfile`: backend JAR, built frontend and a Caddy proxy in one container, non-root user `10001`, listening on `$PORT`. The browser sees a single origin. CI's `image-smoke` job builds and Trivy-scans it and runs `ContainerImageIT` on pull requests (`AC-S1-F01-010-01`, implemented).
- `.github/workflows/heroku-deploy.yml` already deploys every tip-of-`main` commit to Heroku (`dm-hust`, GitHub environment `heroku`) under the `shared-dev` profile and waits for readiness. Since [S3-03] this app is staging. [DEPLOY-T] describes it.
- `AC-S1-F01-010-02` (smoke check on Render Free + Neon Free, recording readiness, docs, `/api/rooms` 401 and the deployed SHA) is `deferred` under BQ-14.
- The `shared-dev` profile makes OpenAPI and Swagger public and allows the env-driven staff seed (`StaffSeedRunner`, AR-3). It sets no CORS origin.
- Liquibase runs at application start. No changeset carries `context="sample"`, and no profile sets Liquibase contexts.
- Nine scheduled jobs poll the database every 30 to 600 seconds while the application runs.

## Scope

In scope: the staging environment on Heroku (web dyno and Heroku Postgres); the automated path from a merge on `main` to a running staging release; post-deploy smoke evidence; migrations on deploy; a synthetic demo data set and the way it is loaded; availability monitoring; backup and restore of staging data; the operator runbook and the manual checklist for A; the cost and free-tier limits.

Out of scope:

- creating accounts, services or secrets in Heroku, Google or Gmail (A does this by hand);
- a production environment and its domain (still deferred, BQ-14);
- changing business behaviour, HTTP contracts or the schema;
- load and acceptance testing (3.04, S3-F22), which may use staging;
- edits to locked sources under `backend/docs/` (an authorized person updates [DEPLOY-T] and re-locks it);
- a second hosting platform.

**Personas**

- Operator (A): owns the Heroku app settings, sets secrets, triggers seeding, reads deploy logs.
- Team member, lecturer, UAT tester: opens the staging URL and signs in with demo accounts.
- CI/CD pipeline: builds, releases and checks each tip-of-`main` commit.

## User Scenarios & Testing *(mandatory)*

### User Story 1 — Every merge to main reaches staging automatically, with evidence (Priority: P1)

**US-S3-F23-001.** As the Operator, I want each commit that becomes the tip of `main` to be released to the staging URL without manual steps, and a log that shows which commit runs and that it passed basic checks, so that the team always tests the latest merged code.

**Why this priority**: It is the deliverable "Staging URL (HTTPS); CI/CD deployment log" and the acceptance "Automated CI/CD deployment". Nothing else is useful without it.

**Independent Test**: Merge a trivial commit to `main`; watch the pipeline release it; open the staging URL; compare the reported commit with the merge commit; read the recorded smoke evidence.

#### AC-S3-F23-001-01 · Tip of main is released to staging automatically · `ready`

Given A has provisioned the staging service and its secrets, when a commit becomes the tip of `main`, then the pipeline builds the root image for that exact commit and releases it to staging with no manual step; a commit that is no longer the tip of `main` when its release step starts is not released.

#### AC-S3-F23-001-02 · Post-deploy smoke evidence · `ready`

Given a staging release has started, when the pipeline's smoke check runs against the staging URL, then the deployment log records all of the following, separately from JUnit results: readiness returns HTTP 200 with `UP`; the API documentation is reachable; an unauthenticated `GET /api/rooms` returns 401; the commit SHA reported by the running release equals the released commit. Any one failing fails the run. (Proposed successor of `AC-S1-F01-010-02`.)

#### AC-S3-F23-001-03 · A failed release leaves the previous one serving · `ready`

Given a running staging release, when a new release fails to start, fails readiness or fails the smoke check, then the pipeline run fails and names the failing check without printing any secret, and the previously running release keeps serving requests.

#### AC-S3-F23-001-04 · HTTPS only, single origin · `ready`

Given the staging URL, when a browser uses the application, then every page and API call is served over HTTPS with a valid certificate; session cookies carry `Secure`; and the configured allowed browser origin is exactly the staging origin (never `*`).

#### AC-S3-F23-001-05 · No secret in the repository, the image or the log · `ready`

Given the staging configuration, when the repository, the built image and the deployment log are inspected, then no secret value (database password, signing keys, SMTP password, OAuth client secret, deploy hook, admin or demo passwords) appears in any of them; settings are read from the hosting environment only, and a missing required setting stops startup with a message naming the setting, never its value.

---

### User Story 2 — Schema changes are applied safely on deploy (Priority: P1)

**US-S3-F23-002.** As the Operator, I want each release to bring the staging database to the release's schema by itself, safely, so that staging never needs manual database work and never ends half-migrated.

**Why this priority**: A release that cannot migrate is a broken staging; demo data depends on the schema.

**Independent Test**: Deploy to an empty database; deploy a release that adds a changeset; deploy a release whose changeset fails; inspect the migration history and the serving release each time.

#### AC-S3-F23-002-01 · First release creates the schema and the first administrator once · `ready`

Given an empty staging database and the bootstrap administrator settings, when the first release starts, then the migrations create the whole schema, the initial System Administrator is created once and audited, and a later restart or release neither re-creates it nor repeats any migration.

#### AC-S3-F23-002-02 · Only new migrations run; a failing one is not left half-applied · `ready`

Given a staging database at release N, when release N+1 starts, then only its new changesets are applied, each completely or not at all; if one fails, release N+1 does not become live, the migration history records no partial changeset, and release N keeps serving.

#### AC-S3-F23-002-03 · Migrations never create demo rows · `ready`

Given any environment, including staging, when the migrations run with the configuration the application ships with, then no demonstration or sample row is created by a migration; demo data enters only through the explicit seeding path of US-S3-F23-003.

---

### User Story 3 — Staging is pre-loaded with realistic, synthetic demo data (Priority: P2)

**US-S3-F23-003.** As a team member or UAT tester, I want staging to hold realistic demo data for every role, so that I can walk through the main flows (sign-in, profiles, buildings and rooms, applications, assignments, billing, notices) right after opening the URL.

**Why this priority**: It is the deliverable "DB seed data" and the acceptance "Pre-loaded demo data", needed for the demo and UAT, but it depends on US 1 and 2.

**Independent Test**: Seed a freshly migrated staging database; sign in as each demo persona; check the counts in `data-model.md`; seed again and check nothing doubled; point the seeding at a non-staging target and check it refuses.

#### AC-S3-F23-003-01 · Demo data set covers every role and the main flows · `ready`

Given a migrated staging database, when the Operator runs the seeding, then the demo data set of `data-model.md` exists: at least one active account per staff role, students in each profile state, buildings, room types and rooms, and the records that let each Sprint 2 flow be shown whose routes are enabled on staging (a flow whose routes are off is reported as skipped, never faked); every demo account can sign in with its demo credentials.

#### AC-S3-F23-003-02 · Only synthetic personal data · `ready`

Given the demo data set, when it is inspected, then every person is fictional: names are invented, email addresses use a reserved non-deliverable domain, and student numbers, phone numbers and identity numbers are visibly synthetic; no real person's data appears.

#### AC-S3-F23-003-03 · Seeding is repeatable · `ready`

Given staging already holds the demo data, when the seeding runs again, then it completes without error and creates no duplicate.

#### AC-S3-F23-003-04 · Seeding is refused outside staging · `ready`

Given a target that is not the configured staging environment (a production profile, a local database, or any other URL), when the seeding is started against it, then it refuses before writing anything and says why.

#### AC-S3-F23-003-05 · Demo credentials stay out of the repository · `ready`

Given the demo accounts, when the repository and the pipeline logs are inspected, then no demo password appears; demo passwords come from the hosting or pipeline secrets and A gives them to the team out of band.

---

### User Story 4 — Staging is reachable around the clock and recoverable (Priority: P2)

**US-S3-F23-004.** As a tester, I want staging to answer whenever I open it, and as the Operator I want to restore it quickly if its data is damaged, so that demos and UAT are not blocked by the environment.

**Why this priority**: It is the acceptance "Server online 24/7", read here as "always on, no sleep" (Q-01, confirmed).

**Independent Test**: Run the uptime probe for seven days and read its record; restore staging data from the provider's history or rebuild it and time it.

#### AC-S3-F23-004-01 · Availability is measured and meets the agreed target · `ready`

Given the staging tier agreed in Q-01, when an external probe checks readiness at least every 10 minutes for 7 consecutive days, then the probe record shows at least 99% of probes `UP`, excluding announced deploy windows (Q-04, confirmed), and the probe log is kept as evidence.

#### AC-S3-F23-004-02 · First response after a quiet period · `ready`

Given staging has received no traffic for at least one hour, when a tester opens the staging URL, then the sign-in page is usable within 10 seconds (Q-04, confirmed).

#### AC-S3-F23-004-03 · Data can be restored or rebuilt · `ready`

Given staging data is damaged, when the Operator follows the runbook, then staging is back with the demo data set within 30 minutes, either by restoring to a point inside the provider's history window or by rebuilding (migrations plus seeding) on an empty database.

---

### User Story 5 — Email and Google sign-in work on staging (Priority: P3)

**US-S3-F23-005.** As a tester, I want credential and recovery emails and Google sign-in to work on staging when A has configured them, so that the Sprint 2 account flows can be demonstrated end to end.

**Why this priority**: Useful for UAT of S2-F12, but the rest of staging works without it (a failed mail is audited and never undoes the change).

**Independent Test**: Trigger a password-reset email to a team-controlled mailbox; complete a Google sign-in on the staging URL.

#### AC-S3-F23-005-01 · Email leaves staging · `ready`

Given A has set the SMTP settings (Gmail app password, port 587) on staging, when a staff password reset or a forgot-password request is made for an account whose address is a team-controlled mailbox, then the email arrives and its link points to the staging origin.

#### AC-S3-F23-005-02 · Google sign-in round trip on the staging origin · `ready`

Given A has registered the staging callback in the Google client and set the Google settings, when a signed-in user links Google and later signs in with it, then the callback completes on the staging origin and redirects to the staging frontend's result page; without the Google settings, the start endpoints answer 409 `GOOGLE_NOT_CONFIGURED`.

---

### User Story 6 — The Operator can run staging from a runbook (Priority: P3)

**US-S3-F23-006.** As the Operator, I want one runbook that lists every manual step, every setting by name, the limits and the monthly cost, so that I can build staging from zero and keep it running without reading the pipeline code.

**Independent Test**: A follows the runbook on fresh accounts and reaches a smoke-passing staging without asking an agent.

#### AC-S3-F23-006-01 · Runbook is complete · `ready`

Given fresh Heroku and GitHub settings, when A follows the runbook, then every required setting is named (never valued), every dashboard step is listed in order, and the runbook states the plan tier, its known limits (sleep, compute and storage quotas, blocked ports, memory) and the expected monthly cost.

### Edge Cases

- Two merges land within minutes: only the newer tip is released; the older run stops before release (AC-001-01).
- The database is unreachable when a release starts: startup waits within the connection timeout and readiness reports the database (AC-001-02, 004-02).
- A failed release is rolled back but its successful changesets stay: a changeset must not break the previous release (runbook §4).
- Heroku stops the old release before the new one is ready (no preboot on Eco or Basic dynos): each release interrupts staging, and a failed one lasts until the automatic rollback is ready. AC-001-03 is therefore not fully met on these plans ([S3-03] Open points).
- An Eco dyno sleeps after 30 minutes without traffic: the external monitor keeps it awake (AC-004-01, 004-02; runbook §5).
- The mail server refuses or is unreachable: email fails and is audited, the action still succeeds (AC-005-01).
- All requests reach the backend through the proxy, so per-address rate limits (registration, recovery) may see one shared address (plan, Q-07).
- The seeding is run while a release is migrating: it waits for readiness first (AC-003-01).
- A secret is rotated in the dashboard: the service restarts; a rotated JWT key signs out every session (runbook).

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The pipeline MUST release each tip-of-`main` commit to staging automatically and MUST NOT release a superseded commit. (AC-001-01)
- **FR-002**: The pipeline MUST run a post-deploy smoke check (readiness, docs, `/api/rooms` 401, deployed SHA) and record it in the deployment log, separate from JUnit. (AC-001-02)
- **FR-003**: A failed release MUST leave the previous release serving and MUST fail the run without exposing secrets. (AC-001-03, 001-05)
- **FR-004**: Staging MUST be served over HTTPS only, with `Secure` cookies and an explicit allowed origin equal to the staging origin. (AC-001-04)
- **FR-005**: No secret value MAY appear in the repository, the image or any log. (AC-001-05)
- **FR-006**: Each release MUST apply pending migrations by itself, completely or not at all, and MUST NOT go live when a migration fails. (AC-002-01, 002-02)
- **FR-007**: No migration MAY create demo rows in any environment. (AC-002-03)
- **FR-008**: The Operator MUST be able to load the demo data set on demand; the loading MUST be repeatable, MUST use synthetic data only, and MUST refuse any target other than staging. (AC-003-01 to 003-05)
- **FR-009**: Staging availability MUST be probed externally at least every 10 minutes and recorded; target 99% weekly and a 10-second first response (Q-01 and Q-04, confirmed). (AC-004-01, 004-02)
- **FR-013**: Staging MUST run with the same feature settings as `main`'s shipped configuration, except the settings that are environment-specific by nature (origin, database, secrets, pool size) and the proxy/rate-limit settings of Q-07 (confirmed: trusted proxy `127.0.0.1`, registration limit 100 per hour); optional features are switched by environment setting only (Q-05, confirmed).
- **FR-010**: The runbook MUST describe restore and rebuild within 30 minutes. (AC-004-03)
- **FR-011**: Email and Google sign-in MUST work on staging when configured, with links and callbacks on the staging origin. (AC-005-01, 005-02)
- **FR-012**: The runbook MUST name every setting and manual step and state limits and cost. (AC-006-01)

### Key Entities

- **Staging environment**: one web service (the root image) plus one PostgreSQL database; has a public HTTPS origin, a plan tier, settings by name.
- **Release**: one image built from one commit, with its SHA, its smoke evidence and its outcome.
- **Smoke evidence**: per release, the four checks with their results, the commit, the time and the run link.
- **Demo data set**: the synthetic accounts and records loaded by the seeding (detail in `data-model.md`).
- **Probe record**: periodic readiness results over time.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A merge to `main` is live on staging, with passing smoke evidence, within 20 minutes in at least 9 of 10 merges.
- **SC-002**: Over a 7-day window, at least 99% of availability probes find staging up (Q-04, confirmed).
- **SC-003**: A tester who opens the staging URL can sign in as any demo persona and reach that persona's home screen on the first attempt.
- **SC-004**: A damaged staging returns with the demo data set within 30 minutes.
- **SC-005**: Zero secret values found by a search of the repository, the image layers and the deployment logs.
- **SC-006**: A can rebuild staging from zero by following the runbook alone.

## Assumptions

- The `shared-dev` profile is reused for staging; no new Spring profile is added (it already makes the docs public and allows the env-driven staff seed, both wanted on staging).
- The single-origin image is reused unchanged in behaviour, so no CORS preflight occurs; `DMS_CORS_ALLOWED_ORIGINS` is still set to the staging origin (CORS-1).
- The default `*.herokuapp.com` address is the staging URL until a custom domain is decided.
- A holds the role that provisions the platforms and is the only one who sets secrets ([S3-01]).
- CONFIRMED ([S3-03]): Heroku is the only staging environment; Q-01 (platform) and Q-02 of [S3-02] no longer apply.
- CONFIRMED (Q-03, [S3-02]): demo data is loaded by an API-driven, idempotent seeding script started by hand against staging only.
- CONFIRMED (Q-04, Q-05, [S3-02]): availability target 99% weekly, 10-second first response; staging settings equal `main`'s.
