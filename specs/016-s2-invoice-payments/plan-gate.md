# F16 planning gate

**GO for planning accepted behavior.** The requester relayed lead approval of six US, 19 AC and G1–G5 on 2026-12-29 in [the source record](design-review.md#lead-review-record). Five clarification answers fix the business choices. The machine-readable contract in this PR is a new review candidate. Earlier approval does not identify this revision. This gate tracks implementation prerequisites separately from the 17 blocked and two draft entries in the feature's proposed registry delta.

| Scope | Evidence needed before coding the affected contract | Review participants |
| --- | --- | --- |
| G1, owner reads and commands | Freeze authenticated subject, operation grants, hidden-record errors and replay authorization. Reconcile session/profile revocation tests against actual producer. | A identity/profile, C, lead, HTTP consumer |
| G2, destination and QR | Finance supplies receiving-bank format, canonical destination fields and a bank-validated specimen. Decode and compare to readable snapshot. Freeze interval boundaries and rotation lock placement. | Finance, C, lead, HTTP consumer |
| G3, bank and student evidence | Confirm 1 student file ≤5 MiB JPEG/PNG/PDF and separate Finance-only bank extract through storage, integrity, access, audit linkage and retention tests. Freeze upload and download DTOs. | Finance, C, A audit, lead, HTTP consumer |
| G4, posting/reversal | Finance identifies exact transaction identifier field. Freeze account-scoped key, numeric bound, request replay and extra lock tiers. Require a real F15 posting port under the caller transaction and prove races on PostgreSQL. | Finance, C/F15, lead |
| G5, events and checkout | Agree versioned data contracts and rollback tests. Exercise actual producer and consumer, final-charge completeness and owner-filtered historical report. Record A/D review of the candidate revision. | C with A and D, lead |

**Excluded from implementation slices** until their respective prerequisites hold: bank-specific QR encoder, physical receipt identity constraint, evidence operations requiring unreviewed storage controls, write/readiness integrations with missing producers. Each affected slice must identify its real reviewed dependencies before starting. A candidate document or test double cannot satisfy a production handoff. B's queue and D's residency state remain in their owners' modules. Refunds, credit transfer, write-off, external-dispute subsystem and automatic bank integration remain deferred.

For freeze, record the actual human response, date, reviewed commit/contract revision and covered operations. Reconcile disagreements by a proposal against the owning spec; retain compatibility or obtain explicit consumer approval for a change. Update the affected registry entries only from real evidence. No runtime verification is claimed for this plan.
