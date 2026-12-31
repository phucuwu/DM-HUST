# Research: S3-F19 code review and refactoring

**Spec** [spec.md](spec.md) revision 1 · **Date** 2026-12-30 · **Review commit** `main` at `dd1c2590`

Every decision here is a proposal. Where it depends on a clarification, the clarification is named; all clarifications are draft assumptions pending A's confirmation.

## R-01 Baseline commands

How each row of the spec's review baseline was measured, so the numbers can be re-run at the release candidate. All from the repository root of a clean worktree.

| Row | Command | Result on `dd1c2590` | Status |
| --- | --- | --- | --- |
| B-1 | `cd backend && ./mvnw -B -DskipTests -Dspotless.check.skip=true compile spotbugs:check` | `BugInstance size is 0`, `BUILD SUCCESS`; `grep -c "<Match>" backend/spotbugs-exclude.xml` = 50 | PASS (local, 2026-12-30) |
| B-2 | `cd frontend && npm ci && npx eslint . -f json` | 0 errors, 0 warnings; `grep -rn "eslint-disable\|@ts-ignore\|@ts-expect-error" src` empty | PASS (local) |
| B-3 | `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` | `TRACE VALIDATION PASSED` | PASS (local) |
| B-4 | `gh run list --workflow backend-ci.yml`; `.github/workflows/backend-ci.yml` `on:` | last run on PR #286 success; trigger is `pull_request` only | PASS for #286; full `./mvnw verify` NOT TESTED locally (CI is the evidence) |
| B-5 | `cd frontend && npm audit --json`, `npm audit --omit=dev --json` | all: 3 critical, 2 high, 2 moderate; production: 0 | measured |
| B-6 | `find backend/src/main -name '*.java' -exec wc -l {} +` | 1,103 files, 73,356 lines; 28 > 300, 11 > 400 | measured |
| B-7 | `grep -rhoE "private static [^=;(]* ([a-zA-Z0-9_]+)\(" backend/src/main/java \| … \| uniq -c`; `grep -rn 'MessageDigest.getInstance' …/finance` | see spec | measured |
| B-8 | `grep -rln 'ZoneId.of("Asia/Ho_Chi_Minh")' backend/src/main` | 18 files | measured |
| B-9 | reference scan: for each production class without a Spring stereotype, files that name it | 1 unreferenced, 6 test-only (2 are `EnvironmentPostProcessor`s registered in `META-INF/spring.factories`, not dead) | measured; candidates only |
| B-10 | `grep -rnE "TODO\|FIXME\|XXX\|HACK" backend/src/main frontend/src` | 1 real marker (`RoomStatus.java:40`); 2 hits are `XXX` in a date pattern | measured |
| B-12 | `gh pr list --state open --search "head:t3/"` | 35 PRs | measured |

The container-image Trivy scan and `trace.py evidence --strict` run in CI only; they are NOT TESTED locally.

## R-02 Severity scale

| Severity | Meaning | Release candidate |
| --- | --- | --- |
| Critical | Wrong result, data loss, security hole, or a failing gate | must be fixed (or routed and fixed) |
| High | Likely defect, an unscanned or unenforced rule, a fixable HIGH/CRITICAL CVE | must be fixed or routed and fixed |
| Medium | Duplication or structure that makes a change error-prone; dead code | fix in 3.01 if in the refactor list, otherwise accept with a reason |
| Low | Style, naming, size without a concrete risk | accept with a reason, or fix opportunistically |

**Decision:** four levels, mapped to the defect gate G-6 (C-1). **Rationale:** matches how the gate is counted and how SpotBugs ranks. **Alternatives:** SpotBugs ranks 1–20 (too fine for manual findings); two levels (loses the "fix now" versus "accept" line).

## R-03 Review checklist

Each module and frontend feature folder gets each check, with PASS, a finding ID, or NOT TESTED with a reason.

1. Automated: SpotBugs, ArchUnit, Spotless, ESLint, TypeScript build, tests.
2. Duplication: private helpers repeated in three or more classes of a module.
3. Size: classes over 300 lines; methods over 60 lines.
4. Dead code: production symbols with no production reference.
5. Markers: `TODO`, `FIXME`, `XXX`, `HACK`, commented-out code.
6. Exclusions: SpotBugs `<Match>`, `@SuppressWarnings`, `@SuppressFBWarnings`, `eslint-disable`.
7. Time and randomness: literal zones, `now()` without a clock (already an ArchUnit rule).
8. Error mapping: controllers answer with the platform error envelope and agreed codes.
9. Dependencies: CVE scan results, unused dependencies in `pom.xml` and `package.json`.
10. Drift: structure versus `backend/docs/architecture.md` (read, never edited).

## R-04 Open PR triage

**Decision (C-2):** classify each `t3/` PR by what it changes. 3.01 merges only PRs that change no visible behaviour, no schema and no agreed contract, after review. **Rationale:** WBS 3.01 asks for "Pull Request refactor"; the constitution forbids business change in a refactor and requires G6 before a changeset. **Alternatives:** take all 35 into 3.01 (mixes schema and UX changes into a 2-point item); close all (throws away measured work).

All 35 are by one author, opened 27–29 Dec on an older `main`, and unreviewed. Many touch `docs/traceability/registry.json` and may conflict.

| PR | Area | Change | Proposed decision |
| --- | --- | --- | --- |
| #241 | backend | batch `ReviewDeadlineJob` writes | 3.01: review, merge if job results are unchanged |
| #240 | backend | pre-aggregate `PostedBalanceSql` | 3.01: review; Finance owner co-review |
| #239 | backend | skip idle notification polls | 3.01: review |
| #238 | backend | fewer auth-filter round trips; Argon2id outside the transaction | **security review first** (BR-AUTH-16); 3.01 only if session revocation timing is unchanged, otherwise 3.02 |
| #237 | backend | stream evidence integrity; hoist regexes | 3.01: review; overlaps AC-003-02, merge first or fold in |
| #236 | backend | one query for student home summary | 3.01: review |
| #235 | deploy | Caddy cache headers | route to 3.05 |
| #234 | backend | paginate invoice snapshot; **adds a changeset** | route to 3.04 (G6) |
| #230 | backend | room directory count without joins | 3.01: review |
| #229 | backend | page correction queue before join | 3.01: review |
| #228 | frontend | show three recent corrections, expand button | **visible change**: route to 3.02 |
| #226 | backend | ASCII email search skips translation | 3.01: review |
| #225 | frontend | read reason on submit | 3.01: review |
| #224 | frontend | no history reload after accepted correction | 3.01: review |
| #223 | backend | fewer byte-array copies on download | 3.01: review |
| #213 | frontend | defer date formatters; touches spec 011 | 3.01: review; spec edit needs spec 011 owner |
| #212 | frontend | memoize room creation dropdowns | 3.01: review |
| #211 | backend | debt CSV export memory | 3.01: review |
| #207 | backend | batch Finance publication writes | 3.01: review; Finance owner co-review |
| #203 | frontend | confirm building and room type from write response | 3.01: review |
| #193 | frontend | confirm room edits from saved response | 3.01: review |
| #192 | frontend | avoid re-render while typing | 3.01: review |
| #190 | backend | batch `overstayConflicts` reads | 3.01: review; S2-F14 owner co-review |
| #189 | backend | delivery outcome batching, stop DAILY_LIMIT/SMTP storms, pooled scheduler | **changes retry behaviour**: route to 3.02 with S2-F17 owner |
| #188 | frontend | fetch/CSRF timeouts, Web Lock deadlock fix | **defect fix with visible effect**: route to 3.02 |
| #187 | backend | Finance indexes; **changesets** | route to 3.04 (G6) |
| #186 | backend | core indexes; residency history as UNION; **changesets** | route to 3.04 (G6) |
| #185 | backend | batched audit lookup; partial indexes; **changesets** | route to 3.04 (G6) |
| #184 | backend | Notification/Student indexes, `pg_trgm`; **changesets** | route to 3.04 (G6; extension needs review) |
| #183 | frontend | replace recursive `Proxy` in `messages.ts`, cap leak | 3.01: review |
| #182 | backend | batch notice inserts in feed order | 3.01: review |
| #181 | backend | batch meter import acceptance | 3.01: review |
| #179 | frontend | cancel obsolete downloads; touches specs 009, 010 | 3.01: review; spec edits need owners |
| #178 | backend | bound excess CSV columns | check: if a row that used to be accepted is now refused it is behaviour, route to 3.02 |
| #177 | frontend | paginate occupancy and history tables | **visible change**: route to 3.02 |

Tally: 3.01 review 25 (two of them conditional: #238, #178), 3.02 4 (#228, #189, #188, #177), 3.04 5 (#184 to #187, #234), 3.05 1 (#235). Total 35.

## R-05 Refactor design

**Fingerprint hashing (AC-003-02).** Payload formats differ: some use length-prefixed lines (`ManageTariffHandler`, `ManageMeterReplacementHandler`, `ManageMonthResultReopenResourceHandler`), some plain newlines (`ManageMeterHandler`, `ManageEvidenceHandler`), one hashes incrementally (`ReadingImportRequestIdentity`), and the housing rent history adds a prefix to the hex. These digests are stored and compared on replay. **Decision:** extract only the primitive (`sha256Hex(String)`, `sha256Hex(byte[])`) and, separately, the length-prefixed line builder, into one Finance class in `modules.finance.domain` (plain JDK, framework-free). Each caller keeps its prefix and field order. Golden tests capture current hex values first. Housing keeps its single copy (one module, one copy). **Alternatives:** one `platform` helper (crosses into platform for a Finance concern; not needed for one housing copy); unify payload formats (breaks stored fingerprints).

**Path and body identifiers (AC-003-03).** Eleven controllers repeat the same UUID regex and throw their own `invalid(field)`. Variants: path value (non-null), nullable query value (`FinanceEvidenceController`), JSON-node value via `text(node, field)`. **Decision:** one helper class in `modules.finance.api` (not a controller, so the naming rule does not apply) with the precompiled pattern and the existing `DomainException.validation(... "INVALID", "Invalid <field>.")` shape. Before the change, confirm each controller's `invalid` builds the same error; a controller whose shape differs keeps its own. **Alternatives:** Spring converter for `UUID` path variables (changes the error from the agreed validation envelope to a framework 400).

**Business zone (AC-003-04).** `BusinessCalendar` is a bean with `zone()` and `DEFAULT_ZONE`. Static formatters (`DateTimeFormatter...withZone(VIETNAM)`) cannot take a bean. **Decision:** static uses take `ZoneId.of(BusinessCalendar.DEFAULT_ZONE)` through one constant; instance code takes `calendar.zone()` where the class already has the calendar. New ArchUnit rule: no `ZoneId.of(String)` call outside `platform.time` except with that constant (implemented as "no call to `ZoneId.of` outside `platform.time`", with the constant exposed as a `ZoneId`). **Alternatives:** leave literals (the zone could silently diverge if configured).

**Defensive copies (AC-003-06).** Records with `List`/`Set` components copy in the compact constructor (`List.copyOf`) and return the stored immutable copy. `List.copyOf` rejects `null` elements; confirm none of the affected callers pass `null` before changing. JSON output is unchanged because order and content are kept.

**Class-size ratchet (AC-005-01).** A JUnit test in `backend/src/test/java/vn/edu/hust/dmhust/architecture/` counts lines of each production source file and compares with an allow-list file in test resources holding the 11 current classes and their current sizes. **Alternatives:** Checkstyle `FileLength` (new tool and CVE review); PMD (same).

## R-06 Architecture update log location

**Decision (C-3):** `specs/019-s3-code-review-refactor/architecture-update-log.md`. **Rationale:** `backend/docs/` is source-locked; root `docs/` holds traceability only (constitution, TRC-LAYOUT option B); the spec folder is the feature's own. **Alternatives:** `backend/README.md` section (mixes operations with history); a new file under `backend/docs/` (needs a source-lock change by the lead).

## R-07 Findings already known from the baseline

These seed the review log (T00x in tasks). Severity per R-02, proposed.

| ID | Finding | Severity | Proposed disposition |
| --- | --- | --- | --- |
| RF-01 | `backend-ci` never runs on `main`; two green PRs can merge into a red `main`, and `main` deploys | High | propose to lead (AC-005-02, C-5) |
| RF-02 | Frontend dependencies are not scanned in CI; 3 critical, 2 high development findings | High | upgrade in 3.01 (C-7); propose CI audit to lead |
| RF-03 | SHA-256 hex code repeated in 15 Finance classes | Medium | fix, AC-003-02 |
| RF-04 | UUID parsing repeated in 11 Finance controllers; regex compiled per call | Medium | fix, AC-003-03 |
| RF-05 | Literal business zone in 18 classes | Medium | fix, AC-003-04 |
| RF-06 | 50 SpotBugs baseline exclusions; ≥ 8 removable by defensive copies | Medium | fix, AC-003-06 |
| RF-07 | `SystemBootstrapJpaRepository` unreferenced | Low | remove, AC-003-05 |
| RF-08 | `ReadBillingHandler`, `ReadTariffHandler` reachable only from tests | Low | accept, owner S2-F15 (C-6) |
| RF-09 | `DmsSessionJpaRepository`, `RefreshTokenJpaRepository` referenced only by tests | Low | check, then remove or accept |
| RF-10 | `TODO(maintenance)` in `RoomStatus` still says "Sprint 2" | Low | decide, AC-003-07 |
| RF-11 | 11 production classes over 400 lines (Finance controllers and handlers lead) | Low | ratchet only (C-4, C-8) |
| RF-12 | 35 unreviewed `t3/` PRs | High | triage, R-04 |
