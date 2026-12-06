# Sprint 2: design gate register

**Type:** the living gate register that Constitution Principle II requires for Sprint 2. It follows the Sprint 1 register ([../sprint1/04-design-gate.md](../sprint1/04-design-gate.md)). The lead decided to create it as item L-6, recorded in `01-approval-record-s2-f05.md` on branch `docs/s2-f05-spec`. A, the owner of 2.03, created it on 2026-12-06 under the lead's delegation. **This file holds no verdict yet.** Only a human reviewer (the architect, or the lead for process items) writes a verdict here; an AI agent may only add a row's links and its "proposed" text.

**How to maintain.**

- Before `/speckit-plan` for a Sprint 2 feature, add or update its row in §2, and its P0 and P1 findings in §3.
- A P0 or P1 finding counts as **closed** only after a human review. "Addressed in text" by AI self-review keeps it open (audit condition C6).
- G6 (schema re-check) is recorded per schema group in §4, before that group's first changeset.
- Record every change in §5. Never delete a row; mark it RETIRED instead.

## 1 Verdict scale

The same as Sprint 1:

| Verdict | Meaning |
| --- | --- |
| **OPEN** | Spec and plan may proceed; schema and code for the area may proceed once gates G4 to G6 pass |
| **OPEN WITH CONDITIONS** | As OPEN, but the listed conditions must be met before the named schema or code step |
| **BLOCKED** | No schema, migration or code for the named area. Unaffected tasks of the same feature may proceed, and are listed |
| **NOT RECORDED** | No human verdict yet. The feature may not start schema or code that needs G2 |

## 2 Gate per feature

| Feature | Owner | Verdict | Proposed entry (not a verdict) | Reviewer, role, date |
| --- | --- | --- | --- | --- |
| **S2-F12** Account, profile and user administration, with S2-PLAT-RL (`specs/012-s2-account-administration/`) | A | NOT RECORDED | Plan on branch `docs/s2-f12-spec`. Slice S1 (C-01) changes no schema, so G6 does not apply to it; the architect's draft answer in `ask-s2-f12-r2.md` (AR-1) agrees, but it is not a verdict | — |
| **S2-F13** Accommodation applications (`specs/013-s2-applications/`) | B | NOT RECORDED | `specs/013-s2-applications/design-review.md` on `main` | — |
| **S2-F14** Room allocation and residency (`specs/014-s2-allocation-residency/`) | D | NOT RECORDED | `specs/014-s2-allocation-residency/design-gate.md` on branch `docs/s2-f05-spec`. Its round-4 record relays an architect answer (AR-1), and the lead copies the row here with that reviewer's verdict | — |
| **S2-F15** Metering and billing (`specs/015-s2-metering-billing/`) | C | NOT RECORDED | Analysis on branch `feat/s2-metering-billing` | — |
| **S2-F16** Invoices and payments (`specs/016-s2-invoice-payments/`) | C | NOT RECORDED | No spec yet | — |
| **S2-F17** Notifications and debt reports (`specs/017-s2-notifications-reports/`) | A | NOT RECORDED | No spec yet | — |

## 3 P0 and P1 register

There are no entries yet. Each feature's open P0 and P1 findings are copied here when its row gets a verdict. Until then, each feature's own design review is the list.

## 4 Schema re-check (G6) per group

| Feature | Schema group | Verdict | Reviewer, role, date |
| --- | --- | --- | --- |
| — | — | — | — |

## 5 Change log

| Date | Change | By |
| --- | --- | --- |
| 2026-12-06 | File created with empty verdicts (L-6, delegated to A by the lead) | A (drafted by an AI agent) |
