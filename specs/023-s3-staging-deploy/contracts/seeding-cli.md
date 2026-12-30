# Contract: staging seeding script

Status: CONFIRMED by A on 2026-12-30 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`) (Q-03). Implements AC-S3-F23-003-01 to 003-05.

```text
seed_staging.py --base-url URL --expect-url URL [--dry-run] [--dataset PATH]
```

## Inputs

| Input | Kind | Rule |
| --- | --- | --- |
| `--base-url` | argument | target origin |
| `--expect-url` | argument | the configured staging origin (`vars.STAGING_URL`); must equal `--base-url` exactly |
| `--dataset` | argument | default `deploy/staging/seed/demo_dataset.json` |
| `--dry-run` | flag | runs every guard and every lookup, prints the plan, writes nothing |
| `STAGING_ADMIN_EMAIL`, `STAGING_ADMIN_INITIAL_PASSWORD`, `STAGING_ADMIN_PASSWORD` | env, secret | bootstrap administrator; the initial password is used only if the final one is refused and the account requires a change |
| `STAGING_HM_EMAIL`, `STAGING_HM_PASSWORD`, `STAGING_AS_EMAIL`, `STAGING_AS_PASSWORD` | env, secret | env-seeded staff |
| `STAGING_DEMO_STAFF_PASSWORD` | env, secret | demo staff the administrator creates (Accommodation Staff 2, Finance, Maintenance); the script replaces each temporary password with it |
| `STAGING_DEMO_STUDENT_PASSWORD` | env, secret | all demo students |
| `STAGING_DEMO_MAILBOX` | env, secret, optional | team mailbox: demo staff get `<local>+dms-<tag>@<domain>`; otherwise `dms.demo.<tag>@example.com` |

## Guards (all before the first write; exit 3 with the reason)

1. `--base-url` equals `--expect-url`.
2. Scheme is `https`; host is not `localhost`, a loopback or private address.
3. `GET /actuator/health/readiness` returns `UP` (waits up to 5 minutes).
4. `GET /v3/api-docs` returns 200 — only `local` and `shared-dev` expose it, so a default/production-profile service refuses.
5. Every required secret is present (names reported, values never).

## Behaviour

- Uses the public HTTP API only, with the same CSRF and cookie handling as the browser (`GET /api/auth/csrf`, then the token header on writes).
- The run outlives an access token (10 minutes) while it waits for the intake windows. Every actor's session therefore renews itself on a 401: one `POST /api/auth/refresh` (the server rotates the refresh cookie), or one fresh sign-in if the DMS session has ended (30 minutes idle), then one retry of the call. A `403 CSRF_INVALID` fetches a new CSRF token and retries once. There is never more than one retry per call.
- For each record in `data-model.md` order: look up by its idempotency key; create only if absent; log `exists|created|skipped <kind> <key>` (keys are synthetic, so logging them reveals nothing personal).
- A step whose route is off or missing (for example a Finance route) is logged `skipped` with the reason, and the run continues.
- Never prints passwords, tokens, cookies or response bodies that contain them.

## Exit codes

`0` done (possibly with skips) · `1` an API call failed unexpectedly (step and status printed) · `2` bad usage or dataset · `3` guard refused.
