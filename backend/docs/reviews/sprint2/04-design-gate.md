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
| **NOT RECORDED** | No human verdict yet. Schema or code that needs the gate may not start |

## 2 Gate per feature

| Feature | Area | G2 | G6 | Basis | Conditions |
| --- | --- | --- | --- | --- | --- |
| **S2-F12** (2.03 + S2-PLAT-RL, owner A) | Slice S1: contract C-01 `StudentEligibility` and `AccountStatusQuery` | **OPEN** | **NOT APPLICABLE** | `08-approval-record-s2-f12.md` AR-2, AR-3, AR-4, AR-8 | The code PR shows no `db/changelog/**` file, and `ddl-auto: validate` passes |
| S2-F12 | Slice S3: `rate_limit_event` | **OPEN** | **OPEN** | `08-approval-record-s2-f12.md` AR-5 (2), AR-6; lead's conditions in `07-approval-record-s2-f12.md` L-5 | `decide` and `record` atomic; HMAC keys; per-address thresholds and the public response contract confirmed in the S3 and S5 contract reviews |
| S2-F12 | Slices S4 to S10 (credential expiry, account-action links, staff accounts and roles, building assignments in housing, evidence files, Google) | **OPEN** (design direction) | **OPEN** for groups G6-S4, G6-S5, G6-S6, G6-S7, G6-S9 and G6-S10 as listed in the sheet, and G6-S8 (`student.reviewed_by_role`, changesets `student-005` to `student-007`) | `08-approval-record-s2-f12.md` AR-5 (1), AR-7 (1), AR-7 (2); `09-approval-record-s2-f12.md` AR-1; `10-approval-record-s2-f12.md` AR-1, AR-3 | Changesets follow `data-model.md` section 1; one change per changeset |
| **S2-F13** (2.04, owner B) | Slices S0 to S2: module `application`, the six tables of `specs/013-s2-applications/data-model.md`, intake, pure rules | **OPEN** | **OPEN** | `14-approval-record-s2-f13.md` AR-1 to AR-6, AR-8; `specs/013-s2-applications/approval-record.md` AR-F13-09, AR-F13-10 | G6 OPEN for `intake.review_deadline`, `cancelled_at`, `cancelled_by` (AR-F13-09). The EXCLUDE constraint of AR-4 is dropped (AR-F13-10) |
| S2-F13 | Slices S3 to S6 (submission, review and appeal, queue and claim, outcomes) | **OPEN** (design direction) | **OPEN** for the six tables; appeal files pending | `14-approval-record-s2-f13.md` AR-1, AR-2, AR-7 | Each slice has its own analysis. The appeal-file table group gets its G6 before its first changeset. DR-02 closes when C-02 is on `main` |
| **S2-F14** (2.05, owner D) | Design: spec revision 10, design review r8, data model, plan contracts | **OPEN** | — | `05-approval-record-s2-f14.md` AR-1 (2) | Code per slice needs the PO's acceptance of its ACs (G4) and G5 |
| S2-F14 | Slice S1: `cancellation_request` | **OPEN** | **OPEN** | `05-approval-record-s2-f14.md` AR-1 (1), AR-1 (2) | G5 (`tasks.md` and the analysis report); builds on the platform PR for `TransactionKeyLock` (`15-approval-record-s2-f14.md` Q-LD-3) |
| S2-F14 | Slices S3 to S6 (`room_assignment` extension, `residency_stay`, `residency_event`, `allocation_skip`, outcome tables, `clearance` group, `REVERSED`) | **OPEN** (design direction) | Pending, per table group | `05-approval-record-s2-f14.md` AR-1 (2) | G6 for each group before its first changeset, with DM-11 for S3; producers B, C and A as listed in `specs/014-s2-allocation-residency/design-review.md` section 5 |
| S2-F15 (owner C) | — | **NOT RECORDED** | **NOT RECORDED** | — | Analysis on branch `feat/s2-metering-billing` |
| S2-F16 (owner C) | — | **NOT RECORDED** | **NOT RECORDED** | — | No spec yet |
| **S2-F17** (2.08, owner A) | Wave 1: W1-A notices, W1-B debt report and CSV, W1-C audit history | **OPEN** | **OPEN** for groups N1 (`notification_feed_position`, `notice`) and P1 (four columns on `audit_event`) | `13-approval-record-s2-f17.md` AR-2, AR-3, AR-4, AR-5, AR-6, AR-8 | Each platform addition comes as its own PR reviewed by the lead (L-8) |
| S2-F17 | Wave 2: email and preference, retries and failure queues, reminders, cleanup | **OPEN** (design direction) | **OPEN** for group N2 (`notice_delivery`, `business_email_preference`, their indexes, and the drop-and-add of `ck_notice_kind` with the two reminder kinds) | `13-approval-record-s2-f17.md` AR-7; `19-approval-record-s2-f17.md` Q-1 | Mail through `platform.mail` (L-7), its PR reviewed by A (record 19 Q-6) |
| Platform (lead deliveries, `07-approval-record-s2-f12.md` L-2) | Changeset `platform/003-btree-gist-extension.xml`, branch `chore/s2-lead-deliveries` | — | **OPEN** | `09-approval-record-s2-f12.md` AR-2; the lead's option A (L-5) | Requested by D (2.05); merges with `chore/s2-lead-deliveries` |

## 3 Change log

| Date | Change | Basis |
| --- | --- | --- |
| 2026-12-06 | File created; S2-F12 rows added | `07-approval-record-s2-f12.md` L-2; `08-approval-record-s2-f12.md` |
| 2026-12-06 | S2-F12 G6 OPEN for the S4 to S10 table groups and for `btree_gist`, copied from the answers | `09-approval-record-s2-f12.md` AR-1, AR-2 |
| 2026-12-07 | S2-F12 G6-S8 OPEN, and the S10 `binding_digest` column accepted, copied from the answers | `10-approval-record-s2-f12.md` AR-1, AR-3 |
| 2026-12-06 | S2-F12 slice S3: changesets `platform-004-rate-limit-event` and `platform-005-rate-limit-event-key-index` written on branch `feat/s2-f12-rate-limit` as reviewed (table, HMAC keys, index, cleanup under the same lock). No verdict changes | `08-approval-record-s2-f12.md` AR-6 |
| 2026-12-06 | Merged with the second copy that branch `chore/s2-lead-deliveries` had created: its rows for S2-F13, S2-F15 to S2-F17 and the platform `btree_gist` changeset added, all NOT RECORDED. That branch drops its copy, so this file is the only register | `specs/012-s2-account-administration/analysis-report.md` H1 |
| 2026-12-06 | S2-F17 rows: G2 and G6 verdicts copied from the architect's answers | `13-approval-record-s2-f17.md` |
| 2026-12-07 | S2-F13 rows: G2 and G6 recorded | `14-approval-record-s2-f13.md` |
| 2026-12-09 | S2-F13: G6 OPEN for the revision 4 `intake` columns; AR-4 superseded, copied from the answers | `specs/013-s2-applications/approval-record.md` AR-F13-09, AR-F13-10 |
| 2026-12-09 | S2-F14 rows: G2 and G6 verdicts copied by D from the architect's answer | `05-approval-record-s2-f14.md` AR-1; D copies its row per this file's section 2 and `15-approval-record-s2-f14.md` Q-LD-7 |
| 2026-12-19 | S2-F17 wave 2: G6 OPEN for group N2, copied from the architect's answer "PASS" | `19-approval-record-s2-f17.md` Q-1 |
