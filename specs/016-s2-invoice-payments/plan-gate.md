# F16 planning gate

**STOP before implementation.** The requester relayed lead approval of six US, 19 AC and G1–G5 on 2026-12-29 in [the source record](design-review.md#lead-review-record). The requester also accepted the analysis remediation below. OpenAPI 0.2.0 remains a contract candidate for lead and owner freeze. The registered baseline contains 17 blocked and two draft ACs. T037 records readiness per approved scope before implementation.

| Scope | Evidence needed before coding the affected contract | Review participants |
| --- | --- | --- |
| G1, owner reads and commands | Freeze authenticated subject, operation grants, hidden-record errors and replay authorization. Reconcile session/profile revocation tests against actual producer. | A identity/profile, C, lead, HTTP consumer |
| G2, destination and QR | Finance supplies receiving-bank format, canonical destination fields and a bank-validated specimen. Decode and compare to readable snapshot. Freeze interval boundaries and rotation lock placement. | Finance, C, lead, HTTP consumer |
| G3, bank and student evidence | Confirm 1 student file ≤5 MiB JPEG/PNG/PDF and separate Finance-only bank extract through storage, integrity, access, audit linkage and retention tests. Freeze upload and download DTOs. | Finance, C, A audit, lead, HTTP consumer |
| G4, posting/reversal | Finance identifies exact transaction identifier field. Freeze account-scoped key, numeric bound, request replay and extra lock tiers. Require a real F15 posting port under the caller transaction and prove races on PostgreSQL. | Finance, C/F15, lead |
| G5, events and checkout | Agree versioned data contracts and rollback tests. Exercise actual producer and consumer, final-charge completeness and owner-filtered historical report. Record A/D review of the candidate revision. | C with A and D, lead |

**Excluded from implementation slices** until their respective prerequisites hold: bank-specific QR encoder, physical receipt identity constraint, evidence operations requiring unreviewed storage controls, write/readiness integrations with missing producers. Each affected slice must identify its real reviewed dependencies before starting. A candidate document or test double cannot satisfy a production handoff. B's queue and D's residency state remain in their owners' modules. Refunds, credit transfer, write-off, external-dispute subsystem and automatic bank integration remain deferred.

For freeze, record the actual human response, date, reviewed commit/contract revision and covered operations. Reconcile disagreements by a proposal against the owning spec; retain compatibility or obtain explicit consumer approval for a change. Update the affected registry entries only from real evidence. No runtime verification is claimed for this plan.

## Analysis remediation record

On 2026-12-29 the requester authorized the proposed corrections with the reply “tôi duyệt các cách sửa đề xuất của bạn, hoàn thành bước phân tích này cho tôi thật tốt để chuẩn bị vào implement”. The analysis baseline is `50ebbff6`. This record authorizes the documentation corrections and registration of the draft/blocked baseline.

| Finding | Correction in this revision | Remaining implementation entry condition |
| --- | --- | --- |
| F16-A01 | Register six stories, 19 ACs and BR-S2-PAY-01 in the main registry under their original IDs using the existing reviewed source set. Add per-slice readiness task T037. | Lead and relevant owners confirm the applicable BRs and exact contract revision before promoting any AC to ready. |
| F16-A02 | T007 tests invoice access. T038 tests claim and attachment scope. T032 covers notice links. T016 proves withdrawal separately. T039 runs the real command race alongside T025. | For shared ACs, approve the relevant endpoint scope and keep incomplete behavioral evidence open. Do not label the full AC implemented until all required test methods pass. |
| F16-A03 | OpenAPI 0.2.0 and its HTTP handoff distinguish deliberate exception capture, verification of the same open exception, posting, and atomic closure. | C, Finance and the HTTP consumer review request fields and both failure paths. |
| F16-A04 | Model both receipt date and optional evidenced instant. The proposed date-only fallback requires one authorized instruction version throughout that business date. | Finance verifies historical receipt examples and supplies the QR format/specimen; C and lead freeze the ambiguity behavior. |
| F16-A05 | Give command replay, exact claim replay and canonical receipt acquisition separate semantics. Coordinate reservation and lock ownership between F15 and F16. | Finance supplies the canonical transaction field. C/F15 and lead freeze the lock schedule, including insertion when a receipt row is absent, before DDL. |
| F16-A06 | Distinguish the established Finance read/feed contracts from the missing write/readiness producers. Preserve the C-09 repair as a separate C-owned F15 handoff. | C supplies the real posting and C-10 readiness implementations. D reviews the C-09 consumer fix and clearance results. A proves event delivery and audit linking with a real command. Issued-invoice read review does not depend on producing new charges. |
| F16-A07 | Identify constrained fields, their owning DDL tasks and preservation rules in the data model. | Finance, C and A settle the bank extract profile and audit linkage. Compare existing meter evidence on fresh and upgraded PostgreSQL. |
