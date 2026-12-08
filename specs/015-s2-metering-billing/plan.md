# F15 implementation plan — P07 upstream-aligned

## Current implementation execution — 2026-12-08

Actual current-user authorization is recorded verbatim in [implementation-authorization.md](implementation-authorization.md), `## Actual user decision`, and linked as approval_ref for F15. Do not ask for the same permission again or attribute a lead/A/D role to the user. Pure-domain implementation has started: see [implementation-progress.md](implementation-progress.md), real code/test registry links and execution tasks T143–T149. Earlier P08 wait-for-authorization/zero-code statements are historical where superseded. Original whole-workflow ACs remain unimplemented; missing producers, shared catalog/actor guard, schema integration and real HTTP/PG/CI evidence remain actual dependencies. No source-lock or other-owner code is changed.


## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


Branch feat/s2-metering-billing; review2026-12-08; main065527c integrated by b5e1bcb. Current source/spec/contracts are [upstream-reconciliation.md](upstream-reconciliation.md), [spec.md](spec.md), [contracts/external-handoff.md](contracts/external-handoff.md),p07-upstream-1. Main is real baseline; PR61/58/59/60/53 and D/B designs are pinned candidate dependencies,not silently merged code. G2/G4/G6/G9 admission remains pending.

## Scope and architecture

Java21/SpringBoot4 modular monolith,existing datasource/TransactionTemplate,PostgreSQL17 tests,Liquibase append-only/Hibernate validate. One finance module for F15/F16; HTTP api and DTOs separate from published contract, pure domain,Manage/Read resource handlers,focused read/write repos,entities infrastructure/persistence/entity. No modules.auth,api intermodule imports,foreign private SQL,platform→business,duplicate assignment/audit lifecycle or frontend work.

C owns metering/tariff/history/calculation/issue/adjustments and authoritative posted balances/readiness/producer feeds. D owns actual residency/stay/departure/capacity/clearance and review item state. A owns notices,report/CSV/audit viewer/failure queues and label enrichment; F16 owns payment/QR/self-service. Reuse real AccountStatusQuery for minimum subject facts,not profile eligibility or fresh role proof. Finance evidence is its own BYTEA5MiB and metadata,not S3 or student ProfileEvidence. Source-owner permissions remain intact.

## Contracts and transaction protocol

Use merged global chain role→user_account→student→staff_building_assignment→finance_request→intake→application→building→room_type→room→shared student advisory key→D rows→finance tiers→publication fence→assignment_outcome_sequence→notification. Finance tier details in external-handoff. D takes C billing guard after its own rows; C reads D historical facts without row locks under guard. Snapshot read interfaces used by A take no lock or mutation; no reference insert/producer ack or late callback. Exact actor fresh-role/session capability after retry still requires A,not a pretend AccountStatus property.

Reuse pending PR61 ContentionRetry after actual adoption (2additional retries100/300ms,outer transaction only,default lock5s/statement30s,409CONCURRENT_RETRY); no C override/helper. Commands retain selected atomic all-new invoice/no-charge/outcome behavior and idempotency; stale preview conflicts before effect. Core numeric18,6 / money28,0,rational exact intermediates,half-up/remainder/UUID,month cutoff,tariff assignment scope and250 batch bound unchanged.

Publication fence serializes writer cut and per-public-stream gapless counters through commit. A notice and D readiness streams separate; highest cursor is last returned,not globalmax; no deletion/ack in Sprint2. D per-event re-evaluation is outside C transaction,after-FINAL creates one D review item. PostedBalanceQuery captures committed cut via pure snapshot,never fence FOR SHARE; reference repeats pinned cut. Internal BalanceReference value is distinct from C standalone HTTP persisted reference command. Physical commit-wall-clock reconstruction is not falsely promised; query/consumer freeze Q07 remains.

## Proposed schema and upgrade

Exact relations and citations in data-model.md; C evidence content BYTEA CHECK length/size/SHA,Finance outcome stream/position and immutable source corrections; no global unique correction that blocks multi-invoice fanout. Deferred current-revision FKs support exact parent/child insert,original invoice/line/ledger/history immutable. Additional source-matched migrations one change per changeset. Coordinated master target platform→identity→student→housing→application→accommodation→finance→notification; use adopted PR61/60 ordering,notification last. Never edit applied changesets or another owner's internals. Prefix PostgreSQL schema proof before full T027 master fresh/populated upgrade/Hibernate proof.

## Delivery and test sequence

1. Actual F15 review/accepted slice/G6 and needed pending shared-base adoption; T003 verifies already merged checker/source and draft registration,not spec acceptance.
2. Publish admitted C guard/DTO/query/feed contract slice to enable D adapters; no mutually waiting source-delivery cycle. Meter/import/tariff slice US001–003 can validate room FK after permission without historical D source or S3 account.
3. Real housing/rent/D source integration then nightly/rent/utility/preview; leap/month/midnight/transfer/absence/zero/rounding/gaps tests.
4. Atomic issue/result/history/outcomes,rollback/rerun/stale/duplicate race; adjustment/sourceCorrection fanout and F16 verified posting/reversal common transaction.
5. Readiness snapshot/categories/guard and D feed convergence,post-FINAL review/dedup/outage/cursor contract. Actual A Finance NoticeKind/report wiring and metadata-only audit integration,not copied A implementation.
6. Real HTTP/cookie/CSRF/operation/row scope/OpenAPI and S1 regressions. T141/T142 prove15k-invoice3s C-query target on agreed reference setup,not a fabricated benchmark. Clean verify/JUnit/strict trace/evidence/unchanged global CI and human review before implemented status.

## Constitution check

I source authority: commit-pinned merged/pending/remote evidence separate;2draft AC refinements logged,no fabricated approvals. II diagram skepticism: prior limitations retained,G2/G6 review required,no original overwrite. III security: Finance-wide grants/minimal scope,D no money,actor retry gap explicit. IV modules: exact acyclic ports and pure domain. V temporal/integrity: global tiers,snapshot reads,immutable financial basis,real PostgreSQL races. VI HTTP: FINANCE_CHARGE_ADJUST,shared status/cookie/CSRF,consumer freeze pending. VII quality: no runtime proof claimed. VIII scope: backend-only and owner handoffs. IX draft registry actual/source lock unchanged,IDs stable,ready requires real approval. X frontend artifacts untouched by C; existing merged main history preserved as upstream,not a Finance deliverable.

Remaining questions and owners: questions-before-implementation.md. Source-format/S3/stay-id/FINAL-reopen selections are not open questions anymore. No decision table or planned test is actual producer delivery.

## P08 executable dependency cuts

S0 C contract/guard foundation precedes D adapters; S1 meter/import/tariff depends on admitted ACs/schema and real shared catalog/retry/actor guard, not A reports or D historical residency. S2 adds real D/housing snapshots under C guards; S3 adds issued immutable ledger and F16 posting integration; S4 adds A/D real consumers. Actual eligibility to code is recorded per AC, not by this ordering proposal. Unavailable producer blocks its dependent integration; do not implement a fallback production adapter. P08 Q02 fixes capability-based adoption, Q06 fresh authorization, Q08 performance protocol; chosen drafts never assert missing capability is delivered.
