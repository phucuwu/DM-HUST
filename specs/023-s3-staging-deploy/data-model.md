# Data model: S3-F23 staging deployment

No database schema change. This file defines the operational records and the demo data set.

## Release

| Field | Meaning | Source |
| --- | --- | --- |
| commit | 40-hex SHA of the tip-of-`main` commit | `GITHUB_SHA` |
| image | `ghcr.io/phucuwu/dm-hust:sha-<commit>` | pipeline |
| run | link to the workflow run | `GITHUB_SERVER_URL/…/actions/runs/<id>` |
| outcome | `released` · `skipped-superseded` · `failed-build` · `failed-scan` · `failed-rollout` · `failed-smoke` | pipeline |

Transitions: `queued → built → scanned → pushed → hook-accepted → live (version.json = commit) → smoke-passed`. A commit that stops being the tip before `hook-accepted` ends `skipped-superseded`. Any failure ends the run; the previous live release stays live.

## Smoke evidence (per release; format in `contracts/deployment-pipeline.md`)

| Check | Pass when |
| --- | --- |
| readiness | `GET /actuator/health/readiness` → 200, body `status` = `UP` |
| docs | `GET /v3/api-docs` → 200 JSON and `GET /swagger-ui/index.html` → 200 |
| business denial | `GET /api/rooms` unauthenticated → 401 |
| deployed commit | `GET /version.json` → `commit` = released commit |

Recorded with UTC time, staging origin, commit and run link in the job summary and the run log. Never stored in JUnit reports.

## Probe record

External monitor: time, HTTP status, keyword match `UP`, response time. Evidence: the 7-day availability report (AC-004-01). Deploy windows are the intervals between `hook-accepted` and `smoke-passed` of each release.

## Demo data set (Q-03 and Q-10, confirmed)

All people are fictional. Rules:

- Names: invented Vietnamese full names from a fixed list in `demo_dataset.json`; no name is taken from a real roster.
- Email: `<given>.<family>.<n>@example.com` (RFC 2606 reserved, never delivered). Exception: at most one student and the Finance/Maintenance accounts may use plus-addresses of a team-controlled mailbox, supplied as a secret at run time, never committed (AC-005-01, Q-10).
- Student numbers and any identity or phone number: a visibly synthetic pattern (for example a `2099` year prefix, phone `0900 000 xxx`) that still passes the field's validation; the exact patterns are fixed in the task that writes the data set after reading each field's rule.
- Passwords: one demo student password and per-staff passwords from secrets; never in the data file.

| Group | Count | How it is created | States covered |
| --- | --- | --- | --- |
| System Administrator | 1 | bootstrap (`DMS_BOOTSTRAP_ADMIN_*`); the script changes the temporary password on first use | Active |
| Housing Manager | 1 | env staff seed (`DMS_SEED_HOUSING_MANAGER_*`) | Active |
| Accommodation Staff | 1 | env staff seed (`DMS_SEED_ACCOMMODATION_STAFF_*`) | Active, building assignments for both demo buildings |
| Finance Staff, Maintenance Staff | 1 each | administrator creates through the staff-account API (Q-10) | Active after A sets the password |
| Students | 30 | self-registration | 4 profile not submitted · 4 pending · 2 rejected · 20 approved |
| Buildings | 2 | Housing Manager | Active |
| Room types | 3 | Housing Manager (for example 4-bed, 6-bed, 8-bed with capacity versions) | Active |
| Rooms | 40 | Housing Manager (20 per building, floors 1–5) | Available, plus 1 UnderMaintenance (AR-2: use a disposable room) |
| Intake | 1 | Accommodation Staff | Published, open over the demo period |
| Applications | 16 | approved students | 8 approved, 4 pending review, 2 rejected, 2 withdrawn |
| Room assignments | 8 | allocation of approved applications | 6 checked in, 2 reserved |
| Billing records | as available | Finance routes enabled on staging (Q-05) | optional; skipped with a message when the routes are off |

Idempotency key per record: account email; building code; room type name; room (building, number); intake name; application (student, intake). The script reads before it writes and treats an existing record as done.

Exact field values follow the current HTTP contracts in `specs/*/contracts/` at implementation time; if a flow needs a route that is off or missing, the script logs the step as skipped and continues (no invented API).
