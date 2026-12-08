# S2-F15 concrete engineering resolutions — P06

## P08 current selected proposals — 2026-12-08

The user delegates a concrete proposal for every P07 question. [implementation-resolutions.md](implementation-resolutions.md) selects all11; [contracts/integration-v1.md](contracts/integration-v1.md) fixes the offered signatures, fields, failure/lock protocol and delivery order. Current offer **p08-selected-1**. P07 questions are retained as history with dispositions; none lacks a C proposal. Missing human admission or real producer code remains an actual dependency, not a missing design choice or invented acceptance. Five user policy selections, AC IDs/statuses/wording and prior reviewed sources remain unchanged. No other owner is deemed bound by an unreviewed interface.


## P07 current upstream reconciliation (2026-12-08)

Main at `065527cdd6cd53da16859b4d9567711ccc41b619` is now merged into F15 by `b5e1bcb6add551385821a44856497f6a36f64842`. Current design is **p07-upstream-1**; [upstream-reconciliation.md](upstream-reconciliation.md) and [upstream-review.json](upstream-review.json) distinguish merged source, pending PR code and remote D/B design. P06/P05 directions below are history where superseded. Original money/import policies stay selected. Current contracts remove obsolete format/source-lock blockers, use the merged global lock order, snapshot-only consumer reads, D stable stay/field policy and PostgreSQL finance-owned bounded evidence. Actual F15 review/G6 and missing producer/consumer delivery remain blocked; no pending PR is silently merged or accepted for another owner.


## Actual authorization and scope

User instruction (verbatim, recorded client date 2026-12-03, Asia/Saigon):

> bây giờ bạn hãy tự đề xuất ra phương án tốt nhất cho các vấn đề này và áp dụng luôn cho tôi, nhớ giải quyết toàn bộ vướng mắc cho tôi nhé

This authorizes C to choose and apply concrete technical designs for the remaining questions. It is not a fabricated lead/BA role, consumer acceptance, delivered producer contract or source-lock review. The five P02 choices remain settled. This document answers every Q01–Q63 from the last question list, replaces missing C-owned choices with explicit values and supplies complete reviewable handoffs. No production Java/migrations or frontend files are edited before the actual admission gates. “Resolved design” does not mean implemented/tested/accepted by another owner.

Current design revision: **p06-concrete-1**, recorded 2026-12-03 (Asia/Saigon). Earlier R01–R10 tables remain historical issue definitions; use this document and the four external actions below for current disposition. New values are TECHNICAL choices under the user's delegation, never attributed to nonexistent BR text or invented approvals. Existing US/AC IDs, original GWT/source links/statuses remain intact.

## P07 amendments to historical answers and external actions

| Historical item | Current disposition / authoritative replacement |
| --- | --- |
| Q08, E04 S3 | Retired. C-owned bounded PostgreSQL BYTEA with metadata/SHA/size check; no S3 credentials or student ProfileEvidence dependency. Own G6/backup review remains, not a storage-provider selection question. |
| Q28, Q31 25s override | Reuse PR61 shared ContentionRetry and default 30s statement/5s lock timeout when merged. No C timeout/retry duplicate. Batch bound remains250. |
| Q54 FINANCE_ADJUST | Use exact pending catalog FINANCE_CHARGE_ADJUST. PR61 availability and fresh actor role/session capability remain actual integration questions. |
| Q61/Q62, E01 | Main already supports S2 formats and locks the five BSP sources. F15 draft registration and strict validation are now real; actual F15 admission/source decision review remains. |
| E02/E03 | Pinned D stay/guard/FINAL/feed decisions and A consumer requirements replace unknown-choice questions; actual accepted signatures/adapters/wiring remain required. |
| Publication/reference/ack, D money | Current snapshot-only read ports, separate stream counters, no producer ack, and minimal no-amount D projection are in contracts/external-handoff.md. Two blocked draft refinements are explicitly logged. |

The numbered P06 answers below preserve historical decisions and user provenance; they are not a second competing implementation contract. Current outstanding questions Q01–Q11 are in questions-before-implementation.md. No fresh human approval is recorded by this amendment.

## Historical P06 answers (superseded where the P07 table below applies)

### R01

Owner boundary: C + lead for mandatory review; choices filled by C under current user delegation.

**Q01 —** Reading, register limit, consumption and tariff: NUMERIC(18,6), 0..999999999999.999999. Whole-VND original/line/adjustment amounts: NUMERIC(28,0), absolute max 9999999999999999999999999999. BigDecimal/BigInteger only; exact rational intermediates, no MathContext truncation.

**Q02 —** Zero utility tariff is allowed (a free utility still has an explicit effective tariff); readings/rates nonnegative, signed adjustments permitted, adjusted invoice charges remain >=0. API decimal syntax uses dot, no exponent/grouping/NaN/infinity, <=6 fractional places; normalize output without negative zero or redundant zeros.

**Q03 —** Reject out-of-range/scale values as 400 VALIDATION_FAILED with field errors; reject a calculable output exceeding amount bound before any write, no clamp/overflow/partial issue. Aggregates are exact unbounded integer computations, not silently cast to long; pagination/export use decimal strings.

**Q04 —** Canonical facts must form non-overlapping billable segments. Two distinct segments starting at the same instant or overlapping are SOURCE_CONFLICT/incomplete; no fallback silently chooses one. Q1 earlier-segment tie is therefore total on valid segments; UUID utility ties use unsigned canonical 16-byte order.

### R02

Owner boundary: C + storage/operator; no actual provisioning or credential claim.

**Q05 —** CSV only for F15 reading import: RFC4180 comma separators, UTF-8 with optional leading BOM, exactly meterId,observedAt,registerValue,unit,evidenceReference header in that order. Header names case-sensitive; blank trailing lines ignored, embedded NUL/bad UTF-8/extra/missing columns rejected. Manual JSON rows use identical typed validation.

**Q06 —** File/evidence max 5 MiB (5242880 bytes), import max 50000 data rows, manual JSON import max 500 rows, identifiers <=128 Unicode code points, reasons/notes <=1000, opaque revisions <=128. Enforce stream limit before storing beyond bound; 400 VALIDATION_FAILED, existing 415 for unsupported Content-Type. No shared 413/503 mapping required.

**Q07 —** observedAt must be ISO8601 offset timestamp (Z or explicit offset), parsed to UTC; reject missing offset, >microsecond nonzero precision or future observation relative to injected Clock. Input unit exactly kWh for electricity/m3 for water; dot decimals only. Preserve real observation; do not relabel late observation as boundary evidence.

**Q08 —** Private S3-compatible durable object store through finance EvidenceStore port; HTTPS outside local tests, no public ACL/listing, opaque UUID key, SHA-256 digest, verified size/type metadata, no arbitrary client URL/path. Operator supplies endpoint/bucket/credentials externally. Raw streaming POST upload uses standard Content-Type and query kind/requestId, avoiding multipart defaults/new CORS headers.

**Q09 —** Structured replacement/rollover evidence contains old/new meter IDs, effective boundary, old-final/new-opening observed readings, registerLimit for rollover, observation list, reason and authorized server evidence reference. CSV/UTF-8 text or JSON attachments only in F15; PDF/images/receipt uploads remain F16 or separately reviewed, not invented requirements.

**Q10 —** All Active Finance may read scoped F15 evidence across buildings; other roles denied except an explicitly approved producer contract projection, which never exposes raw evidence. Downloads are attachment streams with nosniff and generated filename. Missing/quarantined evidence produces explicit incomplete input; no public URL. Unreferenced staging may expire after 24h; accepted/linked evidence follows retention holds.

### R03

Owner boundary: C choices; lead/consumers review; no BA policy replacement.

**Q11 —** Tariff applicability is meter-assignment-specific: key meterAssignmentId + utility + effectiveMonth. A room with replacements sums each supported segment at its assignment-month tariff, rounds combined room utility cost once, then allocates to all resident nights. No global implicit fallback tariff.

**Q12 —** Initial tariff may cover the assignment creation month (month key day 1) only before that assignment-month has an accepted priced/issued basis; this is initial setup, not an ordinary retrospective schedule. Missing past-month tariff stays incomplete until explicit evidence-linked correction/bootstrap review, never fabricated historical price.

**Q13 —** Unapplied future tariff may be superseded/cancelled by an append-only amendment with reason/expectedRevision; previous revision remains. Never mutate an effective/used row. Effective erroneous tariff uses correction history and linked adjustments instead of rewriting billed snapshots.

**Q14 —** Rate correction identity is UUID sourceCorrectionId referencing original tariff revision, corrected facts and reason. Finance computes delta versus last posted basis, finds affected student-month/room attribution through finance-owned snapshots, invalidates unissued preview and posts linked adjustments for issued originals.

**Q15 —** Create meter assignment and replace meter commands are distinct. Replace locks both meter IDs and room/utility guard, closes old effective interval through a new immutable assignment revision and opens new interval atomically. Scheduling future intervals allowed; retroactive change only reasoned correction with impact analysis, not ordinary assignment mutation.

**Q16 —** Intervals are [from,to), nonempty; null to means open-ended. Copy immutable utility onto assignment with composite FK (meterId,utility)→meter(id,utility). Serialize under finance-owned meter and room-utility guard rows, requery all overlaps after locking; protect both meter→room and room/utility→meter. No btree_gist/shared DB extension required.

**Q17 —** An invalid import is immutable: corrected resubmission creates a new import referencing parentImportId and new source digest; original report retained. Accepted reading changes append revision via correction endpoint using UUID sourceCorrectionId, nonblank reason and evidence; pre-issue invalidates preview, post-issue adjustment, never overwrite billed value.

**Q18 —** No unsourced numerical anomaly threshold. Structural conflicts/gaps/reversal without rollover evidence are blocking exceptions. Finance may annotate a nonblocking review observation with reason/evidence, but cannot override invalid boundaries or conflicts into valid data; acceptance remains whole-file and valid identical duplicates count once.

### R04

Owner boundary: Producer versions below are offered v1 contracts, NOT real delivered revisions or invented assignments.

**Q19 —** D offer: finance.contract.ResidencyFactsPort v1, effective/recorded facts with student/stay/room UUID, half-open check-in/out/transfer segments, corrections, coverage, revision. getFacts and acquireBillingGuard join caller transaction; unavailable is typed incomplete, never empty-success. D remains implementation owner; actual delivered SHA/date must be supplied by D.

**Q20 —** Offer EffectiveHousingFactsPort v1 implemented by housing owner lead designates; historical rent/type segments, creation boundaries and revision. No named developer or delivery date is fabricated. Existing housing has no such published query; C must not bypass it with foreign SQL.

**Q21 —** Finance publishes GeneratedObligationGuard v1: under existing housing locks then finance publication fence, returns room/type maximum protected billed month, including gaps and preserved future originals. Housing scheduling uses it before write; no rewriting old obligation. Owners adopt protocol before integration.

**Q22 —** F16 offer within same finance module: ReceiptPosting v1 with trusted receivingAccountId + canonical bankTransactionReference, receipt/effect UUIDs and exact amounts; post/reverse/move commands join same transaction. C-F16 owns real delivery; assigned version v1 is a proposal, not evidence it exists.

**Q23 —** A offer: FinancialOutcomeConsumer v1 and PostedBalanceQuery v1; A-owned notifications/report modules import finance.contract, never identity/platform→finance. C writes durable finance_outcome; A polls through published port, dedups by eventId+recipientId. Actual A module name/acceptance remains external, not a fake source.

**Q24 —** Every source returns AVAILABLE_COMPLETE, AVAILABLE_INCOMPLETE or UNAVAILABLE plus safe reason codes, coverage intervals, known facts and source revision. Complete empty facts must include explicit complete coverage proving no stay/data. Exceptions/timeouts become incomplete safely; no production default-zero adapter.

### R05

Owner boundary: C-defined protocol; all-writer adoption/lead review remain external.

**Q25 —** Order: identity role→user_account when needed; housing building→room_type→room; finance student guard; meter guard; room-utility guard; assignment/tariff guard; student-month guard; invoice guard; receipt/claim guard; singleton finance publication fence LAST. Within each tier unsigned UUID/key order. Every callback must declare lock footprint before acquisition; no earlier-tier lock after later tier.

**Q26 —** Standalone finance commands use READ COMMITTED. Actor authorization uses identity published guard or checks specified by A; housing/source guards use owner port. Finance guard rows use INSERT ON CONFLICT DO NOTHING then SELECT FOR UPDATE; creation follows sorted key order under earlier tiers. Publication fence singleton allocated by technical migration, no fabricated business data. Re-read invariant queries after locks.

**Q27 —** D/housing fact changes and scheduling affecting billing acquire compatible finance/source guards in the same order/transaction, or the integration is blocked. Issuance re-fetches facts and recalculates all selected cases after acquiring guards. A version-only double check without exclusion is explicitly rejected.

**Q28 —** Standalone command local lock_timeout=5s, statement_timeout=25s (below existing 30s default). At most 2 retries after complete rollback for SQLSTATE deadlock/serialization/lock timeout, 100ms then 300ms; reauthorize/refetch on retry. Do not retry arbitrary errors or caller-owned outer transactions. Exhaustion→409 CONCURRENT_RETRY, never pretend success.

**Q29 —** Each unsafe JSON command includes requestId UUID; raw upload supplies query requestId. Idempotency uniqueness actorAccountId+operation+resourceKey+requestId, canonical SHA-256 payload hash, exact stored result; same identity/different payload→409 IDEMPOTENCY_CONFLICT. Natural uniqueness student-month/receipt protects across actors. Financial keys retained with financial history, not expiring into duplicate effects.

**Q30 —** Stale preview returns 409 REVISION_CONFLICT with safe revision reason, never silently recalculates-and-issues. Finance explicitly creates/reviews refreshed preview before a new issue attempt. Existing committed originals/no-charge results reused as immutable outputs; changed completed result requires correction path.

**Q31 —** Maximum 250 distinct selected student-months per billing batch; reject duplicates/overflow at API. Bulk-fetch all room residents for denominators even if not selected; selection never changes shares. No partial commit/chunked issuance hidden behind this limit; 25s timeout rolls back entire attempt.

**Q32 —** Receipt identity is receiving-account UUID + trimmed NFC bank reference (case-sensitive, max128, bank feed/manual evidence must verify it), never amount/time heuristic. Claim decision+receipt/effect+financial outcome share transaction. Wrong invoice move only after authorized F16 eligibility, stable receipt ID, sorted both-invoice locks; both changes or none, immutable reversal/repost history.

### R06

Owner boundary: C resolution; exact temporal interpretation is an explicit affected-consumer review item.

**Q33 —** Authoritative FinancialReference v1 is {referenceId UUID, asOf UTC instant, ledgerRevision integer-string}. Commands allocate monotonic revision under publication fence held to commit. Read-reference acquisition takes compatible shared fence, then captures committed revision in one transaction; repeats pass referenceId. This is not a claim PostgreSQL commit wall-clock is known.

**Q34 —** postedAt is financial acceptance time sampled from injected Clock while holding publication fence, not a backdated service timestamp or claimed physical commit timestamp. Only committed rows visible at captured ledgerRevision and postedAt<=asOf are included. A time-only request creates a new explicit reference; two such requests can capture different cuts while writers commit. Repeating the SAME referenceId cannot gain a late commit. This distinction must be consumer-reviewed; if physical commit-at-wall-clock semantics are required, block this slice pending an approved DB commit-timestamp solution rather than fake it.

**Q35 —** Events have monotonic ledgerRevision and per-transaction eventOrdinal; tie order (postedAt,ledgerRevision,eventOrdinal,id) stable. Exact original financial reference is saved with report/export. Future asOf rejected 400; revision/cut and posting-time filters both applied. Source/service time never substitutes for posted time.

**Q36 —** One query statement derives per-invoice totals and aggregate from the same committed revision/asOf and permitted record set. A paginated details/export uses referenceId and immutable scoped selection; no OFFSET across a live unpinned set. FinanceReadiness returns reference/revision but D still rechecks under guard before finalization.

**Q37 —** asOf beyond now→400 VALIDATION_FAILED; unknown authorized reference→404; retained reference whose source/history unavailable→200 incomplete with reason HISTORY_UNAVAILABLE, authoritative totals null; no zero substitution. Reference rows retained with any dependent report/invoice/dispute; no expiration invalidating active evidence.

**Q38 —** A reauthorizes export at execution and compares permission/scope fingerprint bound to reference; changed scope→409 REPORT_SCOPE_CHANGED requiring fresh report/reference. No silently broadened/narrowed export presented as the old reconciled report; A owns this consumer implementation.

### R07

Owner boundary: C supplies finance contract; D/BA alone control administrative state.

**Q39 —** D adapter validates actor session/operation and own stay/building scope, then builds trusted server-side ClearanceContext {actorId,studentAccountId,stayId,scopeRevision}. No browser role/building JSON used as authority. C validates target/context through published port; mismatch→safe denial, not invoice/evidence disclosure.

**Q40 —** D ResidencyFactsPort v1 returns stay bounds, actual departure and applicable month coverage derived from real effective segments, including transfers/overstay/late correction and completeNoStay proof. C computes final-charge coverage against that revision; expected_end_date alone never proves departure.

**Q41 —** FinancialReadiness v1: identities, FinancialReference, finance revision, sourceComplete, finalChargesComplete, nullable positiveOutstandingVnd, nullable knownPositiveOutstandingVnd and blockingReasons enum SOURCE_UNAVAILABLE/SOURCE_CONFLICT/MISSING_READING/MISSING_TARIFF/MISSING_RESIDENCY/UNISSUED_FINAL_MONTH/UNRESOLVED_CORRECTION/POSITIVE_DEBT/HISTORY_UNAVAILABLE/STALE_REFERENCE. D receives no invoice list/bank/receipts.

**Q42 —** D finalization holds housing/source guards then finance student guard FOR UPDATE; current C readiness query joins same transaction, checks fresh facts, captures publication reference and never writes D state. Receipt/adjustment/issue for that student must wait on same student guard; notification is not a synchronization primitive.

**Q43 —** Finance outcome includes eventId/studentId/financeRevision. D marks cached readiness stale, dedups eventId, queries latest result; events at-least-once and out-of-order revision cannot overwrite newer result. Before finalize always fresh synchronous check even if no event delivered; producer failure remains pending/incomplete.

**Q44 —** Select the least invasive D handoff: after already completed clearance, C posts legitimate correction and emits FINANCIAL_READINESS_CHANGED; finance result becomes positive/incomplete as applicable, D records/reviews according to its own approved workflow. C neither auto-reopens nor creates a new D state. Whether D reopens is a D/BA decision and cannot be manufactured by C; dependent transition remains explicitly outside C delivery.

### R08

Owner boundary: C-owned physical design selected; G6 and A/D operational acceptance not fabricated.

**Q45 —** Use stable identity tables plus append-only typed reading/assignment/tariff revisions, finance_month_result_revision and finance_ledger_event. Month-result current projection lifecycle PREVIEW/NO_CHARGE/ISSUED (technical labels only, not D state); controlled reopen creates new revision, original invoice unique forever. Snapshot basis is finance-owned minimum facts, never cloned residency lifecycle.

**Q46 —** sourceCorrectionId UUID unique per correction command across target identity; require same target/basis/payload for replay. Invoice reference DMS-INV-<full lowercase UUID without hyphens>, immutable unique <=40 chars; separate UUID primary key. No monthly increment sequence races, no Student ID in reference.

**Q47 —** Select C-owned finance_outcome, not an unavailable A transaction port. Same transaction as source/ledger event; immutable eventId+type+sourceId+sourceRevision+recipientId, minimal payload. A reads via finance.contract, owns delivery/retry/preference and eventId+recipient dedup; producer retry interval 1/5/30 min then hourly, retries retained until acknowledged/authorized recovery, not silently deleted.

**Q48 —** PK/FK/NOT NULL/UNIQUE and value CHECKs detailed in data-model.md P06 table. Meter/room temporal and adjusted-charge nonnegative cross-row invariants use guards and real race tests, no unsupported cross-table CHECK. Technical guard/idempotency/history/outcome/reference tables belong to finance; no room_assignment/audit clone, no F16 receipt table created by F15.

**Q49 —** C prepares separate finance changelog files in dependency order; lead-coordinated owner adds master include after identity/student/housing/accommodation. Prefix tests run directly through Liquibase before full master boot. One table/index/FK/check per changeset; fresh+populated upgrade+failure+restart tests; old applied changesets untouched.

**Q50 —** All finance evidence/basis/outcomes/reference rows carry dependency links to retained invoices/unresolved corrections/disputes. A/D receive a published retention-hold query/command offer; cleanup requires no active hold and authorized archive verification. No C direct edits to their cleanup internals. Immutable audit reference IDs persist, no copying raw student dossiers.

**Q51 —** Choose calendar accounting year (01 Jan–31 Dec, Vietnam) as technical baseline requiring Finance/lead confirmation if institution fiscal year differs; retain >=10 calendar years after relevant year end, extend indefinitely while unresolved/dependent. Operator provides private archive bucket/versioning/backups; deletion is not implemented in F15. Archive outage returns HISTORY_UNAVAILABLE/incomplete; no fallback to missing history as zero.

### R09

Owner boundary: C has specified wire catalog; A/lead/affected consumer freeze is still real external work.

**Q52 —** Full proposed HTTP catalog is generated in contracts/http-api.md and openapi.proposed.json p06-concrete-1: existing 13 operations plus meter/detail/assignment/history, replacement, reading/history/correction, import resubmission, tariffs/detail/history/amendment, private evidence upload/metadata/content, finance audit, result history, adjustment list and reference capture. No D transition/report/QR/UI endpoint assigned to C.

**Q53 —** Every command DTO is closed additionalProperties=false, explicit required fields, requestId UUID, expectedRevision when revising existing resource; bounds in validation-limits.json. Page/size=0/20, size max100, whitelisted sort plus UUID tie; examples include fractional readings, safe replay, stale conflict and incomplete total.

**Q54 —** FINANCE_METER_MANAGE/READ, FINANCE_READING_MANAGE/READ/ACCEPT, FINANCE_TARIFF_MANAGE/READ, FINANCE_BILLING_PREPARE/READ/ISSUE, FINANCE_ADJUST, FINANCE_INVOICE_READ, FINANCE_AUDIT_READ, FINANCE_EVIDENCE_MANAGE/READ: Active Finance only across dormitory; Admin-only denied, explicit role union preserved. A applies shared enum/grant change only after coordination; C prepares exact catalog in HTTP handoff.

**Q55 —** Do not introduce 503/SOURCE_UNAVAILABLE ErrorKind. Known missing/unavailable producer in a readable preview/balance→200 complete=false with reasons/null totals; issue attempt→409 BILLING_BATCH_NOT_READY; DB/storage unexpected outage→existing generic 500 INTERNAL_ERROR, no private details. Shape/bounds→400 VALIDATION_FAILED; existing 401/403/404/405/415/429 preserved.

**Q56 —** Use p06-concrete-1 for the complete C-offered wire design. User authorized C to choose/apply engineering defaults; no affected consumer name/signature or ready status invented. Send/merge only after actual lead/A/D/consumer review through established process; current artifacts are reviewable handoff, not fake freeze evidence.

**Q57 —** No agreed Sprint1 endpoint/status/cookie/field is removed or renamed. Draft F15 changes: tariff requires meterAssignmentId, mutations require requestId, nullable incomplete totals, line calculation/sourceRefs and financialReference. Affected future A/D/F16/HTTP consumers must adopt these exact shapes; record their actual acceptance, no frontend edit/test assignment.

### R10

Owner boundary: External actor actions cannot be carried out by a C-only design choice.

**Q58 —** Offer lead-owned checker PR recipe: accept S1|S2 US/AC/TC, existing BR namespaces plus literal BR-S2-<domain>-NN; strict malformed-ID tests and old S1 regressions unchanged. Exact patch proposal in contracts/external-handoff.md; no unilateral checker/CI change.

**Q59 —** C supplies feature-specific registry delta with original IDs/sources/statuses unchanged. Lead/source reviewer validates actual five-source expansion; source-lock updated by authorized HUMAN only, agent never trace.py lock. A direction choice does not hash-review another person’s source set.

**Q60 —** Canonical gate update owner remains lead/source reviewer; C supplies current feature gate, findings/counterexamples and analysis. User delegation does not fabricate an authorized reviewer identity, canonical approval or G6 entry.

**Q61 —** Select US001–003 first as engineering delivery order after E01–E04 that affect them, then real-producer calculation→issue→adjustment/payment/balance→clearance/consumers. No AC marked ready merely to start implementation; only exact admitted ACs with actual required review records may execute.

**Q62 —** External action ledger E01–E04 records requested producer/consumer/lead/operator roles and deliverable artifacts, with actual assignee/version/date blank until supplied. Absent source blocks affected path; no fake delivery date, production stub or cross-owner direct edit.

**Q63 —** C owns financial domain/HTTP/schema/race tests; D/B own real allocation/residency command and capacity tests; A owns report/delivery consumer tests; housing owner scheduling race; F16 receipt posting tests. Cross-owner tests use actual adapters/revisions. Full unchanged CI/evidence at same SHA, no skip/waiver or frontend deliverable.

## Complete source/proof map

| Choices | Original source basis / exact locator | Existing affected AC group | Expected proof |
| --- | --- | --- | --- |
| R01/R02/R03 | BIL `### 2.1 Capture, import and validate meter readings`, `### 2.2 Prepare and reconcile monthly charges`, `### 5.2 Deferred case and technical refinement`; current user delegation for new bounds | AC-S2-F15-002-01..08/003-01..03/005-01..04 | invalid final row atomicity, scale/max boundary, rollover/duplicate, time/price/rounding ties |
| R04/R05 | BIL `### 2.2 Prepare and reconcile monthly charges`, `### 2.3 Issue monthly invoices and recover a run`; RES `### 2.3 Record check-in or a transfer`; Room BR-RM-39/54/55 and BR-RT-15/16/32; architecture Persistence and concurrency | US-S2-F15-004/006/007/008/009/010 | real producer contract + races/rollback, no direct SQL/cycles/fakes |
| R06/R07 | BIL `### 2.4 Adjust issued charges and calculate debt`; RES `### 2.4 Cancel before check-in or record checkout`, RES-Q03; NOT `### 2.3 Generate, reconcile and export a debt report` | AC-S2-F15-008-01..05/009-01..04 | same reference/cut reconciliation, commit interleaving counterexample, fresh D check and outage |
| R08 | NOT `### 2.5 Retain notices, financial records and accommodation audit history`, NOT-Q04; BIL original basis preservation; constitution V | AC-S2-F15-010-01..04 and DB-backed criteria | fresh/upgrade/constraint/race, retained dependency/archive failure |
| R09/R10 | constitution III/VI/VII/IX, architecture HTTP and security, TRACEABILITY_CONTRACT §§2–3/5–7; existing platform-http agreement | all affected ACs, original S1 impacts preserved | cookie/CSRF/operation/row-scope/HTTP/OpenAPI, source/checker strict and actual human reviews |

Full BIL/RES/PAY/NOT/ROOM/ROLE paths and literal source locators remain in spec.md per AC and refinement-decisions.md. Those sources are unchanged; this is feature-owned engineering design, not replacement BA text. Detailed wire shapes: contracts/openapi.proposed.json; values: contracts/validation-limits.json; dependencies: contracts/external-handoff.md; physical structure: data-model.md.

## Historical P06 external actions — see P07 dispositions above

| ID | Requested owner, NOT claimed actual assignee | Exact action / unblock evidence | Affected area |
| --- | --- | --- | --- |
| E01 | Lead/shared checker owner + authorized human source reviewer | Execute reviewed S2 checker compatibility/self-tests; register reviewed delta; review five-source set and human-only lock; canonical design/G6/accepted-slice records | all canonical admission |
| E02 | D + lead-designated housing engineer + A + C-F16 | Implement/accept offered v1 ports, guards, real producer facts; supply actual revision/owner/availability and cross-owner tests; all-writer global lock participation | room verification, calculation/issue/balance/clearance/delivery integrations |
| E03 | Lead + affected A/D/housing/F16/HTTP consumers; D/BA for D state only | Review concrete p06 wire/schema/temporal reference semantics and permission catalog; A applies shared grants. D decides own post-clearance workflow if it needs a state change | full wire/authorization/global semantics freeze; no C D-state edits |
| E04 | Deployment/storage operator + lead | Provision private durable S3 bucket/endpoint/credentials/retention/backups and choose shared backend config/dependencies through approved engineering process; actual environment proof, not dummy keys | input/evidence production durability |

The user's delegation resolves C-owned design choices; it cannot instantiate missing producer code, a storage account, or another person's review. No request is made for the user to re-answer 63 questions. C has prepared concrete implementation contracts instead. Implement only admitted, ready slices after their applicable E-actions, never bypass via fake source/data/approval. Wholly vacant utilities remain deferred; conditional dormitory-cost fallback is not activated by this technical delegation. No refund/write-off/credit transfer, no new D transitions.

## Additional protocol precision from counter-review

- Idempotency claim is a technical first tier after actor identity guards and before housing/source/finance business guards. Insert/lock finance_request by natural key; pending response is visible only inside the uncommitted command transaction. The handler must replace it with the final safe response before commit. Concurrent same-key claims block until commit/rollback, then compare payload hash and reauthorize before replay. Caller-owned nested ports reuse outer command context and never claim a new earlier-tier request lock after business locks. Failure rolls back claim and all DB effects; an uploaded orphan stays staging-only and may expire24h.
- Publication fence also stores last_posted_at. Sample injected Clock only under the fence; a write with clock earlier than last posting is rejected409 CLOCK_REGRESSION, never backdated. A current read detecting clock regression marks incomplete SOURCE_CONFLICT, not zero debt. Equal timestamp is allowed with revision/eventOrdinal ordering. This is technical anti-backdating and is not a claim of physical commit-time evidence.
- Correction-origin table belongs in finance/000 support after evidence, so assignment revision source-correction FK can exist before reading module file004. Current-revision pointers use preallocated child UUIDs and DEFERRABLE INITIALLY DEFERRED FKs (added after both tables exist), avoiding impossible immediate cyclic NOT NULL inserts. No transient null is claimed allowed by an immediate NOT NULL constraint.
- File validity and monthly coverage are separate: a valid first baseline can be accepted without next month's closing; missing closing holds charge readiness. Manual JSON must match complete staged source; users cannot upload a bad CSV then accept a selected valid subset as manual input.

### Independent meter/import/tariff slice boundary

US001–003 do not need fake D residency or historical housing adapters. For a meter assignment, Finance is dormitory-wide; the approved new finance-owned FK to existing room validates room identity, mapped to safe NOT_FOUND on missing target, without a direct foreign table/repository query. Actor permission is checked first. Housing metadata/catalog can remain its existing approved read API; C does not duplicate it. Historical room/type/rent/residency input ports are needed for US004 onward, not invented as a universal prerequisite for reading acceptance. Cross-module FK/G6 review is still E01/E03; no applied schema or foreign internals changed. E02 actual all-writer/source contracts continue to block dependent calculation/issue/clearance paths, not unrelated local arithmetic or accepted meter-only work.
