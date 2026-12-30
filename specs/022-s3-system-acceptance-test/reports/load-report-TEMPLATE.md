# Load report: S3-F22 (WBS 3.04), <date>

Copy this file to `load-report-<date>.md` and fill it in after the run. The profile and thresholds are in [contracts/load-profile.md](../contracts/load-profile.md) (AGREED, record S3-02). A missed threshold is reported as missed (AC-S3-F22-003-06).

## 1. Run (AC-S3-F22-003-04)

| Item | Value |
| --- | --- |
| Commit / image digest | |
| Machine (CPU, RAM, OS) | A's machine: |
| Limits | app 2.5 CPUs / 3 GiB, db 1.5 CPUs / 5 GiB (`qa/load/compose.yaml`) |
| Generator | k6 version …, on the host |
| Non-default settings | D-1 `DMS_COOKIE_SECURE=false`, D-2 `DMS_DB_POOL_MAX_SIZE=30` (qa/README.md); others: |
| Other load on the machine | none (state how this was checked) |
| Seed | `--seed 20261230`, counts: students …, rooms …, assignments …, notices … |
| Start / end (UTC) | |
| Raw summary | `k6-summary-<date>.json` next to this file |

## 2. Thresholds (AC-S3-F22-003-01, 003-02)

| Stage | Class | Metric | Threshold | Measured | Result |
| --- | --- | --- | --- | --- | --- |
| hold1k | read | p95 | ≤ 500 ms | | |
| hold1k | read | p99 | ≤ 1,000 ms | | |
| hold1k | write | p95 | ≤ 1,000 ms | | |
| hold1k | all | error rate | < 1% | | |
| hold3k | read | p95 | ≤ 1,500 ms | | |
| hold3k | read | p99 | ≤ 3,000 ms | | |
| hold3k | write | p95 | ≤ 2,000 ms | | |
| hold3k | all | error rate | < 1% | | |
| all | signin | p95 | ≤ 3,000 ms | | |
| staff_mix | all | p95 / errors | ≤ 3,000 ms / < 1% | | |
| intake-burst | write | p95 / errors | ≤ 2,000 ms / < 1% | | |

Peak Docker stats (CPU %, memory) of app and db: 

## 3. Integrity after the run (AC-S3-F22-003-03)

Paste the output of `qa/load/integrity.sql` after `student-mix` and after `intake-burst`, and the count of `ERROR` lines in the app log.

## 4. Discarded runs

| Run | Why discarded |
| --- | --- |

## 5. Verdict

- AC-S3-F22-003-01 (1,000 VUs): PASS / FAIL
- AC-S3-F22-003-02 (3,000 VUs): PASS / FAIL

## 6. Staging smoke (separate, not 3.04's result)

URL, VUs (≤ 50), duration, p95, error rate, result.

Prepared by: · Reviewed by:
