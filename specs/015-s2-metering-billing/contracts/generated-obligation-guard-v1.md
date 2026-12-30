# GeneratedObligationGuard v1 — AGREED

**Status:** AGREED on 2026-12-30 by the housing owner (G-1, G-2, G-6, G-7) and the lead/architect (G-3, G-5), with C (A acting for C): [record 29](../../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md). Proposed by A acting for C (record 27, PR #242, merged). Contract document only: **no interface, implementation or wiring on `main` or on this branch**.
**Scope:** F15-remaining-tasks §1.3 item 2; T067/T073 (AC-S2-F15-004-05), T138; FC-6 in `specs/014-s2-allocation-residency/contracts/dependency-contracts.md`.
**Builds on:** [integration-v1.md](integration-v1.md) row `GeneratedObligationGuard / C → housing`, `ObligationConflict`; [external-handoff.md](external-handoff.md) §6; constitution §V lock order.

## 1 Purpose

AC-S2-F15-004-05: a later price or room-type change must not rewrite obligations already generated — paid or unpaid — including billed months later than a gap, and billing keeps room/type/month attribution so the latest affected billed month is protected. Housing (or whoever lands FC-6's rent/type schedule) calls C before committing such a change. C answers from its own immutable records; C never reads or locks housing tables.

## 2 Immutable attribution C already has

| Fact | Where | Immutability |
| --- | --- | --- |
| Room, room type, service month, line kind, rent revision | `finance_invoice_line.room_id, room_type_id, service_month, kind, rent_revision` | `immutable_finance_invoice_line` trigger (Finance008) |
| Invoice → result, original total, basis revision, issue revision | `finance_invoice` | `immutable_finance_invoice` (Finance007) |
| Result → student, billing month | `finance_month_result.student_account_id, billing_month` | identity frozen by `immutable_finance_result_identity` (Finance015, F15-IMP-BAL-01) |
| Adjustments (still attributed to the original invoice) | `finance_adjustment.invoice_id` | append-only |

"Paid or unpaid" needs no balance read: every issued line is an obligation, whatever its receipts. A guard that only looked at outstanding debt or at the latest month would miss settled or gapped months — rejected.

## 3 Signature (G-2)

```java
package vn.edu.hust.dmhust.modules.finance.contract;

/** MANDATORY caller transaction, after the caller's housing locks. */
public interface GeneratedObligationGuard {
  ObligationCheck checkChange(ObligationChange change);
}

record ObligationChange(
    Set<UUID> roomIds, Set<UUID> roomTypeIds, Set<UUID> studentIds,   // at least one non-empty, each ≤ 1000
    Instant effectiveFrom, Optional<Instant> effectiveToExclusive,    // housing's effective interval
    String changeKind)                                                // e.g. RENT_RATE, ROOM_TYPE, CAPACITY, ROOM_TRANSFER (R-4)
record ObligationCheck(boolean allowed, List<ObligationConflict> conflicts,  // sorted month, student, invoice
                       long financeRevision)                                  // committed head seen
record ObligationConflict(ConflictKind kind,            // ISSUED_INVOICE | NO_CHARGE_RESULT (G-5)
                          Optional<UUID> invoiceId,      // present for ISSUED_INVOICE (G-7: housing needs the list)
                          UUID monthResultId, UUID studentId, LocalDate billingMonth,
                          String basisRevision, Optional<UUID> roomId, Optional<UUID> roomTypeId)  // housing diagnostic only, never D clearance data
```

Change from integration-v1: adds `roomTypeIds` (a type or type-price change hits every room of the type) and room/type in the conflict, so housing can explain which attribution blocks it. `allowed=false` iff `conflicts` non-empty; no partial allowance. A conflict is either an issued invoice line (paid or unpaid) or, by G-5, a `NO_CHARGE` result that the change could turn positive.

## 4 Finance-side query design (one statement, C tables only)

```sql
SELECT i.id AS invoice_id, r.student_account_id, l.service_month, i.basis_revision, l.room_id, l.room_type_id
FROM finance_invoice_line l
JOIN finance_invoice i ON i.id = l.invoice_id
JOIN finance_month_result r ON r.id = i.month_result_id
WHERE (l.room_id IN (:rooms) OR l.room_type_id IN (:types) OR r.student_account_id IN (:students))
  AND l.service_month >= :fromMonth                 -- first Vietnam month touched by effectiveFrom
  AND (:toMonth IS NULL OR l.service_month < :toMonth)  -- first month wholly after effectiveToExclusive
GROUP BY 1,2,3,4,5,6 ORDER BY l.service_month, r.student_account_id, i.id
```

- Every month ≥ `fromMonth` is scanned, not only the latest contiguous run, so a billed month after a gap still conflicts.
- Open-ended change (`effectiveToExclusive` empty) protects every later billed month.
- Months are Vietnam business months (`Asia/Ho_Chi_Minh`), the same calendar as `BillingCalendarPolicy`.
- **`NO_CHARGE` blocks (G-5).** A `NO_CHARGE` result has no lines, so a second query over `finance_month_result` (state `NO_CHARGE`) and its current revision's retained basis/coverage finds the results in the affected months whose student is in `studentIds` or whose retained basis refers to an affected room or room type. Each becomes a `NO_CHARGE_RESULT` conflict (no invoice id). If the retained basis of a `NO_CHARGE` result in an affected month cannot show which rooms it covered, the guard fails closed and reports it as a conflict.
- Results in `PREVIEW` are not obligations and do not block; the higher command invalidates previews.
- Index: open PR #187 adds `ix_finance_line_room_kind_month(room_id, kind, service_month)` for the room path; the room-type and student paths have no index (R-8, needs a reviewed changeset).

## 5 Locks and transaction — caller's early locks

Constitution §V order: `… → building → room_type → room → shared per-student key → D rows → finance tiers → publication fence …`.

1. The housing caller locks its own rows first: the `room_type` and/or `room` rows it changes (FOR UPDATE), in its tier order. These early locks are what stop a concurrent housing change.
2. It calls `checkChange` in the same transaction. C then **locks the existing `finance_student_guard` rows** of the students found in step 4's query (sorted, `FOR UPDATE`, no insert). A student with an issued line always has a guard row (issuance takes the guard), so no new row is inserted and no `student` FK parent lock is taken later (avoids the FC-2 trap).
3. C re-runs the query under those guards and returns. Housing commits or rolls back. C writes nothing.

Known race (R-3): a billing issue for a month of the affected room that is in flight (its lines not yet committed) is invisible to step 2. Options: (a) issuance re-checks the effective housing revision under its student guards after reading `EffectiveHousingFactsPort` and the housing change bumps that revision — still leaves a window between the issuer's last check and its commit; (b) a Finance room attribution guard row taken by both issuance and `checkChange` (needs a changeset and a new finance tier position); (c) housing changes may take effect only from a month that no batch can be issuing (e.g. strictly after the latest month with any result for the room). C recommends (c) for Sprint 2 plus (a); (b) if the lead wants a hard proof.

## 6 Effective interval to confirm

| Change | Proposed interval | Conflict means |
| --- | --- | --- |
| Rent rate / room-type price schedule | `[effectiveFrom, next schedule start)` or open | Any issued line of the room/type in those months |
| Room type of a room | `[effectiveFrom, ∞)` | Same |
| Capacity change | `[effectiveFrom, ∞)` on the room | Utility allocation basis of issued months (denominators) |
| Room transfer / allocation correction (D) | stay's affected interval | D uses `FinanceBillingGuard` + correction flow instead (§2.3); not this guard — R-4 |

A rejected change is not an error to the user of the generated obligations: housing must schedule the change after the protected months or go through the correction/adjustment workflow (C), which preserves originals and posts deltas.

## 7 Tests required before wiring (T067/T073/T138)

Paid and unpaid obligations both block; a billed month after an unbilled gap blocks; an open-ended change protects all later months; a change entirely after the latest billed month is allowed; a `NO_CHARGE` result in an affected month blocks with a `NO_CHARGE_RESULT` conflict (G-5), and a `PREVIEW` result does not block; concurrent housing change versus issuance under the agreed protocol (real shared-lock test, no sleeps); no `student` lock taken inside the finance tier; housing rollback leaves Finance unchanged.

## 8 Decisions needed

Answered on 2026-12-30, relayed by the user: [record 29](../../../backend/docs/reviews/sprint2/29-approval-record-s2-f15.md). §§3–7 follow these answers; §5's race protocol is (a)+(c) (G-3), and §6's intervals are instants mapped to Vietnam months (G-6).

| # | Question | Owner | Answer |
| --- | --- | --- | --- |
| G-1 | Who owns the caller: housing owner, or D under FC-6 / Q9-LD-3? Which housing mutations call the guard? | Lead + housing owner | Housing calls it; the list of housing changes is not stated (working assumption: §6). |
| G-2 | Accept the signature (adds `roomTypeIds`, room/type in conflicts, `financeRevision`) | Housing owner + lead | Accepted. |
| G-3 | Race protocol: (a)+(c) recommended, or (b) a Finance room guard row (changeset, G6) | Lead + architect + C | (a)+(c) as proposed. |
| G-4 | Which change kinds call this guard; are room transfers/allocation corrections excluded (they use `FinanceBillingGuard` and the correction flow)? | Lead + D + housing owner | Agreed by D (record 28): transfers and corrections use `FinanceBillingGuard`. |
| G-5 | Does a `NO_CHARGE` month that a change could turn positive block, or only get reported for recomputation? | C + BA/lead | Block. |
| G-6 | Effective-time semantics: instant vs business date; inclusive month mapping in Vietnam time | Housing owner + C | Instant, mapped to Vietnam months. |
| G-7 | Does housing need the conflict list (invoice ids) at all, or only `allowed` + months? (data minimisation) | Housing owner + lead | Housing needs the invoice list. |
| G-8 | Indexes for room-type and student paths | C + lead (reviewed changeset) | Yes, by a reviewed changeset (G6). |
