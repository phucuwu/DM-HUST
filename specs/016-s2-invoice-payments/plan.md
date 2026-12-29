# Implementation plan · S2-F16 invoice payments

WBS 2.07 · owner C · backend only · planning baseline `98cac25b` · 2026-12-29

## Summary

Deliver payment behavior inside the existing Finance module. A student can read an issued invoice, obtain instructions and report a transfer. Only a verified receipt posted by active Finance changes debt. Plan the five clarified choices and the lead-reviewed stories. Exact HTTP shapes, receiving-bank fields and cross-owner integrations have separate freeze conditions in [the planning gate](plan-gate.md). This plan proposes no changes to original IDs, the registry lifecycle or another team's internals.

## Technical context

Java 21, Spring Boot 4, one PostgreSQL datasource, Liquibase, Hibernate schema validation and real PostgreSQL integration tests. Inject Clock, persist UTC instants and interpret invoice due dates in Asia/Ho_Chi_Minh. Use the F15 posted reference (as-of and committed revision) for all facts returned in a financial snapshot. A bank receipt date alone cannot establish posting time. Preserve historical reference results after later corrections. Retain the established session and web security filter chain on every new route.

## Project structure

Paths below start at `backend/src/main/java/vn/edu/hust/dmhust/modules/finance/`.

| Layer | Responsibility |
| --- | --- |
| api | Parse HTTP DTOs and map files/envelopes. New owner routes derive the student from authenticated context. Keep the published staff invoice reader and filters intact. |
| application | ReadInvoiceHandler remains the F15 staff path. Proposed ReadPaymentHistoryHandler and ReadTransferInstructionsHandler use scoped projections. ManagePaymentClaimHandler controls submission/withdrawal. ManageReceiptHandler verifies, rejects, posts and corrects. ManageReceivingInstructionsHandler authorizes effective-dated changes. Commands own the outer TransactionTemplate, following ManageAdjustmentHandler. |
| domain | Pure claim transitions, matching and correction invariants. Use existing F15 money and balance definitions. Publish no independent settlement calculator. |
| application/port/read and domain/repository/write | Focused owner-scoped projections and write ports for claims, receipts, evidence and instructions. Expose explicit lock and append operations. |
| infrastructure/persistence | Adapters implement those ports. JPA mappings belong in entity. Do not export persistence objects. |
| contract | Reuse published Finance queries, feeds and guards. Add reviewed signatures only where the producer and consumer agree. Keep bank verification manual. |
| platform | Reuse error mapping, session, audit, pagination and time support. Notification delivery remains A's responsibility. |

## Delivery sequence after contract freeze

Each row is a separate reviewable vertical slice. Merge only a complete, tested slice whose actual dependencies exist. Rows identify logical dependencies, not delivery commitments.

| Slice / AC suffixes | Depends on | Observable result |
| --- | --- | --- |
| Own invoice read · 001-01/02 | A identity/profile and C F15 posted reads, G1 | Former resident sees own issued charges and history; a foreign ID and unknown ID have identical external outcomes. |
| Instructions · 002-01/02/03 | Own read, effective destination history, G2 | Rotation preserves historical instructions. Positive balance returns one consistent text/QR snapshot; missing QR or bank details preserves invoice access. |
| Claims · 003-01/02/03/04 | Own read and private evidence policy, G3 | Exact replay yields one claim, pending never expires, owned withdrawal and linked resubmission preserve history. Test already-sent transfer after settlement. |
| Verification and exceptions · 004-01/02/03/04 | Claims, bank identity, ledger write contract and transactional producer, G4/G5 | Unclaimed or ambiguous receipts stay in exceptions. Verified partial/overpayment produces one source-invoice effect, including whole VND credited for a foreign transfer. |
| Corrections · 005-01/02/03 | Verification and multi-invoice lock contract | Retain original and reason. Reconcile both eligible invoices together or reverse to exceptions where target prerequisites are missing. |
| Reporting, readiness, audit · 006-01/02/03 | Published facts, C/A/D handoffs and retention | Pinned historical totals, privacy-scoped outcomes and live checkout readiness agree with Finance facts. |

## Transaction boundaries and failure

Run each mutation in a single READ COMMITTED TransactionTemplate attempt. Validate input before locks, then verify actor, session, operation and ownership again inside the attempt. A preliminary query may discover participants but cannot authorize a write. For a move, discover both students/invoices and the receipt, lock the union in ascending keys per tier, then re-read revisions, bank identity, claim decision and target eligibility. If participants changed, roll back and restart from the outer entry with fresh authorization. Use bounded retries only for retryable conflicts. Preserve business exceptions and surface exhausted retries through the agreed error contract.

Constitution V orders role → user_account → student → staff_building_assignment → finance_request → intake → application → building → room_type → room → per-student advisory key → accommodation rows → finance tiers → publication fence → assignment_outcome_sequence → notification/job locks. Skip unused tiers. F16 normally needs no room or stay locks. Proposed Finance refinement puts sorted billing guards before invoice rows, then receipt identity and claim rows in a fixed order before the publication fence. Obtain request/replay identity in its early tier once per attempt. Freeze missing-row identity creation, instruction rotation and interactions with existing F15 tier ordering with the lead before migration. A helper may not acquire earlier locks after later locks have been acquired.

Publish claim decision, ledger action, balance reference, audit record, authorized outcome(s), readiness change and replay result in the same transaction for a posting or correction. Any write failure rolls back the whole set. An eligible move that fails mid-write leaves its original posting intact. An intentionally reversed receipt with an ineligible target commits its linked reversal and exception as one distinct business outcome. Slow or unavailable consumers resume from durable feeds after commit. No synchronous cross-service email, HTTP loopback or second transaction for the ledger. On retry after a lost response, return the authorized committed result for identical input. Changed input under the same request key conflicts.

## Constitution check

Before design: approved BSP scope, lead-reported decisions and feature IDs are recorded in spec.md and design-review.md. After design: package direction, bounded writes, stable history, database-enforced uniqueness, owner-level access and synthetic PostgreSQL scenarios have review targets. The final freeze of these proposed DTOs and new lock tiers is outstanding. Re-run ArchUnit, security, migration and trace gates on implementation. No reviewed exception to the constitution is requested.

See [research](research.md), [data model](data-model.md), [HTTP handoff](contracts/http-handoff.md), [OpenAPI](contracts/openapi.proposed.json), [dependency contracts](contracts/dependency-contract.md) and [validation scenarios](quickstart.md).
