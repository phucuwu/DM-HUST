# Internal atomic meter replacement (T044/T052 component)

Status: implementation candidate; no new public endpoint or cross-owner approval.
Basis: Metering/Billing BSP literal section 2.1 replacement/history; existing
AC-S2-F15-002-01, AC-S2-F15-002-06; T190/T191/T192/T195/T205 foundations.

## Command and ownership

C owns ManageMeterReplacementHandler.replace(actor, requestId, assignmentId,
expectedRevision, newMeterId, boundary, evidenceReference, reason).
All inputs refer to real retained Finance records. expectedRevision is the UUID
of the existing current assignment revision, not the numeric history counter.
The caller must hold fresh Finance authorization locks in the same write
transaction; there is no public facade or implicit permission grant here.

The command claims the actor-bound request, locks both distinct meter IDs in
existing sorted order, rereads and checks the current revision, refreshes the
injected Clock, verifies retained REPLACEMENT bytes/hash/purpose/time, and decodes
both actual observations. It preserves an existing finite assignment end.
It uses the existing close/insert repositories, validates both boundary readings
against the actual post-change Finance snapshot with ReadingBatchPolicy, stores
canonical IDs, then completes the replay response in the same transaction.
Any validation/storage failure rolls back assignment projections, immutable
revisions, readings and request claim. There is no synthetic reading/import.
No ledger, invoice, D assignment/residency table or shared master is changed.

Before changes, affected Vietnam months are checked for existing invoice lines
for this room/utility. Current NO_CHARGE basis is protected when matching or when
historical evidence cannot establish unrelatedness. A known v1 empty line basis
is distinguished from unknown/malformed history. Protected changes need the
separate linked correction workflow; ordinary replacement does not reprice an
immutable invoice. Existing previews remain historical and require source
freshness/recalculation before issuance, not silent reuse of stale fingerprints.

## Transaction and concurrent producer obligations

Existing command order: caller authorization -> request -> sorted source meters
-> existing Finance room/utility guard -> assignments/readings. No new shared
lock tier is claimed approved. The real future MonthlyChargeAdmission producer
must hold the same source meter guards through publication, verify complete
room/occupancy and compare actual source fingerprints before issuing. A fake
producer is not supplied. Concurrency with that unavailable runtime producer
remains NOT TESTED and gated; C-only replacement races have real PG tests.

## F15-REP-01: public DTO dependency cycle (OPEN; C + lead + API consumers)

Source: contracts/openapi.proposed.json literal #/components/schemas/ReplacementCreate required
oldFinalReadingId/newOpeningReadingId, versus ReadingBatchPolicy.problem
requiring an effective assignment for accepted observations.
Counterexample: a brand-new newMeterId has no assignment, so its required accepted
newOpeningReadingId cannot exist before the replacement creates that assignment.
Retained ReplacementEvidenceDecoder.Proof contains values and timestamps, not
canonical reading IDs. Preassigning a dummy room or disabling validation is invalid.

Proposed reviewed migration: command request references retained proof; server
atomically validates/persists both observations and returns their canonical IDs.
Keep the original contract/spec/source unchanged until consumer and lead review;
no incompatible HTTP endpoint is published by this component. Ordinary internal
replacement and the public contract review are separate deliverables. Full T044,
T052, authenticated HTTP and original AC lifecycle are not marked complete here.

## Evidence

Behavioral RED: the initial two command tests failed on the unimplemented command
(2 failures, 0 errors, 0 skips). Local focused suite includes real domain policy,
retained decoder, command tests and architecture rules. Seven new PG cases cover
finite-end/replay, mid-write rollback/retry, concurrent stale revision, later
accepted source hold, unknown historical final basis, zero-charge protected utility,
and known empty final basis. Local Docker is absent; PG execution must come from
actual GitHub backend verification, not test compilation or mocked success.
