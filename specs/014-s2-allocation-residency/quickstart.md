# Quickstart: validating S2-F14

**Status:** a validation guide for when code exists. Nothing here can run yet: no S2-F14 code is written, and every test class named below is a proposal from [plan.md](plan.md) section 9. Each scenario says which slice must have shipped. Slice S1 has every review it needs ([DEC5]): its ACs are `ready` and its API is frozen as v1. It waits only for `tasks.md` and the analyze report.

## Prerequisites

- JDK 21 and Docker, because the integration tests use Testcontainers `postgres:17` (`backend/AGENTS.md`).
- Run backend commands from `backend/`. Run `./mvnw spotless:apply` before `./mvnw verify`.
- For a local run: `docker compose up -d`, then `./mvnw spring-boot:run -Dspring-boot.run.profiles=local`. The API needs the CSRF flow: `GET /api/auth/csrf`, then send the `XSRF-TOKEN` cookie value as `X-XSRF-TOKEN` on unsafe requests.
- All data is synthetic: the fixed principals and fixtures of the test sources. Never use real student data.

## Commands

| Purpose | Command |
| --- | --- |
| One integration test class | `./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=CancellationRequestIT` |
| One unit test class | `./mvnw test -Dtest=ReservationIntervalTest` |
| Full check (format, unit, integration, SpotBugs) | `./mvnw verify` |
| Traceability, from the repository root | `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` (the checker accepts S2 IDs since OPEN-12; the S2-F14 entries wait for the lock of [DEC2] to [DEC6]) |

A skipped or missing test is NOT TESTED, never PASS (constitution §VIII).

## Scenarios

### S1: student requests and own reads (first slice)

| # | Scenario | Expected | AC | Test |
| --- | --- | --- | --- | --- |
| 1 | Student S1 lists own assignments: one upcoming ALLOCATED, one CHECKED_OUT, in a room since made Inactive | Both returned with room labels, dates and requests; the upcoming one has `upcoming: true`; no other student's data | 008-01 | `MeRoomAssignmentApiIT` |
| 2 | S1 reads S2's assignment id | `404 NOT_FOUND`, the same as for a random id | 008-02 | same |
| 3 | S1 submits a request with reason "x" on own ALLOCATED assignment | `201`, status PENDING; assignment and reservation unchanged; one audit row | 004-01, 009-03 | `MeCancellationRequestApiIT` |
| 4 | Same with a blank reason, then with 1001 code points | `400 VALIDATION_FAILED`; nothing stored | 004-01 | same |
| 5 | A second request while one is Pending; then two concurrent submits | `409 CANCELLATION_REQUEST_PENDING`; exactly one PENDING row after the race, 20 repetitions | 004-01 | `CancellationRequestDuplicateRaceIT` |
| 6 | Request on own CHECKED_IN, CANCELLED or CHECKED_OUT assignment | `409 ASSIGNMENT_STATE_CONFLICT`; nothing changes | 004-02 | `MeCancellationRequestApiIT` |
| 7 | Request or withdraw against S2's records | `404 NOT_FOUND` | 004-02 | same |
| 8 | Withdraw a Pending request, then withdraw again | `200` WITHDRAWN and preserved; then `409 CANCELLATION_REQUEST_STATE_CONFLICT` | 004-03 | same |
| 9 | POST without a CSRF token; call as a staff account; call anonymously | `403 CSRF_INVALID`; `403 FORBIDDEN`; `401 AUTH_REQUIRED` | 009-01 (student part) | same |
| 10 | Refused submit | No request row; one `REJECTED` audit row | 009-03, 001-10 pattern | `CancellationRequestIT` |
| 11 | Migration from an empty database and from the Sprint 1 head | `validate` passes on both | — | `AccommodationMigrationIT` |
| 12 | Shipped routes against the contract | Paths, parameters, status codes and required fields match [accommodation-api.yaml](contracts/accommodation-api.yaml) for S-1 to S-4 | — | `AccommodationContractConformanceIT`, `OpenApiContentIT` |

### S3 to S7 (blocked; listed so that their proofs are agreed in advance)

| Proof | Expected | Test | Waits for |
| --- | --- | --- | --- |
| Last unit | Of two concurrent allocations for the last unit, exactly one succeeds; the tally never exceeds capacity | `AllocationLastUnitRaceIT` | S3 |
| Room closed meanwhile | An allocation and a change to UnderMaintenance serialize: either the allocation is refused or the change waits and sees it | `AllocationVsRoomStatusRaceIT` | S3 (DR-07) |
| Rollback after the claim | No assignment, skip, event or outcome; the application is unallocated and in the queue; only the REJECTED audit remains | `AllocationRollbackIT` | S3 (B merged) |
| Deactivation racing allocation | Never an allocation for an account that was Inactive at commit | `AllocationVsDeactivationRaceIT` | S3 (DR-39) |
| Repeat check-in | Identical facts → `alreadyCompleted: true`, nothing written; different time → `409 CHECK_IN_TIME_CONFLICT` | `CheckInRepeatIT` | S4 |
| No-show cutoff | At 23:59:59.999999 business time on D the unit is still reserved; at 00:00 on D + 1 it is free and the row is in the no-show list | `NoShowCutoffIT` | S4 |
| Transfer atomicity | A failure between the two sides leaves the original assignment intact | `TransferAtomicityIT` | S4 |
| Inactive guard with real rows | The results of AC-S1-F04-008-02, 008-10 and 008-11 | `InactiveGuardWithAssignmentsIT` | S4 |
| Finance feed | Payment → FINAL after one poll; duplicate event → one review item; C down → PENDING | `FinanceFeedDuplicateIT` | S5 |
| Feed order | Outcomes are read in commit order under concurrent writers | `OutcomeFeedOrderRaceIT` | S3 write side, S7 read side |
| Transfer reversal | Reversing R1 → R2 succeeds; R2 is `REVERSED`, R1 is CHECKED_IN again, and no overlapping effective rows remain for the student (DM-11); the student still sees R2 as reversed (008-04) | `TransferReversalIT` | S6 |
| Review item resolved | Staff resolve a review item with a note; a second resolve gives `409 CLEARANCE_REVIEW_ITEM_RESOLVED` (006-08) | `ClearanceReviewItemIT` | S5 (OPEN-24) |

## What "done" looks like for a slice

1. Every AC the slice claims has a test method tagged with that AC, and the test passes in a real CI run.
2. `./mvnw verify` passes from a clean checkout.
3. `trace.py validate --strict` and `evidence --strict` pass.
4. Cross-owner checks that depend on an unmerged producer are reported NOT RUN, never PASS.

[DEC5]: ../../backend/docs/reviews/sprint2/05-approval-record-s2-f14.md
[DEC6]: ../../backend/docs/reviews/sprint2/15-approval-record-s2-f14.md
