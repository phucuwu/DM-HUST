# Contract: staging deployment pipeline

Status: CONFIRMED by A on 2026-12-30 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`). Implements AC-S3-F23-001-01 to 001-05.

## `staging-deploy.yml`

- **Triggers**: `push` to `main`; `workflow_dispatch` (re-deploys the current tip only).
- **Permissions**: `contents: read`, `packages: write`. Nothing else.
- **Concurrency**: group `staging`, `cancel-in-progress: false` (a release in flight is never cut off; a queued superseded run stops at its tip check).
- **Environment**: `staging`, `url: ${{ vars.STAGING_URL }}`.
- **Steps, in order** (each failing step fails the run):
  1. Tip check: skip the job unless `GITHUB_SHA` is the tip of `main` (same query as `heroku-deploy.yml`).
  2. `docker buildx build --platform linux/amd64 --build-arg DMS_BUILD_SHA=$GITHUB_SHA -t ghcr.io/phucuwu/dm-hust:sha-$GITHUB_SHA --load .`
  3. Trivy image scan: `severity: CRITICAL,HIGH`, `ignore-unfixed: true`, `exit-code: 1` (same as `image-smoke`).
  4. Push the tag to GHCR, and the moving tag `:main` (the image `render.yaml` starts the service with).
  5. If the environment has no `RENDER_DEPLOY_HOOK_URL` or `STAGING_URL` yet, stop here with a warning (staging not provisioned; nothing released). Otherwise check the tip again; if superseded, fail this run (the newer run releases its own commit).
  6. `curl --fail` the deploy hook with `imgURL=ghcr.io/phucuwu/dm-hust:sha-$GITHUB_SHA` (URL-encoded). The hook URL is read from the secret and never echoed; `set +x`.
  7. Poll `$STAGING_URL/version.json` every 15 s, up to 20 min, until `.commit == GITHUB_SHA`.
  8. `deploy/render/smoke.sh "$STAGING_URL" "$GITHUB_SHA"`.
- **Outputs**: job summary table (below); exit code.

## `/version.json`

- Served by the proxy from the built site at `GET /version.json`, `Content-Type: application/json`, `Cache-Control: no-store`.
- Body: `{"commit":"<40 lowercase hex>"}`; `"unknown"` when the image was built without the build argument (local builds).
- Public, contains no secret. Also present in the Heroku image (harmless).

## `deploy/render/smoke.sh`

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
- Environment `staging`; permissions `contents: read`.
- Runs `python3 deploy/staging/seed/seed_staging.py --base-url "$STAGING_URL" --expect-url "$STAGING_URL" [--dry-run]` with the seeding secrets as environment variables (`contracts/seeding-cli.md`).
