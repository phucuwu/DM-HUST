# S2-F15 research and open decisions

## P05 current refinement baseline

The user has now explicitly confirmed the DOCX proposed directions and all five P02 choices; see [refinement-decisions.md](refinement-decisions.md) for the verbatim instruction, exact directions and residual R01–R10. This supersedes earlier “user selection only, awaiting selection” wording as to the user's own choice, while retaining historical records. Use the selected directions for refinement, do not ask Q1–Q5 again. Missing concrete inputs and other-owner/global/canonical approvals remain named blockers, not silently supplied. No ready/implemented status, code delivery or A/D/lead acceptance is asserted by this note.

**Status: user-confirmed design directions, concrete input and external handoff research incomplete.** Phase 0 is not complete while R01–R10 lack actual values, contracts or mandatory reviews. Do not reopen the user's confirmed selections. Repository evidence suffices for current stack/layout; no external version/library change proposed.

| Topic | Evidence / proposed decision | Rationale / alternative | Disposition |
| --- | --- | --- | --- |
| Ownership | backend/docs/architecture.md Module layout; housing.contract.RoomReservationProbe | One finance module and consumer-owned input ports selected; separate mutually importing billing/payment modules rejected | Direction confirmed; R04/R05 real owner handoff and global participation pending |
| Time | BIL 1.4/2.2, RES 2.3 | Left side of day-ending midnight is billable-night basis; effective occupancy is not posted financial history | Business confirmed, producer revision OPEN 01/02 |
| Money | BIL 5.2; spec Q1; refinement-decisions.md Q09 | Confirmed half-up whole-VND totals, remainder shares, unsigned canonical-byte UUID order and exact rational intermediates; no float | Direction/comparator confirmed; R01 scale/maxima and source tie validity still unspecified |
| Meter | BIL 2.1; Q3/Q4 | Selected calendar coverage and one active meter per room/utility; no relabeling late observations | OPEN 08, operational evidence/temporal constraint review |
| Issuance | BIL 2.3; Q2; NOT 2.2 | Selected atomic new-result visibility, delivery separate; progressive commit not selected | OPEN 04/06, batch bounds/common locks |
| Balance | BIL 2.4; PAY 2.3/2.4 | Immutable linked financial events, authoritative per-invoice positive debt/credit; mutable student net balance rejected | OPEN 05, F16 integration |
| Clearance | RES-Q03; Q5 | Minimal aggregate projection; a revision alone does not serialize D commit against new debt | OPEN 05/06/07, D/lead |
| Schema | Existing assignment/audit changesets | Reuse source identities, no cloned residency/audit; temporal constraints need real PostgreSQL review | G6 OPEN |
| Files | BIL input; NOT-Q04; PAY refinement | Candidate private durable bounded storage, generated opaque refs and authorized retrieval; public URL/ephemeral container files rejected for retained evidence | OPEN 08/10, no provider/limit invented |
| Report snapshot | NOT 2.3; BIL-Q05 | Same reference/snapshot for details/totals/export; multiple READ COMMITTED statements may differ | OPEN 05/06, A/C |
| Trace IDs | trace.py US_RE/AC_RE/BR_RE/TEST_RE | Assigned S2 IDs currently rejected; preserve IDs/gates, coordinate reviewed compatibility change with checker self-tests | OPEN 11, lead |

Concrete R01–R10 persist; the user's direction selection and original Q1–Q5 answers are settled and preserved verbatim. Remaining research concerns missing values/producer delivery and external acceptance, not asking the same user to select again. No other owner is impersonated and no approval_ref is manufactured. A chosen principle does not instantiate missing contracts or storage/lock parameters.
