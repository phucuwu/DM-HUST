# S2-F15 refined design gate — P05

**User-confirmed design directions; implementation admission BLOCKED on concrete residuals.** The actual user instruction is recorded verbatim in [refinement-decisions.md](refinement-decisions.md), with all 32 DOCX directions and five P02 choices. The user's own selection is settled; do not ask for it again. No lead/BA role, other-owner acceptance, ready AC or canonical gate update is inferred.

## Current disposition

| Area | P05 outcome | Remaining admission condition |
| --- | --- | --- |
| Q1 money | Confirmed whole-VND half-up/largest remainder, stable unsigned canonical-byte UUID tie order | R01 numeric/storage limits and same-start segment contract |
| Q2 batch | Confirmed atomic newly-created invoice/no-charge/outcome results, preserve prior outputs, post-commit delivery | R05 exact idempotency/bounds/global guards and A/D acceptance |
| Q3/Q4 metering | Confirmed calendar midnight coverage and at most one meter/room/utility | R02/R03 evidence/input limits/temporal write and constraint contract |
| Q5 clearance | Confirmed minimal aggregate/completeness projection and no false zero | R04/R06/R07 trusted D contract, freshness and post-clearance behavior |
| Architecture | One finance module, consumer-owned input ports, no cyclic imports selected | Actual adapters/owners/versions and global participation R04/R05 |
| AN04 migration order | Addressed in tasks: schema-only Liquibase prefix tests before T027 full production-master/upgrade/Hibernate proof | Real G6/coordination R08/R10 and executed tests later |
| AN05 auth order | Addressed in tasks: T028–T038 foundational subset; T139 full actual-route/workflow proof | Actual permission mapping/consumer contract R09; no fake resource |
| AN06 preview DTO | Addressed in p05-refined-1: calculation + authorized sourceReferences | Exact limits/vocabularies/full routes and affected-consumer freeze R01/R09 |
| AN07 incomplete DTO | Addressed in p05-refined-1: authoritative null totals, separate knownAmounts/reasons | Consumer freeze and real outage/HTTP proof R09 |
| Decimal regex | Corrected candidate regex that rejected decimal `1.5` and admitted backslash variants | Static regex checks only; no runtime validator delivered |
| Source/checker/governance | Original IDs and source data preserved | R10 authorized source/registry/gate/checker action; no agent lock |

“Addressed in text/schema” is not human finding closure, implemented behavior or tested concurrency. Original F15-P00-01..11 remain unresolved in part as mapped to R01–R10; historical counterexamples/non-defects in review-findings.md remain valid. No original diagram/BA/old gate modified.

## Gates and allowed next work

G1 source inventory exists with residual source-set review; G2 feature-local gate proposal only, canonical review pending; G3 baseline canonical strict structural result separate from F15 delta; G4 5 draft/45 blocked/0 ready pending exact admission; G5 refined artifacts and saved analyze report exist, review not asserted; G6 exact schema/coordination blocked; G7/G8 F15 runtime/evidence NOT TESTED; G9 external/human semantic review scope incomplete. Independent US001–003 is the selected first-slice direction, not a claim its own R01/R02/R03/R08/R09/R10 are resolved.

GO only for feature-owned refinement, contract preparation and review. Do not run implementation against draft/blocked ACs, provide production fake adapters, touch frontend or coordinate shared internals by direct edits. Retain actual user confirmation; resolve concrete missing inputs/owner actions rather than asking the same policy questions again.

## Historical evidence

P03/P04 baseline canonical strict PASS was structural only. No new Java/migrations/tests or backend CI runtime claim in P05. See [analysis-report.md](analysis-report.md) for reproducible static validation and limitations at this refinement baseline.
