# S2-F15 backend validation guide

## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


## P07 current upstream reconciliation (2026-12-08)

Main at `065527cdd6cd53da16859b4d9567711ccc41b619` is now merged into F15 by `b5e1bcb6add551385821a44856497f6a36f64842`. Current design is **p07-upstream-1**; [upstream-reconciliation.md](upstream-reconciliation.md) and [upstream-review.json](upstream-review.json) distinguish merged source, pending PR code and remote D/B design. P06/P05 directions below are history where superseded. Original money/import policies stay selected. Current contracts remove obsolete format/source-lock blockers, use the merged global lock order, snapshot-only consumer reads, D stable stay/field policy and PostgreSQL finance-owned bounded evidence. Actual F15 review/G6 and missing producer/consumer delivery remain blocked; no pending PR is silently merged or accepted for another owner.


## Historical P06 concrete resolution baseline

The user explicitly delegates choosing/applying engineering solutions; [engineering-resolutions.md](engineering-resolutions.md) answers all63 remaining questions with concrete limits and protocols. Current contract revision **p06-concrete-1** supersedes P03/P05 draft details. Earlier R01–R10 issue tables and unresolved-value prose are historical input, not the current C-owned choices. Four real external actions E01–E04 remain: authorized source/checker/gate work, actual producers/global adoption, actual consumer/shared review, real storage provisioning. No fake approvals, owner delivery, ready status or implementation is inferred; existing AC IDs/statuses/GWT/source/BR links stay intact.


## Historical P05 refinement baseline

The user has now explicitly confirmed the DOCX proposed directions and all five P02 choices; see [refinement-decisions.md](refinement-decisions.md) for the verbatim instruction, exact directions and residual R01–R10. This supersedes earlier “user selection only, awaiting selection” wording as to the user's own choice, while retaining historical records. Use the selected directions for refinement, do not ask Q1–Q5 again. Missing concrete inputs and other-owner/global/canonical approvals remain named blockers, not silently supplied. No ready/implemented status, code delivery or A/D/lead acceptance is asserted by this note.

**Future protocol, not working F15 endpoints today.** Use synthetic isolated data only. Existing commands below are real, new test class/method names are intentionally not invented as executed evidence.

From root:

```powershell
python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict
```

This validates canonical links including the newly registered F15 draft graph; it does not approve ACs or prove runtime delivery. Agent never runs trace.py lock. A reviewed shared-tool change requires its owner's checker self-tests, without gate weakening.

After implementation is actually admitted, JDK 21 and Docker/Testcontainers PostgreSQL are required. In backend/:

```powershell
.\mvnw.cmd spotless:apply
.\mvnw.cmd -B clean verify
```

Back at root, inspect actual JUnit XML from this build/SHA, then:

```powershell
python tools/traceability/traceability/trace.py evidence --source-prefix backend/docs/ --strict --reports backend/target/surefire-reports backend/target/failsafe-reports --out backend/target/traceability
```

CI additionally includes image-smoke reports, scans and OpenAPI lint under current backend-ci.yml. Unit PASS is not full verify. Missing Docker fails, never skips. Do not reuse old reports or claim another SHA's results.

## Conditional acceptance protocol

1. Empty DB and upgrade from populated Sprint 1 synthetic baseline: schema validates, old identities/history/amounts retained; failed new changeset leaves no partial change.
2. Genuine D/housing producer commands create synthetic effective stays/prices. Absent producers mean BLOCKED/NOT RUN, not successful fake integration. Direct fixtures prove only local invariants.
3. Real cookie/CSRF HTTP tests cover each Finance operation across buildings, unrelated roles/Admin-only, inactive/revoked account, missing CSRF, target scope and field privacy. Student-own invoice access is F16 with profile/ownership gates.
4. Invalid-final-row whole-file rollback; exact/conflicting duplicate; baseline, cutoff, replacement/rollover evidence; temporal meter overlap. Exact input limits use accepted refinements, not assumed P02 approval.
5. Leap/month length, initial historical price, midnight check-in/transfer, same-day departure, absence/no-show/zero nights, all-resident denominator, exact remainder ties; independent arithmetic reconciliation.
6. Concurrent overlapping batches with latches, mid-batch injected failure, lost-response retry, stale source changes. Accepted Q2 semantics yield no partial new results and at most one original; no-charge history survives rerun/reopen.
7. Source corrections, adjustment delta once/nonnegative adjusted charges; duplicate receipt across invoices, partial/excess and wrong-invoice correction. Failure rolls back both eligible balance changes and preserves identity/history.
8. Receipt/debit versus D clearance under actual shared guard; incomplete source/final month, not-yet-due and other-invoice credit. D alone records departure/releases capacity/transitions clearance.
9. Posted-as-of before/at/after correction; concurrent A CSV and scope loss. Detail/total/export same reference/snapshot, no final reconciled result on incomplete data; delivery retry leaves balance unchanged.
10. Accounting-year-end retention boundary, unresolved/longer financial dependency extensions, authorized archive retrieval and evidence privacy.

Later every implemented AC needs exact TRACE markers, method-level AC/BR tags, registry links and real CI JUnit evidence at its SHA. No frontend tests, merge/deploy or real data mutation in this guide.

## P07 actual verification notes

The main checker now recognizes S2; canonical F15 draft graph is registered,source-lock unchanged from merged main. On this Windows host the unmodified checker suite requires canonical workspace TEMP and escalation for tempfile permissions; normal short8.3 TEMP causes false path-root failures. Record this invocation explicitly,never alter inside()/tests to bypass traversal checks. P07 report records32tests,not Maven behavior. Shared PR61 helper is not yet local; no custom C retry to compensate. Current C evidence is BYTEA,no S3 env values. Startup/env settings of account recovery stack (such as DMS_RATE_LIMIT_KEY) apply only once that actual base is adopted,not fake defaults. F15 runtime/HTTP/performance remain NOT RUN.
