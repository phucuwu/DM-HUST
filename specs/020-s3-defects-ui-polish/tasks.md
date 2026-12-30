# Tasks: S3-F20 Legacy defect fixing and UI polish

**Input**: [spec.md](./spec.md), [plan.md](./plan.md), [research.md](./research.md), [data-model.md](./data-model.md), [contracts/](./contracts/), [quickstart.md](./quickstart.md)

**Status**: G4 and G5 accepted by A (record S3-02). T001 and T002 done 2026-12-30. Paths are from `main` at `dd1c2590`.

**Tests**: required. Constitution VII and X: every backend AC test carries a method-level `@Tag("AC-S3-F20-…")`; every frontend AC has a Vitest test whose name starts with the AC ID.

**Story labels**: US1 = US-S3-F20-001 (register), US2 = 002 (deterministic tests), US3 = 003 (client resilience), US4 = 004 (error messages), US5 = 005 (accessibility), US6 = 006 (UI test log).

## Phase 1: Setup

- [x] T001 Record A's answers to the ask sheet (Q-1 to Q-10) and the G4 decision on the S3-F20 ACs in `specs/020-s3-defects-ui-polish/spec.md` (Status and Clarifications), replacing each "DRAFT: pending A's confirmation" with the answer and its reference; the agent never fills the approval itself
- [x] T002 After OPEN-F20-4 is closed and T001 gives the approval reference, add the entries of `specs/020-s3-defects-ui-polish/registry.proposed-delta.json` to `docs/traceability/registry.json` (merge by id, `approval_ref` from T001 only for ACs A or the lead approved) and run `trace.py validate --source-prefix backend/docs/ --strict`; blocks every code task (T016 onward), not the document tasks (constitution VII: registry entries before implementation)
- [x] T003 Create `specs/020-s3-defects-ui-polish/defect-register.md` in the layout of `contracts/defect-register-format.md`, with one row per item DEF-01 to DEF-17 from the spec's inventory, `found` = 2026-12-30, status `open` (`candidate` for DEF-08, DEF-09, DEF-14, DEF-15; `blocked` for DEF-11; `tracked` for DEF-06, DEF-07)
- [x] T004 [P] Create `specs/020-s3-defects-ui-polish/ui-test-log.md` with the matrix, the route table P01 to P22 and the checklist C1 to C10 from `contracts/ui-test-log-format.md`, and an empty `specs/020-s3-defects-ui-polish/evidence/` folder (with a `.gitkeep`)

## Phase 2: Foundational

- [x] T005 Re-check each DEF-01 to DEF-17 on current `main` (it may have moved since `dd1c2590`): for each, confirm it still reproduces or mark it `fixed` with the commit that fixed it, in `specs/020-s3-defects-ui-polish/defect-register.md`
- [ ] T006 Apply A's classification of DEF-08 (Q-4), DEF-09 (Q-9) and, after T027, DEF-14 and DEF-15 in `specs/020-s3-defects-ui-polish/defect-register.md`; `not_a_defect` rows need the `Decision` column filled with A's or the lead's answer

**Checkpoint**: the register is the single list every fix PR cites by `DEF-NN`.

## Phase 3: US1 Keep a legacy defect register (P1, MVP)

**Goal**: the "Bug resolution list" exists and stays accurate. **Independent test**: every cut-off item is in the register with class, status and evidence; the summary matches the rows.

- [x] T007 [US1] Fill the `Source`, `Area`, `Class`, `Severity` and `Owner` columns of every row from the spec inventory, using the severity meanings "`high` = wrong result, hang, red CI or a privacy leak; `medium` = misleading UI or degraded background work; `low` = a generic message or wording", in `specs/020-s3-defects-ui-polish/defect-register.md` (AC-S3-F20-001-01, 001-02)
- [x] T008 [US1] Add the summary table and the closure formula `fixed / (in scope − won't fix)` to `specs/020-s3-defects-ui-polish/defect-register.md`; in scope = classes `defect`, `test_defect`, `doc_defect`, `contract_defect` (AC-S3-F20-001-05)
- [ ] T009 [P] [US1] Follow PR #189 (DEF-06) and PR #288 (DEF-07) to merge; when merged and green, set `fixed` with the PR and the CI run; while open, keep `tracked` in `specs/020-s3-defects-ui-polish/defect-register.md`
- [ ] T010 [P] [US1] Ask the S2-F14 owner (D) to correct the stale T018 "disabled" note in `specs/014-s2-allocation-residency/tasks.md` (lines 203, 289, 305, 307) for DEF-03; record the PR in `specs/020-s3-defects-ui-polish/defect-register.md`

## Phase 4: US6 First UI test run on the cut-off code (P1)

**Goal**: find polish defects early. **Independent test**: RUN-01 has a result for every cell of the matrix.

- [ ] T011 [US6] Start the local stack per `specs/020-s3-defects-ui-polish/quickstart.md` §3, note seed accounts per role, and write the RUN-01 header (commit SHA, date, tester, backend mode, browser versions, phone model) in `specs/020-s3-defects-ui-polish/ui-test-log.md` (AC-S3-F20-006-03)
- [ ] T012 [US6] Run every route P01 to P22 in Chrome at V1 to V5 with the role column, including the 403 checks, and fill C1 to C10 per row in `specs/020-s3-defects-ui-polish/ui-test-log.md`; a page without loading, empty or error state, or with horizontal page scroll at 360 px outside a table wrapper, is FAIL (AC-S3-F20-006-01, 006-02, 006-04)
- [ ] T013 [P] [US6] Run every route in Edge and Firefox at V1 and V4 and fill the rows in `specs/020-s3-defects-ui-polish/ui-test-log.md` (AC-S3-F20-006-01)
- [ ] T014 [P] [US6] Run the student routes (P01 to P10) on a real Android phone in Chrome, and in Safari on iOS if a device exists (otherwise one NOT TESTED row with the reason), in `specs/020-s3-defects-ui-polish/ui-test-log.md`
- [ ] T015 [US6] For each FAIL, save a PNG (at most 300 KB) as `specs/020-s3-defects-ui-polish/evidence/RUN-01-NNN.png` and add a register row DEF-18 onward under "Found after the cut-off" with today's date in `specs/020-s3-defects-ui-polish/defect-register.md` (AC-S3-F20-006-02, 001-01)

## Phase 5: US2 Make the test suite deterministic (P1)

**Goal**: a red build means a real defect. **Independent test**: `DeliveryRetryIT` passes 20 times alone; 5 full checks pass in a row.

- [x] T016 [US2] In `backend/src/test/java/vn/edu/hust/dmhust/modules/notification/application/delivery/DeliveryRetryIT.java` and `backend/src/test/java/vn/edu/hust/dmhust/modules/notification/support/NotificationTestConfig.java` (or a test configuration scoped to this class), make the test's `MutableClock` the `Clock` bean used by `ManageNoticeHandler` and the staff retry route, start it at a fixed instant instead of `Instant.now().plusSeconds(1)`, and advance it explicitly before each `deliverDue` (DEF-01, research R-2)
- [x] T017 [US2] Add method-level `@Tag("AC-S3-F20-002-01")` to the `DeliveryRetryIT` tests that depend on due times; prove the fix with a local, uncommitted 3-second sleep at the end of `@BeforeEach`, then 20 runs of the class per `quickstart.md` §1; record the result in `specs/020-s3-defects-ui-polish/defect-register.md`
- [x] T018 [US2] In `backend/src/test/java/vn/edu/hust/dmhust/modules/identity/application/AccountStatusQueryIT.java`, replace the fixed `PT2S` wait in `aHeldShareLockMakesAConcurrentDeactivationWaitUntilTheHolderCommits` with polling through `backend/src/test/java/vn/edu/hust/dmhust/support/LockWaits.java` for up to 30 s; keep the assertion that the deactivation does not complete while the share lock is held; add `@Tag("AC-S3-F20-002-02")`; ask the identity module owner to review (DEF-02, R-3)
- [ ] T019 [US2] Run `./mvnw spotless:apply` then 5 full checks in a row on A's machine per `quickstart.md` §1; compare executed and skipped test counts in each run's JUnit XML (no drop, 0 skipped) and record them in `specs/020-s3-defects-ui-polish/defect-register.md` (AC-S3-F20-002-02, 002-03)

## Phase 6: US3 Keep the web client usable on failures (P1)

**Goal**: no hangs, no forced sign-out on 5xx, no cross-session text. **Independent test**: the AC-S3-F20-003 tests pass with stalled and failing mocks.

- [x] T020 [US3] Review PR #188 against AC-S3-F20-003-01 to 003-04 and PR #183 against 003-05; record "adopt" or "replace" with reasons for each in `specs/020-s3-defects-ui-polish/defect-register.md` (DEF-04, DEF-05; research R-4)
- [x] T021 [US3] Write Vitest tests `AC-S3-F20-003-01` (no answer within 15 s for data, 10 s for CSRF and refresh → error card with "Thử lại", still signed in), `AC-S3-F20-003-02` (failed CSRF fetch is retried, not reused), `AC-S3-F20-003-03` (refresh 5xx or timeout does not end the session; 401/403 does) and `AC-S3-F20-003-04` (two concurrent refreshes, bounded lock wait, no hang) in `frontend/src/api/client.test.ts`, using fake timers and MSW
- [x] T022 [P] [US3] Write Vitest test `AC-S3-F20-003-05` (after sign-out or session expiry no localized text produced for the previous user is kept) in `frontend/src/shared/messages.test.ts`
- [x] T023 [US3] Make T021 pass in `frontend/src/api/client.ts` and `frontend/src/api/csrf.ts` (request time limits, CSRF `pending` cleared on failure, refresh result `refreshed | unauthorized | error`, abort signal on `navigator.locks.request`) by rebasing PR #188 or writing the fix per T020
- [x] T024 [US3] Make T022 pass in `frontend/src/shared/messages.ts` and `frontend/src/features/auth/AuthProvider.tsx` (bounded `produced` map, cleared when the session ends) by rebasing PR #183 or writing the fix per T020

## Phase 7: US4 Say what went wrong (P2)

**Goal**: each refusal shows its own message in both languages. **Independent test**: the AC-S3-F20-004 tests pass; the catalogue test lists no missing code.

- [x] T025 [P] [US4] Write test `AC-S3-F20-004-01` in the room-type page test under `frontend/src/features/housing/` and change only the existing `housing.capacityNote` strings in `frontend/src/shared/messages.vi.ts` and `frontend/src/shared/messages.en.ts` to say that capacity can change only while no room uses the type and no month has been billed (DEF-10); the `GENERATED_OBLIGATIONS_EXIST` month list stays
- [x] T026 [P] [US4] Write test `AC-S3-F20-004-02` and show a "record no longer exists" message with a reload on `NOT_FOUND` in `frontend/src/features/housing/helpers.ts` and `frontend/src/features/applications/helpers.ts`, with the text in both message files (DEF-12)
- [x] T027 [US4] Check the agreed contracts in `specs/003-student-accounts/contracts/` and `specs/002-identity-session/contracts/` for whether the own-profile save route lists `PROFILE_VERSION_CONFLICT` / `PROFILE_STATE_CONFLICT` and the deactivate route lists `LAST_ADMINISTRATOR`; record the finding for DEF-14 and DEF-15 in `specs/020-s3-defects-ui-polish/defect-register.md` (feeds T006)
- [x] T028 [US4] Write test `AC-S3-F20-004-03` and add specific field messages for the detail codes `FIELD_NOT_EDITABLE`, `INVALID`, `TOO_LARGE`, `TOO_MANY`, `UNSUPPORTED_TYPE` in `frontend/src/shared/messages.ts`, `messages.vi.ts` and `messages.en.ts` (DEF-13)
- [x] T029 [US4] Write test `AC-S3-F20-004-05` in `frontend/src/shared/errorCatalogue.test.ts`: a list of every error code of the agreed contracts for routes the frontend calls (each with its contract path) must be in `errorText`, `housingErrorText` or the "handled elsewhere" list (`AUTH_REQUIRED`, `PASSWORD_CHANGE_REQUIRED`, `PROFILE_NOT_APPROVED`, `VALIDATION_FAILED`, `UNKNOWN`) in both languages; add the missing entries and, per T027, page handling in `frontend/src/features/profile/ProfileForm.tsx` and `frontend/src/features/students/StudentPage.tsx` (R-5)
- [ ] T030 [US4] Raise OPEN-F20-1 with the housing contract owner (`ROOM_TYPE_INVALID` from `ManageRoomTypeHandler.java:179` and `ManageRoomHandler.java:113` is not in the housing contract); only after the contract lists it, write test `AC-S3-F20-004-04` and add the message in `frontend/src/shared/messages.vi.ts` and `messages.en.ts` (DEF-11; AC stays `blocked` until then)

## Phase 8: US5 Keyboard and screen reader (P2)

**Goal**: every page operable by keyboard and named in the chosen language. **Independent test**: the axe test and the AC-S3-F20-005 tests pass; C7 to C9 pass in the closing run.

- [x] T031 [US5] After A answers Q-7, add `axe-core` as a dev dependency in `frontend/package.json` and `frontend/package-lock.json` (`npm install -D axe-core`)
- [x] T032 [US5] Write `frontend/src/test/a11y.test.tsx`: test `AC-S3-F20-005-02` renders each route P01 to P22 with an allowed role through `frontend/src/test/renderApp.tsx` and MSW, runs axe with the WCAG 2.1 AA tags and the `color-contrast` and `target-size` rules disabled (no layout in jsdom), and expects no serious or critical violation; fix what it finds in the page components
- [x] T033 [P] [US5] Write test `AC-S3-F20-005-01` and localize the phone menu button's `aria-label` in `frontend/src/shared/ui/MobileNav.tsx` with a key in both message files; check every other `aria-label` in `frontend/src` uses the catalogue (DEF-16)
- [x] T034 [US5] Write test `AC-S3-F20-005-03` for the phone menu and the shared dialog (`frontend/src/shared/ui/MobileNav.tsx`, `frontend/src/shared/ui/Dialog.tsx`): focus stays inside, Escape closes, focus returns to the opener; fix what fails
- [ ] T035 [US5] Write test `AC-S3-F20-005-04` in `frontend/src/shared/ui/touchTargets.test.tsx` checking that the shared button, field, nav-item and pager components (`frontend/src/shared/ui/`) carry the 44 px minimum height class; fix every C7, C8 or C9 FAIL from RUN-01 (keyboard order, touch height, browser axe findings) in the components named by the register rows; the overlap part of AC-S3-F20-005-04 is proven by the C8 rows of the closing run

## Phase 9: Closing run and closure (cross-cutting)

- [ ] T036 Run RUN-02 on the release-candidate commit: re-run every RUN-01 FAIL row and the C9 scans at V1 and V4, referencing the earlier row IDs, in `specs/020-s3-defects-ui-polish/ui-test-log.md` (AC-S3-F20-006-05)
- [ ] T037 Update every register row's status and evidence, compute the summary and write the closure report (in-scope, fixed, won't fix, percentage, items still open, post-cut-off items with dates) in `specs/020-s3-defects-ui-polish/defect-register.md` (AC-S3-F20-001-03, 001-04, 001-05)
- [ ] T038 Run the gates per `quickstart.md`: `./mvnw verify` in `backend/`, `npm ci`, `npm run lint`, `npm run build`, `npm run test:ci` in `frontend/`, and `python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict` from the root; report each as PASS, BLOCKED or NOT TESTED
- [ ] T039 Update the S3-F20 registry entries added by T002 with the code and test links of the merged fixes (frontend links stay out while `trace.py` does not read frontend evidence, Principle X); never with an invented approval reference

## AC coverage

| AC | Tasks |
| --- | --- |
| AC-S3-F20-001-01 | T003, T007, T015 |
| AC-S3-F20-001-02 | T006, T007 |
| AC-S3-F20-001-03 | T009, T037 |
| AC-S3-F20-001-04 | T037 |
| AC-S3-F20-001-05 | T008, T037 |
| AC-S3-F20-002-01 | T016, T017 |
| AC-S3-F20-002-02 | T018, T019 |
| AC-S3-F20-002-03 | T019 |
| AC-S3-F20-003-01 to 003-04 | T020, T021, T023 |
| AC-S3-F20-003-05 | T020, T022, T024 |
| AC-S3-F20-004-01 | T025 |
| AC-S3-F20-004-02 | T026 |
| AC-S3-F20-004-03 | T028 |
| AC-S3-F20-004-04 | T030 (blocked) |
| AC-S3-F20-004-05 | T027, T029 |
| AC-S3-F20-005-01 | T033 |
| AC-S3-F20-005-02 | T031, T032, T036 |
| AC-S3-F20-005-03 | T034 |
| AC-S3-F20-005-04 | T035, T036 |
| AC-S3-F20-006-01 | T012, T013, T014 |
| AC-S3-F20-006-02 | T012, T015 |
| AC-S3-F20-006-03 | T011 |
| AC-S3-F20-006-04 | T012 |
| AC-S3-F20-006-05 | T036 |

## Dependencies

- T001 blocks everything. T002 blocks every code task (T016 to T035). T003 and T004 block their stories. T005 and T006 come before fixes.
- US1 and US6 (first run) first; US2 and US3 are independent of each other and of US4/US5.
- T027 before T006 (for DEF-14/15) and T029. T020 before T023 and T024. T031 before T032.
- T035 needs RUN-01 (T012 to T014). T036 needs all fixes merged. T037 after T036.

## Parallel examples

- After T003: T009 and T010 (different owners); T013 and T014 (different browsers) while T012 runs.
- US2 (backend, T016 to T019) in parallel with US3 (frontend, T020 to T024).
- In US4: T025 and T026 touch different feature folders.

## Implementation strategy

1. MVP: T001 to T010 (register) plus RUN-01 (T011 to T015): the two deliverables exist and the real size of the work is known.
2. Then US2 (unblocks every other PR), US3, US4, US5, each as its own small PR citing `DEF-NN` and its AC tests.
3. Close with T036 to T038. If the 2-point budget runs out, low-severity items go to A for `wont_fix` or to WBS 4.1 by a recorded decision, never silently.

## Progress (2026-12-30, branch `feat/s3-f20-defects`)

- Done: T001 to T005, T007, T008, T016 to T018, T020 to T029, T031 to T034. Commits `196bd675` (backend tests), `c16076b0` (client), `85f5e730` (messages), `414101da` (accessibility), then the register and log commit.
- T006: DEF-08 and DEF-09 applied (`not_a_defect`, S3-02); DEF-15 confirmed a defect by the contract (T027); DEF-14 stays `candidate` until A decides (FR-002).
- T009: #189 and #288 are open; tracked.
- T010: not done; D has not been asked.
- T011 to T015, T036: human browser and device runs; RUN-01 and RUN-02 are recorded as pending in `ui-test-log.md`. RUN-00 (automated jsdom axe layer) is recorded there.
- T019: NOT TESTED. Five full `./mvnw verify` runs were not allowed on the shared machine; the two classes passed alone, and `./mvnw verify -DskipITs` passed on 2026-12-30 (format check, 775 unit tests, SpotBugs 0 findings).
- T030: blocked on OPEN-F20-1 (housing contract owner).
- T035: the `AC-S3-F20-005-04` test is in `frontend/src/shared/ui/a11yPolish.test.tsx` (not a separate `touchTargets.test.tsx`); fixing RUN-01's C7/C8/C9 FAIL rows waits for RUN-01.
- T037 to T039: after the PR is merged and the runs are done.
