# Contract: load profile and thresholds (PROPOSED)

**Status** PROPOSED, draft, pending A (Q-1, Q-2, Q-4). The k6 scripts in `qa/load/` must implement exactly this; a change here is a spec change.

## Environment of record (Q-1)

| Item | Value |
| --- | --- |
| Machine | A's machine (record 29, Q-11) |
| Application | release-candidate image from the root `Dockerfile`; Docker limits 2.5 CPUs, 3 GiB |
| Database | `postgres:17`; Docker limits 1.5 CPUs, 5 GiB; database name ends in `_load` |
| Total | 4 CPUs, 8 GiB, as the 2026-12-30 reference run |
| Generator | k6 on the host, outside the limits |
| Non-default settings | `DMS_DB_POOL_MAX_SIZE=30`; any other change listed in the report |
| Security settings | release defaults; nothing lowered (AC-003-06) |
| Staging | smoke only: `smoke.js`, ≤ 50 VUs, 5 min, reported separately, never 3.04's result |

## Dataset (seed 20261230)

| Item | Count |
| --- | --- |
| Active Student accounts, approved profiles, one Allocated or CheckedIn assignment each | 3,000 |
| Buildings / rooms / beds | 6 / 750 / 3,000 (4-bed type) |
| Billing months with issued invoices | 5 (15,000 invoices, as [BENCH] §3) |
| Notices | 10 per student |
| Staff (Finance 10, Accommodation 10) | 20 |
| Open intake for the burst run | 1 |

## Scenario `student-mix` (one VU = one seeded student)

| Stage tag | Duration | VUs |
| --- | --- | --- |
| `ramp1k` | 5 min | 0 → 1,000 |
| `hold1k` | 10 min | 1,000 |
| `ramp3k` | 10 min | 1,000 → 3,000 |
| `hold3k` | 15 min | 3,000 |
| `down` | 2 min | 3,000 → 0 |

Each VU: CSRF token, sign in once (`class:signin`), then loop: pick an action by weight, think 3 to 10 s (uniform). Refresh the session when the access token expires, as the client does.

| Weight | Action | Class |
| --- | --- | --- |
| 25 | `GET /api/me/home` | read |
| 20 | `GET /api/me/notices` | read |
| 10 | `GET /api/me/room-assignments` | read |
| 15 | own invoice list (S2-F16 route; until merged, this weight moves to `GET /api/me/home`) | read |
| 10 | own invoice detail (S2-F16; same fallback) | read |
| 10 | `GET /api/me/applications` | read |
| 5 | `GET /api/me/student-profile` | read |
| 5 | `POST /api/me/notices/{id}/read` | write |

Background-style calls send `X-Background-Request: true` only where the frontend does.

## Scenario `staff-mix` (parallel, 20 VUs for the whole run)

Finance: `GET /api/finance/debt-report` first page; Accommodation: `GET /api/applications` first page. Think time 10 to 30 s. Thresholds: p95 ≤ 3,000 ms, errors < 1%.

## Scenario `intake-burst` (separate run)

1,000 VUs, each signs in and submits one application to the open intake within 5 minutes; repeat submission expects 409. Thresholds: write p95 ≤ 2,000 ms, errors < 1%; afterwards exactly one application per student (AC-003-03).

## Thresholds (Q-2)

| Stage | read p95 | read p99 | write p95 | signin p95 | `http_req_failed` |
| --- | --- | --- | --- | --- | --- |
| `hold1k` | ≤ 500 ms | ≤ 1,000 ms | ≤ 1,000 ms | ≤ 3,000 ms | < 1% |
| `hold3k` | ≤ 1,500 ms | ≤ 3,000 ms | ≤ 2,000 ms | ≤ 3,000 ms | < 1% |

Errors: transport failure, timeout (30 s), or an unexpected status. Expected statuses per action are declared in the script. Ramp stages are reported but carry no threshold.

## Integrity checks after the run (AC-003-03)

Read-only SQL in `qa/load/integrity.sql`: assignments per room ≤ capacity for every date; applications per (student, intake) ≤ 1; original invoices per (student, month) ≤ 1; server log lines at `ERROR` = 0. Each prints PASS or FAIL.
