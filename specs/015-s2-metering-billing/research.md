# S2-F15 research and open decisions

**Status: evidence-backed proposals, not accepted design.** Phase 0 cannot be reported complete while human decisions remain unresolved. Repository evidence suffices for current stack/layout; no external version/library change proposed.

| Topic | Evidence / proposed decision | Rationale / alternative | Disposition |
| --- | --- | --- | --- |
| Ownership | backend/docs/architecture.md Module layout; housing.contract.RoomReservationProbe | One finance module and consumer-owned input ports; separate mutually importing billing/payment modules rejected | OPEN F15-P00-06, lead/C/D/A/housing |
| Time | BIL 1.4/2.2, RES 2.3 | Left side of day-ending midnight is billable-night basis; effective occupancy is not posted financial history | Business confirmed, producer revision OPEN 01/02 |
| Money | BIL 5.2; spec Q1 | Selected half-up whole-VND totals and remainder shares, no float; independent rounding loses reconciliation | OPEN 03/08: scale/maxima/comparator |
| Meter | BIL 2.1; Q3/Q4 | Selected calendar coverage and one active meter per room/utility; no relabeling late observations | OPEN 08, operational evidence/temporal constraint review |
| Issuance | BIL 2.3; Q2; NOT 2.2 | Selected atomic new-result visibility, delivery separate; progressive commit not selected | OPEN 04/06, batch bounds/common locks |
| Balance | BIL 2.4; PAY 2.3/2.4 | Immutable linked financial events, authoritative per-invoice positive debt/credit; mutable student net balance rejected | OPEN 05, F16 integration |
| Clearance | RES-Q03; Q5 | Minimal aggregate projection; a revision alone does not serialize D commit against new debt | OPEN 05/06/07, D/lead |
| Schema | Existing assignment/audit changesets | Reuse source identities, no cloned residency/audit; temporal constraints need real PostgreSQL review | G6 OPEN |
| Files | BIL input; NOT-Q04; PAY refinement | Candidate private durable bounded storage, generated opaque refs and authorized retrieval; public URL/ephemeral container files rejected for retained evidence | OPEN 08/10, no provider/limit invented |
| Report snapshot | NOT 2.3; BIL-Q05 | Same reference/snapshot for details/totals/export; multiple READ COMMITTED statements may differ | OPEN 05/06, A/C |
| Trace IDs | trace.py US_RE/AC_RE/BR_RE/TEST_RE | Assigned S2 IDs currently rejected; preserve IDs/gates, coordinate reviewed compatibility change with checker self-tests | OPEN 11, lead |

NEEDS CLARIFICATION persists for all open items. Selected proposals in spec.md are preserved verbatim; this analysis does not impersonate their decision owners or manufacture approval_ref. Research alternatives support a concrete review package, not permission to implement unresolved choices.
