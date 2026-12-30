# Approval record: D's answers on the financial readiness query (C-10), 2026-12-30

**Type:** member D's own answers to the section "D (2.05, residency)" of `specs/015-s2-metering-billing/handoff-questions-20261229.md` (PR #253), questions R-1 to R-6 and G-4.

**Approver as stated:** the user, member D (WBS 2.05). On 2026-12-30 the agent proposed an answer to each question, and the user replied in chat, verbatim:

> "đồng ý hết, ghi câu trả lời rồi mở PR đi"

("agree to all, write the answers and open the PR"). The wording below is the agent's; the decision is D's.

**Scope of effect:** these are D's answers only. They record no agreement of C (A acts for C, record 27), the lead, the BA or the architect. No acceptance criterion changes status and no gate passes.

## Answers

| Question | D's answer |
| --- | --- |
| R-1 | **B.** C reads `ResidencyFactsPort` with the stay revision D expects, verifies the revision and derives the months. |
| R-2 | **Yes**, a month with only an `Allocated` (held) segment needs a final result, and `NO_CHARGE` satisfies it. A stay with **no segment is refused**: a clearance opens only at a recorded checkout, so a stay without an arrival never reaches this query. |
| R-3 | **Agreed.** Any finance change of the student after the reference gives `FINANCE_INCOMPLETE`. To finalize, D captures the reference after it holds the student's `FinanceBillingGuard`. |
| R-4 | **Agreed:** `Optional<Boolean> hasPositivePostedDebt` and `readyFor(expectedStayRevision)`. |
| R-5 | **Agreed** for D: no actor parameter; D authorizes before the call. The question is also the lead's. |
| R-6 | **Category only.** D needs no list of months; AC-S2-F14-006-05 shows staff the blocking categories and the reference time only. |
| G-4 | **Agreed.** D's transfers and corrections use `FinanceBillingGuard` and the adjustment flow, and do not call `GeneratedObligationGuard`. |

## Consequence of R-2 for C

A held place is never billed ([DEC15] Q9-C-3), so a month with only a held segment has no billable night. Under R-2, C must still record a `NO_CHARGE` result for it. If billing never prepares that month, the clearance stays `PENDING` with `UNRESOLVED_FINAL_CHARGES`. C confirms that its preparation covers such months, or raises R-2 again.

## Still needed before S5 can finish

- C: agreement to these answers, `from` and `to` of option B in the signature or another source for them, and the implementation of `FinancialReadinessQuery`.
- The lead: R-5.
- The PO: acceptance of 006-03, 006-04, 006-05, 006-07 and 006-08.
- The architect (G6): any new table of S5. The frontend lead: T-17 to T-19.

[DEC15]: 26-approval-record-s2-f14.md
