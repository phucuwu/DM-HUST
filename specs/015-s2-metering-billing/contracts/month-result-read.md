# Finance month-result history read v1

Source: `backend/docs/ba/Business Process Specification/HUST_S2_Metering_Billing_Debt_Business_Process_Specification_v0.1.md`, literal `### 2.3 Issue monthly invoices and recover a run`; `specs/015-s2-metering-billing/spec.md`, literal `#### AC-S2-F15-006-04`. The original invoice and previous result history remain immutable when a later correction is recorded.

`MonthResultReadRepository.find(resultId)` returns the Finance-owned current result revision, total retained revision count and original invoice ID when one exists. A missing result returns empty; a present result without its required current revision fails. `history(resultId,page,size)` reads immutable child revisions in chronological revision/UUID order, with total count and at most 100 rows from one SQL statement. A page beyond the end is empty with the same total. The query never derives an absent result as a zero charge and never reads another module's tables.

This is an internal read repository. Finance operation authorization and any student/clearance purpose scope must be checked at the entry handler; the repository is not a public endpoint or an authorization grant. Historical financial as-of remains the separate posted-ledger query, not today's result projection.
