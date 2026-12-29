# Finance correction building blocks (2026-12-29)

Scope: F15-remaining-tasks Section 1.2, done by A for C under delegation record
`backend/docs/reviews/sprint2/27-approval-record-s2-f15.md`. These are internal
Finance components. No HTTP route, Spring bean wiring, Liquibase changeset,
AC status or `tasks.md` checkbox changes. AC-S2-F15-002-08 and
AC-S2-F15-007-01/02 stay `blocked` in the registry. The code links to them in
the same way as the earlier internal correction slices (CODE-S2-F15-295,
CODE-S2-F15-800).

## What already existed and was reused

| Component | Use here |
| --- | --- |
| `ReadReadingCorrectionSourceHandler` (#163), `ReadingCorrectionPolicy`, `ReadingSnapshotReadRepository.readForCorrection` and the retained rollover context (#161) | Actual source validation inside the command |
| `SourceCorrectionWriteRepository`, `ReadingWriteRepository.correct` | Retained origin and append-only reading revision |
| `RequestWriteRepository` (claim/complete) | Request replay and payload conflict |
| `FinanceBillingGuard`, `MeterWriteRepository.lock` | Student tier, then meter tier |
| `BillingIssueSelectionReadRepository` | Current result identity per student/month, including a reopened PREVIEW that keeps its original invoice, and MISSING |
| `UtilityCorrectionTargetReadRepository` (issued, room scoped) and `UnissuedUtilityCorrectionTargetReadRepository` (fail-closed PREVIEW/NO_CHARGE) | Coverage checks of the admitted scope |
| `MonthResultWriteRepository.reopen`, `ManageAdjustmentHandler` and its PostgreSQL proof `BillingIssueWriteRepositoryIT#linkedAdjustmentCommandReplaysRollsBackAndPreservesHistoricalBalance` | Financial effects composed by the caller in the tests |

## What was built

1. **`ReadCorrectionResultScopeHandler`** (`application/billing`).
   `discover(Request)` takes explicit room IDs, utility, a half-open month window
   and at most 250 admitted `(student, month)` keys. It needs a caller write
   transaction. The caller already holds the student billing guards. It
   returns one `Result` per admitted key with state `ABSENT`, `PREVIEW`,
   `NO_CHARGE` or `ISSUED`, the result ID, revision, current revision ID and the
   original invoice ID. `reopened()` marks a PREVIEW that kept its invoice. A
   SHA-256 `token` identifies the scope. Outcomes:
   - **empty**: no keys and no generated result in the checked scope → `Scope.empty()`.
   - **unknown**: an issued room invoice or any current PREVIEW/NO_CHARGE result
     in the window falls outside the admitted keys → `ScopeRefusedException(UNKNOWN_SCOPE)`
     with a bounded sample. The unissued reader's typed refusal is kept. Only an
     admitted key with the identical current identity covers a candidate.
   - **stale**: identity mismatch between readers, or `recheck(request, token)` with a
     changed token → `STALE`.
   - **too large**: more than 250 keys or rooms, or an overflow from either
     reader → `TOO_LARGE`. `UtilityCorrectionTargetReadRepository` gained the
     typed `TargetLimitExceededException`, a subclass of the earlier
     `IllegalStateException`, so the overflow can be told apart.
2. **`ManageReadingCorrectionHandler`** (`application/metering`).
   `correct(Command, FinancialEffect)` runs in a mandatory caller write
   transaction. The command carries the actor, request ID, reading ID, expected
   revision, replacement time and value, CORRECTION evidence, reason, admitted
   scope and expected scope token. The request fingerprint
   (`READING_CORRECT_V1`) binds all of these. Order of steps:
   1. Claim the request. A replay returns the stored `Outcome` before any
      guard, source read or effect.
   2. Refuse an oversized scope before taking guards.
   3. Take the student guards, then the meter guard.
   4. Reread the reading. A changed revision fails with `STALE_REVISION`.
   5. Recheck the scope token. A change fails with `STALE`.
   6. Read the actual source through `ReadReadingCorrectionSourceHandler`. A
      policy failure gives `SOURCE_REFUSED` with the policy reason.
   7. Require the touched rooms, utility and Vietnam months to lie inside the
      admitted scope, or fail with `SCOPE_MISMATCH`.
   8. If the scope holds generated results, require a caller `FinancialEffect`,
      or fail with `FINANCIAL_EFFECT_REQUIRED`.
   9. Insert the origin, append the reading revision, run the effect in the
      same transaction and complete the request.

   `ReadReadingCorrectionSourceHandler.Source` now also carries the meter
   utility and the rooms whose assignment covers a recalculated interval.

## Tests

| Test | Kind |
| --- | --- |
| `ReadCorrectionResultScopeHandlerTest` (3) | Unit: transaction, oversize, reopened/absent mapping, token recheck, unknown/stale/overflow typing |
| `ManageReadingCorrectionHandlerTest` (3) | Unit: transaction, input bounds, replay before guards/effect, fingerprint binding (`21` = `21.000`, `22` differs), oversize before guards |
| `CorrectionBuildingBlocksIT` (8) | PostgreSQL/Testcontainers, real Finance adapters |

The IT methods cover:

- discovery of ISSUED, PREVIEW, NO_CHARGE, reopened PREVIEW with its retained
  invoice, ABSENT keys and an empty window;
- unknown scope, both from an issued room invoice and from a PREVIEW in a room
  with no invoice line, a stale token after `savePreview` and overflow;
- an observation move (12 + 8 m³) with append-only history, replay equal to the
  original, `IDEMPOTENCY_CONFLICT` and a stale revision;
- a retained rollover refused when a touched edge changes, wrong-purpose and
  future evidence, room and month mismatch, all without request, origin or
  history, and an untouched-cycle correction that succeeds;
- `FINANCIAL_EFFECT_REQUIRED`, a failed effect rolling back
  request/origin/history, then a retry whose effect reopens the ISSUED result
  and keeps the invoice, and a replay that does not rerun the effect;
- real concurrency: a second same-revision correction waits on the guard and
  then fails with `STALE_REVISION`;
- T206: exact +30 and zero deltas from admitted targets, no posting for zero,
  one effect per invoice and origin (a second effect is rejected with full
  rollback), correction replay, historical cut 100 against current 130, due
  date unchanged;
- T206: a caller failure after the linked adjustment rolls back everything, and
  the retry posts exactly −20.

Test-first evidence: the tests were written right after the implementation, so
no strict RED-before-GREEN run exists. A mutation check stands in for it. With
the unknown-scope check in discovery disabled and the effect requirement in the
command disabled, `ReadCorrectionResultScopeHandlerTest` failed 1 of 3 and the
two targeted IT methods failed 2 of 2. All pass with the code restored.

## Review fixes (PR #250, Codex findings on 67ba8b5e)

All three findings were confirmed by a failing-first `CorrectionBuildingBlocksIT`
method (RED: 1 failure, 2 errors), then fixed:

1. **Vacated interval.** The scope check used only the replacement intervals. Moving
   the first observation (Sep 1) past its neighbour (to Oct 15) dropped the September
   interval, so an October–November scope was wrongly accepted.
   `ReadReadingCorrectionSourceHandler.Source` now carries `dependencies`: the
   replacement intervals plus the original intervals on both sides of the vacated
   observation, taken from the correction snapshot. Rooms come from assignments
   overlapping each dependency, and months are checked over all of them.
   Test: `movingAnEndpointPastItsNeighbourStillRequiresTheVacatedIntervalMonth`.
2. **Half-open month.** An interval closing at the first instant of a Vietnam month
   no longer requires that month, matching `RoomUtilityCharge`'s `[opening,closing)`
   window. Test: `anIntervalClosingAtTheNextVietnamMonthStartDoesNotRequireThatMonth`.
3. **Only observation.** A meter's only observation has no interval. Its dependency
   is now the original and replacement instants, scoped by the assignments covering
   them, so the correction no longer fails `SCOPE_MISMATCH`.
   Test: `aMetersOnlyObservationIsScopedByTheAssignmentCoveringIt`.

Registry: TC-S2-F15-002-129..131.

Round 2 (commit cb50e1f6). A correction that re-records the closing observation of
a retained full cycle, with the same time and value, passed the policy. But the
corrected revision references CORRECTION evidence, and
`RoomUtilitySourceReadRepositoryAdapter` recognises a cycle only through ROLLOVER
evidence on the current revision. Billing would then lose the cycle: 110 units would
become 10. RED: after the correction, the billing source showed no rollover evidence
at the closing point. Preserving the lineage would need a writer and source-reader
(or schema) change beyond this slice. The command therefore refuses fail-closed with
`ROLLOVER_LINEAGE_UNSUPPORTED` before any write, when a recalculated interval with
rollover evidence closes at the corrected observation.
Test: `correctingAReadingThatClosesARetainedRolloverIsRefusedBeforeBillingLosesTheCycle`
(TC-S2-F15-002-132).

Round 3 (commit 540f22d7). After one successful correction, the current revision
carries CORRECTION evidence. `ReadingSnapshotReadRepositoryAdapter` rejected that as
`EVIDENCE_PURPOSE_UNSUPPORTED`, so neither the same reading nor its predecessor could
be corrected again. RED: both new IT methods failed with
`CorrectionContextUnavailableException`. Fix, code-only: the snapshot reader now
accepts CORRECTION evidence on a touched current revision only when that revision is
the retained output of a reading correction. Its `source_correction` must name this
reading, `corrected_revision` must equal the current source revision, and the
evidence reference, actor and recording time must all match. The evidence integrity
and creation-time checks still apply. Every other CORRECTION reference and every
other purpose stays fail-closed. Such a revision never closes a retained cycle,
because the round-2 refusal stays in place, so no rollover is lost. The billing
source reads it as an ordinary value; both tests assert the billed value and no
rollover evidence.
Tests: `aCorrectedReadingCanBeCorrectedAgainAtItsNewRevision` and
`thePredecessorOfACorrectedReadingCanStillBeCorrected` (TC-S2-F15-002-133/134).

## Schema

No schema need was found. All persistence uses existing Finance tables
(`finance_request`, `finance_source_correction`, `finance_reading(_revision)`,
`finance_month_result(_revision)`, `finance_invoice`, `finance_adjustment`,
ledger and publication fence).

## Still open for Section 2.3

- A stable source admission that produces the admitted student/month keys and
  rooms: full-room roster and residency/housing producers (Section 2.1). Until
  then a PREVIEW/NO_CHARGE result anywhere in the window must be admitted, which
  is conservative.
- Recalculation of corrected charges and the real composition of the
  `FinancialEffect`: preview invalidation, reopening, NO_CHARGE first issuance
  and linked adjustments with authoritative amounts. Tests use trusted
  synthetic totals.
- Protected meter replacement and tariff history corrections on the same
  boundary. Audit emission. The public `POST /readings/{id}/corrections`,
  adjustment and reopen routes, with HTTP authorization, CSRF and OpenAPI.
  Races with F16 receipts.
- Correcting the closing observation of a retained rollover is refused
  (`ROLLOVER_LINEAGE_UNSUPPORTED`). Supporting it needs a lineage form that both the
  writer and the billing source reader consume: the corrected revision would have to
  keep a link to the ROLLOVER proof next to its CORRECTION evidence. That may need a
  reviewed schema change (G6).
- An issued invoice for a resident of the room that has no utility line for
  that room is outside the room-scoped issued reader. Admission must supply
  such keys explicitly.

## Task IDs this evidence supports

Suggested for the task owner to record as partial evidence. No task is checked
here.

- **T206**: the independent part is covered (admitted exact deltas, zero/no-post,
  one effect per invoice and origin, replay, rollback, historical balance).
  Source recomputation and HTTP remain.
- **T230**: the typed refusal is consumed by an admitted-scope orchestrator and
  proven on PostgreSQL.
- **T247 / T232**: the validator and retained rollover context are exercised
  end to end inside the command on PostgreSQL.
- **T046 / T054 / T055 (AC-S2-F15-002-08)** and **T098–T108 (US-007)**: partial
  internal evidence only. The vertical slices and ACs stay open.
- **T044 / T052 (AC-S2-F15-002-06)**: rollover refusal and preservation during
  correction only.
- **T056–T062**: none. Tariff corrections are not touched.

Registry additions: CODE-S2-F15-1201..1203. Test links use
TC-S2-F15-007-120..126 and TC-S2-F15-002-122..128, because `trace.py` caps the
last test-ID segment at three digits (`TEST_RE`), so the reserved
`-1201…-1299` test IDs cannot validate.
