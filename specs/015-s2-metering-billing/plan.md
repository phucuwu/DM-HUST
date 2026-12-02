# Implementation Plan: S2-F15 metering, billing and debt

## P06 current concrete resolution baseline

The user explicitly delegates choosing/applying engineering solutions; [engineering-resolutions.md](engineering-resolutions.md) answers all63 remaining questions with concrete limits and protocols. Current contract revision **p06-concrete-1** supersedes P03/P05 draft details. Earlier R01–R10 issue tables and unresolved-value prose are historical input, not the current C-owned choices. Four real external actions E01–E04 remain: authorized source/checker/gate work, actual producers/global adoption, actual consumer/shared review, real storage provisioning. No fake approvals, owner delivery, ready status or implementation is inferred; existing AC IDs/statuses/GWT/source/BR links stay intact.


## P05 current refinement baseline

The user has now explicitly confirmed the DOCX proposed directions and all five P02 choices; see [refinement-decisions.md](refinement-decisions.md) for the verbatim instruction, exact directions and residual R01–R10. This supersedes earlier “user selection only, awaiting selection” wording as to the user's own choice, while retaining historical records. Use the selected directions for refinement, do not ask Q1–Q5 again. Missing concrete inputs and other-owner/global/canonical approvals remain named blockers, not silently supplied. No ready/implemented status, code delivery or A/D/lead acceptance is asserted by this note.

**Branch**: feat/s2-metering-billing | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

**Status: refined user-confirmed design baseline, implementation admission BLOCKED by actual E01–E04 actions and required reviews; concrete R01–R10 technical choices are now supplied.** Five ACs remain draft and 45 blocked. The actual user confirmation is recorded; other-owner/lead role or acceptance is not inferred. Confirmed business requirements are the basis below; candidate architecture/schema/API details are isolated in the proposal appendices. No Phase 0/1 acceptance or resolved design is asserted. Source HEAD: e85c5a69e0afcdcb0d5d2d8212dbcf3751da3b2e.

## Summary

BIL sections 2.1-2.4 and BIL-Q01..05 in backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md (internal v0.2) confirm Finance-wide validated metering, effective tariffs, nightly prorated rent, proportional utilities, unique post-month-end invoice/no-charge results, linked adjustments and one authoritative posted balance. Exact provenance remains on each AC in spec.md. RES-Q03, PAY-Q03/04 and NOT-Q03/04 constrain consumers. Currently admitted work is review, contract negotiation and documentation, not implementation.

## Technical Context

Java 21, Spring Boot 4, current Maven/Security/springdoc dependencies, PostgreSQL/Liquibase with Hibernate schema validation. No version upgrade proposed. JUnit unit/HTTP/security/OpenAPI, Testcontainers PostgreSQL and ArchUnit; never H2 or frontend tests. Inject Clock and existing BusinessCalendar; UTC timestamps, Vietnam business dates. Exact arithmetic, no float.

P06 selected inputs: exact NUMERIC18,6 readings/rates, whole-VND NUMERIC28,0 outputs,5MiB/50000CSV vs500manual rows,250 batch cases, unsigned UUID/remainder order, half-open guarded intervals, concrete private evidence/retention and operation catalog. No unsourced BA performance target. E01–E04 are real source/producer/consumer/operator actions, not unfilled C technical questions; current exact choices in engineering-resolutions.md and validation-limits.json.

## Constitution Check

Pre-research and post-proposed-design verdict remains BLOCKED; no exception granted.

| Principle | Check and disposition |
| --- | --- |
| I provenance | Original source refs and historical IDs preserved; new designs labeled proposals. |
| II diagrams | P00 visual/structural limitations and P02 counterexamples retained; no human closure of P1 findings. |
| III security | Existing cookies/JWT/refresh/session/CSRF/CORS remain; explicit Finance scope, no Admin inheritance or evidence overexposure. Permission mapping blocked. |
| IV architecture | Candidate acyclic DAG in dependency contract; pure domain, published contract imports only, no foreign SQL. Owner acceptance missing. |
| V integrity/time | Append-only migrations and history, existing assignments/audit reused. G6 and money/lock choices blocked. |
| VI HTTP | Proposed exact API in contracts/ requires lead and consumer freeze; existing contracts/status codes preserved. |
| VII quality | Negative/race/rollback evidence specified below, none executed for F15. |
| VIII scope | Backend only; F16/A/D responsibilities preserved; deferred vacant utilities/refund/offset/write-off excluded. |
| IX traceability | Canonical registry and source-lock unchanged; S2 checker compatibility and accepted ACs still blocked. |
| X frontend | No frontend edits, tasks, tests, IDs/status/link changes. Consumer review grants no UI implementation authority. |

G1 inventory drafted; G2 design BLOCKED; G3 canonical structural baseline only, F15 not registered; G4 accepted spec BLOCKED; G5 refined plan/tasks/checklist and saved P05 analysis present, required acceptance still pending; G6 schema BLOCKED; G7/G8 runtime evidence NOT RUN; G9 human review absent. See design-gate.md.

## Project Structure

Feature artifacts: plan.md, research.md, data-model.md, quickstart.md, design-gate.md and contracts/{http-api.md,openapi.proposed.json,dependency-contract.md}. P04 adds a conditional tasks.md review backlog; it does not authorize implementation.

Candidate backend module (requires lead approval): modules/finance under backend/src/main/java/vn/edu/hust/dmhust. HTTP controllers and request/response records in api (one type/file); published interfaces and input ports in contract; application/<resource>/Manage<Resource>Handler and Read<Resource>Handler; pure domain; focused application/port/read repositories/rows and domain/repository/write repositories; dedicated adapters in infrastructure/persistence/adapter, JPA entities in infrastructure/persistence/entity, JpaRepository interfaces in infrastructure/persistence/jpa. TransactionTemplate for commands, read-only transactions for queries. Read handlers never depend on write repositories. No modules.auth or api-as-intermodule contract; platform imports no business module.

## Conditional delivery sequence and evidence

Nothing below is an executable task authorization until relevant ACs become ready.

| Slice | Coverage | Required evidence |
| --- | --- | --- |
| Contract/source/permission freeze | All | Real approvals, S2 checker/source review, acyclic ownership and global lock protocol |
| Meter/import/tariff independent slice | US001/002/003 | PostgreSQL whole-file rollback, duplicates/overlap/cutoff/replacement, Finance role/CSRF tests; may precede D only after its own admission |
| Real producer integration/calculation | US004/005 | D/housing contracts, historical prices, leap/midnight/absence/zero-night/tie assertions; no production fake source |
| Invoice/no-charge/publication | US006 | Stale-input rejection, overlapping-batch uniqueness, mid-batch rollback, lost-response retry and durable outcome consistency |
| Adjustments/F16/balance/clearance | US007/008/009 | Delta once, no negative adjusted charges, partial/excess/reversal, both-invoice rollback, historical as-of and clearance races |
| Audit/retention/A consumers | US010 | Dependency retention, field privacy, retry/dedup, detail/total/export same snapshot/reference |

## Proposed transaction and lock protocol (not agreed)

Reuse one datasource/transaction manager. Existing housing order building -> room_type -> room and identity order role -> user_account remain mandatory, ascending IDs within tiers. Selected cross-family order: identity role/account guards -> single outer idempotency request claim -> housing building/type/room guards -> finance student guard -> meter -> room-utility -> assignment/tariff -> sorted student-month -> sorted invoice -> receipt/claim -> publication fence LAST. Nested ports reuse outer context without a new earlier-tier claim. All owners must agree this extension globally before code. Discover IDs first; acquire no earlier-tier lock in a later callback. Re-read invariant queries after locks. Optimistic version alone never protects absent rows/cross-row rules.

Meter acceptance locks affected meters and revalidates every row, commits accepted inputs/history/audit together; failure accepts zero new rows. Anomaly reports never constitute acceptance. File/email I/O occurs outside database locks.

Billing locks/revalidates genuine D/housing inputs and finance keys, recalculates all selected cases, then Q2 candidate commits new invoices/no-charge results/source outcomes together or none. Preserve existing originals. A producer revision check alone is insufficient if it can mutate between validation and commit: owners must provide shared guards or transactional compare-and-publish. Selected Q2 bounds/resource limits remain open.

F16 receipt, claim decision and financial posting share one transaction and active receipt-effect uniqueness. Wrong-invoice eligible correction locks both invoice IDs in sorted order and preserves receipt identity; rollback changes neither balance. Two inverse moves must not deadlock.

D finalization participates in the agreed student finance guard and rechecks complete positive debt/final charges before its own transition commits. C does not update D state. Notifications are not synchronization. Handling correction after completed clearance remains D/BA decision.

As-of details/totals use one statement and the explicit FinancialReference(asOf,committed ledgerRevision), repeatable by referenceId. Capture waits on a compatible last-tier publication fence. postedAt is accepted posting time under fence, not physical commit timestamp; same-microsecond later events cannot enter an earlier retained reference. E03 reviews this precise temporal interpretation; do not claim arbitrary wall-clock alone identifies a physical commit snapshot. No service-period backdating.

Existing D allocation/transfer paths retain shared room locks and fresh capacity-overlap checks. Prove last bed with competing real producer allocation commands, transfer versus allocation, and housing schedule versus allocation. C never reserves/releases capacity; fixture-only Sprint 1 tests do not prove the new D writer works.

## Complexity Tracking

No architecture exception authorized. Single candidate finance module for F15/F16 prevents mutual billing/payment imports; consumer-owned input ports prevent C-D/housing cycles. Separate report balance logic, cloned assignment/audit tables and production fake/default adapters are rejected. If the DAG is not accepted, keep dependent work blocked.

## P05 delta and delivery order

Use [refinement-decisions.md](refinement-decisions.md) as the current selected-direction record and [analysis-report.md](analysis-report.md) for this refinement check. Changes: preview DTO explains exact calculations; incomplete financial totals cannot impersonate zero; schema-only prefix Liquibase tests precede production-master proof; foundational Finance authorization no longer demands an unbuilt issue/import workflow. No invented FinanceAccess endpoint/persistence. Actual all-route evidence closes only at T139 after the real resource tasks.

The selected architecture, half-up/remainder rule, unsigned canonical UUID comparator, midnight meter coverage/cardinality, atomic issue and minimal D projection are now confirmed by the user. Exact unprovided numeric/input/storage/contract values are not manufactured. Current contract draft revision p05-refined-1 changes only an unshipped proposal, not agreed Sprint 1 endpoints. Complete R01–R10 for the affected slice; no API/source-lock/shared catalog/checker/master changes included here.

## P06 complete implementation design and task alignment

Selected values/decisions: engineering-resolutions.md Q01–Q63 and validation-limits.json. Full API/schema is p06-concrete-1, permission catalog in http-api.md; no 503/global CORS change. Data model now specifies concrete C-owned typed revision/technical guard/idempotency/evidence/ledger/reference/outcome structure and task ownership; source correction fans out once per invoice, not global adjustment uniqueness. Tasks retain IDs and add explicit field citations/files/assertions for support/history tables within existing schema tasks, with all writes still gated by real E-actions and G6.

Concurrency protocol/guard creation/timeouts/retries and exact idempotency now chosen, not left blank. All-writer participation via published producer ports still needs actual owner acceptance/code. Post-clearance C emits changed result only, no D transition. Report/CSV and notifications remain A-owned, receiving/QR/claims F16-owned. FinancialReference pins a committed logical cut, asOf alone is not claimed to equal physical commit-time; affected consumer review is explicit E03. Runtime migration/tests/build/CI are future implementation proof, not design completion evidence.

### Independent meter/import/tariff slice boundary

US001–003 do not need fake D residency or historical housing adapters. For a meter assignment, Finance is dormitory-wide; the approved new finance-owned FK to existing room validates room identity, mapped to safe NOT_FOUND on missing target, without a direct foreign table/repository query. Actor permission is checked first. Housing metadata/catalog can remain its existing approved read API; C does not duplicate it. Historical room/type/rent/residency input ports are needed for US004 onward, not invented as a universal prerequisite for reading acceptance. Cross-module FK/G6 review is still E01/E03; no applied schema or foreign internals changed. E02 actual all-writer/source contracts continue to block dependent calculation/issue/clearance paths, not unrelated local arithmetic or accepted meter-only work.
