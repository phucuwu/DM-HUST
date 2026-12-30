# Review log: S3-F19

Review commit: `dd1c2590` (`main`, 2026-12-30), re-checked on `243ea302` · Reviewer: A (human sign-off pending; this log was drafted by an agent) · Updated: 2026-12-30

Format: [contracts/review-log-format.md](contracts/review-log-format.md). Checks: [research R-03](research.md#r-03-review-checklist). Severities: [research R-02](research.md#r-02-severity-scale). Results are PASS, `RF-NN` or NOT TESTED with a reason; an agent writes no reviewer name or approval.

## Coverage

Columns: 1 Automated (SpotBugs, ArchUnit, Spotless, ESLint, build, tests) · 2 Duplication · 3 Size (> 400 lines) · 4 Dead code · 5 Markers · 6 Exclusions · 7 Time and zone · 8 Error mapping · 9 Dependencies · 10 Drift from `backend/docs/architecture.md`.

| Area | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| backend/accommodation | PASS | PASS | RF-11 (2) | PASS | PASS | PASS | PASS | PASS | PASS | RF-14 |
| backend/application | PASS | PASS | RF-11 (1) | PASS | PASS | PASS | PASS | PASS | PASS | RF-14 |
| backend/finance | PASS | RF-03, RF-04 | RF-11 (7) | RF-08 | PASS | PASS | RF-05 | RF-13 | PASS | RF-14 |
| backend/housing | PASS | PASS | PASS | PASS | RF-10 | RF-06 (11) | PASS | PASS | PASS | PASS |
| backend/identity | PASS | PASS | RF-11 (1) | RF-07, RF-09 | PASS | RF-06 (18) | PASS | PASS | PASS | PASS |
| backend/notification | PASS | PASS | PASS | PASS | PASS | PASS | RF-05 | PASS | PASS | RF-14 |
| backend/occupancy | PASS | PASS | PASS | PASS | PASS | RF-06 (1) | PASS | PASS | PASS | PASS |
| backend/student | PASS | PASS | PASS | PASS | PASS | RF-06 (10) | PASS | PASS | PASS | PASS |
| backend/platform | PASS | PASS | PASS | PASS | PASS | RF-06 (11) | PASS | PASS | PASS | PASS |
| frontend/applications | PASS | NOT TESTED: no duplication tool for TS; manual skim only | PASS | NOT TESTED: no unused-export tool | PASS | PASS | n/a | n/a | RF-02 | n/a |
| frontend/auth | PASS | NOT TESTED: as above | PASS | NOT TESTED: as above | PASS | PASS | n/a | n/a | RF-02 | n/a |
| frontend/home | PASS | NOT TESTED: as above | PASS | NOT TESTED: as above | PASS | PASS | n/a | n/a | RF-02 | n/a |
| frontend/housing | PASS | NOT TESTED: as above | PASS | NOT TESTED: as above | PASS | PASS | n/a | n/a | RF-02 | n/a |
| frontend/profile | PASS | NOT TESTED: as above | PASS | NOT TESTED: as above | PASS | PASS | n/a | n/a | RF-02 | n/a |
| frontend/review | PASS | NOT TESTED: as above | PASS | NOT TESTED: as above | PASS | PASS | n/a | n/a | RF-02 | n/a |
| frontend/students | PASS | NOT TESTED: as above | PASS | NOT TESTED: as above | PASS | PASS | n/a | n/a | RF-02 | n/a |
| ci | RF-01 | n/a | n/a | n/a | n/a | PASS | n/a | n/a | RF-02 | n/a |

Column 1 evidence: SpotBugs `BugInstance size is 0` (local, `dd1c2590`); ESLint 0 errors and 0 warnings (local); ArchUnit, unit and integration tests green in CI on PR #286 (the last merge before review). The full `./mvnw verify` was not run locally (shared machine; CI is the evidence).

## Findings

| ID | Area | Check | Location | Severity | State | Disposition |
| --- | --- | --- | --- | --- | --- | --- |
| RF-01 | ci | 1 | `.github/workflows/backend-ci.yml` `on: pull_request` | High | open | proposal on branch `chore/s3-f19-ci-proposal` (`3c29da63`, `efe8b78a`; `CiWorkflowTest` updated, AC-S1-F01-001-02 wording unchanged); merges only with the lead's recorded agreement (C-5) |
| RF-02 | deps | 9 | `frontend/package.json` (`vitest` 3, `jsdom` 26; 3 critical, 2 high, development only); frontend CI has no audit | High | open | fixed on branch `chore/s3-f19-frontend-devdeps` (`4be61c59`: `npm audit` 0, lint 0/0, build OK, 243 tests pass), pending A's review and merge; CI audit step on `chore/s3-f19-ci-proposal` |
| RF-03 | backend/finance | 2 | SHA-256 hex code in 15 Finance classes | Medium | fixed | `feat/s3-f19-refactor` (`80c155b8`), AC-S3-F19-003-02 |
| RF-04 | backend/finance | 2 | private `uuid(` parsers in 11 Finance controllers, regex compiled per call | Medium | fixed | `feat/s3-f19-refactor` (`1d2cfb76`), AC-S3-F19-003-03 |
| RF-05 | backend/finance, notification | 7 | `ZoneId.of("Asia/Ho_Chi_Minh")` in 18 classes | Medium | fixed | `feat/s3-f19-refactor` (`8484434d`), AC-S3-F19-003-04 |
| RF-06 | backend (housing, identity, occupancy, student, platform) | 6 | 50 `<Match>` entries in `backend/spotbugs-exclude.xml` | Medium | fixed | `feat/s3-f19-refactor` (`cf1c86b3`): 10 entries removed (50 → 40), SpotBugs 0; the remaining Spring constructor-injection entries are accepted, see below |
| RF-07 | backend/identity | 4 | `identity/infrastructure/persistence/jpa/SystemBootstrapJpaRepository.java` | Low | fixed | removed on `feat/s3-f19-refactor` (`1d2cfb76`, explained in `2d94bfcc`); `SystemBootstrapEntity` kept because it is a registry-linked symbol of AC-S1-F02-001-05 |
| RF-08 | backend/finance | 4 | `finance/application/billing/ReadBillingHandler.java`, `finance/application/tariff/ReadTariffHandler.java`: no bean, reached only from `FinanceReadHandlersTest` | Low | accepted | C-6: kept, owner S2-F15 (accepted by A, record S3-02) |
| RF-09 | backend/identity | 4 | `DmsSessionJpaRepository`, `RefreshTokenJpaRepository` referenced only by tests | Low | accepted | `IdentityPersistenceIT` uses them to prove the entity mappings against the schema; accepted by the agent's review, pending A's confirmation (G9) |
| RF-10 | backend/housing | 5 | `housing/domain/RoomStatus.java:40` `TODO(maintenance)` says "(Sprint 2)" | Low | fixed | `2d94bfcc`: no maintenance-completion workflow exists, so the refusal stands under AR-2; the comment says so. No `TODO`/`FIXME`/`HACK` left in `backend/src/main` or `frontend/src` |
| RF-11 | backend | 3 | 11 production classes over 400 lines (7 in `finance`; largest `FinanceTariffController`) | Low | accepted | ratchet `ClassSizeRatchetTest` on `feat/s3-f19-refactor` (`f816ec74`); no split (C-4, C-8) |
| RF-12 | repo | — | 35 open `t3/` PRs, none reviewed | High | open | triaged below (C-2); A reviews (C-10) |
| RF-13 | backend/finance | 8 | `FinanceMeterAssignmentController` reports a malformed `requestId`, `roomId` or `evidenceReference` body field as field `id` | Low | routed | 3.02 (S3-F20): a visible error-detail change, so not a refactor; kept byte-identical by RF-04's fix |
| RF-15 | backend/platform | 1 | The exported OpenAPI document lists the properties of Spring's `CsrfToken` schema in a different order between two runs (main and this branch); the documents are JSON-equal | Low | routed | 3.03 (S3-F21, Swagger docs): byte comparison of the export is not reliable; compare as JSON (quickstart §2) |
| RF-14 | backend | 10 | `backend/docs/architecture.md` describes the Sprint 1 layout only | Low | accepted | documented in [architecture-update-log.md](architecture-update-log.md) (D-1 to D-6); the document is source-locked, 3.03 owns technical docs |

Accepted part of RF-06: the `EI_EXPOSE_REP2` entries on Spring-injected collaborators (repositories, `EntityManager`, `NamedParameterJdbcTemplate`, `ObjectMapper`) are by design: the beans are shared singletons and copying them is wrong. Only record and value types are in 3.01's scope.

## Open PR decisions

Re-listed with `gh pr list --state open --search "head:t3/"` on 2026-12-30: 35 open. Decisions per [research R-04](research.md#r-04-open-pr-triage), confirmed by A as C-2 (record S3-02). The Reviewer column is filled by the human reviewer (C-10); the agent did not review, comment on or merge any of them.

| PR | Decision | Reason | Reviewer |
| --- | --- | --- | --- |
| #241 | 3.01-merge | batches `ReviewDeadlineJob` writes; job results must stay equal | |
| #240 | 3.01-merge | pre-aggregates `PostedBalanceSql`; Finance co-review | |
| #239 | 3.01-merge | skips idle notification polls | |
| #238 | 3.01-conditional | auth-filter round trips (BR-AUTH-16): security review first; if revocation timing changes, 3.02 | |
| #237 | 3.01-merge | evidence integrity streaming; touches `FinanceEvidence` hashing changed by RF-03: rebase on `feat/s3-f19-refactor` | |
| #236 | 3.01-merge | one query for the student home summary | |
| #235 | route-3.05 | Caddy cache headers (deployment) | |
| #234 | route-3.04 | adds changeset `finance/020-finance-invoice-issued-indexes.xml` (G6) | |
| #230 | 3.01-merge | room directory count without joins | |
| #229 | 3.01-merge | pages the correction queue before the join | |
| #228 | route-3.02 | changes what students see (three recent corrections and an expand button) | |
| #226 | 3.01-merge | ASCII email search skips translation | |
| #225 | 3.01-merge | reads the reason on submit | |
| #224 | 3.01-merge | no history reload after an accepted correction | |
| #223 | 3.01-merge | fewer byte-array copies on download | |
| #213 | 3.01-merge | defers date formatters; its edit to `specs/011-frontend-language/` needs that spec's owner | |
| #212 | 3.01-merge | memoizes room creation dropdowns | |
| #211 | 3.01-merge | debt CSV export memory | |
| #207 | 3.01-merge | batches Finance publication writes; Finance co-review | |
| #203 | 3.01-merge | confirms building and room type from the write response | |
| #193 | 3.01-merge | confirms room edits from the saved response | |
| #192 | 3.01-merge | avoids re-render while typing | |
| #190 | 3.01-merge | batches `overstayConflicts` reads; S2-F14 co-review | |
| #189 | route-3.02 | changes delivery retry behaviour (DAILY_LIMIT, SMTP outage) with the S2-F17 owner | |
| #188 | route-3.02 | defect fix with a visible effect (timeouts, Web Lock deadlock) | |
| #187 | route-3.04 | Finance index changesets (G6) | |
| #186 | route-3.04 | core index changesets; residency history as UNION (G6) | |
| #185 | route-3.04 | partial `audit_event` index changesets (G6) | |
| #184 | route-3.04 | Notification/Student indexes and `pg_trgm` (G6; extension review) | |
| #183 | 3.01-merge | replaces the recursive `Proxy` in `messages.ts` | |
| #182 | 3.01-merge | batches notice inserts in feed order | |
| #181 | 3.01-merge | batches meter import acceptance | |
| #179 | 3.01-merge | cancels obsolete downloads; its edits to specs 009 and 010 need their owners | |
| #178 | 3.01-conditional | bounds excess CSV columns: if a row accepted before is now refused, 3.02 | |
| #177 | route-3.02 | paginates tables students and staff see | |

Tally: 3.01 25 (2 conditional), 3.02 4, 3.04 5, 3.05 1.

Not done by the agent, by instruction: comments on the routed PRs (task T009) and the reviews (task T010). They are A's.

## Defect gate at the release candidate

Not yet run: the release-candidate commit is the `main` commit that 3.05 deploys (C-9). Tasks T029 and T030.

| Row | Result | Evidence |
| --- | --- | --- |
| G-1 | NOT TESTED | release candidate not chosen |
| G-2 | NOT TESTED | release candidate not chosen |
| G-3 | NOT TESTED | release candidate not chosen |
| G-4 | NOT TESTED | release candidate not chosen |
| G-5 | NOT TESTED | release candidate not chosen |
| G-6 | NOT TESTED | RF-01, RF-02, RF-12 (High) still open until A reviews the branches and PRs |

## Verification run by the agent (not the release-candidate gate)

On `feat/s3-f19-refactor`, shared machine, no full `./mvnw verify` (by instruction):

| Check | Result |
| --- | --- |
| `./mvnw test` | PASS, 782 tests before the last two test classes; re-run after them, see the branch report |
| `spotbugs:check` | PASS, `BugInstance size is 0` with 40 exclusions |
| Spotless | PASS |
| ITs (28 classes): 14 Finance HTTP ITs; identity, audit, correction and audit-emission ITs; `OpenApiContentIT` | PASS, 142 tests |
| OpenAPI export vs `main` | JSON-equal (byte order of `CsrfToken` properties differs, RF-15) |
| `trace.py validate --strict` | PASS |
| `./mvnw verify`, Trivy image scan, `trace.py evidence --strict` | NOT TESTED locally; CI on the PR is the evidence |
