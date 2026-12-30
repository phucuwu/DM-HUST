# S2-F15 remaining evidence review: security, invoice/posted balance, component closure and final checks

**Date:** 2026-12-29 · **Base:** `main` at `f9bf06ca` (after #222; #242 merged later as docs only) · **Branch:** `docs/s2-f15-evidence-invoice-security`
**Scope:** `F15-remaining-tasks.md` Section 1.1 items 3 (T006, T028–T038, T139), 6 (T109–T119, T246), 7 (T230–T232, T245–T247) and 8 (T138–T140). A carries out C's remaining work by delegation (record 27, PR #242).

This review does **not** edit `tasks.md`, AC statuses in `spec.md` or the registry, or existing evidence JSON files. It lists what the merged code and tests prove, adds tests only where merged code should already pass a missing check, and lists the end-to-end tests still missing. No story or AC is accepted here. An agent never approves its own requirement (constitution, Principle IX). The task ticks in Section 6 are proposals for the responsible reviewer.

Legend: **covered** means the scoped check is proven by a real test on main or in this branch. **partly** means a component or subset is proven and the whole-workflow or producer part is not. **gap** means no test proves it, usually because the route, producer or decision does not exist yet.

## 1. Tests added on this branch

Both classes run against real PostgreSQL (Testcontainers) with real Identity sessions through MockMvc. Registry IDs: TC-S2-F15-001-110…114 and TC-S2-F15-008-115…117 (see the note on IDs in Section 7).

| ID | Test | ACs / BRs | Gap it closes |
| --- | --- | --- | --- |
| TC-S2-F15-001-110 | `FinanceRouteSecurityMatrixHttpIT#everyUnrelatedRoleIsDeniedOnEveryFinanceRouteBeforeParsingLookupOrBodyRead` | AC-001-03, BR-AUTH-04, BR-AUTH-49 | Before this test, only System Administrator and Accommodation Staff were tested, one route class at a time. Student, Housing Manager and Maintenance Staff were never tested, and neither was the union of all non-Finance staff roles. The test covers all 27 routes with all 10 opt-in properties enabled together. Each request uses malformed IDs, queries and bodies and a valid CSRF token, and gets a safe 403. For every POST, the whole 2 MiB body is left unread. Row counts in every `finance_*` table stay unchanged. |
| TC-S2-F15-001-111 | `…#anonymousBearerRevokedSessionCsrfAndUntrustedOriginKeepExistingDenialsOnEveryRoute` | AC-001-05 | Applies to all 27 routes. Anonymous requests get 401. The access token sent as `Authorization: Bearer` gets 401, so no other credential transport works. A revoked (`LOGOUT`) session gets 401. With the CORS allowlist configured, an untrusted Origin gets 403. On all 10 POSTs, a missing, empty or mismatched CSRF token gets 403. Bodies stay unread and no `finance_*` rows change. |
| TC-S2-F15-001-112 | `…#oneUnassignedFinanceActorAndRoleUnionsPassAuthorizationUntilRoleOrAccountIsRevoked` | AC-001-01, AC-001-02, AC-001-03, BR-AUTH-03, BR-AUTH-49 | Three actors are tested: Finance only, Finance plus Accommodation Staff, and Finance plus System Administrator. None has a building assignment. All pass authorization on all 27 routes, and malformed input then gets a safe 400. Four collection GETs return 200 for the single actor, with no second approver. Malformed requests reserve nothing. After the Finance role is revoked, the next request gets 403 on every route with the body unread. After the account is deactivated, the next request gets 401 on every route. |
| TC-S2-F15-008-115 | `FinanceInvoiceBalanceReconciliationHttpIT#postingTimeNotServiceMonthSelectsTheCutWhileOriginalAmountDueDateAndLinesStayStable` | AC-008-03 | Before this test, the HTTP before/at/after posting-time cuts were untested. The invoice is 404 before issue. Before the correction posting, values are original. At and after the posting they are adjusted (−20). Billing month, due date, issuedAt, original total and lines stay the same at every cut, and the billing-month filter keeps the invoice in December. |
| TC-S2-F15-008-116 | `…#postedCreditStaysOnItsInvoiceAndOldReferencesKeepTheirAmountsAfterReversal` | AC-008-01, AC-008-02, BR-S2-PAY-02 | Before this test, per-invoice credit was untested over HTTP; only the SQL-level `PostedBalanceQueryIT` covered it. A synthetic posted receipt for 150 on a 100 invoice gives that invoice outstanding 0 and credit 50. The student's other invoice keeps outstanding 100. A later reversal restores the debt at new cuts, and the old reference still returns the credit view. |
| TC-S2-F15-001-113 | `…#unassignedFinanceReadsInvoicesAcrossBuildingsWhileBuildingScopedStaffStayDenied` | AC-001-01, AC-001-03, BR-AUTH-03/04/49 | A Finance actor with no assignment reads invoices for rooms in two buildings. Accommodation Staff assigned to the invoice's own building still get 403 on the detail, adjustment and collection routes. |
| TC-S2-F15-001-114 | `…#invoiceAndAdjustmentViewsDiscloseNoProfileEvidenceBytesOrRawRetainedJson` | AC-001-04 | The invoice detail, invoice collection and adjustment history responses contain none of these: student name, student code, e-mail, correction-evidence bytes, raw retained JSON column names or the actor ID. |
| TC-S2-F15-008-117 | `…#olderRetainedLineVersionFailsDetailAndCollectionSafelyWithoutPartialAmounts` | AC-008-03 | Before this test, only an unknown object on the detail route was tested. Now an older `F15-LINE-CALCULATION-v0` line fails safely with 500 on both detail and collection. The response contains no amounts, no legacy fields and no table names. Adjustment history stays readable, and the original line reads correctly after it is restored. |

No production code changed. No security or correctness defect was found; Section 7 lists the observations.

## 2. Item 3: security tests on existing Finance routes (T006, T028–T038, T139)

### 2.1 Route-by-route security matrix (27 routes on main)

Columns: **Per-route IT** is the existing class#method that proves auth, live role and malformed-before-auth. **Matrix** marks rows proven by the new `FinanceRouteSecurityMatrixHttpIT`:
- U = all five unrelated roles plus their union get 403 before parsing
- A = anonymous, bearer and revoked session get 401
- C = missing or mismatched CSRF gets 403 with the body unread (POSTs only)
- O = untrusted Origin gets 403
- F = Finance and Finance unions pass authorization without an assignment
- R = role revoked gets 403, account deactivated gets 401

| # | Route | Property | Per-route IT (auth) | Matrix |
| --- | --- | --- | --- | --- |
| 1 | GET `/api/finance/billing-results/{id}` | result-read-api | `FinanceBillingResultReadHttpIT#cookieAndCurrentFinanceOperationPrecedeMalformedScopeAndPagination` | U A O F R |
| 2 | GET `/api/finance/billing-results/{id}/history` | result-read-api | same | U A O F R |
| 3 | GET `/api/finance/evidence/{id}` | evidence-api | `FinanceEvidenceHttpIT#realRoleAndCookieDenyBeforeMalformedEvidenceScopeOrUpload` | U A O F R |
| 4 | GET `/api/finance/evidence/{id}/content` | evidence-api | same | U A O F R |
| 5 | GET `/api/finance/invoices` | reference-api + adjustment-read-api | `FinanceInvoiceReadHttpIT#currentAuthorizationPrecedesQueryParsingAndReferenceScope` | U A O F R |
| 6 | GET `/api/finance/invoices/{id}` | same | same | U A O F R |
| 7 | GET `/api/finance/invoices/{id}/adjustments` | same | `FinanceAdjustmentReadHttpIT#currentCookiePermissionAndReferenceScopePrecedeParsingAndFinancialLookup` | U A O F R |
| 8 | GET `/api/finance/meters` | meter-read-api | `FinanceMeterReadHttpIT#realCookieStatusAndLiveRolePreventDisclosureBeforeQueryValidation` | U A O F R |
| 9 | GET `/api/finance/meters/{id}` | meter-read-api | same | U A O F R |
| 10 | GET `/api/finance/meters/{id}/assignments` | meter-read-api | `FinanceMeterAssignmentReadHttpIT#permissionPrecedesMalformedScopeAndPaginationWithoutAnyBuildingAssignment` | U A O F R |
| 11 | GET `/api/finance/meter-imports/{id}` | import-read-api | `FinanceImportReadHttpIT#operationDenialPrecedesMalformedScopeAndPaginationWithoutExposingAnImport` | U A O F R |
| 12 | GET `/api/finance/meter-imports/{id}/rows` | import-read-api | same | U A O F R |
| 13 | GET `/api/finance/readings` | reading-read-api | `FinanceReadingReadHttpIT#liveFinanceOperationPrecedesMalformedScopeOrFilters` | U A O F R |
| 14 | GET `/api/finance/readings/{id}/history` | reading-read-api | same | U A O F R |
| 15 | GET `/api/finance/utility-tariffs` | tariff-read-api | `FinanceTariffReadHttpIT#financeWideScopeIsFreshAndAuthorizationPrecedesBadQueryDisclosure` | U A O F R |
| 16 | GET `/api/finance/utility-tariffs/{id}` | tariff-read-api | same | U A O F R |
| 17 | GET `/api/finance/utility-tariffs/{id}/history` | tariff-read-api | same | U A O F R |
| 18 | POST `/api/finance/balance-references` | reference-api | `FinanceBalanceReferenceHttpIT#cookieCsrfFreshFinanceAndStrictTimeInputPrecedeAnyReferenceWrite` | U A C O F R |
| 19 | POST `/api/finance/evidence` | evidence-api | `FinanceEvidenceHttpIT#realRoleAndCookieDenyBeforeMalformedEvidenceScopeOrUpload` | U A C O F R |
| 20 | POST `/api/finance/meter-imports` | import-read-api | `FinanceImportCreateHttpIT#cookieCsrfAndFreshOperationPrecedeTransportParsing`, `#chunkedBodiesAreNotReadForDeniedCallersAndStopAtTheByteLimitForFinance` | U A C O F R |
| 21 | POST `/api/finance/meter-imports/{id}/accept` | import-read-api | `FinanceImportAcceptHttpIT#acceptanceCookieCsrfScopeAndStrictInputPrecedeLookup` | U A C O F R |
| 22 | POST `/api/finance/meter-imports/{id}/resubmissions` | import-read-api | `FinanceImportCreateHttpIT#cookieCsrfAndFreshOperationPrecedeTransportParsing` (create path only) | U A C O F R (first route-specific denial proof) |
| 23 | POST `/api/finance/meters` | meter-read-api | `FinanceMeterCreateHttpIT#authenticationLiveRoleAndRealCsrfRejectBeforePayloadAndWrites` | U A C O F R |
| 24 | POST `/api/finance/meters/{id}/assignments` | assignment-api | `FinanceMeterReplacementHttpIT` assignment cases (CSRF/anonymous) | U A C O F R (first unrelated-role proof) |
| 25 | POST `/api/finance/meter-replacements` | meter-replacement-api | `FinanceMeterReplacementHttpIT#cookieCsrfAtomicReplacementAndReplayExposeServerCreatedBoundaryReadings` | U A C O F R (first unrelated-role proof) |
| 26 | POST `/api/finance/utility-tariffs` | tariff-read-api | `FinanceTariffCreateHttpIT#cookieCsrfAndActiveFinancePermissionPrecedeBodyValidation` | U A C O F R |
| 27 | POST `/api/finance/utility-tariffs/{id}/amendments` | tariff-read-api | `FinanceTariffAmendmentHttpIT#actualCookieCsrfAndFreshRoleProtectTheAmendmentBeforeMalformedInput` | U A C O F R |

Missing offered routes: these routes have no implementation, so no security test is possible and they remain **gap**:
- POST `/billing-batches`
- GET `/billing-batches/{id}`
- POST `/billing-batches/{id}/issue`
- POST `/readings/{id}/corrections`
- POST `/invoices/{id}/adjustments`
- POST `/billing-results/{id}/reopen`

### 2.2 Security concerns, by task

| Task / concern | Code | Tests | Status |
| --- | --- | --- | --- |
| T006: architecture and authentication regressions | `ArchitectureRulesTest` (ArchUnit, shared); `FinanceActorGuard` | `ArchitectureRulesTest` (every verify); 001-110…112 and the per-route ITs. Unauthorized, CSRF and expired-session requests leave zero `finance_*` rows on all 27 routes. | **partly**: no files named `FinanceBoundariesTest` or `FinanceAuthenticationIT`. The equivalent behavior is proven for existing routes only. |
| T028/T033: Finance across buildings (AC-001-01) | `FinanceActorGuard` (no building check); `OperationPermissions` | 001-112, 001-113; `FinanceMeterAssignmentReadHttpIT#permissionPrecedes…WithoutAnyBuildingAssignment`; `FinanceTariffReadHttpIT#financeWideScopeIsFresh…`; `FinanceActorGuardIT` | **partly**: proven on all 27 existing routes. Preview, issue and adjust have no route. |
| T029/T034: one actor, optional review (AC-001-02, draft) | No second-approver step exists in any command | 001-112; `FinanceTariffCreateHttpIT#exactInitialSchedule…WithoutASecondReviewer`; `FinanceImportAcceptHttpIT#wholeSourceAcceptanceReplays…` (the same actor stages and accepts) | **partly**: batch prepare/review/issue has no route. The AC is still draft. |
| T030/T035: deny unrelated roles (AC-001-03) | `OperationPermissions` (only FINANCE_STAFF holds FINANCE_*); fresh role check in the guard | 001-110 (five roles plus their union, all 27 routes); 001-113 | **covered** on existing routes; **gap** on the 6 missing routes |
| T031/T036: purpose-limited disclosure (AC-001-04) | Typed DTOs; evidence metadata vs `/content` | 001-114; `FinanceEvidenceHttpIT#runtimeOpenApiPreservesBinaryAndPrivateMetadataShapes`; 403 bodies carry no IDs or table names (001-110) | **partly**: the D clearance projection does not exist, so that half is a **gap** |
| T032/T037: authentication and CSRF (AC-001-05) | Platform session filter, CSRF double-submit, `CorsPolicyConfiguration` | 001-111; per-route CSRF ITs | **covered** on existing routes |
| Revocation around contention | `FinanceActorGuard.requireLocked` (`lockForShare`) | `FinanceActorGuardIT#mutationHoldsRealAccountShareLockUntilCallerTransactionEnds`, `#realRoleAndStatusProducersRejectStaleCallerClaims`; 001-112 (denied on the next request) | **covered** at guard level; no HTTP race test |
| Authorization before parsing, lookup or large body reads | Lazy `request::getInputStream` in every POST; `Supplier` queries in read handlers | 001-110/111/112: the 2 MiB body is **wholly unread** on all 10 POSTs; malformed input gets 401/403, never 400. Also `FinanceImportCreateHttpIT#chunkedBodiesAreNotReadForDeniedCallers…` and `FinanceReadHandlersTest#authorizationPrecedesEveryRead…` | **covered** |
| No private evidence bytes, raw snapshots, audit details or payment data in inappropriate views | Evidence bytes only at `/content`; invoice DTOs typed | 001-114; `FinanceEvidenceHttpIT#missingAndCorruptEvidenceNever…`; `FinanceInvoiceReadHttpIT#unsupportedPrivateRetainedBasisFailsSafely…`; 008-117 | **partly**: A's notice, report and audit projections (T131/T135/T137) were not re-verified |
| T038: foundational checkpoint | n/a | All of the above | Supports the checkpoint text ("subset passes; full route evidence reserved for T139") |
| T139: full wire contract and OpenAPI | springdoc; `OpenApiContentIT` | Each Finance IT checks its own `/v3/api-docs` paths | **partly**: 6 offered routes are missing, there is no `FinanceHttpContractIT`, and the contract is not approved (needs lead/A/consumers) |

## 3. Item 6: invoice and posted-balance coverage (T109–T119, T246)

| Check | Code | Test#method | Status |
| --- | --- | --- | --- |
| Invoice list and detail | `FinanceInvoiceController`, `ReadInvoiceHandler`, `InvoiceSnapshotReadRepository` | `FinanceInvoiceReadHttpIT#*` (5), `ReadInvoiceHandlerTest#*` | **covered** (component) |
| Adjustment history | `ReadInvoiceAdjustmentHandler` | `FinanceAdjustmentReadHttpIT#*` (5), `ReadInvoiceAdjustmentHandlerTest#*` | **covered** (component) |
| Retained financial reference | `FinanceBalanceReferenceController`, `ManageFinancialReferenceHandler` | `FinanceBalanceReferenceHttpIT#*` (6), `FinancialReferenceSchemaIT#*` | **covered** (component) |
| Canonical posted-balance query | `PostedBalanceQuery` adapter, `PostedBalancePolicy` | `PostedBalanceQueryIT#*`, `PostedBalancePolicyTest#*`, A's `ReminderPostedBalanceIT`/`DebtReportPostedBalanceIT` | **covered** (component) |
| One-cut pagination | One snapshot SQL | `FinanceInvoiceReadHttpIT#collectionOrdersAndCountsUseTheSameRetainedSetAcrossPages` | **covered** |
| Totals across the full filter | Query totals | `PostedBalanceQueryIT#pageTotalsCoverWholeFilteredSetAndEmptyScopeCannotExpandToAllStudents` | **covered** at query level; the invoice page offers no totals field |
| Unknown or partial amounts | `complete`, `knownAmounts`, `completenessReasons` | `FinanceInvoiceReadHttpIT#invalidFiltersAreRejectedAndMissingHistoryNeverBecomesZeroDebt`; `PostedBalanceQueryIT#missingOrUnreconciledSource…`, `#orphanAdjustmentAndOverReversal…` | **covered** |
| Actor-bound reference | Reference owner check | `FinanceInvoiceReadHttpIT#currentAuthorizationPrecedes…` (another Finance actor gets 404); `ReadInvoiceAdjustmentHandlerTest#suppliedReferenceCannotBeRecaptured…` | **covered** |
| Posting time vs service month | Ledger `posted_at` cut | **008-115** (HTTP before/at/after); `PostedBalanceQueryIT#postedDebtAndCredits…IgnoreLateServiceCorrections` | **covered** (synthetic admission) |
| Stable original amount and due date | Immutable invoice and lines | **008-115**; `InvoiceSchemaIT#retainsOneImmutableOriginal…`; `BillingIssueWriteRepositoryIT#correctedPreviewRetainsTheImmutableOriginalInvoice` | **covered** |
| Per-invoice credit | `PostedBalancePolicy` | **008-116** (HTTP); `PostedBalancePolicyTest#keepsOtherInvoiceCreditSeparateFromPositiveDebt`; `PostedBalanceQueryIT` | **covered** with synthetic posted receipts; a real F16 receipt is a **gap** |
| Exact calculation and source fields | `InvoiceLineBasisDecoder` → DTOs | `FinanceInvoiceReadHttpIT#originalProvenance…`; `InvoiceLineBasisDecoderTest#*` (11) | **covered** for read and decoding; no real producer writes v1 yet |
| Older or unsupported retained line formats | Decoder returns typed unavailable; handler gives a generic 500 | `InvoiceLineBasisDecoderTest#legacyAndUnknownFormatsRemainTypedUnavailableWithoutInventingFacts`; `FinanceInvoiceReadHttpIT#unsupportedPrivateRetainedBasisFailsSafely…`; **008-117** | **covered**; matches `invoice-read-http-candidate.md` |
| AC-008-01 net verified postings | `PostedBalancePolicy` | `PostedBalancePolicyTest#countsOnlySuppliedVerifiedLedgerAndReversals`; 008-116; `PublicationWriteRepositoryAdapterTest#receiptLowersDebt…` | **partly**: no F16 claim path, so pending or rejected claims are untestable (**gap**) |
| AC-008-05 consumers reconcile | Same query for reminder and report | `PostedBalanceQueryAdapterTest#reminderReadersUseTheSamePostedBasis…`; A's ITs | **partly**: F16 payment and D clearance consumers missing; T141 benchmark not run |
| T246 delivery | #164 (`cf79fa9d`; head `c440ab3a` backend-verify SUCCESS) | as above | **covered** for the T246 component scope |

`FinanceF1500801IT`…`05IT` (T109–T113) do not exist by those names. The behavior is spread across the tests above. Full AC proof needs real issuance (MonthlyChargeAdmission), F16 receipts and D clearance.

## 4. Item 7: component closure evidence (T230–T232, T245–T247)

CI below is `backend-verify` on each PR's head commit; `image-smoke`, `docker-unavailable` and `frontend-verify` also passed.

| Task | Component | Delivered to main by | CI | Tests on main |
| --- | --- | --- | --- | --- |
| T230 | Typed unresolved-scope refusal (`UnissuedUtilityCorrectionTargetReadRepository` + adapter) | commit `ecb6c679` via **#161** (`eb99aabf`) | `33f465ff` SUCCESS | `UnissuedUtilityCorrectionTargetReadRepositoryAdapterTest` (4 methods, e.g. `#persistedPreviewAndNoChargeProduceTypedUnknownScopeInsteadOfEmptySuccess`, `#overflowingUnknownResultsRejectTheWholeScopeWithAnExplicitBoundReason`); `UnissuedUtilityCorrectionTargetRepositoryIT#currentPreviewAndNoChargeRemainUnknownEvenWhenOpaqueBasisLooksUnrelated`, `#resultOverflowReturnsOnlyAnExplicitlyIncompleteStableDiagnosticSample` |
| T231 | Retained invoice-line basis decoder | commit `f0820ea9` (first PR #135 on a feature base) via **#161** | `33f465ff` SUCCESS | `InvoiceLineBasisDecoderTest` (11 methods); used by `FinanceInvoiceReadHttpIT` and 008-117 |
| T232 | Retained rollover proof in correction context | commit `fc283346` (first PR #136 on a feature base) via **#161** | `33f465ff` SUCCESS | `ReadingCorrectionProofSnapshotTest` (6 methods, e.g. `#retainedNeighborFullCycleSurvivesAnIncreasingRegisterAndUnrelatedLatestProofIsExcluded`, `#malformedRetainedRolloverAndMissingCanonicalContextAreTypedUnavailable`); `ReadingSnapshotRepositoryIT#correctionRetainsActualNeighborCycleWithoutChangingOrdinaryImportSnapshot` |
| T245 | Integrate PR135/PR136 into main | **#161** | `33f465ff` SUCCESS | as T231/T232 |
| T246 | Invoice detail and list reads | commit `5c1e31db` via **#164** (`cf79fa9d`) | `c440ab3a` SUCCESS | `FinanceInvoiceReadHttpIT` (5), `ReadInvoiceHandlerTest` (2); plus 008-115…117 |
| T247 | Correction source validator `ReadReadingCorrectionSourceHandler` | commit `9d7ffb71` via **#163** (`cd87fbf3`) | `a408c697` SUCCESS | `ReadReadingCorrectionSourceHandlerTest` (6 methods, e.g. `#staleSourceFailsBeforeEvidenceOrSnapshotAccess`, `#actualPolicyCalculatesBothTouchedIntervalsWithoutWritingOrFinancialAdmission`) |

Related merged context:
- #116 (`030d7d3f`) delivered the adjustment-read and financial-reference candidates.
- #169 (`940dbcc7`; head `f5672cf3` SUCCESS) activated the Finance schema (`FinanceMasterActivationIT`).

None of these components is wired into a whole correction, recalculation or issuance workflow. That work stays in Sections 1.2 and 2.3 of the remaining-tasks list.

## 5. Item 8: AC-by-AC matrix (all 50 ACs) and final checks

Status is the current registry status, unchanged.

| AC | Title | Registry | Proven today | Outstanding end-to-end |
| --- | --- | --- | --- | --- |
| 001-01 | Finance-wide operations | blocked | Guard has no building scope; 001-112/113 on 27 routes; per-route ITs | Preview/issue/adjust routes run by an unassigned actor |
| 001-02 | One actor, optional review | draft | 001-112; tariff create without reviewer; same-actor import stage+accept | Batch prepare/review/issue; AC approval |
| 001-03 | Deny unrelated roles | blocked | 001-110 (5 roles + union × 27 routes), 001-113, `FinanceActorGuardIT` | The 6 missing routes |
| 001-04 | Purpose-limited disclosure | blocked | 001-114; evidence metadata/content split | D clearance projection; A notice/report/audit projections |
| 001-05 | Authentication and CSRF | blocked | 001-111 on 27 routes; per-route CSRF ITs | The 6 missing routes |
| 002-01 | Meter assignment and history | blocked | Assignment/replacement HTTP and repository ITs | Protected-history corrections |
| 002-02 | Whole-file validation | draft | Import create/accept HTTP ITs, `ReadingImportProcessorIT` | AC approval |
| 002-03 | Identical duplicate one effect | draft | Import accept replay ITs | AC approval |
| 002-04 | Conflicting duplicate | draft | Import ITs and unit tests | AC approval |
| 002-05 | Baseline/chronology | blocked | `ReadingSnapshotRepositoryIT`, policy tests | Producer, approval |
| 002-06 | Replacement/rollover evidence | blocked | Replacement HTTP; T232 components | Correction workflow |
| 002-07 | Anomalies and acceptance trail | blocked | Import and evidence ITs | Audit emission (A) |
| 002-08 | Correction before/after issuance | blocked | T247 validator, T230 discovery | Public correction route; financial effects |
| 003-01 | Future-month tariff changes | blocked | Tariff create/amend HTTP ITs | Effective/past corrections |
| 003-02 | Unique monthly tariff | blocked | Tariff ITs | Producer admission |
| 003-03 | No rent/capacity override | draft | none | Test and approval |
| 004-01…04 | Midnight, transfer, same-day, month length | blocked | Unit policy tests only | Real D residency and housing sources (FC-5/FC-6) |
| 004-05 | Historical prices, obligation protection | blocked | none | `GeneratedObligationGuard`, housing integration |
| 004-06 | Late correction, overstay | blocked | none | D sources, correction workflow |
| 005-01 | Proportional denominator | blocked | `MonthlyRoomUtilityPolicyTest` | Full-room contributor source |
| 005-02 | Exact reconciliation | blocked | Unit tests; `RoomUtilitySourceRepositoryIT` | Real admission |
| 005-03 | Exceptions, held batch | blocked | Unit tests | Batch routes |
| 005-04 | Zero resident nights | blocked | Unit tests | Real sources |
| 006-01 | Month-end/due date | blocked | `ManageBillingIssueHandlerTest`, 1 IT | Issue route |
| 006-02 | Whole selected batch | blocked | Unit tests; `BillingIssueWriteRepositoryIT` | Batch routes, real admission |
| 006-03 | One original invoice | blocked | `InvoiceSchemaIT`, `BillingIssueWriteRepositoryIT` | Real issuance producer |
| 006-04 | No-charge result | blocked | Result-read HTTP and repository ITs | Real admission |
| 006-05 | Concurrent rerun/recovery | blocked | Repository ITs | Issue route |
| 006-06 | Publish issuance once | blocked | `ChargeHistorySchemaIT`, publication tests | Real issuance and consumers |
| 007-01 | Reasoned adjustments | blocked | Adjustment command/repository ITs; adjustment-read HTTP | Public adjustment route; recalculation |
| 007-02 | Correction delta once | blocked | `ChargeHistorySchemaIT#correctionOriginMayAffectTwoInvoicesButOnlyOnceOnEach`, `PostedBalanceQueryIT` | Correction workflow |
| 007-03 | Original due date, overdue debit | blocked | none tagged (008-115 shows the due date stays the same) | Adjustment route and reminder consumer |
| 007-04 | Credit stays on source invoice | blocked | none tagged (008-116 shows credit staying per invoice from receipts) | Adjustment-produced credit through the route |
| 007-05 | Corrected no-charge first issuance | blocked | none | Controlled first-issuance path |
| 008-01 | Net verified postings | blocked | `PostedBalancePolicyTest`, `PostedBalanceQueryIT`, 008-116 | Real F16 claims and receipts |
| 008-02 | Positive before credits | blocked | Same tests, 008-116 | Real F16 receipts |
| 008-03 | Posting time vs service month | blocked | Invoice/adjustment/reference HTTP ITs, 008-115/117, decoder | Real issuance and correction producer |
| 008-04 | Incomplete never zero | blocked | Invoice HTTP, `PostedBalanceQueryIT` | Real producers |
| 008-05 | Consumers reconcile | blocked | Query adapter; A's reminder/report ITs | F16/D consumers; T141 benchmark |
| 009-01…03 | Readiness | blocked | `FinancialReadinessPolicyTest`, feed ITs | C-10 `FinancialReadinessQuery`; D integration |
| 009-04 | D-owned transitions | blocked | none | D clearance consumer |
| 010-01 | Source-linked audit | blocked | none | Audit catalog (A/lead) and emission |
| 010-02 | Consumer failure leaves posting intact | blocked | none tagged (A's notice ITs exist) | Targeted failure/replay test |
| 010-03 | Retention extensions | blocked | none | Retention decisions |
| 010-04 | Protect history/evidence retrieval | blocked | Evidence HTTP ITs (not tagged 010-04) | Retention/audit retrieval |

**Summary:**
- None of the 50 ACs can be accepted.
- 10 (001-01…05 and 008-01…05) have their reachable subset proven on existing routes and components.
- 16 have component or unit evidence only (002-x, 003-01/02, 005-x, 006-x, 007-01/02).
- 24 have no test, or only unit-policy tests, because a producer, route or decision is missing.
- 5 ACs are still `draft`: 001-02, 002-02, 002-03, 002-04 and 003-03.

### 5.1 Final checks available today (T138/T139/T140)

| Check | Result |
| --- | --- |
| Sprint 1 regressions plus all backend ITs (real PostgreSQL/HTTP) | See Section 8 |
| Code-first OpenAPI | Each Finance HTTP IT checks runtime `/v3/api-docs`; `OpenApiContentIT` runs in the same verify |
| Traceability strict validate | PASSED |
| T138 cross-owner capacity/billing races | **gap**: needs real D allocation and housing producers; `ResidencyBillingContractIT` does not exist |
| T141/T142 benchmark | **gap**: no reference environment |
| CI image/CVE gates | CI only; not run locally |

## 6. Task ticks: what the evidence supports and what must stay open

| Evidence supports ticking (scope as written in the task) | Must stay open |
| --- | --- |
| **T230**: component delivered (#161, CI SUCCESS); the task text claims no workflow | **T006**: named files absent; missing routes; G2/G4/G6/G9 |
| **T231**: decoder (#161) | **T028–T032**: the named `FinanceF15001xxIT` classes and their RED evidence do not exist, although the subset now passes |
| **T232**: retained rollover context (#161) | **T033–T037**: no separate `FinanceAuthorizationPolicy`; the policy is `FinanceActorGuard` + `OperationPermissions`. The reviewer decides whether the task's "refinement candidate" wording accepts that |
| **T245**: integration through #161 | **T109–T119**: real F16 receipts/claims and real issuance are missing |
| **T246**: invoice reads (#164) | **T138, T139, T140, T141, T142** |
| **T247**: validator (#163) | |
| **T038** (checkpoint only): the subset passes on all 27 existing routes, and full-route evidence is deferred to T139. The decision is the reviewer's; US001 is not accepted | |

## 7. Observations (no defect fixed)

1. **No authorization-order defect found.** On every existing Finance route, unrelated, anonymous, revoked and inactive callers are denied before path, query or body parsing, before resource lookup and without reading the body.
2. **CORS with an empty allowlist.** With the default empty `dms.cors.allowed-origins`, the server does not reject an untrusted `Origin` on GET. A first run without the allowlist got 400 (validation, after authorization), not 403. Browsers still withhold the response because no `Access-Control-Allow-Origin` header is sent, and unsafe methods stay CSRF-protected. This is documented platform behavior (`CorsPolicyConfiguration`), not a Finance defect. The matrix sets the allowlist, as a deployment does, and then proves 403 on all 27 routes. Lead or platform owner: confirm that every deployed environment sets `DMS_CORS_ALLOWED_ORIGINS`.
3. **Deactivated vs role-revoked status.** A deactivated account gets **401** (the session is no longer valid). An active account whose Finance role was revoked gets **403**. Both are existing Identity semantics.
4. **Test-case IDs.** The reserved range `TC-S2-F15-<story>-1101…1199` is rejected by the strict validator (`^TC-S[12]-F\d{2}-\d{3}-\d{2,3}$`). This branch uses the nearest free IDs in the "11x" band: 001-110…114 and 008-115…117. The lead should check the other reserved four-digit ranges.
5. **Overlap with open PRs.** The matrix exercises the evidence routes (#3, #4, #19) only through denial and malformed-input paths; it does not touch `FinanceEvidenceController`. If the open evidence PRs change the 400 validation of `kind`/`requestId`, `#oneUnassignedFinanceActor…` may need an update.

## 8. Verify results

- `FinanceRouteSecurityMatrixHttpIT`: 3/3 pass (targeted run).
- `FinanceInvoiceBalanceReconciliationHttpIT`: 5/5 pass (targeted run).
- `trace.py validate --source-prefix backend/docs/ --strict`: PASSED.
- Full `./mvnw clean verify -Dit.test='*IT,!ContainerImageIT'` on `origin/main` `cb3991f0` plus this branch:
  - Unit tests: 731 run, 0 failures. Integration tests: 1129 run, 1 failure and 1 error. Both new classes passed in this run.
  - The two failing tests are outside this change, and each passed when rerun alone (`failsafe:integration-test -Dit.test=ProfileSubmissionConcurrencyIT,DocumentationExposureIT`: 6/6):
    - `ProfileSubmissionConcurrencyIT#oneStudentSubmittingTwiceTogetherEndsWithOneRowAtTheHigherVersion` (student module)
    - `DocumentationExposureIT#documentationIsPublicUnderDevelopmentProfiles[2]` (platform)

    The machine was running five parallel verifies at the time, so these look like load-related flakes. CI runs the clean full verify.
- `spotbugs:check`: passed.
