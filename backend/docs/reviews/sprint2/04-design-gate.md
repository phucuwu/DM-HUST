# Sprint 2: design gate register

**Type:** the living gate register that constitution Principle II requires, for Sprint 2. Its location was decided as L-6 in `01-approval-record-s2-f05.md`, on branch `docs/s2-f05-spec`. The lead delegated creating it to A (`07-approval-record-s2-f12.md`, L-2). First written 2026-12-06 by an AI agent. **A row records a human verdict only when it cites the record that contains that verdict.**

**How to maintain:**

- Each feature adds or updates its own row in section 2 when the architect gives a verdict.
- A P0 or P1 finding counts as closed only after a human review.
- Record every change in section 3. Never delete a row; mark it RETIRED instead.
- Until the constitution's wording is amended (L-6), its references to `sprint1/04-design-gate.md` apply to Sprint 1 features. Sprint 2 features use this file.

## 1 Verdict scale

| Verdict | Meaning |
| --- | --- |
| **OPEN** | Spec and plan may proceed; schema and code for the area may proceed once gates G4 to G6 pass |
| **OPEN WITH CONDITIONS** | As OPEN, but the listed conditions must be met before the named schema or code step |
| **BLOCKED** | No schema, migration or code for the named area |
| **NOT APPLICABLE** | The gate has nothing to check for the named area |

## 2 Gate per feature

| Feature | Area | G2 | G6 | Basis | Conditions |
| --- | --- | --- | --- | --- | --- |
| **S2-F12** (2.03 + S2-PLAT-RL, owner A) | Slice S1: contract C-01 `StudentEligibility` and `AccountStatusQuery` | **OPEN** | **NOT APPLICABLE** | `08-approval-record-s2-f12.md` AR-2, AR-3, AR-4, AR-8 | The code PR shows no `db/changelog/**` file, and `ddl-auto: validate` passes |
| S2-F12 | Slice S3: `rate_limit_event` | **OPEN** | **OPEN** | `08-approval-record-s2-f12.md` AR-5 (2), AR-6; lead's conditions in `07-approval-record-s2-f12.md` L-5 | `decide` and `record` atomic; HMAC keys; per-address thresholds and the public response contract confirmed in the S3 and S5 contract reviews |
| S2-F12 | Slices S4 to S10 (credential expiry, account-action links, staff accounts and roles, building assignments in housing, evidence files, Google) | **OPEN** (design direction) | Pending, per table group | `08-approval-record-s2-f12.md` AR-5 (1), AR-7 (1), AR-7 (2) | G6 for each group before its first changeset |
| S2-F14 (2.05, owner D) | — | Recorded in `05-approval-record-s2-f14.md` AR-1 (branch `docs/s2-f05-spec`) | — | — | D copies its row here |

## 3 Change log

| Date | Change | Basis |
| --- | --- | --- |
| 2026-12-06 | File created; S2-F12 rows added | `07-approval-record-s2-f12.md` L-2; `08-approval-record-s2-f12.md` |
