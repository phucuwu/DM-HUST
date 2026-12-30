# FinancialReadinessQuery v1 (C-10) — AGREED

**Status:** AGREED (record 29; R-5 agreed by the lead in record 31). Proposed by A acting for C (delegation: record 27, PR #242, merged); D answered R-1 to R-6 in record 28 (PR #258); C accepted those answers and chose C-R1 = A (stay bounds passed by D), relayed 2026-12-30 for record 29. R-5 (no actor parameter) was agreed by the lead in record 31. This file records no approval of its own.
**Scope:** F15-remaining-tasks §1.3 item 1; tasks T120–T128, T244; D's finding FC-3 and contract row C-10 in `specs/014-s2-allocation-residency/contracts/dependency-contracts.md` §3.
**Builds on:** [integration-v1.md](integration-v1.md) (`FinancialReadinessQuery / C → D`, `FinancialReadiness`, `ReadinessBlock`), [external-handoff.md](external-handoff.md) §3, [posted-balance-v1.md](posted-balance-v1.md), D's [DEC5] C-2 to C-4 and C-6.

## 1 What is on this branch

| Piece | File | State |
| --- | --- | --- |
| Contract interface | `finance/contract/FinancialReadinessQuery.java` | AGREED signature (§2), with the stay window from C-R1 = A. |
| Contract implementation | `finance/application/clearance/ReadStayFinancialReadinessHandler.java` | Spring bean (`@Service`) implementing the query: reads C-09 for the stay, verifies the revision, derives the months (§3 step 0), then calls the C-side composition. No transaction of its own, no lock, no write. |
| Contract answer | `finance/contract/FinancialReadiness.java`, `ReadinessBlock.java` | Record with invariants: blocks agree with the flags; source-complete needs a debt value and a verified stay revision; `financeRevision ≤ reference.ledgerRevision`. No money type. |
| C-side composition | `finance/application/clearance/ReadFinancialReadinessHandler.java` → `FinancialReadinessResult` | Plain class used by the implementation, not a bean. Takes `(studentId, requiredMonths, BalanceReference)`. |
| Final-result rule | `finance/domain/FinalChargePolicy.java` | Pure. |
| One-statement source read | `finance/application/port/read/FinancialReadinessReadRepository.java`, `…/adapter/FinancialReadinessReadRepositoryAdapter.java` | Lock-free, C tables only. |
| Tests | `FinalChargePolicyTest` (3), `FinancialReadinessTest` (3), `FinancialReadinessIT` (real PostgreSQL), `ReadStayFinancialReadinessHandlerTest` (5), `FinancialReadinessQueryIT` (7: the real bean over D's real C-09 adapter, a stay made by D's own allocation, check-in and checkout) | Registry `CODE-S2-F15-1301…1305`, `TC-S2-F15-009-131…152`. AC statuses unchanged (`blocked`). |

`FinancialReadinessPolicy` (existing) still decides the blocking set; `FinanceReadinessChangeFeed` (existing) is still D's change signal. Neither changed.

## 2 Signature (agreed)

```java
FinancialReadiness evaluate(UUID studentId, UUID stayId, String expectedStayRevision,
                            Instant stayFrom, Instant stayToExclusive,   // C-R1 = A: D passes the stay window
                            BalanceReference reference);

record FinancialReadiness(UUID studentId, UUID stayId,
    Optional<Boolean> hasPositivePostedDebt,      // empty = unknown or stale basis
    boolean sourceComplete, boolean finalChargesComplete,
    Set<ReadinessBlock> blockingCategories,       // POSITIVE_POSTED_BALANCE, UNRESOLVED_FINAL_CHARGES, FINANCE_INCOMPLETE
    BalanceReference reference, long financeRevision,
    Optional<String> coveredStayRevision)         // the stay revision C verified; empty → never source-complete
boolean readyFor(String expectedStayRevision)     // no block AND coveredStayRevision == expected
```

Differences from integration-v1 text: `hasPositivePostedDebt` is `Optional<Boolean>` (the existing contract records use `Optional`, not nullable boxes); `readyFor` encodes the predicate integration-v1 states in prose. D's C-10 row also lists a "trusted actor" input: there is **no actor parameter** — the query is a trusted module call, D authorizes its staff and its job before calling (same as every other `finance.contract` read). Decision R-5: agreed by D (record 28) and the lead (record 31).

**The stay window (C-R1 = A).** `stayFrom` must lie at or before the start of the stay's first held place (the `effective_start_at` of its first assignment): C-09 clips segments to the window, so C cannot see a held month cut off by a narrower one. An earlier instant is harmless, since only the stay's own segments count. `stayToExclusive` must lie at or after the final departure and not after now: C-09 covers nothing later than now, and a window C-09 does not cover to its end is answered as unverified. D's `residency_stay.opened_at` is the **arrival**, so it is not a safe `stayFrom` when the bed was held in an earlier month; `stayToExclusive = residency_stay.closed_at` is the expected value.

**Refusals** (`IllegalArgumentException`, before any Finance read): an empty or reversed window, a blank revision, a verified stay with no segment in the window (R-2), more than 120 months, and a reference beyond the committed Finance head.

## 3 Trusted inputs and what C computes

| Input | Source | C's use |
| --- | --- | --- |
| `studentId` | D's locked stay row | Scope of debt and of month results |
| `stayId` + `expectedStayRevision` | D's `residency_stay.id` / `revision` (decimal text, as #233 returns) | Verified against C-09 (R-1 option B); bound into `coveredStayRevision` |
| `stayFrom`, `stayToExclusive` | D's stay window (C-R1 = A; §2) | The window C-09 is read over |
| `reference` | `PostedBalanceQuery.captureReadReference(asOf)` captured by D **after** D holds C's billing guard for the student when finalizing | The one financial cut |

C computes, in this order:

0. **Stay months** — `ResidencyFactsPort.readFacts({student}, stayFrom, stayToExclusive, {stayId: expectedStayRevision})`. The stay is verified only if the student's coverage is complete **and** spans exactly the window, `revisions[stayId]` equals the expected revision, and every segment of the stay belongs to the student, carries that revision and is `CheckedIn` (not held) or `Allocated` (held). The required months are the Vietnam (`Asia/Ho_Chi_Minh`) calendar months the half-open segments touch, held-only months included (R-2). An unverified stay (revision mismatch, unknown stay, window not covered, unknown segment) is answered with `hasPositivePostedDebt` empty, `sourceComplete=false`, `finalChargesComplete=false`, blocks `FINANCE_INCOMPLETE` + `UNRESOLVED_FINAL_CHARGES`, `financeRevision=0` and no covered revision; C reads no Finance table for it. A verified stay with no segment is refused (R-2).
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
| Stay revision mismatch, unknown stay, window not covered to its end | empty | `FINANCE_INCOMPLETE` + `UNRESOLVED_FINAL_CHARGES`, no covered revision |
| Verified stay without any segment in the window | — | `IllegalArgumentException` (R-2) |

## 4 Safe projection to D

D receives only the `FinancialReadiness` record: identities D already has, three booleans, the categories, the reference (time + ledger revision), `financeRevision` and the covered stay revision. No amount, invoice id, line, receipt, bank or evidence data ([DEC3] BA-9; spec Q5). `FinancialReadinessResult.unresolvedMonths` and `incompleteReasons` stay Finance-internal diagnostics: D sees only the block category, no month list (R-6).

## 5 Transaction and locks

Pure snapshot read: the implementation declares no transaction of its own, so every statement joins the caller's transaction (C-09's `@Transactional(readOnly = true)` joins it too); takes no row or advisory lock, starts nothing, writes nothing (`FinancialReadinessIT#evaluationWritesNothingAndDoesNotWaitForAHeldFinanceWriter` runs it while another transaction holds the fence, the invoice and the month results `FOR UPDATE`). D's finalize order (constitution §V, D's C-10 row): `user_account` → `student` (FC-2) → per-student key → stay → clearance rows → `FinanceBillingGuard.lock({student})` → capture reference → `evaluate` → D's transition. D's polling path may call it without the guard; that answer is advisory and must be rechecked under the guard before FINAL. C never calls back into D state and never transitions clearance (AC-S2-F15-009-04).

## 6 What #233 changed (C-09 delivered by D)

PR #233 (merged 2026-12-28, `9a6eb9aa`) added `accommodation.application.billing.ReadResidencyFactsHandler implements finance.contract.ResidencyFactsPort`, with `ResidencyFactsReadRepository(Adapter)` and `ResidencyFactsIT`. Terms (D's dependency-contracts §3.1 "C-09 as implemented"):

- `expectedRevisions` / `revisions` keyed by **stay id**, `coverage` by **student id**; revision = decimal `residency_stay.revision`; `revisions` also lists stays the caller did not expect.
- Segments: `CheckedIn` (arrival → recorded checkout; overstay open-ended) and `Allocated` with `heldPlace=true` (bed held before arrival). Reversed moves and arrivals omitted; `CheckedOut`/`Cancelled` never sent. Assignments without arrival are omitted (never billed).
- Facts and coverage end at **now** at the latest; a period not yet begun is `MISSING`. Expected revision mismatch → `REVISION_MISMATCH` (facts still returned); unknown expected stay → every requested student `MISSING`.
- Read-only transaction, no lock.

Effect on readiness: C can now **verify the stay revision and derive the stay's months from D's own facts** (option B below) instead of trusting an interval. It also confirms a C defect D recorded: `ReadMonthlyRentHandler#requireCoverage` still demands student-keyed revision maps and rejects every #233 answer that contains a stay — a C fix in the rent path (§2.1 of the task list), not part of this contract, but option B must not reuse that check.

## 7 Stay scope (decided: R-1 = B, C-R1 = A)

| Option | How C gets the required months | Stay revision binding | Trade-off |
| --- | --- | --- | --- |
| **A** D passes `(stayId, expectedStayRevision, billableFrom, billableToExclusive)` | C maps the half-open interval to Vietnam months | Echoed; C cannot check it | Simple; trusts D's interval; no D call from C |
| **B (recommended)** C calls `ResidencyFactsPort.readFacts({student}, from, to, {stayId: expectedRevision})` | Months touched by that stay's `CheckedIn` and `Allocated` segments, in `Asia/Ho_Chi_Minh` | Verified: no `REVISION_MISMATCH`, coverage complete to `to` → `coveredStayRevision = expected` | Uses #233 as delivered; lock-free, joins D's transaction; needs `from`/`to` (stay bounds) still from D, and agreement on held-place months |

Decided: option B, with the window passed by D (C-R1 = A). Held-place months need a final result and `NO_CHARGE` satisfies it; C's batch preparation (Section 2.2) records `NO_CHARGE` for them (C-R2). A stay with no segment is refused. A still-open stay is answered as unverified (coverage ends now). The sub-questions as first asked: whether held-place (`Allocated`) months need a final result; whether a stay with no segment (no-show, cancelled before arrival) has zero required months — the C code currently rejects an empty month set rather than answer "complete" (fail-closed); whether still-open stays may be queried (coverage ends now → `MISSING` → incomplete, which is safe).

"Known corrections are resolved" (AC-S2-F15-009-02), R-7 decided: there is no intermediate "accepted, not yet reopened" state. The correction workflow (task list §2.3) accepts the source correction and reopens every affected result in **one** transaction, so a corrected month appears as a reopened `PREVIEW`, which readiness reports as `UNRESOLVED_FINAL_CHARGES` (`FinancialReadinessQueryIT#aReopenedPreviewMonthIsUnresolved`). Until that workflow exists the public correction route stays disabled.

## 8 Decisions

| # | Question | Owner | Decision (D: record 28; C: record 29) |
| --- | --- | --- | --- |
| R-1 | Stay scope: option A (D passes interval) or B (C reads #233 facts with the expected stay revision)? | D + C (A for C), lead if disputed | **B**; C verifies the revision and derives the months. C-R1 = **A**: `stayFrom`/`stayToExclusive` in the signature, passed by D |
| R-2 | Required months: do held-place (`Allocated`, before arrival) months need an ISSUED/NO_CHARGE result? Zero-segment stays: no months (ready on debt alone) or refuse? | D + C; BA/lead if rule unclear | **Yes**, `NO_CHARGE` satisfies a held-only month (C-R2: batch preparation records it); a stay with no segment is **refused** |
| R-3 | Accept the stale-reference rule (any student finance change after the reference revision, or posted after the reference time → `FINANCE_INCOMPLETE`) and "capture reference after the billing guard" for finalize? | D | **Agreed** |
| R-4 | `hasPositivePostedDebt` as `Optional<Boolean>`; `readyFor(expected)` as the predicate | D | **Agreed** |
| R-5 | No actor parameter (D authorizes before the trusted call), versus D's C-10 row "trusted actor" | D + lead | No actor: agreed by D and the lead (record 31) |
| R-6 | May D (or its staff UI) see which months are unresolved, or only the category? | D + BA-9 owner (lead) | **Category only** |
| R-7 | How an accepted-but-unapplied correction marks a month unresolved before the result is reopened | C (A for C) + architect | **No such state**: acceptance and reopen are one transaction; a reopened `PREVIEW` is `UNRESOLVED_FINAL_CHARGES`; the public correction route stays disabled until that workflow exists |
| R-8 | Bound of 120 months per call; index on `finance_outcome(owner, stream)` if the readiness read is slow (needs a reviewed changeset, G6) | C + lead | Open |
| R-9 | F16 receipts/reversals must publish a `READINESS` outcome per affected student in the same transaction (otherwise only the invoice ledger join sees them) | C-F16 | Agreed (P-7 / R-9 in the 2026-12-30 relay) |

## 9 Still open

D's S5 consumer (PR #260) moves to the six-argument signature and passes the stay window (§2) instead of its double; its T139 runs its tests on this bean. **2026-12-30:** D's handler (#260, merged) plus `feat/s2-f14-clearance-real-readiness` (A under record 31): the handler calls this bean in the §5 order, passes the start of the first held bed and the departure, treats a refusal as `FINANCE_INCOMPLETE` without retrying the feed event, and `RealReadinessClearanceIT` covers stale references, F16 receipts (`ReceiptPosting`) and new charges racing finalization (T244 for the receipt path), feed replay and the projection. T120–T123 acceptance ITs with D's real clearance process (this branch proves the query on D's real residency rows, not D's finalize path), F16 receipts racing finalization (T244), R-8. None is claimed, and no AC changes status here.
