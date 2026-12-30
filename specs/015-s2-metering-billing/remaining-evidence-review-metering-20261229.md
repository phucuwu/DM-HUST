# S2-F15 remaining evidence review — metering, schema and tariff (2026-12-29)

**Scope:** `F15-remaining-tasks.md` Section 1.1 items 1, 2, 4 and 5 — T001/T002/T004/T005 (review package), T154 and T007–T027 (schema and repositories), T039–T055 (metering and import), T056–T062 and T229 (ordinary tariff).
**Baseline:** `origin/main` at `f9bf06ca`. A carries out C's remaining S2-F15 work under the delegation in record 27 (`backend/docs/reviews/sprint2/27-approval-record-s2-f15.md`, PR #242).
**Not changed:** `tasks.md`, AC statuses in `spec.md`, existing evidence JSON, production code and Liquibase changesets. This review proposes checklist changes; the main session decides whether to apply them.

Status legend: **covered** = a real PostgreSQL or HTTP test asserts the behavior on `main`. **partly covered** = some of the task is asserted; the missing part is named. **gap** = no executable evidence. "Reviewed" means a human reviewer accepted it; no Finance contract has that status yet (see Section 1.4).

Test paths are relative to `backend/src/test/java/vn/edu/hust/dmhust/modules/finance/`. Changesets are under `backend/src/main/resources/db/changelog/finance/`.

---

## 1. Review package refresh (T001, T002, T004, T005)

### 1.1 Four levels of delivery

| Level | Current state |
| --- | --- |
| Reviewed behavior | None. Every F15 AC is `draft` or `blocked`. No G2/G4/G6/G9 verdict or consumer approval is recorded for any Finance HTTP contract. Record 27 delegates C's work to A; it does not approve contracts. |
| Implemented components | Meter catalog, assignment, replacement, private evidence, import staging/resubmission/acceptance, reading directory/history, tariff schedule/amendment/read, month-result read, invoice read, adjustment history, financial reference, posted balance, outcome feed, guards, retained-basis decoders, internal issue/adjust commands. Missing: production `MonthlyChargeAdmission`, D's residency and housing ports, the billing-batch, reading-correction, adjustment-write and reopen routes (Section 4 of the task list). |
| Enabled routes | **None by default.** Each controller has `@ConditionalOnProperty(..., havingValue = "true")`, and no profile sets the property: `application.yml`, `application-local.yml` and `application-shared-dev.yml` contain no `dms.finance.*` key. Tests enable the properties per class. Only the notification consumers (`dms.notification.*`) are on. |
| End-to-end acceptance | None. Nothing runs real D residency/housing facts, F16 receipts or a real issuance path end to end. |

### 1.2 Route, operation and opt-in inventory (from the merged controllers)

| Route | Operation (via `FinanceActorGuard`) | Opt-in property (all default off) | Input bounds | HTTP evidence |
| --- | --- | --- | --- | --- |
| `GET /api/finance/meters`, `GET /api/finance/meters/{meterId}` | `FINANCE_METER_READ` | `dms.finance.meter-read-api.enabled` | page ≤100, offered sorts | `FinanceMeterReadHttpIT` (4) |
| `GET /api/finance/meters/{meterId}/assignments` | `FINANCE_METER_READ` | `dms.finance.meter-read-api.enabled` | page ≤100 | `FinanceMeterAssignmentReadHttpIT` (3) |
| `POST /api/finance/meters` | `FINANCE_METER_MANAGE` (preflight before IO, locked mutation check) | `dms.finance.meter-read-api.enabled` | body ≤5 MiB (`FinanceJsonBody`, 5,242,880 B), identifiers ≤128 code points | `FinanceMeterCreateHttpIT` (8) |
| `POST /api/finance/meters/{meterId}/assignments` | `FINANCE_METER_MANAGE` | `dms.finance.assignment-api.enabled` | body ≤5 MiB | `FinanceMeterReplacementHttpIT` (assignment methods) |
| `POST /api/finance/meter-replacements` | `FINANCE_METER_MANAGE` | `dms.finance.meter-replacement-api.enabled` | body ≤5 MiB, reason ≤1000 code points | `FinanceMeterReplacementHttpIT` (7) |
| `POST /api/finance/meter-imports`, `POST …/{importId}/resubmissions` | `FINANCE_READING_MANAGE` | `dms.finance.import-read-api.enabled` | body ≤5 MiB; CSV ≤50,000 rows (`MeterReadingCsvParser`); manual rows 1–500 | `FinanceImportCreateHttpIT` (8) |
| `POST /api/finance/meter-imports/{importId}/accept` | `FINANCE_READING_ACCEPT` | `dms.finance.import-read-api.enabled` | strict body | `FinanceImportAcceptHttpIT` (5) |
| `GET /api/finance/meter-imports/{importId}`, `…/rows` | `FINANCE_READING_READ` | `dms.finance.import-read-api.enabled` | preview ≤100 rows, page ≤100 | `FinanceImportReadHttpIT` (4) |
| `GET /api/finance/readings`, `…/{readingId}/history` | `FINANCE_READING_READ` | `dms.finance.reading-read-api.enabled` | page ≤100 | `FinanceReadingReadHttpIT` (5) |
| `GET /api/finance/utility-tariffs`, `…/{tariffId}`, `…/{tariffId}/history` | `FINANCE_TARIFF_READ` | `dms.finance.tariff-read-api.enabled` | page ≤100 | `FinanceTariffReadHttpIT` (4) |
| `POST /api/finance/utility-tariffs` | `FINANCE_TARIFF_MANAGE` | `dms.finance.tariff-read-api.enabled` | six exact fields, price `^(0\|[1-9]\d{0,11})(\.\d{1,6})?$`, month `YYYY-MM-01` | `FinanceTariffCreateHttpIT` (6), `FinanceTariffRentOverrideHttpIT` (new, 1) |
| `POST /api/finance/utility-tariffs/{tariffId}/amendments` | `FINANCE_TARIFF_MANAGE` | `dms.finance.tariff-read-api.enabled` | seven exact fields; `CORRECT_EFFECTIVE` returns 409 `TARIFF_CONFLICT`; reason ≤1000 | `FinanceTariffAmendmentHttpIT` (7), `FinanceTariffAmendmentRouteTest` |
| `POST /api/finance/evidence`; `GET …/{evidenceId}`, `…/{evidenceId}/content` | `FINANCE_EVIDENCE_MANAGE` / `FINANCE_EVIDENCE_READ` | `dms.finance.evidence-api.enabled` | ≤5 MiB, `text/csv`, `text/plain`, `application/json` | `FinanceEvidenceHttpIT` (8). Controller is in open PR #187/#207 — not re-reviewed here |
| `GET /api/finance/billing-results/{resultId}`, `…/history` | `FINANCE_BILLING_READ` | `dms.finance.result-read-api.enabled` | page ≤100 | `FinanceBillingResultReadHttpIT` (4) |
| `GET /api/finance/invoices`, `…/{invoiceId}`, `…/{invoiceId}/adjustments` | `FINANCE_INVOICE_READ` | **both** `dms.finance.reference-api.enabled` and `dms.finance.adjustment-read-api.enabled` | page ≤100 | `FinanceInvoiceReadHttpIT` (5), `FinanceAdjustmentReadHttpIT` (5) |
| `POST /api/finance/balance-references` | `FINANCE_INVOICE_READ` with locked capture (`requireReferenceCapture`) | `dms.finance.reference-api.enabled` | body ≤5 MiB, strict time | `FinanceBalanceReferenceHttpIT` (6) |

Operations declared in `identity/contract/Operation.java` but used by no Finance route yet: `FINANCE_BILLING_PREPARE`, `FINANCE_BILLING_ISSUE`, `FINANCE_CHARGE_ADJUST`, `FINANCE_AUDIT_READ`. The billing-batch, reading-correction, adjustment-write and reopen routes in the task list's Section 4 are still absent.

Security behavior common to the routes above, each asserted by at least one HTTP IT per controller: cookie authentication (no bearer alternative), double-submit CSRF on unsafe methods, live role and account-status check before parsing, transport validation or lookup (`…PrecedeParsing…`, `…PrecedeMalformed…` methods), and no body read for denied callers (`chunkedBodiesAreNotReadForDeniedCallers…` in the meter-create and import-create ITs). The route-by-route matrix for T028–T038 is item 3, outside this review.

### 1.3 Source contracts and their status

| Contract (in `contracts/`) | Implemented by | Status |
| --- | --- | --- |
| `http-api.md`, `openapi.proposed.json` | Controllers above; runtime OpenAPI asserted by each `runtimeOpenApi…` method | Proposed; not consumer-approved |
| `validation-limits.json` (p08-selected-1) | `FinanceJsonBody`, `MeterReadingCsvParser`, controller schemas | Matches code for import bytes/rows, manual rows, text lengths, pagination and decimal pattern. Selected by C; not lead-reviewed |
| `integration-v1.md`, `dependency-contract.md` | `finance/contract` guard, feed, posted-balance and readiness types | Offered; D/A/F16 acceptance absent |
| `finance-json-body-boundary.md` | `FinanceJsonBody` | Implemented; review finding F15-IMP-HTTP-03/04 fixed in code, not human-accepted |
| `tariff-read-http-candidate.md` | `FinanceTariffController` | F15-TR-01 is still recorded as an OPEN activation gate. The DTO now has `cancelled` (asserted in `FinanceTariffReadHttpIT#currentAndHistoryDistinguishAZeroPriceFromCancellationAndPreserveTheOriginal`); a reviewer must decide whether to close it |
| `financial-reference-http-candidate.md` | `FinanceBalanceReferenceController` | F15-REF-01/02 are activation proposals awaiting consumer review |
| `tariff-future-amendment-http.md`, `tariff-amendment.md` | Amendment POST | Implemented; effective/past correction deliberately unavailable |

### 1.4 Open questions and decision owners

Role letters are identities from the Sprint 2 role records.

| # | Question | Decision owner |
| --- | --- | --- |
| Q-1 | Which F15 ACs become `ready`, and which G2/G4/G6/G9 verdicts apply to the merged Finance schema and contracts (Q01, F15-P00-09)? | Lead / PO |
| Q-2 | Accept the Finance HTTP wire contracts (DTOs, error codes, limits) and the per-route opt-in properties. Which properties go on, in which environment, and when (T002/T005, task list 2.6)? | Lead + A + affected consumers (frontend) |
| Q-3 | Accept the technical limits chosen by C in `validation-limits.json` (5 MiB JSON transport, 50,000 CSV rows, 500 manual rows, 128/1000 code points) | Lead |
| Q-4 | Close or keep F15-TR-01 (cancelled vs zero tariff representation) now that the DTO carries `cancelled` | Lead + frontend consumer |
| Q-5 | F15-P00-08: room/utility cardinality (one active electricity and one active water assignment per room, spec Q4) is enforced only in application code (`MeterAssignmentPolicy`, `simultaneousFirstAssignmentsForDifferentMetersCannotDoubleBookRoom`). Should it become a database constraint (needs G6 and a new changeset)? | Lead (G6) + C |
| Q-6 | AC-S2-F15-002-07: engineering Q18 rejects a numeric anomaly threshold and allows a non-blocking review note with reason/evidence. No such note exists in code or schema. Confirm the note is required and its shape, or confirm that blocking exceptions plus corrected resubmission are enough | Lead / BA (BIL owner) |
| Q-7 | Reference semantics for report/export/clearance (Q07, F15-REF-01/02) | A + D + lead |
| Q-8 | FC-2/FC-5/FC-6 residency and housing producers, early locks and historical rent | D + lead + housing owner |
| Q-9 | Finance audit event catalog and correction linkage (T129/T133/T241) | A + lead |
| Q-10 | F16 receipt posting protocol (Q10) | C-F16 + lead |
| Q-11 | 3-second / 15,000-invoice reference environment (Q08) | Lead + A |

Q-7 to Q-11 restate existing handoffs (task list Section 3) so the package lists them in one place; they are not new.

---

## 2. Schema and repository mapping (T154, T007–T027)

The production master includes `finance/` with `includeAll` (`db.changelog-master.xml` line 25). #169's proof is reused: `FinanceMasterActivationIT#freshMasterAppliesEveryFinanceChangesetBetweenAccommodationAndNotification` (fresh master, order accommodation → finance → notification) and `#upgradingAPreFinanceProductionDatabaseAddsOnlyFinanceAndStartsWithTheConsumersOn` (upgrade of a populated pre-Finance database, existing changelog rows unchanged, application starts and the notification consumers run).

| Task | Table(s) and changeset | PostgreSQL evidence | Status |
| --- | --- | --- | --- |
| T007/T008 meter | `finance_meter`, write-support tables — `000`, `001`, `017` | `MeterSchemaIT#createsOnlyOwnedTablesAndTechnicalSeedAndRerunsWithoutChanges`, `#enforcesUtilityUnitPrecisionAndNormalizedUniqueness`, `#rejectsConfiguredZeroAtTheDatabaseBoundary`, `#upgradingAnInvalidLegacyLimitFailsWithoutInventingOrDeletingItsValue`; `MeterRepositoryIT#storeReadRollbackAndUniqueness` | covered |
| T009/T010 assignment | `finance_meter_assignment`, `_revision` — `002` | `MeterAssignmentRepositoryIT#closurePreservesHistoryRollsBackReplacementAndSerializesStaleRevision` (revision DELETE rejected), `#allowsTouchingIntervalsAndRollsBackBothProjectionAndRevision`, `#simultaneousFirstAssignmentsForDifferentMetersCannotDoubleBookRoom`, `#assignmentReaderRetainsActualHistoryAndRejectsAnUnmatchedCurrentProjection`; **new** `MeteringScheduleConstraintIT#assignmentHistoryIsAppendOnlyAndCurrentRevisionMustBelongToItsAssignment` | covered (gap closed: revision UPDATE, current-revision ownership at commit, period checks, revision ≥1, meter/utility FK) |
| T011/T012 import | `finance_import` — `003`, `012`, `014` | `ImportRepositoryIT` (3 methods: immutable report/acceptor, rollback of rows + acceptance, legacy upgrade); `ReadingImportProcessorIT#failureAfterRequestCompletionRollsBackRequestCanonicalHistoryParentAndMapping`, `#invalidSourceAndLateMappingFailureLeaveNoAcceptedSubsetAndRerunSucceeds`; **new** `MeteringScheduleConstraintIT#importAcceptanceIsOneValidatedTransitionAndItsAcceptedRowsAreRetained` | covered (gap closed: direct ACCEPTED insert, EXCEPTION → ACCEPTED, self-parent, digest, chronology, missing acceptor, un-accept, accepted-row bounds/status/FK/UPDATE) |
| T013/T014 reading | `finance_reading`, `_revision`, `finance_source_correction` — `000`, `002`, `004` | `MeteringHistorySchemaIT#currentReadingRevisionMustExistAndBelongToItsParentAtCommit`, `#historicalReadingCannotBeUpdatedOrDeleted`; `ReadingCorrectionRepositoryIT` (2); `SourceCorrectionRepositoryIT` (3); **new** `MeteringScheduleConstraintIT#oneObservationPerMeterInstantKeepsTheAcceptedValueAndTheMeterUnit` | covered (gap closed: unique meter/instant, meter-unit FK, value and source-revision checks) |
| T015/T016 tariff | `finance_tariff`, `_revision` — `005` | `MeteringHistorySchemaIT#initialTariffNeedsNoFakeCorrectionAndCannotRepeatAssignmentMonth`; `ManageTariffHandlerIT` (4); `MeterAssignmentRepositoryIT#tariffAmendmentPreservesHistoryZeroPriceAndCancellationFallbackAtomically`, `#tariffAmendmentRejectsUnretainedOriginAndConcurrentSameRevisionCannotAppendTwice`; **new** `MeteringScheduleConstraintIT#tariffScheduleStartsOnAMonthAndKeepsAClosedAppendOnlyActionHistory` | covered (gap closed: revision UPDATE/DELETE, current-revision ownership, first-of-month, nonnegative price, closed action set, cancel/price shape, reason + origin required) |
| T017/T018 month result | `finance_month_result`, `_revision` — `006`, `015` | `InvoiceSchemaIT#retainsOneImmutableOriginalAndRequiresOwnedCurrentRevision` (revision UPDATE/DELETE rejected); `BillingIssueWriteRepositoryIT#monthResultReadKeepsOriginalAndPagesImmutableRevisions`, `#reopenRejectsRecordingBeforeCompletedRevision`; `PostedBalanceQueryIT#invoiceIdentityCannotMoveToAnotherStudentOrMonthAndTimestampCaptureFloorsToMicros` | covered |
| T019/T020 invoice | `finance_invoice` — `007` | `InvoiceSchemaIT#retainsOneImmutableOriginalAndRequiresOwnedCurrentRevision` (due date, zero amount, one per result, UPDATE/DELETE) | covered |
| T021/T022 invoice line | `finance_invoice_line` — `008` | `ChargeHistorySchemaIT#immutableChargeLinesRequireActualMonthLengthAndKindSpecificSources` | covered (test class is in open PRs; read only) |
| T023/T024 adjustment | `finance_adjustment` — `009`, `011` | `ChargeHistorySchemaIT#correctionOriginMayAffectTwoInvoicesButOnlyOnceOnEach`; `PostedBalanceQueryIT#actualAdjustmentWriterRollsBackPostingAndConcurrentDuplicateWithoutRewritingOriginal`; `BillingIssueWriteRepositoryIT#linkedAdjustmentCommandReplaysRollsBackAndPreservesHistoricalBalance` | covered |
| T025/T026 outcome, ledger, reference | `finance_ledger_event`, `finance_outcome`, `finance_financial_reference` — `010`, `011`, `018` | `ChargeHistorySchemaIT` (outcome streams, gapless positions, rollback, ledger cut); `FinancialReferenceSchemaIT` (3: fresh, upgrade, invalid legacy) | covered |
| T027 master and fresh/upgrade | `db.changelog-master.xml` | `FinanceMasterActivationIT` (2). Failed-changeset atomicity: `MeterSchemaIT#upgradingAnInvalidLegacyLimitFailsWithoutInventingOrDeletingItsValue` and `FinancialReferenceSchemaIT#invalidLegacyInfiniteTimeBlocksValidationWithoutChangingItsEvidence`. Hibernate validation runs when the upgraded application starts | covered; delivery already recorded by T242 |
| T154 prefix schema + repositories | `002`–`005` and their adapters | Rows T009–T016 above, plus revision consistency (`…CurrentRevisionMustBelong…`, `assignmentReaderRetains…UnmatchedCurrentProjection`, `RoomUtilitySourceRepositoryIT#inconsistentCurrentProjectionsCannotBecomeAChargeBasis`) and import atomicity (`ReadingImportProcessorIT` rollback methods). HTTP authorization uses the real Identity guard (`FinanceActorGuardIT`) | covered for its technical scope |

**Not evidence of G6.** These tables show the schema behaves as written. Every T007–T026 task requires "G6 approval" in its Evidence line, and no G6 verdict is recorded. The schema is in production because of the record 22 C-3 activation. Whether G6 was satisfied is a lead question (Q-1).

---

## 3. Metering and import evidence (T039–T055)

T039–T046 name `FinanceF15002nnIT#provesAc002nn` acceptance classes. None exists. The behavior is spread over the component suites below. A whole-AC acceptance IT also needs the real issuance path (production `MonthlyChargeAdmission`), so these tasks stay open even where every component is covered.

| Task / AC | Behavior | Evidence | Status |
| --- | --- | --- | --- |
| T039/T047 — 002-01 assignment and history | Room, meter, utility, unit, effective interval, one room per meter, revision history, overlap | `MeterAssignmentRepositoryIT` (5 methods), `MeterReplacementCommandIT#realReplacementPreservesFiniteEndHistoryCanonicalReadingsAndReplay`, `FinanceMeterReplacementHttpIT#assignmentHttpDerivesUtilityAndReplaysOriginalWithoutOverlappingEffects`, `FinanceMeterAssignmentReadHttpIT` (3), `FinanceMeterPolicyTest#halfOpenReplacementDoesNotOverlapButEitherMeterCardinalityConflictDoes`, `ReadingBatchPolicyTest#overlappingRoomMetersAndMismatchedUnitsHoldTheWholeSource`; new DB test above | partly covered: the component is covered. Room/utility cardinality is application-only (Q-5). AC is blocked by F15-P00-08 |
| T040/T048 — 002-02 whole-file acceptance | Invalid final row accepts nothing; valid/duplicate/exception rows identified; corrected resubmission keeps parent | `FinanceImportCreateHttpIT#wholeFileValidationAndOriginalReplayNeverAcceptReadings`, `#resubmissionRetainsTheImmutableParentAndRejectsPathMismatch`; `FinanceImportAcceptHttpIT#unresolvedAndStaleImportsHaveNoPartialAcceptedEffect`; `ReadingImportProcessorIT#invalidSourceAndLateMappingFailureLeaveNoAcceptedSubsetAndRerunSucceeds`, `#manualJsonRequiresTheCompleteSourceAndAcceptsFiveHundredRowsAtomically`; `ImportRepositoryIT#invalidImportRemainsImmutableAndCorrectedResubmissionKeepsItsParent`; `ReadingImportReportTest`, `ReadingImportValidationTest#invalidFinalRowDoesNotExposePartialAcceptedData`; new DB import test | covered for AC wording; AC `draft` awaits human approval of the wording |
| T041/T049 — 002-03 identical duplicate | Same meter/instant/value counted once, no second consumption, replay | `ReadingImportProcessorIT#freshDuplicatesKeepTheOriginalReportAndRecordActualCanonicalAttribution`, `#concurrentDifferentImportsShareOneCanonicalObservationAndRetainBothAcceptances`, `#concurrentRequestRetryReturnsOneAcceptedResultAndOneCanonicalEffect`; `FinanceImportAcceptHttpIT#wholeSourceAcceptanceReplaysAndMapsIdenticalRowsToOneReading`; `MeterAssignmentRepositoryIT#readingBatchKeepsIdenticalDuplicateAndRollsBackEarlierRowsOnConflict`; new `…OneObservationPerMeterInstant…` | covered; AC `draft` |
| T042/T050 — 002-04 conflicting duplicate | Accepted value preserved; whole file held | `ReadingImportProcessorIT#invalidSourceAndLateMappingFailure…`; `FinanceImportAcceptHttpIT#unresolvedAndStaleImportsHaveNoPartialAcceptedEffect`; `MeterAssignmentRepositoryIT#readingBatchKeepsIdenticalDuplicateAndRollsBackEarlierRowsOnConflict`; `ReadingBatchPolicyTest#conflictingLastObservationWithholdsEveryNewReading`; new DB unique test | covered; AC `draft` |
| T043/T051 — 002-05 baseline, chronology, gaps | First reading is baseline only; previous closing becomes next opening; observation times kept; gaps and out-of-sequence held, never zero | `ReadingSnapshotRepositoryIT#loadsActualAnchorsAndVerifiedProofBeforeComputingOneCycle`, `#distinguishesKnownEmptyHistoryFromProducerFailureAndKeepsLatestAnchor`, `#waitingValidatorSeesTheCommittedPredecessorAfterTheMeterGuard`; `RoomUtilitySourceRepositoryIT#missingReadingsOrTariffOrUnfinishedMonthNeverBecomeZero`, `#observedZeroConsumptionIsDistinctFromAMissingExactMonthBoundary`; `ReadingBatchPolicyTest#baselineAndDuplicateRowsPreserveOneNewEffectAndActualObservation`, `#oldFinalReadingAtReplacementBoundaryIsSupportedButNewBackdatedInputNeedsReview`; `RoomUtilityChargeTest#holdsMissingCutoffsGapOverlapAndUnverifiedIntermediateRollover` | partly covered: components are covered. "Hold affected issuance" needs the real admission path. AC blocked by F15-P00-08 |
| T044/T052 — 002-06 replacement and rollover | Old final/new opening summed; documented rollover with register limit; missing evidence holds issuance | `MeterReplacementCommandIT` (7); `FinanceMeterReplacementHttpIT` (replacement methods); `RoomUtilitySourceRepositoryIT#retainedRolloverMustMatchTheActualMeterAndBothObservedEndpoints`, `#replacementPricesBothMeterSegmentsAndRoundsOnlyTheRoomTotal`; `ReadingSnapshotRepositoryIT#correctionRetainsActualNeighborCycleWithoutChangingOrdinaryImportSnapshot`; `RolloverEvidenceDecoderTest`, `ReplacementEvidenceDecoderTest`, `MeterReadingPolicyTest#requiresEvidenceAndLimitForRollover` | partly covered: components are covered. Protected-history replacement and the issuance hold are in Section 2.3 of the task list |
| T045/T053 — 002-07 anomaly review and trail | Inputs, consumption, actor, source, observed/accepted times and resolution preserved; unverified input never ready | Trail: `ImportRepositoryIT#canonicalRowsAndAcceptanceRollBackTogetherAndPreserveAcceptor`, `#upgradeRetainsLegacyAcceptanceWithoutInventingAnAcceptor`; `ReadingImportProcessorIT#requestReplayPreservesOriginalStageAndAcceptanceAfterLostResponsesAndRejectsChangedPayload`; `EvidenceCommandsIT` (2); `FinanceImportReadHttpIT` (summary/rows); new DB import test. Unverified input: `ReadingBatchPolicyTest#missingHistoryEvidenceAssignmentAndFutureDataCannotBecomeReady` | **gap (part):** no review note for unusual consumption (Q18) in code or schema (Q-6). "Resulting consumption" is computed at read time by the room-utility source, not retained with the acceptance. The trail and blocking exceptions are covered |
| T046/T054 — 002-08 correction | Pre-issue: new preview; post-issue: linked adjustment | Persistence only: `ReadingCorrectionRepositoryIT`, `SourceCorrectionRepositoryIT`, `UnissuedUtilityCorrectionTargetRepositoryIT`, `FinanceReadingReadHttpIT#immutableHistoryRetainsTheOriginalValueAndCorrectionMetadataWithAccurateEmptyPages` | out of scope (task list Sections 1.2 and 2.3); no correction route |
| T055 — reconcile US-002 | All of the above plus trace links | Every method above carries method-level `@Tag` and is in the registry; new methods registered below | must stay open until T043–T046 acceptance exists |

**Retained resubmissions:** `ImportRepositoryIT#invalidImportRemainsImmutableAndCorrectedResubmissionKeepsItsParent` and `FinanceImportCreateHttpIT#resubmissionRetainsTheImmutableParentAndRejectsPathMismatch` cover them. The new DB test adds the self-parent refusal and proves an EXCEPTION parent stays EXCEPTION/revision 0 after its child is accepted.

---

## 4. Ordinary tariff evidence (T056–T062, T229)

| Task / AC | Behavior | Evidence | Status |
| --- | --- | --- | --- |
| T056/T059 — 003-01 initial schedule | First day of a future month; mid-month or retrospective rejected | `FinanceTariffCreateHttpIT#exactInitialScheduleReplaysItsOriginalIdentityAndIsReadableWithoutASecondReviewer`, `#actualAssignmentRevisionAndCalendarConflictsDoNotLeaveRequestEffects`, `#cookieCsrfAndActiveFinancePermissionPrecedeBodyValidation` (`2027-02-02` → 400); `UtilityTariffTest#ordinaryChangesAreFirstDayOfFutureMonthAndUsedBasisIsProtected`, `#initialCreationMonthExceptionDoesNotInventAPastRateOrOverwriteUsedBasis`; new `…tariffScheduleStartsOnAMonth…` (DB first-of-month) | covered |
| T056/T229 — 003-01 future supersede/cancel | Future-only amendment; cancellation falls back to the prior rate; effective/past correction unavailable | `FinanceTariffAmendmentHttpIT` (7), including `#invalidOrWrongPurposeSourcesAndHistoricalActionHaveNoEffects` and `#runtimeOpenApiDeclaresTheOfferedAmendmentBodyAndHistoricalRestriction`; `ManageTariffHandlerIT#futureScheduleAmendCancelAndReplayKeepOneRetainedHistory`; `MeterAssignmentRepositoryIT#tariffAmendmentPreservesHistoryZeroPriceAndCancellationFallbackAtomically`; `FinanceTariffAmendmentRouteTest` | covered for future-only scope; effective correction belongs to task list Section 2.3 |
| 003-01/003-02 immutable history | Revisions append-only; original kept | `FinanceTariffReadHttpIT#currentAndHistoryDistinguishAZeroPriceFromCancellationAndPreserveTheOriginal`; `FinanceTariffAmendmentHttpIT#exactFutureAmendmentPreservesHistoryAndOriginalReplayAfterMonthBecomesEffective`; new DB test (revision UPDATE/DELETE → 23514) | covered (DB-level gap closed) |
| 003-01/003-02 stale and duplicate conflicts | Stale revision and natural duplicate → 409 with no effects; same request replays once | `FinanceTariffCreateHttpIT#concurrentSameRequestReplaysOnceAndNaturalDuplicateConflictsAtomically`, `#realStorageFailureRollsBackRequestParentAndHistoryThenTheSameRequestCanRetry`; `FinanceTariffAmendmentHttpIT#duplicateRequestsAndCompetingRevisionsCommitOnlyOneEffect`, `#databaseFailureRollsBackOriginRequestAndProjectionBeforeIdenticalRetry`; `ManageTariffHandlerIT#wrongEvidenceOrStaleAmendmentRollsBackRequestAndOrigin` | covered |
| 003-01 Vietnam month boundary | Month evaluated in Asia/Ho_Chi_Minh by the injected clock, including a month that becomes effective while waiting | `FinanceTariffCreateHttpIT#vietnamMonthBoundaryIsEvaluatedByTheInjectedClockOnADistinctUnpricedAssignment`; `ManageTariffHandlerIT#amendmentWaitsForSourceGuardAndRejectsMonthThatBecameEffectiveWhileWaiting`; `UtilityTariffTest#futureAmendmentClosesAtVietnamMonthBoundaryAndCannotOverflowRevision` | covered |
| T057/T060 — 003-02 one tariff per assignment/month | Unique per assignment, utility and month; exact assignment only; explicit zero distinct from missing; missing tariff held | `MeteringHistorySchemaIT#initialTariffNeedsNoFakeCorrectionAndCannotRepeatAssignmentMonth`; `MeterAssignmentRepositoryIT#readsOnlyTheEffectiveTariffForTheExactAssignmentAfterCommit`; `RoomUtilitySourceRepositoryIT#missingReadingsOrTariffOrUnfinishedMonthNeverBecomeZero`, `#persistedSourcesPriceLeapMonthAndRetainExactRevisionBasis`; `UtilityTariffTest#selectsOneEffectiveAssignmentTariffIncludingExplicitZeroWithoutCrossAssignmentFallback`; `RoomUtilityChargeTest#distinguishesFreeWaterFromAbsentOrCancelledAssignmentTariff` | covered at component level; "hold before issuance" needs the real admission path |
| T058/T061 — 003-03 no rent/capacity override | Override rejected; rent and capacity stay derived from the room type; Housing Manager keeps rent schedules | **Before this review: gap.** No method was tagged for 003-03 (the `"rent":1` case inside `FinanceTariffCreateHttpIT#cookieCsrf…` was untagged). **New:** `FinanceTariffRentOverrideHttpIT#roomRentAndCapacityOverridesAreRejectedWithoutTariffOrHousingEffects` (six override fields on create and on amendment → 400 `VALIDATION_FAILED`, no request/tariff/origin effect, `room_type`, `room_type_rent_price`, `room_type_capacity_version` and `room_type_association` byte-identical, accepted tariff keeps its utility price); `MeteringScheduleConstraintIT#tariffPersistenceHasNoRoomRentOrCapacityColumnToOverride` (exact tariff column sets; the only rent-named Finance column is `finance_invoice_line.rent_revision`, a reference to the housing revision; tariff action `ROOM_RENT` rejected) | covered for the tariff routes. "Billing input" overrides need the batch route, which does not exist |
| T062 — reconcile US-003 | Trace links | All methods tagged and registered | can tick for tariff-route scope; see Section 6 |

---

## 5. Tests added in this review

Both classes are new, use real PostgreSQL, change no production code and add no changeset. **They passed on their first run.** They characterize existing behavior; they are not RED-before-GREEN evidence for T007–T016, which were implemented earlier.

| TC ID | Class#method | ACs / BRs | Gap closed |
| --- | --- | --- | --- |
| TC-S2-F15-002-862 | `MeteringScheduleConstraintIT#assignmentHistoryIsAppendOnlyAndCurrentRevisionMustBelongToItsAssignment` | AC-S2-F15-002-01 | Assignment revision UPDATE, deferred current-revision ownership, period/revision checks, meter-utility FK |
| TC-S2-F15-002-863 | `MeteringScheduleConstraintIT#oneObservationPerMeterInstantKeepsTheAcceptedValueAndTheMeterUnit` | AC-S2-F15-002-03, -04 | DB uniqueness of meter/instant keeps the accepted value; meter-unit FK; value checks |
| TC-S2-F15-002-864 | `MeteringScheduleConstraintIT#importAcceptanceIsOneValidatedTransitionAndItsAcceptedRowsAreRetained` | AC-S2-F15-002-02, -07 | Import state machine at DB level; accepted-row bounds, status, FK, immutability |
| TC-S2-F15-003-992 | `MeteringScheduleConstraintIT#tariffScheduleStartsOnAMonthAndKeepsAClosedAppendOnlyActionHistory` | AC-S2-F15-003-01, -02 | Tariff revision append-only, ownership, first-of-month, closed actions, cancel/price/reason shape |
| TC-S2-F15-003-993 | `MeteringScheduleConstraintIT#tariffPersistenceHasNoRoomRentOrCapacityColumnToOverride` | AC-S2-F15-003-03; BR-RM-39, BR-RT-01, BR-RT-09 | No Finance-owned rent or capacity value |
| TC-S2-F15-003-994 | `FinanceTariffRentOverrideHttpIT#roomRentAndCapacityOverridesAreRejectedWithoutTariffOrHousingEffects` | AC-S2-F15-003-03; BR-RM-39, BR-RT-01, BR-RT-09 | Override rejection over real HTTP with housing schedules unchanged |

**TC numbering:** the reserved range `…-1001` to `…-1099` cannot be used. The strict checker's `TEST_RE` (`tools/traceability/traceability/trace.py` line 24) accepts only 2–3 digit suffixes, so `TC-S2-F15-002-1001` fails as "malformed test case ID". The IDs above were free in `main` and in every local worktree registry when checked. Shared tools were not edited.

---

## 6. Proposed checklist changes (for the main session; tasks.md not edited)

| Evidence supports ticking | Reason |
| --- | --- |
| T154 | Assignment/import/reading/tariff prefix schema, repositories, revision consistency and import atomicity are all asserted on PostgreSQL (Section 2). HTTP authorization uses the real Identity guard |
| T027 | Delivered by #169 and recorded by T242; fresh/upgrade/startup/failed-changeset evidence in Section 2. Tick only if the lead accepts that G6 is not a separate precondition for the master include (Q-1) |
| T229 | Future-only amendment POST: preflight, fresh locked actor, strict seven fields, replay/conflict, rollback and historical-action restriction are covered by `FinanceTariffAmendmentHttpIT` (7) plus unit tests; default-off activation is preserved |

| Must stay open | Reason |
| --- | --- |
| T001, T002, T004, T005 | Need real reviewer decisions (Q-1 to Q-4) and consumer acceptance. This document is the refreshed package content for T001 |
| T007–T026 | Implementation and tests exist, but each task's Evidence line requires G6 approval, which is not recorded. Tick once the lead records G6 or waives it for already-activated schema (Q-1) |
| T039–T046 | Named acceptance classes do not exist. Whole-AC acceptance needs real issuance (production `MonthlyChargeAdmission`) and AC approval |
| T047, T048–T050 | Components are complete for 002-01..04, but the original vertical-slice tasks depend on accepted ACs (002-02..04 are `draft` pending wording approval; 002-01 is blocked by F15-P00-08) |
| T051, T052 | Issuance hold not wired; replacement protected-history in task list Section 2.3 |
| T053 | Anomaly review note (Q-6) absent |
| T054 | Correction workflow (task list Sections 1.2 and 2.3) |
| T055 | Depends on T043–T046 |
| T056–T058, T059–T061 | Acceptance classes absent and ACs blocked/draft; tariff-route scope is fully covered (including 003-03 after this review), so these can close as soon as the ACs are approved and the issuance hold exists for 003-02 |
| T062 | Can be ticked for tariff-route scope only if the main session accepts partial reconciliation; otherwise keep it with T056–T061 |

---

## 7. Findings

- **No production bug found** in the reviewed metering, import, reading, tariff or schema code. Every DB constraint and trigger probed by the new tests behaved as its changeset states.
- **Tooling mismatch (not a product bug):** the registry checker accepts only TC suffixes of 2–3 digits, so the delegated 1001–1099 range cannot be registered without a lead-approved change to `trace.py`.
- **Documentation drift:** `contracts/current-delivery-gaps.md` and `dependency-status-20261224.md` (baseline section) still say the production master does not include Finance. Their own later notes and #169 supersede that. Not edited here; worth a one-line note when T001 is consolidated.
- **Application-only invariant:** room/utility assignment cardinality is enforced only in application code under the guard (Q-5). The current tests show it holds under concurrency (`simultaneousFirstAssignmentsForDifferentMetersCannotDoubleBookRoom`); a DB constraint would need G6.

## 8. Verification

- `./mvnw spotless:apply`, then targeted `MeteringScheduleConstraintIT` (5/5) and `FinanceTariffRentOverrideHttpIT` (1/1) passed on local Docker PostgreSQL.
- Full `./mvnw verify -Dit.test='*IT,!ContainerImageIT'` at `0e5294de` (rebased on `origin/main` `cb3991f0`): unit tests 731/731 passed. Integration tests: 1127 run, 1 error, in `DocumentationExposureIT` (`GET /v3/api-docs` request timeout while five verifies shared the machine). That class is outside this change and passed 4/4 when rerun alone. `MeteringScheduleConstraintIT` (5/5) and `FinanceTariffRentOverrideHttpIT` (1/1) passed inside the full run.
- `./mvnw spotbugs:check -DskipTests`: passed.
- `python tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict`: PASS.
