# Implementation Plan: S3-F23 — Deploy to the staging environment (Render + Neon)

> **Superseded in part (2026-12-31, record S3-03, `backend/docs/reviews/sprint3/03-approval-record-s3.md`):** staging is the Heroku app `dm-hust`. Everything below about Render, Neon, GHCR, `render.yaml` and `staging-deploy.yml` is history. Current: `contracts/deployment-pipeline.md`, `contracts/deployment-configuration.md` and `deploy/staging/README.md`.

**Branch**: `docs/s3-f23-staging-deploy` | **Date**: 2026-12-30 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/023-s3-staging-deploy/spec.md` (revision 2, all ACs `draft`)

**Status**: Accepted. A agreed to every recommended option and accepted all 19 ACs (record S3-02, `backend/docs/reviews/sprint3/02-approval-record-s3.md` `## Effect`).

## Summary

Add a staging environment on Render (one always-on web service running the existing root image) and Neon (PostgreSQL), reached at `https://<service>.onrender.com`. A new GitHub Actions workflow builds the root image for each tip-of-`main` commit, scans it, pushes it to GitHub Container Registry tagged with the commit SHA, asks Render to deploy that exact image through the service's deploy hook, waits until the running release reports the new SHA, and runs a smoke check whose results go to the run log and job summary (the "CI/CD deployment log"). The image gains a build-time `version.json` so a release can report its commit without any backend change. Liquibase keeps migrating at start-up. Demo data is loaded on demand by an idempotent Python script that drives the public HTTP API as the real actors and refuses any target other than staging. Availability is watched by an external uptime monitor. A Render Blueprint (`render.yaml`) declares the service and every setting by name; A creates the accounts and fills the values. A runbook under `deploy/render/` covers provisioning, limits, cost, restore and rebuild.

No business behaviour, HTTP contract, schema or Spring profile changes. Hosting choices that the spec adopted as drafts (Q-01 to Q-05) and the plan-level questions (Q-06 to Q-12, `research.md`) are pending A.

## Technical Context

**Language/Version**: GitHub Actions YAML; POSIX shell (smoke check); Python 3.11+ standard library only (seeding script and its tests); Dockerfile; Caddyfile. Backend Java 21 / Spring Boot 4 unchanged.

**Primary Dependencies**: Render web service (image runtime, deploy hook, health check), Neon PostgreSQL (direct endpoint, TLS), GitHub Container Registry, `docker buildx`, `aquasecurity/trivy-action@v0.36.0` (same pin as `backend-ci.yml`), `curl`, `jq`; an external uptime monitor (Q-09).

**Storage**: Neon PostgreSQL 17 (pick 17 when creating the project: the same major version as the tests, `SharedPostgres` and `backend/compose.yaml`) as the staging database; schema by Liquibase at start-up; uploaded files stay in `bytea` columns (no disk needed; Render has no persistent disk).

**Testing**: `ContainerImageIT` gains an assertion that the image serves `/version.json` with the build commit (JUnit, CI `image-smoke`); existing `MigrationIT` covers migrations (AC-002-01 to 002-03); `python3 -m unittest` for the seeding script's guard and idempotency logic against a local fake server; the deploy smoke check itself is CD evidence, not JUnit (TRACEABILITY_CONTRACT rule 10).

**Target Platform**: Render web service, Linux amd64 container, 0.5 CPU / 512 MB (confirmed Q-01); Neon Launch, 0.25 CU compute, region `aws-ap-southeast-1` (Singapore) to sit next to Render's Singapore region (Q-11).

**Project Type**: Deployment configuration and operations for an existing web service (single image: backend + built frontend + Caddy).

**Performance Goals**: Merge-to-live with passing smoke within 20 minutes (SC-001); sign-in page usable within 10 seconds after an idle hour (AC-004-02, confirmed Q-04).

**Constraints**: 512 MB memory for the JVM plus Caddy (research R4); no secret in Git, image or log; no edit to locked sources under `backend/docs/`; no CI gate weakened; the Heroku workflow untouched (confirmed Q-02); same feature settings as `main` (confirmed Q-05).

**Scale/Scope**: One staging instance, tens of concurrent demo/UAT users; demo data set of about 35 accounts and 40 rooms (`data-model.md`). Load testing at 1,000 to 3,000 users belongs to 3.04 and needs a larger tier if run here.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-checked after Phase 1 design (below).*

| Principle / Gate | Check | Result |
| --- | --- | --- |
| I. Source provenance | Every requirement traces to [CSV] row 3.05, [S3-01], BQ-14, [DEPLOY-T] or `AC-S1-F01-010-02`. Hosting tier, Heroku, seeding, targets and feature settings were confirmed by A in record S3-02. No API, role grant, field, table, enum or state is invented. | PASS |
| II. Design-diagram skepticism | No schema or diagram change; G2 not applicable (S3-02). | N/A |
| III. Security and least privilege | No new bootstrap path, default credential or backdoor: the seeding uses the existing bootstrap administrator, the existing env-driven staff seed (`shared-dev`, AR-3) and public self-registration. Secrets live only in Render, Neon and GitHub environment secrets. HTTPS only, `Secure` cookies, explicit CORS origin (CORS-1). Docs public only because `shared-dev` already makes them public. | PASS |
| IV. Modular monolith | No backend module code changes. | N/A |
| V. Data integrity | Liquibase remains the only schema tool; no changeset edited; no sample changeset added; single instance avoids concurrent first start ([MIG]). Zero-downtime overlap of two releases is a documented constraint (research R6). | PASS |
| VI. HTTP and contracts | No HTTP change. `/version.json` is a static file served by the proxy, not an API (contract in `contracts/deployment-pipeline.md`). | PASS |
| VII. Quality and independent challenge | `speckit-analyze` runs on these artifacts; the image remains Trivy-scanned before release. | PASS |
| VIII. Scope control | Production, custom domain, load testing and Heroku retirement are out of scope and listed. | PASS |
| IX. Traceability | New IDs `US-S3-F23-001`..`006`, `AC-S3-F23-…` all `draft`; proposals only in `registry.proposed-delta.json`; `registry.json` and `tools/` untouched; no `approval_ref` invented. Deploy-only ACs cannot reach `implemented` under the current checker (needs a JUnit pass); raised as Q-12. | PASS (with Q-12 open) |
| X. Frontend | No frontend source change; the image keeps building the frontend without mocks. | N/A |
| G1 Source inventory | [S3-01] lives on `chore/s3-kickoff`, not yet on `main`; cited by path. | PASS (dependency noted) |
| G2 Design gate | No schema/diagram area touched. | N/A |
| G3 Registry validates | Registry unchanged by this branch. | PASS |
| G4 Spec accepted, ACs `ready` | All 19 ACs `ready` (S3-02 `## Effect`). | PASS |
| G5 Plan, checklist, tasks, analyze | Produced in this branch. | PASS after analyze |
| G6 Schema re-check | No changeset. | N/A |
| G7 Build green | Only after implementation (`ContainerImageIT`, workflow lint). | NOT TESTED |
| G8 Strict trace evidence | After implementation; see Q-12 for CD-only ACs. | NOT TESTED |
| G9 Human review | PR review by the repository owner. | NOT TESTED |

**Hard constraints from `AGENTS.md`:** never commit `.env` or secret values (rule 1); never weaken a CI gate or add a CVE exception (rule 5) — the staging workflow adds a Trivy gate and removes none; never edit `backend/docs/` (rule 5, memory "source-locked") — the runbook goes to `deploy/render/README.md` and a pointer in `backend/README.md`, and the update of [DEPLOY-T] is a handoff to an authorized person; registry changes are proposed, not applied (rule 6 applies at implementation time).

## Project Structure

### Documentation (this feature)

```text
specs/023-s3-staging-deploy/
├── spec.md
├── plan.md                         # this file
├── research.md                     # Phase 0: decisions R1–R14, questions Q-06–Q-12
├── data-model.md                   # demo data set, release, smoke evidence, probe record
├── quickstart.md                   # validation walk-through
├── contracts/
│   ├── deployment-configuration.md # every setting by name, where it is set, who sets it
│   ├── deployment-pipeline.md      # workflow triggers, secrets, version.json, smoke evidence format
│   └── seeding-cli.md              # seeding script interface, guards, exit codes
├── checklists/requirements.md
├── registry.proposed-delta.json
└── tasks.md                        # Phase 2 (speckit-tasks)
```

### Source Code (repository root) — files the implementation will add or change

```text
.github/workflows/
├── staging-deploy.yml        # NEW: tip-of-main → build, scan, push GHCR, Render deploy hook, wait, smoke
├── staging-seed.yml          # NEW: workflow_dispatch → seeding script against staging only
└── heroku-deploy.yml         # UNCHANGED (confirmed Q-02)
render.yaml                   # NEW: Render Blueprint, service + env var names (sync: false for secrets)
Dockerfile                    # CHANGED: ARG DMS_BUILD_SHA → /app/site/version.json + OCI revision label
deploy/
├── railway/                  # UNCHANGED entrypoint.sh / Caddyfile (R4, R8 may change them; gated)
└── render/
    ├── README.md             # NEW: runbook (provisioning, settings, limits, cost, restore, rebuild)
    └── smoke.sh              # NEW: four checks + summary output
deploy/staging/seed/
├── seed_staging.py           # NEW: API-driven idempotent seeding
├── demo_dataset.json         # NEW: synthetic data set (no secrets)
└── tests/test_seed_staging.py# NEW: guard + idempotency tests against a fake server
backend/src/test/java/vn/edu/hust/dmhust/platform/ContainerImageIT.java  # CHANGED: version.json assertion
backend/README.md             # CHANGED: pointer to the staging runbook
```

**Structure Decision**: Deployment assets stay next to the existing ones (`deploy/`, `.github/workflows/`, root `Dockerfile`). Root `docs/` is traceability-only (constitution), and `backend/docs/` is locked, so the runbook lives in `deploy/render/README.md`.

## Design overview

1. **Pipeline** (`contracts/deployment-pipeline.md`, research R1–R3): `push` to `main` + `workflow_dispatch`; concurrency group `staging`, no cancel-in-progress; tip-of-`main` check before build and again before the deploy hook (same pattern as `heroku-deploy.yml`); `docker buildx build --build-arg DMS_BUILD_SHA=$GITHUB_SHA`; Trivy image scan (`CRITICAL,HIGH`, `ignore-unfixed`, exit 1); push `ghcr.io/phucuwu/dm-hust:sha-<40-hex>` with `GITHUB_TOKEN` (`packages: write`); `curl` the deploy hook with `imgURL=` that tag; poll `/version.json` until it reports the SHA (≤ 20 min); run `deploy/render/smoke.sh`; write the evidence table to `$GITHUB_STEP_SUMMARY`. GitHub environment `staging` holds the secret `RENDER_DEPLOY_HOOK_URL` and the variable `STAGING_URL`; the environment URL makes the run appear on the repository's Deployments page.
2. **Release identity** (R2): build-time `version.json` (`{"commit":"<sha>"}`) in the served site; Caddy already serves files under `/`; header `Cache-Control: no-store` added for that path. No actuator or backend change.
3. **Failure handling** (R3): Render deploys with zero downtime and keeps the old instance until the new one passes the health check `/actuator/health/readiness`; if the SHA never appears or a smoke check fails, the run fails (AC-001-03).
4. **Database** (R5, R6): Neon direct (non-pooled) endpoint; `DB_URL=jdbc:postgresql://<host>/<db>?sslmode=require`, `DB_USERNAME`, `DB_PASSWORD`; `DATABASE_URL` stays unset because its parser rejects query parameters; pool max 5. Liquibase at start-up; one instance; overlap rule for destructive changesets.
5. **Seeding** (R7, `contracts/seeding-cli.md`): `staging-seed.yml` (manual) runs `seed_staging.py --base-url "$STAGING_URL"`; guards: URL equals `STAGING_URL`, HTTPS, not localhost, readiness `UP`, public OpenAPI reachable (only `local`/`shared-dev` expose it — a production-profile service refuses), and a dry-run summary first; idempotent by looking each record up before creating it.
6. **Availability** (R9): external monitor on `/actuator/health/readiness` every 5–10 minutes; 7-day report kept as evidence; no GitHub cron (its schedule is best-effort and can be delayed or skipped).
7. **Settings** (`contracts/deployment-configuration.md`): `render.yaml` lists every variable; secrets `sync: false` so Render asks A for them; non-secret values (profile, origin-derived values) are filled by A because the origin is known only after the service is created (Q-06).

## Post-design Constitution Check

Re-checked after writing `research.md`, `data-model.md`, `contracts/` and `quickstart.md`: no new violation. Two items stay open and are listed, not hidden: G4 (spec not accepted) and Q-12 (how CD-only ACs are evidenced under §IX). Research R4 (memory) and R8 (client address behind the proxy) may require changes to `deploy/railway/entrypoint.sh` and `Caddyfile`, which the Heroku image shares; those tasks are gated on measurement and on A's answer, and keep current defaults.

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
| --- | --- | --- |
| Second deploy workflow next to `heroku-deploy.yml` | Decision [S3-01] picks Render + Neon; Heroku's fate is A's call (Q-02) | Editing or replacing the Heroku workflow would change a running environment without a decision |
