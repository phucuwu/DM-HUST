# FinancialReadinessQuery v1 (C-10) — PROPOSED

**Status:** PROPOSED by A acting for C (delegation: record 27, PR #242, merged). Not agreed by D or the lead. No approval is recorded or implied.
**Scope:** F15-remaining-tasks §1.3 item 1; tasks T120–T128, T244; D's finding FC-3 and contract row C-10 in `specs/014-s2-allocation-residency/contracts/dependency-contracts.md` §3.
**Builds on:** [integration-v1.md](integration-v1.md) (`FinancialReadinessQuery / C → D`, `FinancialReadiness`, `ReadinessBlock`), [external-handoff.md](external-handoff.md) §3, [posted-balance-v1.md](posted-balance-v1.md), D's [DEC5] C-2 to C-4 and C-6.

## 1 What is on this branch

| Piece | File | State |
| --- | --- | --- |
| Contract interface | `finance/contract/FinancialReadinessQuery.java` | Declared, PROPOSED. **No implementation and no bean**: the stay scope it needs is decision R-1 below. Nothing injects it. |
| Contract answer | `finance/contract/FinancialReadiness.java`, `ReadinessBlock.java` | Record with invariants: blocks agree with the flags; source-complete needs a debt value and a verified stay revision; `financeRevision ≤ reference.ledgerRevision`. No money type. |
| C-side composition | `finance/application/clearance/ReadFinancialReadinessHandler.java` → `FinancialReadinessResult` | Plain class, not wired. Takes `(studentId, requiredMonths, BalanceReference)`. |
| Final-result rule | `finance/domain/FinalChargePolicy.java` | Pure. |
| One-statement source read | `finance/application/port/read/FinancialReadinessReadRepository.java`, `…/adapter/FinancialReadinessReadRepositoryAdapter.java` | Lock-free, C tables only. |
| Tests | `FinalChargePolicyTest` (3), `FinancialReadinessTest` (3), `FinancialReadinessIT` (4, real PostgreSQL) | Registry `CODE-S2-F15-1301…1304`, `TC-S2-F15-009-131…140`. AC statuses unchanged (`blocked`). |

`FinancialReadinessPolicy` (existing) still decides the blocking set; `FinanceReadinessChangeFeed` (existing) is still D's change signal. Neither changed.

## 2 Proposed signature

```java
FinancialReadiness evaluate(UUID studentId, UUID stayId, String expectedStayRevision,
                            BalanceReference reference);

record FinancialReadiness(UUID studentId, UUID stayId,
    Optional<Boolean> hasPositivePostedDebt,      // empty = unknown or stale basis
    boolean sourceComplete, boolean finalChargesComplete,
    Set<ReadinessBlock> blockingCategories,       // POSITIVE_POSTED_BALANCE, UNRESOLVED_FINAL_CHARGES, FINANCE_INCOMPLETE
    BalanceReference reference, long financeRevision,
    Optional<String> coveredStayRevision)         // the stay revision C verified; empty → never source-complete
boolean readyFor(String expectedStayRevision)     // no block AND coveredStayRevision == expected
```

Differences from integration-v1 text: `hasPositivePostedDebt` is `Optional<Boolean>` (the existing contract records use `Optional`, not nullable boxes); `readyFor` encodes the predicate integration-v1 states in prose. D's C-10 row also lists a "trusted actor" input: C proposes **no actor parameter** — the query is a trusted module call, D authorizes its staff and its job before calling (same as every other `finance.contract` read). Decision R-5.

## 3 Trusted inputs and what C computes

| Input | Source | C's use |
| --- | --- | --- |
| `studentId` | D's locked stay row | Scope of debt and of month results |
| `stayId` + `expectedStayRevision` | D's `residency_stay.id` / `revision` (decimal text, as #233 returns) | Verified against C-09 (R-1 option B) or echoed (option A); bound into `coveredStayRevision` |
| `reference` | `PostedBalanceQuery.captureReadReference(asOf)` captured by D **after** D holds C's billing guard for the student when finalizing | The one financial cut |

C computes, in this order:

1. **Debt** — `PostedBalanceQuery.readAt(reference, {studentIds={student}, months=any, status=ALL}, limit 1)`. Totals cover the whole filter, so this is every invoice of the student in every building and month, not-yet-due included; per-invoice positive balance summed before credits, so another invoice's credit never clears debt; pending claims never appear (ledger holds only posted effects). Incomplete totals → debt unknown.
2. **Final results and freshness** — one later SQL statement (no lock) reading the publication head, the student's finance revision at and after the reference, and each required month's current result state, whether it has its original invoice and whether its current revision row exists.
3. **Verdict** — `FinalChargePolicy`: a month is resolved only by `ISSUED` (with invoice) or `NO_CHARGE` (without); missing or `PREVIEW` (including a reopened preview that keeps its original invoice) is unresolved; contradicting rows are inconsistent. Then `FinancialReadinessPolicy`.

**Student finance revision** = highest ledger revision of a `READINESS` outcome owned by the student or of a ledger event on one of the student's invoices. `financeRevision` returned is the value at the reference; D compares it with `ReadinessEvent.financeRevision` it has consumed.

**Stale reference rule.** A reference has two components, `asOf` and `ledgerRevision`, and the balance read applies both (a posting counts only if its revision is at or below `ledgerRevision` **and** it was posted at or before `asOf`). Freshness is therefore checked against both: if the student's latest revision is greater than `reference.ledgerRevision`, **or** any change of the student at or below `reference.ledgerRevision` was posted after `reference.asOf`, the answer is `FINANCE_INCOMPLETE` with unknown debt (`STALE_REFERENCE`). The second case covers a reference captured with a past `asOf`: `captureReadReference` pairs it with the current head, so the balance read would leave out an issued invoice whose `ISSUED` month result the source read still sees, and the answer would otherwise read debt-free (proved by `FinancialReadinessIT#aPastTimestampThatExcludesTheStudentsCommittedChangesNeverReadsAsDebtFree`). Because step 2 runs after step 1 and after the reference was captured, any change committed between them is caught; a stale cut can never read debt-free (proved by `FinancialReadinessIT#incompleteStaleOrInconsistentSourcesNeverReadAsDebtFree` and the reopen case). Under D's billing guard no C writer for that student can commit, so a reference captured after the guard is never stale.

| Situation | hasPositivePostedDebt | Blocks |
| --- | --- | --- |
| All months final, all invoices settled | `false` | none → ready |
| Any invoice positive, even not yet due | `true` | `POSITIVE_POSTED_BALANCE` |
| Month missing / preview / reopened | (as computed) | `UNRESOLVED_FINAL_CHARGES` |
| Balance incomplete (missing lines, unreconciled ledger) | empty | `FINANCE_INCOMPLETE` |
| Change after the reference revision, or inside it but posted after `reference.asOf` | empty | `FINANCE_INCOMPLETE` |
| ISSUED without invoice / NO_CHARGE with invoice / missing current revision | (as computed) | `FINANCE_INCOMPLETE` + `UNRESOLVED_FINAL_CHARGES` |
| Reference beyond the committed head | — | `IllegalArgumentException` before any effect |

## 4 Safe projection to D

D receives only the `FinancialReadiness` record: identities D already has, three booleans, the categories, the reference (time + ledger revision), `financeRevision` and the covered stay revision. No amount, invoice id, line, receipt, bank or evidence data ([DEC3] BA-9; spec Q5). `FinancialReadinessResult.unresolvedMonths` and `incompleteReasons` stay Finance-internal diagnostics (decision R-6 whether D may see the month list).

## 5 Transaction and locks

Pure snapshot read: joins the caller's transaction, takes no row or advisory lock, starts nothing, writes nothing (`FinancialReadinessIT#evaluationWritesNothingAndDoesNotWaitForAHeldFinanceWriter` runs it while another transaction holds the fence, the invoice and the month results `FOR UPDATE`). D's finalize order (constitution §V, D's C-10 row): `user_account` → `student` (FC-2) → per-student key → stay → clearance rows → `FinanceBillingGuard.lock({student})` → capture reference → `evaluate` → D's transition. D's polling path may call it without the guard; that answer is advisory and must be rechecked under the guard before FINAL. C never calls back into D state and never transitions clearance (AC-S2-F15-009-04).

## 6 What #233 changed (C-09 delivered by D)

PR #233 (merged 2026-12-28, `9a6eb9aa`) added `accommodation.application.billing.ReadResidencyFactsHandler implements finance.contract.ResidencyFactsPort`, with `ResidencyFactsReadRepository(Adapter)` and `ResidencyFactsIT`. Terms (D's dependency-contracts §3.1 "C-09 as implemented"):

- `expectedRevisions` / `revisions` keyed by **stay id**, `coverage` by **student id**; revision = decimal `residency_stay.revision`; `revisions` also lists stays the caller did not expect.
- Segments: `CheckedIn` (arrival → recorded checkout; overstay open-ended) and `Allocated` with `heldPlace=true` (bed held before arrival). Reversed moves and arrivals omitted; `CheckedOut`/`Cancelled` never sent. Assignments without arrival are omitted (never billed).
- Facts and coverage end at **now** at the latest; a period not yet begun is `MISSING`. Expected revision mismatch → `REVISION_MISMATCH` (facts still returned); unknown expected stay → every requested student `MISSING`.
- Read-only transaction, no lock.

Effect on readiness: C can now **verify the stay revision and derive the stay's months from D's own facts** (option B below) instead of trusting an interval. It also confirms a C defect D recorded: `ReadMonthlyRentHandler#requireCoverage` still demands student-keyed revision maps and rejects every #233 answer that contains a stay — a C fix in the rent path (§2.1 of the task list), not part of this contract, but option B must not reuse that check.

## 7 Stay scope — the open core (R-1)

| Option | How C gets the required months | Stay revision binding | Trade-off |
| --- | --- | --- | --- |
| **A** D passes `(stayId, expectedStayRevision, billableFrom, billableToExclusive)` | C maps the half-open interval to Vietnam months | Echoed; C cannot check it | Simple; trusts D's interval; no D call from C |
| **B (recommended)** C calls `ResidencyFactsPort.readFacts({student}, from, to, {stayId: expectedRevision})` | Months touched by that stay's `CheckedIn` and `Allocated` segments, in `Asia/Ho_Chi_Minh` | Verified: no `REVISION_MISMATCH`, coverage complete to `to` → `coveredStayRevision = expected` | Uses #233 as delivered; lock-free, joins D's transaction; needs `from`/`to` (stay bounds) still from D, and agreement on held-place months |

Open sub-questions: whether held-place (`Allocated`) months need a final result; whether a stay with no segment (no-show, cancelled before arrival) has zero required months — the C code currently rejects an empty month set rather than answer "complete" (fail-closed); whether still-open stays may be queried (coverage ends now → `MISSING` → incomplete, which is safe).

"Known corrections are resolved" (AC-S2-F15-009-02): today a pending correction is visible only as a reopened `PREVIEW`. An accepted source correction that has not yet reopened its results is invisible to this query until the correction workflow (task list §1.2/§2.3) publishes it; R-7.

## 8 Decisions needed

| # | Question | Owner |
| --- | --- | --- |
| R-1 | Stay scope: option A (D passes interval) or B (C reads #233 facts with the expected stay revision)? | D + C (A for C), lead if disputed |
| R-2 | Required months: do held-place (`Allocated`, before arrival) months need an ISSUED/NO_CHARGE result? Zero-segment stays: no months (ready on debt alone) or refuse? | D + C; BA/lead if rule unclear |
| R-3 | Accept the stale-reference rule (any student finance change after the reference revision, or posted after the reference time → `FINANCE_INCOMPLETE`) and "capture reference after the billing guard" for finalize? | D |
| R-4 | `hasPositivePostedDebt` as `Optional<Boolean>`; `readyFor(expected)` as the predicate | D |
| R-5 | No actor parameter (D authorizes before the trusted call), versus D's C-10 row "trusted actor" | D + lead |
| R-6 | May D (or its staff UI) see which months are unresolved, or only the category? | D + BA-9 owner (lead) |
| R-7 | How an accepted-but-unapplied correction marks a month unresolved before the result is reopened | C (A for C) + architect |
| R-8 | Bound of 120 months per call; index on `finance_outcome(owner, stream)` if the readiness read is slow (needs a reviewed changeset, G6) | C + lead |
| R-9 | F16 receipts/reversals must publish a `READINESS` outcome per affected student in the same transaction (otherwise only the invoice ledger join sees them) | C-F16 |

## 9 Still open after this branch

D integration (S5 consumer, guard order FC-2, feed + query), the agreed stay scope, the contract adapter implementing `FinancialReadinessQuery`, T120–T123 acceptance ITs with D's real process, F16 receipts racing finalization (T244). None is claimed.
