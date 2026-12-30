# Feature Specification: S3-F20 Legacy defect fixing and UI polish

**Feature Branch**: `docs/s3-f20-defects-ui-polish`

**Created**: 2026-12-30

**Status**: Approved (G4) by A, 2026-12-30, record S3-02 (`backend/docs/reviews/sprint3/02-approval-record-s3.md`, "Tất cả AC"): every AC is `ready` except AC-S3-F20-004-04, which stays `blocked` on OPEN-F20-1. A owns WBS 3.02 under record S3-01 (`backend/docs/reviews/sprint3/01-approval-record-s3.md`). G2 not applicable (S3-02). The clarifications below were confirmed by A as written (S3-02, "tôi đồng ý tất cả phương án đề xuất").

**Input**: WBS 3.02 "Bug/Defect Fixing & UI Polish" (`backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, row `2,3.02,`), Fullstack, 2 points, weeks 14 to 15. Deliverable: "Bug resolution list; Mobile/Desktop UI test log". Acceptance: "100% legacy bugs fixed".

**Governing documents**:

- Constitution 2.4.0: Principles I (no invented behaviour), VII (no faked or skipped tests), VIII (PASS / BLOCKED / NOT TESTED; scope control), IX (traceability, no self-approval) and X (frontend quality: every page shows loading, empty and error states and works at phone and desktop widths).
- `frontend/DESIGN.md` (look, shell breakpoints, shared states, forms, lists).
- The agreed contracts in `specs/*/contracts/` for every route the frontend calls today.
- The specs of the screens that exist: S1-F06 to S1-F11 (`specs/006` to `specs/011`) and S2-F18 (`specs/018`).

No new business rule, route, field, error code or screen. A fix restores the behaviour an approved AC, an agreed contract, `DESIGN.md` or the constitution already requires.

## Definition of a legacy bug

A **legacy bug** is an item that meets all three conditions:

1. **Known by the cut-off.** It is observable on `main` at commit `dd1c2590` (2026-12-30, the start of Sprint 3), and it is recorded in one of the sources below by that date.
2. **A defect, not a gap.** The system, a test or a spec contradicts something already approved: an AC, an agreed contract, `DESIGN.md`, or a constitution rule (for example a test whose result depends on timing, or a page that hangs). A screen or behaviour that was never specified is a feature gap and is out of scope.
3. **In the product.** It is in `backend/`, `frontend/` or a spec under `specs/`. BA sources under `backend/docs/` are never edited to close a defect.

**Sources at the cut-off** (each checked on 2026-12-30):

| Source | Result at the cut-off |
| --- | --- |
| GitHub issues | 0 open. The 5 closed issues (#12 to #16) are refactoring tasks, none labelled bug |
| Open pull requests whose description names a defect | #183, #188, #189, #288 |
| Flaky or disabled tests recorded in specs or found in the code | `DeliveryRetryIT`, `AccountStatusQueryIT`; no `@Disabled` or `.skip` in the code |
| `TODO` / `FIXME` in `backend/src` and `frontend/src` | 1 (`RoomStatus.java:40`) |
| Blocked or deferred ACs whose text describes wrong behaviour of existing code | AC-S1-F05-001-06 (candidate) |
| Frontend review of error mapping, hints, accessibility and responsiveness against the contracts and `DESIGN.md` | 8 items (DEF-10 to DEF-17) |

Items found after the cut-off (including polish defects found by the first UI test run) go into the register only when A adds them with the date found. They are reported separately: the WBS 3.02 figure "100% legacy bugs fixed" is computed over the cut-off items only, and the post-cut-off items get their own closure line (fixed, `wont_fix` by decision, or moved to WBS 4.1 by decision).

## Legacy defect inventory (at the cut-off)

The register in US-S3-F20-001 starts from this table. "Owner" is who fixes it; "Track" means the fix belongs to another feature's open PR, and S3-F20 only follows it to closure.

| ID | Area | Defect | Source | Class | Severity | Owner / route to fix |
| --- | --- | --- | --- | --- | --- | --- |
| DEF-01 | Backend test | `DeliveryRetryIT` mixes two clocks. The test clock starts at real time + 1 s (line 60), but Spring beans write `next_attempt_at` from the real clock. If setup takes over about 1 s, nothing is due and assertions fail (all `allocation()` tests, and `twoConcurrentRetries…` lines 148 to 181) | Code review, `DeliveryRetryIT.java:60`; `ManageNoticeHandler.java:88,99`; `DeliveryWriteRepositoryAdapter.java:28,139` | Test defect (flaky) | High: can turn CI red on unrelated PRs | S3-F20 |
| DEF-02 | Backend test | `AccountStatusQueryIT#aHeldShareLockMakesAConcurrentDeactivationWaitUntilTheHolderCommits` fails under full-suite load ("expected 1 session(s) waiting for a lock within PT2S"); passes alone | `specs/014-s2-allocation-residency/tasks.md` lines 416 to 418 | Test defect (flaky) | High | S3-F20, with the identity module owner |
| DEF-03 | Spec | `specs/014-…/tasks.md` still says T018 (`CancellationRequestIT#auditCarriesResidencyContext`) is disabled; the code has no `@Disabled` | `tasks.md` lines 203, 289, 305, 307 | Doc defect | Low | S2-F14 owner (D); register tracks |
| DEF-04 | Frontend client | Requests, the CSRF fetch and the session refresh have no time limit, so a stalled server hangs the page; a failed CSRF fetch poisons later unsafe requests; two tabs can deadlock on the refresh lock; a transient 5xx on refresh signs the user out | PR #188 (open, 2026-12-27) | Defect | High | S3-F20 adopts or replaces #188 |
| DEF-05 | Frontend i18n | The localization layer keeps every produced dynamic string in an unbounded map that survives sign-out, so one user's text can stay in memory for the next session on the same tab | PR #183 (open); `shared/messages.ts:31,47` | Defect (privacy, memory) | Medium | S3-F20 adopts or replaces #183 |
| DEF-06 | Backend jobs | Email delivery holds a DB connection and the single scheduler thread across SMTP I/O; an SMTP outage or `DAILY_LIMIT` turns into a retry storm that delays other scheduled jobs | PR #189 (open) | Defect | Medium | Track #189 (notification owner) |
| DEF-07 | Backend jobs | A refused readiness question blocks the clearance feed for every student | PR #288 (open, S2-F14) | Defect | High | Track #288 |
| DEF-08 | Backend domain | `TODO(maintenance)`: a room does not return to Available after completed maintenance (BR-RM-50/51, AR-2) | `RoomStatus.java:40` | Candidate: feature gap (Sprint 3 maintenance) | — | Pending A (Q-4) |
| DEF-09 | Occupancy | AC-S1-F05-001-06 (historical capacity version across a type change) is `blocked`; the report may show the wrong capacity if a type changes | `specs/005-…/spec.md` | Candidate: blocked AC | — | Pending A (Q-9) |
| DEF-10 | Housing UI | The capacity-revision hint says only "Only possible while no room uses this type." It does not say that a revision is also refused when a month is already billed (`GENERATED_OBLIGATIONS_EXIST` with `BILLED_MONTH` details, record 29 G-1/G-3) | `RoomTypePage.tsx:47`; `messages.en.ts:412`, `messages.vi.ts:436` | Defect (UX) | Medium | S3-F20 |
| DEF-11 | Housing UI / contract | The backend answers 409 `ROOM_TYPE_INVALID` (`ManageRoomTypeHandler.java:179`, `ManageRoomHandler.java:113`). The code is not in the housing contract and the frontend shows the generic error | Code review | Contract defect | Medium | Housing contract owner, then S3-F20 (OPEN-F20-1) |
| DEF-12 | Frontend errors | `NOT_FOUND` from housing mutations and application commands shows the generic error | `housing/helpers.ts`, `applications/helpers.ts` | Defect (UX) | Low | S3-F20 |
| DEF-13 | Frontend errors | Field detail codes `FIELD_NOT_EDITABLE`, `INVALID`, `TOO_LARGE`, `TOO_MANY`, `UNSUPPORTED_TYPE` show one generic field text instead of the reason | `shared/messages.ts`, form helpers | Defect (UX) | Low | S3-F20 |
| DEF-14 | Profile UI | Own-profile save maps only `STUDENT_ID_TAKEN`, `VALIDATION_FAILED` and 403; `PROFILE_VERSION_CONFLICT` and `PROFILE_STATE_CONFLICT` fall to the generic error, if the route can return them | `ProfileForm.tsx:77-82` | Candidate: defect if the contract lists them | Low | S3-F20 after the contract check |
| DEF-15 | Frontend errors | `LAST_ADMINISTRATOR` shows the generic error on deactivate; probably unreachable for student targets | `StudentPage.tsx:164` | Candidate | Low | S3-F20 after the contract check |
| DEF-16 | Accessibility | The phone menu button's accessible name is hard-coded English ("Menu") | `shared/ui/MobileNav.tsx:32` | Defect (a11y, i18n) | Low | S3-F20 |
| DEF-17 | Accessibility / test | No automated accessibility check and no phone/desktop layout check exist; the one browser script (`frontend/browser_tests/test_login_startup.py`) covers sign-in only | Repository review | Gap in evidence | Medium | S3-F20 (US-S3-F20-005, -006) |

**Size at the cut-off**: 17 items. 11 are confirmed defects (DEF-01 to DEF-07, DEF-10, DEF-12, DEF-13, DEF-16), 1 is a contract defect waiting for its owner (DEF-11), 4 are candidates waiting for A's decision (DEF-08, DEF-09, DEF-14, DEF-15), and 1 is an evidence gap closed by the UI test log (DEF-17). Of the confirmed defects, S3-F20 fixes 8 and tracks 2 owned by other PRs (DEF-06, DEF-07); DEF-03 is fixed by its spec owner.

**Not legacy bugs** (excluded, with reason): the 10WH performance PRs (#177 to #241 except #183, #188, #189) are WBS 3.01 refactoring; T232 and the other open tasks of S2-F15 and S2-F16 are unfinished Sprint 2 work owned by those features; Sprint 2 backend features with no screen (S2-F12 staff and account administration, S2-F14, S2-F15, S2-F16, S2-F17) are feature gaps (Q-3); 113 `fix(...)` commits already merged before the cut-off are closed.

## Scope

**In**: the defect register and its closure; DEF-01 to DEF-17 as classified above; the mobile and desktop UI test log over the screens that exist on `main` at the cut-off (the routes of S1-F06 to S1-F11 and S2-F18).

**Out**: new screens for Sprint 2 backend features; new routes, fields or error codes (a contract change goes through its owning spec); performance work (WBS 3.01); load and acceptance testing (WBS 3.04); user guides (WBS 3.03).

## Clarifications

### Session 2026-12-30 (agent drafts, confirmed by A in record S3-02)

The agent could not ask A directly; each answer was the recommended option, written as a draft and put to A in the ask sheet. A accepted every recommended option (record S3-02), so each answer below is now a decision.

- Q: What counts as a legacy bug and what is the cut-off? → A (confirmed, S3-02): the definition above; cut-off `main` at `dd1c2590`, 2026-12-30; later items count only from the date A adds them. *Confirmed by A (Q-1), record S3-02.*
- Q: How are open PRs that already fix a defect (#183, #188 by a contributor; #189, #288 by other features) handled? → A (confirmed, S3-02): #183 and #188 are reviewed against the S3-F20 ACs and adopted if they meet them (tests added where missing); #189 and #288 stay with their owners and the register tracks them to merge. *Confirmed by A (Q-2), record S3-02.*
- Q: Do missing Sprint 2 screens count? → A (confirmed, S3-02): no; they are feature gaps, recorded in the register as "not a defect" and raised to the lead. The UI test log covers only existing screens. *Confirmed by A (Q-3), record S3-02.*
- Q: Which browsers and devices does the UI test log use? → A (confirmed, S3-02): desktop Chrome, Edge and Firefox (latest stable, Windows); phone Chrome on one real Android device plus Chrome device emulation; Safari on iOS only if a member has an iPhone, otherwise NOT TESTED with the reason. *Confirmed by A (Q-6), record S3-02.*
- Q: How is accessibility checked? → A (confirmed, S3-02): an automated axe check per route in the existing test runner (a new dev dependency), target WCAG 2.1 AA with zero serious or critical violations, plus a manual keyboard pass in the UI test log. *Confirmed by A (Q-7), record S3-02.*

Also answered with the recommended option in S3-02: Q-4 (DEF-08 is not a legacy bug: Sprint 3 maintenance feature), Q-5 (`ROOM_TYPE_INVALID` goes into the housing contract by its owner; AC-S3-F20-004-04 stays `blocked` until then), Q-8 (evidence storage, see Assumptions), Q-9 (DEF-09 is not a legacy bug: stays a `blocked` AC of S1-F05), Q-10 (S3-01 merged in #291; G4 by A; the checker accepts S3 IDs).

## User Scenarios & Testing

### US-S3-F20-001 Keep a legacy defect register (P1)

As member A, I need one list of every legacy defect with its status and evidence, so the team can show "100% legacy bugs fixed" with proof. This is the "Bug resolution list" deliverable.

**Independent test**: open the register and check that every item from the cut-off sources appears with a class, status and evidence, and that the closure percentage is computed from it.

##### AC-S3-F20-001-01 (positive)

**Given** the cut-off sources, **When** the register is published, **Then** it lists every item found there with: ID, source and locator, area, class (defect, test defect, doc defect, contract defect, candidate, not a defect), severity, owner, status (`open`, `in_progress`, `fixed`, `tracked`, `wont_fix`, `not_a_defect`), the fixing PR and the evidence.

##### AC-S3-F20-001-02 (positive)

**Given** an item that contradicts nothing approved, **When** it is classified, **Then** it is marked `not_a_defect` with the reason and the name of the person who decided (A or the lead); it is never removed from the register.

##### AC-S3-F20-001-03 (positive)

**Given** an in-scope defect, **When** it is marked `fixed`, **Then** it cites a merged PR and either an automated test that failed before the fix and passes in CI after it, or a UI test log row that passes after the fix.

##### AC-S3-F20-001-04 (negative)

**Given** an in-scope defect, **When** someone wants to close it without a fix, **Then** it can be marked `wont_fix` only with a recorded decision by A or the lead; an agent's note alone is refused.

##### AC-S3-F20-001-05 (positive)

**Given** the register at the end of Sprint 3, **When** the closure is reported, **Then** the report gives the in-scope count, the `fixed` count, the `wont_fix` count and the percentage `fixed / (in-scope − wont_fix)`, and names every item still open. Items added after the cut-off are listed separately with their dates.

---

### US-S3-F20-002 Make the test suite deterministic (P1)

As a contributor, I need the full check to give the same result on every run, so a red build means a real defect.

**Independent test**: run the two affected test classes repeatedly and under full-suite load; they pass every time without any test being skipped.

##### AC-S3-F20-002-01 (positive)

**Given** `DeliveryRetryIT`, **When** its setup is slowed down by several seconds, **Then** every test still passes, because every due time it writes and reads comes from the same test clock (DEF-01).

##### AC-S3-F20-002-02 (positive)

**Given** `AccountStatusQueryIT#aHeldShareLockMakesAConcurrentDeactivationWaitUntilTheHolderCommits`, **When** the full check runs 5 times in a row on the reference machine, **Then** it passes every time; its wait for the blocked session does not depend on a fixed 2-second window that load can exceed (DEF-02).

##### AC-S3-F20-002-03 (negative)

**Given** any flaky test, **When** it is fixed, **Then** the fix does not disable, skip, retry or weaken an assertion of the behaviour under test, and the count of executed tests does not drop.

---

### US-S3-F20-003 Keep the web client usable when the network or server fails (P1)

As a student or staff member, I need a page to tell me when a request failed instead of hanging, and to keep me signed in through a short server error (DEF-04, DEF-05).

**Independent test**: with mocks that stall, fail or answer 5xx, each page leaves its loading state and shows the shared error state, and the session survives.

##### AC-S3-F20-003-01 (positive)

**Given** a request the server never answers, **When** the time limit passes (15 s for data requests, 10 s for the CSRF fetch and the session refresh), **Then** the page shows the shared error card with "Thử lại" and the user stays signed in.

##### AC-S3-F20-003-02 (positive)

**Given** a failed or stalled CSRF fetch, **When** the user retries an unsafe action, **Then** the client fetches the CSRF cookie again instead of reusing the failed attempt.

##### AC-S3-F20-003-03 (negative)

**Given** a session refresh that answers 5xx or times out, **When** the client handles it, **Then** it does not end the session or show "session expired"; only a 401 or 403 from refresh ends the session.

##### AC-S3-F20-003-04 (positive)

**Given** two open tabs whose access expires at the same time, **When** both refresh, **Then** one refresh runs, the other waits a bounded time and continues, and neither tab hangs.

##### AC-S3-F20-003-05 (positive)

**Given** a user who signs out or whose session expires, **When** the next user signs in on the same tab, **Then** no localized text produced for the previous user is kept by the client.

---

### US-S3-F20-004 Say what went wrong (P2)

As a user, I need each refusal to tell me the reason in my language, so I know what to do next (DEF-10 to DEF-15).

**Independent test**: for each listed code, a mocked refusal shows its own message in Vietnamese and English, not the generic one.

##### AC-S3-F20-004-01 (positive)

**Given** the room-type capacity form, **When** it is shown, **Then** its hint says, in both languages, that capacity can change only while no room uses the type and no month has been billed; a `GENERATED_OBLIGATIONS_EXIST` refusal still lists the billed months.

##### AC-S3-F20-004-02 (positive)

**Given** a housing change or an application command, **When** the backend answers `NOT_FOUND`, **Then** the page says the record no longer exists and reloads the list or record.

##### AC-S3-F20-004-03 (positive)

**Given** a form, **When** a `VALIDATION_FAILED` detail carries `FIELD_NOT_EDITABLE`, `INVALID`, `TOO_LARGE`, `TOO_MANY` or `UNSUPPORTED_TYPE`, **Then** the field shows the message for that reason.

##### AC-S3-F20-004-04 (negative) · `blocked` (OPEN-F20-1)

**Given** a room or room-type change, **When** the backend answers `ROOM_TYPE_INVALID`, **Then** the page shows its own message. Blocked until the housing contract lists the code (the frontend must not map a code that no agreed contract names).

##### AC-S3-F20-004-05 (positive)

**Given** the agreed contracts of every route the frontend calls, **When** the message catalogue is checked by a test, **Then** every listed error code has an entry in both languages or is listed as handled elsewhere (gates, field errors, the client); `PROFILE_VERSION_CONFLICT`, `PROFILE_STATE_CONFLICT` and `LAST_ADMINISTRATOR` get a message on the pages whose routes list them (DEF-14, DEF-15).

---

### US-S3-F20-005 Use the app with a keyboard and a screen reader (P2)

As a user who relies on a keyboard or assistive technology, I need every page to be operable and named in my language (DEF-16, DEF-17).

**Independent test**: the automated check runs on every route at phone and desktop width, and a manual keyboard pass is recorded in the UI test log.

##### AC-S3-F20-005-01 (positive)

**Given** any control with an accessible name, **When** the language is switched, **Then** the name is in the selected language; the phone menu button is no longer hard-coded English.

##### AC-S3-F20-005-02 (positive)

**Given** each route in the UI test log, **When** the automated accessibility check runs on it, both in the frontend test run on every PR and in a real browser at 360 px and 1280 px wide during the UI test run, **Then** it reports no serious or critical violation (WCAG 2.1 AA rules).

##### AC-S3-F20-005-03 (positive)

**Given** each route, **When** it is used with the keyboard only, **Then** every action is reachable in a logical order with a visible focus, dialogs and the phone menu keep focus inside and close on Escape, and focus returns to the control that opened them.

##### AC-S3-F20-005-04 (negative)

**Given** a phone width, **When** a page is shown, **Then** no primary control (buttons, inputs, nav items, pager) is smaller than 44 px in height, and no text overlaps or is cut off. A test checks that the shared button, field, nav-item and pager components carry the 44 px minimum height; the overlap check is the C8 column of the UI test log.

---

### US-S3-F20-006 Record a mobile and desktop UI test log (P1)

As member A, I need a repeatable record of how each existing screen behaves on phones and desktops, so polish defects are found, fixed and shown as fixed. This is the "Mobile/Desktop UI test log" deliverable.

**Independent test**: open the log for a given build and check that every page, viewport and browser in the matrix has a result with evidence.

##### AC-S3-F20-006-01 (positive)

**Given** the routes on `main` at the cut-off and the roles that open them, **When** a test run is logged, **Then** it covers every route at the five viewports (360×800, 390×844, 768×1024, 1280×800, 1920×1080) in Chrome, and at 360×800 and 1280×800 in each other agreed browser, with each route opened by a role allowed to see it and, for one route per role group, by a role that is not (403).

##### AC-S3-F20-006-02 (positive)

**Given** a log row, **When** it is filled, **Then** it records the checklist items (layout and overflow, navigation and shell, loading / empty / error states, forms, lists and tables, both languages, keyboard and focus, touch size) each as PASS, FAIL, BLOCKED or NOT TESTED with a reason, and every FAIL cites a register ID.

##### AC-S3-F20-006-03 (positive)

**Given** a test run, **When** it is logged, **Then** its header names the commit SHA, the backend mode (real backend or mocks, per route), the date, the tester and the browser versions; a FAIL row has a screenshot.

##### AC-S3-F20-006-04 (negative)

**Given** a page that lacks a loading, empty or error state, or scrolls horizontally at 360 px outside a table wrapper, **When** it is logged, **Then** its row is FAIL, not PASS.

##### AC-S3-F20-006-05 (positive)

**Given** the defects fixed during Sprint 3, **When** the closing run is logged on the release-candidate commit, **Then** every earlier FAIL row is re-run and its result recorded.

### Edge cases

- A defect fixed by a PR of another feature that is not merged by the end of Sprint 3 stays `tracked`, is listed as open in the closure report and is not counted as fixed.
- A defect that needs a contract change (DEF-11) stays `blocked` until the contract owner changes the contract; the frontend never maps an unlisted code.
- A test fix that changes production code (for example a single clock source) must not change any approved behaviour; the owning feature's tests must still pass.
- A page that cannot be reached with the real backend (no seed data, route not enabled) is tested on mocks and the row says so; mock results do not prove backend behaviour.
- Safari on iOS without a device is NOT TESTED with the reason, never PASS.

## Requirements

### Functional requirements

- **FR-001** The register follows the definition of a legacy bug and lists every item from the cut-off sources with the fields of AC-S3-F20-001-01.
- **FR-002** Only A or the lead decides `not_a_defect` and `wont_fix`; an agent proposes and records the question.
- **FR-003** A defect is `fixed` only with a merged PR and a regression test or a passing UI log row.
- **FR-004** No fix adds a route, field, error code, role or screen that no approved spec or agreed contract names.
- **FR-005** No test is disabled, skipped or weakened to pass a gate.
- **FR-006** The client gives every request a time limit and ends the session only on 401 or 403 from refresh.
- **FR-007** Every error code of an agreed contract for a called route has a message in both languages, or is listed as handled elsewhere.
- **FR-008** Every route passes the automated accessibility check at phone and desktop width with no serious or critical violation.
- **FR-009** The UI test log covers the matrix of AC-S3-F20-006-01 and records results as PASS, FAIL, BLOCKED or NOT TESTED.

### Key entities

- **Defect record**: ID (`DEF-NN`), source and locator, area, class, severity, owner, status, fixing PR, evidence, decision reference (for `not_a_defect` and `wont_fix`), date found.
- **UI test run**: commit SHA, date, tester, backend mode, browser versions; contains rows.
- **UI test row**: route, role, viewport, browser, result per checklist item, register ID for each FAIL, screenshot path for each FAIL.

## Success Criteria

- **SC-001** At the end of Sprint 3, 100% of the in-scope defects known at the cut-off are `fixed`, or `wont_fix` by a recorded decision; any item still `tracked` or `open` is named in the closure report.
- **SC-002** The two flaky test classes pass in 5 consecutive full checks, and no other test fails intermittently in those runs.
- **SC-003** On every existing page, a stalled or failing server leads to an error message within 15 seconds and never to a forced sign-out on a 5xx.
- **SC-004** Every existing page is usable at 360 px wide without horizontal scrolling outside tables, and with a keyboard only.
- **SC-005** The closing UI test run has no FAIL row without a register ID and no row left empty.

## Open items

| ID | Item | Owner |
| --- | --- | --- |
| OPEN-F20-1 | `ROOM_TYPE_INVALID` is thrown by housing but missing from the housing contract (DEF-11) | Housing contract owner, lead |
| OPEN-F20-2 | Closed 2026-12-30: record S3-01 merged (#291) | — |
| OPEN-F20-3 | Closed 2026-12-30: A approved G4 for all ACs (record S3-02) | — |
| OPEN-F20-4 | Closed 2026-12-30: the checker accepts S3 IDs (#291); entries applied to `registry.json` | — |

## Assumptions

- `main` at `dd1c2590` is the baseline; later merges are compared against it when the register is updated.
- The PR descriptions of #183, #188 and #189 are evidence that a defect exists; their code is reviewed, not trusted.
- The reference machine for the repeated full check is A's machine (Q-1, confirmed S3-02).
- UI evidence (Q-8, confirmed S3-02): the log is a Markdown file in this feature directory; screenshots are kept only for FAIL rows and their re-runs, as PNG files of at most 300 KB in `specs/020-s3-defects-ui-polish/evidence/`.
- DEF-08 and DEF-09 are `not_a_defect` (A, Q-4 and Q-9, record S3-02): a Sprint 3 maintenance feature, and a blocked AC of S1-F05. They are not counted in "100%".
- Screens and routes are those listed in `frontend/src/app/routes.tsx` at the cut-off (29 paths plus the not-found page).
