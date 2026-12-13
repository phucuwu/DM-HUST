# Finance prefix schema recheck — 2026-12-08

## Finance014 accepted CSV source attribution — 2026-12-10

Six append-only owned changesets add the immutable acceptance-row table, composite key, parent import FK, exact reading-revision owner FK, index/status bounds and history trigger. The original Finance012 import/report protection remains unchanged. The accepted revision is captured in the same guarded transaction as canonical resolution and parent acceptance; each inserted mapping must affect exactly one row. Old accepted sources are not backfilled with guessed canonical references. No existing changeset or master include is modified. PostgreSQL tests assert exact mapping, shared first-source provenance, late rollback and concurrent different imports; their runtime result remains pending this slice's CI.

## Finance013 request completion — 2026-12-10

The existing Finance000 replay table is reused. A claim must be acquired at the already selected early finance_request tier; it cannot first be inserted after business resource locks. Finance013 adds six append-only changesets: response-shape CHECK, deferred completion function/constraint trigger, immutable-response function/trigger and retained-row delete protection. No table clone, new global lock tier, data backfill or production-master edit is introduced.

JSON null represents an uncommitted in-flight claim only. The deferred trigger reads the final row, so INSERT→complete→commit succeeds while missing completion aborts the whole effect transaction. Updating key/digest/creation time, changing a completed response or deleting the replay identity fails. Existing completed object responses are preserved through upgrade; unknown/incomplete legacy responses are not replaced with invented results. RequestRepositoryIT covers these invariants and real concurrent replay using synthetic test-only meter effects. PostgreSQL execution remains pending its own runner SHA.

Actual implementation authorization: implementation-authorization.md, `## Actual user decision`; the current user also directs using the existing CI PostgreSQL runner and completing all C-independent work. This is C's engineering recheck, not a fabricated architect/lead G6 signature. Production migration-master inclusion remains a separately coordinated change.

## Sources compared before DDL

- `backend/docs/design/erd-v1.md`, deferred Sprint2 PAYMENT_OBLIGATION and effective price/association paragraphs: historical ERD does not define the new finance meter/ledger schema; do not copy historical obligation labels as tables or clone room_assignment.
- `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, `### 2.1 Capture, import and validate meter readings` and `### 2.2 Prepare and reconcile monthly charges`: room/utility meter, evidence, chronology, whole-file acceptance, historical rates. Literal headings checked against the source inventory; BA text remains unchanged.
- `specs/015-s2-metering-billing/data-model.md`, `## Exact owned relations, constraints and task ownership` and `## Transactional invariants and migration order`: physical selected support/meter prefix and later history relations.
- Actual `identity/001-identity-core.xml`, `student/001-student-profile.xml`, housing/accommodation migrations: reuse user_account(id), student(account_id), room(id). Existing application tables and all applied changesets stay unchanged.
- Constitution§V global order and P08 integration-v1: caller takes earlier source/parent locks; C never calls foreign-table repositories from its guard.

## Concrete decisions and counterexamples

| Area | Recheck / counterexample / disposition |
| --- | --- |
| Cardinality and FK direction | Finance guard is optional per existing student; FK points finance→student, not student→finance. Evidence actor references user_account. Room/utility and month guard composite keys protect absent-row races. No business data is seeded. |
| Meter keys | UUID PK, utility+normalized identity unique, id+utility candidate key for later composite FKs. Utility/unit CHECK preserves electricity/kWh and water/m3. NFC/Locale.ROOT canonicalization is a server responsibility; do not claim database collation matches Java Unicode lowercase. |
| Precision | NUMERIC18,6 overflow tested in PostgreSQL; PostgreSQL typmod can round extra decimals, so parser/server reject scale>6 before persistence. No claim that a NUMERIC column alone rejects excess source scale. |
| File durability | BYTEA bounded1..5242880, size=octet_length, digest syntax/media checks and nonnull actor/time. Actual digest computed by owning server command, not a claim of DB SHA validation without an extension. No profile table, S3 key or deletion workflow. |
| Guard order | Two-phase INSERT all absent rows then SELECT existing rows can lock a higher new UUID before a lower existing UUID. Corrected implementation uses one INSERT SELECT ORDER BY UUID ON CONFLICT DO UPDATE of the same technical key, RETURNING coverage. All existing/new guard rows are acquired in one order and held by caller transaction; this is technical guard churn only, not a financial obligation update. |
| Foreign FK locks | New guard insert may check student FK. The port explicitly requires caller's earlier parent/source locks; no late student SQL is introduced by C. Integration tests take those locks on synthetic fixture parents and observe real lock waits. |
| Correction identity | Origin correction uniqueness is sourceKind/sourceId/previous/corrected revision; later adjustment uniqueness remains invoiceId+sourceCorrectionId. One origin must still affect multiple invoices. |
| Production rollout | Only Finance-owned new XML is added. Prefix tests apply actual baseline master then available Finance files with same changeset identities. No JPA entities are auto-registered while production master lacks Finance, no default Finance HTTP endpoints are exposed, no duplicate Liquibase startup service bypasses master coordination. |

## Actual RED evidence and next proof

Draft PR62, head `3e972ce639f823af4c5ded96af3364ad09f90974`, backend run48099355038, artifact16185833132 (`junit-4e9c4dcd2ce3d05d60eed992eecba9313dc7a91a`). The artifact identifies the PR merge SHA separately from source head.688 JUnit test cases,2failures/0errors/0skipped; only MeterSchemaIT fails, because finance tables do not exist. This is meaningful PostgreSQL RED, not Docker/missing-file/compile failure. Baseline run48098638083 was superseded/cancelled, not a PASS claim.

After adding000/001, the same schema tests must pass on CI; new guard tests must prove mandatory read-write transaction, rollback and competing writer wait/commit. Local unit PASS cannot substitute for that proof. No original workflow AC is marked implemented by prefix schema tests.

## History prefix refinements before002..005 (selected, not yet applied)

The current-revision FK must include its owner: `(current_revision,id)`→revision`(id,parent_id)`. A FK to revision.id alone permits reading/assignment/tariff A to point at B's revision. MeteringHistorySchemaIT records this counterexample and deferred parent-first insertion. Append-only history is enforced by Finance-owned UPDATE/DELETE rejection triggers; current projections remain writable through owning commands.

An initial tariff revision is not a source correction. Its source_correction_id/reason are nullable for CREATED; corrections and amendments still require their actual reason/evidence/source identity. No fake correction is seeded to satisfy initial creation.

Java Locale.ROOT lowercase can expand128 valid source codepoints (for example128 dotted-I characters become256 codepoints). The normalized identity column needs derived capacity512 while the public identifier bound stays128. Resize in a NEW002 changeset; never edit applied001. This is internal derived storage, not a new user-facing limit or contract change. PG-specific NFC/locale equivalence is not assumed.

## Month-result and original-invoice prefix

Finance006/007 implement the selected relations from data-model.md. A unique student/month result and unique invoice/result prevent a second original. The result projection references its own revision, revision number and state through a deferred composite FK. An invoice's billed basis references the revision and result together. These constraints reject a reference to another result's revision.

Result revisions and issued originals reject UPDATE/DELETE using the existing Finance history trigger. Invoice due dates use the Vietnam issuance date, ledger revision is positive and a collectible original amount is positive. Zero-charge results use the existing NO_CHARGE result state. The schema alone does not enforce batch readiness, line reconciliation, source authorization or transactional event publication. Those command/ledger tasks remain open.

InvoiceSchemaIT uses a fresh actual PostgreSQL schema, first rejects a parent with no current revision at commit, then inserts its owned revision and original, rejects another original, and rejects history mutations. Local test compilation passes. Real PostgreSQL execution is pending the next runner revision. This is the user's authorized C-owned implementation and an engineering review, with external G6/master coordination still recorded separately.

## Charge lines, adjustment and ledger/outcome prefix

Finance008–010 add the remaining selected owned relations. Charge-line source columns are nullable only when inapplicable to the line kind. RENT requires rent_revision and leaves reading/tariff revisions absent. ELECTRICITY/WATER require reading/tariff revisions and leave rent_revision absent. This technical representation preserves the applicable real source identity and avoids inventing references. Exact JSON basis and references remain mandatory. The calendar CHECK derives the actual month length, including leap February. Reconciliation of line totals to the invoice remains a transaction-level command invariant.

Adjustment uniqueness is invoice_id plus source_correction_identity. A global unique correction would incorrectly prevent applying one corrected room reading to several student invoices. Nonzero signed deltas, a reason, actor, service month and posting revision are persisted separately from the immutable original. Nonnegative adjusted total still requires the owning guarded command.

Ledger deduplication uses both (kind,source_id) and (ledger_revision,event_ordinal). The schema preserves signed amounts and posting time without inferring a receipt from a claim or creating F16 data. Source existence and amount/sign mapping for polymorphic source IDs must be checked by the owning command. Internal zero-value result events are allowed without an invoice. No reader may interpret their absence as complete clearance.

Outcome uniqueness covers null recipients with a partial index. NOTICE and READINESS positions are unique within their own streams. INTERNAL positions must be absent. Gapless stream allocation and rollback require the publication-fence writer and are not established by these constraints alone. Financial references retain a cut/scope hash and reject future as_of values or mutation. Internal consumer reads still use the pure reference value.

ChargeHistorySchemaIT checks applicable source fields, leap-month boundaries, append-only histories, correction cardinality, source/ordinal uniqueness, posting-time boundaries and independent stream positions on actual PostgreSQL. Local compilation and structural trace validation pass; runtime evidence is pending the runner. These prefix tests reuse existing housing fixtures and create synthetic test-only source identities.

## Publication effect representation

Finance011 is an append-only CHECK after the already-pushed Finance010. The internal signed ledger convention increases debt for ORIGINAL/REVERSAL, decreases debt for RECEIPT, and allows either nonzero adjustment sign. Internal result events remain zero. PublicationWriteRepository.Posting rejects inconsistent signs and NUMERIC28 overflow before persistence. These are technical representation constraints under the user's delegated design choices. The source receipt remains owned by F16.

PostedBalancePolicy.Event uses positive receipt/reversal magnitudes. A ledger reader must map their signed stored amounts to magnitudes before calling that policy. ADJUSTMENT retains its signed amount. Existing consumer DTOs and money formats keep their agreed meaning. No receipt authorization or source verification is inferred from a syntactically valid Posting record.

## Import actor, immutable reports and atomic canonical linkage

Finance012 adds accepted_by with a user_account FK and a protected import transition. Actor in Finance003 remains the creator. A separate acceptor is needed when a different Finance member performs acceptance; the same member may do both. No role requirement is inferred from this FK. Fresh session/operation authorization remains the actual A integration dependency.

Only VALIDATED→ACCEPTED is a permitted update, with revision increment, acceptance time and nonnull acceptor. Source identity/digest, creator/time, parent and complete row report are retained. EXCEPTION and ACCEPTED imports reject updates/deletes; new imports cannot be inserted as already accepted. Existing accepted rows retain null accepted_by through upgrade, avoiding an invented historical actor. The upgrade test inspects that state explicitly.

Import insertion checks the retained evidence digest and a changed digest on resubmission. The read/write repositories preserve all report rows and support CAS acceptance in the caller's command transaction. Canonical ReadingWriteRepository accepts an optional importId only for a new reading. Its original four-argument constructor remains supported for manual/legacy callers. Existing duplicate readings retain their original import/source attribution.

These repositories assume complete source semantic revalidation and authorized actor context from the caller. They do not by themselves prove meter assignment coverage, chronology/rollover evidence, request-id idempotency, fresh authorization or a protected HTTP workflow. Those are remaining C command work and real A integration respectively. The PostgreSQL tests verify the owned persistence/rollback/upgrade invariants with synthetic uploaded CSV evidence.
