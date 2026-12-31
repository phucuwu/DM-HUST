# Architecture update log: S3-F19

`backend/docs/architecture.md` is a source-locked BA-era document (AGENTS.md rule 5), so it is never edited here. This log records, instead, how the code differs from it (`drift`) and every structural change that 3.01 makes. Format: [contracts/review-log-format.md](contracts/review-log-format.md).

| Date | PR | Kind | Change | Enforced by | Reason |
| --- | --- | --- | --- | --- | --- |
| review | review | drift | D-1. The document says "accommodation has no HTTP endpoints"; since S2-F14 `modules.accommodation.api` serves room assignments and residency events | `ResourceNamingRulesTest` (names only) | AC-S3-F19-004-02 |
| review | review | drift | D-2. The per-resource table lists identity, student, housing, occupancy and accommodation only; the `application`, `finance` and `notification` modules (Sprint 2) and their resources are not described | none: documented only | AC-S3-F19-004-02 |
| review | review | drift | D-3. "One `Manage<Resource>Handler` and one `Read<Resource>Handler` per resource": `finance` has several per resource (for example `ManageReadingCorrectionHandler` and `ManageReadingCorrectionResourceHandler`) and non-handler helpers in `application` (`RoomUtilityShares`, `MonthlyChargeBasis`, `InvoiceLineBasisDecoder`, `FinanceAudit`). ArchUnit enforces the `Manage`/`Read` prefix, not one per resource | `ResourceNamingRulesTest#productionFollowsResourceNaming` (prefix only) | AC-S3-F19-004-02 |
| review | review | drift | D-4. Finance wires its handlers in `infrastructure/config/*Configuration` classes with `@Bean` methods and `@ConditionalOnProperty` opt-in routes; the document describes neither | none: documented only | AC-S3-F19-004-02 |
| review | review | drift | D-5. "Identity, student, housing and accommodation migrations are already present": `application`, `finance` and `notification` changelogs exist too | none: documented only | AC-S3-F19-004-02 |
| review | review | drift | D-6. Concurrency is described as a room-row lock; the binding rule is now the Sprint 2 global lock order of constitution §V (2.3.0 and 2.4.0) | concurrency ITs per feature | AC-S3-F19-004-02 |
| 2026-12-30 | `feat/s3-f19-refactor` `8484434d` (not yet merged) | rule | Business modules no longer call `ZoneId.of`; static zone users call `BusinessCalendar.defaultZone()` | `ArchitectureRulesTest#productionModulesUseTheBusinessZone`, `#aLiteralZoneInAModuleFails` | RF-05, AC-S3-F19-003-04 |
| 2026-12-30 | `feat/s3-f19-refactor` `80c155b8` (not yet merged) | added | `modules.finance.domain.Sha256` holds the SHA-256 hex step of every Finance fingerprint; payload formats stay with each caller | `FingerprintGoldenTest` | RF-03, AC-S3-F19-003-02 |
| 2026-12-30 | `feat/s3-f19-refactor` `1d2cfb76` (not yet merged) | added | `modules.finance.api.FinanceRequestValues` (package-private) parses identifiers for the 11 Finance controllers | `FinanceRequestValuesTest`, Finance HTTP ITs | RF-04, AC-S3-F19-003-03 |
| 2026-12-30 | `feat/s3-f19-refactor` `1d2cfb76`, `2d94bfcc` (not yet merged) | removed | `identity.infrastructure.persistence.jpa.SystemBootstrapJpaRepository` (unused; the marker row is written with JDBC) | none: deletion | RF-07, AC-S3-F19-003-05 |
| 2026-12-30 | `feat/s3-f19-refactor` `cf1c86b3` (not yet merged) | rule | Record and value types copy collection components in their constructors; 10 SpotBugs exclusions removed (50 → 40) | SpotBugs `EI_EXPOSE_REP`/`EI_EXPOSE_REP2`, `DefensiveCopyTest` | RF-06, AC-S3-F19-003-06 |
| 2026-12-30 | `feat/s3-f19-refactor` `f816ec74` (not yet merged) | rule | Production classes may not exceed 400 lines; 14 larger classes are capped at their size (three of them, from #293 and #318, reached main before the rule) | `ClassSizeRatchetTest` | RF-11, AC-S3-F19-005-01 |

Rows marked "not yet merged" get their merge date and PR number when the repository owner merges them (task T012).
