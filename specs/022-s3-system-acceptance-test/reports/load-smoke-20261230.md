# Load smoke run: S3-F22 load kit, 2026-12-30 (NOT the result of record)

This run checks that the load kit works end to end: compose stack, seed, k6 scripts and integrity SQL. **It is not 3.04's result.** It used at most 50 VUs on a shared 2-CPU / 4 GiB Docker VM, while two other agents ran builds and tests, with the resource overrides below. The run of record is task T029. It needs A's quiet machine with the Docker VM set to 4 CPUs / 8 GiB and the default limits of `qa/load/compose.yaml` (record S3-02, Q-1).

## Run

| Item | Value |
| --- | --- |
| Commit | `feat/s3-f22-system-tests` at `1e27901d` plus the fixes committed with this report: `noCookiesReset`, the integrity query, and the compose overrides. The image was built from that tree. |
| Stack | `qa/load/compose.yaml`, overrides `LOAD_APP_CPUS=1.2`, `LOAD_APP_MEMORY=2g`, `LOAD_DB_CPUS=0.6`, `LOAD_DB_MEMORY=1g`; app port 28081 |
| Deviations | D-1 `DMS_COOKIE_SECURE=false`, D-2 pool 30 (qa/README.md); nothing else changed |
| Seed | `generate_seed.py --students 200 --staff-finance 2 --staff-accommodation 2` (seed 20261230): 205 accounts, 50 rooms, 200 CheckedIn assignments, 2,000 notices, one open intake |
| Generator | `grafana/k6:0.57.0` in Docker, `BASE_URL=http://host.docker.internal:28081` |
| Machine load | not quiet: other agents' Testcontainers runs were active |

## Results

| Script | VUs / duration | Requests | Errors | Read p95 | Read p99 | Thresholds |
| --- | --- | ---: | ---: | ---: | ---: | --- |
| `smoke.js` | 50 / 3 min | 1,266 | 0 (0.00%) | 1,387 ms | 14,180 ms | PASS (read p95 ≤ 1,500 ms, errors < 1%) |
| `intake-burst.js` | 50, one application each | 200 | 0 (0.00%) | — | — | FAIL: sign-in p95 16.0 s (≤ 3 s) and write p95 11.1 s (≤ 2 s). Every check held: 50 applications accepted, 50 repeats refused with 409 |

Raw summary of `smoke.js`: [k6-smoke-summary-20261230.json](k6-smoke-summary-20261230.json).

Sign-in dominates the tail. Fifty Argon2id hashes at once on 1.2 CPUs queue for seconds, because hashing is capped at the processor count (research F-4). In the run of record, sign-in is spread over a 5-minute ramp and the app has 2.5 CPUs. These figures predict nothing about that run.

## Integrity after both scripts (`qa/load/integrity.sql`)

```
PASS capacity: rooms over bed capacity = 0
PASS applications: (student, intake) pairs with more than one application = 0
PASS invoices: student-months with more than one original invoice = 0
INFO accounts=205 assignments=200 applications=50 notices=2000 invoices=0
```

App log: 0 lines at level `ERROR`. The one Caddy `error` line is a 502 during application start-up, before the smoke began. Docker stats after the run: app 1.29 GiB of 2 GiB, db 97 MiB.

## Defects found in the kit during this smoke (fixed in the same commit)

1. **k6 reset cookies at every iteration**, its default. Every VU lost its session after the first request, so the first smoke attempt had 93.5% errors, all `401 AUTH_REQUIRED`. Fix: `noCookiesReset: true` in all three scripts.
2. **The capacity query counted rows twice** when several assignments shared a start date, so it reported 50 false violations. Fix: count against distinct days. A negative check with capacity lowered by one reports all 50 rooms, so the query does detect over-capacity.

## Product findings (not fixed here; Sprint 2 owners)

- **OPEN-10.** `GET /api/me/home` returns `room.state = UNASSIGNED` for a CheckedIn student. No bean implements `student.contract.CurrentRoomProvider` on `main`, and its Javadoc says the home then reports UNASSIGNED. This is 2.05's (S2-F14) implementation of US-S1-F03-006. It also affects UAT-STU-05.
