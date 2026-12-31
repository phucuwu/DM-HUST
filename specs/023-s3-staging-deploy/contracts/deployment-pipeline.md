# Contract: staging deployment pipeline

Status: CONFIRMED by A on 2026-12-30 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`); platform changed to Heroku on 2026-12-31 (`backend/docs/reviews/sprint3/03-approval-record-s3.md`). Implements AC-S3-F23-001-01 to 001-05.

## `heroku-deploy.yml`

- **Triggers**: `push` to `main`; `workflow_dispatch` (re-deploys the current tip only).
- **Permissions**: `contents: read`. The only secret is `HEROKU_API_KEY`.
- **Concurrency**: group `heroku-production`, `cancel-in-progress: false`.
- **Environment**: `heroku`, with the app URL.
- **Steps, in order** (each failing step fails the run):
  1. Tip check: skip the job unless `GITHUB_SHA` is the tip of `main`.
  2. Build the root image with `DMS_BUILD_SHA=$GITHUB_SHA` and load it.
  3. Trivy image scan: `severity: CRITICAL,HIGH`, `ignore-unfixed: true`, `exit-code: 1` (same as `image-smoke`).
  4. Push to `registry.heroku.com/dm-hust/web`: a second export of the same build from its cache, because Heroku needs non-OCI media types.
  5. Check the tip again, remember the current release, then release the image through the Heroku formation API.
  6. Poll every 10 s, at least 60 times, until `/version.json` reports `GITHUB_SHA` and readiness is `UP`.
  7. `deploy/staging/smoke.sh "$APP_URL" "$GITHUB_SHA"`.
  8. Only when a step fails after Heroku accepted the release: roll back to the remembered release and wait until it is ready. The run stays failed.
- **Outputs**: job summary table (below); exit code.
- **Limit**: Heroku stops the old dyno before the new one is ready, so a failed release interrupts staging until step 8 finishes (AC-001-03, record S3-03 Open points).

## `/version.json`

- Served by the proxy from the built site at `GET /version.json`, `Content-Type: application/json`, `Cache-Control: no-store`.
- Body: `{"commit":"<40 lowercase hex>"}`; `"unknown"` when the image was built without the build argument (local builds).
- Public, contains no secret.

## `deploy/staging/smoke.sh`

- Usage: `smoke.sh <base-url> <expected-commit>`; requires `curl`, `jq`; `--max-time 10` per request; no authentication; sends no secret.
- Checks: readiness, docs, business denial, deployed commit (definitions in `data-model.md`).
- Output: one line per check `PASS|FAIL <check> <observed>` on stdout; when `GITHUB_STEP_SUMMARY` is set, appends:

```markdown
### Staging smoke — <commit>
| Check | Result | Observed |
| --- | --- | --- |
| readiness | PASS | 200 UP |
| docs | PASS | 200 / 200 |
| business denial | PASS | 401 |
| deployed commit | PASS | <commit> |
Origin <origin> · <UTC time> · run <link>
```

- Exit `0` only when all four pass; `1` otherwise; `2` on bad usage.

## `staging-seed.yml`

- Trigger: `workflow_dispatch` only, input `dry_run` (boolean, default `true`).
- Environment `heroku`; `STAGING_URL` is the app URL written in the workflow; permissions `contents: read`.
- Runs `python3 deploy/staging/seed/seed_staging.py --base-url "$STAGING_URL" --expect-url "$STAGING_URL" [--dry-run]` with the seeding secrets as environment variables (`contracts/seeding-cli.md`).
