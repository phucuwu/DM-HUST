# S3-F22 — System test, load test and user acceptance test

**Feature branch** `docs/s3-f22-system-acceptance-test` · **Created** 2026-12-30 · **Revised** 2026-12-30 (revision 2: A's answers, record S3-02) · **Feature directory** `specs/022-s3-system-acceptance-test/` · **Status** ACCEPTED by A (record S3-02): all 23 ACs `ready`; every clarification and recommended option of the ask sheet confirmed as written.

**Input**: WBS 3.04, "System test and Acceptance test". Deliverable: "Test execution report; k6/JMeter load test results; UAT report". Acceptance: "Pass rate exceeds 95%; Handles 1,000–3,000 concurrent students (minor latency); Passed UAT" ([WBS] `2,3.04,`). The still-open Sprint 2 item WBS 2.09 ("Test registration, allocation, billing and payments; review Sprint 2", acceptance "Registration-to-payment passes", [WBS] `2,2.09,`) overlaps and is related below ([Relation to WBS 2.09](#relation-to-wbs-209)).

**Owner** A, by delegation: record S3-01 assigns WBS 3.01 to 3.05 to A and maps 3.04 to S3-F22 in this folder ([S3-01] `| 3.04 | System test and Acceptance test | S3-F22 |`). Record S3-01 is on `main` (#291).

The release candidate of Sprint 3 must show, with executed evidence, that the dormitory system works end to end, holds the expected student load, and is accepted by its users. In detail:

- **system tests** that drive the whole student journey through the public HTTP interface, from self-registration to clearance, against a real database;
- a **test execution report** for one named release-candidate commit, with a pass rate computed by a stated rule;
- a **load test** that holds 1,000 and then 3,000 concurrent students with stated latency and error thresholds, on a stated machine;
- a **user acceptance test (UAT)** run by people in each role, with a script, recorded outcomes and a human sign-off.

S3-F22 tests behaviour that other features own. It changes no business rule, endpoint, schema or permission. A defect found here is reported to its owner (and to WBS 3.02, S3-F20); it is not fixed in this feature.

## Approval status

| Approval | Status | Evidence |
| --- | --- | --- |
| Assignment of 3.04 to A as S3-F22 | RELAYED DECISION (A, 2026-12-30) | [S3-01] `## Sprint 3 features` |
| Speckit loop stops at an ask sheet; implementation waits for A's answers | RELAYED DECISION (A) | [S3-01] `| How is the speckit loop run` |
| Staging platform Render + Neon for 3.05 | RELAYED DECISION (A) | [S3-01] `| 3.05 staging platform? |` |
| Sprint 3 runs in parallel with the open Sprint 2 items | RELAYED DECISION (A) | [S3-01] `| Sprint 2 is not closed.` |
| This specification (US/AC wording, thresholds, load profile, pass-rate rule, UAT form) and answers Q-1 to Q-16 | **ACCEPTED** by A as PO/lead delegate: "tôi đồng ý tất cả phương án đề xuất"; Q-13: kickoff merged (#291), G2 not applicable; G4 for all 23 ACs | [S3-02] `## Effect` · [S3-02] `### Sheet S3-F22 (3.04 System and acceptance test)` |

Under constitution §IX an AC becomes `ready` only with an `approval_ref` to a recorded human decision on this specification; here that decision is record S3-02. An agent never fills a UAT outcome or a sign-off.

## Clarifications

### Session 2026-12-30

The agent could not ask A during this session and adopted each recommended option as a draft assumption. **A confirmed every one as written** in record S3-02 ("tôi đồng ý tất cả phương án đề xuất").

- Q: Where does the load test of record run, given that the free staging tier (Render Free + Neon Free) cannot hold 3,000 concurrent students? → A (confirmed, S3-02, Q-1): on A's machine, with the application and PostgreSQL in containers limited to 4 vCPU and 8 GiB in total and k6 on the host outside those limits, as in the precedent of record 29 (its Q-11); staging gets only a smoke load of at most 50 VUs, reported separately and never as 3.04's result.
- Q: What latency and error figures define "minor latency"? → A (confirmed, S3-02, Q-2): the threshold table under US-S3-F22-003 (reads p95 ≤ 500 ms at 1,000 VUs and ≤ 1,500 ms at 3,000 VUs; errors < 1%; sign-in p95 ≤ 3 s).
- Q: What is "pass rate exceeds 95%" computed over? → A (confirmed, S3-02, Q-3): over a catalogue of the system test cases plus one AC-level case per AC in the release scope (default: S1 and S2 ACs that are `ready`, `in_progress` or `implemented` at the release-candidate freeze); BLOCKED, SKIPPED and NOT RUN count as not passed; strictly above 95% and every critical case PASS; the full CI suite is a separate precondition. Only the system cases alone (about 15) would make one failure drop the rate below 95%, and all CI test methods (about 1,700 links) would hide a missing feature.
- Q: Who signs "Passed UAT", and who takes part? → A (confirmed, S3-02, Q-5): the PO signs; at least one team member per role takes part; neither is an agent.
- Q: How does S3-F22 relate to the open Sprint 2 item 2.09? → A (confirmed, S3-02, Q-6): S3-F22 absorbs 2.09's test part (registration-to-payment journey, race and billing tests); 2.09's review notes and v0.2 demo stay with the lead; 2.09 keeps its own row.

Further questions beyond the five-question limit (environment details, seeding, tool location, payment and billing-route dependencies, UI coverage, staging host, kickoff merge, 4.1 overlap) are listed as Q-4 and Q-7 to Q-16 in the ask sheet and under [Open items and blockers](#open-items-and-blockers).

## Scope

In scope:

- system-test journeys over the public HTTP API, with full security (cookies, CSRF, roles), on a fresh PostgreSQL database;
- the catalogue of system test cases and the rule that turns their outcomes into a pass rate;
- the test execution report for one release-candidate commit;
- the load-test profile, its scripts, its seed data, its environment and its report;
- the UAT plan, script, participant list, outcome sheet and sign-off form (empty templates; humans fill them);
- the evidence package that WBS 2.09's acceptance ("Registration-to-payment passes") can cite.

Out of scope:

- fixing defects (owners, and WBS 3.02 / S3-F20);
- new endpoints, fields, enums, schema or permissions. A journey step whose endpoint does not exist on the release-candidate commit is BLOCKED, never simulated;
- the Sprint 2 review notes and the v0.2 demo of WBS 2.09 (lead / Scrum, see [Relation to WBS 2.09](#relation-to-wbs-209));
- the final acceptance and final demonstration of WBS 4.1 (week 16), which may reuse this UAT's material;
- provisioning hosting accounts or secrets (A, per [S3-01]); the staging deployment itself (WBS 3.05, S3-F23);
- browser automation of the frontend (not in the repository; Q-10).

**Personas:**

- Tester (A or a delegate): runs the system tests and the load test, writes the execution report.
- UAT participant: a person acting as Student, Accommodation Staff, Housing Manager, Finance Staff or System Administrator, who executes the UAT script and records outcomes.
- UAT signer: the person who accepts the UAT on behalf of the product owner (Q-5).
- Simulated student: a load-test virtual user acting as a signed-in Student.

## Source status

| Source | Category | Use |
| --- | --- | --- |
| [WBS] Sprint plan CSV, rows 3.04, 2.09, 4.1 | CONFIRMED | Deliverable, acceptance, overlap |
| [S3-01] Sprint 3 approval record | RELAYED DECISION (A) | Owner, feature ID, loop, staging platform |
| [S3-02] Sprint 3 record of A's answers | RELAYED DECISION (A) | Acceptance of this spec, Q-1 to Q-16, G4 |
| [CONST] Constitution v2.4.0 §VII, §VIII, §IX | `[ENG]` | PASS / BLOCKED / NOT TESTED; no faked green; no self-approval |
| [BENCH] S2-F15 15k-invoice benchmark §10 | Evidence (A's machine run, 2026-12-30) | Reference environment precedent, dataset size |
| [REC29] Sprint 2 record 29, Q-11 | RELAYED DECISION (Lead + A) | "Máy A, A đo": A's machine is the reference environment |
| [RECON] Sprint 2 source reconciliation | CONFIRMED (lead) | Journey business rules (allocation, billing, payment, clearance) |
| Feature specs 002, 003, 012 to 017 | Varies per AC | Expected outcomes of each journey step; S3-F22 cites, never restates |

No BR is created or restated here. The ACs have basis `WBS` (row 3.04 or 2.09) or `DECISION` (S3-01) with `br_ids: []`. The business assertions inside each journey step are owned by the cited feature ACs.

## User Scenarios & Testing

Kinds follow the registry: `positive`, `negative`, `security`, `boundary`, `concurrency`. Every AC is `ready` (approval: [S3-02] `## Effect`). "Depends on" names work that must exist before the AC can pass; "Confirmed" names the answer that fixed a choice.

### US-S3-F22-001 — Verify the end-to-end student journey as a system test (P1)

As the Tester, I run the whole dormitory journey through the public interface on a fresh database, so the release candidate is shown to work across modules, not only module by module.

- **Persona:** Tester
- **Independent test:** On a clean checkout of the release-candidate commit, start the system-test suite. It creates its own data, drives journeys J1 and J2 over HTTP and reports each step PASS, FAIL or BLOCKED.
- **Sources:** [WBS] `2,3.04,` · [WBS] `2,2.09,`

**Journeys** (each step cites the owning feature; expected results are that feature's ACs):

| Step | J1 registration-to-payment | Owner |
| --- | --- | --- |
| J1.1 | Student self-registers, signs in, submits the profile with evidence | S1-F02, S1-F03 |
| J1.2 | Accommodation Staff approves the profile | S1-F03 / S2-F12 |
| J1.3 | Accommodation Staff publishes an intake; the student submits an application | S2-F13 |
| J1.4 | Staff approves the application; the ranked queue allocates a bed under the published cutoff | S2-F13, S2-F14 |
| J1.5 | Staff checks the student in | S2-F14 |
| J1.6 | Finance records readings, runs month-end billing; one invoice is issued for the student-month | S2-F15 |
| J1.7 | Student reads the own invoice and submits a payment claim | S2-F16 (not on `main`) |
| J1.8 | Finance confirms the bank receipt; posted debt falls to zero | S2-F16, S2-F15 |
| J1.9 | Student has one notice per recorded outcome of J1.3 to J1.8 | S2-F17 |

| Step | J2 departure and clearance (continues from J1.5) | Owner |
| --- | --- | --- |
| J2.1 | Billing issues an invoice; the student checks out; capacity is released | S2-F14, S2-F15 |
| J2.2 | Clearance stays not cleared while posted debt is positive, also with a pending claim | S2-F14 |
| J2.3 | After the receipt is confirmed, clearance becomes cleared | S2-F14, S2-F16 |

#### AC-S3-F22-001-01 · Registration-to-payment journey passes · `ready`

Given a fresh database with only the bootstrap administrator and the journey's staff accounts, when the system-test suite drives J1.1 to J1.8 through the public HTTP API with session cookies and CSRF, then every step returns the outcome its owning AC defines and the next step can proceed from the recorded state, with no direct database write between steps. A step done by a scheduled job (ranking, notice feed, clearance) is triggered through that job's own entry point, because it has no route by design; a staff or student action without a route is BLOCKED (AC-001-07).

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Basis note:** 3.04 "System test"; 2.09 "Registration-to-payment passes".
- **Depends on:** S2-F16 payment routes (OPEN-2) and the billing-batch routes of S2-F15 (OPEN-7) on the release-candidate commit
- **Sources:** [WBS] `2,3.04,` · [WBS] `2,2.09,`

#### AC-S3-F22-001-02 · Departure is separate from financial clearance · `ready`

Given a checked-in student with an issued, unpaid invoice, when the student checks out and then a payment claim is submitted but not confirmed, then capacity is released at checkout, clearance stays not cleared, and it becomes cleared only after Finance confirms a receipt that brings posted debt to zero.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Basis note:** The rule is owned by S2-F14 ([RECON] RES-Q03 to RES-Q05); this AC checks it across modules.
- **Depends on:** OPEN-2, OPEN-7
- **Sources:** [WBS] `2,3.04,` · [RECON] `| Billing and payments |`

#### AC-S3-F22-001-03 · Each journey outcome reaches its owner exactly once · `ready`

Given the journey steps that ran for student S (J1, J2) and a second student T who takes no part, when the notification feed job has run, then S has exactly one notice for each in-scope outcome those steps recorded, and T has none. Steps that did not run keep their own BLOCKED outcome.

- **Basis:** WBS · **BR:** none · **Kind:** security
- **Sources:** [WBS] `2,3.04,`

#### AC-S3-F22-001-04 · Another student cannot see the journey's records · `ready`

Given student T signed in, when T requests S's profile, application, assignment, invoice, claim and notices by identifier at each journey step, then every request is refused in the way the owning feature defines (403 or 404, no record content), and S's records are unchanged.

- **Basis:** WBS · **BR:** none · **Kind:** security
- **Sources:** [WBS] `2,3.04,`

#### AC-S3-F22-001-05 · The journey invoice reconciles · `ready`

Given the journey's fixed tariff, rent, readings and check-in date, when the month's invoice is issued, then its total equals the amount computed by hand in the test's expected-values table (rent for billable nights plus the student's share of room utilities), and after the receipt the student's posted balance is zero.

- **Basis:** WBS · **BR:** none · **Kind:** boundary
- **Basis note:** 2.09 "billing tests"; the billing rules are owned by S2-F15.
- **Depends on:** OPEN-2, OPEN-7
- **Sources:** [WBS] `2,2.09,` · [RECON] `| Billing and payments |`

#### AC-S3-F22-001-06 · The last bed goes to one student only · `ready`

Given one free bed and two approved applications ranked for it, when both allocations are attempted concurrently through the public API, then exactly one assignment exists for that bed, the other application is not allocated to it, and the room never exceeds its capacity.

- **Basis:** WBS · **BR:** none · **Kind:** concurrency
- **Basis note:** 2.09 "race tests". Run on real PostgreSQL ([CONST] §V).
- **Sources:** [WBS] `2,2.09,`

#### AC-S3-F22-001-07 · A missing step is BLOCKED, not passed · `ready`

Given a journey step whose route or job does not exist on the release-candidate commit, when the suite reaches it, then that step and every later step that depends on it are reported BLOCKED with the missing item named, and none is counted as passed.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Basis note:** [CONST] §VIII: a skip is never a pass.
- **Sources:** [CONST] `### VIII. Scope Control and Learning Loop`

### US-S3-F22-002 — Report test execution with a pass rate (P1)

As the Tester, I produce one report for one release-candidate commit that lists every planned system test case and its outcome, and computes the pass rate by a stated rule, so "pass rate exceeds 95%" can be checked by anyone.

- **Persona:** Tester
- **Independent test:** From the JUnit/Vitest XML of one run, the registry and the test catalogue, regenerate the report; the counts and the rate match.
- **Sources:** [WBS] `2,3.04,`

#### AC-S3-F22-002-01 · The report names its run · `ready`

Given a release-candidate run, when the report is produced, then it states the commit SHA, the date, the environment, the commands run, and the source XML files, and every outcome in it comes from those files or from a recorded manual result with its executor named.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `2,3.04,` · [CONST] `### IX. Executable Bidirectional Requirements Traceability`

#### AC-S3-F22-002-02 · Pass rate rule · `ready`

Given the run's test catalogue, made of (a) the system test cases of US-S3-F22-001 and (b) one AC-level case for each AC in the agreed release scope, when the pass rate is computed, then it is (cases with outcome PASS) ÷ (all cases in the catalogue). An AC-level case is PASS only if at least one test is linked to that AC and every linked test passed in the run's JUnit or Vitest XML; with no linked test it is NOT RUN. The critical cases are every system case of J1 and J2 and the AC-level case of every in-scope AC of kind `security`. FAIL, BLOCKED, SKIPPED and NOT RUN count in the denominator and never in the numerator. 3.04's acceptance is met only if the rate is strictly greater than 95% **and** no case marked critical has an outcome other than PASS. ACs outside the release scope (`blocked`, `deferred`, `superseded`, `draft` at the freeze, by default) are listed in the report as known gaps with their count.

- **Basis:** WBS · **BR:** none · **Kind:** boundary
- **Confirmed:** denominator and critical rule (Q-3) ([S3-02] `## Effect`)
- **Sources:** [WBS] `Pass rate exceeds 95%`

#### AC-S3-F22-002-03 · The CI suite is a precondition, not the rate · `ready`

Given the release-candidate commit, when the report is produced, then the full CI suite (`./mvnw verify`, frontend lint/build/tests, `trace.py validate --strict`) is recorded as PASS on that commit, or the report states 3.04's acceptance as not met.

- **Basis:** WBS · **BR:** none · **Kind:** negative
- **Basis note:** CI already fails on any failing test, so it cannot carry a 95% rate; it is a gate before the rate.
- **Sources:** [WBS] `2,3.04,` · [CONST] `### VII. Quality and Independent Challenge`

#### AC-S3-F22-002-04 · No failure is hidden · `ready`

Given any case with outcome FAIL, when the report is produced, then the case links to a defect entry with severity and owner, and no test was disabled, skipped, re-tagged or weakened between the run and the report to raise the rate.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Sources:** [CONST] `It is forbidden to fake green tests`

#### AC-S3-F22-002-05 · Benchmarks run outside CI are reported · `ready`

Given the `performance`-tagged benchmarks excluded from the default build, when the report is produced, then each one is listed with its figure and target from a run on the reference environment, or as NOT TESTED with the reason.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `2,3.04,` · [BENCH] `## 10. Reference run on A's machine (2026-12-30)`

### US-S3-F22-003 — Show the system holds 1,000 to 3,000 concurrent students (P1)

As the Tester, I run a scripted load of simulated students against the release candidate on a stated machine, so "handles 1,000–3,000 concurrent students (minor latency)" is a measured result, not a claim.

- **Persona:** Tester, simulated students
- **Independent test:** Seed the load dataset, run the k6 scenario, and read the summary: the thresholds pass or fail by themselves.
- **Sources:** [WBS] `Handles 1,000`

**Load profile (confirmed, Q-2, Q-4, record S3-02):**

| Item | Proposal |
| --- | --- |
| Tool | k6 (scripted JavaScript, thresholds checked by the tool) |
| Concurrent students | Virtual users (VUs), each a distinct seeded Student account with its own session |
| Ramp | 0 → 1,000 VUs in 5 min; hold 10 min; 1,000 → 3,000 VUs in 10 min; hold 15 min; down in 2 min (42 min) |
| Sign-in | Once per VU at its start (spread over the ramp); session reused; token refresh as the client does |
| Think time | uniform random 3 to 10 s between requests (about 460 requests/s at 3,000 VUs) |
| Student mix | home 25%, notices list 20%, own room assignment 10%, own invoices 15%, own applications 10%, own profile 5%, mark notice read 5%, own invoice detail 10% |
| Staff mix | 20 extra VUs: Finance debt report page and Accommodation application list, think time 10 to 30 s |
| Burst scenario (separate run) | 1,000 VUs submit one application each to an open intake within 5 min |

**Thresholds ("minor latency"), confirmed Q-2:**

| Stage | Read p95 | Read p99 | Write p95 | Sign-in p95 | Error rate |
| --- | --- | --- | --- | --- | --- |
| Hold at 1,000 VUs | ≤ 500 ms | ≤ 1,000 ms | ≤ 1,000 ms | ≤ 3,000 ms | < 1% |
| Hold at 3,000 VUs | ≤ 1,500 ms | ≤ 3,000 ms | ≤ 2,000 ms | ≤ 3,000 ms | < 1% |

An error is a transport failure, a timeout (30 s) or a status the step does not expect. An expected 4xx (for example 409 on a repeated application) is not an error.

#### AC-S3-F22-003-01 · Hold 1,000 concurrent students · `ready`

Given the load dataset and the reference environment, when 1,000 VUs follow the profile for the 10-minute hold, then every threshold of the 1,000-VU row passes.

- **Basis:** WBS · **BR:** none · **Kind:** boundary
- **Confirmed:** Q-1, Q-2, Q-4 ([S3-02] `## Effect`)
- **Sources:** [WBS] `Handles 1,000`

#### AC-S3-F22-003-02 · Hold 3,000 concurrent students with minor latency · `ready`

Given the same run, when 3,000 VUs follow the profile for the 15-minute hold, then every threshold of the 3,000-VU row passes, and no request fails because the server ran out of connections, memory or threads.

- **Basis:** WBS · **BR:** none · **Kind:** boundary
- **Confirmed:** Q-1, Q-2, Q-4 ([S3-02] `## Effect`)
- **Sources:** [WBS] `Handles 1,000`

#### AC-S3-F22-003-03 · Data stays correct under load · `ready`

Given a completed load run including the burst scenario, when the database is checked afterwards, then no room exceeds capacity, each student has at most one application per intake, each student-month has at most one original invoice, notice counts match recorded outcomes, and the server log has no unhandled error.

- **Basis:** WBS · **BR:** none · **Kind:** concurrency
- **Sources:** [WBS] `2,3.04,`

#### AC-S3-F22-003-04 · The environment is stated and reproducible · `ready`

Given a load report, when it is read, then it states the machine, CPU and memory limits of the application and database containers, the load generator's location, the settings that differ from defaults (for example the connection pool size), the commit SHA, the dataset seed, and the raw k6 summary; and a figure from any other environment is not used as 3.04's result.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Confirmed:** Q-1 (environment) ([S3-02] `## Effect`)
- **Sources:** [WBS] `2,3.04,` · [REC29] `| Q-11 / Q08 Reference environment`

#### AC-S3-F22-003-05 · Synthetic, deterministic seed data · `ready`

Given an empty database at the release-candidate schema, when the load dataset is seeded, then it contains only synthetic people (3,000 Active Students with approved profiles, their assignments, five months of invoices and notices), is identical for the same seed, takes passwords from the environment, and is never loaded into a database that holds real people's data. The seed is test-fixture data written into a throwaway `*_load` database, as the integration tests' fixtures are; it is not an account-creation path of the product and runs in no deployed profile (constitution §III: Student accounts are created only by self-registration; no other bootstrap path).

- **Basis:** WBS · **BR:** none · **Kind:** security
- **Confirmed:** Q-8 (seeding method) ([S3-02] `## Effect`)
- **Sources:** [WBS] `2,3.04,` · [CONST] `### III. Security, Data Ownership and Least Privilege`

#### AC-S3-F22-003-06 · Security controls stay on under load · `ready`

Given the load run, when it is configured, then authentication, CSRF, session checks, password hashing parameters and rate limits are the release candidate's own; none is disabled or lowered to reach a threshold, and a threshold missed for that reason is reported as missed.

- **Basis:** DECISION · **BR:** none · **Kind:** security
- **Sources:** [CONST] `weaken security to make a test pass`

### US-S3-F22-004 — Accept the release candidate with its users (P2)

As the UAT signer, I have people in each role run a written script on the release candidate and record what happened, so "Passed UAT" is a signed human decision based on recorded outcomes.

- **Persona:** UAT participants, UAT signer, Tester (organiser)
- **Independent test:** Give the script and the outcome sheet to one participant per role; each records outcomes; the signer reads the summary and signs or refuses.
- **Sources:** [WBS] `Passed UAT`

#### AC-S3-F22-004-01 · A script per role · `ready`

Given the release candidate, when the UAT script is prepared, then it has scenarios for Student, Accommodation Staff, Housing Manager, Finance Staff and System Administrator; each scenario has an ID, its preconditions and test data, numbered steps, the expected result, the owning AC IDs, and a critical flag.

- **Basis:** WBS · **BR:** none · **Kind:** positive
- **Sources:** [WBS] `UAT report`

#### AC-S3-F22-004-02 · Outcomes are recorded by the participant · `ready`

Given a UAT session, when a participant executes a scenario, then the participant (not the Tester, not an agent) records PASS, FAIL or BLOCKED, the date, and for FAIL or BLOCKED a note; each FAIL becomes a defect entry with severity.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Sources:** [CONST] `MUST NOT approve its own requirement or fabricate an approval or review ID.`

#### AC-S3-F22-004-03 · Passed UAT rule and sign-off · `ready`

Given all UAT outcomes, when the signer decides, then "Passed UAT" is recorded only if every critical scenario is PASS and no Critical or High defect from UAT is open, and the sign-off form carries the signer's name, role, date, the commit SHA tested and the decision (accepted, accepted with conditions, refused).

- **Basis:** WBS · **BR:** none · **Kind:** boundary
- **Confirmed:** Q-5 (signer, participants), Q-12 (environment) ([S3-02] `## Effect`)
- **Sources:** [WBS] `Passed UAT`

#### AC-S3-F22-004-04 · A role without screens is not faked · `ready`

Given a UAT scenario whose screens are not on the release candidate, when the session reaches it, then it is recorded BLOCKED with the missing screen named, and it is not replaced by an API call presented as a UI acceptance.

- **Basis:** DECISION · **BR:** none · **Kind:** negative
- **Confirmed:** Q-11 (UI coverage) ([S3-02] `## Effect`)
- **Sources:** [CONST] `A skip is never a pass.`

#### AC-S3-F22-004-05 · UAT uses synthetic data · `ready`

Given the UAT environment, when it is prepared, then it holds only synthetic accounts and records, participants use accounts created for UAT, and no real student's personal data is entered.

- **Basis:** WBS · **BR:** none · **Kind:** security
- **Sources:** [WBS] `2,3.04,`

### Edge Cases

- The S2-F15 billing-batch routes are not merged by the release candidate: J1.6 and every later billing step are BLOCKED; they are not replaced by a call to the internal billing handler (OPEN-7).
- S2-F16 (payments) is not merged by the release candidate: J1.7, J1.8, J2.3 and AC-001-01/-02 are BLOCKED; the pass rate counts them as not passed (OPEN-2).
- A month-end billing step needs a date after the month: the system test runs with a controlled clock in the test profile only; the load test and UAT use seeded past months.
- Self-registration is limited to 10 per IP per hour by default: the load dataset is seeded, not registered (Q-8); only the system test registers accounts.
- Argon2id sign-in is CPU-bound and queued to the processor count: sign-in has its own threshold and is spread over the ramp.
- The default connection pool is 10: raising it through `DMS_DB_POOL_MAX_SIZE` is a configuration change recorded in the report, not a code change.
- A load run on a shared or loaded machine: the run is repeated or discarded, as in [BENCH] §5.
- The free staging tier cannot hold 3,000 VUs: only a smoke load (at most 50 VUs) runs there and is reported separately (Q-1).
- A UAT participant cannot attend: the scenario is NOT RUN, not PASS.

## Requirements

### Functional Requirements

- **FR-001**: The system-test suite MUST drive journeys J1 and J2 through the public HTTP interface with full security on a fresh database (AC-001-01 to 001-04).
- **FR-002**: The suite MUST assert the outcomes defined by the owning features' ACs and MUST NOT write to the database between journey steps (AC-001-01).
- **FR-003**: The suite MUST include the cross-module race and billing reconciliation cases (AC-001-05, 001-06).
- **FR-004**: Missing steps MUST be reported BLOCKED and counted as not passed (AC-001-07, 002-02).
- **FR-005**: The execution report MUST name commit, environment, commands and XML sources, and compute the pass rate by the stated rule (AC-002-01, 002-02).
- **FR-006**: The report MUST record the CI suite as a precondition and link every failure to a defect (AC-002-03, 002-04).
- **FR-007**: The load test MUST follow the agreed profile and thresholds at 1,000 and 3,000 VUs on the agreed environment (AC-003-01, 003-02, 003-04).
- **FR-008**: The load test MUST verify data integrity afterwards and keep all security controls on (AC-003-03, 003-06).
- **FR-009**: Load and UAT data MUST be synthetic and deterministic (AC-003-05, 004-05).
- **FR-010**: The UAT MUST provide a script per role, participant-recorded outcomes, and a human sign-off form; no agent fills outcomes or sign-off (AC-004-01 to 004-04).
- **FR-011**: S3-F22 MUST NOT change business behaviour, endpoints, schema or permissions.

### Key Entities

- **System test case**: ID `TC-S3-F22-NNN-NN`, journey and step, owning AC IDs, critical flag, outcome (PASS / FAIL / BLOCKED / SKIPPED / NOT RUN).
- **AC-level case**: one release-scope AC, its linked tests, outcome derived from the run's XML.
- **Execution report**: commit SHA, date, environment, commands, XML sources, counts by outcome, pass rate, CI precondition, defect links.
- **Load run**: commit, environment limits, seed, profile, k6 summary, thresholds and results, integrity checks.
- **UAT scenario**: ID, role, steps, expected result, AC IDs, critical flag.
- **UAT outcome**: scenario, participant, date, outcome, note, defect link.
- **UAT sign-off**: signer, role, date, commit, decision, conditions.
- **Defect entry**: ID, source (system test, load, UAT), severity, owner, status; kept in S3-F20's list.

## Relation to WBS 2.09

WBS 2.09 is Sprint 2's test-and-review item: deliverable "v0.2 demo; race/billing tests; review notes", acceptance "Registration-to-payment passes". It is Not Started; the CSV names "QA + team", and no Sprint 2 record in `backend/docs/reviews/sprint2/` mentions 2.09.

Decision (Q-6, record S3-02): S3-F22 **absorbs the test part** of 2.09. AC-001-01 (J1) is the "registration-to-payment" test; AC-001-05 and AC-001-06 are the billing and race tests; their outcome on the release-candidate commit is the evidence 2.09's acceptance can cite. The **review part** of 2.09 (Sprint 2 review notes and the v0.2 demo) stays with the lead / Scrum role and is not delivered here. 2.09 keeps its own row; S3-F22 does not close it.

## Success Criteria

### Measurable Outcomes

- **SC-001**: J1 and J2 run end to end on a clean checkout with every available step PASS, and every unavailable step named as BLOCKED.
- **SC-002**: The pass rate of the run's test catalogue (system cases and release-scope AC cases) on the release-candidate commit is strictly above 95%, with no critical case other than PASS.
- **SC-003**: With 1,000 simulated students, 95% of reads complete within 0.5 s and fewer than 1% of requests fail (Q-2).
- **SC-004**: With 3,000 simulated students, 95% of reads complete within 1.5 s and fewer than 1% of requests fail (Q-2).
- **SC-005**: After the load run, no capacity, uniqueness or invoice invariant is broken.
- **SC-006**: Every role's critical UAT scenarios are PASS and a named person signs the UAT decision.

## Assumptions

Each was a draft assumption of the clarification round; A confirmed all of them in record S3-02 (question in brackets).

- The load test's result of record comes from A's machine, application and database in containers limited to 4 vCPU and 8 GiB in total, with k6 on the host outside those limits, following the precedent of record 29 (its Q-11); staging gets only a smoke load (Q-1).
- Thresholds and profile are as proposed above (Q-2, Q-4).
- The pass rate is computed over the system test cases plus one AC-level case per release-scope AC, with a critical-case rule (Q-3).
- The UAT signer is the PO; participants are team members acting in roles, at least one per role (Q-5).
- S3-F22 absorbs 2.09's test part, not its review part (Q-6).
- k6 scripts, the seed generator, the load compose file and the report helpers live in a new top-level `qa/` folder (Q-9).
- System tests are Testcontainers integration tests over MockMvc in the backend build, not browser tests (Q-10).
- The system-test suite runs in CI with `./mvnw verify`; the load test runs manually (Q-10).

## Open items and blockers

| ID | Item | Effect |
| --- | --- | --- |
| OPEN-1 | Load-test environment: A's machine vs staging (Render Free + Neon Free cannot hold 3,000 VUs) | AC-003-01, 003-02, 003-04 (Q-1) |
| OPEN-2 | S2-F16 payment routes are on branches, not on `main` (no claim or receipt controller on `dd1c2590`) | AC-001-01, 001-02 and J1.7, J1.8, J2.3 BLOCKED until merged (Q-7) |
| OPEN-3 | Frontend has no screens for allocation, billing, payments or notices (`frontend/src/features/` on `dd1c2590`) | UAT scenarios for those roles BLOCKED (Q-11) |
| OPEN-4 | `main` deploys to Heroku (`heroku-deploy.yml`) while S3-01 fixes Render + Neon for staging | UAT environment depends on S3-F23 (Q-12) |
| OPEN-5 | CLOSED: `chore/s3-kickoff` merged (#291); `trace.py` accepts S3 IDs | Registry entries applied (Q-13) |
| OPEN-6 | Overlap with WBS 4.1 UAT (week 16) | Reuse of this UAT for 4.1 (Q-14) |
| OPEN-7 | Month-end billing. The batch routes are on `main` since 2026-12-31 (`FinanceBillingBatchController`, on in `application.yml`), but in the production configuration a resident's case is incomplete: electricity and water report `ROOM_UTILITY_SOURCES` MISSING (`RoomUtilityShares`), and the Finance routes that create meters, assignments, readings and tariffs are off by default (`dms.finance.meter-read-api`, `assignment-api`, `import-read-api`, `reading-read-api`, `tariff-read-api`). Owner C (S2-F15) | J1.6 prepares and reads a batch through the routes and asserts the incomplete case; issuing, J1.7, J1.8, TC-001-23 and J2 stay BLOCKED (Q-15) |
| OPEN-8 | Resolved by Q-16 (`delivery_links` to the report files; status at most `in_progress` until a human reviews). Background: `implemented` needs a JUnit test in a real CI run (TRACEABILITY_CONTRACT); the ACs of US-002 to US-004 are shown by Python tool tests, k6 results and human forms, which `trace.py` does not read | How these ACs are recorded in the registry (Q-16) |
| OPEN-9 | CLOSED 2026-12-31: `AccommodationOutcomeFeedAdapter` (#293) is on `main`, always on | TC-S3-F22-001-21 PASS |
| OPEN-10 | Found in the load smoke (2026-12-30): `GET /api/me/home` shows `UNASSIGNED` for a CheckedIn student. PR #308 (merged 2026-12-31) added `CurrentRoomProviderAdapter`, but it is off by default (`dms.accommodation.current-room.enabled`, waiting for S2-F14 OPEN-11: the agreed home response has no `ASSIGNED` yet). Owner D / A | UAT-STU-05 and the home weight of the load mix read UNASSIGNED until the property is on in the release candidate; a journey assertion is added when it is |

## Gate status

| Gate | Status |
| --- | --- |
| G1 source inventory | NOT TESTED: no new BA source; sources above |
| G2 design gate | Not applicable (Q-13, [S3-02] `## Effect`) |
| G3 registry validates | Entries applied to `docs/traceability/registry.json`; see the commit's trace run |
| G4 ACs `ready` | PASS: 23 ACs, [S3-02] `## Effect` |
| G5 plan, checklist, tasks, analyze | In progress in this folder |
| G6 schema re-check | Not applicable |
| G7 build | NOT TESTED: no code yet |
| G8 strict evidence | NOT TESTED |
| G9 human review | Pending |

## Source keys

| Key | Path |
| --- | --- |
| [WBS] | `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv` |
| [S3-01] | `backend/docs/reviews/sprint3/01-approval-record-s3.md` |
| [S3-02] | `backend/docs/reviews/sprint3/02-approval-record-s3.md` |
| [CONST] | `.specify/memory/constitution.md` |
| [BENCH] | `specs/015-s2-metering-billing/benchmark-15k-procedure-and-results-20261229.md` |
| [REC29] | `backend/docs/reviews/sprint2/29-approval-record-s2-f15.md` |
| [RECON] | `backend/docs/reviews/sprint2/00-source-reconciliation.md` |
