# S3-F19 — Code review and behaviour-preserving refactoring (full stack)

**Feature branch** `docs/s3-f19-code-review-refactor` · **Created** 2026-12-30 · **Revision** 1 (draft) · **Feature directory** `specs/019-s3-code-review-refactor/` · **Status** DRAFT. No AC is `ready`; every AC is `draft` until A answers [the ask sheet](#clarifications) and the answers are recorded in a Sprint 3 approval record.

**Input**: WBS 3.01, "Code Review & Refactoring" ([WBS] `2,3.01,`): deliverable "Pull Request refactor; Architecture update log", acceptance "Zero code defects; Codebase is easily operable, maintainable, and scalable". Sprint 3 goal: "Maintenance Operations + Release Candidate … Deployable release candidate" ([WBS] `1,3,Sprint 3:`).

**Owner** A, who owns 3.01 to 3.05 by the assignment relayed in [S3-01] `## Sprint 3 features`. [S3-01] is on PR #291, not yet merged; this spec cites it by path only.

3.01 reviews the whole codebase once, writes down every finding with a severity and a decision, fixes the ones that belong to 3.01 with refactors that change no behaviour, and keeps a log of every structural change. It turns "zero code defects" into checks a machine can run and a reviewer can count. In detail:

- a defined, measurable meaning of "zero code defects" for the release candidate;
- a review log of the codebase as it is on `main` (`dd1c2590`, 2026-12-30), with severities and dispositions;
- a decision for every open refactor-flavoured pull request (the `t3/` "10WH" PRs #177 to #241);
- a small set of behaviour-preserving refactors with measurable targets;
- an architecture update log for the changes 3.01 makes.

**Refactor means no business change.** A 3.01 change keeps every HTTP contract, response, error code, database schema, AC status and business rule as it is. A change that alters any of them is not a 3.01 change and goes to its owner (see [Routing](#routing-of-work-that-is-not-3-01)).

## Approval status

| Approval | Status | Evidence |
| --- | --- | --- |
| Assignment of 3.01 to A as S3-F19 | RELAYED DECISION (A, 2026-12-30), on PR #291 | [S3-01] `## Sprint 3 features` |
| How the speckit loop runs: stop at the ask sheet; purely technical parts that change no business behaviour may proceed | RELAYED DECISION | [S3-01] `**Decisions.**` |
| Approval of this specification (US/AC wording, scope, targets) | **NOT GIVEN**. All ACs `draft`. Clarifications C-1 to C-12 are draft assumptions pending A's confirmation | [Clarifications](#clarifications) |

Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification. No such record exists. This spec invents none.

## Scope

In scope (backend `backend/`, frontend `frontend/`, both, since 3.01 is "Fullstack" in [WBS]):

- running every automated quality check the repository already has, and recording the result;
- a manual review of the production code: duplicated code, oversized classes, dead code, leftover markers, static-analysis exclusions, dependency vulnerabilities, architecture-rule coverage;
- triage of open pull requests that refactor or tune code without a feature of their own;
- refactors with the targets in US-S3-F19-003, each proven behaviour-preserving;
- new ArchUnit rules or tests that lock in a refactor (they make checks stricter, never weaker);
- the architecture update log.

Out of scope:

- any business change, new endpoint, field, error code, table, column or index;
- fixing defects that change visible behaviour: 3.02, S3-F20 ([S3-01] `| 3.02 |`);
- load and performance targets ("1,000–3,000 concurrent students"): 3.04, S3-F22;
- user guides, Swagger and ERD/SRS updates: 3.03, S3-F21;
- deployment and hosting configuration: 3.05, S3-F23;
- editing anything under `backend/docs/` (source-locked, AGENTS.md rule 5), including `backend/docs/architecture.md`;
- editing `docs/traceability/registry.json` or `tools/` in this spec's PR; the proposed entries are in [registry.proposed-delta.json](registry.proposed-delta.json);
- weakening any gate: no new SpotBugs exclusion, CVE exception, `@Disabled` test, `eslint-disable` or `@ts-ignore`.

**Personas:**

- Reviewer (A, or a team member A names): runs the checks, writes and dispositions findings, approves refactor PRs.
- Maintainer (any team member): reads the review log and the architecture update log, and changes code without rediscovering known problems.
- Repository owner: merges PRs (constitution, Workflow, FE-07).

## Review baseline (`main` at `dd1c2590`, 2026-12-30)

These are measured facts the targets below start from. The commands are in [research.md](research.md#r-01-baseline-commands).

| # | Check | Result |
| --- | --- | --- |
| B-1 | SpotBugs (effort Max, threshold Medium) | **0** findings, with **50** `<Match>` baseline exclusions in `backend/spotbugs-exclude.xml`, all on Sprint 1 classes |
| B-2 | ESLint (`frontend/`) | **0** errors, **0** warnings; no `eslint-disable`, `@ts-ignore` or `@ts-expect-error` in `src/` |
| B-3 | Trace `validate --strict` | PASS |
| B-4 | Backend CI on the last merged PR (#286) | success. `backend-ci` runs on `pull_request` only, never on a push to `main` |
| B-5 | Frontend `npm audit` | production dependencies **0**; development dependencies **3 critical, 2 high, 2 moderate** (`vitest` 3.x and its `tinypool`, `@vitest/mocker`; `jsdom` 26 and `parse5`; `cross-spawn`; `minimatch`). Frontend CI runs no dependency audit |
| B-6 | Production Java size | 1,103 files, about 73,300 lines; 28 classes over 300 lines, 11 over 400 (largest `FinanceTariffController`, 519) |
| B-7 | Duplicated private helpers | `digest(` in 12 classes (11 in `finance`); `MessageDigest.getInstance("SHA-256")` in 16 Finance classes; `uuid(` path parsing in 13 (11 Finance controllers), `invalid(` 20, `text(` 17, `instant(` 11 |
| B-8 | Hard-coded business zone | `ZoneId.of("Asia/Ho_Chi_Minh")` in 18 classes (17 in `finance`, 1 in `notification`), although `platform.time.BusinessCalendar.DEFAULT_ZONE` exists |
| B-9 | Dead-code candidates | `SystemBootstrapJpaRepository` (no reference); `ReadBillingHandler`, `ReadTariffHandler` (referenced only by tests, carry F15 TRACE markers); `DmsSessionJpaRepository`, `RefreshTokenJpaRepository` (test-only references) |
| B-10 | Leftover markers | one `TODO(maintenance)` in `housing/domain/RoomStatus.java` (BR-RM-50/51, "Sprint 2") |
| B-11 | ArchUnit | 6 rule classes; boundary, cycle, framework-free domain, soft-delete and clock rules apply to all modules. No rule forbids a hard-coded zone |
| B-12 | Open refactor-flavoured PRs | 35 `t3/` PRs (#177 to #241) by one author, opened 27–29 Dec, none reviewed; 5 add Liquibase changesets (#184 to #187, #234) |

## User Scenarios & Testing

Each AC lists its basis, kind and sources. A source is cited as `[KEY] literal locator`; keys resolve in [Source keys](#source-keys). Kinds follow the registry. Every AC is `draft`.

### US-S3-F19-001 — Know, by running checks, that the release candidate has zero code defects (P1)

A maintainer can run a fixed list of checks and get a yes or no on "zero code defects", instead of an opinion.

- **Persona:** Reviewer
- **Independent test:** Check out the release-candidate commit and run the [defect gate](#defect-gate). Every row passes and the review log has no open High or Critical finding.
- **Sources:** [WBS] `2,3.01,` · [S3-01] `## Sprint 3 features`

#### AC-S3-F19-001-01 · Backend checks pass with zero findings · `draft`

Given the release-candidate commit, when `./mvnw verify` runs from a clean checkout, then formatting, unit tests, PostgreSQL integration tests, ArchUnit rules and SpotBugs (effort Max, threshold Medium) all pass, SpotBugs reports 0 findings, and no test is skipped or disabled.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Basis note:** C-1 defines "zero code defects" as this gate plus AC-001-02 to 001-06.
- **Sources:** [WBS] `Zero code defects` · [CONST] `CI MUST be reproducible from a clean checkout with` · [BAGENTS] `| Full check (Docker) |`

#### AC-S3-F19-001-02 · Frontend checks pass with zero lint findings · `draft`

Given the release-candidate commit, when `npm ci`, `npm run lint`, `npm run build` and `npm run test:ci` run in `frontend/`, then each succeeds, ESLint reports 0 errors and 0 warnings, and `src/` contains no `eslint-disable`, `@ts-ignore` or `@ts-expect-error`.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `Zero code defects` · [FAGENTS] `| CI-equivalent check |`

#### AC-S3-F19-001-03 · No known high or critical vulnerability with a fix · `draft`

Given the release-candidate commit, when the backend dependency scan, the container image scan and `npm audit` run, then there is no HIGH or CRITICAL vulnerability that has a fix, in production or in development dependencies, and no CVE exception was added.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** security
- **Basis note:** B-5: the frontend has 3 critical and 2 high development-dependency findings today, all with a fix. C-7 decides whether 3.01 upgrades them; if C-7 is answered "no", this AC is narrowed to production dependencies and the development findings become routed findings.
- **Sources:** [CONST] `CVE scanning remains enabled without non-applicability exceptions.` · [AGENTS] `never add a CVE exception or SpotBugs exclusion without a documented review`

#### AC-S3-F19-001-04 · Traceability gates pass · `draft`

Given the release-candidate commit and its CI run, when `trace.py validate --strict` and `trace.py evidence --strict` run with `--source-prefix backend/docs/`, then both pass and no AC changed status because of a 3.01 change.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** positive
- **Sources:** [CONST] `The gate is \`trace.py validate --strict\` and \`trace.py evidence --strict\``

#### AC-S3-F19-001-05 · No gate is weakened · `draft`

Given every 3.01 pull request, when its diff is compared with `main`, then it adds no SpotBugs exclusion, CVE exception, `@Disabled` or skipped test, `eslint-disable`, `@ts-ignore` or relaxed ArchUnit rule, and the count of `<Match>` entries in `backend/spotbugs-exclude.xml` is not higher than before the PR.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Sources:** [AGENTS] `Never weaken a CI gate` · [CONST] `It is forbidden to fake green tests, skip or disable failing tests to pass a gate`

#### AC-S3-F19-001-06 · No open high or critical review finding · `draft`

Given the review log at the release candidate, when its findings are counted by severity and state, then no Critical or High finding is open, and each open Medium or Low finding has a recorded reason and an owner.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Basis note:** Severity scale in C-1 and [research.md](research.md#r-02-severity-scale).
- **Sources:** [WBS] `Zero code defects`

### US-S3-F19-002 — Review the codebase once and record every finding (P1)

A maintainer finds every known code problem in one place, with a severity and a decision, and every open refactor PR has an answer.

- **Persona:** Reviewer, Maintainer
- **Independent test:** Open the review log. Each module of the backend and each feature folder of the frontend appears with the checks run on it; each finding has an ID, severity, location, disposition and owner; each `t3/` PR listed in B-12 has a disposition.
- **Sources:** [WBS] `Pull Request refactor` · [WBS] `Codebase is easily operable, maintainable, and scalable`

#### AC-S3-F19-002-01 · Cover every module and feature folder · `draft`

Given the codebase at the review commit, when the review is done, then the review log lists each backend module (`accommodation`, `application`, `finance`, `housing`, `identity`, `notification`, `occupancy`, `student`), `platform`, and each frontend feature folder, with the result of each review check in [research.md](research.md#r-03-review-checklist) for it.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `2,3.01,`

#### AC-S3-F19-002-02 · Give every finding a severity, disposition and owner · `draft`

Given a finding, when it is recorded, then it has an ID `RF-NN`, a severity (Critical, High, Medium, Low), a file and line or symbol, and exactly one disposition: fixed in 3.01 (with the PR), routed to another item or owner (with the item), or accepted (with the reason and who accepted it).

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `Zero code defects` · [CONST] `Every reported check is one of: **PASS**`

#### AC-S3-F19-002-03 · Decide every open refactor-flavoured PR · `draft`

Given each open pull request in B-12, when the triage is done, then the review log records one decision for it: review and merge under 3.01 (behaviour-preserving, no schema), route to 3.02, 3.04 or 3.05 (with the reason), or recommend closing (with the reason). A PR that adds a Liquibase changeset or changes visible behaviour is never merged under 3.01.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Basis note:** The proposed decisions are in [research.md](research.md#r-04-open-pr-triage), pending C-2.
- **Sources:** [WBS] `Pull Request refactor`

### US-S3-F19-003 — Remove duplication and dead code without changing behaviour (P2)

A maintainer changes a rule in one place, not twelve, and nothing a user, client or database sees changes.

- **Persona:** Maintainer
- **Independent test:** For each refactor PR, the exported OpenAPI document, the Liquibase changelog and the AC statuses are identical to `main`, and the full test suite passes with no test assertion changed.
- **Sources:** [WBS] `Codebase is easily operable, maintainable, and scalable`

#### AC-S3-F19-003-01 · Prove each refactor keeps behaviour · `draft`

Given any 3.01 refactor PR, when it is compared with `main`, then the exported OpenAPI document is byte-identical, no Liquibase changeset is added or changed, no AC changes status, no existing test assertion is changed or removed (tests change only to follow a moved or renamed symbol), and `./mvnw verify` and the frontend checks pass.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Sources:** [CONST] `Business behavior and schema are preserved.` · [AGENTS] `Never edit or delete an applied Liquibase changeset.`

#### AC-S3-F19-003-02 · One digest helper for Finance fingerprints · `draft`

Given the SHA-256 code in the 16 Finance classes listed in B-7 (research R-05), when their shared part (SHA-256 of the UTF-8 payload, lowercase hex, and the length-prefixed line encoding where a caller uses it) moves into one Finance helper, then each caller keeps its own payload prefix and field order and produces byte-identical digests for the same input, proven by a test with fixed inputs and expected hex values captured from the current code before the change, and hashing a whole string or byte array to lowercase SHA-256 hex is implemented once in `finance` (an incremental digest such as `ReadingImportRequestIdentity` may keep its own `MessageDigest`).

- **Basis:** TECHNICAL · **BR:** none · **Kind:** positive
- **Basis note:** These digests are stored as idempotency and request fingerprints. A changed byte would make a replayed request look like a different one, so the payload formats are not unified (research R-05).
- **Sources:** [WBS] `maintainable`

#### AC-S3-F19-003-03 · One path-identifier parser for Finance controllers · `draft`

Given the private `uuid(` helpers in the Finance controllers listed in B-7, when they are replaced by one shared parser, then a malformed or missing identifier gets the same HTTP status, error code and body as before on every affected route, proven by the existing HTTP tests plus one test per distinct error shape found.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Sources:** [WBS] `maintainable` · [BAGENTS] `Do not change an agreed field, enum or error code without updating the owning spec.`

#### AC-S3-F19-003-04 · One source for the business time zone · `draft`

Given the 18 classes in B-8, when they are changed to take the zone from `BusinessCalendar` (or its `DEFAULT_ZONE`), then no class outside `platform.time` calls `ZoneId.of` with a literal zone, an ArchUnit rule fails the build if one does, and the date and time results of the affected handlers are unchanged under the existing tests.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** positive
- **Sources:** [CONST] `ArchUnit tests MUST enforce these boundaries.` · [WBS] `maintainable`

#### AC-S3-F19-003-05 · Remove or justify dead code · `draft`

Given each dead-code candidate in B-9, when the review decides it, then it is either removed (with tests that only exercised it) or kept with a recorded reason in the review log. A class that carries a `TRACE` marker or a registry link is not removed without the owning feature's decision.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Basis note:** C-6: `ReadBillingHandler` and `ReadTariffHandler` belong to S2-F15 and are kept by default.
- **Sources:** [CONST] `Every evidence link MUST point to an existing repo-relative file` · [WBS] `maintainable`

#### AC-S3-F19-003-06 · Shrink the SpotBugs baseline · `draft`

Given the `EI_EXPOSE_REP` and `EI_EXPOSE_REP2` exclusions on records and value types in `backend/spotbugs-exclude.xml` (`MeResponse`, `AccountViewResult`, `CorrectionRequestRules$Checked`, `AuditEntry`, `AuditQuery$AuditView`), when those types copy their collections defensively, then at least 8 `<Match>` entries are removed, SpotBugs still reports 0 findings, and the JSON responses of the affected endpoints are unchanged.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** positive
- **Basis note:** The exclusion file's own comment: "DTO defensive copying can be addressed separately."
- **Sources:** [AGENTS] `New SpotBugs findings need a fix or a documented review, not a new exclusion.`

#### AC-S3-F19-003-07 · Clear leftover work markers · `draft`

Given the release candidate, when production code is searched for `TODO`, `FIXME`, `XXX` and `HACK`, then each hit is resolved, turned into a review-log finding with the marker pointing at it, or removed with a reason; the `RoomStatus` marker (B-10) is decided against the Sprint 2 maintenance rules without changing behaviour.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `maintainable`

### US-S3-F19-004 — Keep a log of structural changes (P2)

A maintainer can see, in one file, how the code's structure has moved away from `backend/docs/architecture.md` and why, without that locked source being edited.

- **Persona:** Maintainer
- **Independent test:** For each merged 3.01 PR, the log has an entry naming the PR, the structural change, the rule or test that now enforces it and the reason.
- **Sources:** [WBS] `Architecture update log`

#### AC-S3-F19-004-01 · Log every structural change · `draft`

Given a merged 3.01 pull request that moves, adds, merges or removes a class, package, shared helper or rule, when it is merged, then the architecture update log has an entry with the date, the PR, the change, the enforcing ArchUnit rule or test (or "none" with a reason) and the reason.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Basis note:** Location per C-3.
- **Sources:** [WBS] `Architecture update log`

#### AC-S3-F19-004-02 · Record drift from the locked architecture document · `draft`

Given `backend/docs/architecture.md` and the code at the review commit, when the review compares them, then each difference (a rule the document states that the code does not follow, or a structure the code has that the document does not describe) is a log entry, and the locked document is not edited.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** negative
- **Sources:** [AGENTS] `Do not edit BA sources under \`backend/docs/\` to make a test or check pass.` · [CONST] `Repository-state claims in design documents MUST be verified against the actual tree before use.`

### US-S3-F19-005 — Stop known problems from coming back (P3)

A maintainer who adds code gets told by the build if they bring back a problem 3.01 removed.

- **Persona:** Maintainer
- **Independent test:** In a scratch branch, add a class with a literal zone, a class over the size limit and a new duplicated `digest` helper: the build fails on each.
- **Sources:** [WBS] `Codebase is easily operable, maintainable, and scalable`

#### AC-S3-F19-005-01 · Ratchet class size · `draft`

Given the production classes over 400 lines at the review commit (B-6), when the build runs, then a test fails if any of them grows or if any other production class exceeds 400 lines; the list of allowed large classes can only shrink.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** boundary
- **Basis note:** C-8. The test lives in `backend/src/test`; it needs no tool change.
- **Sources:** [WBS] `scalable`

#### AC-S3-F19-005-02 · Propose the missing CI checks to the lead · `draft`

Given B-4 and B-5, when 3.01 ends, then a proposal for (a) running `backend-ci` on pushes to `main` and (b) failing frontend CI on a HIGH or CRITICAL production-dependency audit finding is recorded for the lead, with the change ready as a separate PR if the lead agrees. 3.01 does not change `.github/workflows/` without that agreement.

- **Basis:** TECHNICAL · **BR:** none · **Kind:** positive
- **Basis note:** C-5. CI is a shared asset.
- **Sources:** [AGENTS] `Never weaken a CI gate`

### How each AC is verified

The trace contract counts an AC as `implemented` only with a passing JUnit test method tagged with it. Several 3.01 ACs are about CI results, review records or PR decisions, which no JUnit test can prove. C-11 decides how they are closed.

| Verification | ACs |
| --- | --- |
| JUnit test tagged with the AC | 003-02, 003-03, 003-04, 003-06, 005-01 |
| CI run of the release-candidate commit (G-1 to G-5) | 001-01, 001-02, 001-03, 001-04, 001-05 |
| Review record checked by A (G9) | 001-06, 002-01, 002-02, 002-03, 003-01, 003-05, 003-07, 004-01, 004-02, 005-02 |

### Edge cases

- A refactor turns out to change behaviour (a digest differs, an error body differs): stop, revert that part, record a finding, and route it as a defect (3.02) or to the owning feature.
- A `t3/` PR conflicts with `main`: the decision is still recorded; resolving the conflict is the PR author's work.
- A check cannot run locally (Docker missing): it is NOT TESTED, never PASS; CI is the evidence.
- A finding is in code another feature is still changing (S2-F14, F15, F16 open PRs): route it to that feature instead of refactoring under it.
- SpotBugs reports a new finding after a dependency upgrade: fix it; no exclusion without a documented review.

## Requirements

### Functional requirements

- **FR-001** The [defect gate](#defect-gate) is the definition of "zero code defects" for 3.01.
- **FR-002** The review log covers every module and feature folder with the checks of research R-03.
- **FR-003** Every finding has an ID, severity, location, one disposition and an owner.
- **FR-004** Every open PR in B-12 has one recorded decision.
- **FR-005** Every 3.01 code change is behaviour-preserving as defined in AC-003-01.
- **FR-006** Duplicated `digest` and `uuid` helpers and literal zones are consolidated per AC-003-02 to 003-04.
- **FR-007** Every structural change and every drift from `architecture.md` is in the architecture update log.
- **FR-008** No gate is weakened; the SpotBugs baseline only shrinks.

### Defect gate

| # | Check | Pass when |
| --- | --- | --- |
| G-1 | `./mvnw verify` (clean checkout) | green; SpotBugs 0; no skipped test |
| G-2 | `npm ci && npm run lint && npm run build && npm run test:ci` | green; ESLint 0 errors, 0 warnings |
| G-3 | Trivy fs and image; `npm audit` | 0 fixable HIGH/CRITICAL |
| G-4 | `trace.py validate --strict`, `evidence --strict` | pass |
| G-5 | Weakening diff check (AC-001-05) | none |
| G-6 | Review log | 0 open High/Critical |

## Success criteria

- **SC-001** All six defect-gate rows pass on the release-candidate commit.
- **SC-002** 100% of backend modules and frontend feature folders appear in the review log.
- **SC-003** 100% of the 35 PRs in B-12 have a decision.
- **SC-004** Whole-value SHA-256-to-hex implementations in `finance` go from 15 to 1 (payload builders stay per caller); Finance controller `uuid` parsers from 11 to 1; literal zones outside `platform.time` from 18 to 0.
- **SC-005** SpotBugs `<Match>` entries go from 50 to 42 or fewer, with 0 findings.
- **SC-006** Frontend fixable HIGH/CRITICAL audit findings go from 5 to 0.
- **SC-007** Every merged 3.01 PR has an architecture-log entry.

## Routing of work that is not 3.01

| Kind of work | Goes to |
| --- | --- |
| Visible behaviour change, defect fix, UI change | 3.02 (S3-F20) |
| Performance under load, new index, query plan tuning with schema change | 3.04 (S3-F22), with a G6 schema re-check |
| Hosting, proxy, cache headers, deploy workflow | 3.05 (S3-F23) |
| Code inside a Sprint 2 feature still in progress | that feature's owner |

## Assumptions

- The review commit is `main` at `dd1c2590`; findings on later commits are added as they land.
- 3.01 has 2 story points over weeks 14–15 ([WBS] `2,3.01,`); the refactor list is kept small to fit (C-4).
- `t3/` PRs are reviewed, not rewritten; the author keeps ownership of their branch.
- A Sprint 3 approval record for this spec will be written after A answers; until then nothing here is `ready`.

## Clarifications

### Session 2026-12-30 (agent, draft assumptions pending A's confirmation)

The agent could not ask A interactively. Each answer below is the recommended option, used as a **draft assumption pending A's confirmation**. The questions are in `ask-s3-f19.md` at the main repository root (not committed).

- **C-1** Q: What does "zero code defects" mean? → A (draft, pending A's confirmation): the defect gate G-1 to G-6; Medium and Low review findings may stay open with a reason and an owner.
- **C-2** Q: What happens to the 35 `t3/` PRs? → A (draft, pending A's confirmation): 3.01 reviews them all and merges only the behaviour-preserving ones without schema change; visible behaviour changes go to 3.02, index and schema PRs to 3.04 with G6, the Caddy cache PR to 3.05 (research R-04).
- **C-3** Q: Where is the architecture update log? → A (draft, pending A's confirmation): `specs/019-s3-code-review-refactor/architecture-update-log.md`, because `backend/docs/` is source-locked.
- **C-4** Q: How large is the refactor scope? → A (draft, pending A's confirmation): AC-003-02 to 003-07 only; no splitting of large classes in 3.01 (the ratchet of AC-005-01 stops growth).
- **C-5** Q: Does 3.01 change CI? → A (draft, pending A's confirmation): no; it proposes the two checks to the lead as a separate PR.
- **C-6** Q: Remove `ReadBillingHandler` and `ReadTariffHandler`? → A (draft, pending A's confirmation): keep, record as accepted with S2-F15 as owner; remove only `SystemBootstrapJpaRepository` and test-only JPA repositories that no production code needs.
- **C-7** Q: Upgrade the vulnerable frontend development dependencies (major versions of `vitest` and `jsdom`) in 3.01? → A (draft, pending A's confirmation): yes, in one PR, with the frontend tests unchanged and green.
- **C-8** Q: Add the class-size ratchet test? → A (draft, pending A's confirmation): yes, limit 400 lines, current 11 classes allowed.
- **C-9** Q: What does "easily operable" add to 3.01? → A (draft, pending A's confirmation): nothing beyond the gate and logs; runbooks belong to 3.03 and health and deployment checks to 3.05. The "release candidate commit" is the `main` commit that 3.05 deploys to staging.
- **C-10** Q: Who reviews the 3.01 PRs, which an agent may draft? → A (draft, pending A's confirmation): A reviews each one as the authorized human (gate G9), the repository owner merges; an agent never approves its own PR.
- **C-11** Q: How are ACs closed that no JUnit test can prove (see [How each AC is verified](#how-each-ac-is-verified))? → A (draft, pending A's confirmation): register all 20; the 15 non-JUnit ACs are closed by A's recorded acceptance of the CI run or review record, linked through 3.04's `TC-S3` test cases if the checker supports that; until then they stay `in_progress` with the evidence in `review-log.md`, never `implemented` without evidence the checker accepts.
- **C-12** Q: Does gate G2 (design gate) apply to 3.01? → A (draft, pending A's confirmation): no, because 3.01 changes no behaviour and derives nothing from diagrams; the Sprint 3 approval record states this so the constitution's §VII entry condition is met explicitly.

## Source keys

| Key | Path | Category |
| --- | --- | --- |
| [WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` | CONFIRMED |
| [S3-01] | `backend/docs/reviews/sprint3/01-approval-record-s3.md` (PR #291, not yet on `main`) | RELAYED DECISION |
| [CONST] | `.specify/memory/constitution.md` | ENG |
| [AGENTS] | `AGENTS.md` | ENG |
| [BAGENTS] | `backend/AGENTS.md` | ENG |
| [FAGENTS] | `frontend/AGENTS.md` | ENG |
